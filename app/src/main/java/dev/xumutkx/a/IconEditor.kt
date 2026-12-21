package dev.xumutkx.a

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Icon
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SIZE = 432 // 108 dp × 4 (adaptive ikon tuvali)
private val SWATCH = listOf("000000", "1C1C1C", "FFFFFF", "D71921", "FF6D00", "FFD600", "00C853", "2962FF", "AA00FF")

/** İkon tuvali: arka plan + (seçildiyse resim, değilse “A” ve nokta). Koordinatlar ic_fg ile aynı. */
private fun drawIcon(bg: Int, letter: Int, dot: Int, size: Float, image: Bitmap?): Bitmap {
    val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    c.drawColor(bg)
    c.save()
    c.scale(size, size, SIZE / 2f, SIZE / 2f)
    if (image != null) {
        // görünen alan ortadaki 72/108: resmi oraya ortadan kırparak yerleştir
        val side = minOf(image.width, image.height)
        val src = android.graphics.Rect((image.width - side) / 2, (image.height - side) / 2, (image.width + side) / 2, (image.height + side) / 2)
        c.drawBitmap(image, src, RectF(72f, 72f, 360f, 360f), paint)
    } else {
        c.scale(4f, 4f)
        fun x(v: Float) = 54f + (v - 200f) * 40f / 224f
        fun y(v: Float) = 54f + (v - 190f) * 40f / 224f
        val p = Path().apply { fillType = Path.FillType.EVEN_ODD }
        listOf(
            listOf(81f to 302f, 165f to 78f, 206f to 78f, 290f to 302f, 241f to 302f, 226f to 256f, 145.5f to 256f, 130f to 302f),
            listOf(185.5f to 134f, 158f to 218f, 213f to 218f),
        ).forEach { shape ->
            shape.forEachIndexed { i, (a, b) -> if (i == 0) p.moveTo(x(a), y(b)) else p.lineTo(x(a), y(b)) }
            p.close()
        }
        paint.color = letter; c.drawPath(p, paint)
        paint.color = dot; c.drawCircle(x(316f), y(113f), 23.5f * 40f / 224f, paint)
    }
    c.restore()
    return out
}

private fun pin(ctx: Context, bmp: Bitmap) {
    val sm = ctx.getSystemService(ShortcutManager::class.java)
    if (!sm.isRequestPinShortcutSupported) { Toast.makeText(ctx, tr("Bu ana ekran kısayol eklemeyi desteklemiyor."), Toast.LENGTH_LONG).show(); return }
    val s = ShortcutInfo.Builder(ctx, "a_custom").setShortLabel("A*")
        .setIcon(Icon.createWithAdaptiveBitmap(bmp))
        .setIntent(Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_MAIN))
        .build()
    // zaten sabitlendiyse ikonu yerinde güncellenir
    if (sm.pinnedShortcuts.any { it.id == "a_custom" }) { sm.updateShortcuts(listOf(s)); Toast.makeText(ctx, tr("✓ Uygulandı"), Toast.LENGTH_SHORT).show() }
    else sm.requestPinShortcut(s, null)
}

@Composable
fun IconEditorSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var bg by remember { mutableStateOf(Rules.str(ctx, "ic_bg", "000000")) }
    var letter by remember { mutableStateOf(Rules.str(ctx, "ic_letter", "FFFFFF")) }
    var dot by remember { mutableStateOf(Rules.str(ctx, "ic_dot", "FFFFFF")) }
    var size by remember { mutableFloatStateOf(1f) }
    var shape by remember { mutableIntStateOf(1) }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            image = withContext(Dispatchers.IO) {
                runCatching {
                    fun open() = ctx.contentResolver.openInputStream(uri)
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    open()?.use { BitmapFactory.decodeStream(it, null, o) }
                    val opts = BitmapFactory.Options().apply { inSampleSize = (minOf(o.outWidth, o.outHeight) / SIZE).coerceAtLeast(1) }
                    open()?.use { BitmapFactory.decodeStream(it, null, opts) }
                }.getOrNull()
            }
        }
    }
    fun argb(h: String) = ("FF$h").toLong(16).toInt()
    val bmp = remember(bg, letter, dot, size, image) { drawIcon(argb(bg), argb(letter), argb(dot), size, image) }
    val shapes = listOf("Yuvarlak" to CircleShape, "Squircle" to RoundedCornerShape(36), "Kare" to RoundedCornerShape(10))

    @Composable
    fun Colors(title: String, sel: String, set: (String) -> Unit) {
        Text(tr(title), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
        PillRow {
            SWATCH.forEach { h ->
                Box(Modifier.size(32.dp).clip(CircleShape).background(Color(argb(h)))
                    .border(if (sel == h) 3.dp else 1.dp, if (sel == h) NRed else MaterialTheme.colorScheme.outline, CircleShape).clickable { set(h) })
            }
        }
    }

    Label("İkon düzenleyici")
    NCard {
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            // başlatıcı gibi: tuvalin ortadaki 72/108'i görünür
            Box(Modifier.size(112.dp).clip(shapes[shape].second), contentAlignment = Alignment.Center) {
                Image(bmp.asImageBitmap(), null, Modifier.requiredSize(168.dp))
            }
        }
        PillRow { shapes.forEachIndexed { i, s -> Pill(s.first, shape == i) { shape = i } } }
        Hint("Şekil yalnızca önizleme: gerçek şekli ana ekranın belirler.")
        Colors("Arka plan", bg) { bg = it; Rules.setStr(ctx, "ic_bg", it) }
        if (image == null) {
            Colors("Harf", letter) { letter = it; Rules.setStr(ctx, "ic_letter", it) }
            Colors("Nokta", dot) { dot = it; Rules.setStr(ctx, "ic_dot", it) }
        }
        ValueSlider("Boyut", size, 0.6f..1.4f, fmt = { "${(it * 100).toInt()}%" }, onChange = { size = it }) { size = it }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NOutlined("Galeriden resim", Modifier.weight(1f)) { pick.launch("image/*") }
            if (image != null) NOutlined("Resmi kaldır", Modifier.weight(1f)) { image = null }
        }
        Spacer(Modifier.height(6.dp))
        NButton("Ana ekrana ekle", Modifier.fillMaxWidth()) { pin(ctx, bmp) }
        Hint("Hareketli (GIF) uygulama ikonu Android'de mümkün değil; seçtiğin GIF'in ilk karesi kullanılır.")
    }
}
