package dev.xumutkx.a

import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

/**
 * Bir paketin kaynak adlarını resources.arsc'den doğrudan okur (tür → adlar). Kimlik tahmini yapmaz;
 * seyrek tablolar ve One UI 8.x'te de çalışır.
 */
object ResNames {
    private val cache = HashMap<String, Map<String, List<String>>>()

    fun of(ctx: Context, pkg: String, type: String): List<String> = synchronized(cache) {
        cache.getOrPut(pkg) {
            val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
            val out = HashMap<String, LinkedHashSet<String>>()
            (listOf(ai.sourceDir) + ai.splitSourceDirs.orEmpty()).forEach { apk ->
                runCatching {
                    ZipFile(apk).use { z ->
                        val e = z.getEntry("resources.arsc") ?: return@use
                        parse(ByteBuffer.wrap(z.getInputStream(e).readBytes()).order(ByteOrder.LITTLE_ENDIAN), out)
                    }
                }
            }
            out.mapValues { it.value.toList() }
        }[type].orEmpty()
    }

    private fun pool(b: ByteBuffer, at: Int): List<String> {
        val head = b.getShort(at + 2).toInt() and 0xffff
        val count = b.getInt(at + 8)
        val utf8 = b.getInt(at + 16) and 0x100 != 0
        val start = at + b.getInt(at + 20)
        return List(count) { i ->
            var p = start + b.getInt(at + head + i * 4)
            fun len8(): Int { var v = b.get(p++).toInt() and 0xff; if (v and 0x80 != 0) v = ((v and 0x7f) shl 8) or (b.get(p++).toInt() and 0xff); return v }
            if (utf8) {
                len8(); val n = len8()
                String(ByteArray(n) { b.get(p + it) }, Charsets.UTF_8)
            } else {
                var n = b.getShort(p).toInt() and 0xffff; p += 2
                if (n and 0x8000 != 0) { n = ((n and 0x7fff) shl 16) or (b.getShort(p).toInt() and 0xffff); p += 2 }
                String(CharArray(n) { b.getShort(p + it * 2).toInt().toChar() })
            }
        }
    }

    private fun parse(b: ByteBuffer, out: HashMap<String, LinkedHashSet<String>>) {
        var at = b.getShort(2).toInt()
        while (at + 8 <= b.limit()) {
            val size = b.getInt(at + 4)
            if (size <= 0) return
            if (b.getShort(at).toInt() == 0x0200) { // paket
                val types = pool(b, at + b.getInt(at + 268))
                val keys = pool(b, at + b.getInt(at + 276))
                var c = at + (b.getShort(at + 2).toInt() and 0xffff)
                while (c + 8 <= at + size) {
                    val cs = b.getInt(c + 4)
                    if (cs <= 0) break
                    if (b.getShort(c).toInt() == 0x0201) { // tür tablosu
                        val type = types.getOrNull((b.get(c + 8).toInt() and 0xff) - 1)
                        val flags = b.get(c + 9).toInt()
                        val n = b.getInt(c + 12)
                        val entries = c + b.getInt(c + 16)
                        val offs = c + (b.getShort(c + 2).toInt() and 0xffff)
                        if (type == "color" || type == "drawable") {
                            val set = out.getOrPut(type) { LinkedHashSet() }
                            for (i in 0 until n) {
                                val off = when {
                                    flags and 1 != 0 -> (b.getShort(offs + i * 4 + 2).toInt() and 0xffff) * 4 // seyrek
                                    flags and 2 != 0 -> (b.getShort(offs + i * 2).toInt() and 0xffff).let { if (it == 0xffff) -1 else it * 4 }
                                    else -> b.getInt(offs + i * 4)
                                }
                                if (off == -1) continue
                                val e = entries + off
                                val ef = b.getShort(e + 2).toInt()
                                val key = if (ef and 8 != 0) b.getShort(e).toInt() and 0xffff else b.getInt(e + 4) // kompakt giriş
                                keys.getOrNull(key)?.let { set.add(it) }
                            }
                        }
                    }
                    c += cs
                }
            }
            at += size
        }
    }
}
