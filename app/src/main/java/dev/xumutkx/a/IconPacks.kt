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
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File

/**
 * Telefondaki bütün ikon paketleri.
 *
 * One UI 6'dan beri Theme Park / Galaxy Themes ikon paketleri kurulu uygulama DEĞİLDİR: APK'ları
 * /data/overlays/main_packages/<paket>.apk altında durur, PackageManager onları görmez. Root ile önbelleğe
 * kopyalanıp kaynakları oradan okunur. One UI 7+'da Theme Park'ta YAPILAN paketler APK bile değildir:
 * bitmiş ikonlar themepark/icons altında, düzenlenebilir kayıt Theme Park'ın kendi klasöründedir (save_data.zip).
 */
data class PackInfo(val id: String, val label: String, val active: Boolean, val kind: Kind, val path: String? = null, val time: Long = 0L) {
    enum class Kind { LAUNCHER, SAMSUNG, FILES, SAVED, OWN }
}

/** Paketteki tek ikon; resim ancak ekrana gelince çözülür. */
class PackItem(val name: String, val pkgs: Set<String>, val label: String, private val key: String, private val layered: (() -> Layers?)? = null, private val load: () -> Bitmap?) {
    /** Katmanları varsa (Theme Park kaydı ya da uygulamanın kendi ikonu) onlar, yoksa tek parça resim. */
    fun layers(): Layers? = layered?.let { f -> LAYERS.get(key) ?: runCatching { f() }.getOrNull()?.also { LAYERS.put(key, it) } }
    fun bitmap(): Bitmap? = CACHE.get(key) ?: runCatching { load() }.getOrNull()?.also { CACHE.put(key, it) }
    internal companion object { fun clear() { CACHE.evictAll(); LAYERS.evictAll() }
        private val CACHE = object : LruCache<String, Bitmap>(24 * 1024 * 1024) { override fun sizeOf(k: String, v: Bitmap) = v.byteCount }
        private val LAYERS = LruCache<String, Layers>(160) }
}

/** tray: pakette olmayan uygulamaların ikonunun altına konan zemin; scale: o ikonun zemindeki boyutu. */
class PackData(val items: List<PackItem>, val tray: Bitmap?, val scale: Float, val d0: Design = Design()) {
    private val byPkg by lazy { HashMap<String, PackItem>().also { m -> items.forEach { i -> i.pkgs.forEach { p -> m.putIfAbsent(p, i) } } } }
    fun forPkg(pkg: String): PackItem? = byPkg[pkg]
    /** Arka planda çağır: ilk seferde birkaç ikonu çizip ölçer. */
    val style: PackStyle? by lazy { PackStyle.of(items.filter { it.pkgs.isNotEmpty() }.take(30).mapNotNull { it.bitmap() }) }
    private val fit = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    /** İkon paketin genel görünümüne uyuyor mu (bir kez ölçülür)? */
    fun fits(i: PackItem): Boolean = fit.getOrPut(i.name) { style?.let { s -> i.bitmap()?.let { b -> s.fits(b) } } ?: true }
}

object IconPacks {
    private const val OVERLAYS = "/data/overlays/main_packages"
    private const val TP_ICONS = "/data/overlays/themepark/icons"
    private const val TP_SAVED = "/data/data/com.samsung.android.themedesigner/files/theme_appicon/saved"
    private const val TP_BACKUP = "/data/media/0/A/samsung/com.samsung.android.themedesigner/files/theme_appicon/saved"
    /** Paketler her listelendiğinde buraya da kopyalanır: Theme Park silinse de düzenlenebilsin. */
    private const val TP_KEEP = "/data/media/0/A/themepark/saved"
    private const val TP_LAST = "/data/media/0/A/themepark/last"
    private const val PLACEHOLDER = "themedesigner.placeholder_"
    private val ORDER = listOf(PackInfo.Kind.SAVED, PackInfo.Kind.FILES, PackInfo.Kind.SAMSUNG, PackInfo.Kind.LAUNCHER, PackInfo.Kind.OWN)
    private val INTENTS = listOf("org.adw.launcher.THEMES", "org.adw.launcher.icons.ACTION_PICK_ICON", "com.novalauncher.THEME", "com.gau.go.launcherex.theme",
        "com.anddoes.launcher.THEME", "com.teslacoilsw.launcher.THEME", "ginlemon.smartlauncher.THEMES", "com.dlto.atom.launcher.THEME", "com.fede.launcher.THEME_ICONPACK")
    private val JUNK = listOf("abc_", "mtrl_", "m3_", "design_", "notification_", "common_google", "googleg_", "btn_", "sesl_", "ic_mtrl", "avd_", "tooltip_", "exo_")

    @Volatile private var packs: List<PackInfo>? = null
    private val loaded = HashMap<String, PackData>()

    fun forget() { packs = null; synchronized(loaded) { loaded.clear() }; PackItem.clear(); donors = emptyList() }

    val SAVED_DIRS get() = listOf(TP_SAVED, TP_KEEP, TP_BACKUP)

    /** Eksik ikonların alınacağı kurulu launcher paketleri; Blaux en önde. */
    @Volatile private var donors: List<PackData> = emptyList()
    suspend fun loadDonors(ctx: Context, except: String) {
        donors = list(ctx).filter { it.kind == PackInfo.Kind.LAUNCHER && it.id != except }
            .sortedBy { if ("blaux" in it.label.lowercase() || "blaux" in it.id.lowercase()) 0 else 1 }.take(3).map { load(ctx, it) }
    }
    // Paketler genelde AOSP / Google sürümünün adını bilir; sistemdeki eş uygulamalar
    private val ALIAS = mapOf(
        "com.google.android.documentsui" to listOf("com.android.documentsui", "com.google.android.apps.nbu.files", "com.sec.android.app.myfiles"),
        "com.android.documentsui" to listOf("com.google.android.documentsui", "com.google.android.apps.nbu.files", "com.sec.android.app.myfiles"),
        "com.android.providers.downloads.ui" to listOf("com.android.providers.downloads", "com.sec.android.app.downloads"),
        "com.android.providers.downloads" to listOf("com.android.providers.downloads.ui"),
        "com.google.android.packageinstaller" to listOf("com.android.packageinstaller"), "com.samsung.android.packageinstaller" to listOf("com.android.packageinstaller"),
    )
    /** Kurulu paketlerdeki ikon ve hangi paketten geldiği. */
    fun donor(pkg: String): Pair<String, Bitmap>? {
        for ((n, d) in donors.withIndex()) for (p in listOf(pkg) + ALIAS[pkg].orEmpty()) d.forPkg(p)?.bitmap()?.let { return "$n/$p" to it }
        return null
    }

    /** Klasördeki PNG'leri tek root çağrısıyla (tar akışı) kopyalar. Dönen: dosya adları. */
    private fun pullPngs(src: String, dst: File): List<String> {
        dst.deleteRecursively(); dst.mkdirs(); val names = ArrayList<String>()
        runCatching {
            val p = ProcessBuilder("su", "-c", Root.global("cd $src 2>/dev/null && tar -cf - . 2>/dev/null")).redirectError(File("/dev/null")).start()
            p.outputStream.close()
            java.io.DataInputStream(p.inputStream.buffered(1 shl 16)).use { i ->
                val h = ByteArray(512); var long: String? = null
                fun text(o: Int, l: Int) = String(h, o, l).substringBefore('\u0000').trim()
                while (true) {
                    try { i.readFully(h) } catch (_: java.io.EOFException) { break }
                    if (h[0].toInt() == 0) break
                    val size = text(124, 12).ifBlank { "0" }.toInt(8); val body = ByteArray(size); i.readFully(body); i.readFully(ByteArray((512 - size % 512) % 512))
                    if (h[156].toInt().toChar() == 'L') { long = String(body).trimEnd('\u0000'); continue }
                    val n = (long ?: text(0, 100)).substringAfterLast('/'); long = null
                    if (!n.endsWith(".png")) continue
                    names += n
                    if (PLACEHOLDER !in n && '.' in n.removeSuffix(".png")) File(dst, n).writeBytes(body)
                }
            }
            p.waitFor()
        }
        return names
    }

    private fun cacheDir(ctx: Context) = File(ctx.cacheDir, "packs").apply { mkdirs() }

    /** Root dosyasını uygulamanın kendi yazdığı bir kopyaya aktarır (SELinux etiketi ve izinler böylece doğru olur). */
    private fun pull(src: String, dst: File): Boolean = runCatching {
        val tmp = File(dst.path + ".tmp")
        val p = ProcessBuilder("su", "-c", Root.global("cat '${src.replace("'", "'\\''")}' 2>/dev/null")).redirectError(File("/dev/null")).start()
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
        // 2) Theme Park'ın uyguladığı ikonlar (One UI 7+): <paket>.png; uygulanan paketin adı "placeholder_<ad>" dosyasında
        val tp = File(dir, "themepark")
        val applied = pullPngs(TP_ICONS, tp).firstOrNull { PLACEHOLDER in it }?.substringAfter(PLACEHOLDER)?.removeSuffix(".png").orEmpty()
        // 3) Theme Park'ta yapılıp kaydedilen paketler: katmanları, rengi ve efektiyle. Theme Park silindiyse A'nın yedeğinden
        Root.execBlocking(Root.global("for d in $TP_SAVED/*; do [ -f \"\$d/save_data.zip\" ] && { n=\"\${d##*/}\"; mkdir -p \"$TP_KEEP/\$n\"; cp -u \"\$d/save_data.zip\" \"$TP_KEEP/\$n/\"; }; done; for f in $TP_SAVED/*/save_data.zip $TP_KEEP/*/save_data.zip $TP_BACKUP/*/save_data.zip; do [ -f \"\$f\" ] && stat -c '%s %Y %n' \"\$f\"; done; true")).out.lines().forEach { l ->
            val (size, time, path) = l.trim().split(' ', limit = 3).takeIf { it.size == 3 } ?: return@forEach
            val n = path.removeSuffix("/save_data.zip").substringAfterLast('/')
            if ("@tp/$n" in out) return@forEach
            val f = File(dir, "tp-${Integer.toHexString(n.hashCode())}-$size-$time.zip"); keep += f.name
            if (!f.exists() && !pull(path, f)) return@forEach
            out["@tp/$n"] = PackInfo("@tp/$n", n, n == applied, PackInfo.Kind.SAVED, f.path, time.toLongOrNull() ?: 0L)
        }
        // Theme Park'ın en son uyguladığı ikonların yedeği (klasör silinmişse)
        val last = File(dir, "tplast"); pullPngs(TP_LAST, last)
        if (!last.listFiles().isNullOrEmpty()) out["@tplast"] = PackInfo("@tplast", tr("Theme Park yedeği"), false, PackInfo.Kind.FILES, last.path)
        if (!tp.listFiles().isNullOrEmpty() && out["@tp/$applied"] == null)
            out["@themepark"] = PackInfo("@themepark", applied.ifBlank { "Theme Park" }, true, PackInfo.Kind.FILES, tp.path)
        dir.listFiles { f -> f.isFile && f.name !in keep }?.forEach { it.delete() }

        // 4) Eski One UI: kurulu tema paketleri + Hex
        pm.getInstalledApplications(0).filter { a ->
            val p = a.packageName
            p == activeIcon || ((a.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && p != "com.samsung.android.themedesigner" &&
                (p.startsWith("com.samsung.themedesigner.") || p.startsWith("com.samsung.android.themedesigner.") || ".theme." in p || p.startsWith("com.hex")))
        }.forEach { a -> if (a.packageName !in out) out[a.packageName] = PackInfo(a.packageName, lab(a.packageName), a.packageName == activeIcon, PackInfo.Kind.SAMSUNG) }

        // 5) Launcher ikon paketleri (Nova / ADW / Apex …)
        INTENTS.flatMap { i ->
            runCatching { pm.queryIntentActivities(Intent(i), 0) + pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(i), 0) }.getOrDefault(emptyList())
        }.map { it.activityInfo.packageName }.distinct().forEach { p -> if (p != ctx.packageName) out[p] = PackInfo(p, lab(p), false, PackInfo.Kind.LAUNCHER) }

        out["@own"] = PackInfo("@own", tr("Uygulamaların kendi ikonları"), false, PackInfo.Kind.OWN)
        out.values.sortedWith(compareByDescending<PackInfo> { it.active }.thenBy { ORDER.indexOf(it.kind) }.thenByDescending { it.time }.thenBy { it.label.lowercase() }).also { packs = it }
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
                    PackInfo.Kind.SAVED -> saved(ctx, p)
                    PackInfo.Kind.OWN -> own(ctx)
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

    private fun own(ctx: Context): PackData = PackData(appNames(ctx).label.map { (pk, n) ->
        PackItem(pk, setOf(pk), n, "@own/$pk", { appLayers(ctx, pk) }) { appLayers(ctx, pk)?.let { renderLayers(it, it.d0) } }
    }.sortedBy { it.label.lowercase() }, null, 1f)

    /** Gson ile "anahtar → JSON metni" biçiminde yazılmış kayıt (theme_appicon_save.json2) + katman resimleri. */
    private fun saved(ctx: Context, p: PackInfo): PackData {
        val zf = p.path!!; val entries = HashMap<String, String>(); var text = ""
        java.util.zip.ZipFile(zf).use { z ->
            z.entries().asSequence().forEach { e -> entries[e.name.substringAfterLast('/')] = e.name }
            text = z.getInputStream(z.getEntry(entries.getValue("theme_appicon_save.json2"))).bufferedReader().readText()
        }
        val zip = java.util.zip.ZipFile(zf) // ikon başına yeniden açmamak için açık kalır
        fun img(uri: String): Bitmap? {
            val e = entries[uri.substringBefore('?').substringAfterLast('/')] ?: return null
            return BitmapFactory.decodeStream(zip.getInputStream(zip.getEntry(e)))?.let { square(it) }
        }
        val root = JSONObject(text)
        fun raw(k: String) = root.optString("IconPackState$k").takeIf { it.isNotBlank() && it != "null" }
        fun JSONObject.s(k: String) = if (isNull(k)) null else optString(k).takeIf { it.isNotBlank() }
        fun JSONObject.i(k: String) = if (isNull(k)) null else optInt(k)
        // Theme Park'ın çizip kaydettiği bitmiş ikonlar: ad → dosya
        val done = HashMap<String, String>()
        runCatching {
            val u = JSONObject(root.getString("ThemeManageruris")); val re = Regex("[^/\"\\\\]+\\.png")
            u.keys().forEach { k -> re.findAll(u.optString(k)).lastOrNull()?.value?.takeIf { it in entries }?.let { done[k] = it } }
        }
        val packFx = fxOf(raw("shaderParamStr")?.let { runCatching { org.json.JSONTokener(it).nextValue() as? String }.getOrNull() })
        val d0 = packFx.copy(tint = raw("iconColor")?.toIntOrNull() ?: 0)
        val lab = appNames(ctx).label; val list = org.json.JSONArray(raw("customList") ?: "[]")
        val items = (0 until list.length()).mapNotNull { n ->
            val o = list.getJSONObject(n); val pk = o.s("packageName") ?: return@mapNotNull null
            if (o.optInt("type") in 4..5) return@mapNotNull null // "tüm uygulamalar" ve klasör
            val e = o.optJSONObject("editInfo") ?: return@mapNotNull null
            val ready = listOfNotNull(o.s("icName"), o.s("targetPackageName")?.let { t -> t + "_" + (o.s("icName") ?: o.s("className") ?: pk) }, "appicon_$pk").firstNotNullOfOrNull { done[it] }
            val mono = e.i("monoChromeTint") != null && e.s("monoImg") != null
            val fg = e.s(if (mono) "monoImg" else "iconImg"); val bg = e.s(if (mono) "maskImg" else "bgImg"); val mask = e.s("maskImg")
            if (fg == null && bg == null && ready == null) return@mapNotNull null
            val own = fxOf(e.s("shaderParamStr")).copy(tint = e.i("iconColor") ?: 0)
            fun make() = if (fg == null && bg == null) null else Layers(fg?.let { img(it) }, bg?.let { img(it) }, mask?.let { img(it) },
                e.optDouble("posX", 0.0).toFloat() / 384f, e.optDouble("posY", 0.0).toFloat() / 384f, e.optDouble("scale", 1.0).toFloat(), own)
            PackItem(pk, setOf(pk), lab[pk] ?: pk, "${p.path}/$pk", { make() }) { ready?.let { img(it) } ?: make()?.let { renderLayers(it, it.d0) } }
        }
        val tray = raw("maskUri")?.let { m -> img(m.trim('"').replace("\\/", "/")) }
        val sc = raw("iconScale")?.let { runCatching { JSONObject(it).optDouble("scale", 1.0).toFloat() }.getOrNull() } ?: 1f
        return PackData(items.sortedBy { it.label.lowercase() }, tray, sc.coerceIn(0.3f, 1.2f), d0)
    }

    /** Theme Park efekt ayarı → A'nın karşılığı. */
    private fun fxOf(json: String?): Design = runCatching {
        val o = JSONObject(json!!)
        fun f(k: String, d: Double) = o.optDouble(k, d).toFloat()
        fun c(k: String, d: Int) = o.optInt(k, d) or 0xFF000000.toInt()
        fun dir(d: Double) = ((f("lightDirAngle", d) - 90f) % 360f + 360f) % 360f
        val n = Design()
        when (o.optString("type")) {
            "EMBOSS" -> n.copy(fx = "emboss", power = f("emboStrength", 0.5).coerceIn(0f, 1f), light = dir(45.0))
            "GLASS" -> n.copy(fx = "glass", c1 = c("glassColor", 0x808080), c2 = c("lightColor", -1), power = f("lightStrength", 0.7).coerceIn(0f, 1f), light = dir(-30.0))
            "GRADIENT" -> n.copy(fx = "gradient", c1 = c("gradientColor1", n.c1), c2 = c("gradientColor2", n.c2), angle = (f("gradientAngle", 45.0) % 360f + 360f) % 360f, power = 1f)
            "DUOTONE" -> n.copy(fx = "duotone", c1 = c("shadowColor", -0x1000000), c2 = c("highlightColor", -1), power = 1f)
            "FILM_GRAIN" -> n.copy(fx = "grain", power = f("grayscaleIntensity", 1.0).coerceIn(0f, 1f))
            else -> n
        }
    }.getOrDefault(Design())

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
    fun trayLayers(ctx: Context, pkg: String, d: PackData): Layers? {
        d.style?.takeIf { it.mono }?.let { st ->
            monoGlyph(ctx, pkg, st)?.let { g -> return Layers(g, d.tray ?: st.tray, null, (1 - st.size) / 2, (1 - st.size) / 2, st.size) }
        }
        val tray = d.tray ?: return appLayers(ctx, pkg)
        val k = if (d.scale < 1f) d.scale else 0.72f
        return Layers(iconLayer(ctx, pkg, "fg") ?: iconLayer(ctx, pkg, "orig") ?: return null, tray, null, (1 - k) / 2, (1 - k) / 2, k, d.d0)
    }

    fun onTray(ctx: Context, pkg: String, d: PackData): Bitmap? = if (d.tray == null && d.style?.mono != true) null else runCatching { trayLayers(ctx, pkg, d)?.let { renderLayers(it, it.d0) } }.getOrNull()
}

/** Uygulamanın kendi ikonu, katmanlarıyla. Adaptif değilse tek parça. */
fun appLayers(ctx: Context, pkg: String): Layers? {
    val bg = iconLayer(ctx, pkg, "bg")
    return if (bg != null) Layers(iconLayer(ctx, pkg, "fg"), bg, d0 = Design(shape = "squircle")) else iconLayer(ctx, pkg, "orig")?.let { Layers(it) }
}

/** Uygulamanın kendi APK'sındaki (temasız) ikon: orig = tamamı, fg / bg = ön ve arka katman, mono = tek renk katman. */
fun iconLayer(ctx: Context, pkg: String, layer: String, size: Int = 192): Bitmap? = runCatching {
    val pm = ctx.packageManager; val ai = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: SecureFolder.info(pkg) ?: pm.getApplicationInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
    val res = pm.getResourcesForApplication(ai)
    val d = ai.icon.takeIf { it != 0 }?.let { res.getDrawableForDensity(it, 640, null) } ?: return null
    if (layer == "orig") return if (size == 192) drawableBitmap(d) else Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { d.setBounds(0, 0, size, size); d.draw(Canvas(it)) }
    val a = d as? android.graphics.drawable.AdaptiveIconDrawable ?: return null
    val l = (if (layer == "fg") a.foreground else if (layer == "bg") a.background else if (android.os.Build.VERSION.SDK_INT >= 33) a.monochrome else null) ?: return null
    val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    l.mutate(); if (layer == "mono") l.setTint(-1)
    l.setBounds(-size / 4, -size / 4, size + size / 4, size + size / 4); l.draw(Canvas(b)); b
}.getOrNull()
