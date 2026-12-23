package dev.xumutkx.a

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

val NRed = Color(0xFFD71921)

private val DarkScheme = darkColorScheme(
    primary = Color.White, onPrimary = Color.Black,
    secondary = Color(0xFFBDBDBD), onSecondary = Color.Black,
    tertiary = NRed, onTertiary = Color.White,
    background = Color.Black, onBackground = Color.White,
    surface = Color.Black, onSurface = Color.White,
    surfaceVariant = Color(0xFF111111), onSurfaceVariant = Color(0xFF9E9E9E),
    surfaceContainer = Color(0xFF0C0C0C), surfaceContainerHigh = Color(0xFF151515),
    surfaceContainerHighest = Color(0xFF1C1C1C), surfaceContainerLow = Color(0xFF080808),
    outline = Color(0xFF2E2E2E), outlineVariant = Color(0xFF1F1F1F),
    error = NRed, onError = Color.White,
)

private val LightScheme = lightColorScheme(
    primary = Color.Black, onPrimary = Color.White,
    secondary = Color(0xFF424242), onSecondary = Color.White,
    tertiary = NRed, onTertiary = Color.White,
    background = Color.White, onBackground = Color.Black,
    surface = Color.White, onSurface = Color.Black,
    surfaceVariant = Color(0xFFF2F2F2), onSurfaceVariant = Color(0xFF616161),
    surfaceContainer = Color(0xFFF5F5F5), surfaceContainerHigh = Color(0xFFEEEEEE),
    surfaceContainerHighest = Color(0xFFE6E6E6), surfaceContainerLow = Color(0xFFFAFAFA),
    outline = Color(0xFFD6D6D6), outlineVariant = Color(0xFFE8E8E8),
    error = NRed, onError = Color.White,
)

val Mono = FontFamily.Monospace

@Composable
fun ATheme(dark: Boolean, content: @Composable () -> Unit) {
    val base = Typography()
    val typo = base.copy(
        displaySmall = base.displaySmall.copy(fontFamily = Mono, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
        headlineSmall = base.headlineSmall.copy(fontFamily = Mono, fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = base.labelSmall.copy(fontFamily = Mono, letterSpacing = 1.5.sp),
    )
    val scheme = if (dark) DarkScheme else LightScheme
    MaterialTheme(colorScheme = scheme, typography = typo) {
        // Surface olmadan çizilen Text/Icon'lar siyah kalmasın
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
    }
}

/** Nothing tarzı nokta matrisi arka plan. */
@Composable
fun DotGrid(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f)
    Canvas(modifier) {
        val step = 18.dp.toPx(); val r = 1.dp.toPx()
        var y = step / 2
        while (y < size.height) {
            var x = step / 2
            while (x < size.width) { drawCircle(c, r, Offset(x, y)); x += step }
            y += step
        }
    }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 18.dp, bottom = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(NRed))
        Spacer(Modifier.width(8.dp))
        Text(tr(text).uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun NCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .animateContentSize()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
fun Pill(text: String, selected: Boolean = false, modifier: Modifier = Modifier, icon: ImageVector? = null, image: androidx.compose.ui.graphics.ImageBitmap? = null, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier
            .clip(CircleShape)
            .background(if (selected) cs.primary else Color.Transparent)
            .border(1.dp, if (selected) cs.primary else cs.outline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (image != null) { Icon(image, null, Modifier.size(20.dp), tint = if (selected) cs.onPrimary else cs.onSurface); Spacer(Modifier.width(8.dp)) }
            else if (icon != null) { Icon(icon, null, Modifier.size(16.dp), tint = if (selected) cs.onPrimary else cs.onSurface); Spacer(Modifier.width(6.dp)) }
            Text(tr(text), color = if (selected) cs.onPrimary else cs.onSurface, fontFamily = Mono, fontSize = 13.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

/**
 * Düğme ızgarası: aynı gruptaki bütün düğmeler aynı en ve boydadır (en çok 4 sütun, uzun yazıda 2 sütun ve iki satır).
 * Renk noktası gibi küçük parçalar yan yana kendi boyunda dizilir.
 */
@Composable
fun PillRow(content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, Modifier.fillMaxWidth()) { items, c ->
        val gap = 8.dp.roundToPx()
        if (items.isEmpty()) return@Layout layout(c.minWidth, 0) {}
        val total = c.maxWidth
        val widest = items.maxOf { it.maxIntrinsicWidth(androidx.compose.ui.unit.Constraints.Infinity) }.coerceAtMost(total)
        fun cell(n: Int) = (total - gap * (n - 1)) / n
        val small = widest <= 56.dp.roundToPx()
        val cols = when {
            small -> ((total + gap) / (widest + gap)).coerceAtLeast(1)
            items.size == 1 -> 1
            else -> (minOf(4, items.size) downTo 2).firstOrNull { cell(it) >= widest } ?: 2
        }
        val w = if (small || items.size == 1) widest else cell(cols)
        val h = items.maxOf { it.maxIntrinsicHeight(w) }
        val placed = items.map { it.measure(androidx.compose.ui.unit.Constraints.fixed(w, h)) }
        val rows = (items.size + cols - 1) / cols
        layout(total, rows * h + (rows - 1) * gap) {
            placed.forEachIndexed { i, p -> p.placeRelative(i % cols * (w + gap), i / cols * (h + gap)) }
        }
    }
}

@Composable
fun NButton(text: String, modifier: Modifier = Modifier, danger: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Button(
        onClick = onClick, modifier = modifier, shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = if (danger) NRed else cs.primary, contentColor = if (danger) Color.White else cs.onPrimary)
    ) { Text(tr(text), fontFamily = Mono, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
}

@Composable
fun NOutlined(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier, shape = CircleShape, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Text(tr(text), fontFamily = Mono, color = MaterialTheme.colorScheme.onSurface, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
fun nSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
    checkedTrackColor = NRed,
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    uncheckedBorderColor = MaterialTheme.colorScheme.outline,
)

@Composable
fun IconBadge(icon: ImageVector, size: Int = 38, tint: Color = MaterialTheme.colorScheme.onSurface, bg: Color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size((size * 0.52f).dp), tint = tint)
    }
}

@Composable
fun SettingRow(title: String, sub: String? = null, icon: ImageVector? = null, onClick: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    val info = remember(title, L.en) { infoFor(title) }
    var sheet by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (info != null && matchesFocus(title)) { Focus.title = null; sheet = true } }
    if (sheet && info != null) InfoSheet(title, info, null, {}) { sheet = false }
    val click: (() -> Unit)? = onClick ?: info?.let { { sheet = true } }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).then(if (click != null) Modifier.clickable(onClick = click) else Modifier).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { IconBadge(icon); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(tr(title), style = MaterialTheme.typography.bodyLarge)
            val d = sub?.let { tr(it) }?.takeIf { !it.contains('_') || it.contains(' ') } ?: info?.text
            if (d != null) Text(d, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) { Spacer(Modifier.width(8.dp)); trailing() }
        else if (onClick != null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SwitchRow(title: String, sub: String? = null, checked: Boolean, icon: ImageVector? = null, onChange: (Boolean) -> Unit) {
    val info = remember(title, L.en) { infoFor(title) }
    var sheet by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (info != null && matchesFocus(title)) { Focus.title = null; sheet = true } }
    if (sheet && info != null) InfoSheet(title, info, checked, onChange) { sheet = false }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { if (info != null) sheet = true else onChange(!checked) }
        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { IconBadge(icon, tint = if (checked) Color.White else MaterialTheme.colorScheme.onSurface, bg = if (checked) NRed else MaterialTheme.colorScheme.surfaceContainerHighest); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(tr(title), style = MaterialTheme.typography.bodyLarge)
            val d = sub?.let { tr(it) }?.takeIf { !it.contains('_') || it.contains(' ') } ?: info?.text
            if (d != null) Text(d, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = nSwitchColors())
    }
}

/** Bir settings anahtarını okuyup root ile yazan anahtar. */
@Composable
fun SettingSwitch(title: String, ns: Ns, key: String, sub: String? = null, on: String = "1", off: String = "0", after: String = "", icon: ImageVector? = null) {
    val ctx = LocalContext.current
    val su = rememberSu()
    var v by remember { mutableStateOf(ctx.readSetting(ns, key) == on) }
    SwitchRow(title, sub, v, icon) { n ->
        v = n
        su(put(ns, key, if (n) on else off) + if (after.isNotEmpty()) "; $after" else "")
    }
}

@Composable
fun nSliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
)

@Composable
fun ValueSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, fmt: (Float) -> String, onChange: (Float) -> Unit, onDone: (Float) -> Unit) {
    var cur by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.padding(vertical = 4.dp)) {
        Row {
            Text(tr(title), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(fmt(cur), fontFamily = Mono, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = cur, onValueChange = { cur = it; onChange(it) }, onValueChangeFinished = { onDone(cur) },
            valueRange = range, steps = steps, colors = nSliderColors())
    }
}

@Composable
fun nFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    cursorColor = NRed,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
)

val MonoStyle = TextStyle(fontFamily = Mono, fontSize = 12.sp)

/** Root komutu çalıştırıp sonucu toast ile gösterir. */
@Composable
fun rememberSu(quiet: Boolean = false, onResult: (Res) -> Unit = {}): (String) -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(quiet) {
        { cmd: String ->
            scope.launch {
                val r = Root.exec(cmd)
                onResult(r)
                if (!r.ok) Toast.makeText(ctx, tr("Hata: ") + (r.err.ifBlank { r.out }.take(160).ifBlank { "kod ${r.code}" }), Toast.LENGTH_SHORT).show()
                else if (!quiet) Toast.makeText(ctx, tr("✓ Uygulandı"), Toast.LENGTH_SHORT).show()
            }
            Unit
        }
    }
}

@Composable
fun Confirm(title: String, text: String, onYes: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(tr(title), fontFamily = Mono) },
        text = { Text(tr(text)) },
        confirmButton = { TextButton({ onYes(); onDismiss() }) { Text(tr("EVET"), color = NRed, fontFamily = Mono) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("VAZGEÇ"), color = MaterialTheme.colorScheme.onSurface, fontFamily = Mono) } },
    )
}

/** A'nın kendi tercihine bağlı anahtar. */
@Composable
fun FlagSwitch(title: String, key: String, sub: String? = null, icon: ImageVector? = null, onChange: (Boolean) -> Unit = {}) {
    val ctx = LocalContext.current
    var v by remember { mutableStateOf(Rules.flag(ctx, key)) }
    SwitchRow(title, sub, v, icon) { v = it; Rules.setFlag(ctx, key, it); onChange(it) }
}

@Composable
fun Hint(text: String) = Text(tr(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))

@Composable
fun NDivider() = HorizontalDivider(Modifier.padding(vertical = 2.dp), color = MaterialTheme.colorScheme.outlineVariant)
