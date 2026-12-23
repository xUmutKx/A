package dev.xumutkx.a.hook

import de.robv.android.xposed.XposedBridge
import java.io.File

/**
 * SystemUI 90 saniyede 4 kez başlarsa çökme döngüsü sayılır ve A, yeni sürüm kurulana kadar SystemUI'a dokunmaz.
 */
object CrashGuard {
    fun allow(dir: String, version: String): Boolean = runCatching {
        val file = File(dir, "a_guard")
        val old = runCatching { file.readText().split('\n') }.getOrDefault(emptyList())
        if (old.getOrNull(0) == version && old.getOrNull(1) == "off") return false
        val now = System.currentTimeMillis()
        val starts = (if (old.getOrNull(0) == version) old.getOrNull(2).orEmpty().split(',').mapNotNull { it.toLongOrNull() } else emptyList())
            .filter { now - it in 0..90_000 } + now
        val off = starts.size >= 4
        file.writeText("$version\n${if (off) "off" else "on"}\n${starts.joinToString(",")}")
        if (off) XposedBridge.log("A: SystemUI art arda yeniden başladı, SystemUI kancaları kapatıldı")
        !off
    }.getOrDefault(true)
}
