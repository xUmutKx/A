package dev.xumutkx.a.hook

import android.os.Handler
import android.os.Looper
import android.provider.Settings
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import dev.xumutkx.a.SettingsHome
import java.util.Collections
import java.util.WeakHashMap

/**
 * Ayarlar ana sayfasındaki (TopLevelSettings) girişleri gizler ve bütün girişlerin listesini A için Settings.Global'e yazar.
 * isVisible yerine setVisible kullanılır: kısa metot derleyicide satır içine alınmış olabilir, hook'u çalışmaz.
 */
object SettingsHomeHook {
    private fun <T> weak(): MutableSet<T> = Collections.newSetFromMap(WeakHashMap())
    private val screens = weak<Any>()
    private val ours = weak<Any>() // Ayarlar'ın gösterip bizim gizlediklerimiz
    private var mine = false // setVisible'ı biz mi çağırdık (hepsi ana iş parçacığında)
    private var hide: Set<String>? = null
    private var last = ""

    private fun call(o: Any, m: String, vararg a: Any?): Any? = XposedHelpers.callMethod(o, m, *a)
    private fun title(p: Any) = call(p, "getTitle")?.toString().orEmpty().replace(Regex("\\s+"), " ").trim()
    private fun id(p: Any): String = (call(p, "getKey") as? String)?.replace(Regex("\\s"), "")?.takeIf { it.isNotEmpty() } ?: title(p).let { if (it.isEmpty()) "" else "t:$it" }
    private fun shown(p: Any) = call(p, "isVisible") == true

    private fun unwanted(p: Any): Boolean { val k = id(p); return k.isNotEmpty() && (hide?.contains(k) ?: SettingsHome.auto(k, title(p))) }

    private fun home(p: Any): Boolean {
        if (screens.isEmpty()) return false
        var x: Any? = p; var n = 0
        while (x != null && n++ < 8) { if (x in screens) return true; x = call(x, "getParent") }
        return false
    }

    private fun show(p: Any, on: Boolean) { mine = true; try { call(p, "setVisible", on) } finally { mine = false } }

    fun install(cl: ClassLoader, prefs: XSharedPreferences) {
        val pref = XposedHelpers.findClass("androidx.preference.Preference", cl)
        val group = XposedHelpers.findClass("androidx.preference.PreferenceGroup", cl)
        val top = XposedHelpers.findClass("com.android.settings.homepage.TopLevelSettings", cl)
        fun children(g: Any) = (0 until (call(g, "getPreferenceCount") as Int)).map { call(g, "getPreference", it)!! }

        XposedBridge.hookAllMethods(pref, "setVisible", object : XC_MethodHook() {
            override fun beforeHookedMethod(p: MethodHookParam) {
                if (mine || screens.isEmpty()) return
                runCatching {
                    val o = p.thisObject
                    if (p.args[0] == true) { if (home(o) && unwanted(o)) { ours += o; p.args[0] = false } } else ours -= o
                }
            }
        })

        fun clean(g: Any) {
            for (p in children(g)) {
                if (group.isInstance(p)) clean(p)
                if (shown(p) && unwanted(p)) { ours += p; show(p, false) }
            }
        }
        // Gruplar arasındaki boşluk satırı: arasındaki her giriş gizlendiyse art arda iki boşluk kalmasın
        fun gaps(screen: Any) {
            var items = true; var took = false
            for (p in children(screen)) {
                val sep = "InsetCategory" in p.javaClass.simpleName || (group.isInstance(p) && title(p).isEmpty() && children(p).isEmpty())
                if (sep) { if (!shown(p)) continue; if (!items && took) show(p, false) else { items = false; took = false } }
                else if (shown(p) && !(group.isInstance(p) && children(p).none { shown(it) })) items = true
                else if (p in ours || (group.isInstance(p) && children(p).any { it in ours })) took = true
            }
        }
        fun names(g: Any, out: LinkedHashMap<String, String>) {
            for (p in children(g)) {
                if (group.isInstance(p)) names(p, out)
                val k = id(p); val t = title(p)
                if (k.isNotEmpty() && t.isNotEmpty() && (!group.isInstance(p) || children(p).isEmpty()) && (shown(p) || p in ours)) out[k] = t
            }
        }
        fun screenOf(f: Any) = runCatching { call(f, "getPreferenceScreen") }.getOrNull()
        fun sweep(f: Any, tidy: Boolean) {
            runCatching {
                val s = screenOf(f) ?: return
                if (s !in screens) {
                    prefs.reload(); hide = prefs.getString(SettingsHome.PREF, null)?.lines()?.filter { it.isNotBlank() }?.toSet()
                    screens += s
                }
                clean(s)
                if (!tidy) return
                gaps(s)
                val m = LinkedHashMap<String, String>(); names(s, m)
                val text = m.entries.joinToString("\n") { "${it.key}\t${it.value}" }
                val cr = de.robv.android.xposed.XposedHelpers.callMethod(s, "getContext").let { (it as android.content.Context).contentResolver }
                if (m.isNotEmpty() && (text != last || Settings.Global.getString(cr, SettingsHome.LIST) != text)) { Settings.Global.putString(cr, SettingsHome.LIST, text); last = text }
            }.onFailure { XposedBridge.log("A[set_home]: ${it.javaClass.simpleName}: ${it.message}") }
        }

        val main = Handler(Looper.getMainLooper())
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(p: MethodHookParam) { if (p.method.name == "onCreateAdapter" && top.isInstance(p.thisObject)) sweep(p.thisObject, false) }
            override fun afterHookedMethod(p: MethodHookParam) {
                val f = p.thisObject
                if (!top.isInstance(f)) return
                sweep(f, false)
                if (p.method.name == "onResume") for (t in longArrayOf(250, 1200)) main.postDelayed({ sweep(f, true) }, t)
            }
        }
        var c: Class<*>? = top
        while (c != null && c != Any::class.java && c.name != "androidx.fragment.app.Fragment") {
            for (m in c.declaredMethods) if (m.name in STEPS && !java.lang.reflect.Modifier.isAbstract(m.modifiers)) runCatching { XposedBridge.hookMethod(m, cb) }
            c = c.superclass
        }
        // Google gibi başka uygulamalardan gelen girişler sonradan eklenir
        XposedBridge.hookAllMethods(group, "addPreference", object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                if (screens.isEmpty()) return
                runCatching { val x = p.args[0] ?: return; if (home(x) && shown(x) && unwanted(x)) { ours += x; show(x, false) } }
            }
        })
        XposedBridge.log("A[set_home]: aktif")
    }

    private val STEPS = setOf("onCreatePreferences", "onCreateAdapter", "onStart", "onResume")
}
