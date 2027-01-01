package dev.xumutkx.a

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * İkonları Theme Park'ın yaptığı gibi sisteme yazar: /data/overlays/themepark/icons/<paket>.png. Bu klasörü One UI'ın
 * kendisi okuduğundan ana ekran, son uygulamalar, bildirimler, dosya seçici, Ayarlar… hepsi LSPosed olmadan görür.
 * Theme Park kurulu değilse klasörü A kurar. Klasörün ilk hali /sdcard/A/themepark içine yedeklenir; A'dan kaldırılan ikon oradaki haline döner.
 */
object ThemeApply {
    private const val DIR = "/data/overlays/themepark/icons"
    private const val BK = "/data/media/0/A/themepark"
    private const val TP = "com.samsung.android.themedesigner"
    private const val SAVED = "/data/data/$TP/files/theme_appicon/saved"

    private fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"

    // § = $ (Kotlin'de kaçışsız okunabilsin diye)
    // skip: A'nın dokunmayacağı uygulamalar; Theme Park'tan kalan ikonları da silinir, yedekte durur
    private fun script(stage: String, skip: Collection<String> = emptyList()) = """
D=$DIR; B=$BK; S=${q(stage)}
[ -d /data/overlays ] || { echo NODIR; exit 0; }
REF=§(ls §D/*.png 2>/dev/null | head -1)
if [ -z "§REF" ]; then
  # Theme Park silinmiş ya da başka paket uygulanmış: klasörü A kurar. Önceki paketin yedeği "last" olarak kalır
  if ls $BK/icons/*.png >/dev/null 2>&1; then rm -rf $BK/last; mv $BK/icons $BK/last; fi
  mkdir -p §B/icons §D || { echo NODIR; exit 0; }
  : > §B/changed; touch §B/ok
  U=§(stat -c %u:%g /data/overlays); chown §U §{D%/icons} §D; chmod 755 §{D%/icons} §D; restorecon -R §{D%/icons} 2>/dev/null
  M=644; C=§(stat -c %C §D 2>/dev/null)
else
  P=§(ls -t §D/*placeholder_* 2>/dev/null | head -1)
  U=§(stat -c %u:%g "§REF"); M=§(stat -c %a "§REF"); C=§(stat -c %C "§REF" 2>/dev/null)
  if [ ! -f §B/ok ] || { [ -n "§P" ] && [ "§P" -nt §B/ok ]; }; then
    rm -rf $BK/icons; mkdir -p $BK/icons && cp §D/*.png §B/icons/ || { echo NOBACKUP; exit 0; }
    : > §B/changed; touch §B/ok
  else
    (cd §D && xargs rm -f < §B/changed); ls §B/icons/*.png >/dev/null 2>&1 && cp -fp §B/icons/*.png §D/
  fi
fi
cd "§S"; ls | grep '[.]png§' > §B/changed; k=§(grep -c . §B/changed); cd /
if [ "§k" != 0 ]; then cp -f "§S"/*.png §D/ || { echo NODIR; exit 0; }; fi
for p in ${skip.filter { it.matches(Regex("[A-Za-z0-9_.]+")) }.joinToString(" ")}; do rm -f "§D/§p.png"; done
if ls §D/*.png >/dev/null 2>&1; then
  chown §U §D/*.png; chmod §M §D/*.png; [ -n "§C" ] && [ "§C" != "?" ] && chcon "§C" §D/*.png 2>/dev/null
fi
touch §B/ok
[ §k = 0 ] && rmdir §D 2>/dev/null
echo "OK §k"
""".trim().replace('§', '$')

    /** A'daki bütün ikon değişikliklerini sisteme yazar. Dönen: yazılan sayı; null ise bu One UI sürümü bu yolu desteklemiyor. */
    suspend fun push(ctx: Context): Int? = withContext(Dispatchers.IO) {
        val stage = File(ctx.cacheDir, "tpstage").apply { deleteRecursively(); mkdirs() }
        val skip = IconSkip.get(ctx)
        IconStore.list(ctx).values.filter { !it.pkg.startsWith("res.") && it.pkg !in skip }.forEach { o ->
            runCatching {
                val f = File(stage, o.pkg + ".png")
                if (o.ext == "png") IconStore.bytes(ctx, o.pkg)?.let { f.writeBytes(it) }
                else IconStore.preview(ctx, o.pkg)?.let { b -> f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            }
        }
        val r = Root.execBlocking(Root.global(script(stage.path, skip)))
        stage.deleteRecursively()
        r.out.lines().lastOrNull { it.startsWith("OK ") }?.drop(3)?.trim()?.toIntOrNull()
    }

    /** Açık uygulamaların ikon önbelleğini, Theme Park'ın yaptığı gibi yapılandırma değişikliğiyle boşaltır. */
    suspend fun refresh(all: Boolean) {
        Root.exec(ICON_CACHE + "; am force-stop com.google.android.documentsui; am force-stop com.android.documentsui; am kill --user all $SECURE_FOLDER; " + (if (all) "$REFRESH_ONEUI; " else "") + Bridge.cmd("theme") + "; true")
    }

    /**
     * Düzenlenen paketi Theme Park'ta "<ad> A" olarak kaydeder (asıl paketin katmanları bozulmasın diye ayrı).
     * İkonlar, Theme Park'ın bir ikon paketini içe aktardığında yazdığı biçimde, tek parça girer.
     */
    suspend fun saveToThemePark(ctx: Context, pack: PackInfo, pkgs: Set<String>): String? = withContext(Dispatchers.IO) {
        if (pack.kind != PackInfo.Kind.SAVED || pack.path == null) return@withContext null
        runCatching {
            val name = if (pack.label.endsWith(" A")) pack.label else pack.label + " A"
            val out = File(ctx.cacheDir, "tpsave").apply { deleteRecursively(); mkdirs() }
            val zip = File(out, "save_data.zip"); var thumb: File? = null
            java.util.zip.ZipFile(pack.path).use { z ->
                val json = z.entries().asSequence().first { it.name.endsWith("theme_appicon_save.json2") }
                val text = z.getInputStream(json).bufferedReader().readText()
                val (fixed, files) = rewrite(text, pkgs) ?: return@withContext null
                java.util.zip.ZipOutputStream(zip.outputStream().buffered()).use { o ->
                    o.putNextEntry(java.util.zip.ZipEntry(json.name)); o.write(fixed.toByteArray()); o.closeEntry()
                    z.entries().asSequence().filter { !it.isDirectory && it.name != json.name && it.name.substringAfterLast('/') !in files.values }.forEach { e ->
                        o.putNextEntry(java.util.zip.ZipEntry(e.name)); z.getInputStream(e).use { it.copyTo(o) }; o.closeEntry()
                    }
                    files.entries.chunked(16).forEach { part ->
                        part.parallelStream().map { (pkg, f) ->
                            val b = IconStore.preview(ctx, pkg)
                            f to (if (b == null) null else java.io.ByteArrayOutputStream().also { Bitmap.createScaledBitmap(b, 384, 384, true).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray())
                        }.toArray().forEach { x -> val (f, d) = x as Pair<*, *>; if (d != null) { o.putNextEntry(java.util.zip.ZipEntry("theme_appicon/temp/$f")); o.write(d as ByteArray); o.closeEntry() } }
                    }
                }
                thumb = File(out, "thumb.jpg").also { f -> f.outputStream().use { collage(ctx, files.keys.take(20)).compress(Bitmap.CompressFormat.JPEG, 90, it) } }
            }
            val r = Root.execBlocking(Root.global("""
SRC=$SAVED/${q(pack.label)}; [ -d "${'$'}SRC" ] || SRC=$SAVED; N=$SAVED/${q(name)}
[ -d $SAVED ] && pm path $TP >/dev/null 2>&1 || exit 0
U=${'$'}(stat -c %u:%g "${'$'}SRC"); am force-stop $TP
mkdir -p "${'$'}N/assets/preview" && cat ${q(zip.path)} > "${'$'}N/save_data.zip" && cat ${q(thumb!!.path)} > "${'$'}N/assets/preview/thumbnail_iconpack.jpg" || exit 0
chown -R ${'$'}U "${'$'}N"; chmod -R u+rwX "${'$'}N"; restorecon -R "${'$'}N" 2>/dev/null; echo SAVED
""".trim()))
            out.deleteRecursively()
            name.takeIf { "SAVED" in r.out }
        }.getOrNull()
    }

    /** Kayıt dosyasındaki ikonları düz resme çevirir. Dönen: yeni metin ve paket → dosya adı. */
    internal fun rewrite(text: String, pkgs: Set<String>): Pair<String, Map<String, String>>? {
        val root = JSONObject(text)
        val uris = JSONObject(root.getString("ThemeManageruris")); val list = JSONArray(root.getString("IconPackStatecustomList"))
        val base = Regex("file:[^\"\\\\]*/theme_appicon/temp/").find(text)?.value ?: "file:///data/user/0/$TP/files/theme_appicon/temp/"
        val files = LinkedHashMap<String, String>()
        fun flat(pkg: String): JSONObject {
            val f = "a_" + Integer.toHexString(pkg.hashCode()) + ".png"; files[pkg] = f
            return JSONObject().put("bgAsMask", true).put("hasIconInIconPack", true).put("iconImg", base + f).put("inverseMask", false).put("isAdaptiveIcon", false)
                .put("isOriginalIcon", false).put("maskName", "").put("maskScale", 1).put("posX", 0).put("posY", 0).put("scale", 1)
                .put("shaderParamStr", "{\"notUsed\":false,\"type\":\"BASIC\"}").put("updated", true)
        }
        fun holder(pkg: String) = JSONObject().put("type", JSONObject.quote("$TP.theme.ImageHolder")).put("uri", JSONObject.quote(base + files[pkg])).toString()
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i); val pkg = o.optString("packageName")
            if (pkg !in pkgs || o.optInt("type") in 4..5) continue
            o.put("editInfo", flat(pkg))
            if (o.optInt("type") == 6) o.put("type", 1) // canlı ikon (saat, takvim) da sabit resim olsun
            fun s(k: String) = if (o.isNull(k)) "" else o.optString(k)
            val key = if (o.optInt("type") == 1) s("icName") else s("targetPackageName") + "_" + s("icName").ifEmpty { s("className").ifEmpty { pkg } }
            uris.put(key, holder(pkg))
        }
        (pkgs - files.keys).forEach { pkg ->
            list.put(JSONObject().put("type", 3).put("packageName", pkg).put("targetPackageName", "appicon").put("editInfo", flat(pkg)))
            uris.put("appicon_$pkg", holder(pkg))
        }
        if (files.isEmpty()) return null
        root.put("ThemeManageruris", uris.toString()).put("IconPackStatecustomList", list.toString())
        return root.toString() to files
    }

    private val bg = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    private val lock = kotlinx.coroutines.sync.Mutex()
    /** Theme Park kaydı uzun sürer: uygulama beklemesin diye arkada. */
    fun saveLater(ctx: Context, pack: PackInfo, pkgs: Set<String>, done: (String?) -> Unit) { bg.launch { lock.lock(); try { done(saveToThemePark(ctx, pack, pkgs)) } finally { lock.unlock() } } }

    /** Seçilen Theme Park kayıtlarını, A'daki yedekleriyle birlikte kalıcı olarak siler. */
    suspend fun deletePacks(ctx: Context, packs: List<PackInfo>) = withContext(Dispatchers.IO) {
        val c = StringBuilder("am force-stop $TP; ")
        packs.forEach { p ->
            when {
                p.kind == PackInfo.Kind.SAVED && p.label.isNotBlank() && '/' !in p.label && p.label != "." && p.label != ".." -> IconPacks.SAVED_DIRS.forEach { d -> c.append("rm -rf ").append(q("$d/${p.label}")).append("; ") }
                p.id == "@tplast" -> c.append("rm -rf $BK/last; ")
                p.kind == PackInfo.Kind.LAUNCHER && p.id.matches(Regex("[A-Za-z0-9_.]+")) -> c.append("pm uninstall ${p.id}; ")
            }
            dropEdit(ctx, p.id)
        }
        Root.execBlocking(Root.global(c.append("true").toString())); IconPacks.forget()
    }

    private fun collage(ctx: Context, pkgs: List<String>): Bitmap {
        val c = 120; val out = Bitmap.createBitmap(4 * c, 5 * c, Bitmap.Config.ARGB_8888); val cv = Canvas(out); cv.drawColor(0xFF202024.toInt())
        pkgs.forEachIndexed { i, p -> IconStore.preview(ctx, p)?.let { b -> val x = i % 4 * c + 15f; val y = i / 4 * c + 15f; cv.drawBitmap(b, null, RectF(x, y, x + 90, y + 90), Paint(Paint.FILTER_BITMAP_FLAG)) } }
        return out
    }
}

// ───────────────────────── TEMAYA UYDURMA ─────────────────────────

/** Bir ikonun ölçüsü: bg zemin rengi (0: saydam), ink simge rengi, size simgenin ikona oranı, fill doluluğu, stroke çizgi kalınlığı. */
internal class IconStat(val bg: Int, val ink: Int, val size: Float, val fill: Float, val stroke: Float, val bulk: Float)

private fun far(a: Int, b: Int) = Math.abs((a shr 16 and 255) - (b shr 16 and 255)) + Math.abs((a shr 8 and 255) - (b shr 8 and 255)) + Math.abs((a and 255) - (b and 255))

/** En sık rengi bulur (4 bit kutular, kutunun ortalaması). */
private fun modeColor(px: IntArray, use: (Int) -> Boolean): Int? {
    val n = IntArray(4096); val r = IntArray(4096); val g = IntArray(4096); val b = IntArray(4096)
    for (i in px.indices) if (use(i)) { val p = px[i]; val k = (p shr 12 and 0xF00) or (p shr 8 and 0xF0) or (p shr 4 and 0xF); n[k]++; r[k] += p shr 16 and 255; g[k] += p shr 8 and 255; b[k] += p and 255 }
    val k = n.indices.maxByOrNull { n[it] } ?: return null
    return if (n[k] == 0) null else (255 shl 24) or (r[k] / n[k] shl 16) or (g[k] / n[k] shl 8) or (b[k] / n[k])
}

internal fun iconStat(px: IntArray, n: Int): IconStat? {
    val solid = px.count { it ushr 24 > 200 }
    val bg = if (solid < px.size * 0.5f) 0 else modeColor(px) { px[it] ushr 24 > 200 } ?: return null
    fun mark(i: Int) = px[i] ushr 24 > 160 && (bg == 0 || far(px[i], bg) > 120)
    val ink = modeColor(px) { mark(it) } ?: return null
    var x0 = n; var x1 = -1; var y0 = n; var y1 = -1
    for (i in px.indices) if (mark(i)) { val x = i % n; val y = i / n; if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
    val marks = BooleanArray(px.size) { mark(it) }; val (fill, stroke) = LineIcon.measure(marks, n) ?: return null
    return IconStat(bg, ink, maxOf(x1 - x0, y1 - y0) / n.toFloat(), fill, stroke, LineIcon.bulk(marks, n, 0.08f))
}

/** Paketin ortak görünümü. mono: bütün simgeler aynı renkte; o zaman eksik ikonlar da o renge çevrilir. line: simgeler çizgi, dolu değil. */
class PackStyle(val mono: Boolean, val ink: Int, val bg: Int, val size: Float, val tray: Bitmap?, val line: Boolean = false, val stroke: Float = 0.065f) {
    /** Paketteki ikon bu görünüme uyuyor mu? Renkli, çerçeveli ya da çizgi paketinde kocaman beyaz kalan ikon uymaz. */
    fun fits(b: Bitmap): Boolean {
        if (!mono) return true
        val s = statOf(b) ?: return false
        return far(s.ink, ink) < 150 && (s.bg == 0) == (bg == 0) && far(s.bg, bg) < 120 && !(line && (s.bulk > BULK || s.size > 0.95f))
    }

    /** Simgeyi (saydam zeminli) paketin boyuna getirip ortalar. */
    fun place(g: Bitmap, tray: Bitmap?): Layers? {
        val n = g.width; val px = IntArray(n * n); g.getPixels(px, 0, n, 0, 0, n, n)
        val o = LineIcon.optical(IntArray(px.size) { px[it] ushr 24 }, n) ?: return null
        val side = o[2].toInt().coerceAtLeast(1); val c = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        Canvas(c).drawBitmap(g, -o[0], -o[1], Paint(Paint.FILTER_BITMAP_FLAG))
        val k = (size * o[3]).coerceAtMost(0.95f)
        return Layers(c, tray ?: this.tray, null, (1 - k) / 2, (1 - k) / 2, k)
    }

    /** Paketteki bitmiş ikonu simge ve zemine ayırıp aynı boya getirir. Zaten doğru boydaysa null: olduğu gibi kalsın. */
    fun resize(b: Bitmap, tray: Bitmap?): Layers? {
        val n = 192; val px = IntArray(n * n); (if (b.width == n && b.height == n) b else Bitmap.createScaledBitmap(b, n, n, true)).getPixels(px, 0, n, 0, 0, n, n)
        val span = if (bg == 0) 1 else far(ink, bg).coerceAtLeast(1)
        for (i in px.indices) { val p = px[i]; var a = p ushr 24
            if (bg != 0) { val v = far(p, bg) * 255 / span; a = a * (if (v < 24) 0 else v.coerceAtMost(255)) / 255 }
            px[i] = (a shl 24) or (ink and 0xFFFFFF) }
        val o = LineIcon.optical(IntArray(px.size) { px[it] ushr 24 }, n) ?: return null
        val now = o[2] / n; val want = (size * o[3]).coerceAtMost(0.95f); val c = n / 2f
        if (Math.abs(now / want - 1f) < 0.04f && Math.abs(o[0] + o[2] / 2 - c) < 4 && Math.abs(o[1] + o[2] / 2 - c) < 4) return null
        return place(Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888), tray)
    }

    companion object {
        private const val N = 144
        private const val BULK = 0.19f
        private fun pixels(b: Bitmap) = IntArray(N * N).also { Bitmap.createScaledBitmap(b, N, N, true).getPixels(it, 0, N, 0, 0, N, N) }
        private fun statOf(b: Bitmap) = iconStat(pixels(b), N)

        fun of(icons: List<Bitmap>): PackStyle? {
            val l = icons.mapNotNull { b -> statOf(b)?.let { it to b } }
            if (l.size < 4) return null
            val ink = l.maxByOrNull { a -> l.count { far(it.first.ink, a.first.ink) < 90 } }!!.first.ink
            val bg = l.maxByOrNull { a -> l.count { (it.first.bg == 0) == (a.first.bg == 0) && far(it.first.bg, a.first.bg) < 90 } }!!.first.bg
            val same = l.filter { far(it.first.ink, ink) < 90 && (it.first.bg == 0) == (bg == 0) && far(it.first.bg, bg) < 90 }
            if (same.size < l.size * 0.5f) return PackStyle(false, ink, bg, 0.5f, null)
            fun mid(f: (IconStat) -> Float) = same.map { f(it.first) }.sorted().let { it[it.size / 2] }
            val stroke = mid { it.stroke }.coerceIn(0.03f, 0.14f); val line = mid { it.stroke } < 0.15f
            // zemin: pakete uyan bir ikonun şekli, paketin zemin rengiyle
            val tray = if (bg == 0) null else Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888).also {
                Canvas(it).drawBitmap(same[0].second, null, Rect(0, 0, 192, 192), Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = android.graphics.PorterDuffColorFilter(bg, android.graphics.PorterDuff.Mode.SRC_IN) })
            }
            return PackStyle(true, ink, bg, mid { it.size }.coerceIn(0.3f, 0.95f), tray, line, stroke)
        }
    }
}

/**
 * Uygulamanın pakete uydurulmuş simgesi, kenar boşluğu kırpılmış. Kaynak: önce kurulu ikon paketlerindeki ikonu (Blaux varsa o),
 * yoksa uygulamanın kendi ikonu. Sonuç diskte saklanır; ikinci açılışta yeniden hesaplanmaz.
 */
fun monoGlyph(ctx: Context, pkg: String, st: PackStyle): Bitmap? = runCatching {
    val donor = IconPacks.donor(pkg)
    val time = (runCatching { ctx.packageManager.getPackageInfo(pkg, 0).lastUpdateTime }.getOrNull() ?: SecureFolder.info(pkg)?.sourceDir?.hashCode() ?: 0)
    val key = listOf(pkg, time, donor?.first, st.ink, st.line, (st.stroke * 200).toInt(), GLYPH_VER).joinToString("|")
    val f = java.io.File(java.io.File(ctx.cacheDir, "glyph").apply { mkdirs() }, pkg + "-" + Integer.toHexString(key.hashCode()) + ".png")
    if (f.exists()) android.graphics.BitmapFactory.decodeFile(f.path)?.let { return it }
    val n = 384; val px = IntArray(n * n)
    fun read(b: Bitmap) { (if (b.width == n && b.height == n) b else Bitmap.createScaledBitmap(b, n, n, true)).getPixels(px, 0, n, 0, 0, n, n) }
    fun make(): IntArray? = LineIcon.of(px, n, st.stroke, st.line)?.takeIf { a -> a.count { it > 128 } > n * n / 250 }
    val a = donor?.second?.let { read(it); make() }
        // ön katman tek başına yeterliyse zemini hiç karıştırma
        ?: iconLayer(ctx, pkg, "fg", n)?.let { read(it); if (px.count { p -> p ushr 24 > 140 } in n * n / 60..n * n * 65 / 100) make() else null }
        ?: iconLayer(ctx, pkg, "orig", n)?.let { read(it); make() } ?: return null
    var x0 = n; var x1 = -1; var y0 = n; var y1 = -1
    for (i in a.indices) if (a[i] > 90) { val x = i % n; val y = i / n; if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
    if (x1 < x0) return null
    val full = Bitmap.createBitmap(IntArray(a.size) { (a[it] shl 24) or (st.ink and 0xFFFFFF) }, n, n, Bitmap.Config.ARGB_8888)
    val o = 192; val w = x1 - x0 + 1; val h = y1 - y0 + 1; val k = o.toFloat() / maxOf(w, h); val dw = w * k; val dh = h * k
    Bitmap.createBitmap(o, o, Bitmap.Config.ARGB_8888).also { b ->
        Canvas(b).drawBitmap(full, Rect(x0, y0, x1 + 1, y1 + 1), RectF((o - dw) / 2, (o - dh) / 2, (o + dw) / 2, (o + dh) / 2), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        runCatching { val t = java.io.File(f.path + ".tmp" + Thread.currentThread().id); t.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; t.renameTo(f) }
    }
}.getOrNull()
private const val GLYPH_VER = 1
