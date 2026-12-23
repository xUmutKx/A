package dev.xumutkx.a.hook

import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * SystemUI saatin yerini, saniyeyi, operatör adını kendisi çizebiliyor ama yalnızca QuickStar eklentisi bağlıyken.
 * Bu sorular sorulurken "bağlı" denir, hemen sonra eski değer geri konur; ne gösterileceğini yine icon_blacklist belirler.
 */
object QuickStarless {
    private const val MEDIATOR = "com.android.systemui.slimindicator.SlimIndicatorViewMediatorImpl"
    private const val FLAG = "mIsSPluginConnected"

    fun install(cl: ClassLoader) {
        val c = XposedHelpers.findClass(MEDIATOR, cl)
        val open = object : XC_MethodHook() {
            override fun beforeHookedMethod(p: MethodHookParam) {
                val m = XposedHelpers.getObjectField(p.thisObject, "mPluginMediator")
                p.setObjectExtra("was", XposedHelpers.getBooleanField(m, FLAG))
                XposedHelpers.setBooleanField(m, FLAG, true)
            }

            override fun afterHookedMethod(p: MethodHookParam) {
                val was = p.getObjectExtra("was") as? Boolean ?: return
                XposedHelpers.setBooleanField(XposedHelpers.getObjectField(p.thisObject, "mPluginMediator"), FLAG, was)
            }
        }
        listOf(
            "isBlocked", "isHiddenBatteryIcon", "isHiddenLockScreenMum", "isLeftClockPosition", "isMiddleClockPosition",
            "isRightClockPosition", "shouldShowSecondsClock", "showAmPmClock", "showDateClock",
        ).forEach { XposedBridge.hookAllMethods(c, it, open) }
        // Açılışta operatör adı gibi ayarlar da bir kez okunsun
        var first = true
        XposedBridge.hookAllMethods(c, "registerSubscriber", object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                if (!first) return
                first = false
                runCatching {
                    val helper = XposedHelpers.getObjectField(p.thisObject, "mSettingsHelper")
                    XposedHelpers.callMethod(p.thisObject, "postUpdateAll", XposedHelpers.callMethod(helper, "getIconBlacklist"))
                }
            }
        })
    }
}
