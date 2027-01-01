package dev.xumutkx.a

/**
 * Renkli ikonu paketin diline çevirir: zemin ve çerçeveler atılır, dolu alanlar içi boş çizgiye döner, zaten ince olan
 * çizgiler aynen kalır. Böylece kocaman beyaz alan oluşmaz. Android'e bağlı değildir (test edilebilsin).
 */
object LineIcon {
    private fun diff(a: Int, b: Int) = Math.abs((a shr 16 and 255) - (b shr 16 and 255)) + Math.abs((a shr 8 and 255) - (b shr 8 and 255)) + Math.abs((a and 255) - (b and 255))

    /** Maske içindeki her pikselin maske dışına uzaklığı (piksel). Resim kenarı da dışarı sayılır. */
    private fun dist(m: BooleanArray, n: Int): FloatArray {
        val d = FloatArray(n * n) { if (m[it]) 1e6f else 0f }; val r = 1.4142f
        for (y in 0 until n) for (x in 0 until n) { val i = y * n + x; if (!m[i]) continue
            var v = if (x == 0 || y == 0 || x == n - 1 || y == n - 1) 1f else d[i]
            if (x > 0) v = minOf(v, d[i - 1] + 1); if (y > 0) { v = minOf(v, d[i - n] + 1); if (x > 0) v = minOf(v, d[i - n - 1] + r); if (x < n - 1) v = minOf(v, d[i - n + 1] + r) }
            d[i] = v }
        for (y in n - 1 downTo 0) for (x in n - 1 downTo 0) { val i = y * n + x; if (!m[i]) continue
            var v = d[i]
            if (x < n - 1) v = minOf(v, d[i + 1] + 1); if (y < n - 1) { v = minOf(v, d[i + n] + 1); if (x < n - 1) v = minOf(v, d[i + n + 1] + r); if (x > 0) v = minOf(v, d[i + n - 1] + r) }
            d[i] = v }
        return d
    }

    /** Komşu pikselleri benzeyen alanlar (geçişli renkler tek alan sayılır). Küçük kırıntılar komşusuna katılır. */
    private class Seg(val of: IntArray, val color: IntArray)
    private fun segment(px: IntArray, m: BooleanArray, n: Int): Seg {
        val t = n * n; val lab = IntArray(t) { -1 }; val q = IntArray(t); var k = 0
        val areas = ArrayList<Int>(); val cols = ArrayList<Int>()
        // kenar pikselleri duvar: yumuşatılmış kenar boyunca iki renk birbirine sızmasın. Kıl payı ızgaralar da böyle kaybolur
        val wall = BooleanArray(t) { i -> val x = i % n; m[i] && (
            (x > 0 && x < n - 1 && m[i - 1] && m[i + 1] && diff(px[i - 1], px[i + 1]) > 50) || (i >= n && i < t - n && m[i - n] && m[i + n] && diff(px[i - n], px[i + n]) > 50)) }
        for (s in 0 until t) { if (!m[s] || wall[s] || lab[s] >= 0) continue
            var h = 0; var e = 0; q[e++] = s; lab[s] = k; var r = 0L; var g = 0L; var b = 0L
            while (h < e) { val i = q[h++]; val p = px[i]; r += p shr 16 and 255; g += p shr 8 and 255; b += p and 255; val x = i % n
                fun go(j: Int) { if (m[j] && !wall[j] && lab[j] < 0 && diff(px[j], p) < 40) { lab[j] = k; q[e++] = j } }
                if (x > 0) go(i - 1); if (x < n - 1) go(i + 1); if (i >= n) go(i - n); if (i < t - n) go(i + n) }
            areas += e; cols += ((r / e).toInt() shl 16) or ((g / e).toInt() shl 8) or (b / e).toInt(); k++ }
        val min = t * 0.0012f; var h = 0; var e = 0
        if (areas.any { it >= min }) {
            for (i in 0 until t) if (lab[i] >= 0) { if (areas[lab[i]] < min) lab[i] = -1 else q[e++] = i }
            while (h < e) { val i = q[h++]; val x = i % n
                fun go(j: Int) { if (m[j] && lab[j] < 0) { lab[j] = lab[i]; q[e++] = j } }
                if (x > 0) go(i - 1); if (x < n - 1) go(i + 1); if (i >= n) go(i - n); if (i < t - n) go(i + n) }
            for (i in 0 until t) if (lab[i] < 0) m[i] = false
        }
        // bitişik ve aynı renkteki alanlar tek alan (ızgara kareleri, geçişin bantları)
        val up = IntArray(k) { it }
        fun root(a: Int): Int { var x = a; while (up[x] != x) { up[x] = up[up[x]]; x = up[x] }; return x }
        fun join(a: Int, b: Int) { if (a < 0 || b < 0 || a == b) return; val x = root(a); val y = root(b); if (x != y && diff(cols[a], cols[b]) < 45) up[x] = y }
        for (i in 0 until t) { if (i % n < n - 1) join(lab[i], lab[i + 1]); if (i < t - n) join(lab[i], lab[i + n]) }
        for (i in 0 until t) if (lab[i] >= 0) lab[i] = root(lab[i])
        val sum = HashMap<Int, LongArray>()
        for (i in 0 until t) if (lab[i] >= 0) { val a = sum.getOrPut(lab[i]) { LongArray(4) }; val p = px[i]; a[0]++; a[1] += (p shr 16 and 255).toLong(); a[2] += (p shr 8 and 255).toLong(); a[3] += (p and 255).toLong() }
        val color = IntArray(k); sum.forEach { (l, a) -> color[l] = ((a[1] / a[0]).toInt() shl 16) or ((a[2] / a[0]).toInt() shl 8) or (a[3] / a[0]).toInt() }
        return Seg(lab, color)
    }

    private class Box(val x0: Int, val y0: Int, val x1: Int, val y1: Int, val count: Int) { val w get() = x1 - x0 + 1; val h get() = y1 - y0 + 1; val max get() = maxOf(w, h) }
    private fun box(m: BooleanArray, n: Int): Box? {
        var x0 = n; var x1 = -1; var y0 = n; var y1 = -1; var c = 0
        for (i in m.indices) if (m[i]) { val x = i % n; val y = i / n; c++; if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
        return if (c == 0) null else Box(x0, y0, x1, y1, c)
    }

    /** Zemin gibi mi: büyük, dolu, iki yönde simetrik (kare, yuvarlak köşeli kare, daire). Delikler dolu sayılır. */
    private fun plate(m: BooleanArray, n: Int): Boolean {
        val b = box(m, n) ?: return false
        if (b.max < n * 0.5f || b.w < b.h * 0.86f || b.h < b.w * 0.86f) return false
        // dış hat: satır ve sütunda ilk-son piksel arası
        val l = IntArray(n) { n }; val r = IntArray(n) { -1 }
        for (i in m.indices) if (m[i]) { val x = i % n; val y = i / n; if (x < l[y]) l[y] = x; if (x > r[y]) r[y] = x }
        var area = 0; var bad = 0
        for (y in b.y0..b.y1) { if (r[y] < 0) return false; area += r[y] - l[y] + 1
            bad += Math.abs((l[y] - b.x0) - (b.x1 - r[y])); val o = b.y0 + b.y1 - y; if (r[o] < 0) return false; bad += Math.abs(l[y] - l[o]) }
        return area > b.w * b.h * 0.74f && bad < area * 0.05f
    }

    /** Ortalama kalınlığı sınırın altında kalan parçalar. */
    private fun thinParts(m: BooleanArray, n: Int, limit: Float): BooleanArray {
        val t = n * n; val seen = BooleanArray(t); val out = BooleanArray(t); val q = IntArray(t); val d = dist(m, n)
        for (s in 0 until t) { if (!m[s] || seen[s]) continue
            var h = 0; var e = 0; var rim = 0; q[e++] = s; seen[s] = true
            while (h < e) { val i = q[h++]; val x = i % n; if (d[i] <= 1f) rim++
                fun go(j: Int) { if (m[j] && !seen[j]) { seen[j] = true; q[e++] = j } }
                if (x > 0) go(i - 1); if (x < n - 1) go(i + 1); if (i >= n) go(i - n); if (i < t - n) go(i + n) }
            if (2f * e / maxOf(1, rim) < limit) for (i in 0 until e) out[q[i]] = true }
        return out
    }

    /** Küçük parçaları atar. */
    private fun clean(m: BooleanArray, n: Int, min: Float): BooleanArray {
        val t = n * n; val seen = BooleanArray(t); val out = BooleanArray(t); val q = IntArray(t)
        for (s in 0 until t) { if (!m[s] || seen[s]) continue
            var h = 0; var e = 0; q[e++] = s; seen[s] = true
            while (h < e) { val i = q[h++]; val x = i % n
                fun go(j: Int) { if (m[j] && !seen[j]) { seen[j] = true; q[e++] = j } }
                if (x > 0) go(i - 1); if (x < n - 1) go(i + 1); if (i >= n) go(i - n); if (i < t - n) go(i + n) }
            if (e >= min) for (i in 0 until e) out[q[i]] = true }
        return out
    }

    /**
     * px: n×n ARGB. stroke: çizgi kalınlığının simge boyutuna oranı. line: paket çizgi mi (değilse dolu simge).
     * Dönen: n×n saydamlık, ya da çıkarılacak bir şey yoksa null.
     */
    fun of(px: IntArray, n: Int, stroke: Float, line: Boolean): IntArray? {
        val t = n * n; var m = clean(BooleanArray(t) { px[it] ushr 24 > 140 }, n, t * 0.0006f)
        val seg = segment(px, m, n)
        // zeminleri soy: kare içinde daire, çerçeve içinde siyah kutu…
        for (round in 0 until 5) {
            if (!plate(m, n)) break
            val edge = HashMap<Int, Int>(); var total = 0
            for (i in 0 until t) { if (!m[i]) continue; val x = i % n
                if (x == 0 || x == n - 1 || i < n || i >= t - n || !m[i - 1] || !m[i + 1] || !m[i - n] || !m[i + n]) { edge.merge(seg.of[i], 1, Int::plus); total++ } }
            val c = seg.color[(edge.maxByOrNull { it.value } ?: break).key]
            val rim = edge.filter { diff(seg.color[it.key], c) < 75 }
            if (rim.values.sum() < total * 0.6f) break
            val rest = clean(BooleanArray(t) { m[it] && seg.of[it] !in rim }, n, t * 0.0012f)
            // resim gibi, zeminle kaynaşan ikon: alanlar yetmiyorsa zeminden farklı her piksel simgedir
            val seen = BooleanArray(t) { m[it] && diff(px[it], c) > 130 }; val vis = seen.count { it }
            if (vis > t * 0.05f && (0 until t).count { seen[it] && rest[it] } < vis * 0.5f) { m = clean(seen, n, t * 0.004f); break }
            val b = box(rest, n) ?: break
            if (b.count < t * 0.004f || b.max < n * 0.12f) break
            // zeminle aynı renkteki iç alanlar: ince çizginin (harf, halka) boşluğuysa boşluk, dolu şeklin üstündeyse ayrıntı (yazı, göz)
            val solid = BooleanArray(t) { rest[it] && diff(seg.color[seg.of[it]], c) >= 75 }
            val w = stroke * b.max
            val thin = thinParts(solid, n, w * 2.6f)
            val near = HashMap<Int, IntArray>() // iç alan → [ince komşu, dolu komşu]
            for (i in 0 until t) { if (!rest[i] || solid[i]) continue; val x = i % n; val a = near.getOrPut(seg.of[i]) { IntArray(2) }
                fun go(j: Int) { if (solid[j]) a[if (thin[j]) 0 else 1]++ }
                if (x > 0) go(i - 1); if (x < n - 1) go(i + 1); if (i >= n) go(i - n); if (i < t - n) go(i + n) }
            m = clean(BooleanArray(t) { solid[it] || (rest[it] && near[seg.of[it]].let { a -> a != null && a[1] > a[0] }) }, n, t * 0.0012f)
        }
        val b = box(m, n) ?: return null
        val w = (stroke * b.max).coerceAtLeast(n * 0.012f)
        // gövde: en büyük renk; ondan farklı alanlar iç ayrıntı
        val area = HashMap<Int, Int>(); for (i in 0 until t) if (m[i]) area.merge(seg.of[i], 1, Int::plus)
        val body = seg.color[area.maxByOrNull { it.value }!!.key]
        var parts = area.filter { (k, v) -> diff(seg.color[k], body) >= 75 && v > b.count * 0.004f }.entries.sortedByDescending { it.value }.map { it.key }
        if (parts.size > 9) parts = parts.take(3)
        val out = IntArray(t)
        fun a(v: Float) = (v.coerceIn(0f, 1f) * 255).toInt()
        val d = dist(m, n)
        if (!line) { val cut = parts.toSet(); for (i in 0 until t) if (m[i]) out[i] = if (seg.of[i] in cut) 0 else a(d[i]); return out }
        for (i in 0 until t) if (m[i]) out[i] = a(w - d[i] + 1f)
        for (k in parts) { val dk = dist(BooleanArray(t) { m[it] && seg.of[it] == k }, n); for (i in 0 until t) if (dk[i] > 0f) out[i] = maxOf(out[i], a(w - dk[i] + 1f)) }
        return out
    }

    /**
     * Göze eşit büyüklük: kare daha iri, üçgen ve yassı şekil daha ufak göründüğünden kutu boyu yetmez; kapladığı alan da sayılır.
     * Dönen: x, y, kenar (kare kırpma) ve hedef boyun çarpanı (daire = 1).
     */
    fun optical(alpha: IntArray, n: Int): FloatArray? {
        val m = BooleanArray(alpha.size) { alpha[it] > 90 }; val b = box(m, n) ?: return null
        val l = IntArray(n) { n }; val r = IntArray(n) { -1 }
        for (i in m.indices) if (m[i]) { val x = i % n; val y = i / n; if (x < l[y]) l[y] = x; if (x > r[y]) r[y] = x }
        var hull = 0; for (y in b.y0..b.y1) if (r[y] >= 0) hull += r[y] - l[y] + 1
        val byArea = b.max * Math.sqrt(0.785 / hull).toFloat()
        val s = b.max.toFloat()
        return floatArrayOf(b.x0 + b.w / 2f - s / 2, b.y0 + b.h / 2f - s / 2, s, Math.sqrt(byArea.toDouble()).toFloat().coerceIn(0.88f, 1.15f))
    }

    /** limit: beklenen çizgi kalınlığı (boyuta oranla). Çizginin iki katından kalın alanların payı; köşeli dış çerçeve varsa 1. */
    fun bulk(ink: BooleanArray, n: Int, limit: Float): Float {
        val b = box(ink, n) ?: return 0f; val d = dist(ink, n)
        fun at(fx: Float, fy: Float): Boolean { val x = (b.x0 + 2 + fx * (b.w - 5)).toInt().coerceIn(0, n - 1); val y = (b.y0 + 2 + fy * (b.h - 5)).toInt().coerceIn(0, n - 1); return ink[y * n + x] }
        // ikonu boydan boya kaplayan, köşeleri dolu beyazlık: siyah kutunun arkasında kalan beyaz kare
        if (b.w > n * 0.93f && b.h > n * 0.93f && at(0f, 0f) && at(1f, 0f) && at(0f, 1f) && at(1f, 1f)) return 1f
        if (b.max > n * 0.5f && listOf(0f, 0.5f, 1f).all { at(it, 0f) && at(it, 1f) && at(0f, it) && at(1f, it) }) return 1f
        val w = limit * b.max
        return d.count { it > w }.toFloat() / b.count
    }

    /** Simgenin doluluğu (kutusuna oranla) ve ortalama çizgi kalınlığı (boyutuna oranla). */
    fun measure(ink: BooleanArray, n: Int): Pair<Float, Float>? {
        val b = box(ink, n) ?: return null; val d = dist(ink, n)
        var s = 0f; var c = 0
        for (i in d.indices) if (d[i] > 0f) { val x = i % n; val y = i / n // sırt pikselleri: çizginin ortası
            val v = d[i]; if ((x == 0 || d[i - 1] <= v) && (x == n - 1 || d[i + 1] <= v) && (y == 0 || d[i - n] <= v) && (y == n - 1 || d[i + n] <= v)) { s += v; c++ } }
        return b.count.toFloat() / (b.w * b.h) to (if (c == 0) 0.05f else (2f * s / c - 1f).coerceAtLeast(1f) / b.max)
    }
}
