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
            "com.samsung.android.da.daagent" -> if (on("app_dual_all")) safe("app_dual_all") { dualApp(lp.classLoader) }
            "com.samsung.android.themecenter" -> if (on("app_theme_trial")) safe("app_theme_trial") {
                XposedBridge.hookAllMethods(XposedHelpers.findClass("com.samsung.android.thememanager.period.PeriodManager", lp.classLoader), "setAlarm", XC_MethodReplacement.DO_NOTHING)
                XposedHelpers.findAndHookMethod("com.samsung.android.thememanager.period.ThemeNotiUtils", lp.classLoader, "setTrialExpiredPackage", String::class.java, XC_MethodReplacement.DO_NOTHING)
            }
            "com.samsung.android.app.notes" -> if (on("app_notes_all")) notes(lp.classLoader)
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
        if (on("app_jump_block") && android.os.Build.VERSION.SDK_INT >= 35) safe("app_jump_block") {
            XposedHelpers.setStaticBooleanField(XposedHelpers.findClass("com.samsung.android.rune.CoreRune", cl), "SUPPORT_APP_JUMP_BLOCK", true)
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
        if (on("sui_hide_devctl") || on("sui_hide_smartview")) safe("sui_qs_tiles") {
            XposedHelpers.findAndHookMethod("com.android.systemui.qs.QSTileHost", cl, "createTile", String::class.java, object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) {
                    val spec = p.args[0] as? String ?: return
                    if ((spec == "DeviceControl" && on("sui_hide_devctl")) ||
                        (spec.contains("smartmirroring") && on("sui_hide_smartview"))) p.result = null
                }
            })
        }
        if (on("sui_hide_datausage")) safe("sui_hide_datausage") {
            XposedHelpers.findAndHookMethod("com.android.systemui.qs.bar.DataUsageBar", cl, "isAvailable", XC_MethodReplacement.returnConstant(false))
        }
        if (on("sui_no_hbm_dialog")) safe("sui_no_hbm_dialog") {
            XposedHelpers.findAndHookMethod(android.provider.Settings.System::class.java, "getIntForUser", android.content.ContentResolver::class.java,
                String::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, object : XC_MethodHook() {
                    override fun beforeHookedMethod(p: MethodHookParam) { if (p.args[1] == "shown_max_brightness_dialog") p.result = 1 }
                })
        }
        if (on("sui_dt2s")) safe("sui_dt2s") {
            var last = 0L
            XposedHelpers.findAndHookMethod("com.android.systemui.statusbar.phone.PhoneStatusBarView", cl, "onTouchEvent", android.view.MotionEvent::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(p: MethodHookParam) {
                        val e = p.args[0] as android.view.MotionEvent
                        if (e.action != android.view.MotionEvent.ACTION_DOWN) return
                        val now = System.nanoTime()
                        if (now - last in 40_000_000L..300_000_000L) {
                            last = 0L
                            val pm = (p.thisObject as View).context.getSystemService(android.os.PowerManager::class.java)
                            XposedHelpers.callMethod(pm, "goToSleep", android.os.SystemClock.uptimeMillis())
                            p.result = true
                        } else last = now
                    }
                })
        }
        if (on("sui_hide_lock_sb")) safe("sui_hide_lock_sb") {
            XposedHelpers.findAndHookMethod("com.android.systemui.statusbar.phone.KeyguardStatusBarView", cl, "setVisibility", Int::class.javaPrimitiveType,
                object : XC_MethodHook() { override fun beforeHookedMethod(p: MethodHookParam) { p.args[0] = View.GONE } })
        }
        if (on("sui_carrier")) safe("sui_carrier") {
            val info = XposedHelpers.findClass("com.android.keyguard.CarrierTextManager\$CarrierTextCallbackInfo", cl)
            XposedHelpers.findAndHookMethod("com.android.keyguard.CarrierTextManager", cl, "postToCallback", info, object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) {
                    prefs.reload(); val name = prefs.getString("carrier_name", "") ?: ""
                    val o = p.args[0] ?: return
                    runCatching { XposedHelpers.setObjectField(o, "carrierText", name) }
                    runCatching { XposedHelpers.setObjectField(o, "carrierTextShort", name) }
                }
            })
        }
        if (on("sui_aod_no_sb") && android.os.Build.VERSION.SDK_INT >= 35) safe("sui_aod_no_sb") {
            XposedHelpers.findAndHookMethod("com.android.systemui.battery.BatteryMeterViewController", cl, "onViewAttached", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    val v = XposedHelpers.getObjectField(p.thisObject, "mView") as? View ?: return
                    if (v.tag == "PluginFaceWidgetManager") ((v.parent?.parent) as? View)?.visibility = View.GONE
                }
            })
        }
        if (on("sui_aod_bright")) safe("sui_aod_bright") {
            XposedHelpers.findAndHookMethod("com.android.systemui.doze.AODScreenBrightness", cl, "updateDozeBrightness",
                Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, object : XC_MethodHook() {
                    override fun beforeHookedMethod(p: MethodHookParam) {
                        val ctx = android.app.AndroidAppHelper.currentApplication() ?: return
                        val cur = android.provider.Settings.System.getInt(ctx.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, -1)
                        if (cur < 0) return
                        val min = runCatching { XposedHelpers.getIntField(p.thisObject, "brightnessMin") }.getOrDefault(1)
                        val max = runCatching { XposedHelpers.getIntField(p.thisObject, "brightnessMax") }.getOrDefault(255)
                        p.args[2] = cur.coerceIn(min, max)
                    }
                })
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
        if (on("set_wifi_speed")) safe("set_wifi_speed") {
            val vh = XposedHelpers.findClass("androidx.recyclerview.widget.RecyclerView\$ViewHolder", cl)
            XposedHelpers.findAndHookMethod("com.samsung.android.settings.wifi.ConnectedListAdapter", cl, "onBindViewHolder", vh, Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(p: MethodHookParam) {
                        runCatching {
                            val entries = XposedHelpers.getObjectField(p.thisObject, "mWifiEntries") as List<*>
                            val wi = XposedHelpers.getObjectField(entries[p.args[1] as Int], "mWifiInfo") as android.net.wifi.WifiInfo
                            (XposedHelpers.getObjectField(p.args[0], "mSummary") as android.widget.TextView).append("  ↑${wi.txLinkSpeedMbps} ↓${wi.rxLinkSpeedMbps} Mbps")
                        }
                    }
                })
        }
        if (on("set_official")) safe("set_official") {
            val c = XposedHelpers.findClass("com.samsung.android.settings.deviceinfo.SecDeviceInfoUtils", cl)
            XposedBridge.hookAllMethods(c, "isPhoneStatusUnlocked", XC_MethodReplacement.returnConstant(false))
            XposedBridge.hookAllMethods(c, "checkRootingCondition", XC_MethodReplacement.returnConstant(false))
        }
    }

    private fun dualApp(cl: ClassLoader) {
        val ctx = android.app.AndroidAppHelper.currentApplication()
        val cls = runCatching { XposedHelpers.findClass("com.samsung.android.da.daagent.fwwrapper.PmWrapper", cl) }
            .getOrElse { XposedHelpers.findClass("com.samsung.android.da.daagent.activity.DualAppActivity", cl) }
        XposedBridge.hookAllMethods(cls, "getPossibleDualAppPackages", object : XC_MethodHook() {
            override fun beforeHookedMethod(p: MethodHookParam) {
                val pm = (ctx ?: android.app.AndroidAppHelper.currentApplication())?.packageManager ?: return
                p.result = pm.getInstalledApplications(0).filter { it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0 }
                    .sortedBy { it.loadLabel(pm).toString().lowercase() }.map { it.packageName }
            }
        })
    }

    private fun notes(cl: ClassLoader) {
        fun t(c: String, m: String) = runCatching { XposedHelpers.findAndHookMethod(c, cl, m, XC_MethodReplacement.returnConstant(true)) }
        listOf("isS25Devices", "canUseAiSuggestion", "isAiDrawingT2IEnabled", "isCreateImageEnabled", "isEnabledScanText")
            .forEach { t("com.samsung.android.support.senl.nt.composer.main.base.util.FeatureInfo", it) }
        listOf("isSupportAiFunction", "isSupportSketchToImageFunction", "isSupportNeuralTranslationFunction", "isSupportSTTFunction",
            "isSupportTextToImageFunction", "isSupportImageTranslationFunction", "isSupportSTTSummaryGroupBySubject", "isSupportDrawingAssistFunction",
            "isSupportSTTAutoDetectLanguage", "isSupportedDeviceMode").forEach { t("com.samsung.android.support.senl.nt.base.common.ai.common.Features", it) }
        t("com.samsung.android.support.senl.nt.model.utils.FeatureUtils", "isMathHelperSupported")
    }

    private inline fun safe(name: String, block: () -> Unit) {
        try { block() } catch (t: Throwable) { XposedBridge.log("A[$name]: ${t.javaClass.simpleName}: ${t.message}") }
    }
}
