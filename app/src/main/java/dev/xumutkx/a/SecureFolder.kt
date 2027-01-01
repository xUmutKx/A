package dev.xumutkx.a

import android.content.Context
import android.content.pm.ApplicationInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val SECURE_FOLDER = "com.samsung.knox.securefolder"

/**
 * Secure Folder (ayrı kullanıcı, genelde 150) içindeki uygulamalar. Yalnızca orada kurulu olanları PackageManager
 * bu kullanıcıdan göstermez; adları ve ikonları APK'larından okunur.
 */
object SecureFolder {
    @Volatile private var infos: Map<String, ApplicationInfo> = emptyMap()
    /** Yalnızca Secure Folder'da kurulu uygulamanın bilgisi. */
    fun info(pkg: String): ApplicationInfo? = infos[pkg]

    /** Secure Folder'daki bütün paketler; yoksa boş. */
    suspend fun load(ctx: Context): Set<String> = withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        // 95-99 Dual Messenger: aynı uygulamaların kopyası
        val users = Regex("""UserInfo\{(\d+):""").findAll(Root.execBlocking("pm list users").out).map { it.groupValues[1].toInt() }.filter { it != 0 && it !in 95..99 }.toList()
        val all = LinkedHashSet<String>(); val out = HashMap<String, ApplicationInfo>()
        for (u in users) {
            val here = Root.execBlocking("pm list packages --user $u").out.lines().map { it.removePrefix("package:").trim() }.filter { it.matches(Regex("[A-Za-z0-9_.]+")) }
            all += here
            val only = here.filter { p -> p !in out && runCatching { pm.getApplicationInfo(p, 0) }.isFailure }
            if (only.isEmpty()) continue
            var cur = ""; val paths = HashMap<String, MutableList<String>>()
            Root.execBlocking("for p in ${only.joinToString(" ")}; do echo \"#\$p\"; pm path --user $u \$p; done; true").out.lines().forEach { l ->
                if (l.startsWith("#")) cur = l.drop(1) else if (l.startsWith("package:")) paths.getOrPut(cur) { ArrayList() } += l.removePrefix("package:").trim()
            }
            paths.forEach { (p, l) -> runCatching {
                val base = l.firstOrNull { it.endsWith("/base.apk") } ?: l.first()
                val ai = pm.getPackageArchiveInfo(base, 0)!!.applicationInfo!!
                ai.sourceDir = base; ai.publicSourceDir = base
                (l - base).takeIf { it.isNotEmpty() }?.toTypedArray()?.let { ai.splitSourceDirs = it; ai.splitPublicSourceDirs = it }
                out[p] = ai
            } }
        }
        infos = out
        all
    }
}
