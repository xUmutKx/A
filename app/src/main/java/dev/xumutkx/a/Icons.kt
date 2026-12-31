package dev.xumutkx.a

import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap

/** Kutucuk / durum çubuğu yuvası / güç düğmesi kimliğinden simge. Sıra önemli: özel olan önce. */
private val ICON_RULES: List<Pair<String, ImageVector>> by lazy {
    listOf(
        "restart_systemui" to Icons.Rounded.Refresh, "restart_recovery" to Icons.Rounded.Build, "restart_download" to Icons.Rounded.Download,
        "soft_reboot" to Icons.Rounded.Autorenew, "force_restart" to Icons.Rounded.Info, "restart" to Icons.Rounded.RestartAlt,
        "emergency" to Icons.Rounded.Emergency, "lock_down" to Icons.Rounded.Lock, "medical" to Icons.Rounded.MedicalServices,
        "safe_mode" to Icons.Rounded.HealthAndSafety, "data_mode" to Icons.Rounded.DataUsage, "side_key" to Icons.Rounded.Tune,
        "power_saver" to Icons.Rounded.BatterySaver, "batterymode" to Icons.Rounded.BatterySaver, "power" to Icons.Rounded.PowerSettingsNew,
        "hotspot" to Icons.Rounded.WifiTethering, "wifi" to Icons.Rounded.Wifi, "bluetooth" to Icons.Rounded.Bluetooth,
        "airplane" to Icons.Rounded.AirplanemodeActive, "flashlight" to Icons.Rounded.FlashlightOn, "rotat" to Icons.Rounded.ScreenRotation,
        "dnd" to Icons.Rounded.DoNotDisturbOn, "zen" to Icons.Rounded.DoNotDisturbOn, "location" to Icons.Rounded.LocationOn,
        "nfc" to Icons.Rounded.Nfc, "battery" to Icons.Rounded.BatteryFull, "dark" to Icons.Rounded.DarkMode,
        "sync" to Icons.Rounded.Sync, "data_saver" to Icons.Rounded.DataSaverOn, "mobiledata" to Icons.Rounded.SwapVert,
        "mobile" to Icons.Rounded.SignalCellularAlt, "cell" to Icons.Rounded.SignalCellularAlt, "call" to Icons.Rounded.Call,
        "alarm" to Icons.Rounded.Alarm, "volume" to Icons.Rounded.VolumeUp, "sound" to Icons.Rounded.VolumeUp,
        "mute" to Icons.Rounded.VolumeOff, "headset" to Icons.Rounded.Headset, "speaker" to Icons.Rounded.SpeakerPhone,
        "vpn" to Icons.Rounded.VpnKey, "cast" to Icons.Rounded.Cast, "smartview" to Icons.Rounded.Cast,
        "mirroring" to Icons.Rounded.Cast, "ethernet" to Icons.Rounded.SettingsEthernet, "managed" to Icons.Rounded.Work,
        "record" to Icons.Rounded.FiberManualRecord, "ime" to Icons.Rounded.Keyboard, "clock" to Icons.Rounded.Schedule,
        "camera" to Icons.Rounded.CameraAlt, "mic" to Icons.Rounded.Mic, "cover" to Icons.Rounded.Smartphone,
        "visibility" to Icons.Rounded.Visibility, "share" to Icons.Rounded.Share, "data" to Icons.Rounded.SwapVert,
        "secure" to Icons.Rounded.Lock, "vibrat" to Icons.Rounded.Vibration,
    )
}

fun iconFor(id: String): ImageVector {
    val k = id.lowercase()
    return ICON_RULES.firstOrNull { it.first in k }?.second ?: Icons.Rounded.Extension
}

private fun tileComponent(spec: String): ComponentName? =
    if (spec.startsWith("custom(")) ComponentName.unflattenFromString(spec.removePrefix("custom(").removeSuffix(")")) else null

/** Kutucuğun okunur adı; üçüncü taraf kutucuklarda uygulamanın verdiği gerçek ad. */
fun tileLabel(ctx: Context, spec: String): String {
    val c = tileComponent(spec)
    if (c != null) return runCatching { ctx.packageManager.getServiceInfo(c, 0).loadLabel(ctx.packageManager).toString() }
        .getOrDefault(c.shortClassName.substringAfterLast('.'))
    val s = spec.removeSuffix("Tile").replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
    return tr(mapOf("wifi" to "Wi‑Fi", "Wifi" to "Wi‑Fi", "Mobile Data" to "Mobil veri", "Rotation" to "Döndürme",
        "Battery Mode" to "Güç tasarrufu", "Dnd" to "Rahatsız etme", "Location" to "Konum", "Device Visibility" to "Görünürlük")[s] ?: s)
}

/** Gerçek simge: üçüncü taraf kutucukta uygulamanınki, sistem kutucuğunda eşleşen Material simge. */
@Composable
fun TileIcon(spec: String, size: Int = 20, tint: Color = Color.White) {
    val ctx = LocalContext.current
    val real = remember(spec) {
        tileComponent(spec)?.let { c ->
            runCatching { ctx.packageManager.getServiceInfo(c, 0).loadIcon(ctx.packageManager).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }
    if (real != null) Image(real, null, Modifier.size(size.dp)) else Icon(iconFor(spec), null, Modifier.size(size.dp), tint = tint)
}

fun cmdIcon(cmd: String?): ImageVector = when (cmd) {
    "svc power reboot || reboot" -> Icons.Rounded.RestartAlt
    "setprop ctl.restart zygote" -> Icons.Rounded.Autorenew
    "reboot recovery" -> Icons.Rounded.Build
    "reboot bootloader" -> Icons.Rounded.Memory
    "reboot download" -> Icons.Rounded.Download
    "reboot -p" -> Icons.Rounded.PowerSettingsNew
    SYSUI_RESTART, "pkill -f com.android.systemui" -> Icons.Rounded.Refresh
    "input keyevent 223" -> Icons.Rounded.Lock
    "input keyevent 120" -> Icons.Rounded.Screenshot
    "input keyevent 187" -> Icons.Rounded.Layers
    "input keyevent 3" -> Icons.Rounded.Home
    "input keyevent 4" -> Icons.Rounded.Undo
    "input keyevent 219" -> Icons.Rounded.Assistant
    "cmd statusbar expand-notifications" -> Icons.Rounded.Notifications
    "cmd statusbar expand-settings" -> Icons.Rounded.Settings
    "input keyevent 85" -> Icons.Rounded.PlayArrow
    "input keyevent 87" -> Icons.Rounded.SkipNext
    "am start -a android.media.action.STILL_IMAGE_CAMERA" -> Icons.Rounded.CameraAlt
    null, "" -> Icons.Rounded.RadioButtonUnchecked
    else -> if ("wifi" in cmd) Icons.Rounded.Wifi else Icons.Rounded.Bolt
}

fun actIcon(name: String): ImageVector = cmdIcon(ACTIONS.firstOrNull { it.name == name }?.cmd)
