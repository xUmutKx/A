package dev.xumutkx.a

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

/** A'nın uygulama başına ikon değişiklikleri. Dosyalar filesDir/icons, liste "hooks" tercihlerinde (LSPosed okur). */
object IconStore {
    const val KEY = "icon_over"
    val EFFECTS = listOf("none" to "Yok", "pulse" to "Nabız", "bounce" to "Zıplama", "shake" to "Titreme", "spin" to "Dönme", "float" to "Süzülme")

    data class Over(val pkg: String, val effect: String, val ext: String)

    private fun dir(ctx: Context) = File(ctx.filesDir, "icons").apply { mkdirs() }

    fun list(ctx: Context): Map<String, Over> =
        (ctx.hookPrefs().getString(KEY, "") ?: "").split(',').mapNotNull {
            val p = it.split('|'); if (p.size == 3) Over(p[0], p[1], p[2]) else null
        }.associateBy { it.pkg }

    private fun write(ctx: Context, m: Map<String, Over>) {
        ctx.hookPrefs().edit().putString(KEY, m.values.joinToString(",") { "${it.pkg}|${it.effect}|${it.ext}" })
            .putLong("icon_stamp", System.currentTimeMillis()).apply()
    }

    fun save(ctx: Context, pkg: String, bytes: ByteArray, ext: String, effect: String) {
        dir(ctx).listFiles { f -> f.nameWithoutExtension == pkg }?.forEach { it.delete() }
        File(dir(ctx), "$pkg.$ext").writeBytes(bytes)
        write(ctx, list(ctx) + (pkg to Over(pkg, effect, ext)))
    }

    fun saveBitmap(ctx: Context, pkg: String, bmp: Bitmap, effect: String) {
        val o = java.io.ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o)
        save(ctx, pkg, o.toByteArray(), "png", effect)
    }

    /** Toplu kayıt: liste ve damga bir kez yazılır. */
    fun saveAll(ctx: Context, pkgs: List<String>, render: (String) -> Bitmap?): Set<String> {
        val old = dir(ctx).listFiles().orEmpty().groupBy { it.nameWithoutExtension }
        val done = HashSet<String>()
        val skip = IconSkip.get(ctx)
        pkgs.filter { it !in skip }.parallelStream().forEach { pkg ->
            val b = render(pkg) ?: return@forEach
            old[pkg]?.forEach { it.delete() }
            File(dir(ctx), "$pkg.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            synchronized(done) { done += pkg }
        }
        val cur = list(ctx)
        write(ctx, cur + done.associateWith { Over(it, cur[it]?.effect ?: "none", "png") })
        return done
    }

    fun setEffect(ctx: Context, pkg: String, effect: String) {
        val m = list(ctx); val o = m[pkg] ?: return
        write(ctx, m + (pkg to o.copy(effect = effect)))
    }

    fun clear(ctx: Context, pkg: String) {
        dir(ctx).listFiles { f -> f.nameWithoutExtension == pkg }?.forEach { it.delete() }
        write(ctx, list(ctx) - pkg)
    }

    fun clearAll(ctx: Context) {
        dir(ctx).listFiles()?.forEach { it.delete() }
        write(ctx, emptyMap())
    }

    /** Eski sürümlerin yanlışlıkla kaydettiği "robot" ikonlarını siler. */
    fun purgeDefaults(ctx: Context): Int {
        // Bir kez: aynı ikonu bilerek 3+ uygulamaya vermek artık mümkün, onlar silinmesin
        if (Rules.flag(ctx, "icons_purged")) return 0
        Rules.setFlag(ctx, "icons_purged", true)
        var n = 0
        val all = list(ctx).keys.filter { !it.startsWith("res.") }.mapNotNull { p -> bytes(ctx, p)?.let { p to it } }
        val same = all.groupingBy { it.second.contentHashCode() }.eachCount()
        all.forEach { (p, b) ->
            if ((same[b.contentHashCode()] ?: 0) >= 3) { clear(ctx, p); n++; return@forEach }
            val bmp = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size) ?: return@forEach
            if (isDefaultIcon(ctx, android.graphics.drawable.BitmapDrawable(ctx.resources, bmp))) { clear(ctx, p); n++ }
        }
        return n
    }

    fun bytes(ctx: Context, pkg: String): ByteArray? =
        dir(ctx).listFiles { f -> f.nameWithoutExtension == pkg }?.firstOrNull()?.readBytes()

    /** A'nın bu uygulamaya verdiği ikon (hareketliyse ilk karesi); değiştirilmemişse null. */
    fun preview(ctx: Context, pkg: String): Bitmap? = bytes(ctx, pkg)?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) ?: decodeFrames(it).firstOrNull() }

    /** İkonları sisteme yazar ve yenilenmelerini sağlar. all: SystemUI ve Ayarlar da yeniden başlar. Dönen: ThemeApply.push. */
    suspend fun refreshLauncher(ctx: Context, all: Boolean = false): Int? { val n = ThemeApply.push(ctx); ThemeApply.refresh(all); return n }
}

/** LSPosed hook'unun (launcher / SystemUI süreci) ikon dosyalarını okuduğu salt-okunur sağlayıcı. */
class IconProvider : ContentProvider() {
    // Her süreç açılışında ilk çalışan yer: düğme düzeni burada yüklenir
    override fun onCreate(): Boolean { context?.let { c -> runCatching { QsGrid.init(c) } }; return true }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val ctx = context ?: return null
        val pkg = uri.lastPathSegment ?: return null
        if ('/' in pkg || ".." in pkg) return null
        val f = File(File(ctx.filesDir, "icons"), "").listFiles { x -> x.nameWithoutExtension == pkg }?.firstOrNull() ?: return null
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun query(u: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor? = null
    override fun getType(u: Uri): String? = null
    override fun insert(u: Uri, v: ContentValues?): Uri? = null
    override fun delete(u: Uri, s: String?, a: Array<String>?) = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
}
