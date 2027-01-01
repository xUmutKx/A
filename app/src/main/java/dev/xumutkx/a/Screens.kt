package dev.xumutkx.a

import androidx.compose.ui.Alignment
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.runtime.saveable.rememberSaveable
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
    val risky = rememberRisky()
    val modes = remember {
        val d = if (Build.VERSION.SDK_INT >= 30) ctx.display else null
        d?.supportedModes?.map { it.refreshRate.roundToInt() }?.distinct()?.sorted() ?: listOf(60, 90, 120)
    }
    var peak by remember { mutableStateOf(ctx.readSetting(Ns.SYSTEM, "peak_refresh_rate")?.toFloatOrNull()?.roundToInt()) }

    Label(tr("Yenileme hızı"))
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

    Label(tr("Ekran zaman aşımı"))
    NCard {
        val to = ctx.readSetting(Ns.SYSTEM, "screen_off_timeout")?.toIntOrNull() ?: 30000
        var sel by remember { mutableIntStateOf(to) }
        PillRow {
            listOf(15 to "15 sn", 30 to "30 sn", 60 to "1 dk", 120 to "2 dk", 300 to "5 dk", 600 to "10 dk", 1800 to "30 dk", 86400 to "∞").forEach { (s, l) ->
                Pill(l, sel == s * 1000) { sel = s * 1000; su(put(Ns.SYSTEM, "screen_off_timeout", "${s * 1000}")) }
            }
        }
        Spacer(Modifier.height(6.dp))
        FlagSwitch("Ekranı açık tut", "keep_on_global", tr("Erişilebilirlik servisiyle, her uygulamada"), Icons.Rounded.WbSunny) { AService.instance?.keepOn(it) }
        var cur by remember { mutableStateOf(false) }
        SwitchRow(tr("Ekran perdesi"), tr("Ekran kararır, dokunmatik çalışmaya devam eder"), cur, Icons.Rounded.Contrast) { cur = it; AService.setCurtain(it) }
    }

    Label(tr("Parlaklık"))
    NCard {
        SettingSwitch(tr("Uyarlanabilir parlaklık"), Ns.SYSTEM, "screen_brightness_mode", icon = Icons.Rounded.BrightnessAuto)
        Text(tr("Parlaklık değişim hızı (Samsung)"), style = MaterialTheme.typography.bodyLarge)
        var spd by remember { mutableStateOf(ctx.readSetting(Ns.GLOBAL, "darkening_rate_ratio") ?: "1") }
        Spacer(Modifier.height(6.dp))
        PillRow { listOf("1" to "1x", "2" to "2x", "4" to "4x").forEach { (v, l) -> Pill(l, spd == v) { spd = v; su(put(Ns.GLOBAL, "darkening_rate_ratio", v)) } } }
        Spacer(Modifier.height(6.dp))
        SettingSwitch(tr("Ekstra karartma"), Ns.SECURE, "reduce_bright_colors_activated", "Android 12+", icon = Icons.Rounded.BrightnessLow)
        val lvl = ctx.readSetting(Ns.SECURE, "reduce_bright_colors_level")?.toFloatOrNull() ?: 30f
        ValueSlider(tr("Karartma yoğunluğu"), lvl, 0f..100f, fmt = { "${it.roundToInt()}%" }, onChange = {}) { su(put(Ns.SECURE, "reduce_bright_colors_level", "${it.roundToInt()}")) }
        val br = ctx.readSetting(Ns.SYSTEM, "screen_brightness")?.toFloatOrNull() ?: 128f
        ValueSlider(tr("Parlaklık (ham)"), br, 1f..255f, fmt = { "${it.roundToInt()}" }, onChange = {}) { su(put(Ns.SYSTEM, "screen_brightness", "${it.roundToInt()}")) }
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
                listOf(1f to tr("Tam"), 0.75f to "%75", 2f / 3 to "%66", 0.5f to "%50").forEach { (k, l) ->
                    Pill(l) { if (k == 1f) su("wm size reset") else risky("wm size ${(pw * k).roundToInt()}x${(ph * k).roundToInt()}", "wm size reset") }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("Genişlik", w, Modifier.weight(1f)) { w = it }
            NumField(tr("Yükseklik"), h, Modifier.weight(1f)) { h = it }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton(tr("Uygula"), Modifier.weight(1f)) { if (w.isNotBlank() && h.isNotBlank()) risky("wm size ${w}x$h", "wm size reset") }
            NOutlined(tr("Sıfırla"), Modifier.weight(1f)) { su("wm size reset") }
        }
        Spacer(Modifier.height(12.dp))
        NumField("DPI", dpi, Modifier.fillMaxWidth()) { dpi = it }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton(tr("Uygula"), Modifier.weight(1f)) { if (dpi.isNotBlank()) risky("wm density $dpi", "wm density reset") }
            NOutlined(tr("Sıfırla"), Modifier.weight(1f)) { su("wm density reset") }
        }
    }

    Label("Animasyon")
    NCard {
        listOf("window_animation_scale" to tr("Pencere"), "transition_animation_scale" to tr("Geçiş"), "animator_duration_scale" to tr("Animatör")).forEach { (k, n) ->
            val cur = ctx.readSetting(Ns.GLOBAL, k)?.toFloatOrNull() ?: 1f
            ValueSlider(n, cur, 0f..2f, steps = 7, fmt = { "${f2(it)}x" }, onChange = {}) { su(put(Ns.GLOBAL, k, f2(it))) }
        }
        SettingSwitch(tr("Animasyonları kaldır"), Ns.SECURE, "accessibility_disable_animations", icon = Icons.Rounded.Animation)
    }

    Label(tr("Diğer"))
    NCard {
        SettingSwitch(tr("Always On Display (Samsung)"), Ns.SYSTEM, "aod_mode", icon = Icons.Rounded.AccessTime)
        SettingSwitch(tr("Dokunma hassasiyeti (Samsung)"), Ns.SYSTEM, "auto_adjust_touch", icon = Icons.Rounded.PanTool)
        SettingSwitch(tr("Tek el modu (Samsung)"), Ns.SYSTEM, "any_screen_enabled", icon = Icons.Rounded.BackHand)
        SettingSwitch(tr("Dokunuşları göster"), Ns.SYSTEM, "show_touches", icon = Icons.Rounded.Fingerprint)
        SettingSwitch(tr("İşaretçi konumu"), Ns.SYSTEM, "pointer_location", icon = Icons.Rounded.MyLocation)
        SettingSwitch(tr("Şarjda uyanık kal"), Ns.GLOBAL, "stay_on_while_plugged_in", on = "7", icon = Icons.Rounded.Power)
        SettingSwitch(tr("Otomatik döndürme"), Ns.SYSTEM, "accelerometer_rotation", icon = Icons.Rounded.ScreenRotation)
    }
}

@Composable
fun NumField(label: String, v: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(v, { s -> onChange(s.filter { it.isDigit() }) }, modifier, label = { Text(tr(label)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = nFieldColors(), textStyle = MonoStyle)
}

// ───────────────────────── SOUND ASSISTANT ─────────────────────────
@Composable
fun SoundScreen() {
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val su = rememberSu()
    Label(tr("Ses seviyeleri"))
    NCard {
        listOf(
            AudioManager.STREAM_MUSIC to tr("Medya"), AudioManager.STREAM_RING to tr("Zil"),
            AudioManager.STREAM_NOTIFICATION to tr("Bildirim"), AudioManager.STREAM_ALARM to tr("Alarm"),
            AudioManager.STREAM_VOICE_CALL to tr("Arama"), AudioManager.STREAM_SYSTEM to tr("Sistem"),
        ).forEach { (s, name) ->
            val max = am.getStreamMaxVolume(s)
            ValueSlider(name, am.getStreamVolume(s).toFloat(), 0f..max.toFloat(), steps = (max - 1).coerceAtLeast(0),
                fmt = { "${it.roundToInt()}/$max" }, onChange = { runCatching { am.setStreamVolume(s, it.roundToInt(), 0) } }, onDone = {})
        }
    }

    SoundAssistantSection()

    Label(tr("Ekolayzır"))
    EqCard()

    Label(tr("Ses tuşları"))
    NCard {
        SettingSwitch(tr("Ses tuşları yalnızca medyayı ayarlasın (Samsung)"), Ns.SYSTEM, "adjust_media_volume_only", icon = Icons.AutoMirrored.Rounded.VolumeUp)
        FlagSwitch(tr("Uzun bas: sonraki / önceki parça"), "vol_music", tr("Ekran açıkken. Servis gerekir."), Icons.Rounded.SkipNext)
        FlagSwitch(tr("Sadece müzik çalarken"), "vol_music_only_playing", null, Icons.Rounded.MusicNote)
    }

    Label(tr("Gelişmiş ses adımı"))
    var steps by remember { mutableStateOf("") }
    NCard {
        Hint(tr("Medya ses adım sayısı (varsayılan 15). resetprop ile uygulanır, yeniden başlatma gerekir."))
        PillRow { listOf("15", "25", "30", "50", "75", "100", "150").forEach { n -> Pill(n, steps == n) { steps = n } } }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton(tr("Uygula"), Modifier.weight(1f)) { if (steps.isNotBlank()) su(Root.prop("ro.config.media_vol_steps", steps)) }
            NOutlined(tr("Açılışta uygula"), Modifier.weight(1f)) {
                if (steps.isNotBlank()) su("mkdir -p /data/adb/service.d && printf '#!/system/bin/sh\\nresetprop ro.config.media_vol_steps $steps\\n' > /data/adb/service.d/a_volsteps.sh && chmod 755 /data/adb/service.d/a_volsteps.sh")
            }
        }
        NOutlined("Varsayılan ses adımına dön", Modifier.fillMaxWidth()) {
            steps = ""; su("rm -f /data/adb/service.d/a_volsteps.sh; command -v resetprop >/dev/null 2>&1 && resetprop --delete ro.config.media_vol_steps; true")
        }
    }

    Label(tr("Erişilebilirlik · efektler"))
    NCard {
        SettingSwitch(tr("Mono ses"), Ns.SYSTEM, "master_mono", icon = Icons.Rounded.SpatialAudioOff)
        val bal = ctx.readSetting(Ns.SYSTEM, "master_balance")?.toFloatOrNull() ?: 0f
        ValueSlider(tr("Sol / Sağ denge"), bal, -1f..1f, steps = 19, fmt = { "%+.1f".format(it) }, onChange = {}) { su(put(Ns.SYSTEM, "master_balance", f2(it))) }
        SettingSwitch(tr("Dokunma sesleri"), Ns.SYSTEM, "sound_effects_enabled", icon = Icons.Rounded.TouchApp)
        SettingSwitch(tr("Dokunmatik titreşim"), Ns.SYSTEM, "haptic_feedback_enabled", icon = Icons.Rounded.Vibration)
        SettingSwitch(tr("Tuş takımı sesleri"), Ns.SYSTEM, "dtmf_tone", icon = Icons.Rounded.Dialpad)
        SettingSwitch(tr("Şarj sesi"), Ns.GLOBAL, "charging_sounds_enabled", icon = Icons.Rounded.BatteryChargingFull)
        SettingSwitch(tr("Şarj titreşimi"), Ns.SECURE, "charging_vibration_enabled", icon = Icons.Rounded.Vibration)
        SettingSwitch(tr("Ekran kilidi sesi"), Ns.SYSTEM, "lockscreen_sounds_enabled", icon = Icons.Rounded.Lock)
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
        SwitchRow(tr("Global ekolayzır"), tr("Tüm uygulamalara uygulanır"), on, Icons.Rounded.GraphicEq) {
            on = it; Rules.setFlag(ctx, "eq_on", it); CoreService.sync(ctx); CoreService.applyEq(ctx)
        }
        if (info == null) { Hint(tr("Bu cihaz global ekolayzırı desteklemiyor.")); return@NCard }
        val (lo, hi, bands) = info
        PillRow {
            listOf(tr("Düz") to List(10) { 0 }, tr("Bas") to listOf(600, 400, 0, 0, 0), tr("Vokal") to listOf(-200, 0, 400, 300, 0), tr("Tiz") to listOf(0, 0, 0, 400, 600)).forEach { (n, vals) ->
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
    CameraAssistantSection()
    Label("Deklanşör")
    NCard {
        SettingSwitch(tr("Deklanşör sesini zorla (Samsung)"), Ns.SYSTEM, "csc_pref_camera_forced_shuttersound_key", tr("Kapalı = sessiz çekim"), icon = Icons.Rounded.CameraAlt)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton(tr("Sessiz yap"), Modifier.weight(1f)) {
                su(put(Ns.SYSTEM, "csc_pref_camera_forced_shuttersound_key", "0") + "; " + Root.prop("ro.camera.sound.forced", "0") + "; " + Root.prop("audio.camerasound.force", "false"))
            }
            NOutlined(tr("Sesli yap"), Modifier.weight(1f)) {
                su(put(Ns.SYSTEM, "csc_pref_camera_forced_shuttersound_key", "1") + "; " + Root.prop("ro.camera.sound.forced", "1"))
            }
        }
    }
    Label("Camera2 / HAL3")
    NCard {
        Hint(tr("GCam vb. için HAL3 bayraklarını açar (cihaza göre etkisi değişir)."))
        NOutlined("HAL3 kapat", Modifier.fillMaxWidth()) {
            su(listOf("persist.camera.HAL3.enabled", "persist.vendor.camera.HAL3.enabled", "persist.camera.eis.enable").joinToString("; ") { Root.prop(it, "0") })
        }
        Spacer(Modifier.height(6.dp))
        NButton(tr("HAL3 aç"), Modifier.fillMaxWidth()) {
            su(listOf("persist.camera.HAL3.enabled", "persist.vendor.camera.HAL3.enabled", "persist.camera.eis.enable").joinToString("; ") { Root.prop(it, "1") })
        }
        Spacer(Modifier.height(6.dp))
        NOutlined(tr("Kamera servisini yeniden başlat"), Modifier.fillMaxWidth()) { su("pkill -f cameraserver; true") }
        Spacer(Modifier.height(6.dp))
        NOutlined(tr("Samsung Kamera'yı zorla durdur"), Modifier.fillMaxWidth()) { su("am force-stop com.sec.android.app.camera") }
    }
    Label(tr("Kameralar"))
    val cams = remember {
        try {
            val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cm.cameraIdList.map { id ->
                val c = cm.getCameraCharacteristics(id)
                val face = when (c.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_FRONT -> tr("ÖN"); CameraCharacteristics.LENS_FACING_BACK -> tr("ARKA"); else -> tr("HARİCİ")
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
        } catch (e: Exception) { listOf(Triple("?", tr("Okunamadı"), e.message ?: "")) }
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

/** Durum çubuğunun gizleme listesi (icon_blacklist); bütün anahtarlar aynı kopyayı yazar, birbirini ezmez. */
object Blacklist {
    val list = mutableStateListOf<String>()
    fun load(ctx: android.content.Context) {
        list.clear(); list.addAll((ctx.readSetting(Ns.SECURE, "icon_blacklist") ?: "").split(",").filter { it.isNotBlank() && it != "null" }.distinct())
    }
    fun set(key: String, present: Boolean) { if (!present) list.removeAll { it == key } else if (key !in list) list.add(key) }
    fun cmd() = if (list.isEmpty()) del(Ns.SECURE, "icon_blacklist") else put(Ns.SECURE, "icon_blacklist", list.joinToString(","))
}

private val MORE_ICONS = listOf(
    "slimindicator_home_carrier" to "Operatör adı · ana ekran", "slimindicator_lock_carrier" to "Operatör adı · kilit ekranı",
    "slimindicator_panel_carrier" to "Operatör adı · panel", "ims_volte" to "VoLTE · SIM 1", "ims_volte2" to "VoLTE · SIM 2",
    "mode" to "Mod simgesi", "performance_profile" to "Performans modu",
)

/** Bir kere: gizli simgelerin hepsini geri getirir, saati saniyeli olarak sağa alır. Sonrası anahtarlarda. Root yoksa sonraki açılışta dener. */
fun showAllIconsOnce(ctx: android.content.Context) {
    val prefs = ctx.getSharedPreferences("bar", android.content.Context.MODE_PRIVATE)
    if (prefs.getBoolean("shown_v1", false)) return
    val r = Root.execBlocking("settings get secure icon_blacklist")
    if (!r.ok) return
    val known = (SB_ICONS + MORE_ICONS).map { it.first }.toSet()
    val next = r.out.trim().split(",").filter { it.isNotBlank() && it != "null" && it !in known }
        .plus(listOf("right_clock_position", "slimindicator_show_seconds")).distinct()
    val w = Root.execBlocking(put(Ns.SECURE, "icon_blacklist", next.joinToString(",")) + "; " + put(Ns.SECURE, "clock_seconds", "1"))
    if (w.ok) prefs.edit().putBoolean("shown_v1", true).apply()
}

/** Her simgenin kendi düğmesi (kırmızı = görünür), sütunlu ve katlanır. */
@Composable
fun StatusIcons() {
    val ctx = LocalContext.current
    val su = rememberSu()
    remember { Blacklist.load(ctx) }
    var open by rememberSaveable { mutableStateOf(false) }
    val all = SB_ICONS + MORE_ICONS
    NCard {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Durum çubuğu simgeleri"), style = MaterialTheme.typography.titleMedium)
                Text(tr("Gizli") + ": " + all.count { it.first in Blacklist.list }, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
        }
        if (open) {
            Hint("Kırmızı olan görünür. Dokununca hemen uygulanır.")
            PillRow {
                all.forEach { (k, n) ->
                    Pill(n, k !in Blacklist.list, icon = iconFor(k)) { Blacklist.set(k, k !in Blacklist.list); su(Blacklist.cmd()) }
                }
            }
            NOutlined(tr("Hepsini göster"), Modifier.fillMaxWidth().padding(top = 8.dp)) {
                all.forEach { Blacklist.set(it.first, false) }
                su(Blacklist.cmd())
            }
        }
    }
}

/** Bir kere: saati sağa ve saniyeli yapar, yeni kancalar yüklensin diye One UI'ı yeniler. */
fun clockRightOnce(ctx: android.content.Context) {
    val prefs = ctx.getSharedPreferences("bar", android.content.Context.MODE_PRIVATE)
    if (prefs.getBoolean("clock_v2", false) || !HookState.active()) return
    val r = Root.execBlocking("settings get secure icon_blacklist")
    if (!r.ok) return
    val next = r.out.trim().split(",").filter { it.isNotBlank() && it != "null" }
        .plus(listOf("right_clock_position", "slimindicator_show_seconds")).distinct()
    val w = Root.execBlocking(put(Ns.SECURE, "icon_blacklist", next.joinToString(",")) + "; " + put(Ns.SECURE, "clock_seconds", "1") + "; " + REFRESH_ONEUI)
    if (w.ok) prefs.edit().putBoolean("clock_v2", true).apply()
}

@Composable
fun QuickScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    StatusIcons()
    Label(tr("Saat · Pil"))
    NCard {
        Text(tr("Saatin yeri"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
        val pos = when { "right_clock_position" in Blacklist.list -> "right_clock_position"; "middle_clock_position" in Blacklist.list -> "middle_clock_position"; else -> "left_clock_position" }
        PillRow {
            listOf("left_clock_position" to "Sol", "middle_clock_position" to "Orta", "right_clock_position" to "Sağ").forEach { (k, n) ->
                Pill(tr(n), pos == k, icon = Icons.Rounded.Schedule) {
                    listOf("left_clock_position", "middle_clock_position", "right_clock_position").forEach { Blacklist.set(it, it == k) }
                    su(Blacklist.cmd())
                }
            }
        }
        SwitchRow("Saatin yanında tarih", null, "slimindicator_show_date" in Blacklist.list, Icons.Rounded.CalendarToday) { on ->
            Blacklist.set("slimindicator_show_date", on); su(Blacklist.cmd())
        }
        SwitchRow("ÖÖ / ÖS göster", null, "slimindicator_show_ampm" in Blacklist.list, Icons.Rounded.WbSunny) { on ->
            Blacklist.set("slimindicator_show_ampm", on); su(Blacklist.cmd())
        }
        var secs by remember { mutableStateOf(ctx.readSetting(Ns.SECURE, "clock_seconds") == "1" || "slimindicator_show_seconds" in Blacklist.list) }
        SwitchRow("Saniyeyi göster", null, secs, Icons.Rounded.Timer) { on ->
            secs = on; Blacklist.set("slimindicator_show_seconds", on)
            su(put(Ns.SECURE, "clock_seconds", if (on) "1" else "0") + "; " + Blacklist.cmd())
        }
        var iconOnly by remember {
            mutableStateOf((ctx.readSetting(Ns.SYSTEM, "display_battery_percentage") ?: ctx.readSetting(Ns.SYSTEM, "status_bar_show_battery_percent")) != "1")
        }
        SwitchRow("Yalnızca pil simgesi", null, iconOnly, Icons.Rounded.BatteryFull) {
            iconOnly = it
            val v = if (it) "0" else "1"
            su(put(Ns.SYSTEM, "status_bar_show_battery_percent", v) + "; " + put(Ns.SYSTEM, "display_battery_percentage", v))
        }
        val prefs = remember { ctx.hookPrefs() }
        HOOK_GROUPS.flatMap { it.second }.firstOrNull { it.key == "sui_batt_nobolt" }?.let { HookRow(it, prefs) }
        SettingSwitch(tr("Ağ hızı (Samsung)"), Ns.SYSTEM, "show_network_speed", icon = Icons.Rounded.Speed)
        SettingSwitch(tr("Bildirim ikonları (Samsung)"), Ns.SYSTEM, "status_bar_show_notification_icon", icon = Icons.Rounded.Notifications)
    }
    QsGridCard()
    QsIconSection()
    Label("Panel renkleri (Hex)")
    HexScreen(standalone = false)
    NotifTest()
    Label(tr("Bildirimler"))
    NCard {
        SettingSwitch(tr("Açılır bildirimler"), Ns.GLOBAL, "heads_up_notifications_enabled", icon = Icons.Rounded.NotificationsActive)
        SettingSwitch(tr("Bildirim ertele"), Ns.SECURE, "show_notification_snooze", icon = Icons.Rounded.Snooze)
        SettingSwitch(tr("Bildirim geçmişi"), Ns.SECURE, "notification_history_enabled", icon = Icons.Rounded.History)
        SettingSwitch(tr("Kilit ekranında bildirimler"), Ns.SECURE, "lock_screen_show_notifications", icon = Icons.Rounded.Lock)
        SettingSwitch(tr("Bildirim noktaları"), Ns.SECURE, "notification_badging", icon = Icons.Rounded.Circle)
    }
    Label("QuickStar")
    NCard {
        SettingSwitch("Notification Multi-Window", Ns.GLOBAL, "notification_freeform_menuitem", tr("Bildirim menüsünde açılır pencere butonu"), icon = Icons.Rounded.OpenInNew)
        SettingSwitch(tr("Panel renklendirme"), Ns.GLOBAL, "peace_coloring_enabled", tr("QuickStar renk profilini aç/kapat"), icon = Icons.Rounded.Palette)
        SettingSwitch(tr("24 saat biçimi"), Ns.SYSTEM, "time_12_24", on = "24", off = "12", icon = Icons.Rounded.Schedule)
    }
    Label(tr("Paneller"))
    NCard {
        PillRow {
            Pill(tr("Bildirimler")) { su("cmd statusbar expand-notifications") }
            Pill(tr("Hızlı ayarlar")) { su("cmd statusbar expand-settings") }
            Pill(tr("Kapat")) { su("cmd statusbar collapse") }
            Pill("SystemUI yenile") { su(SYSUI_RESTART) }
        }
    }
}

/**
 * QuickStar "Hızlı panel düğme düzeni": One UI bunu global quickstar_qs_tile_layout_custom_matrix (aç/kapa) ve
 * quickstar_qs_tile_layout_custom_matrix_width (0 geniş … 10 dar) ile okur. Düğme daraldıkça satıra daha çok sığar.
 */
@Composable
fun QsGridCard() {
    val ctx = LocalContext.current
    val su = rememberSu()
    var on by remember { mutableStateOf(ctx.readSetting(Ns.GLOBAL, "quickstar_qs_tile_layout_custom_matrix") == "1") }
    val w = remember { (ctx.readSetting(Ns.GLOBAL, "quickstar_qs_tile_layout_custom_matrix_width")?.toIntOrNull() ?: -1).let { if (it in 0..10) it else 5 } }
    Label(tr("Hızlı panel düğmeleri"))
    NCard {
        SwitchRow("Düğme sayısını değiştir", tr("Açınca aşağıdaki ayara göre bir satıra daha çok ya da daha az düğme sığar."), on, Icons.Rounded.GridView) {
            on = it
            su(put(Ns.GLOBAL, "quickstar_qs_tile_layout_custom_matrix", if (it) "1" else "0") +
                (if (it) "; " + put(Ns.GLOBAL, "quickstar_qs_tile_layout_custom_matrix_width", "$w") else ""))
        }
        if (on) ValueSlider(tr("Düğme genişliği (sağa = daha çok düğme)"), w.toFloat(), 0f..10f, steps = 9, fmt = { "${it.roundToInt()}" }, onChange = {}) {
            su(put(Ns.GLOBAL, "quickstar_qs_tile_layout_custom_matrix_width", "${it.roundToInt()}"))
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
    Act("SystemUI yenile", SYSUI_RESTART),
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

    Label("Back‑Tap")
    NCard {
        FlagSwitch(tr("Arkaya dokunma"), "backtap", tr("Telefonun arkasına 2 veya 3 kez vur"), Icons.Rounded.TouchApp) { CoreService.sync(ctx) }
        Spacer(Modifier.height(4.dp))
        Text(tr("Hassasiyet"), style = MaterialTheme.typography.bodyLarge)
        var sens by remember { mutableStateOf(Rules.str(ctx, "backtap_sens", "2")) }
        Spacer(Modifier.height(6.dp))
        PillRow { listOf("1" to tr("Düşük"), "2" to tr("Orta"), "3" to tr("Yüksek")).forEach { (k, n) -> Pill(n, sens == k) { sens = k; Rules.setStr(ctx, "backtap_sens", k) } } }
        listOf("backtap_double" to "Çift dokunma", "backtap_triple" to "Üçlü dokunma").forEach { (key, label) ->
            var cur by remember { mutableStateOf(Rules.str(ctx, key, "")) }
            var pick by remember { mutableStateOf(false) }
            val act = ACTIONS.firstOrNull { it.cmd == cur }
            SettingRow(label, tr(act?.name ?: "Kapalı"), act?.let { cmdIcon(it.cmd) } ?: Icons.Rounded.Block, onClick = { pick = true }) {
                Icon(Icons.Rounded.ChevronRight, null)
            }
            if (pick) ActionPick(label, cur, { pick = false }) { cur = it; Rules.setStr(ctx, key, it); pick = false }
        }
    }

    SideKeySection()

    Label(tr("Hareketler · tuşlar"))
    NCard {
        SettingSwitch(tr("Çift dokunarak uyandır"), Ns.SECURE, "double_tap_to_wake", icon = Icons.Rounded.TouchApp)
        SettingSwitch(tr("Çift dokunarak kapat (Samsung)"), Ns.SYSTEM, "double_tab_to_sleep", icon = Icons.Rounded.Bedtime)
        SettingSwitch(tr("Kaldırınca uyandır"), Ns.SECURE, "wake_gesture_enabled", icon = Icons.Rounded.PhoneAndroid)
        SettingSwitch(tr("Güç tuşuna 2 kez: kamera"), Ns.SECURE, "camera_double_tap_power_gesture_disabled", on = "0", off = "1", icon = Icons.Rounded.PhotoCamera)
        SettingSwitch(tr("Ters çevirince sessize al"), Ns.SYSTEM, "flip_to_mute_enabled", icon = Icons.AutoMirrored.Rounded.VolumeOff)
        SettingSwitch(tr("Güç tuşu aramayı bitirsin"), Ns.SECURE, "incall_power_button_behavior", on = "2", off = "1", icon = Icons.Rounded.CallEnd)
    }
}

@Composable
fun ActionPick(title: String, current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(tr(title), fontFamily = Mono) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                (listOf("" to "Kapalı") + ACTIONS.filter { !it.danger }.map { it.cmd to it.name }).forEach { (cmd, name) ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(cmd) }.padding(vertical = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Icon(if (cmd.isBlank()) Icons.Rounded.Block else cmdIcon(cmd), null, Modifier.size(20.dp), tint = if (cmd == current) NRed else MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(14.dp))
                        Text(tr(name), color = if (cmd == current) NRed else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(tr("VAZGEÇ"), color = NRed, fontFamily = Mono) } })
}

// ───────────────────────── BATTERY ─────────────────────────
@Composable
fun BatteryScreen() {
    val su = rememberSu()
    var info by remember { mutableStateOf("") }
    val q = rememberSu(quiet = true) { info = it.out }
    LaunchedEffect(Unit) { q("dumpsys battery | grep -E 'level|temperature|voltage|status|health'") }
    Label(tr("Durum"))
    NCard {
        val lines = info.trim().lines()
        val head = lines.takeWhile { "ACTION_BATTERY_CHANGED" !in it }
        val log = lines.drop(head.size)
        Text(head.joinToString("\n") { it.trim() }.ifBlank { "…" }, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (log.isNotEmpty()) {
            var open by remember { mutableStateOf(false) }
            Spacer(Modifier.height(8.dp))
            Text(log.asReversed().joinToString("\n") { it.trim() }, maxLines = if (open) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Pill(tr(if (open) "Daralt" else "Günlüğün tamamı"), open) { open = !open }
        }
    }
    Label(tr("Şarj (Samsung)"))
    NCard {
        SettingSwitch(tr("Pili koru (%85 sınırı)"), Ns.GLOBAL, "protect_battery", icon = Icons.Rounded.BatterySaver)
        SettingSwitch(tr("Hızlı şarj"), Ns.SYSTEM, "adaptive_fast_charging", icon = Icons.Rounded.Bolt)
        SettingSwitch(tr("Süper hızlı şarj"), Ns.SYSTEM, "super_fast_charging", icon = Icons.Rounded.ElectricBolt)
        SettingSwitch(tr("Hızlı kablosuz şarj"), Ns.SYSTEM, "wireless_fast_charging", icon = Icons.Rounded.Wifi)
    }
    Label(tr("Güç"))
    NCard {
        SettingSwitch(tr("Güç tasarrufu"), Ns.GLOBAL, "low_power", icon = Icons.Rounded.EnergySavingsLeaf)
        SettingSwitch(tr("Uyarlanabilir pil"), Ns.GLOBAL, "adaptive_battery_management_enabled", icon = Icons.Rounded.AutoMode)
        Spacer(Modifier.height(6.dp))
        PillRow {
            Pill(tr("Pil istatistiğini sıfırla")) { su("dumpsys batterystats --reset") }
            Pill(tr("Doze'a zorla")) { su("dumpsys deviceidle force-idle") }
            Pill(tr("Doze'dan çık")) { su("dumpsys deviceidle unforce") }
        }
    }
}
