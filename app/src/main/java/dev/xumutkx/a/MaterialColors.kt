package dev.xumutkx.a

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** ColorBlendr tarzı: Material You paletini tohum renginden üretip fabricated overlay ile uygular. */
const val MY_RESET = "for o in \$(cmd overlay list | grep -o 'com.android.shell:AMy_[A-Za-z0-9_]*'); do cmd overlay disable --user current \$o; done; true"

private val MY_SHADES = listOf(0 to 1f, 10 to .99f, 50 to .95f, 100 to .90f, 200 to .80f, 300 to .70f, 400 to .60f, 500 to .50f, 600 to .40f, 700 to .30f, 800 to .20f, 900 to .10f, 1000 to 0f)
private val MY_SEEDS = listOf("D71921", "FF6D00", "FFC400", "00C853", "00B8D4", "2962FF", "7C4DFF", "C51162", "9E9E9E")
private val MY_STYLES = listOf("tonal" to "Sakin", "vivid" to "Canlı", "express" to "Zıt", "mono" to "Tek renk")

/** Her palet için (ad, ton → ARGB). */
private fun palettes(seed: String, style: String, sat: Float, bg: Float, black: Boolean): Map<String, List<Pair<Int, Int>>> {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(android.graphics.Color.parseColor("#$seed"), hsl)
    val h = hsl[0]
    val base = when (style) { "vivid" -> .95f; "mono" -> 0f; "express" -> .75f; else -> .55f } * sat
    val turn = if (style == "express") 120f else 60f
    val neutral = if (style == "mono") 0f else .08f * bg
    fun pal(hue: Float, s: Float, dark: Boolean = false) = MY_SHADES.map { (shade, light) ->
        var l = light
        if (dark && black) l = when (shade) { 900, 1000 -> 0f; 800 -> .07f; 700 -> .14f; else -> light }
        shade to ColorUtils.HSLToColor(floatArrayOf((hue + 360f) % 360f, s.coerceIn(0f, 1f), l))
    }
    return linkedMapOf(
        "system_accent1" to pal(h, base), "system_accent2" to pal(h, base * .35f), "system_accent3" to pal(h + turn, base * .6f),
        "system_neutral1" to pal(h, neutral, true), "system_neutral2" to pal(h, neutral * 2, true),
    )
}

private fun applyPalette(p: Map<String, List<Pair<Int, Int>>>) = p.flatMap { (name, shades) ->
    shades.map { (shade, argb) ->
        val o = "AMy_${name.removePrefix("system_")}_$shade"
        "cmd overlay fabricate --target android --name $o android:color/${name}_$shade 0x1c 0x${"%08x".format(argb)} && cmd overlay enable --user current com.android.shell:$o && echo OK"
    }
}.joinToString("; ") + "; true"

@Composable
fun MaterialYouCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { ctx.getSharedPreferences("material_you", Context.MODE_PRIVATE) }
    var seed by remember { mutableStateOf(store.getString("seed", "D71921")!!) }
    var style by remember { mutableStateOf(store.getString("style", "tonal")!!) }
    var sat by remember { mutableFloatStateOf(store.getFloat("sat", 1f)) }
    var bg by remember { mutableFloatStateOf(store.getFloat("bg", 1f)) }
    var black by remember { mutableStateOf(store.getBoolean("black", false)) }
    var hex by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val pal = remember(seed, style, sat, bg, black) { palettes(seed, style, sat, bg, black) }
    fun save() = store.edit().putString("seed", seed).putString("style", style).putFloat("sat", sat).putFloat("bg", bg).putBoolean("black", black).apply()

    Label("Material You renkleri")
    NCard {
        Hint("Sistem paletini seçtiğin renkten üretir. Material You kullanan uygulamalar ve One UI'ın bir kısmı değişir.")
        pal.values.forEach { shades ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(CircleShape)) {
                shades.forEach { (_, c) -> Box(Modifier.weight(1f).height(18.dp).background(Color(c))) }
            }
        }
        Spacer(Modifier.height(8.dp))
        PillRow {
            MY_SEEDS.forEach { c ->
                Box(Modifier.size(36.dp).clip(CircleShape).background(Color(("FF$c").toLong(16)))
                    .border(if (seed == c) 3.dp else 1.dp, if (seed == c) Color.White else MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable { seed = c; save() })
            }
        }
        OutlinedTextField(hex, { s -> hex = s.uppercase().filter { it in "0123456789ABCDEF" }.take(6); if (hex.length == 6) { seed = hex; save() } },
            Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text("HEX") }, singleLine = true, colors = nFieldColors(), textStyle = MonoStyle)
        Spacer(Modifier.height(8.dp))
        PillRow { MY_STYLES.forEach { (k, n) -> Pill(n, style == k) { style = k; save() } } }
        ValueSlider("Renk doygunluğu", sat, 0f..1.6f, fmt = { "${(it * 100).roundToInt()}%" }, onChange = {}) { sat = it; save() }
        ValueSlider("Arka plan doygunluğu", bg, 0f..3f, fmt = { "${(it * 100).roundToInt()}%" }, onChange = {}) { bg = it; save() }
        SwitchRow("Simsiyah arka plan", null, black, Icons.Rounded.DarkMode) { black = it; save() }
        NButton("Renkleri uygula", Modifier.fillMaxWidth()) {
            scope.launch {
                msg = tr("Uygulanıyor…")
                val r = Root.exec(applyPalette(pal))
                val ok = r.out.lines().count { it == "OK" }
                msg = tr("Uygulanan renk") + ": $ok/65" + if (ok < 65 && r.err.isNotBlank()) "\n" + r.err.take(200) else ""
                if (ok > 0) Guard.risky("true", MY_RESET)
            }
        }
        NOutlined("Sistem renklerine dön", Modifier.fillMaxWidth()) { scope.launch { Root.exec(MY_RESET); msg = "" } }
        if (msg.isNotBlank()) Text(msg, style = MonoStyle, color = NRed)
    }
}
