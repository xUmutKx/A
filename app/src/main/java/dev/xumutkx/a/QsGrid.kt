package dev.xumutkx.a

import android.content.Context

/**
 * Hızlı panel düğme düzeni. One UI, QuickStar bağlı değilken SystemUI her açıldığında bu ayarı 0'a çeker; A güncellenince
 * de öyle olur. İstenen değer A'da durur (varsayılan: açık, 5) ve açılışta, güncellemede, SystemUI yenilenince geri yazılır.
 * SystemUI içindeki kanca da (QuickStarless) aynı değeri "qs_grid" tercihinden okur.
 */
object QsGrid {
    const val PREF = "qs_grid" // 0..10 genişlik, -1 kapalı
    private const val KEY = "quickstar_qs_tile_layout_custom_matrix"
    @Volatile private var want = -2

    fun init(ctx: Context) {
        val p = ctx.hookPrefs()
        if (!p.contains(PREF)) p.edit().putInt(PREF, 5).apply()
        want = p.getInt(PREF, 5)
    }
    fun get(ctx: Context): Int { if (want == -2) init(ctx); return want }
    fun set(ctx: Context, v: Int) { want = v; ctx.hookPrefs().edit().putInt(PREF, v).apply() }

    fun cmd(): String = if (want < 0) put(Ns.GLOBAL, KEY, "0") else put(Ns.GLOBAL, KEY + "_width", "$want") + "; " + put(Ns.GLOBAL, KEY, "1")

    /** SystemUI ayarı sıfırladıktan sonra geri yazar; komutu bekletmez. */
    fun later(vararg sec: Int): String = if (want < 0) "true" else
        "(" + sec.joinToString("; ") { "sleep $it; " + cmd() } + ") >/dev/null 2>&1 </dev/null &"

    /** Ayar bozulmuşsa düzeltir. */
    fun fix(ctx: Context) {
        val w = get(ctx)
        if (w >= 0 && (ctx.readSetting(Ns.GLOBAL, KEY) != "1" || ctx.readSetting(Ns.GLOBAL, KEY + "_width") != "$w")) Root.execBlocking(cmd())
    }
}
