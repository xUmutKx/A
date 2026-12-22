package dev.xumutkx.a

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import kotlin.concurrent.thread
import kotlinx.coroutines.launch

/**
 * Routines+ karşılığı: Samsung Rutinler olmadan çalışan basit rutin motoru.
 * Tetikleyici: time(HH:MM) · app(paket) · charge(on/off) · boot. Aksiyon: kabuk komutları (makro adımları dahil).
 */
data class Routine(val id: Long, val name: String, val trigger: String, val arg: String, val steps: List<String>, val enabled: Boolean = true) {
    fun json() = JSONObject().put("id", id).put("n", name).put("t", trigger).put("a", arg).put("s", JSONArray(steps)).put("e", enabled)
    /** Makro adımlarını tek bir kabuk betiğine çevirir. */
    fun script() = steps.joinToString("; ") { s ->
        val p = s.trim().split(Regex("\\s+"))
        when (p.firstOrNull()) {
            "tap" -> "input tap ${p.getOrElse(1) { "0" }} ${p.getOrElse(2) { "0" }}"
            "swipe" -> "input swipe ${p.drop(1).joinToString(" ")}"
            "wait" -> "sleep ${(p.getOrElse(1) { "500" }.toIntOrNull() ?: 500) / 1000.0}"
            "key" -> "input keyevent ${p.getOrElse(1) { "0" }}"
            "text" -> "input text '${s.substringAfter(' ').replace("'", "")}'"
            "open" -> "monkey -p ${p.getOrElse(1) { "" }} -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1"
            else -> s
        }
    }
    companion object {
        fun parse(o: JSONObject) = Routine(o.getLong("id"), o.optString("n"), o.optString("t"), o.optString("a"),
            o.optJSONArray("s")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty(), o.optBoolean("e", true))
    }
}

object RoutineStore {
    fun all(c: Context): List<Routine> = runCatching {
        val a = JSONArray(Rules.str(c, "routines", "[]")); (0 until a.length()).map { Routine.parse(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())
    fun save(c: Context, l: List<Routine>) { Rules.setStr(c, "routines", JSONArray(l.map { it.json() }).toString()); scheduleAll(c) }
    fun run(r: Routine) = thread { Root.execBlocking(r.script()) }
    fun fire(c: Context, trigger: String, arg: String = "") =
        all(c).filter { it.enabled && it.trigger == trigger && (it.arg == arg || trigger == "boot") }.forEach { run(it) }

    fun scheduleAll(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        all(c).forEach { r ->
            val pi = PendingIntent.getBroadcast(c, r.id.toInt(), Intent(c, RoutineReceiver::class.java).putExtra("id", r.id),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            am.cancel(pi)
            if (r.enabled && r.trigger == "time") {
                val (h, m) = r.arg.split(':').map { it.toIntOrNull() ?: 0 }.let { it.getOrElse(0) { 0 } to it.getOrElse(1) { 0 } }
                val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1) }
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
        }
    }
}

class RoutineReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getLongExtra("id", -1)
        RoutineStore.all(c).firstOrNull { it.id == id && it.enabled }?.let { RoutineStore.run(it) }
        RoutineStore.scheduleAll(c) // ertesi gün için yeniden kur
    }
}

val TRIGGERS = listOf("time" to "Saatte", "app" to "Uygulama açılınca", "charge" to "Şarj", "boot" to "Açılışta")

@Composable
fun RoutinesScreen() {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(RoutineStore.all(ctx)) }
    var edit by remember { mutableStateOf<Routine?>(null) }
    Label("Rutinler")
    NCard {
        Hint(tr("Routines+ karşılığı. Bir tetikleyici seç, adımları ekle: A aksiyonları, ayar komutları veya dokunma makrosu (tap x y, swipe, wait ms, key, text, open paket)."))
        NButton(tr("Yeni rutin"), Modifier.fillMaxWidth()) { edit = Routine(System.currentTimeMillis(), "", "time", "08:00", emptyList()) }
    }
    if (list.isNotEmpty()) {
        Label("Kayıtlı")
        NCard {
            list.forEach { r ->
                val trig = TRIGGERS.firstOrNull { it.first == r.trigger }?.second ?: r.trigger
                SettingRow(r.name.ifBlank { "Rutin" }, tr(trig) + (if (r.arg.isNotBlank() && r.trigger != "boot") " · ${r.arg}" else "") + " · ${r.steps.size} " + (if (L.en) "steps" else "adım"),
                    Icons.Rounded.AutoMode, onClick = { edit = r }) {
                    Row {
                        IconButton({ RoutineStore.run(r) }) { Icon(Icons.Rounded.PlayArrow, "Run") }
                        Switch(r.enabled, { e -> list = list.map { if (it.id == r.id) it.copy(enabled = e) else it }; RoutineStore.save(ctx, list) }, colors = nSwitchColors())
                    }
                }
            }
        }
    }
    SamsungRoutinesSection { n -> edit = list.firstOrNull { it.name == n } ?: Routine(System.currentTimeMillis(), n, "time", "08:00", emptyList()) }
    edit?.let { r ->
        RoutineEditor(r, onSave = { nr -> list = list.filter { it.id != nr.id } + nr; RoutineStore.save(ctx, list); edit = null },
            onDelete = { list = list.filter { it.id != r.id }; RoutineStore.save(ctx, list); edit = null }, onDismiss = { edit = null })
    }
}

@Composable
fun RoutineEditor(init: Routine, onSave: (Routine) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var r by remember { mutableStateOf(init) }
    var step by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(tr("Rutin"), fontFamily = Mono) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(r.name, { r = r.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text(tr("Ad")) }, singleLine = true, colors = nFieldColors())
                Spacer(Modifier.height(10.dp))
                Text(tr("Tetikleyici"), style = MaterialTheme.typography.labelSmall); Spacer(Modifier.height(6.dp))
                PillRow { TRIGGERS.forEach { (k, n) -> Pill(n, r.trigger == k) { r = r.copy(trigger = k, arg = when (k) { "time" -> "08:00"; "charge" -> "on"; else -> "" }) } } }
                Spacer(Modifier.height(6.dp))
                when (r.trigger) {
                    "time" -> OutlinedTextField(r.arg, { r = r.copy(arg = it) }, Modifier.fillMaxWidth(), label = { Text("HH:MM") }, singleLine = true, colors = nFieldColors(), textStyle = MonoStyle)
                    "app" -> OutlinedTextField(r.arg, { r = r.copy(arg = it.trim()) }, Modifier.fillMaxWidth(), label = { Text(tr("Paket adı")) }, singleLine = true, colors = nFieldColors(), textStyle = MonoStyle)
                    "charge" -> PillRow { Pill(if (L.en) "Plugged in" else "Takılınca", r.arg == "on") { r = r.copy(arg = "on") }; Pill(if (L.en) "Unplugged" else "Çıkınca", r.arg == "off") { r = r.copy(arg = "off") } }
                }
                Spacer(Modifier.height(12.dp))
                Text(tr("Adımlar"), style = MaterialTheme.typography.labelSmall)
                r.steps.forEachIndexed { idx, s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(8.dp)) {
                        Text("${idx + 1}. $s", style = MonoStyle, modifier = Modifier.weight(1f))
                        IconButton({ r = r.copy(steps = r.steps.filterIndexed { j, _ -> j != idx }) }, Modifier.size(24.dp)) { Icon(Icons.Rounded.Close, null, tint = NRed) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(tr("Hazır aksiyon ekle"), style = MaterialTheme.typography.labelSmall); Spacer(Modifier.height(4.dp))
                PillRow { ACTIONS.filter { !it.danger }.forEach { a -> Pill(a.name, icon = cmdIcon(a.cmd)) { r = r.copy(steps = r.steps + a.cmd) } } }
                Spacer(Modifier.height(6.dp))
                PillRow {
                    Pill("60 Hz") { r = r.copy(steps = r.steps + "settings put system peak_refresh_rate 60.0; settings put system min_refresh_rate 60.0") }
                    Pill("120 Hz") { r = r.copy(steps = r.steps + "settings put system peak_refresh_rate 120.0; settings put system min_refresh_rate 120.0") }
                    Pill(if (L.en) "Power saving on" else "Güç tasarrufu aç") { r = r.copy(steps = r.steps + "settings put global low_power 1") }
                    Pill(if (L.en) "Dark mode" else "Koyu mod") { r = r.copy(steps = r.steps + "cmd uimode night yes") }
                    Pill(if (L.en) "Silent" else "Sessiz") { r = r.copy(steps = r.steps + "cmd audio set-ringer-mode SILENT") }
                    Pill("wait 500") { r = r.copy(steps = r.steps + "wait 500") }
                }
                OutlinedTextField(step, { step = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(tr("Adım / komut (tap 540 1200)")) },
                    singleLine = true, colors = nFieldColors(), textStyle = MonoStyle,
                    trailingIcon = { IconButton({ if (step.isNotBlank()) { r = r.copy(steps = r.steps + step.trim()); step = "" } }) { Icon(Icons.Rounded.Add, null) } })
            }
        },
        confirmButton = { TextButton({ onSave(r) }) { Text(tr("KAYDET"), color = NRed, fontFamily = Mono) } },
        dismissButton = { TextButton(onDelete) { Text(if (L.en) "DELETE" else "SİL", color = MaterialTheme.colorScheme.onSurface, fontFamily = Mono) } },
    )
}

private const val SAMSUNG_ROUTINES = "com.samsung.android.app.routines"

object RoutineCache { @Volatile var found: List<Pair<String, String>>? = null }

/** Samsung Modlar ve Rutinler veritabanından rutin adları (salt okunur). */
@Composable
fun SamsungRoutinesSection(onCopy: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var list by remember { mutableStateOf(RoutineCache.found) }
    var busy by remember { mutableStateOf(false) }
    var raw by remember { mutableStateOf(false) }
    var pick by remember { mutableStateOf<String?>(null) }
    Label("Samsung rutinlerim")
    NCard {
        Hint(tr("Telefondaki Modlar ve Rutinler kayıtlarını root ile okur. Yalnızca gösterir, değiştirmez."))
        NButton(if (busy) "Taranıyor…" else "Rutinlerimi göster", Modifier.fillMaxWidth()) {
            if (!busy) scope.launch {
                busy = true
                val rows = runCatching { scanSamsung(ctx, listOf(SAMSUNG_ROUTINES to "Routines")) }.getOrNull()
                    ?.flatMap { it.prefs }.orEmpty().filter { it.type == "db" }
                val nameRe = Regex("(?:^| · )(?:[a-z_]*name|title)=([^·]+)", RegexOption.IGNORE_CASE)
                val logs = Regex("log|history|record|stat", RegexOption.IGNORE_CASE)
                list = rows.filter { (it.file.contains("routine", true) || it.file.contains("mode", true)) && !logs.containsMatchIn(it.file.substringAfter('/')) }.mapNotNull { p ->
                    val name = if (p.key.startsWith("#")) nameRe.find(p.value)?.groupValues?.get(1)?.trim() else p.key
                    name?.takeIf { it.isNotBlank() && it != "∅" && !it.startsWith("[") && !it.startsWith("{") }?.let { it to (p.file.substringAfter('/') + " · " + p.value) }
                }.distinctBy { it.first.trim().lowercase() }
                RoutineCache.found = list
                busy = false
            }
        }
        list?.let { l ->
            Spacer(Modifier.height(8.dp))
            if (l.isEmpty()) Hint(tr("Rutin adı bulunamadı. Samsung'un veritabanı bu sürümde farklı ya da şifreli olabilir."))
            l.forEach { (n, d) -> SettingRow(n, if (raw) d else null, Icons.Rounded.AutoMode, onClick = { pick = n }) }
            if (l.isNotEmpty()) Pill("Ayrıntı", raw) { raw = !raw }
        }
    }
    pick?.let { n ->
        AlertDialog(onDismissRequest = { pick = null }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(n, fontFamily = Mono) },
            text = { Text(tr("Samsung rutinini Samsung'un kendi ekranında değiştir, ya da A'da aynı adla yeni rutin kurup düzenle. Adımlar otomatik kopyalanmaz.")) },
            confirmButton = { TextButton({ pick = null; onCopy(n) }) { Text(tr("A'DA DÜZENLE"), color = NRed, fontFamily = Mono) } },
            dismissButton = { TextButton({
                pick = null
                scope.launch { Root.exec("monkey -p $SAMSUNG_ROUTINES -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || am start -a com.samsung.android.app.routines.action.SETTINGS") }
            }) { Text(tr("SAMSUNG'DA AÇ"), color = MaterialTheme.colorScheme.onSurface, fontFamily = Mono) } })
    }
}
