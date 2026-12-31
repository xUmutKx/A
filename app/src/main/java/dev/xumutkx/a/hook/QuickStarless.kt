package dev.xumutkx.a.hook

import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * SystemUI saatin yerini ve saniyeyi kendisi çizebiliyor ama yalnızca QuickStar bağlıyken.
 * Yalnızca bu evet/hayır soruları icon_blacklist'e göre yanıtlanır; eklentiye ya da başka duruma dokunulmaz.
 */
object QuickStarless {
    private const val MEDIATOR = "com.android.systemui.slimindicator.SlimIndicatorViewMediatorImpl"

    fun install(cl: ClassLoader) {
        val c = XposedHelpers.findClass(MEDIATOR, cl)
        fun answer(method: String, value: (String) -> Boolean) = XposedBridge.hookAllMethods(c, method, object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                // Önce SystemUI'ın kendi yardımcısı; alan adı değişmişse doğrudan sistem ayarı
                val list = runCatching { XposedHelpers.callMethod(XposedHelpers.getObjectField(p.thisObject, "mSettingsHelper"), "getIconBlacklist") as? String }.getOrNull()
                    ?: runCatching { android.provider.Settings.Secure.getString(android.app.AndroidAppHelper.currentApplication().contentResolver, "icon_blacklist") }.getOrNull()
                    ?: return
                runCatching { p.result = value(list) }
            }
        }).also { if (it.isEmpty()) XposedBridge.log("A[qs_less]: $method bulunamadı") }
        answer("isLeftClockPosition") { "right_clock_position" !in it && "middle_clock_position" !in it }
        answer("isMiddleClockPosition") { "middle_clock_position" in it }
        answer("isRightClockPosition") { "right_clock_position" in it }
        answer("shouldShowSecondsClock") { "slimindicator_show_seconds" in it }
    }
}
