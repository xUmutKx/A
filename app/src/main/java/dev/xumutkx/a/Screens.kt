package dev.xumutkx.a

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.audiofx.Equalizer
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt

private fun f2(v: Float) = "%.2f".format(Locale.US, v)

// ───────────────────────── DISPLAY ASSISTANT ─────────────────────────
@Composable
fun DisplayScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    val modes = remember {
        val d = if (Build.VERSION.SDK_INT >= 30) ctx.display else null
        d?.supportedModes?.map { it.refreshRate.roundToInt() }?.distinct()?.sorted() ?: listOf(60, 90, 120)
    }
    var peak by remember { mutableStateOf(ctx.readSetting(Ns.SYSTEM, "peak_refresh_rate")?.toFloatOrNull()?.roundToInt()) }

    Label("Yenileme hızı")
    NCard {
        PillRow {
            modes.forEach { hz ->
                Pill("$hz Hz", peak == hz) {
                    peak = hz
                    su("${put(Ns.SYSTEM, "peak_refresh_rate", "$hz.0")}; ${put(Ns.SYSTEM, "min_refresh_rate", "$hz.0")}; ${put(Ns.SECURE, "refresh_rate_mode", if (hz > 60) "2" else "0")}")
                }
            }
            Pill("Adaptif", peak == -1) {
                peak = -1
                su("${put(Ns.SYSTEM, "peak_refresh_rate", "${modes.max()}.0")}; ${put(Ns.SYSTEM, "min_refresh_rate", "0.0")}; ${put(Ns.SECURE, "refresh_rate_mode", "1")}")
            }
        }
        Hint("Uygulama başına Hz için “Uygulama kuralları” modülünü kullan. Hızlı ayarlara “Hz” kutucuğunu ekleyebilirsin.")
    }

    Label("Ekran zaman aşımı")
    NCard {
        val to = ctx.readSetting(Ns.SYSTEM, "screen_off_timeout")?.toIntOrNull() ?: 30000
        var sel by remember { mutableIntStateOf(to) }
        PillRow {
            listOf(15 to "15 sn", 30 to "30 sn", 60 to "1 dk", 120 to "2 dk", 300 to "5 dk", 600 to "10 dk", 1800 to "30 dk", 86400 to "∞").forEach { (s, l) ->
                Pill(l, sel == s * 1000) { sel = s * 1000; su(put(Ns.SYSTEM, "screen_off_timeout", "${s * 1000}")) }
            }
        }
        Spacer(Modifier.height(6.dp))
        FlagSwitch("Ekranı açık tut", "keep_on_global", "Erişilebilirlik servisiyle, her uygulamada", Icons.Rounded.WbSunny) { AService.instance?.keepOn(it) }
        var cur by remember { mutableStateOf(false) }
        SwitchRow("Ekran perdesi", "Ekran kararır, dokunmatik çalışmaya devam eder", cur, Icons.Rounded.Contrast) { cur = it; AService.setCurtain(it) }
    }

    Label("Parlaklık")
    NCard {
        SettingSwitch("Uyarlanabilir parlaklık", Ns.SYSTEM, "screen_brightness_mode", icon = Icons.Rounded.BrightnessAuto)
        SettingSwitch("Ekstra karartma", Ns.SECURE, "reduce_bright_colors_activated", "Android 12+", icon = Icons.Rounded.BrightnessLow)
        val lvl = ctx.readSetting(Ns.SECURE, "reduce_bright_colors_level")?.toFloatOrNull() ?: 30f
        ValueSlider("Karartma yoğunluğu", lvl, 0f..100f, fmt = { "${it.roundToInt()}%" }, onChange = {}) { su(put(Ns.SECURE, "reduce_bright_colors_level", "${it.roundToInt()}")) }
        val br = ctx.readSetting(Ns.SYSTEM, "screen_brightness")?.toFloatOrNull() ?: 128f
        ValueSlider("Parlaklık (ham)", br, 1f..255f, fmt = { "${it.roundToInt()}" }, onChange = {}) { su(put(Ns.SYSTEM, "screen_brightness", "${it.roundToInt()}")) }
    }

    Label("Çözünürlük · DPI")
    var info by remember { mutableStateOf("") }
    var phys by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val suInfo = rememberSu(quiet = true) { r ->
        info = r.out
        Regex("Physical size: (\\d+)x(\\d+)").find(r.out)?.let { phys = it.groupValues[1].toInt() to it.groupValues[2].toInt() }
    }
    LaunchedEffect(Unit) { suInfo("wm size; wm density") }
    var w by remember { mutableStateOf("") }
    var h by remember { mutableStateOf("") }
    var dpi by remember { mutableStateOf("") }
    NCard {
        if (info.isNotBlank()) Text(info, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        phys?.let { (pw, ph) ->
            Spacer(Modifier.height(8.dp))
            PillRow {
                listOf(1f to "Tam", 0.75f to "%75", 2f / 3 to "%66", 0.5f to "%50").forEach { (k, l) ->
                    Pill(l) { su(if (k == 1f) "wm size reset" else "wm size ${(pw * k).roundToInt()}x${(ph * k).roundToInt()}") }
                }
            }
        }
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
        listOf("window_animation_scale" to "Pencere", "transition_animation_scale" to "Geçiş", "animator_duration_scale" to "Animatör").forEach { (k, n) ->
            val cur = ctx.readSetting(Ns.GLOBAL, k)?.toFloatOrNull() ?: 1f
            ValueSlider(n, cur, 0f..2f, steps = 7, fmt = { "${f2(it)}x" }, onChange = {}) { su(put(Ns.GLOBAL, k, f2(it))) }
        }
        SettingSwitch("Animasyonları kaldır", Ns.SECURE, "accessibility_disable_animations", icon = Icons.Rounded.Animation)
    }

    Label("Diğer")
    NCard {
        SettingSwitch("Always On Display (Samsung)", Ns.SYSTEM, "aod_mode", icon = Icons.Rounded.AccessTime)
        SettingSwitch("Dokunma hassasiyeti (Samsung)", Ns.SYSTEM, "auto_adjust_touch", icon = Icons.Rounded.PanTool)
        SettingSwitch("Tek el modu (Samsung)", Ns.SYSTEM, "any_screen_enabled", icon = Icons.Rounded.BackHand)
        SettingSwitch("Dokunuşları göster", Ns.SYSTEM, "show_touches", icon = Icons.Rounded.Fingerprint)
        SettingSwitch("İşaretçi konumu", Ns.SYSTEM, "pointer_location", icon = Icons.Rounded.MyLocation)
        SettingSwitch("Şarjda uyanık kal", Ns.GLOBAL, "stay_on_while_plugged_in", on = "7", icon = Icons.Rounded.Power)
        SettingSwitch("Otomatik döndürme", Ns.SYSTEM, "accelerometer_rotation", icon = Icons.Rounded.ScreenRotation)
    }
}

@Composable
fun NumField(label: String, v: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(v, { s -> onChange(s.filter { it.isDigit() }) }, modifier, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = nFieldColors(), textStyle = MonoStyle)
}

// ───────────────────────── SOUND ASSISTANT ─────────────────────────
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
                fmt = { "${it.roundToInt()}/$max" }, onChange = { runCatching { am.setStreamVolume(s, it.roundToInt(), 0) } }, onDone = {})
        }
    }

    Label("Ekolayzır")
    EqCard()

    Label("Ses tuşları")
    NCard {
        SettingSwitch("Ses tuşları yalnızca medyayı ayarlasın (Samsung)", Ns.SYSTEM, "adjust_media_volume_only", icon = Icons.AutoMirrored.Rounded.VolumeUp)
        FlagSwitch("Uzun bas: sonraki / önceki parça", "vol_music", "Ekran açıkken. Servis gerekir.", Icons.Rounded.SkipNext)
        FlagSwitch("Sadece müzik çalarken", "vol_music_only_playing", null, Icons.Rounded.MusicNote)
    }

    Label("Gelişmiş ses adımı")
    var steps by remember { mutableStateOf("") }
    NCard {
        Hint("Medya ses adım sayısı (varsayılan 15). resetprop ile uygulanır, yeniden başlatma gerekir.")
        PillRow { listOf("15", "25", "30", "50", "75", "100", "150").forEach { n -> Pill(n, steps == n) { steps = n } } }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton("Uygula", Modifier.weight(1f)) { if (steps.isNotBlank()) su(Root.prop("ro.config.media_vol_steps", steps)) }
            NOutlined("Açılışta uygula", Modifier.weight(1f)) {
                if (steps.isNotBlank()) su("mkdir -p /data/adb/service.d && printf '#!/system/bin/sh\\nresetprop ro.config.media_vol_steps $steps\\n' > /data/adb/service.d/a_volsteps.sh && chmod 755 /data/adb/service.d/a_volsteps.sh")
            }
        }
    }

    Label("Erişilebilirlik · efektler")
    NCard {
        SettingSwitch("Mono ses", Ns.SYSTEM, "master_mono", icon = Icons.Rounded.SpatialAudioOff)
        val bal = ctx.readSetting(Ns.SYSTEM, "master_balance")?.toFloatOrNull() ?: 0f
        ValueSlider("Sol / Sağ denge", bal, -1f..1f, steps = 19, fmt = { "%+.1f".format(it) }, onChange = {}) { su(put(Ns.SYSTEM, "master_balance", f2(it))) }
        SettingSwitch("Dokunma sesleri", Ns.SYSTEM, "sound_effects_enabled", icon = Icons.Rounded.TouchApp)
        SettingSwitch("Dokunmatik titreşim", Ns.SYSTEM, "haptic_feedback_enabled", icon = Icons.Rounded.Vibration)
        SettingSwitch("Tuş takımı sesleri", Ns.SYSTEM, "dtmf_tone", icon = Icons.Rounded.Dialpad)
        SettingSwitch("Şarj sesi", Ns.GLOBAL, "charging_sounds_enabled", icon = Icons.Rounded.BatteryChargingFull)
        SettingSwitch("Şarj titreşimi", Ns.SECURE, "charging_vibration_enabled", icon = Icons.Rounded.Vibration)
        SettingSwitch("Ekran kilidi sesi", Ns.SYSTEM, "lockscreen_sounds_enabled", icon = Icons.Rounded.Lock)
    }
}

@Composable
fun EqCard() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Rules.flag(ctx, "eq_on")) }
    var rev by remember { mutableIntStateOf(0) }
    val info = remember {
        runCatching {
            val e = Equalizer(0, 0)
            val r = e.bandLevelRange
            val bands = (0 until e.numberOfBands).map { b -> e.getCenterFreq(b.toShort()) / 1000 }
            e.release(); Triple(r[0].toInt(), r[1].toInt(), bands)
        }.getOrNull()
    }
    NCard {
        SwitchRow("Global ekolayzır", "Tüm uygulamalara uygulanır", on, Icons.Rounded.GraphicEq) {
            on = it; Rules.setFlag(ctx, "eq_on", it); CoreService.sync(ctx); CoreService.applyEq(ctx)
        }
        if (info == null) { Hint("Bu cihaz global ekolayzırı desteklemiyor."); return@NCard }
        val (lo, hi, bands) = info
        PillRow {
            listOf("Düz" to List(10) { 0 }, "Bas" to listOf(600, 400, 0, 0, 0), "Vokal" to listOf(-200, 0, 400, 300, 0), "Tiz" to listOf(0, 0, 0, 400, 600)).forEach { (n, vals) ->
                Pill(n) {
                    bands.indices.forEach { b -> Rules.setStr(ctx, "eq_b$b", "${vals.getOrElse(b) { 0 }.coerceIn(lo, hi)}") }
                    CoreService.applyEq(ctx); rev++
                }
            }
        }
        key(rev) {
            bands.forEachIndexed { b, hz ->
                val cur = Rules.str(ctx, "eq_b$b", "0").toFloat()
                ValueSlider(if (hz >= 1000) "${hz / 1000} kHz" else "$hz Hz", cur, lo.toFloat()..hi.toFloat(), fmt = { "%+.1f dB".format(it / 100) }, onChange = {}) {
                    Rules.setStr(ctx, "eq_b$b", "${it.roundToInt()}"); CoreService.applyEq(ctx)
                }
            }
        }
        ValueSlider("Bas güçlendirici", Rules.str(ctx, "eq_bass", "0").toFloat(), 0f..1000f, fmt = { "${(it / 10).roundToInt()}%" }, onChange = {}) {
            Rules.setStr(ctx, "eq_bass", "${it.roundToInt()}"); CoreService.applyEq(ctx)
        }
        ValueSlider("Surround (virtualizer)", Rules.str(ctx, "eq_virt", "0").toFloat(), 0f..1000f, fmt = { "${(it / 10).roundToInt()}%" }, onChange = {}) {
            Rules.setStr(ctx, "eq_virt", "${it.roundToInt()}"); CoreService.applyEq(ctx)
        }
        ValueSlider("Ses yükseltici", Rules.str(ctx, "eq_loud", "0").toFloat(), 0f..2000f, fmt = { "+%.1f dB".format(it / 100) }, onChange = {}) {
            Rules.setStr(ctx, "eq_loud", "${it.roundToInt()}"); CoreService.applyEq(ctx)
        }
    }
}

// ───────────────────────── CAMERA ASSISTANT ─────────────────────────
@Composable
fun CameraScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    Label("Deklanşör")
    NCard {
        SettingSwitch("Deklanşör sesini zorla (Samsung)", Ns.SYSTEM, "csc_pref_camera_forced_shuttersound_key", "Kapalı = sessiz çekim", icon = Icons.Rounded.CameraAlt)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Hint("GCam vb. için HAL3 bayraklarını açar (cihaza göre etkisi değişir).")
        NButton("HAL3 aç", Modifier.fillMaxWidth()) {
            su(listOf("persist.camera.HAL3.enabled", "persist.vendor.camera.HAL3.enabled", "persist.camera.eis.enable").joinToString("; ") { Root.prop(it, "1") })
        }
        Spacer(Modifier.height(6.dp))
        NOutlined("Kamera servisini yeniden başlat", Modifier.fillMaxWidth()) { su("pkill -f cameraserver; true") }
        Spacer(Modifier.height(6.dp))
        NOutlined("Samsung Kamera'yı zorla durdur", Modifier.fillMaxWidth()) { su("am force-stop com.sec.android.app.camera") }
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
                val ois = if ((c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)?.size ?: 0) > 1) "OIS" else ""
                Triple(id, "$face · $lvl", "$mp  $f  $ois")
            }
        } catch (e: Exception) { listOf(Triple("?", "Okunamadı", e.message ?: "")) }
    }
    NCard { cams.forEach { (id, a, b) -> SettingRow("#$id  $a", b, Icons.Rounded.Camera) } }
}

// ───────────────────────── QUICKSTAR ─────────────────────────
val SB_ICONS = listOf(
    "wifi" to "Wi‑Fi", "mobile" to "Mobil", "airplane" to "Uçak", "bluetooth" to "Bluetooth",
    "alarm_clock" to "Alarm", "volume" to "Ses", "zen" to "Rahatsız etme", "nfc" to "NFC",
    "rotate" to "Döndürme", "headset" to "Kulaklık", "location" to "Konum", "hotspot" to "Hotspot",
    "vpn" to "VPN", "cast" to "Yayın", "data_saver" to "Veri tasarrufu", "ethernet" to "Ethernet",
    "managed_profile" to "İş profili", "screen_record" to "Ekran kaydı", "mute" to "Sessiz",
    "speakerphone" to "Hoparlör", "power_saver" to "Güç tasarrufu", "battery" to "Pil", "clock" to "Saat",
)

@Composable
fun QuickScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    val hidden = remember {
        mutableStateListOf<String>().apply { addAll((ctx.readSetting(Ns.SECURE, "icon_blacklist") ?: "").split(",").filter { it.isNotBlank() }) }
    }
    Label("Simple Indicator")
    NCard {
        Hint("Seçili ikonlar durum çubuğundan gizlenir.")
        PillRow { SB_ICONS.forEach { (k, n) -> Pill(n, k in hidden) { if (k in hidden) hidden.remove(k) else hidden.add(k) } } }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton("Uygula", Modifier.weight(1f)) {
                su(if (hidden.isEmpty()) del(Ns.SECURE, "icon_blacklist") else put(Ns.SECURE, "icon_blacklist", hidden.joinToString(",")))
            }
            NOutlined("Hepsini göster", Modifier.weight(1f)) { hidden.clear(); su(del(Ns.SECURE, "icon_blacklist")) }
        }
    }
    Label("Saat · Pil")
    NCard {
        SettingSwitch("Saniyeyi göster", Ns.SECURE, "clock_seconds", icon = Icons.Rounded.Timer)
        SettingSwitch("Pil yüzdesi", Ns.SYSTEM, "status_bar_show_battery_percent", icon = Icons.Rounded.BatteryFull)
        SettingSwitch("Ağ hızı (Samsung)", Ns.SYSTEM, "show_network_speed", icon = Icons.Rounded.Speed)
        SettingSwitch("Bildirim ikonları (Samsung)", Ns.SYSTEM, "status_bar_show_notification_icon", icon = Icons.Rounded.Notifications)
    }
    Label("Bildirimler")
    NCard {
        SettingSwitch("Açılır bildirimler", Ns.GLOBAL, "heads_up_notifications_enabled", icon = Icons.Rounded.NotificationsActive)
        SettingSwitch("Bildirim ertele", Ns.SECURE, "show_notification_snooze", icon = Icons.Rounded.Snooze)
        SettingSwitch("Bildirim geçmişi", Ns.SECURE, "notification_history_enabled", icon = Icons.Rounded.History)
        SettingSwitch("Kilit ekranında bildirimler", Ns.SECURE, "lock_screen_show_notifications", icon = Icons.Rounded.Lock)
        SettingSwitch("Bildirim noktaları", Ns.SECURE, "notification_badging", icon = Icons.Rounded.Circle)
    }
    Label("Paneller")
    NCard {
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
    Act("Ana ekran", "input keyevent 3"),
    Act("Geri", "input keyevent 4"),
    Act("Asistan", "input keyevent 219"),
    Act("Bildirim paneli", "cmd statusbar expand-notifications"),
    Act("Hızlı ayarlar", "cmd statusbar expand-settings"),
    Act("Oynat / duraklat", "input keyevent 85"),
    Act("Sonraki parça", "input keyevent 87"),
    Act("Kamera", "am start -a android.media.action.STILL_IMAGE_CAMERA"),
    Act("Wi‑Fi aç/kapa", "if [ \"\$(settings get global wifi_on)\" = 1 ]; then svc wifi disable; else svc wifi enable; fi"),
)

@Composable
fun RegiScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    var ask by remember { mutableStateOf<Act?>(null) }

    Label("Back‑Tap")
    NCard {
        FlagSwitch("Arkaya dokunma", "backtap", "Telefonun arkasına 2 veya 3 kez vur", Icons.Rounded.TouchApp) { CoreService.sync(ctx) }
        Spacer(Modifier.height(4.dp))
        Text("Hassasiyet", style = MaterialTheme.typography.bodyLarge)
        var sens by remember { mutableStateOf(Rules.str(ctx, "backtap_sens", "2")) }
        Spacer(Modifier.height(6.dp))
        PillRow { listOf("1" to "Düşük", "2" to "Orta", "3" to "Yüksek").forEach { (k, n) -> Pill(n, sens == k) { sens = k; Rules.setStr(ctx, "backtap_sens", k) } } }
        listOf("backtap_double" to "Çift dokunma", "backtap_triple" to "Üçlü dokunma").forEach { (key, label) ->
            var cur by remember { mutableStateOf(Rules.str(ctx, key, "")) }
            Spacer(Modifier.height(12.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(6.dp))
            PillRow {
                Pill("Kapalı", cur.isBlank()) { cur = ""; Rules.setStr(ctx, key, "") }
                ACTIONS.filter { !it.danger }.forEach { a -> Pill(a.name, cur == a.cmd) { cur = a.cmd; Rules.setStr(ctx, key, a.cmd) } }
            }
        }
    }

    Label("Güç menüsü")
    NCard { ACTIONS.filter { it.danger }.forEach { a -> SettingRow(a.name, null, Icons.Rounded.PowerSettingsNew, onClick = { ask = a }) } }
    Label("Aksiyonlar")
    NCard { PillRow { ACTIONS.filter { !it.danger }.forEach { a -> Pill(a.name) { su(a.cmd) } } } }

    Label("Hareketler · tuşlar")
    NCard {
        SettingSwitch("Çift dokunarak uyandır", Ns.SECURE, "double_tap_to_wake", icon = Icons.Rounded.TouchApp)
        SettingSwitch("Çift dokunarak kapat (Samsung)", Ns.SYSTEM, "double_tab_to_sleep", icon = Icons.Rounded.Bedtime)
        SettingSwitch("Kaldırınca uyandır", Ns.SECURE, "wake_gesture_enabled", icon = Icons.Rounded.PhoneAndroid)
        SettingSwitch("Güç tuşuna 2 kez: kamera", Ns.SECURE, "camera_double_tap_power_gesture_disabled", on = "0", off = "1", icon = Icons.Rounded.PhotoCamera)
        SettingSwitch("Ters çevirince sessize al", Ns.SYSTEM, "flip_to_mute_enabled", icon = Icons.AutoMirrored.Rounded.VolumeOff)
        SettingSwitch("Güç tuşu aramayı bitirsin", Ns.SECURE, "incall_power_button_behavior", on = "2", off = "1", icon = Icons.Rounded.CallEnd)
    }
    ask?.let { a -> Confirm(a.name, "Bu işlem cihazı etkiler. Devam?", onYes = { su(a.cmd) }, onDismiss = { ask = null }) }
}

// ───────────────────────── BATTERY ─────────────────────────
@Composable
fun BatteryScreen() {
    val su = rememberSu()
    var info by remember { mutableStateOf("") }
    val q = rememberSu(quiet = true) { info = it.out }
    LaunchedEffect(Unit) { q("dumpsys battery | grep -E 'level|temperature|voltage|status|health'") }
    Label("Durum")
    NCard { Text(info.ifBlank { "…" }, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    Label("Şarj (Samsung)")
    NCard {
        SettingSwitch("Pili koru (%85 sınırı)", Ns.GLOBAL, "protect_battery", icon = Icons.Rounded.BatterySaver)
        SettingSwitch("Hızlı şarj", Ns.SYSTEM, "adaptive_fast_charging", icon = Icons.Rounded.Bolt)
        SettingSwitch("Süper hızlı şarj", Ns.SYSTEM, "super_fast_charging", icon = Icons.Rounded.ElectricBolt)
        SettingSwitch("Hızlı kablosuz şarj", Ns.SYSTEM, "wireless_fast_charging", icon = Icons.Rounded.Wifi)
    }
    Label("Güç")
    NCard {
        SettingSwitch("Güç tasarrufu", Ns.GLOBAL, "low_power", icon = Icons.Rounded.EnergySavingsLeaf)
        SettingSwitch("Uyarlanabilir pil", Ns.GLOBAL, "adaptive_battery_management_enabled", icon = Icons.Rounded.AutoMode)
        Spacer(Modifier.height(6.dp))
        PillRow {
            Pill("Pil istatistiğini sıfırla") { su("dumpsys batterystats --reset") }
            Pill("Doze'a zorla") { su("dumpsys deviceidle force-idle") }
            Pill("Doze'dan çık") { su("dumpsys deviceidle unforce") }
        }
    }
}
