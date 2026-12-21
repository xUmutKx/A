package dev.xumutkx.a

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// ───────────────────────── DISPLAY ─────────────────────────
@Composable
fun DisplayScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    val modes = remember {
        val d = if (Build.VERSION.SDK_INT >= 30) ctx.display else null
        (d?.supportedModes?.map { it.refreshRate.roundToInt() }?.distinct()?.sorted() ?: listOf(60, 90, 120))
    }
    var peak by remember { mutableStateOf(ctx.readSetting(Ns.SYSTEM, "peak_refresh_rate")?.toFloatOrNull()?.roundToInt()) }

    Label("Yenileme hızı")
    NCard {
        PillRow {
            modes.forEach { hz ->
                Pill("$hz Hz", peak == hz) {
                    peak = hz
                    su("${put(Ns.SYSTEM, "peak_refresh_rate", "$hz.0")}; ${put(Ns.SYSTEM, "min_refresh_rate", "$hz.0")}")
                }
            }
            Pill("Adaptif", peak == -1) {
                peak = -1
                su("${put(Ns.SYSTEM, "peak_refresh_rate", "${modes.max()}.0")}; ${put(Ns.SYSTEM, "min_refresh_rate", "0.0")}; ${put(Ns.SECURE, "refresh_rate_mode", "1")}")
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Samsung: refresh_rate_mode da ayarlanır. Hızlı ayarlara “Hz” kutucuğu eklenebilir.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Label("Çözünürlük · DPI")
    var info by remember { mutableStateOf("") }
    val suInfo = rememberSu(quiet = true) { info = (it.out + "\n").trim() }
    LaunchedEffect(Unit) { suInfo("wm size; wm density") }
    var w by remember { mutableStateOf("") }
    var h by remember { mutableStateOf("") }
    var dpi by remember { mutableStateOf("") }
    NCard {
        if (info.isNotBlank()) Text(info, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("Genişlik", w, Modifier.weight(1f)) { w = it }
            NumField("Yükseklik", h, Modifier.weight(1f)) { h = it }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton("Uygula", Modifier.weight(1f)) { if (w.isNotBlank() && h.isNotBlank()) su("wm size ${w}x$h") }
            NOutlined("Sıfırla", Modifier.weight(1f)) { su("wm size reset") }
        }
        Spacer(Modifier.height(12.dp))
        NumField("DPI", dpi, Modifier.fillMaxWidth()) { dpi = it }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton("Uygula", Modifier.weight(1f)) { if (dpi.isNotBlank()) su("wm density $dpi") }
            NOutlined("Sıfırla", Modifier.weight(1f)) { su("wm density reset") }
        }
    }

    Label("Animasyon")
    NCard {
        val cur = ctx.readSetting(Ns.GLOBAL, "window_animation_scale")?.toFloatOrNull() ?: 1f
        ValueSlider("Animasyon ölçeği", cur, 0f..2f, steps = 7, fmt = { "%.2fx".format(it) }, onChange = {}) { v ->
            val s = "%.2f".format(java.util.Locale.US, v)
            su(listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale").joinToString("; ") { put(Ns.GLOBAL, it, s) })
        }
    }

    Label("Ekran")
    NCard {
        val to = ctx.readSetting(Ns.SYSTEM, "screen_off_timeout")?.toIntOrNull() ?: 30000
        Text("Ekran zaman aşımı", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        var sel by remember { mutableIntStateOf(to) }
        PillRow {
            listOf(15 to "15s", 30 to "30s", 60 to "1dk", 300 to "5dk", 600 to "10dk", 1800 to "30dk").forEach { (s, l) ->
                Pill(l, sel == s * 1000) { sel = s * 1000; su(put(Ns.SYSTEM, "screen_off_timeout", "${s * 1000}")) }
            }
        }
        Spacer(Modifier.height(8.dp))
        SettingSwitch("Dokunuşları göster", Ns.SYSTEM, "show_touches")
        SettingSwitch("İşaretçi konumu", Ns.SYSTEM, "pointer_location")
        SettingSwitch("Şarjda uyanık kal", Ns.GLOBAL, "stay_on_while_plugged_in", on = "7")
        SettingSwitch("Ekstra karartma", Ns.SECURE, "reduce_bright_colors_activated", sub = "Android 12+")
    }
}

@Composable
fun NumField(label: String, v: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(v, { s -> onChange(s.filter { it.isDigit() }) }, modifier, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = nFieldColors(), textStyle = MonoStyle)
}

// ───────────────────────── SOUND ─────────────────────────
@Composable
fun SoundScreen() {
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val su = rememberSu()
    Label("Ses seviyeleri")
    NCard {
        listOf(
            AudioManager.STREAM_MUSIC to "Medya", AudioManager.STREAM_RING to "Zil",
            AudioManager.STREAM_NOTIFICATION to "Bildirim", AudioManager.STREAM_ALARM to "Alarm",
            AudioManager.STREAM_VOICE_CALL to "Arama", AudioManager.STREAM_SYSTEM to "Sistem",
        ).forEach { (s, name) ->
            val max = am.getStreamMaxVolume(s)
            ValueSlider(name, am.getStreamVolume(s).toFloat(), 0f..max.toFloat(), steps = (max - 1).coerceAtLeast(0),
                fmt = { "${it.roundToInt()}/$max" }, onChange = {
                    try { am.setStreamVolume(s, it.roundToInt(), 0) } catch (_: Exception) {}
                }, onDone = {})
        }
    }

    Label("Ses adımı")
    var steps by remember { mutableStateOf("") }
    NCard {
        Text("Medya ses adım sayısı (varsayılan 15). resetprop ile, yeniden başlatma gerekir.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        PillRow {
            listOf("15", "30", "50", "100").forEach { n -> Pill(n, steps == n) { steps = n } }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton("Uygula", Modifier.weight(1f)) {
                if (steps.isNotBlank()) su(Root.prop("ro.config.media_vol_steps", steps) + "; " + Root.prop("ro.config.vc_call_vol_steps", (steps.toInt() / 2).coerceIn(5, 30).toString()))
            }
            NOutlined("Kalıcı yap", Modifier.weight(1f)) {
                if (steps.isNotBlank()) su("mkdir -p /data/adb/service.d && echo 'resetprop ro.config.media_vol_steps $steps' > /data/adb/service.d/a_volsteps.sh && chmod 755 /data/adb/service.d/a_volsteps.sh")
            }
        }
    }

    Label("Erişilebilirlik")
    NCard {
        SettingSwitch("Mono ses", Ns.SYSTEM, "master_mono")
        val bal = ctx.readSetting(Ns.SYSTEM, "master_balance")?.toFloatOrNull() ?: 0f
        ValueSlider("Sol / Sağ denge", bal, -1f..1f, steps = 19, fmt = { "%+.1f".format(it) }, onChange = {}) {
            su(put(Ns.SYSTEM, "master_balance", "%.2f".format(java.util.Locale.US, it)))
        }
        SettingSwitch("Dokunma sesleri", Ns.SYSTEM, "sound_effects_enabled")
        SettingSwitch("Dokunmatik titreşim", Ns.SYSTEM, "haptic_feedback_enabled")
        SettingSwitch("Şarj sesi", Ns.GLOBAL, "charging_sounds_enabled")
    }
}

// ───────────────────────── CAMERA ─────────────────────────
@Composable
fun CameraScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    Label("Deklanşör")
    NCard {
        SettingSwitch("Deklanşör sesini zorla (Samsung)", Ns.SYSTEM, "csc_pref_camera_forced_shuttersound_key", sub = "Kapalı = sessiz çekim")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton("Sessiz yap", Modifier.weight(1f)) {
                su(put(Ns.SYSTEM, "csc_pref_camera_forced_shuttersound_key", "0") + "; " + Root.prop("ro.camera.sound.forced", "0") + "; " + Root.prop("audio.camerasound.force", "false"))
            }
            NOutlined("Sesli yap", Modifier.weight(1f)) {
                su(put(Ns.SYSTEM, "csc_pref_camera_forced_shuttersound_key", "1") + "; " + Root.prop("ro.camera.sound.forced", "1"))
            }
        }
    }
    Label("Camera2 / HAL3")
    NCard {
        Text("GCam vb. için HAL3 bayraklarını açar (cihaza göre etkisi değişir).",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        NButton("HAL3 aç", Modifier.fillMaxWidth()) {
            su(listOf("persist.camera.HAL3.enabled", "persist.vendor.camera.HAL3.enabled", "persist.camera.eis.enable").joinToString("; ") { Root.prop(it, "1") })
        }
        Spacer(Modifier.height(6.dp))
        NOutlined("Kamera servisini yeniden başlat", Modifier.fillMaxWidth()) { su("pkill -f cameraserver; killall cameraserver 2>/dev/null; true") }
    }
    Label("Kameralar")
    val cams = remember {
        try {
            val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.cameraIdList.map { id ->
                val c = cm.getCameraCharacteristics(id)
                val face = when (c.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_FRONT -> "ÖN"; CameraCharacteristics.LENS_FACING_BACK -> "ARKA"; else -> "HARİCİ"
                }
                val lvl = when (c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
                    else -> "EXTERNAL"
                }
                val px = c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                val mp = if (px != null) "%.1f MP".format(px.width * px.height / 1_000_000f) else "?"
                val f = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()?.let { "%.1fmm".format(it) } ?: ""
                "#$id  $face  $lvl  $mp  $f"
            }
        } catch (e: Exception) { listOf("Okunamadı: ${e.message}") }
    }
    NCard { cams.forEach { Text(it, style = MonoStyle, modifier = Modifier.padding(vertical = 3.dp)) } }
}

// ───────────────────────── QUICKSTAR ─────────────────────────
val SB_ICONS = listOf(
    "wifi" to "Wi‑Fi", "mobile" to "Mobil", "airplane" to "Uçak", "bluetooth" to "Bluetooth",
    "alarm_clock" to "Alarm", "volume" to "Ses", "zen" to "RAHATSIZ ETME", "nfc" to "NFC",
    "rotate" to "Döndürme", "headset" to "Kulaklık", "location" to "Konum", "hotspot" to "Hotspot",
    "vpn" to "VPN", "cast" to "Yayın", "data_saver" to "Veri tasarrufu", "ethernet" to "Ethernet",
    "battery" to "Pil", "clock" to "Saat",
)

@Composable
fun QuickScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    val hidden = remember {
        mutableStateListOf<String>().apply { addAll((ctx.readSetting(Ns.SECURE, "icon_blacklist") ?: "").split(",").filter { it.isNotBlank() }) }
    }
    Label("Durum çubuğu ikonları")
    NCard {
        Text("Seçili olanlar gizlenir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        PillRow {
            SB_ICONS.forEach { (k, n) ->
                Pill(n, k in hidden) { if (k in hidden) hidden.remove(k) else hidden.add(k) }
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton("Uygula", Modifier.weight(1f)) {
                su(if (hidden.isEmpty()) del(Ns.SECURE, "icon_blacklist") else put(Ns.SECURE, "icon_blacklist", hidden.joinToString(",")))
            }
            NOutlined("Hepsini göster", Modifier.weight(1f)) { hidden.clear(); su(del(Ns.SECURE, "icon_blacklist")) }
        }
    }
    Label("Saat · Pil")
    NCard {
        SettingSwitch("Saniyeyi göster", Ns.SECURE, "clock_seconds")
        SettingSwitch("Pil yüzdesi", Ns.SYSTEM, "status_bar_show_battery_percent")
        SettingSwitch("Ağ hızı (Samsung)", Ns.SYSTEM, "show_network_speed")
        SettingSwitch("Bildirim ikonlarını göster (Samsung)", Ns.SYSTEM, "status_bar_show_notification_icon")
    }
    Label("Hızlı ayarlar")
    NCard {
        Text("Panelleri aç / SystemUI'yi yenile", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        PillRow {
            Pill("Bildirimler") { su("cmd statusbar expand-notifications") }
            Pill("Hızlı ayarlar") { su("cmd statusbar expand-settings") }
            Pill("Kapat") { su("cmd statusbar collapse") }
            Pill("SystemUI yenile") { su("pkill -f com.android.systemui") }
        }
    }
}

// ───────────────────────── REGISTAR ─────────────────────────
data class Act(val name: String, val cmd: String, val danger: Boolean = false)

val ACTIONS = listOf(
    Act("Yeniden başlat", "svc power reboot || reboot", true),
    Act("Hızlı yeniden başlat", "setprop ctl.restart zygote", true),
    Act("Recovery", "reboot recovery", true),
    Act("Bootloader", "reboot bootloader", true),
    Act("Download modu (Samsung)", "reboot download", true),
    Act("Kapat", "reboot -p", true),
    Act("SystemUI yenile", "pkill -f com.android.systemui"),
    Act("Ekranı kilitle", "input keyevent 223"),
    Act("Ekran görüntüsü", "input keyevent 120"),
    Act("Son uygulamalar", "input keyevent 187"),
    Act("Asistan", "input keyevent 219"),
    Act("Ses paneli", "input keyevent 164; input keyevent 164"),
)

@Composable
fun RegiScreen() {
    val su = rememberSu()
    var ask by remember { mutableStateOf<Act?>(null) }
    Label("Güç")
    NCard {
        ACTIONS.filter { it.danger }.forEach { a ->
            NOutlined(a.name, Modifier.fillMaxWidth().padding(vertical = 3.dp)) { ask = a }
        }
    }
    Label("Aksiyonlar")
    NCard {
        PillRow { ACTIONS.filter { !it.danger }.forEach { a -> Pill(a.name) { su(a.cmd) } } }
    }
    Label("Geri dokunma / tuşlar")
    NCard {
        SettingSwitch("Çift dokunarak uyandır", Ns.SECURE, "double_tap_to_wake")
        SettingSwitch("Kaldırınca uyandır", Ns.SECURE, "wake_gesture_enabled")
        SettingSwitch("Kamera: güç tuşuna 2 kez", Ns.SECURE, "camera_double_tap_power_gesture_disabled", on = "0", off = "1")
        SettingSwitch("Hareket: sessize almak için çevir", Ns.SYSTEM, "flip_to_mute_enabled")
    }
    ask?.let { a -> Confirm(a.name, "Bu işlem cihazı etkiler. Devam?", onYes = { su(a.cmd) }, onDismiss = { ask = null }) }
}
