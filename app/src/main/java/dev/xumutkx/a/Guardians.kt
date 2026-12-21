package dev.xumutkx.a

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

// ───────────────────────── THERMAL GUARDIAN (SemDeviceHealthManager + SdhmsSDK) ─────────────────────────

/** SdhmsSDK.setThermalControlFlag bitleri (Thermal Guardian'daki eşleme). */
val THERMAL_BITS = listOf(
    1 to "Isınınca CPU hızlandırmayı sınırla",
    2 to "Isınınca en yüksek parlaklığı düşür",
    4 to "Isınınca standart akıcılığa geç (60 Hz)",
    8 to "Veri kullanımı azken 5G'yi kapat",
)

@Composable
fun ThermalSection() {
    val scope = rememberCoroutineScope()
    var delta by remember { mutableStateOf<Int?>(null) }
    var supported by remember { mutableStateOf<Int?>(null) }
    var flags by remember { mutableStateOf<Int?>(null) }
    var temp by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val a = Bridge.run("sem", Bridge.HEALTH, "new", "getThermalThrottlingDelta")
        delta = a["result"]?.toIntOrNull(); err = a["ERR"]
        supported = Bridge.run("sem", Bridge.HEALTH, "new", "getSupportedThermalThrottlingDelta")["result"]?.toIntOrNull()
        flags = Bridge.run("sem", Bridge.SDHMS, "ctx", "getThermalControlFlag")["result"]?.toIntOrNull()
        while (true) {
            temp = Root.exec("dumpsys battery | grep -m1 temperature | awk '{print \$2/10\"°C\"}'; " +
                "for z in /sys/class/thermal/thermal_zone*; do t=\$(cat \$z/type 2>/dev/null); case \"\$t\" in *skin*|*SKIN*|*ap*|*AP*|*cpu*) echo \"\$t \$((\$(cat \$z/temp 2>/dev/null)/1000))°C\";; esac; done | head -6").out
            delay(3000)
        }
    }
    Label("Thermal Guardian")
    NCard {
        Text(tr("Sıcaklık"), style = MaterialTheme.typography.bodyLarge)
        Text(temp.ifBlank { "…" }, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        if (delta == null) {
            Hint(tr("Samsung cihaz sağlığı servisi bulunamadı (yalnızca One UI)."))
            err?.let { Text(it, style = MonoStyle, color = NRed) }
        } else {
            val range = (supported ?: 5).coerceIn(1, 10)
            Text(tr("Isıl eşik"), style = MaterialTheme.typography.bodyLarge)
            Hint(tr("Eksi: cihaz daha erken soğutulur. Artı: performans daha yüksek sıcaklığa kadar korunur."))
            PillRow {
                (-range..range).forEach { d ->
                    Pill(if (d > 0) "+$d°C" else if (d == 0) tr("Varsayılan") else "$d°C", delta == d) {
                        delta = d
                        scope.launch { Bridge.run("sem", Bridge.HEALTH, "new", "setThermalThrottlingDelta", "ctx:", "i:$d")["ERR"]?.let { err = it } }
                    }
                }
            }
        }
        flags?.let { f ->
            Spacer(Modifier.height(8.dp))
            THERMAL_BITS.forEach { (bit, title) ->
                SwitchRow(tr(title), null, f and bit != 0, Icons.Rounded.Thermostat) { on ->
                    val nf = if (on) (flags!! or bit) else (flags!! and bit.inv())
                    flags = nf
                    scope.launch { Bridge.run("sem", Bridge.SDHMS, "ctx", "setThermalControlFlag", "i:$nf")["ERR"]?.let { err = it } }
                }
            }
        }
    }
}

// ───────────────────────── MEMORY GUARDIAN (Chimera) ─────────────────────────

private const val CHIMERA = "content://com.android.server.chimera.provider/v1"

@Composable
fun MemorySection() {
    val scope = rememberCoroutineScope()
    val su = rememberSu()
    var mode by remember { mutableStateOf<String?>(null) }
    var supported by remember { mutableStateOf("") }
    var mem by remember { mutableStateOf("") }
    fun load() = scope.launch {
        val r = Root.exec("content query --uri $CHIMERA").out
        mode = Regex("CURRENT_MODE=([A-Za-z]+)").find(r)?.groupValues?.get(1)
        supported = Regex("SUPPORTED_MODE=([^,]+)").find(r)?.groupValues?.get(1) ?: ""
        mem = Root.exec("grep -E 'MemTotal|MemAvailable|Cached:|SwapTotal|SwapFree' /proc/meminfo | awk '{printf \"%-13s %6.0f MB\\n\", \$1, \$2/1024}'").out
    }
    LaunchedEffect(Unit) { load() }
    Label("Memory Guardian")
    NCard {
        Text(mem.ifBlank { "…" }, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Text(tr("Bellek modu"), style = MaterialTheme.typography.bodyLarge)
        if (mode == null) Hint(tr("Chimera bellek yöneticisi bulunamadı."))
        else {
            listOf(
                Triple("Default", "Varsayılan", "Cihazın varsayılan ayarı."),
                Triple("Conservative", "Hızlı geçiş", "Arka planda daha fazla uygulama tutulur, son haliyle açılır."),
                Triple("Aggressive", "Ön plandaki uygulamayı hızlandır", "Bellek düzenli temizlenir, ağır uygulamalar için yer açılır."),
            ).filter { it.first == "Default" || supported.isBlank() || supported.contains(it.first) }.forEach { (m, t, d) ->
                SwitchRow(tr(t), tr(d), mode == m, Icons.Rounded.Memory) {
                    val next = if (it) m else "Default"; mode = next; scope.launch { Root.exec("content update --uri $CHIMERA --bind MODE:s:$next"); load() }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        PillRow {
            Pill("Şimdi temizle") { su("am kill-all; sync; echo 3 > /proc/sys/vm/drop_caches"); scope.launch { delay(800); load() } }
            Pill("Tüm uygulamalara bellek kırp") { su("for p in \$(cmd package list packages -3 | cut -d: -f2); do am send-trim-memory \$p RUNNING_CRITICAL >/dev/null 2>&1; done; true") }
        }
    }
}

// ───────────────────────── MULTISTAR + NAVSTAR ─────────────────────────

/** MultiStar'ın JSON deposundaki boolean ayarlar. */
val MULTISTAR_BOOLS = listOf(
    "splitGuideViewEnabled" to "Bölünmüş ekran kılavuzu",
    "blockedFreeformMinimized" to "Açılır pencere küçültmeyi engelle",
    "multiFocus" to "Çoklu odak (iki pencere aynı anda aktif)",
    "useLetterbox" to "Letterbox kullan",
    "allowRotationWhenLandscape" to "Yataydayken döndürmeye izin ver",
    "ensureLaunchSplit" to "Her uygulamayı bölünmüş ekranda açılabilir yap",
    "dexHighResolutionExternalDisplay" to "DeX: harici ekranda yüksek çözünürlük",
    "flipshot" to "Flipshot",
    "autoHideStatusBar" to "Durum çubuğunu otomatik gizle",
    "autoHideNavigationBar" to "Gezinme çubuğunu otomatik gizle",
    "flexstarEnabled" to "FlexStar",
    "forceImmersiveMode" to "Tam ekranı zorla",
)

@Composable
fun MultiNavSection() {
    val ctx = LocalContext.current
    val su = rememberSu()
    val risky = rememberRisky()
    Label("MultiStar")
    NCard {
        SettingSwitch("Tüm uygulamalarda çoklu pencere", Ns.GLOBAL, "force_resizable_activities", icon = Icons.Rounded.VerticalSplit)
        SettingSwitch("Açılır pencere desteği", Ns.GLOBAL, "enable_freeform_support", icon = Icons.Rounded.PictureInPicture)
        SettingSwitch("Kamera deliğini doldur (UDC)", Ns.GLOBAL, "fill_udc_display_cutout", icon = Icons.Rounded.Circle)
        SettingSwitch("MultiStar ana anahtar", Ns.SECURE, "multistar_master_setting", icon = Icons.Rounded.Star)
        val json = remember { runCatching { JSONObject(ctx.readSetting(Ns.SECURE, "multistar_setting_json_repository") ?: "") }.getOrNull() }
        val settings = remember { json?.optJSONObject("settings") ?: JSONObject() }
        Hint(tr("Aşağıdakiler MultiStar'ın kendi ayar deposuna yazılır. MultiStar eklentisi yüklüyken etkili olur."))
        MULTISTAR_BOOLS.forEach { (k, t) ->
            var v by remember { mutableStateOf(settings.optBoolean(k, false)) }
            SwitchRow(tr(t), k, v, Icons.Rounded.Dashboard) {
                v = it; settings.put(k, it)
                val root = (json ?: JSONObject().put("version", 1)).put("settings", settings)
                val cmd = put(Ns.SECURE, "multistar_setting_json_repository", root.toString().replace("'", ""))
                if (it && k in setOf("autoHideStatusBar", "autoHideNavigationBar", "forceImmersiveMode")) {
                    val old = JSONObject(root.toString()).apply { getJSONObject("settings").put(k, false) }
                    risky(cmd, put(Ns.SECURE, "multistar_setting_json_repository", old.toString().replace("'", "")))
                } else su(cmd)
            }
        }
    }
    Label("NavStar")
    NCard {
        var immersive by remember { mutableStateOf(ctx.readSetting(Ns.GLOBAL, "policy_control") ?: "") }
        listOf("" to "Normal", "immersive.navigation=*" to "Gezinme çubuğunu gizle", "immersive.status=*" to "Durum çubuğunu gizle", "immersive.full=*" to "Tam ekran").forEach { (v, t) ->
            SwitchRow(tr(t), null, immersive == v, Icons.Rounded.Fullscreen) {
                val next = if (it) v else ""
                immersive = next
                if (next.isEmpty()) su(del(Ns.GLOBAL, "policy_control"))
                else risky(put(Ns.GLOBAL, "policy_control", next), del(Ns.GLOBAL, "policy_control"))
            }
        }
        NOutlined("Gezinme ve durum çubuğunu geri getir", Modifier.fillMaxWidth()) { immersive = ""; su(PANIC_CMD) }
        SettingSwitch("Gezinme tuş sırası: geri sağda", Ns.SECURE, "navigationbar_key_order", on = "1", off = "0", icon = Icons.Rounded.SwapHoriz)
    }
}
