package dev.xumutkx.a

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.widget.ImageView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.launch
import java.nio.ByteBuffer

/** Seçili ikon-paketi resmi: sonra bir uygulamaya dokununca ona uygulanır. */
object PackPick { var pending by mutableStateOf<ImageBitmap?>(null) }

private fun bmpOf(i: ImageBitmap): Bitmap = i.asAndroidBitmap()

private const val VID_MAGIC = 0x56494431

/** Videodan kare dizisi: [magic][frameMs][n]{[len][png]}. Launcher bunu AnimationDrawable yapar. */
fun videoFrames(ctx: android.content.Context, uri: android.net.Uri, size: Int = 128): List<Bitmap> {
    val r = android.media.MediaMetadataRetriever()
    return try {
        r.setDataSource(ctx, uri)
        val dur = (r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 1000L).coerceAtLeast(200L)
        val len = minOf(dur, 3000L); val n = (len / 125L).toInt().coerceIn(4, 24)
        (0 until n).mapNotNull { i ->
            r.getScaledFrameAtTime(i * len * 1000L / n, android.media.MediaMetadataRetriever.OPTION_CLOSEST, size * 2, size * 2)?.let { f ->
                val m = minOf(f.width, f.height); Bitmap.createScaledBitmap(Bitmap.createBitmap(f, (f.width - m) / 2, (f.height - m) / 2, m, m), size, size, true)
            }
        }
    } catch (_: Throwable) { emptyList() } finally { runCatching { r.release() } }
}

fun encodeFrames(frames: List<Bitmap>, d: Design, ms: Int): ByteArray {
    val o = java.io.ByteArrayOutputStream(); val w = java.io.DataOutputStream(o)
    w.writeInt(VID_MAGIC); w.writeInt(ms); w.writeInt(frames.size)
    frames.forEach { f ->
        val b = java.io.ByteArrayOutputStream(); applyDesign(f, d, f.width).compress(Bitmap.CompressFormat.PNG, 100, b)
        w.writeInt(b.size()); w.write(b.toByteArray())
    }
    return o.toByteArray()
}

fun decodeFrames(b: ByteArray): List<Bitmap> = runCatching {
    val r = java.io.DataInputStream(java.io.ByteArrayInputStream(b))
    if (r.readInt() != VID_MAGIC) return emptyList()
    r.readInt(); val n = r.readInt()
    (0 until n).map { val l = r.readInt(); val x = ByteArray(l); r.readFully(x); android.graphics.BitmapFactory.decodeByteArray(x, 0, l) }
}.getOrDefault(emptyList())

/**
 * Bir ikonu değiştir (Theme Park + Hex tarzı): galeriden, ikon paketinden, videodan (hareketli), şekil / plaka / çerçeve / efekt.
 * res=true: sistem ikonu (durum çubuğu, Ayarlar…); key = "res~paket~ad".
 */
@Composable
fun IconEditDialog(pkg: String, label: String, onDismiss: () -> Unit, onChanged: () -> Unit, res: Boolean = false) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val over = remember { IconStore.list(ctx)[pkg] }
    var base by remember { mutableStateOf<Bitmap?>(null) }          // seçilen / orijinal hareketsiz resim
    var anim by remember { mutableStateOf<ByteArray?>(null) }       // GIF / WebP baytları
    var animExt by remember { mutableStateOf("gif") }
    var frames by remember { mutableStateOf<List<Bitmap>?>(null) }  // video kareleri
    var fx by remember { mutableStateOf(over?.effect ?: "none") }
    var design by remember { mutableStateOf(Design()) }
    var packOpen by remember { mutableStateOf(false) }
    var src by remember { mutableStateOf("") }                      // hazır kaynak: orig / fg / mono
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        PackPick.pending?.let { base = bmpOf(it); PackPick.pending = null }
        if (base == null) {
            val cur = IconStore.bytes(ctx, pkg)
            if (cur != null && over != null) when (over.ext) {
                "png" -> base = android.graphics.BitmapFactory.decodeByteArray(cur, 0, cur.size)
                "vid" -> frames = decodeFrames(cur)
                else -> { anim = cur; animExt = over.ext }
            }
        }
        if (base == null && anim == null && frames == null && !res)
            base = runCatching { drawableBitmap(ctx.packageManager.getApplicationIcon(pkg)) }.getOrNull()
    }
    fun applyNow(close: Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val a = anim; val f = frames; val b = base
                if (a == null && !design.isDefault) LastDesign.d = design
                when {
                    a != null -> IconStore.save(ctx, pkg, a, animExt, fx)
                    f != null && f.isNotEmpty() -> IconStore.save(ctx, pkg, encodeFrames(f, design, 125), "vid", fx)
                    b != null -> IconStore.saveBitmap(ctx, pkg, applyDesign(b, design), fx)
                    over != null -> IconStore.setEffect(ctx, pkg, fx)
                }
            }
            if (res) Root.exec(REFRESH_ONEUI) else IconStore.refreshLauncher()
            busy = false; onChanged()
            if (close) onDismiss() else note = if (L.en) "Applied" else "Uygulandı"
        }
    }
    fun pickImage(uri: android.net.Uri) = runCatching {
        val b = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        val type = ctx.contentResolver.getType(uri).orEmpty()
        val d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(b)))
        if (d is AnimatedImageDrawable) { anim = b; animExt = if ("gif" in type) "gif" else "webp"; base = null; frames = null }
        else {
            base = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(b))) { dec, info, _ ->
                val s = 256f / maxOf(info.size.width, info.size.height); if (s < 1f) dec.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
            }.copy(Bitmap.Config.ARGB_8888, false); anim = null; frames = null
        }
        src = ""
    }
    val pickImg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) note = if (pickImage(uri).isSuccess) tr("Seçildi. Düzenle, sonra UYGULA.") else tr("Resim okunamadı.") }
    val pickVid = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            note = tr("Video kareleri çıkarılıyor…")
            val f = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { videoFrames(ctx, uri) }
            if (f.isEmpty()) note = tr("Video okunamadı.") else { frames = f; anim = null; base = null; src = ""; note = tr("Seçildi. Düzenle, sonra UYGULA.") }
        }
    }

    val tr = rememberInfiniteTransition(label = "fx")
    val t by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val ph = (t * 2 * Math.PI).toFloat()
    val fr = frames
    val frameIdx = if (fr != null && fr.isNotEmpty()) ((t * fr.size).toInt()).coerceIn(0, fr.size - 1) else 0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(label, fontFamily = Mono, maxLines = 1) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth().height(110.dp).pointerInput(anim == null) {
                    if (anim == null) detectTransformGestures { _, pan, zoom, _ ->
                        val side = 84.dp.toPx()
                        design = design.copy(x = (design.x + pan.x / side).coerceIn(-0.5f, 0.5f), y = (design.y + pan.y / side).coerceIn(-0.5f, 0.5f), scale = (design.scale * zoom).coerceIn(0.3f, 1.8f))
                    }
                }, contentAlignment = Alignment.Center) {
                    val m = Modifier.size(84.dp).graphicsLayer {
                        when (fx) {
                            "pulse" -> { val s = 1f + 0.08f * Math.sin(ph.toDouble() * 2).toFloat(); scaleX = s; scaleY = s }
                            "bounce" -> translationY = -Math.abs(Math.sin(ph.toDouble() * 1.5)).toFloat() * 10.dp.toPx()
                            "shake" -> rotationZ = if (t < 0.25f) (Math.sin(ph.toDouble() * 18) * 6).toFloat() else 0f
                            "spin" -> rotationZ = t * 360f
                            "float" -> translationY = Math.sin(ph.toDouble()).toFloat() * 4.dp.toPx()
                        }
                    }
                    val a = anim
                    when {
                        a != null -> AndroidView({ c -> ImageView(c).also { iv -> runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(a))).also { d -> iv.setImageDrawable(d); (d as? AnimatedImageDrawable)?.start() } } } }, m)
                        fr != null && fr.isNotEmpty() -> Image(remember(frameIdx, design) { applyDesign(fr[frameIdx], design, 128).asImageBitmap() }, label, m)
                        base != null -> Image(remember(base, design) { applyDesign(base!!, design).asImageBitmap() }, label, m)
                    }
                }
                NButton("İkon paketinden seç", Modifier.fillMaxWidth()) { packOpen = true }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NOutlined("Galeri", Modifier.weight(1f)) { pickImg.launch("image/*") }
                    NOutlined("Video", Modifier.weight(1f)) { pickVid.launch("video/*") }
                }
                if (!res) PillRow {
                    listOf("orig" to "Kendi ikonu", "fg" to "Ön katman", "mono" to "Tek renk").forEach { (k, n) ->
                        Pill(n, src == k) { scope.launch {
                            val b = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { iconLayer(ctx, pkg, k) }
                            if (b == null) note = tr("Bu uygulamada bu katman yok.") else { base = b; anim = null; frames = null; src = k; note = "" }
                        } }
                    }
                }
                if (anim == null) DesignControls(design) { design = it }
                if (!res) {
                    Text(tr("Hareket"), style = MonoStyle)
                    PillRow { IconStore.EFFECTS.forEach { (k, n) -> Pill(n, fx == k) { fx = k } } }
                }
                if (over != null) NOutlined(tr("Orijinaline dön"), Modifier.fillMaxWidth()) {
                    IconStore.clear(ctx, pkg); scope.launch { if (res) Root.exec(REFRESH_ONEUI) else IconStore.refreshLauncher() }; onChanged(); onDismiss()
                }
                if (note.isNotBlank()) Text(note, fontSize = 11.sp, color = NRed)
                Text(tr(if (res) "Sistem ikonu SystemUI'da değişir; uygulayınca SystemUI yenilenir (kısa ekran kararması olabilir)."
                    else "Launcher ve SystemUI'de görünür; uygulayınca launcher yenilenir. Hareket efektleri deneysel: launcher ikonu hareketsiz çizerse sabit kalır."),
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { applyNow(true) }) { Text(tr("UYGULA"), color = NRed, fontFamily = Mono) }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr("VAZGEÇ"), color = MaterialTheme.colorScheme.onSurface, fontFamily = Mono) } },
    )
    if (packOpen) PackPicker(if (res) null else pkg, label, onDismiss = { packOpen = false }) { b ->
        base = b; anim = null; frames = null; src = ""; packOpen = false; note = tr("Seçildi. Düzenle, sonra UYGULA.")
    }
}
