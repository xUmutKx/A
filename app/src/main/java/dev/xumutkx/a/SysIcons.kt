package dev.xumutkx.a

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.launch

private val SYS_ICONS = listOf(
    "Durum çubuğu" to listOf("stat_sys_wifi_signal_4", "stat_sys_signal_4", "stat_sys_data_bluetooth", "stat_sys_airplane_mode", "stat_sys_alarm", "stat_sys_do_not_disturb", "sec_stat_sys_ringer_vibrate", "stat_sys_battery_charging", "stat_sys_vpn_ic", "stat_sys_location"),
    "Ayarlar" to listOf("sec_ic_settings_connections", "sec_ic_settings_sound", "sec_ic_settings_display", "sec_ic_settings_wallpaper", "sec_ic_settings_battery", "sec_ic_settings_security", "sec_ic_settings_accounts", "sec_ic_settings_about"),
)

private val SYS_NAMES = mapOf(
    "stat_sys_wifi_signal_4" to ("Wi‑Fi" to Icons.Rounded.Wifi), "stat_sys_signal_4" to ("Mobil" to Icons.Rounded.SignalCellularAlt),
    "stat_sys_data_bluetooth" to ("Bluetooth" to Icons.Rounded.Bluetooth), "stat_sys_airplane_mode" to ("Uçak modu" to Icons.Rounded.AirplanemodeActive),
    "stat_sys_alarm" to ("Alarm" to Icons.Rounded.Alarm), "stat_sys_do_not_disturb" to ("Rahatsız etme" to Icons.Rounded.DoNotDisturbOn),
    "sec_stat_sys_ringer_vibrate" to ("Titreşim" to Icons.Rounded.Vibration), "stat_sys_battery_charging" to ("Şarj" to Icons.Rounded.BatteryChargingFull),
    "stat_sys_vpn_ic" to ("VPN" to Icons.Rounded.VpnKey), "stat_sys_location" to ("Konum" to Icons.Rounded.LocationOn),
    "sec_ic_settings_connections" to ("Bağlantılar" to Icons.Rounded.Wifi), "sec_ic_settings_sound" to ("Ses" to Icons.Rounded.VolumeUp),
    "sec_ic_settings_display" to ("Ekran" to Icons.Rounded.LightMode), "sec_ic_settings_wallpaper" to ("Duvar kâğıdı" to Icons.Rounded.Wallpaper),
    "sec_ic_settings_battery" to ("Pil" to Icons.Rounded.BatteryFull), "sec_ic_settings_security" to ("Güvenlik" to Icons.Rounded.Shield),
    "sec_ic_settings_accounts" to ("Hesaplar" to Icons.Rounded.ManageAccounts), "sec_ic_settings_about" to ("Telefon hakkında" to Icons.Rounded.Info),
)

/** Kaynağın telefondaki gerçek görseli; bulunamazsa hazır simge. */
@Composable
private fun SysPill(n: String, on: Boolean, onClick: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val known = SYS_NAMES[n]
    val img by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, n) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val pkg = if ("settings" in n) "com.android.settings" else "com.android.systemui"
                val c = ctx.createPackageContext(pkg, 0)
                val id = c.resources.getIdentifier(n, "drawable", pkg)
                if (id == 0) null else c.getDrawable(id)!!.toBitmap(64, 64).takeIf { b -> (0 until 64).any { x -> (0 until 64).any { y -> b.getPixel(x, y) ushr 24 > 40 } } }?.asImageBitmap()
            }.getOrNull()
        }
    }
    Pill(known?.first ?: n.removePrefix("sec_").removePrefix("stat_sys_").removePrefix("ic_").replace('_', ' '), on, icon = known?.second ?: Icons.Rounded.Image, image = img, onClick = onClick)
}

/** Sistem ikonlarını (durum çubuğu, Ayarlar) kaynak adına göre LSPosed ile değiştir. Resim / paket / video seçilebilir. */
@Composable
fun SysIconCard() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var edit by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var ver by remember { mutableStateOf(0) }
    val set = remember(ver) { IconStore.list(ctx).keys }
    Label(tr("Sistem ikonları"))
    NCard {
        Text(tr("Durum çubuğu ve Ayarlar ikonlarını kaynak adıyla değiştir. Sistem dosyasına dokunulmaz, LSPosed ile SystemUI/Ayarlar içinde çalışır (soft-root uyumlu)."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SYS_ICONS.forEach { (g, l) ->
            Spacer(Modifier.height(8.dp)); Text(tr(g), style = MaterialTheme.typography.labelSmall)
            PillRow { l.forEach { n -> SysPill(n, "res.$n" in set) { edit = "res.$n" } } }
        }
        val all by produceState(emptyList<String>()) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { ResNames.of(ctx, "com.android.systemui", "drawable").filter { it.contains("stat_sys") || it.startsWith("qs_tile") || it.contains("battery") } }.getOrDefault(emptyList())
            }
        }
        OutlinedTextField(name, { name = it.trim() }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(tr("Başka kaynak adı (stat_sys_…)")) }, singleLine = true, colors = nFieldColors(), textStyle = MonoStyle)
        if (name.length >= 3) PillRow { all.filter { name in it }.take(24).forEach { n -> SysPill(n, "res.$n" in set) { edit = "res.$n" } } }
        if (all.isNotEmpty()) Text("SystemUI · ${all.size} " + tr("ikon adı, aramak için 3 harf yaz"), style = MonoStyle)
        if (name.isNotBlank()) NButton("Düzenle", Modifier.fillMaxWidth().padding(top = 6.dp)) { edit = "res.$name" }
        val used = set.filter { it.startsWith("res.") }
        if (used.isNotEmpty()) NButton(tr("Sistem ikonlarını sıfırla") + " (${used.size})", Modifier.fillMaxWidth().padding(top = 6.dp)) { used.forEach { IconStore.clear(ctx, it) }; ver++; kotlinx.coroutines.GlobalScope.launch { Root.exec(REFRESH_ONEUI) } }
    }
    edit?.let { k -> IconEditDialog(k, k.removePrefix("res."), { edit = null }, { ver++ }, res = true) }
}
