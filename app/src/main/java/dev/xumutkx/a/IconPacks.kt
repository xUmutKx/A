package dev.xumutkx.a

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File

/**
 * Telefondaki bütün ikon paketleri.
 *
 * One UI 6'dan beri Theme Park / Galaxy Themes ikon paketleri kurulu uygulama DEĞİLDİR: APK'ları
 * /data/overlays/main_packages/<paket>.apk altında durur, PackageManager onları görmez. Root ile önbelleğe
 * kopyalanıp kaynakları oradan okunur.
 */
data class PackInfo(val id: String, val label: String, val active: Boolean, val kind: Kind, val path: String? = null) {
    enum class Kind { LAUNCHER, SAMSUNG, FILES }
}

/** Paketteki tek ikon; resim ancak ekrana gelince çözülür. */
class PackItem(val name: String, val pkgs: Set<String>, val label: String, private val key: String, private val load: () -> Bitmap?) {
    fun bitmap(): Bitmap? = CACHE.get(key) ?: runCatching { load() }.getOrNull()?.also { CACHE.put(key, it) }
    private companion object { val CACHE = object : LruCache<String, Bitmap>(24 * 1024 * 1024) { override fun sizeOf(k: String, v: Bitmap) = v.byteCount } }
}

/** tray: pakette olmayan uygulamaların ikonunun altına konan zemin; scale: o ikonun zemindeki boyutu. */
class PackData(val items: List<PackItem>, val tray: Bitmap?, val scale: Float) {
    fun forPkg(pkg: String): PackItem? = items.firstOrNull { pkg in it.pkgs }
}

object IconPacks {
    private const val OVERLAYS = "/data/overlays/main_packages"
    private const val TP_ICONS = "/data/overlays/themepark/icons"
    private val INTENTS = listOf("org.adw.launcher.THEMES", "org.adw.launcher.icons.ACTION_PICK_ICON", "com.novalauncher.THEME", "com.gau.go.launcherex.theme",
        "com.anddoes.launcher.THEME", "com.teslacoilsw.launcher.THEME", "ginlemon.smartlauncher.THEMES", "com.dlto.atom.launcher.THEME", "com.fede.launcher.THEME_ICONPACK")
    private val JUNK = listOf("abc_", "mtrl_", "m3_", "design_", "notification_", "common_google", "googleg_", "btn_", "sesl_", "ic_mtrl", "avd_", "tooltip_", "exo_")

    @Volatile private var packs: List<PackInfo>? = null
    private val loaded = HashMap<String, PackData>()

    fun forget() { packs = null; synchronized(loaded) { loaded.clear() } }

    private fun cacheDir(ctx: Context) = File(ctx.cacheDir, "packs").apply { mkdirs() }

    /** Root dosyasını uygulamanın kendi yazdığı bir kopyaya aktarır (SELinux etiketi ve izinler böylece doğru olur). */
    private fun pull(src: String, dst: File): Boolean = runCatching {
        val tmp = File(dst.path + ".tmp")
        val p = ProcessBuilder("su", "-c", Root.global("cat '$src' 2>/dev/null")).redirectError(File("/dev/null")).start()
        p.outputStream.close()
        p.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o, 1 shl 16) } }
        (p.waitFor() == 0 && tmp.length() > 0 && tmp.renameTo(dst)).also { if (!it) tmp.delete() }
    }.getOrDefault(false)

    private fun archiveRes(ctx: Context, apk: String): Pair<Resources, ApplicationInfo>? = runCatching {
        val ai = ctx.packageManager.getPackageArchiveInfo(apk, 0)!!.applicationInfo!!
        ai.sourceDir = apk; ai.publicSourceDir = apk
        ctx.packageManager.getResourcesForApplication(ai) to ai
    }.getOrNull()

    /** One UI'ın kendi listesi: sınıf ya da paket adı → ikon adı (ic_…). */
    private val themeApps: List<Pair<String, String>> by lazy {
        runCatching {
            val r = Resources.getSystem(); val x = r.getXml(r.getIdentifier("theme_app_icons", "xml", "android"))
            val l = ArrayList<Pair<String, String>>()
            while (x.eventType != XmlPullParser.END_DOCUMENT) {
                if (x.eventType == XmlPullParser.START_TAG && x.name == "ThemeApp") {
                    val c = x.getAttributeValue(null, "className"); val i = x.getAttributeValue(null, "iconId")
                    if (c != null && i != null) l += c to i
                }
                x.next()
            }
            l
        }.getOrDefault(emptyList())
    }

    private fun isIconPack(res: Resources, pkg: String, active: Boolean): Boolean {
        if (active || "appicon" in pkg || "iconpack" in pkg) return true
        fun has(n: String) = res.getIdentifier(n, "drawable", pkg) != 0
        return has("ic_icon_bg") || themeApps.asSequence().map { it.second }.distinct().filter { has(it) }.take(3).count() >= 3
    }

    suspend fun list(ctx: Context): List<PackInfo> = packs ?: withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        fun lab(p: String) = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() }.getOrDefault(p)
        val activeIcon = ctx.readSetting(Ns.SYSTEM, "current_sec_appicon_theme_package").orEmpty()
        val out = LinkedHashMap<String, PackInfo>()

        // 1) Samsung: /data/overlays (One UI 6+)
        val dir = cacheDir(ctx); val keep = HashSet<String>()
        Root.execBlocking(Root.global("for f in $OVERLAYS/*.apk; do [ -f \"\$f\" ] && stat -c '%s %Y %n' \"\$f\"; done; true")).out.lines().forEach { l ->
            val (size, time, path) = l.trim().split(' ', limit = 3).takeIf { it.size == 3 } ?: return@forEach
            val id = path.substringAfterLast('/').removeSuffix(".apk")
            if (!id.matches(Regex("[A-Za-z0-9_.\\-]+"))) return@forEach
            val f = File(dir, "$id-$size-$time.apk"); val no = File(f.path + ".no")
            keep += f.name; keep += no.name
            if (no.exists()) return@forEach
            if (!f.exists() && !pull(path, f)) return@forEach
            val (res, ai) = archiveRes(ctx, f.path) ?: return@forEach
            if (!isIconPack(res, ai.packageName, id == activeIcon)) { f.delete(); no.createNewFile(); return@forEach }
            val label = runCatching { ai.loadLabel(pm).toString() }.getOrNull()?.takeIf { it.isNotBlank() && it != ai.packageName } ?: id.substringAfterLast('.')
            out[id] = PackInfo(id, label, id == activeIcon, PackInfo.Kind.SAMSUNG, f.path)
        }
        dir.listFiles { f -> f.isFile && f.name !in keep }?.forEach { it.delete() }

        // 2) Theme Park'ın ayrı tuttuğu canlı ikonlar (saat, takvim…): <paket>.png
        val tp = File(dir, "themepark").apply { deleteRecursively(); mkdirs() }
        var name = ""
        Root.lines(Root.global("for f in $TP_ICONS/*.png; do [ -f \"\$f\" ] && { echo \"#\${f##*/}\"; base64 -w 0 \"\$f\"; echo; }; done; true")) { l ->
            if (l.startsWith("#")) name = l.drop(1)
            else if (l.isNotBlank() && name.isNotEmpty() && '/' !in name) runCatching { File(tp, name).writeBytes(android.util.Base64.decode(l, android.util.Base64.DEFAULT)) }
        }
        if (!tp.listFiles().isNullOrEmpty()) out["@themepark"] = PackInfo("@themepark", "Theme Park", false, PackInfo.Kind.FILES, tp.path)

        // 3) Eski One UI: kurulu tema paketleri + Hex
        pm.getInstalledApplications(0).filter { a ->
            val p = a.packageName
            p == activeIcon || ((a.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && p != "com.samsung.android.themedesigner" &&
                (p.startsWith("com.samsung.themedesigner.") || p.startsWith("com.samsung.android.themedesigner.") || ".theme." in p || p.startsWith("com.hex")))
        }.forEach { a -> if (a.packageName !in out) out[a.packageName] = PackInfo(a.packageName, lab(a.packageName), a.packageName == activeIcon, PackInfo.Kind.SAMSUNG) }

        // 4) Launcher ikon paketleri (Nova / ADW / Apex …)
        INTENTS.flatMap { i ->
            runCatching { pm.queryIntentActivities(Intent(i), 0) + pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(i), 0) }.getOrDefault(emptyList())
        }.map { it.activityInfo.packageName }.distinct().forEach { p -> if (p != ctx.packageName) out[p] = PackInfo(p, lab(p), false, PackInfo.Kind.LAUNCHER) }

        out.values.sortedWith(compareByDescending<PackInfo> { it.active }.thenBy { it.label.lowercase() }).also { packs = it }
    }

    private fun norm(s: String) = s.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }

    /** Kaynak tablosunu gezer: getIdentifier yalnızca adı bilineni bulur, paket içindekilerin hepsi böyle çıkar. */
    private fun drawables(res: Resources): Map<String, Int> {
        val m = LinkedHashMap<String, Int>()
        for (t in 1..48) {
            var miss = 0; var e = 0; var known = false
            while (e < 0xFFFF && miss < (if (known) 400 else 40)) {
                val id = 0x7f000000 or (t shl 16) or e++
                val type = try { res.getResourceTypeName(id) } catch (_: Resources.NotFoundException) { miss++; continue }
                if (type != "drawable" && type != "mipmap") break
                known = true; miss = 0
                runCatching { res.getResourceEntryName(id) }.getOrNull()?.let { m.putIfAbsent(it, id) }
            }
        }
        return m
    }

    private class AppNames(val label: Map<String, String>, val byName: Map<String, String>)

    private fun appNames(ctx: Context): AppNames {
        val pm = ctx.packageManager; val label = HashMap<String, String>(); val by = HashMap<String, String>()
        val cls = themeApps.toMap()
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).forEach { r ->
            val a = r.activityInfo
            label[a.packageName] = runCatching { a.applicationInfo.loadLabel(pm).toString() }.getOrDefault(a.packageName)
            by.putIfAbsent(norm(a.name), a.packageName)
            (cls[a.name] ?: cls[a.packageName])?.let { by.putIfAbsent(norm(it), a.packageName) }
        }
        pm.getInstalledApplications(0).forEach { a ->
            by[norm(a.packageName)] = a.packageName
            cls[a.packageName]?.let { by.putIfAbsent(norm(it), a.packageName) }
        }
        return AppNames(label, by)
    }

    private fun pretty(n: String) = n.removePrefix("ic_").replace('_', ' ').replace('.', ' ')

    suspend fun load(ctx: Context, p: PackInfo): PackData {
        synchronized(loaded) { loaded[p.id] }?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                when (p.kind) {
                    PackInfo.Kind.FILES -> {
                        val n = appNames(ctx)
                        PackData(File(p.path!!).listFiles().orEmpty().filter { it.extension == "png" }.sortedBy { it.name }.map { f ->
                            val pk = f.nameWithoutExtension
                            PackItem(pk, setOf(pk), n.label[pk] ?: pk, "${p.id}/$pk") { BitmapFactory.decodeFile(f.path)?.let { square(it) } }
                        }, null, 1f)
                    }
                    PackInfo.Kind.SAMSUNG -> samsung(ctx, p)
                    PackInfo.Kind.LAUNCHER -> launcher(ctx, p)
                }
            }.getOrElse { PackData(emptyList(), null, 1f) }.also { if (it.items.isNotEmpty()) synchronized(loaded) { loaded[p.id] = it } }
        }
    }

    private fun resOf(ctx: Context, p: PackInfo): Pair<Resources, String> =
        if (p.path != null) archiveRes(ctx, p.path)!!.let { it.first to it.second.packageName } else ctx.packageManager.getResourcesForApplication(p.id) to p.id

    @Suppress("DEPRECATION")
    private fun draw(res: Resources, id: Int): Bitmap? {
        val d = runCatching { res.getDrawableForDensity(id, 640, null) }.getOrNull() ?: res.getDrawable(id, null) ?: return null
        return if (d is android.graphics.drawable.BitmapDrawable && d.bitmap != null) square(d.bitmap) else drawableBitmap(d)
    }

    /** Oranı bozmadan 192 kareye sığdırır. */
    private fun square(b: Bitmap, size: Int = 192): Bitmap {
        val k = size.toFloat() / maxOf(b.width, b.height); val w = b.width * k; val h = b.height * k
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(b, null, RectF((size - w) / 2, (size - h) / 2, (size + w) / 2, (size + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    private fun samsung(ctx: Context, p: PackInfo): PackData {
        val (res, pkg) = resOf(ctx, p); val n = appNames(ctx)
        val all = drawables(res)
        val suffix = n.byName.keys.filter { it.length > 8 }
        val items = all.filterKeys { k -> k != "ic_icon_bg" && JUNK.none { k.startsWith(it) } }.map { (name, id) ->
            val k = norm(name)
            // Theme Park kendi ürettiği ikonlara "<paketim>_<uygulama>" biçiminde ad verebiliyor
            val app = n.byName[k] ?: if (k.length > 12) suffix.filter { k.endsWith(it) }.maxByOrNull { it.length }?.let { n.byName[it] } else null
            PackItem(name, setOfNotNull(app), app?.let { n.label[it] } ?: pretty(name), "${p.id}/$name") { draw(res, id) }
        }
        val tray = all["ic_icon_bg"]?.let { runCatching { draw(res, it) }.getOrNull() }
        val sc = res.getIdentifier("icon_scale_size", "integer", pkg).takeIf { it != 0 }?.let { runCatching { res.getInteger(it) * 0.01f }.getOrNull() } ?: 1f
        return PackData(items.ifEmpty { zip(ctx, p) }.sortedWith(compareByDescending<PackItem> { it.pkgs.isNotEmpty() }.thenBy { it.label.lowercase() }), tray, sc.coerceIn(0.3f, 1.2f))
    }

    private fun launcher(ctx: Context, p: PackInfo): PackData {
        val res = ctx.packageManager.getResourcesForApplication(p.id)
        fun xml(n: String): XmlPullParser? = res.getIdentifier(n, "xml", p.id).takeIf { it != 0 }?.let { res.getXml(it) }
            ?: runCatching { android.util.Xml.newPullParser().also { it.setInput(res.assets.open("$n.xml"), null) } }.getOrNull()
        val names = LinkedHashMap<String, MutableSet<String>>(); var back: String? = null; var scale = 1f
        fun each(x: XmlPullParser?, f: (XmlPullParser) -> Unit) { runCatching { if (x != null) while (x.eventType != XmlPullParser.END_DOCUMENT) { if (x.eventType == XmlPullParser.START_TAG) f(x); x.next() } } }
        each(xml("appfilter")) { x ->
            when (x.name) {
                "item" -> x.getAttributeValue(null, "drawable")?.takeIf { it.isNotBlank() }?.let { d ->
                    val s = names.getOrPut(d) { LinkedHashSet() }
                    x.getAttributeValue(null, "component")?.substringAfter('{', "")?.substringBefore('/')?.takeIf { it.isNotBlank() }?.let { s += it }
                }
                "iconback" -> if (back == null && x.attributeCount > 0) back = (0 until x.attributeCount).firstOrNull { x.getAttributeName(it).startsWith("img") }?.let { x.getAttributeValue(it) }
                "scale" -> x.getAttributeValue(null, "factor")?.toFloatOrNull()?.let { scale = it }
            }
        }
        each(xml("drawable")) { x -> if (x.name == "item") x.getAttributeValue(null, "drawable")?.takeIf { it.isNotBlank() }?.let { names.getOrPut(it) { LinkedHashSet() } } }
        val lab = appNames(ctx).label
        fun id(n: String) = res.getIdentifier(n, "drawable", p.id).takeIf { it != 0 } ?: res.getIdentifier(n, "mipmap", p.id)
        val items = if (names.isNotEmpty()) names.map { (n, s) -> PackItem(n, s, s.firstNotNullOfOrNull { lab[it] } ?: pretty(n), "${p.id}/$n") { id(n).takeIf { it != 0 }?.let { draw(res, it) } } }
            else drawables(res).filterKeys { k -> JUNK.none { k.startsWith(it) } }.map { (n, i) -> PackItem(n, emptySet(), pretty(n), "${p.id}/$n") { draw(res, i) } }
        return PackData(items.ifEmpty { zip(ctx, p) }, back?.let { b -> id(b).takeIf { it != 0 }?.let { runCatching { draw(res, it) }.getOrNull() } }, scale.coerceIn(0.3f, 1.2f))
    }

    /** Son çare: kaynak tablosu okunamayan paketlerde APK içindeki kare resimler. */
    private fun zip(ctx: Context, p: PackInfo): List<PackItem> = runCatching {
        val apk = p.path ?: ctx.packageManager.getApplicationInfo(p.id, 0).sourceDir
        java.util.zip.ZipFile(apk).use { z ->
            z.entries().asSequence().map { it.name }.filter { n -> (n.startsWith("res/") || n.startsWith("assets/")) && (n.endsWith(".png") || n.endsWith(".webp")) && !n.endsWith(".9.png") }.filter { n ->
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                z.getInputStream(z.getEntry(n)).use { BitmapFactory.decodeStream(it, null, o) }
                o.outWidth in 48..1024 && o.outHeight * 10 in o.outWidth * 8..o.outWidth * 12
            }.take(3000).map { n ->
                val s = n.substringAfterLast('/').substringBeforeLast('.')
                PackItem(s, emptySet(), pretty(s), "${p.id}/$n") { java.util.zip.ZipFile(apk).use { zz -> zz.getInputStream(zz.getEntry(n)).use { BitmapFactory.decodeStream(it) } }?.let { square(it) } }
            }.toList()
        }
    }.getOrDefault(emptyList())

    /** Pakette ikonu olmayan uygulama: kendi ikonu, paketin zemini üstünde. */
    fun onTray(ctx: Context, pkg: String, d: PackData): Bitmap? = runCatching {
        val tray = d.tray ?: return null
        val icon = iconLayer(ctx, pkg, "fg") ?: iconLayer(ctx, pkg, "orig") ?: return null
        val out = tray.copy(Bitmap.Config.ARGB_8888, true); val s = out.width.toFloat(); val w = s * (if (d.scale < 1f) d.scale else 0.72f); val o = (s - w) / 2
        Canvas(out).drawBitmap(icon, null, RectF(o, o, o + w, o + w), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        out
    }.getOrNull()
}

/** Uygulamanın kendi APK'sındaki (temasız) ikon: orig = tamamı, fg = ön katman, mono = tek renk katman. */
fun iconLayer(ctx: Context, pkg: String, layer: String): Bitmap? = runCatching {
    val pm = ctx.packageManager; val ai = pm.getApplicationInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
    val res = pm.getResourcesForApplication(ai)
    val d = ai.icon.takeIf { it != 0 }?.let { res.getDrawableForDensity(it, 640, null) } ?: return null
    if (layer == "orig") return drawableBitmap(d)
    val a = d as? android.graphics.drawable.AdaptiveIconDrawable ?: return null
    val l = (if (layer == "fg") a.foreground else if (android.os.Build.VERSION.SDK_INT >= 33) a.monochrome else null) ?: return null
    val size = 192; val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    l.mutate(); if (layer == "mono") l.setTint(-1)
    l.setBounds(-size / 4, -size / 4, size + size / 4, size + size / 4); l.draw(Canvas(b)); b
}.getOrNull()
