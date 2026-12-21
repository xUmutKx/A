package dev.xumutkx.a

import android.content.Context
import org.json.JSONObject

/** Uygulama başına kural (Display Assistant + Sound Assistant tarzı). -1 = dokunma. */
data class Rule(
    val hz: Int = -1,
    val timeoutSec: Int = -1,
    val keepOn: Boolean = false,
    val brightMax: Int = -1,      // 0..255
    val mediaVol: Int = -1,       // 0..100 yüzde
    val rotate: Int = -1,         // 0 dikey, 1 otomatik
) {
    val empty get() = this == Rule()
    fun json() = JSONObject().put("hz", hz).put("t", timeoutSec).put("k", keepOn).put("b", brightMax).put("v", mediaVol).put("r", rotate).toString()
    companion object {
        fun parse(s: String?): Rule = try {
            val o = JSONObject(s ?: "{}")
            Rule(o.optInt("hz", -1), o.optInt("t", -1), o.optBoolean("k"), o.optInt("b", -1), o.optInt("v", -1), o.optInt("r", -1))
        } catch (_: Exception) { Rule() }
    }
}

object Rules {
    private fun sp(c: Context) = c.getSharedPreferences("rules", Context.MODE_PRIVATE)
    fun get(c: Context, pkg: String) = Rule.parse(sp(c).getString(pkg, null))
    fun set(c: Context, pkg: String, r: Rule) = sp(c).edit().apply { if (r.empty) remove(pkg) else putString(pkg, r.json()) }.apply()
    fun all(c: Context): Map<String, Rule> = sp(c).all.mapValues { Rule.parse(it.value as? String) }

    /** Kural yokken dönülecek varsayılanlar. */
    private fun dp(c: Context) = c.getSharedPreferences("defaults", Context.MODE_PRIVATE)
    fun saveDefaults(c: Context) {
        dp(c).edit()
            .putString("hz", c.readSetting(Ns.SYSTEM, "peak_refresh_rate") ?: "")
            .putString("minhz", c.readSetting(Ns.SYSTEM, "min_refresh_rate") ?: "")
            .putString("t", c.readSetting(Ns.SYSTEM, "screen_off_timeout") ?: "30000")
            .putString("r", c.readSetting(Ns.SYSTEM, "accelerometer_rotation") ?: "1")
            .apply()
    }
    fun defaults(c: Context) = dp(c)

    /** Global ayarlar (prefs "a"). */
    fun flag(c: Context, k: String, def: Boolean = false) = c.getSharedPreferences("a", Context.MODE_PRIVATE).getBoolean(k, def)
    fun setFlag(c: Context, k: String, v: Boolean) = c.getSharedPreferences("a", Context.MODE_PRIVATE).edit().putBoolean(k, v).apply()
    fun str(c: Context, k: String, def: String = "") = c.getSharedPreferences("a", Context.MODE_PRIVATE).getString(k, def) ?: def
    fun setStr(c: Context, k: String, v: String) = c.getSharedPreferences("a", Context.MODE_PRIVATE).edit().putString(k, v).apply()
}

const val A11Y = "dev.xumutkx.a/dev.xumutkx.a.AService"

/** Root ile erişilebilirlik servisini açar (kullanıcı ayarlara gitmeden). */
val ENABLE_A11Y = "cur=\$(settings get secure enabled_accessibility_services); " +
    "case \"\$cur\" in *$A11Y*) ;; null|'') settings put secure enabled_accessibility_services $A11Y ;; " +
    "*) settings put secure enabled_accessibility_services \"\$cur:$A11Y\" ;; esac; settings put secure accessibility_enabled 1"
