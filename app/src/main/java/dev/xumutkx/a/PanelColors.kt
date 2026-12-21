package dev.xumutkx.a

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** SystemUI renk grubu: seçilen renk, listedeki kaynaklardan cihazda bulunanlara yazılır. */
private data class Part(val id: String, val name: String, val icon: ImageVector, val res: List<String>)

private val PARTS = listOf(
    Part("tile", "Açık kutucuk rengi", Icons.Rounded.RadioButtonChecked, listOf("qs_tile_round_background_on", "qs_tile_icon_on_dim_tint_color")),
    Part("tileoff", "Kapalı kutucuk rengi", Icons.Rounded.RadioButtonUnchecked, listOf("qs_tile_round_background_off", "qs_tile_container_bg")),
    Part("panel", "Panel arka planı", Icons.Rounded.Dashboard, listOf("sec_panel_background_color", "qs_panel_bg")),
    Part("volume", "Ses çubuğu rengi", Icons.Rounded.VolumeUp, listOf("volume_seekbar_progress_color", "volume_icon_color")),
    Part("volbg", "Ses paneli arka planı", Icons.Rounded.VolumeDown, listOf("volume_panel_expand_bg", "volume_expand_panel_bg_color", "volume_seekbar_background_color")),
    Part("notif", "Bildirim arka planı", Icons.Rounded.Notifications, listOf("notification_bg", "qp_notification_guts_color")),
    Part("header", "Panel başlığı ve saat", Icons.Rounded.Schedule, listOf("sec_qs_header_tint_color", "status_bar_clock_color")),
)

private val COLORS = listOf("000000", "1C1C1C", "FFFFFF", "D71921", "FF6D00", "FFD600", "00C853", "00B8D4", "2962FF", "AA00FF")
private const val SUI = "com.android.systemui"

private fun names(p: Part) = p.res.indices.map { "AHex_${p.id}$it" }

/**
 * Her kaynak önce `cmd overlay lookup` ile aranır; bu One UI sürümünde yoksa atlanır.
 * Yalnızca renk üretilir (APK, font, /system değişikliği yok), o yüzden açılış döngüsü riski yoktur.
 */
private fun applyCmd(p: Part, hex: String) = p.res.mapIndexed { i, r ->
    "if cmd overlay lookup --user current $SUI $SUI:color/$r >/dev/null 2>&1; then " +
        "cmd overlay fabricate --target $SUI --name AHex_${p.id}$i $SUI:color/$r 0x1c 0xff$hex && " +
        "cmd overlay enable --user current com.android.shell:AHex_${p.id}$i && echo OK; fi"
}.joinToString("; ") + "; true"

private fun revertCmd(p: Part) = names(p).joinToString("; ") { "cmd overlay disable --user current com.android.shell:$it" } + "; true"

@Composable
fun PanelColorsSection() {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf("") }
    val picked = remember { mutableStateMapOf<String, String>() }
    fun color(id: String, d: String) = Color(("FF" + (picked[id] ?: d)).toLong(16))

    Label("Panel renkleri")
    NCard {
        Hint("Hex One Themer gibi: hızlı panel, ses paneli ve bildirim renkleri. Telefonda olmayan renk atlanır. 15 sn içinde onaylanmazsa geri alınır.")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(color("panel", "101010")).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("12:34", color = color("header", "FFFFFF"), fontFamily = Mono, fontSize = 20.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("wifi", "bluetooth", "flashlight", "rotation", "dnd").forEachIndexed { i, s ->
                    Box(Modifier.size(34.dp).clip(CircleShape).background(if (i < 2) color("tile", "2962FF") else color("tileoff", "333333")), contentAlignment = Alignment.Center) {
                        Icon(iconFor(s), null, Modifier.size(18.dp), tint = Color.White)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(color("volbg", "333333"))) {
                Box(Modifier.fillMaxWidth(.6f).fillMaxHeight().background(color("volume", "FFFFFF")))
            }
            Box(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp)).background(color("notif", "222222")))
        }
        PARTS.forEach { p ->
            SettingRow(p.name, null, p.icon, onClick = { open = if (open == p.id) null else p.id }) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(picked[p.id]?.let { color(p.id, it) } ?: Color.Transparent).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
            }
            if (open == p.id) PillRow {
                COLORS.forEach { c ->
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color(("FF$c").toLong(16)))
                        .border(if (picked[p.id] == c) 3.dp else 1.dp, if (picked[p.id] == c) NRed else MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable {
                            picked[p.id] = c
                            scope.launch {
                                val r = Root.exec(applyCmd(p, c))
                                val n = r.out.lines().count { it == "OK" }
                                msg = if (n == 0) tr("Bu One UI sürümünde bu renk bulunamadı.") + " " + r.err.take(120)
                                else tr("Uygulanan renk") + ": $n/${p.res.size}"
                                if (n > 0) Guard.risky(applyCmd(p, c), revertCmd(p))
                            }
                        })
                }
            }
        }
        if (msg.isNotBlank()) Text(msg, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        NOutlined("Tüm renkleri geri al", Modifier.fillMaxWidth()) { picked.clear(); scope.launch { Root.exec(HEX_RESET); msg = "" } }
    }
}
