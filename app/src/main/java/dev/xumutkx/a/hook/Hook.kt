package dev.xumutkx.a.hook

import android.content.Context
import android.view.View
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * A'nın LSPosed modülü (Xposed API 82). Hook hedefleri One UI 5–8 için.
 * Ayarlar uygulamadaki "LSPosed" ekranından gelir (XSharedPreferences "hooks").
 * Her hook kendi try bloğunda: One UI güncellemesi birini bozarsa diğerleri çalışır.
 */
class Hook : IXposedHookLoadPackage {

    private val prefs by lazy { XSharedPreferences("dev.xumutkx.a", "hooks").apply { makeWorldReadable() } }
    private fun on(k: String): Boolean { prefs.reload(); return prefs.getBoolean(k, false) }
    private fun int(k: String, d: Int): Int { prefs.reload(); return prefs.getString(k, null)?.toIntOrNull() ?: d }

    override fun handleLoadPackage(lp: XC_LoadPackage.LoadPackageParam) {
        when (lp.packageName) {
            "dev.xumutkx.a" -> safe("self") {
                XposedHelpers.findAndHookMethod("dev.xumutkx.a.HookState", lp.classLoader, "active", XC_MethodReplacement.returnConstant(true))
            }
            "android" -> if (lp.processName == "android" || lp.processName == "system") system(lp.classLoader)
            "com.android.systemui" -> systemUi(lp.classLoader)
            "com.android.settings" -> settings(lp.classLoader)
        }
        if (on("rotation_all")) safe("rotation_all") {
            XposedHelpers.findAndHookMethod("com.android.internal.view.RotationPolicy", lp.classLoader, "areAllRotationsAllowed",
                Context::class.java, XC_MethodReplacement.returnConstant(true))
        }
    }

    // ───────── system_server ─────────
    private fun system(cl: ClassLoader) {
        if (on("no_72h_pin")) safe("no_72h_pin") {
            XposedBridge.hookAllMethods(XposedHelpers.findClass("com.android.server.locksettings.LockSettingsStrongAuth", cl),
                "rescheduleStrongAuthTimeoutAlarm", XC_MethodReplacement.DO_NOTHING)
        }
        if (on("keep_open_max")) safe("keep_open_max") {
            XposedHelpers.setStaticIntField(XposedHelpers.findClass("com.android.server.am.DynamicHiddenApp", cl),
                "MAX_NEVERKILLEDAPP_NUM", int("keep_open_num", 10))
        }
        if (on("no_wake_unplug")) safe("no_wake_unplug") {
            XposedBridge.hookAllMethods(XposedHelpers.findClass("com.android.server.power.PowerManagerService", cl), "wakePowerGroupLocked",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(p: MethodHookParam) {
                        if (p.args.any { it == "android.server.power:PLUGGED:false" }) p.result = null
                    }
                })
        }
        if (on("fcm_unlimit")) safe("fcm_unlimit") {
            XposedBridge.hookAllConstructors(XposedHelpers.findClass("com.android.server.alarm.GmsAlarmManager", cl), object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    runCatching { XposedHelpers.setBooleanField(p.thisObject, "isChinaMode", false) }
                    runCatching { XposedHelpers.setBooleanField(p.thisObject, "isHongKongMode", false) }
                }
            })
        }
        if (on("flag_secure")) {
            safe("flag_secure.window") {
                XposedHelpers.findAndHookMethod("com.android.server.wm.WindowState", cl, "isSecureLocked", XC_MethodReplacement.returnConstant(false))
            }
            safe("flag_secure.oneui") {
                val c = XposedHelpers.findClass("com.android.server.wm.WmScreenshotController", cl)
                XposedBridge.hookAllMethods(c, "canBeScreenshotTarget", XC_MethodReplacement.returnConstant(true))
                XposedBridge.hookAllMethods(c, "isScreenshotAllowedByPolicy", XC_MethodReplacement.returnConstant(true))
            }
        }
        if (on("notif_blockable")) safe("notif_blockable") {
            val c = android.app.NotificationChannel::class.java
            XposedBridge.hookAllConstructors(c, object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) = unlockChannel(p.thisObject)
            })
            XposedBridge.hookAllMethods(c, "setBlockable", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { p.args[0] = true }
            })
            listOf("setImportanceLockedByOEM", "setImportanceLockedByCriticalDeviceFunction").forEach { m ->
                runCatching { XposedBridge.hookAllMethods(c, m, object : XC_MethodHook() { override fun beforeHookedMethod(p: MethodHookParam) { p.args[0] = false } }) }
            }
        }
    }

    private fun unlockChannel(o: Any) {
        runCatching { XposedHelpers.setBooleanField(o, "mBlockableSystem", true) }
        runCatching { XposedHelpers.setBooleanField(o, "mImportanceLockedByOEM", false) }
        runCatching { XposedHelpers.setBooleanField(o, "mImportanceLockedDefaultApp", false) }
    }

    // ───────── SystemUI ─────────
    private fun systemUi(cl: ClassLoader) {
        if (on("sui_no_emergency")) safe("sui_no_emergency") {
            XposedHelpers.findAndHookMethod("com.android.keyguard.EmergencyButtonController", cl, "updateEmergencyCallButton", object : XC_MethodReplacement() {
                override fun replaceHookedMethod(p: MethodHookParam): Any? {
                    (XposedHelpers.getObjectField(p.thisObject, "mView") as? View)?.visibility = View.GONE
                    return null
                }
            })
        }
        if (on("sui_no_shot_sound")) safe("sui_no_shot_sound") {
            val c = runCatching { XposedHelpers.findClass("com.android.systemui.screenshot.sep.ScreenshotCaptureSound", cl) }
                .getOrElse { XposedHelpers.findClass("com.android.systemui.screenshot.ScreenshotCaptureSound", cl) }
            XposedBridge.hookAllMethods(c, "play", XC_MethodReplacement.DO_NOTHING)
        }
        if (on("sui_no_grouping")) safe("sui_no_grouping") {
            XposedHelpers.findAndHookMethod("android.service.notification.StatusBarNotification", cl, "isGroup", XC_MethodReplacement.returnConstant(false))
        }
        if (on("sui_expand_notif")) safe("sui_expand_notif") {
            XposedBridge.hookAllMethods(XposedHelpers.findClass("com.android.systemui.statusbar.notification.row.ExpandableNotificationRow", cl),
                "isExpanded", XC_MethodReplacement.returnConstant(true))
        }
        if (on("sui_flashlight_low")) safe("sui_flashlight_low") {
            val tile = XposedHelpers.findClass("com.android.systemui.qs.tiles.FlashlightTile", cl)
            val recv = tile.getDeclaredField("mReceiver").type
            XposedHelpers.findAndHookMethod(recv, "onReceive", Context::class.java, android.content.Intent::class.java, object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) {
                    val i = p.args[1] as android.content.Intent
                    if (i.action == android.content.Intent.ACTION_BATTERY_CHANGED && i.getIntExtra("level", 0) in 1..5)
                        p.args[1] = android.content.Intent(i).putExtra("level", 6)
                }
            })
        }
    }

    // ───────── Ayarlar ─────────
    private fun settings(cl: ClassLoader) {
        if (on("set_peak_refresh")) safe("set_peak_refresh") {
            XposedHelpers.findAndHookMethod("com.android.settings.development.ForcePeakRefreshRatePreferenceController", cl, "isAvailable",
                XC_MethodReplacement.returnConstant(true))
        }
        if (on("set_any_font")) safe("set_any_font") {
            XposedHelpers.findAndHookMethod("com.samsung.android.settings.display.SecDisplayUtils", cl, "isInvalidFont",
                Context::class.java, String::class.java, XC_MethodReplacement.returnConstant(false))
        }
        if (on("set_battery_info")) safe("set_battery_info") {
            XposedHelpers.findAndHookMethod("com.samsung.android.settings.deviceinfo.batteryinfo.BatteryRegulatoryPreferenceController", cl,
                "getAvailabilityStatus", XC_MethodReplacement.returnConstant(0))
        }
        if (on("set_outdoor")) {
            safe("set_outdoor.ctl") {
                XposedHelpers.findAndHookMethod("com.samsung.android.settings.display.controller.SecOutDoorModePreferenceController", cl,
                    "isAvailable", XC_MethodReplacement.returnConstant(true))
            }
            safe("set_outdoor.rune") {
                XposedHelpers.findAndHookMethod("com.samsung.android.settings.Rune", cl, "supportOutdoorMode", Context::class.java,
                    XC_MethodReplacement.returnConstant(true))
            }
        }
        if (on("set_official")) safe("set_official") {
            val c = XposedHelpers.findClass("com.samsung.android.settings.deviceinfo.SecDeviceInfoUtils", cl)
            XposedBridge.hookAllMethods(c, "isPhoneStatusUnlocked", XC_MethodReplacement.returnConstant(false))
            XposedBridge.hookAllMethods(c, "checkRootingCondition", XC_MethodReplacement.returnConstant(false))
        }
    }

    private inline fun safe(name: String, block: () -> Unit) {
        try { block() } catch (t: Throwable) { XposedBridge.log("A[$name]: ${t.javaClass.simpleName}: ${t.message}") }
    }
}
