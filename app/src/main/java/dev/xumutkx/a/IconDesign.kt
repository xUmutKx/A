package dev.xumutkx.a

import android.graphics.*
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Theme Park / Hex tarzı ikon tasarımı: şekil, plaka (düz/gradyan), çerçeve, boyut, derinlik. */
data class Design(
    val shape: String = "orig", val plate: Int = 0, val plate2: Int = 0, val rim: Int = 0,
    val scale: Float = 1f, val depth: Boolean = false,
    // Theme Park'taki düzenleme: konum, döndürme, plaka açısı, ikon rengi ve efekt
    val x: Float = 0f, val y: Float = 0f, val rot: Float = 0f, val angle: Float = 45f, val rimW: Float = 0.03f,
    val tint: Int = 0, val fx: String = "none", val c1: Int = 0xFF7E57C2.toInt(), val c2: Int = 0xFF3BC9DB.toInt(),
    val power: Float = 0.7f, val light: Float = 225f, val flat: Boolean = false,
) {
    val isDefault get() = this == Design()
    fun encode() = listOf(shape, plate, plate2, rim, scale, depth, x, y, rot, angle, rimW, tint, fx, c1, c2, power, light, flat).joinToString("|")
    /** Yalnızca efekt ayarlarını başka tasarımdan alır. */
    fun withFx(o: Design) = copy(fx = o.fx, c1 = o.c1, c2 = o.c2, power = o.power, light = o.light, angle = if (plate == 0) o.angle else angle)
    companion object {
        fun decode(s: String): Design? = runCatching {
            val p = s.split('|')
            fun i(n: Int) = p[n].toInt()
            fun f(n: Int) = p[n].toFloat()
            Design(p[0], i(1), i(2), i(3), f(4), p[5].toBoolean(), f(6), f(7), f(8), f(9), f(10), i(11), p[12], i(13), i(14), f(15), f(16), p[17].toBoolean())
        }.getOrNull()
    }
}

/**
 * Theme Park'taki gibi katmanlı ikon: ön katman (0..1 konum / boyut) + arka plan + maske.
 * d0: ikonun pakette kayıtlı kendi rengi ve efekti.
 */
class Layers(val fg: Bitmap?, val bg: Bitmap? = null, val mask: Bitmap? = null, val x: Float = 0f, val y: Float = 0f, val scale: Float = 1f, val d0: Design = Design())

/** Son uygulanan düzenleme: aynı görünümü başka ikona tek dokunuşla vermek için. */
object LastDesign { var d by mutableStateOf<Design?>(null) }

val SHADERS = listOf("none" to "Yok", "emboss" to "Kabartma", "glass" to "Cam", "gradient" to "Gradyan", "duotone" to "İki ton", "grain" to "Film greni")

/** İkonun piksellerine renk ve efekt uygular (Theme Park'ın gölgelendiricilerinin karşılığı, A'nın kendi kodu). */
fun shadeIcon(src: Bitmap, d: Design): Bitmap {
    if (d.tint == 0 && d.fx == "none") return src
    val w = src.width; val h = src.height; val n = w * h
    val px = IntArray(n); src.getPixels(px, 0, w, 0, 0, w, h)
    val lum = FloatArray(n) { val p = px[it]; (0.299f * (p shr 16 and 255) + 0.587f * (p shr 8 and 255) + 0.114f * (p and 255)) / 255f }
    val height = FloatArray(n) { (px[it] ushr 24) / 255f * (0.35f + 0.65f * lum[it]) }
    fun ht(x: Int, y: Int) = if (x < 0 || y < 0 || x >= w || y >= h) 0f else height[y * w + x]
    val a = Math.toRadians(d.light.toDouble()); val lx = Math.cos(a).toFloat(); val ly = Math.sin(a).toFloat()
    val g = Math.toRadians(d.angle.toDouble()); val gx = Math.cos(g).toFloat(); val gy = Math.sin(g).toFloat()
    val span = (Math.abs(gx) + Math.abs(gy)).coerceAtLeast(0.01f)
    val rnd = java.util.Random(7); val st = maxOf(1, w / 96); val k = d.power
    fun ch(c: Int, s: Int) = (c shr s and 255) / 255f
    val out = IntArray(n)
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x; val p = px[i]; var al = (p ushr 24) / 255f
        if (al == 0f) continue
        var r = ch(p, 16); var gr = ch(p, 8); var b = ch(p, 0); val l = lum[i]
        if (d.tint != 0) {
            val tr = ch(d.tint, 16); val tg = ch(d.tint, 8); val tb = ch(d.tint, 0)
            if (d.flat) { r = tr; gr = tg; b = tb }
            else { // açık-koyu korunur: siyah → renk → beyaz
                fun m(c: Float) = if (l < 0.5f) c * (0.25f + 1.5f * l) else c + (1f - c) * (2f * l - 1f) * 0.9f
                r = m(tr); gr = m(tg); b = m(tb)
            }
        }
        fun mix(cr: Float, cg: Float, cb: Float, t: Float) { r += (cr - r) * t; gr += (cg - gr) * t; b += (cb - b) * t }
        fun add(v: Float) { r += v; gr += v; b += v }
        val edge = if (d.fx == "emboss" || d.fx == "glass" || d.fx == "gradient")
            (ht(x + st, y) - ht(x - st, y)) * lx + (ht(x, y + st) - ht(x, y - st)) * ly else 0f
        when (d.fx) {
            "emboss" -> add(-edge * k * 0.9f)
            "glass" -> {
                mix(ch(d.c1, 16), ch(d.c1, 8), ch(d.c1, 0), 0.6f * k)
                val hi = Math.abs(edge) * k; mix(ch(d.c2, 16), ch(d.c2, 8), ch(d.c2, 0), hi.coerceAtMost(1f))
                al *= (1f - 0.45f * k + hi * 0.5f).coerceIn(0f, 1f)
            }
            "gradient" -> {
                val t = (((x - w / 2f) * gx + (y - h / 2f) * gy) / (w * span) + 0.5f).coerceIn(0f, 1f); val sh = 0.65f + 0.35f * l
                fun c(s: Int) = (ch(d.c1, s) + (ch(d.c2, s) - ch(d.c1, s)) * t) * sh
                mix(c(16), c(8), c(0), k); add(-edge * 0.25f)
            }
            "duotone" -> {
                fun c(s: Int) = ch(d.c1, s) + (ch(d.c2, s) - ch(d.c1, s)) * l
                mix(c(16), c(8), c(0), k)
            }
            "grain" -> { val q = 0.299f * r + 0.587f * gr + 0.114f * b; mix(q, q, q, k); add((rnd.nextFloat() - 0.5f) * 0.45f * k) }
        }
        fun o(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        out[i] = (o(al) shl 24) or (o(r) shl 16) or (o(gr) shl 8) or o(b)
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

val SHAPES = listOf("orig" to "Orijinal", "circle" to "Daire", "squircle" to "Squircle", "round" to "Yuvarlak kare", "tear" to "Damla", "hex" to "Altıgen", "shield" to "Kalkan")
val PLATES: List<Pair<Int, Int>> = listOf(
    0 to 0, 0xFF000000.toInt() to 0xFF000000.toInt(), 0xFFFFFFFF.toInt() to 0xFFFFFFFF.toInt(), 0xFF1C1C1E.toInt() to 0xFF3A3A3C.toInt(),
    0xFFE53935.toInt() to 0xFFFF6F60.toInt(), 0xFF3B9DC0.toInt() to 0xFF76A2F1.toInt(), 0xFF7E57C2.toInt() to 0xFFC097C5.toInt(),
    0xFF2E7D32.toInt() to 0xFF81C784.toInt(), 0xFFF19F8D.toInt() to 0xFFD399A6.toInt(), 0xFFFFB300.toInt() to 0xFFFFE082.toInt(),
)

private fun shapePath(shape: String, s: Float): Path {
    val p = Path(); val r = s / 2f
    when (shape) {
        "circle" -> p.addCircle(r, r, r, Path.Direction.CW)
        "round" -> p.addRoundRect(RectF(0f, 0f, s, s), s * 0.22f, s * 0.22f, Path.Direction.CW)
        "squircle" -> { // süper-elips n=4
            val n = 4.0; val pts = 120
            for (i in 0..pts) { val t = i * 2 * Math.PI / pts; val c = Math.cos(t); val sn = Math.sin(t)
                val x = r + r * Math.signum(c) * Math.pow(Math.abs(c), 2 / n); val y = r + r * Math.signum(sn) * Math.pow(Math.abs(sn), 2 / n)
                if (i == 0) p.moveTo(x.toFloat(), y.toFloat()) else p.lineTo(x.toFloat(), y.toFloat()) }
            p.close()
        }
        "tear" -> { p.addRoundRect(RectF(0f, 0f, s, s), floatArrayOf(r, r, r, r, r, r, s * 0.08f, s * 0.08f), Path.Direction.CW) }
        "hex" -> { for (i in 0 until 6) { val a = Math.PI / 3 * i - Math.PI / 2; val x = (r + r * Math.cos(a)).toFloat(); val y = (r + r * Math.sin(a)).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close() }
        "shield" -> { p.moveTo(s * .5f, s * .03f); p.quadTo(s * .75f, s * .12f, s * .91f, s * .14f); p.lineTo(s * .91f, s * .48f)
            p.cubicTo(s * .91f, s * .74f, s * .73f, s * .9f, s * .5f, s * .98f); p.cubicTo(s * .27f, s * .9f, s * .09f, s * .74f, s * .09f, s * .48f)
            p.lineTo(s * .09f, s * .14f); p.quadTo(s * .25f, s * .12f, s * .5f, s * .03f); p.close() }
        else -> p.addRect(0f, 0f, s, s, Path.Direction.CW)
    }
    return p
}

/** Çizgeyi kare bitmap'e çevirir; adaptif ikonlarda görünen orta bölge alınır. */
fun drawableBitmap(d: Drawable, size: Int = 192): Bitmap {
    val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); val c = Canvas(b)
    if (d is AdaptiveIconDrawable) { val s = (size * 1.5f).toInt(); val o = -(s - size) / 2; d.setBounds(o, o, o + s, o + s) } else d.setBounds(0, 0, size, size)
    d.draw(c); return b
}

/** Theme Park kurulu (ya da bir kez görülmüş) ise onun şekil maskeleri; yoksa A'nın kendi şekilleri kalır. */
object TpShapes {
    private val mem = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()
    private val NAMES = listOf("roundrect", "roundsquare", "onedot", "teardrop", "clover", "pebble", "star", "star_12", "star_36", "chat", "cloud", "cloud2", "heart", "ribon",
        "rect2", "hexagon", "shield", "apple", "avocado", "frog", "smile_face", "thumb_up")
    var names by mutableStateOf<List<String>>(emptyList()); private set
    fun load(ctx: android.content.Context) {
        if (names.isNotEmpty()) return
        val dir = java.io.File(ctx.filesDir, "tpshapes").apply { mkdirs() }
        val res = runCatching { ctx.packageManager.getResourcesForApplication("com.samsung.android.themedesigner") }.getOrNull()
        names = NAMES.filter { n ->
            val f = java.io.File(dir, "$n.png")
            if (!f.exists() && res != null) runCatching {
                val id = res.getIdentifier("icon_mask_$n", "drawable", "com.samsung.android.themedesigner")
                if (id != 0) f.outputStream().use { drawableBitmap(res.getDrawable(id, null)).compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            (if (f.exists()) BitmapFactory.decodeFile(f.path) else null)?.let { mem[n] = it; true } ?: false
        }
    }
    fun mask(shape: String): Bitmap? = mem[shape.removePrefix("tp:")]
}

fun applyDesign(src: Bitmap, d: Design, size: Int = 192): Bitmap {
    if (d.isDefault) return Bitmap.createScaledBitmap(src, size, size, true)
    val k = if (d.shape == "orig" && d.plate == 0) 1f else 0.78f
    return renderLayers(Layers(src, x = (1 - k) / 2, y = (1 - k) / 2, scale = k), d, size)
}

private val SOFT get() = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

/** Katmanları birleştirir: plaka ya da arka plan → ön katman → şekil → efekt → çerçeve. */
fun renderLayers(l: Layers, d: Design, size: Int = 192): Bitmap {
    val s = size.toFloat(); val full = RectF(0f, 0f, s, s)
    val color = d.copy(fx = "none")
    var out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); var c = Canvas(out)
    val shaped = d.shape != "orig"
    if (d.plate != 0 || d.plate2 != 0) c.drawRect(full, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val a = Math.toRadians(d.angle.toDouble()); val k = (Math.abs(Math.cos(a)) + Math.abs(Math.sin(a))).toFloat() * s / 2
        val dx = Math.cos(a).toFloat() * k; val dy = Math.sin(a).toFloat() * k
        shader = LinearGradient(s / 2 - dx, s / 2 - dy, s / 2 + dx, s / 2 + dy, d.plate, d.plate2, Shader.TileMode.CLAMP) })
    else l.bg?.let { b ->
        val bg = if (d.flat) b else shadeIcon(b, color)
        if (shaped) c.drawColor(bg.getPixel(bg.width / 2, bg.height / 2)) // kendi şekli olan zemin yeni şekli doldursun
        c.drawBitmap(bg, null, full, SOFT)
    }
    l.fg?.let { f ->
        val w = s * l.scale * d.scale; val cx = s * (l.x + l.scale / 2 + d.x); val cy = s * (l.y + l.scale / 2 + d.y)
        c.save(); c.rotate(d.rot, cx, cy)
        c.drawBitmap(shadeIcon(f, color), null, RectF(cx - w / 2, cy - w / 2, cx + w / 2, cy + w / 2), SOFT)
        c.restore()
    }
    val tp = if (d.shape.startsWith("tp:")) TpShapes.mask(d.shape) else null
    val path = if (shaped && tp == null && !d.shape.startsWith("tp:")) shapePath(d.shape, s) else null
    val mask = tp ?: if (shaped) null else l.mask ?: l.bg
    val cut = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    if (path != null) {
        val m = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); Canvas(m).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG))
        c.drawBitmap(m, 0f, 0f, cut)
    } else if (mask != null) c.drawBitmap(mask, null, full, cut)
    if (d.fx != "none") { out = shadeIcon(out, d.copy(tint = 0)).copy(Bitmap.Config.ARGB_8888, true); c = Canvas(out) }
    if (d.depth) c.drawRect(full, Paint().apply { shader = LinearGradient(0f, 0f, 0f, s, 0x33FFFFFF, 0x33000000, Shader.TileMode.CLAMP); xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) })
    if (d.rim != 0) {
        if (mask != null) { // çerçeve: aynı maskenin boyalı hali altta, ikon biraz küçük üstte
            val r = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); val rc = Canvas(r); val o = s * d.rimW
            rc.drawBitmap(mask, null, full, SOFT.apply { colorFilter = PorterDuffColorFilter(d.rim, PorterDuff.Mode.SRC_IN) })
            rc.drawBitmap(out, null, RectF(o, o, s - o, s - o), SOFT); out = r
        } else c.drawPath(path ?: shapePath("orig", s), Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = s * d.rimW; this.color = d.rim })
    }
    return out
}

private val INKS = listOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFE53935.toInt(), 0xFFFF6D00.toInt(), 0xFFFFD600.toInt(), 0xFF00C853.toInt(), 0xFF3BC9DB.toInt(), 0xFF2962FF.toInt(), 0xFF7E57C2.toInt(), 0xFFEC407A.toInt())

/** Hazır renkler + "#": serbest renk. none: "∅" seçeneği. */
@Composable
fun ColorPick(title: String, sel: Int, none: Boolean = false, onPick: (Int) -> Unit) {
    var free by remember { mutableStateOf(false) }
    Text(tr(title), style = MonoStyle)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        @Composable
        fun dot(c: Int, text: String?, on: Boolean, click: () -> Unit) = Box(Modifier.size(28.dp).clip(CircleShape).background(if (c == 0) Color(0xFF444444) else Color(c))
            .border(if (on) 2.dp else 1.dp, if (on) NRed else MaterialTheme.colorScheme.outline, CircleShape).clickable(onClick = click), Alignment.Center) { if (text != null) Text(text, fontSize = 12.sp, color = Color.White) }
        if (none) dot(0, "∅", sel == 0) { onPick(0) }
        dot(if (sel != 0 && sel !in INKS) sel else 0, "#", sel != 0 && sel !in INKS) { free = true }
        INKS.forEach { c -> dot(c, null, sel == c) { onPick(c) } }
    }
    if (free) ColorDialog(tr(title), if (sel == 0) -1 else sel, null, { free = false }) { h -> free = false; onPick(("FF$h").toLong(16).toInt()) }
}

@Composable
private fun Knob(title: String, v: Float, r: ClosedFloatingPointRange<Float>, fmt: (Float) -> String, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) { Text(tr(title), Modifier.weight(1f), style = MonoStyle); Text(fmt(v), style = MonoStyle) }
    Slider(v, onChange, Modifier.height(32.dp), valueRange = r, colors = nSliderColors())
}

@Composable
fun DesignControls(d: Design, start: Design = Design(), onChange: (Design) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { TpShapes.load(ctx) } }
    var tab by remember { mutableStateOf("Yerleşim") }
    val pct: (Float) -> String = { "${(it * 100).toInt()}%" }; val deg: (Float) -> String = { "${it.toInt()}°" }
    PillRow { listOf("Yerleşim", "Şekil", "Renk", "Efekt").forEach { t -> Pill(t, tab == t) { tab = t } } }
    when (tab) {
        "Yerleşim" -> {
            Knob("Boyut", d.scale, 0.3f..1.8f, pct) { onChange(d.copy(scale = it)) }
            Knob("Yatay", d.x, -0.5f..0.5f, pct) { onChange(d.copy(x = it)) }
            Knob("Dikey", d.y, -0.5f..0.5f, pct) { onChange(d.copy(y = it)) }
            Knob("Döndür", d.rot, -180f..180f, deg) { onChange(d.copy(rot = it)) }
            Hint("Önizlemeyi parmağınla sürükleyip iki parmakla da büyütebilirsin.")
        }
        "Şekil" -> {
            PillRow { SHAPES.forEach { (k, n) -> Pill(n, d.shape == k) { onChange(d.copy(shape = k)) } } }
            if (TpShapes.names.isNotEmpty()) {
                Text(tr("Theme Park şekilleri"), style = MonoStyle)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TpShapes.names.forEach { n ->
                        val on = d.shape == "tp:$n"
                        Box(Modifier.size(44.dp).clip(CircleShape).border(if (on) 2.dp else 1.dp, if (on) NRed else MaterialTheme.colorScheme.outline, CircleShape).clickable { onChange(d.copy(shape = "tp:$n")) }, Alignment.Center) {
                            TpShapes.mask(n)?.let { b -> Icon(remember(b) { b.asImageBitmap() }, n, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface) }
                        }
                    }
                }
            }
            ColorPick("Çerçeve", d.rim, none = true) { onChange(d.copy(rim = it)) }
            if (d.rim != 0) Knob("Çerçeve kalınlığı", d.rimW, 0.01f..0.12f, pct) { onChange(d.copy(rimW = it)) }
            PillRow { Pill("3B derinlik", d.depth) { onChange(d.copy(depth = !d.depth)) } }
        }
        "Renk" -> {
            ColorPick("İkon rengi", d.tint, none = true) { onChange(d.copy(tint = it)) }
            if (d.tint != 0) PillRow { Pill("Tonlu", !d.flat) { onChange(d.copy(flat = false)) }; Pill("Düz boya", d.flat) { onChange(d.copy(flat = true)) } }
            Text(tr("Plaka"), style = MonoStyle)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PLATES.forEach { (a, b) ->
                    val sel = d.plate == a && d.plate2 == b
                    val br = if (a == 0) androidx.compose.ui.graphics.SolidColor(Color(0xFF444444)) else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(a), Color(b)))
                    Box(Modifier.size(28.dp).clip(CircleShape).background(br).border(if (sel) 2.dp else 1.dp, if (sel) NRed else MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { onChange(d.copy(plate = a, plate2 = b)) }, Alignment.Center) { if (a == 0) Text("∅", fontSize = 12.sp, color = Color.White) }
                }
            }
            ColorPick("Plaka rengi 1", d.plate, none = true) { onChange(if (it == 0) d.copy(plate = 0, plate2 = 0) else d.copy(plate = it, plate2 = if (d.plate2 == 0 || d.plate2 == d.plate) it else d.plate2)) }
            if (d.plate != 0) {
                ColorPick("Plaka rengi 2", d.plate2) { onChange(d.copy(plate2 = it)) }
                Knob("Gradyan açısı", d.angle, 0f..360f, deg) { onChange(d.copy(angle = it)) }
            }
        }
        else -> {
            PillRow { SHADERS.forEach { (k, n) -> Pill(n, d.fx == k) { onChange(d.copy(fx = k)) } } }
            if (d.fx != "none") Knob("Etki gücü", d.power, 0f..1f, pct) { onChange(d.copy(power = it)) }
            if (d.fx == "emboss" || d.fx == "glass") Knob("Işık yönü", d.light, 0f..360f, deg) { onChange(d.copy(light = it)) }
            if (d.fx == "gradient") Knob("Gradyan açısı", d.angle, 0f..360f, deg) { onChange(d.copy(angle = it)) }
            if (d.fx == "glass" || d.fx == "gradient" || d.fx == "duotone") {
                ColorPick(if (d.fx == "glass") "Cam rengi" else "Renk 1", d.c1) { onChange(d.copy(c1 = it)) }
                ColorPick(if (d.fx == "glass") "Işık rengi" else "Renk 2", d.c2) { onChange(d.copy(c2 = it)) }
            }
        }
    }
    PillRow {
        LastDesign.d?.takeIf { it != d }?.let { l -> Pill("Son düzenlemem") { onChange(l) } }
        if (d != start) Pill("Düzenlemeyi sıfırla") { onChange(start) }
    }
}
