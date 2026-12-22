package dev.xumutkx.a

import android.content.Context
import android.content.res.Resources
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SUI = "com.android.systemui"
private const val MAX = 24

private data class Area(val id: String, val name: String, val icon: ImageVector, val match: Regex, val not: Regex? = null)

private val AREAS = listOf(
    Area("tileon", "Açık kutucuk rengi", Icons.Rounded.RadioButtonChecked, Regex("qs_tile.*(_on|active)"), Regex("off|inactive|unavailable|text|label")),
    Area("tileoff", "Kapalı kutucuk rengi", Icons.Rounded.RadioButtonUnchecked, Regex("qs_tile.*(off|inactive|container_bg)"), Regex("text|label")),
    Area("panel", "Panel arka planı", Icons.Rounded.Dashboard, Regex("(qs|panel|shade|scrim).*(bg|background)"), Regex("volume|tile|text|notification")),
    Area("volume", "Ses çubuğu rengi", Icons.Rounded.VolumeUp, Regex("volume.*(progress|seekbar|icon_color)"), Regex("background|_bg|muted")),
    Area("volbg", "Ses paneli arka planı", Icons.Rounded.VolumeDown, Regex("volume.*(bg|background)")),
    Area("notif", "Bildirim arka planı", Icons.Rounded.Notifications, Regex("notification.*(bg|background)"), Regex("text|icon")),
    Area("power", "Güç menüsü renkleri", Icons.Rounded.PowerSettingsNew, Regex("global_?actions|power_?menu|tw_do|_do_(bg|icon)"), null),
    Area("lock", "Kilit ekranı", Icons.Rounded.Lock, Regex("(keyguard|lockscreen|kg_).*color|color.*(keyguard|lockscreen)"), Regex("ripple")),
    Area("nowbar", "Now Bar", Icons.Rounded.Widgets, Regex("now_?bar|ongoing")),
    Area("media", "Medya oynatıcı", Icons.Rounded.PlayCircle, Regex("(media|music).*(color|bg|background)"), Regex("volume")),
    Area("bright", "Parlaklık çubuğu", Icons.Rounded.BrightnessHigh, Regex("brightness.*(progress|bar|slider|bg|background|color|icon)")),
    Area("battery", "Pil simgesi", Icons.Rounded.BatteryFull, Regex("battery"), Regex("text")),
    Area("clock", "Saat ve tarih", Icons.Rounded.Schedule, Regex("(clock|date).*color|color.*(clock|date)"), Regex("aod")),
    Area("nav", "Gezinme çubuğu", Icons.Rounded.HorizontalRule, Regex("nav(igation)?_?bar")),
)

private var cache: List<String>? = null

/** SystemUI'ın bu telefondaki bütün renk adları (tahmin yok, doğrudan paketten sayılır). */
private fun colorNames(ctx: Context): List<String> = cache ?: run {
    val res: Resources = ctx.createPackageContext(SUI, 0).resources
    val out = mutableListOf<String>()
    for (type in 1..0x40) {
        val first = 0x7f000000 or (type shl 16)
        var miss = 0
        var i = 0
        var isColor: Boolean? = null
        while (miss < 64 && i < 0xffff && isColor != false) {
            try {
                val id = first + i
                if (isColor == null) isColor = res.getResourceTypeName(id) == "color"
                if (isColor == true) out += res.getResourceEntryName(id)
                miss = 0
            } catch (_: Resources.NotFoundException) { miss++ }
            i++
        }
    }
    out.also { cache = it }
}

private fun applyCmd(id: String, names: List<String>, hex: String) = names.mapIndexed { i, r ->
    "cmd overlay fabricate --target $SUI --name AHex_${id}_$i $SUI:color/$r 0x1c 0x${if (hex.length == 8) hex else "ff$hex"} && cmd overlay enable --user current com.android.shell:AHex_${id}_$i && echo OK"
}.joinToString("; ") + "; true"

private fun revertCmd(id: String, n: Int) = (0 until n).joinToString("; ") { "cmd overlay disable --user current com.android.shell:AHex_${id}_$it" } + "; true"

private val COLORS = listOf("000000", "121212", "263238", "FFFFFF", "D71921", "FF6D00", "FFD600", "00C853", "00B8D4", "2962FF", "AA00FF", "FF4081")

@Composable
fun HexScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var names by remember { mutableStateOf(cache) }
    var error by remember { mutableStateOf("") }
    var open by rememberSaveableString()
    var msg by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    var custom by remember { mutableStateOf("") }
    var alpha by remember { mutableStateOf(255) }
    LaunchedEffect(Unit) {
        names = withContext(Dispatchers.IO) { runCatching { colorNames(ctx) }.onFailure { error = it.message ?: it.javaClass.simpleName }.getOrDefault(emptyList()) }
    }

    fun paint(id: String, list: List<String>, hex: String) = scope.launch {
        msg = tr("Uygulanıyor…")
        val targets = list.take(MAX)
        Root.exec(revertCmd(id, MAX))
        val r = Root.exec(applyCmd(id, targets, "%02X".format(alpha) + hex))
        val n = r.out.lines().count { it == "OK" }
        msg = tr("Uygulanan renk") + ": $n/${targets.size}" + if (n == 0) "\n" + r.err.take(200) else ""
        if (n > 0) Guard.risky("true", revertCmd(id, targets.size))
    }

    @Composable
    fun Swatches(onPick: (String) -> Unit) {
        PillRow {
            listOf(255 to "100%", 191 to "75%", 128 to "50%", 64 to "25%").forEach { (v, t) ->
                Pill(t, selected = alpha == v, icon = Icons.Rounded.Opacity) { alpha = v }
            }
        }
        PillRow {
            COLORS.forEach { c ->
                Box(Modifier.size(36.dp).clip(CircleShape).background(Color(("FF$c").toLong(16)))
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clickable { onPick(c) })
            }
        }
        OutlinedTextField(custom, { s -> custom = s.uppercase().filter { it in "0123456789ABCDEF" }.take(6) }, Modifier.fillMaxWidth().padding(top = 6.dp),
            label = { Text("HEX") }, singleLine = true, colors = nFieldColors(), textStyle = MonoStyle,
            trailingIcon = { IconButton({ if (custom.length == 6) onPick(custom) }) { Icon(Icons.Rounded.Check, tr("Uygula")) } })
    }

    val all = names
    NCard {
        Hint("Bölüm seç, renge dokun. 15 sn içinde “Koru” demezsen geri alınır. Yalnızca renk değişir, sistem dosyasına dokunulmaz.")
        Hint("İkon paketi, font ve resim temaları bu yolla yapılamıyor.")
        if (all == null) LinearProgressIndicator(Modifier.fillMaxWidth(), color = NRed)
        else Text("SystemUI · ${all.size} " + tr("renk bulundu") + " $error", style = MonoStyle)
        if (msg.isNotBlank()) Text(msg, style = MonoStyle, color = NRed)
        NOutlined("Tüm renkleri geri al", Modifier.fillMaxWidth()) { scope.launch { Root.exec(HEX_RESET); msg = "" } }
    }
    if (all == null) return
    Label("Bölümler")
    NCard {
        AREAS.forEach { a ->
            val list = remember(all) { all.filter { a.match.containsMatchIn(it) && a.not?.containsMatchIn(it) != true } }
            SettingRow(a.name, "${list.size} " + tr("renk bulundu"), a.icon, onClick = { open = if (open == a.id) "" else a.id })
            if (open == a.id) {
                if (list.isEmpty()) Hint("Bu One UI sürümünde bu bölümün rengi yok; aşağıdan tek tek arayabilirsin.")
                else Swatches { paint(a.id, list, it) }
            }
        }
    }
    Label("Tüm renkler")
    NCard {
        OutlinedTextField(q, { q = it.lowercase() }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Renk adında ara…")) }, singleLine = true, colors = nFieldColors(), textStyle = MonoStyle)
        if (q.length >= 3) all.filter { q in it }.take(20).forEach { n ->
            Text(n, style = MonoStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { open = if (open == "#$n") "" else "#$n" }.padding(vertical = 8.dp))
            if (open == "#$n") Swatches { paint("one" + (n.hashCode() and 0xffffff), listOf(n), it) }
        }
    }
}

@Composable
private fun rememberSaveableString() = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
