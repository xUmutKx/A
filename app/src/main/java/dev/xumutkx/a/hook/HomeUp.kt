package dev.xumutkx.a.hook

import android.graphics.Point
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * Home Up'ın yerine geçer: One UI Home bu ayarları HomeUpDataSourceImpl'den okur.
 * Yalnızca A'da seçilen alanlar değiştirilir; gerisine dokunulmaz.
 */
object HomeUp {
    private const val IMPL = "com.honeyspace.ui.common.preference.HomeUpDataSourceImpl"
    private const val DATA = "com.honeyspace.sdk.source.HomeUpDataSource"

    fun install(cl: ClassLoader, prefs: XSharedPreferences) {
        prefs.reload()
        fun grid(k: String): Point? = prefs.getString(k, null)?.split('x')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }?.let { Point(it[0], it[1]) }
        fun on(k: String) = prefs.getBoolean(k, false)
        var used = false
        fun over(getter: String, type: String, vararg args: Any) {
            try {
                val data = XposedHelpers.newInstance(XposedHelpers.findClass("$DATA\$$type", cl), *args)
                val flow = runCatching { XposedHelpers.callStaticMethod(XposedHelpers.findClass("kotlinx.coroutines.flow.StateFlowKt", cl), "MutableStateFlow", data) }.getOrNull()
                if (flow != null) XposedHelpers.findAndHookMethod(IMPL, cl, getter, XC_MethodReplacement.returnConstant(flow))
                else {
                    // kotlinx karıştırılmışsa: Samsung'un döndürdüğü akışın sınıfından, içinde bizim değerimiz olan bir kopya kur
                    var mine: Any? = null
                    XposedHelpers.findAndHookMethod(IMPL, cl, getter, object : XC_MethodHook() {
                        override fun afterHookedMethod(p: MethodHookParam) {
                            val r = p.result ?: return
                            mine?.let { p.result = it; return }
                            val k = r.javaClass.declaredConstructors.firstOrNull { it.parameterTypes.size == 1 && it.parameterTypes[0] == Any::class.java } ?: return
                            k.isAccessible = true
                            mine = runCatching { k.newInstance(data) }.getOrNull()
                            mine?.let { p.result = it }
                        }
                    })
                }
                used = true
            } catch (t: Throwable) {
                XposedBridge.log("A[homeup $type]: $t")
            }
        }
        grid("hu_home")?.let { over("getWorkspaceGrid", "WorkspaceGrid", it) }
        grid("hu_apps")?.let { over("getApplistGrid", "ApplistGrid", it) }
        if (on("hu_dots")) over("getHideHomePageIndicatorData", "HideHomePageIndicatorData", true)
        if (on("hu_folder4")) over("getFolderIconGrid", "FolderIconGrid", 4)
        if (on("hu_bigfolder")) over("getLargeFolder", "LargeFolderData", true, 2, 3, 1, false, false)
        if (listOf("hu_rec_center", "hu_rec_label", "hu_rec_search", "hu_rec_mini").any { on(it) }) {
            // etkin, düzen 5 (varsayılan), mini, ortala, ad, döngü, arama, dex
            over("getTaskChanger", "TaskChangerData", true, 5, on("hu_rec_mini"), on("hu_rec_center"), on("hu_rec_label"), false, on("hu_rec_search"), false)
        }
        prefs.getString("hu_anim", null)?.takeIf { it.startsWith("{") && on("hu_anim_on") }?.let { json ->
            try {
                val tuning = XposedHelpers.newInstance(XposedHelpers.findClass("$DATA\$AppOpenAnimationTuningData", cl), json)
                over("getAppOpenSettings", "AppOpenSettingsData", true, tuning)
            } catch (t: Throwable) {
                XposedBridge.log("A[homeup anim]: $t")
            }
        }
        if (on("hu_loop")) over("getHomePageLooping", "HomePageLoopingData", true)
        if (on("hu_apploop")) over("getAppsPageLooping", "AppsPageLoopingData", true)
        if (on("hu_noblur")) over("getBackgroundBlur", "BackgroundBlurData", true, 0f, true)
        if (used) over("getEnabled", "HomeUpFeature", true, true)
    }
}
