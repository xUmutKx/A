package dev.xumutkx.a

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ───────────────────────── THEME (Theme Park / Hex) ─────────────────────────
val SEEDS = listOf(
    "000000", "FFFFFF", "D71921", "FF6D00", "FFC400", "00C853",
    "00B8D4", "2962FF", "6200EA", "C51162", "795548", "607D8B",
)
val STYLES = listOf("TONAL_SPOT", "VIBRANT", "EXPRESSIVE", "SPRITZ", "RAINBOW", "FRUIT_SALAD", "MONOCHROMATIC", "NEUTRAL")

data class Overlay(val pkg: String, val target: String, val enabled: Boolean)

@Composable
fun ThemeScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    val scope = rememberCoroutineScope()
    var seed by remember { mutableStateOf("D71921") }
    var style by remember { mutableStateOf("TONAL_SPOT") }
    var overlays by remember { mutableStateOf<List<Overlay>>(emptyList()) }
    var q by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    fun load() = scope.launch {
        loading = true
        val r = Root.exec("cmd overlay list")
        val list = mutableListOf<Overlay>()
        var target = ""
        r.out.lineSequence().forEach { l ->
            val t = l.trim()
            when {
                t.startsWith("[x]") -> list += Overlay(t.substring(3).trim(), target, true)
                t.startsWith("[ ]") -> list += Overlay(t.substring(3).trim(), target, false)
                t.startsWith("---") || t.isEmpty() -> {}
                !t.startsWith("[") -> target = t
            }
        }
        overlays = list; loading = false
    }
    LaunchedEffect(Unit) { load() }

    val filtered = remember(overlays, q) { overlays.filter { q.isBlank() || it.pkg.contains(q, true) || it.target.contains(q, true) } }

    LazyColumn(Modifier.fillMaxSize(), state = rememberKeptList("theme"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
        item {
            Label(tr("Monet · sistem paleti"))
            NCard {
                PillRow {
                    SEEDS.forEach { c ->
                        val col = Color(("FF$c").toLong(16))
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(col)
                                .border(if (seed == c) 3.dp else 1.dp, if (seed == c) NRed else MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { seed = c }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                PillRow { STYLES.forEach { s -> Pill(s.lowercase().replace('_', ' '), style == s) { style = s } } }
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NButton(tr("Uygula"), Modifier.weight(1f)) {
                        val json = """{"android.theme.customization.system_palette":"$seed","android.theme.customization.accent_color":"$seed","android.theme.customization.theme_style":"$style","android.theme.customization.color_source":"preset"}"""
                        su(put(Ns.SECURE, "theme_customization_overlay_packages", json))
                    }
                    NOutlined(tr("Duvar kâğıdı"), Modifier.weight(1f)) { su(del(Ns.SECURE, "theme_customization_overlay_packages")) }
                }
                Spacer(Modifier.height(6.dp))
                Text(tr("AOSP/Pixel tabanlı ROM'larda çalışır. One UI için overlay listesinden tema paketlerini aç."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HexSection()
            PanelColorsSection()
            AppIconSection()
            IconEditorSection()
            Label(tr("Yazı · mod"))
            NCard {
                val fs = ctx.readSetting(Ns.SYSTEM, "font_scale")?.toFloatOrNull() ?: 1f
                ValueSlider(tr("Yazı boyutu"), fs, 0.8f..1.6f, steps = 7, fmt = { "%.2fx".format(it) }, onChange = {}) {
                    su(put(Ns.SYSTEM, "font_scale", "%.2f".format(java.util.Locale.US, it)))
                }
                Spacer(Modifier.height(6.dp))
                PillRow {
                    Pill(tr("Koyu mod")) { su("cmd uimode night yes") }
                    Pill(tr("Açık mod")) { su("cmd uimode night no") }
                    Pill(tr("Otomatik")) { su("cmd uimode night auto") }
                }
            }
            Label((if (L.en) "Overlay manager" else "Overlay yöneticisi") + " (${overlays.count { it.enabled }}/${overlays.size})")
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Ara…")) }, singleLine = true,
                colors = nFieldColors(), textStyle = MonoStyle, shape = RoundedCornerShape(18.dp))
            Spacer(Modifier.height(8.dp))
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = NRed, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        }
        items(filtered, key = { it.pkg }) { o ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(o.pkg, style = MonoStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(o.target, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Switch(o.enabled, { on ->
                    overlays = overlays.map { if (it.pkg == o.pkg) it.copy(enabled = on) else it }
                    su("cmd overlay ${if (on) "enable" else "disable"} ${o.pkg}")
                }, colors = nSwitchColors())
            }
        }
    }
}

// ───────────────────────── APPS (Home Up) ─────────────────────────
object AllApps { @Volatile var list: List<AppRow>? = null }

data class AppRow(val label: String, val pkg: String, val system: Boolean, val enabled: Boolean)

@Composable
fun AppsScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    var apps by remember { mutableStateOf(AllApps.list) }
    var q by rememberSaveable { mutableStateOf("") }
    var showSys by remember { mutableStateOf(false) }
    var onlyFrozen by remember { mutableStateOf(false) }
    var sel by remember { mutableStateOf<AppRow?>(null) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.getInstalledApplications(PackageManager.MATCH_DISABLED_COMPONENTS).map {
                AppRow(it.loadLabel(pm).toString(), it.packageName, (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0, it.enabled)
            }.sortedBy { it.label.lowercase() }
        }
        AllApps.list = apps
    }
    val list = remember(apps, q, showSys, onlyFrozen) {
        apps.orEmpty().filter {
            (showSys || !it.system) && (!onlyFrozen || !it.enabled) &&
                (q.isBlank() || it.label.contains(q, true) || it.pkg.contains(q, true))
        }
    }

    fun update(pkg: String, en: Boolean) { apps = apps?.map { if (it.pkg == pkg) it.copy(enabled = en) else it } }

    LazyColumn(Modifier.fillMaxSize(), state = rememberKeptList("apps"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
        item {
            HomeUpGestures()
            Label("Uygulamalar")
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Uygulama ara…")) }, singleLine = true,
                colors = nFieldColors(), textStyle = MonoStyle, shape = RoundedCornerShape(18.dp))
            Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(tr("Sistem"), showSys) { showSys = !showSys }
                Pill(tr("Dondurulmuş"), onlyFrozen) { onlyFrozen = !onlyFrozen }
                Pill(tr("Önbelleği temizle")) { su("pm trim-caches 999G") }
            }
            if (apps == null) LinearProgressIndicator(Modifier.fillMaxWidth(), color = NRed, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        }
        items(list, key = { it.pkg }) { a ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer).clickable { sel = a }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(a.label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (a.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(a.pkg, style = MonoStyle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!a.enabled) Text(tr("DONDU"), fontFamily = Mono, fontSize = 11.sp, color = NRed)
            }
        }
    }

    sel?.let { a ->
        var ask by remember(a) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { sel = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(a.label, fontFamily = Mono) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(a.pkg, style = MonoStyle)
                    NButton(if (a.enabled) tr("Dondur") else tr("Çöz"), Modifier.fillMaxWidth()) {
                        if (a.enabled) su("pm disable-user --user 0 ${a.pkg}") else su("pm enable ${a.pkg}")
                        update(a.pkg, !a.enabled); sel = null
                    }
                    NOutlined("Zorla durdur", Modifier.fillMaxWidth()) { su("am force-stop ${a.pkg}"); sel = null }
                    NOutlined("Önbelleği sil", Modifier.fillMaxWidth()) { su("rm -rf /data/data/${a.pkg}/cache/* /data/data/${a.pkg}/code_cache/*"); sel = null }
                    NButton("Verileri sil", Modifier.fillMaxWidth(), danger = true) { ask = true }
                }
            },
            confirmButton = { TextButton({ sel = null }) { Text(tr("KAPAT"), fontFamily = Mono, color = MaterialTheme.colorScheme.onSurface) } },
        )
        if (ask) Confirm(tr("Verileri sil"), if (L.en) "All data of ${a.label} will be deleted. This can't be undone." else "${a.label} uygulamasının tüm verileri silinecek. Geri alınamaz.",
            onYes = { su("pm clear ${a.pkg}"); sel = null }, onDismiss = { ask = false })
    }
}

// ───────────────────────── SHELL ─────────────────────────
@Composable
fun ShellScreen() {
    var cmd by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        PillRow {
            listOf("getprop ro.product.model", "uptime", "df -h /data", "dumpsys battery", "cmd overlay list | head -40").forEach { c ->
                Pill(c.substringBefore(' ')) { cmd = c }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(cmd, { cmd = it }, Modifier.fillMaxWidth(), placeholder = { Text(tr("# komut")) },
            colors = nFieldColors(), textStyle = MonoStyle, shape = RoundedCornerShape(18.dp))
        NButton(if (busy) "…" else tr("Çalıştır"), Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            if (cmd.isBlank() || busy) return@NButton
            busy = true
            scope.launch {
                val r = Root.exec(cmd)
                out = "$ $cmd  [${r.code}]\n" + r.out + (if (r.err.isNotBlank()) "\n" + r.err else "") + "\n\n" + out
                busy = false
            }
        }
        NCard(Modifier.weight(1f)) {
            SelectionContainer(Modifier.verticalScroll(rememberScrollState())) {
                Text(out.ifBlank { tr("Çıktı burada görünür.") }, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun HomeUpGestures() {
    val ctx = LocalContext.current
    val su = rememberSu()
    Label(tr("Hareketler"))
    NCard {
        PillRow {
            Pill(tr("Hareket gezinme")) { su("cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural; " + put(Ns.SECURE, "navigation_mode", "2")) }
            Pill(tr("3 tuş")) { su("cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.threebutton; " + put(Ns.SECURE, "navigation_mode", "0")) }
        }
        Spacer(Modifier.height(6.dp))
        SettingSwitch(tr("Hareket ipucu çubuğu (Samsung)"), Ns.GLOBAL, "navigation_bar_gesture_hint", icon = Icons.Rounded.HorizontalRule)
        SettingSwitch(tr("Tam ekranda hareketler (Samsung)"), Ns.GLOBAL, "navigation_bar_gesture_while_hidden", icon = Icons.Rounded.Fullscreen)
        SettingSwitch(tr("Klavye gizle butonu (Samsung)"), Ns.GLOBAL, "navigation_bar_button_to_hide_keyboard", icon = Icons.Rounded.KeyboardHide)
        listOf("back_gesture_inset_scale_left" to tr("Sol geri hassasiyeti"), "back_gesture_inset_scale_right" to tr("Sağ geri hassasiyeti")).forEach { (k, n) ->
            val cur = ctx.readSetting(Ns.SECURE, k)?.toFloatOrNull() ?: 1f
            ValueSlider(n, cur, 0.5f..2.5f, steps = 7, fmt = { "%.2fx".format(it) }, onChange = {}) { su(put(Ns.SECURE, k, "%.2f".format(java.util.Locale.US, it))) }
        }
    }
    Label(tr("Görev · bellek"))
    NCard {
        PillRow {
            Pill(tr("Arka planı temizle")) { su("am kill-all") }
            Pill(tr("Önbellekleri temizle")) { su("pm trim-caches 999G") }
            Pill(tr("Launcher'ı yenile")) { su("am force-stop com.sec.android.app.launcher; am force-stop com.google.android.apps.nexuslauncher; true") }
        }
    }
}
