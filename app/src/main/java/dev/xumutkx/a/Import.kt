package dev.xumutkx.a

import android.util.Xml
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

/** Good Lock ailesi paketleri. */
val SAMSUNG_PKGS = listOf(
    "com.samsung.android.goodlock" to "Good Lock",
    "com.samsung.android.qstuner" to "QuickStar",
    "com.samsung.android.displayassistant" to "Display Assistant",
    "com.samsung.android.soundassistant" to "Sound Assistant",
    "com.samsung.android.app.cameraassistant" to "Camera Assistant",
    "com.samsung.android.app.galaxyregistry" to "RegiStar",
    "com.samsung.android.themedesigner" to "Theme Park",
    "com.samsung.android.app.homestar" to "Home Up",
    "com.hexnext.themer" to "Hex One Themer",
)

data class Pref(val file: String, val key: String, val type: String, val value: String)
data class AppPrefs(val pkg: String, val name: String, val installed: Boolean, val prefs: List<Pref>)

/** Samsung anahtar adı → A'daki karşılığı (anahtar adında geçen kelimeye göre eşleşir). */
data class MapRule(val match: Regex, val build: (Pref) -> String?)

val MAP_RULES = listOf(
    MapRule(Regex("(clock|time).*second|second.*clock", RegexOption.IGNORE_CASE)) { p -> b(p)?.let { put(Ns.SECURE, "clock_seconds", it) } },
    MapRule(Regex("battery.*(percent|percentage)", RegexOption.IGNORE_CASE)) { p -> b(p)?.let { put(Ns.SYSTEM, "status_bar_show_battery_percent", it) } },
    MapRule(Regex("(network|net).*speed", RegexOption.IGNORE_CASE)) { p -> b(p)?.let { put(Ns.SYSTEM, "show_network_speed", it) } },
    MapRule(Regex("(media_)?vol(ume)?_?step", RegexOption.IGNORE_CASE)) { p ->
        p.value.toIntOrNull()?.takeIf { it in 5..150 }?.let { Root.prop("ro.config.media_vol_steps", "$it") }
    },
    MapRule(Regex("shutter.*sound|camera.*sound", RegexOption.IGNORE_CASE)) { p -> b(p)?.let { put(Ns.SYSTEM, "csc_pref_camera_forced_shuttersound_key", it) } },
    MapRule(Regex("mono", RegexOption.IGNORE_CASE)) { p -> b(p)?.let { put(Ns.SYSTEM, "master_mono", it) } },
    MapRule(Regex("icon_blacklist|hidden_icons", RegexOption.IGNORE_CASE)) { p -> if (p.type == "string" && p.value.isNotBlank()) put(Ns.SECURE, "icon_blacklist", p.value) else null },
)

private fun b(p: Pref): String? = when {
    p.type == "boolean" -> if (p.value == "true") "1" else "0"
    p.type == "int" && (p.value == "0" || p.value == "1") -> p.value
    else -> null
}

fun parsePrefs(file: String, xml: String): List<Pref> {
    val out = mutableListOf<Pref>()
    try {
        val xp = Xml.newPullParser()
        xp.setInput(StringReader(xml))
        var ev = xp.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && xp.name != "map") {
                val type = xp.name
                val name = xp.getAttributeValue(null, "name") ?: ""
                val value = when (type) {
                    "string" -> xp.nextText()
                    "set" -> buildList {
                        while (xp.next() != XmlPullParser.END_TAG || xp.name != "set") {
                            if (xp.eventType == XmlPullParser.START_TAG && xp.name == "string") add(xp.nextText())
                        }
                    }.joinToString(",")
                    else -> xp.getAttributeValue(null, "value") ?: ""
                }
                if (name.isNotEmpty()) out += Pref(file, name, type, value)
            }
            ev = xp.next()
        }
    } catch (_: Exception) {}
    return out
}

suspend fun scanSamsung(): List<AppPrefs> = SAMSUNG_PKGS.map { (pkg, name) ->
    val r = Root.exec(
        "pm path $pkg >/dev/null 2>&1 && echo @@INSTALLED; " +
            "for f in /data/data/$pkg/shared_prefs/*.xml /data/user_de/0/$pkg/shared_prefs/*.xml; do " +
            "[ -f \"\$f\" ] && { echo \"@@FILE \$f\"; cat \"\$f\"; echo; }; done"
    )
    val installed = r.out.contains("@@INSTALLED")
    val prefs = mutableListOf<Pref>()
    r.out.split("@@FILE ").drop(1).forEach { chunk ->
        val path = chunk.substringBefore('\n').trim()
        prefs += parsePrefs(path.substringAfterLast('/'), chunk.substringAfter('\n'))
    }
    AppPrefs(pkg, name, installed, prefs)
}

@Composable
fun ImportScreen() {
    val su = rememberSu()
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<List<AppPrefs>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf("") }

    fun scan() = scope.launch { busy = true; data = scanSamsung(); busy = false }

    val mapped = remember(data) {
        data.orEmpty().flatMap { a -> a.prefs.mapNotNull { p -> MAP_RULES.firstOrNull { it.match.containsMatchIn(p.key) }?.build?.invoke(p)?.let { a.name to (p to it) } } }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
        item {
            Label(tr("Samsung → A"))
            NCard {
                Text(tr("Good Lock modüllerinin kayıtlı ayarlarını root ile okur: hangi seçenek açık, hangisi kapalı. Yedekler, A'da karşılığı olanları otomatik uygular."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                NButton(if (busy) tr("Taranıyor…") else tr("Ayarları tara"), Modifier.fillMaxWidth()) { if (!busy) scan() }
                if (data != null) {
                    Spacer(Modifier.height(8.dp))
                    NOutlined(tr("Hepsini yedekle → /sdcard/A/samsung"), Modifier.fillMaxWidth()) {
                        su("mkdir -p /sdcard/A/samsung; " + SAMSUNG_PKGS.joinToString("; ") { (p, _) ->
                            "[ -d /data/data/$p ] && { mkdir -p /sdcard/A/samsung/$p; cp -rf /data/data/$p/shared_prefs /data/data/$p/databases /data/data/$p/files /sdcard/A/samsung/$p/ 2>/dev/null; }"
                        } + "; true")
                    }
                    Spacer(Modifier.height(6.dp))
                    NButton((if (L.en) "Apply to A" else "A'ya aktar") + " (${mapped.size})", Modifier.fillMaxWidth()) {
                        if (mapped.isNotEmpty()) {
                            su(mapped.joinToString("; ") { it.second.second })
                            report = mapped.joinToString("\n") { (app, pc) -> "$app · ${pc.first.key} = ${pc.first.value}" }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    NOutlined("Yedeği Samsung uygulamasına geri yükle", Modifier.fillMaxWidth()) {
                        su(SAMSUNG_PKGS.joinToString("; ") { (p, _) ->
                            "[ -d /sdcard/A/samsung/$p ] && [ -d /data/data/$p ] && { am force-stop $p; u=\$(stat -c %u /data/data/$p); " +
                                "cp -rf /sdcard/A/samsung/$p/* /data/data/$p/; chown -R \$u:\$u /data/data/$p; restorecon -R /data/data/$p; }"
                        } + "; true")
                    }
                }
                if (report.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(report, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        data?.forEach { a ->
            item(key = a.pkg) {
                val on = a.prefs.count { it.type == "boolean" && it.value == "true" }
                val off = a.prefs.count { it.type == "boolean" && it.value == "false" }
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable { open = if (open == a.pkg) null else a.pkg }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(a.name, fontFamily = Mono)
                        Text(if (!a.installed) tr("yüklü değil") else (if (L.en) "${a.prefs.size} entries · $on on · $off off" else "${a.prefs.size} kayıt · $on açık · $off kapalı"),
                            fontSize = 11.sp, color = if (a.installed) MaterialTheme.colorScheme.onSurfaceVariant else NRed)
                    }
                    Text(if (open == a.pkg) "−" else "+", fontFamily = Mono, fontSize = 20.sp)
                }
            }
            if (open == a.pkg) items(a.prefs, key = { a.pkg + it.file + it.key }) { p ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.key, style = MonoStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(p.file, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val v = when {
                        p.type == "boolean" && p.value == "true" -> tr("AÇIK")
                        p.type == "boolean" -> tr("KAPALI")
                        else -> p.value.take(24)
                    }
                    Text(v, fontFamily = Mono, fontSize = 12.sp, color = if (v == tr("AÇIK")) NRed else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
