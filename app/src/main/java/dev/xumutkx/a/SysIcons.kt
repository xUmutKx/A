package dev.xumutkx.a

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val SYS_ICONS = listOf(
    "Durum çubuğu" to listOf("stat_sys_wifi_signal_4", "stat_sys_signal_4", "stat_sys_data_bluetooth", "stat_sys_airplane_mode", "stat_sys_alarm", "stat_sys_do_not_disturb", "sec_stat_sys_ringer_vibrate", "stat_sys_battery_charging", "stat_sys_vpn_ic", "stat_sys_location"),
    "Ayarlar" to listOf("sec_ic_settings_connections", "sec_ic_settings_sound", "sec_ic_settings_display", "sec_ic_settings_wallpaper", "sec_ic_settings_battery", "sec_ic_settings_security", "sec_ic_settings_accounts", "sec_ic_settings_about"),
)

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
            PillRow { l.forEach { n -> Pill((if ("res.$n" in set) "● " else "") + n.removePrefix("sec_").removePrefix("stat_sys_")) { edit = "res.$n" } } }
        }
        val all by produceState(emptyList<String>()) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { ResNames.of(ctx, "com.android.systemui", "drawable").filter { it.contains("stat_sys") || it.startsWith("qs_tile") || it.contains("battery") } }.getOrDefault(emptyList())
            }
        }
        OutlinedTextField(name, { name = it.trim() }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(tr("Başka kaynak adı (stat_sys_…)")) }, singleLine = true, colors = nFieldColors(), textStyle = MonoStyle)
        if (name.length >= 3) PillRow { all.filter { name in it }.take(24).forEach { n -> Pill((if ("res.$n" in set) "● " else "") + n) { edit = "res.$n" } } }
        if (all.isNotEmpty()) Text("SystemUI · ${all.size} " + tr("ikon adı, aramak için 3 harf yaz"), style = MonoStyle)
        if (name.isNotBlank()) NButton("Düzenle", Modifier.fillMaxWidth().padding(top = 6.dp)) { edit = "res.$name" }
        val used = set.filter { it.startsWith("res.") }
        if (used.isNotEmpty()) NButton("Sistem ikonlarını sıfırla (${used.size})", Modifier.fillMaxWidth().padding(top = 6.dp)) { used.forEach { IconStore.clear(ctx, it) }; ver++; kotlinx.coroutines.GlobalScope.launch { Root.exec(REFRESH_ONEUI) } }
    }
    edit?.let { k -> IconEditDialog(k, k.removePrefix("res."), { edit = null }, { ver++ }, res = true) }
}
