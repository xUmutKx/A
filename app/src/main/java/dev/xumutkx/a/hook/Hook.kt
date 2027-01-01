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
class Hook : IXposedHookLoadPackage, de.robv.android.xposed.IXposedHookZygoteInit {
    override fun initZygote(p: de.robv.android.xposed.IXposedHookZygoteInit.StartupParam) { DexHooks.modulePath = p.modulePath }


    private val prefs by lazy { XSharedPreferences("dev.xumutkx.a", "hooks").apply { makeWorldReadable() } }
    private fun on(k: String): Boolean { prefs.reload(); return prefs.getBoolean(k, false) }
    private fun int(k: String, d: Int): Int { prefs.reload(); return prefs.getString(k, null)?.toIntOrNull() ?: d }

    override fun handleLoadPackage(lp: XC_LoadPackage.LoadPackageParam) {
        // Kendini test et ekranı bu satırlardan A'nın hangi uygulamalara yüklendiğini gösterir
        if (lp.isFirstApplication && lp.packageName in LOGGED) XposedBridge.log("A[load]: ${lp.packageName} ${lp.processName}")
        when (lp.packageName) {
            "dev.xumutkx.a" -> safe("self") {
                XposedHelpers.findAndHookMethod("dev.xumutkx.a.HookState", lp.classLoader, "active", XC_MethodReplacement.returnConstant(true))
            }
            "android" -> if (lp.processName == "android" || lp.processName == "system") system(lp.classLoader)
            "com.android.systemui" -> if (lp.processName != "com.android.systemui" ||
                CrashGuard.allow(lp.appInfo.deviceProtectedDataDir, DexHooks.modulePath.toString())) systemUi(lp.classLoader)
            "com.android.settings" -> settings(lp.classLoader)
            "com.samsung.android.da.daagent" -> if (on("app_dual_all")) safe("app_dual_all") { dualApp(lp.classLoader) }
            "com.samsung.android.themecenter" -> if (on("app_theme_trial")) safe("app_theme_trial") {
                XposedBridge.hookAllMethods(XposedHelpers.findClass("com.samsung.android.thememanager.period.PeriodManager", lp.classLoader), "setAlarm", XC_MethodReplacement.DO_NOTHING)
                XposedHelpers.findAndHookMethod("com.samsung.android.thememanager.period.ThemeNotiUtils", lp.classLoader, "setTrialExpiredPackage", String::class.java, XC_MethodReplacement.DO_NOTHING)
            }
            "com.samsung.android.app.notes" -> if (on("app_notes_all")) notes(lp.classLoader)
            "com.samsung.android.messaging" -> messaging(lp.classLoader)
            "com.sec.android.app.myfiles" -> if (on("app_myfiles_update")) safe("app_myfiles_update") { myFiles() }
            "com.android.nfc" -> if (on("app_nfc_filter")) safe("app_nfc_filter") { nfc(lp.classLoader) }
            "com.sec.android.daemonapp" -> if (on("app_weather_cn")) safe("app_weather_cn") { weather(lp.classLoader) }
            "com.samsung.android.calendar" -> if (on("app_calendar_holiday")) safe("app_calendar_holiday") { cscString(lp.classLoader, { it == "CscFeature_Calendar_EnableLocalHolidayDisplay" }) { "CHINA" } }
            "com.samsung.android.mdecservice" -> if (on("app_mdec_cn")) safe("app_mdec_cn") {
                XposedHelpers.findAndHookMethod("com.samsung.android.mdeccommon.utils.SimUtils", lp.classLoader, "isChinaSIMActive", Context::class.java, XC_MethodReplacement.returnConstant(false))
            }
            "com.samsung.android.app.sketchbook" -> if (on("app_sketch_wm")) sketchbook(lp.classLoader)
            "com.samsung.android.service.airviewdictionary" -> if (on("app_spen_google")) spenTranslate(lp.classLoader)
            "com.sec.android.gallery3d" -> if (on("app_gallery_all")) gallery(lp.classLoader)
            "com.sec.android.app.sbrowser" -> browser(lp.classLoader)
            "com.samsung.android.app.watchmanager" -> watchManager(lp.classLoader)
            "com.sec.android.app.launcher" -> launcher(lp.classLoader)
            "com.samsung.android.dialer", "com.samsung.android.incallui", "com.samsung.android.app.telephonyui" -> {
                XposedBridge.log("A[load]: ${lp.packageName} call_rec=${on("call_rec")}")
                if (on("call_rec")) safe("call_rec") {
                    cscString(lp.classLoader, { it.endsWith("VoiceCall_ConfigRecording") }) { if (on("call_rec_menu")) "RecordingAllowedByMenu" else "RecordingAllowed" }
                    XposedBridge.log("A[call_rec]: aktif ${lp.packageName}")
                }
                if (lp.packageName == "com.samsung.android.dialer") {
                    if (on("call_cn_style")) safe("call_cn_style") {
                        XposedHelpers.findAndHookMethod("com.samsung.android.dialtacts.util.CscFeatureUtil", lp.classLoader, "isOpStyleCHNImpl", XC_MethodReplacement.returnConstant(true))
                    }
                    safe("dex") { DexHooks.apply(lp.packageName, lp.classLoader) { on(it) } }
                }
            }
            "com.samsung.android.bixby.agent", "com.samsung.android.bixby.wakeup" -> {
                if (on("bixby_offline") && lp.packageName.endsWith("agent")) safe("bixby_offline") {
                    XposedHelpers.findAndHookMethod("android.app.SharedPreferencesImpl", lp.classLoader, "getString", String::class.java, String::class.java, object : XC_MethodHook() {
                        override fun afterHookedMethod(p: MethodHookParam) {
                            if (p.args[0] != "pref_key_on_device_config_cache") return
                            val model = android.os.Build.MODEL.ifBlank { return }
                            val old = (p.result ?: p.args[1]) as? String ?: ""
                            if (model !in old.split(',')) p.result = if (old.isBlank()) model else "$old,$model"
                        }
                    })
                }
                safe("dex") { DexHooks.apply(lp.packageName, lp.classLoader) { on(it) } }
            }
            "com.samsung.android.video", "com.sec.android.app.samsungapps" -> safe("dex") { DexHooks.apply(lp.packageName, lp.classLoader) { on(it) } }
            "com.sec.android.app.camera", "com.samsung.android.shealthmonitor", "com.sec.android.app.shealth",
            "com.sec.android.mimage.photoretouching", "com.samsung.android.sm_cn" -> safe("dex") { DexHooks.apply(lp.packageName, lp.classLoader) { on(it) } }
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
        safe("icon_over") { IconHooks.install(cl, prefs) }
        safe("qs_less") { QuickStarless.install(cl, prefs) }
        systemUi2(cl)
        safe("lock_hide") { LockHide.install({ on(it) }, { k, def -> int(k, def) }) }
        ExtraHooks.systemUi(cl, prefs)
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
        safe("icon_over") { IconHooks.install(cl, prefs) }
        safe("set_home") { SettingsHomeHook.install(cl, prefs) }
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

    // ───────── SystemUI 2: durum çubuğu, saat, pil, AOD, QS ─────────
    private fun systemUi2(cl: ClassLoader) {
        val sui = "com.android.systemui"
        fun cls(n: String) = XposedHelpers.findClass(n, cl)
        fun fstr(k: String, d: String): String { prefs.reload(); return prefs.getString(k, d) ?: d }

        if (on("sui_sb_top")) safe("sui_sb_top") {
            XposedBridge.hookAllMethods(cls("$sui.statusbar.phone.IndicatorBasicGardener"), "updateGarden", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    val v = p.thisObject.let { XposedHelpers.getObjectField(it, "gardenName") }
                    val res = android.app.AndroidAppHelper.currentApplication()?.resources ?: return
                    if (res.configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT && v == "PhoneStatusBarViewController")
                        (XposedHelpers.callMethod(p.thisObject, "getCameraTopMarginContainerMarginLayoutParams") as? android.view.ViewGroup.MarginLayoutParams)?.topMargin = 0
                }
            })
        }
        if (on("sui_sb_pad")) safe("sui_sb_pad") {
            for (n in listOf("IndicatorGardenAlgorithmCenterCutout", "IndicatorGardenAlgorithmNoCutout", "IndicatorGardenAlgorithmSidelingCenterCutout")) runCatching {
                val c = cls("$sui.statusbar.phone.$n")
                for ((m, k) in listOf("calculateLeftPadding" to "sb_pad_l", "calculateRightPadding" to "sb_pad_r")) runCatching {
                    XposedBridge.hookAllMethods(c, m, object : XC_MethodHook() {
                        override fun beforeHookedMethod(p: MethodHookParam) {
                            val dp = int(k, 10)
                            val density = runCatching { XposedHelpers.getObjectField(XposedHelpers.getObjectField(p.thisObject, "inputProperties"), "density") as Float }.getOrDefault(1f)
                            p.result = Math.round(dp * density)
                        }
                    })
                }
            }
        }
        if (on("sui_batt_scale")) safe("sui_batt_scale") {
            val c = cls("$sui.battery.BatteryMeterView")
            XposedBridge.hookAllMethods(c, "scaleBatteryMeterViewsLegacy", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) = runCatching {
                    val iv = XposedHelpers.getObjectField(p.thisObject, "mBatteryIconView") as android.widget.ImageView
                    iv.scaleType = android.widget.ImageView.ScaleType.FIT_XY
                    val lp = iv.layoutParams
                    lp.width = (lp.width * int("batt_sx", 100) / 100f).toInt(); lp.height = (lp.height * int("batt_sy", 100) / 100f).toInt()
                    iv.layoutParams = lp
                }.let { }
            })
        }
        if (on("sui_batt_nosign")) safe("sui_batt_nosign") {
            // Application yükleme anında henüz yok: kimliği ilk çağrıda kaynak adından tanı
            val hit = android.util.SparseBooleanArray()
            XposedBridge.hookAllMethods(android.content.res.Resources::class.java, "getString", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    val id = p.args[0] as? Int ?: return
                    val match = synchronized(hit) {
                        if (hit.indexOfKey(id) < 0) hit.put(id, runCatching { (p.thisObject as android.content.res.Resources).getResourceEntryName(id).contains("battery_meter_format") }.getOrDefault(false))
                        hit.get(id)
                    }
                    if (match) p.result = ((p.args.getOrNull(1) as? Array<*>)?.firstOrNull())?.toString() ?: "%d"
                }
            })
        }
        if (on("sui_clock_sec")) safe("sui_clock_sec") {
            runCatching {
                XposedBridge.hookAllMethods(cls("$sui.statusbar.policy.QSClockQuickStarHelper"), "updateSecondsClockHandler", object : XC_MethodHook() {
                    override fun afterHookedMethod(p: MethodHookParam) = runCatching {
                        if (XposedHelpers.getObjectField(p.thisObject, "mSecondsHandler") == null) {
                            val h = android.os.Handler(android.os.Looper.myLooper()!!)
                            XposedHelpers.setObjectField(p.thisObject, "mSecondsHandler", h)
                            h.post(XposedHelpers.getObjectField(p.thisObject, "mSecondTick") as Runnable)
                        }
                    }.let { }
                })
            }
            runCatching {
                XposedBridge.hookAllMethods(cls("$sui.statusbar.policy.QSClockBellTower"), "<init>", object : XC_MethodHook() {
                    override fun afterHookedMethod(p: MethodHookParam) = runCatching {
                        val h = XposedHelpers.getObjectField(p.thisObject, "mHandler") as android.os.Handler
                        val u = XposedHelpers.getObjectField(p.thisObject, "mUpdateNotifyNewClockTime") as Runnable
                        h.post(object : Runnable { override fun run() { u.run(); h.postAtTime(this, android.os.SystemClock.uptimeMillis() + 1000 - System.currentTimeMillis() % 1000) } })
                    }.let { }
                })
            }
            runCatching {
                XposedBridge.hookAllMethods(cls("$sui.statusbar.policy.QSClockIndicatorViewController"), "onViewAttached", object : XC_MethodHook() {
                    override fun afterHookedMethod(p: MethodHookParam) { (XposedHelpers.getObjectField(p.thisObject, "view") as? android.widget.TextView)?.fontFeatureSettings = "tnum" }
                })
            }
        }
        if (on("sui_clock_scale")) safe("sui_clock_scale") {
            XposedBridge.hookAllMethods(cls("$sui.statusbar.policy.QSClockIndicatorViewController"), "onDensityOrFontScaleChanged", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) = runCatching {
                    val v = XposedHelpers.getObjectField(p.thisObject, "view") as android.widget.TextView
                    val sc = int("clock_scale", 100) / 100f
                    v.post { v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, v.textSize * sc) }
                }.let { }
            })
        }
        if (on("sui_clock_fmt")) safe("sui_clock_fmt") {
            XposedBridge.hookAllMethods(cls("$sui.statusbar.policy.QSClockIndicatorView"), "notifyTimeChanged", object : XC_MethodReplacement() {
                override fun replaceHookedMethod(p: MethodHookParam): Any? {
                    val t = runCatching { java.text.SimpleDateFormat(fstr("clock_fmt", "HH:mm"), java.util.Locale.getDefault()).format(java.util.Date()) }.getOrDefault("--")
                    (p.thisObject as android.widget.TextView).apply { text = t; contentDescription = t }
                    return null
                }
            })
        }
        if (on("sui_hide_secfolder")) safe("sui_hide_secfolder") {
            XposedBridge.hookAllMethods(cls("$sui.statusbar.phone.ui.StatusBarIconControllerImpl"), "setIcon", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { if (p.args.firstOrNull() == "secure_folder") p.result = null }
            })
        }
        if (on("sui_bt_icon")) safe("sui_bt_icon") {
            XposedBridge.hookAllMethods(cls("$sui.statusbar.phone.ui.StatusBarIconControllerImpl"), "hideBySimplification", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { val s = p.args.getOrNull(1); if (s == "bluetooth" || s == "bluetooth_connected") p.result = false }
            })
        }
        if (on("sui_batt_nobolt")) safe("sui_batt_nobolt") { hideBatteryMarks(cl) }
        if (on("sui_batt_text")) safe("sui_batt_text") {
            val c = cls("$sui.battery.BatteryMeterView")
            val vid = View.generateViewId()
            val noSign = on("sui_batt_text_nosign")
            XposedBridge.hookAllMethods(c, "scaleBatteryMeterViewsLegacy", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) = runCatching {
                    val g = p.thisObject as android.view.ViewGroup
                    var t = g.findViewById<android.widget.TextView>(vid)
                    if (t == null) { t = android.widget.TextView(g.context).apply { id = vid; gravity = android.view.Gravity.CENTER }; g.addView(t) }
                    val lvl = XposedHelpers.getIntField(g, "mLevel")
                    val chg = runCatching { XposedHelpers.callMethod(g, "isCharging") as Boolean }.getOrDefault(false)
                    t!!.text = (if (noSign) "$lvl" else "$lvl%") + (if (chg && !on("sui_batt_nobolt")) "\u26A1\uFE0E" else "")
                    t.setTextColor(XposedHelpers.getIntField(g, "mTextColor"))
                }.let { }
            })
            XposedBridge.hookAllMethods(c, "updateColors", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) = runCatching {
                    (p.thisObject as android.view.ViewGroup).findViewById<android.widget.TextView>(vid)?.setTextColor(XposedHelpers.getIntField(p.thisObject, "mTextColor"))
                }.let { }
            })
        }
        if (on("sui_notif_max")) safe("sui_notif_max") {
            val c = cls("$sui.statusbar.phone.NotificationIconContainer")
            // One UI "3"ü hesabın içine gömüyor; küçük yöntem satır içine alındığı için kanca atlanmasın
            listOf("calculateIconXTranslations", "onMeasure").forEach { n ->
                c.declaredMethods.filter { it.name == n }.forEach { m ->
                    runCatching { XposedHelpers.callStaticMethod(XposedBridge::class.java, "deoptimizeMethod", m) }
                        .onFailure { XposedBridge.log("A[notif_max] deoptimize: $it") }
                }
            }
            runCatching {
                XposedBridge.hookAllConstructors(cls("$sui.statusbar.notification.icon.ui.viewmodel.NotificationIconContainerStatusBarViewModel"), object : XC_MethodHook() {
                    override fun afterHookedMethod(p: MethodHookParam) { runCatching { XposedHelpers.setIntField(p.thisObject, "maxIcons", int("notif_max", 20)) } }
                })
            }
            val over = XposedBridge.hookAllMethods(c, "shouldForceOverflow", object : XC_MethodHook() {
                // sınır her imzada son Int parametresi
                override fun beforeHookedMethod(p: MethodHookParam) { val i = p.args.lastIndex; if (p.args[i] is Int) p.args[i] = int("notif_max", 20) }
            }).size
            XposedBridge.hookAllMethods(c, "initResources", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) { runCatching { XposedHelpers.setIntField(p.thisObject, "mMaxStaticIcons", Int.MAX_VALUE) } }
            })
            // One UI'ın kendi "3 simge" sınırı: hesaplamadan hemen önce tüm Max*Icons alanlarını yaz
            val maxFields = c.declaredFields.filter { it.type == Int::class.javaPrimitiveType && Regex("max\\w*icons", RegexOption.IGNORE_CASE).containsMatchIn(it.name) }
            maxFields.forEach { it.isAccessible = true }
            for (n in listOf("calculateIconXTranslations", "onMeasure")) XposedBridge.hookAllMethods(c, n, object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { val v = int("notif_max", 20); maxFields.forEach { runCatching { it.setInt(p.thisObject, v) } } }
            })
            XposedBridge.log("A[notif]: alanlar=${maxFields.joinToString { it.name }}")
            // yeni One UI: simge sayısı konteynerden önce view model'de de kısılıyor
            val vm = runCatching {
                XposedBridge.hookAllConstructors(cls("$sui.statusbar.notification.icon.ui.viewmodel.NotificationIconContainerStatusBarViewModel"),
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(p: MethodHookParam) { runCatching { XposedHelpers.setIntField(p.thisObject, "maxIcons", Int.MAX_VALUE) } }
                    }).size
            }.getOrDefault(0)
            XposedBridge.log("A-hook sui_notif_max=${int("notif_max", 20)} overflow=$over viewmodel=$vm")
        }
        if (on("sui_notif_color")) onApp("sui_notif_color") { app ->
            val cid = app.resources.getIdentifier("notificationIcons", "id", sui)
            val sid = app.resources.getIdentifier("status_bar_icon_size", "dimen", sui)
            if (cid != 0 && sid != 0) XposedBridge.hookAllMethods(cls("$sui.statusbar.StatusBarIconView"), "getIcon", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) = runCatching {
                    val v = p.thisObject as android.widget.ImageView
                    if ((v.parent as? View)?.id != cid) return@runCatching
                    val n = XposedHelpers.getObjectField(v, "mNotification") as android.service.notification.StatusBarNotification
                    val ctx = XposedHelpers.callMethod(n, "getPackageContext", v.context) as Context
                    val ai = ctx.applicationInfo
                    if (ai.packageName != n.packageName || ai.icon == 0) return@runCatching
                    val d = ctx.packageManager.getDrawable(ai.packageName, ai.icon, ai) ?: return@runCatching
                    val sz = v.resources.getDimensionPixelSize(sid)
                    p.result = object : android.graphics.drawable.DrawableWrapper(d) {
                        override fun getIntrinsicWidth() = sz
                        override fun getIntrinsicHeight() = sz
                        override fun setColorFilter(f: android.graphics.ColorFilter?) {}
                        override fun setTintList(t: android.content.res.ColorStateList?) {}
                        override fun setTintBlendMode(b: android.graphics.BlendMode?) {}
                    }
                }.let { }
            })
        }
        if (on("sui_qs_5g")) safe("sui_qs_5g") {
            XposedBridge.hookAllMethods(cls("com.samsung.android.feature.SemCscFeature"), "getString", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    if (p.args.firstOrNull() == "CscFeature_SystemUI_ConfigDefQuickSettingItem") {
                        val q = p.result as? String ?: ""; if (!q.contains("TurnOn5g")) p.result = "$q,TurnOn5g"
                    }
                }
            })
            XposedHelpers.findAndHookMethod("$sui.qs.QSTileHost", cl, "isAvailableCustomTile", String::class.java, object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { if (p.args[0] == "TurnOn5g") p.result = true }
            })
        }
        if (on("sui_qs_chunk")) safe("sui_qs_chunk") {
            val c = cls("$sui.qs.bar.TileChunkLayoutBar")
            XposedBridge.hookAllMethods(c, "setContainerHeight", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { runCatching { p.args[0] = XposedHelpers.getIntField(p.thisObject, "mContainerExpandedHeight") } }
            })
            XposedBridge.hookAllMethods(c, "inflateViews", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) { (XposedHelpers.getObjectField(p.thisObject, "mScrollIndicatorClickContainer") as? View)?.visibility = View.GONE }
            })
        }
        if (on("sui_qs_eraser")) safe("sui_qs_eraser") {
            val c = cls("$sui.samsung.quicksetting.ui.banner.TopBannerViewModel\$1\$2")
            XposedBridge.hookAllMethods(c, "invokeSuspend", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) = runCatching {
                    val l = XposedHelpers.getObjectField(p.thisObject, "L\$0") as? List<*> ?: return@runCatching
                    val f = l.filterNot { it != null && it.javaClass.name == "$sui.samsung.quicksetting.ui.banner.AudioEraser" }
                    if (f.size != l.size) XposedHelpers.setObjectField(p.thisObject, "L\$0", f)
                }.let { }
            })
        }
        if (on("sui_aod_wall")) safe("sui_aod_wall") {
            val hidden = HashMap<View, Float>()
            val scrim = cls("$sui.scrim.ScrimView"); val reveal = cls("$sui.statusbar.LightRevealScrim")
            XposedBridge.hookAllMethods(cls("$sui.doze.PluginAODManager"), "setIsDozing", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { hidden.forEach { (v, a) -> v.transitionAlpha = a }; hidden.clear() }
                override fun afterHookedMethod(p: MethodHookParam) = runCatching {
                    if (p.args[0] == true) {
                        val host = XposedHelpers.callMethod(XposedHelpers.getObjectField(p.thisObject, "mDozeServiceHostLazy"), "get")
                        val panel = XposedHelpers.callMethod(host, "getNotificationPanelView") as android.view.ViewGroup
                        for (i in 0 until panel.childCount) { val ch = panel.getChildAt(i); if (!scrim.isInstance(ch) && !reveal.isInstance(ch)) { hidden[ch] = ch.transitionAlpha; ch.transitionAlpha = 0f } }
                    }
                }.let { }
            })
        }
        if (on("sui_aod_charge")) safe("sui_aod_charge") {
            val done = HashSet<Class<*>>()
            XposedBridge.hookAllMethods(cls("$sui.doze.PluginAODManager"), "setAODPlugin", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) = runCatching {
                    val vc = p.args[0]?.javaClass?.classLoader?.loadClass("com.samsung.android.uniform.widget.charginginfo.ChargingInfoView") ?: return@runCatching
                    if (done.add(vc)) XposedBridge.hookAllMethods(vc, "onFinishInflate", object : XC_MethodHook() {
                        override fun afterHookedMethod(q: MethodHookParam) { (q.thisObject as View).visibility = View.GONE }
                    })
                }.let { }
            })
        }
        if (on("sui_aod_lunar")) safe("sui_aod_lunar") {
            cscString(cl, { it == "CscFeature_Calendar_EnableLocalHolidayDisplay" }) { "CHINA" }
        }
        if (on("sui_netspeed")) safe("sui_netspeed") {
            runCatching { XposedHelpers.setStaticBooleanField(cls("$sui.BasicRune"), "STATUS_REAL_TIME_NETWORK_SPEED", true) }
            runCatching { XposedBridge.hookAllMethods(cls("$sui.util.SettingsHelper"), "isShowNetworkSpeedInStatusBar", XC_MethodReplacement.returnConstant(true)) }
            runCatching {
                XposedBridge.hookAllMethods(cls("$sui.statusbar.policy.NetspeedViewController\$SettingObserver"), "updateSettingValues", object : XC_MethodHook() {
                    override fun afterHookedMethod(p: MethodHookParam) { runCatching { XposedHelpers.setBooleanField(p.thisObject, "mIsOnSecSettings", true) } }
                })
            }
        }
        if (on("sui_ongoing_media")) safe("sui_ongoing_media") {
            val pk = fstr("ongoing_pkgs", "").split(',', ' ', '\n').filter { it.isNotBlank() }.toSet()
            if (pk.isNotEmpty()) XposedBridge.hookAllMethods(cls("$sui.statusbar.phone.ongoingactivity.OngoingActivityController\$mediaPanelVisibilityListener\$1"), "onMediaVisibilityChanged", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) = runCatching {
                    if (p.args[0] != true) return@runCatching
                    val ctl = XposedHelpers.getObjectField(p.thisObject, "this\$0")
                    val host = XposedHelpers.getObjectField(ctl, "mediaHost")
                    val data = runCatching {
                        val repo = XposedHelpers.getObjectField(host, "mSecMediaDataRepository")
                        (XposedHelpers.callMethod(repo, "getMediaData") as Map<*, *>).values.firstOrNull { it != null && XposedHelpers.getObjectField(it, "packageName") in pk }
                    }.getOrElse { XposedHelpers.getObjectField(XposedHelpers.getObjectField(host, "mCurrentMediaData"), "data") }
                    val name = data?.let { XposedHelpers.getObjectField(it, "packageName") as? String }
                    if (name in pk) {
                        (XposedHelpers.getObjectField(ctl, "mContext") as Context).getSystemService(android.app.NotificationManager::class.java).cancel(12030705)
                        p.args[0] = false
                    }
                }.let { }
            })
        }
    }

    // ───────── Uygulama hook'ları (OneUIX hedef sınıf adlarından, kendi kodumuz) ─────────
    private fun messaging(cl: ClassLoader) {
        val feature = "com.samsung.android.messaging.common.configuration.Feature"
        val rcs = "com.samsung.android.messaging.common.configuration.rcs.RcsFeatures"
        fun yes(cls: String, names: Set<String>) = runCatching {
            XposedHelpers.findClass(cls, cl).declaredMethods.filter {
                it.name in names && it.returnType == Boolean::class.javaPrimitiveType &&
                    (it.parameterCount == 0 || (it.parameterCount == 1 && it.parameterTypes[0] == Int::class.javaPrimitiveType))
            }.forEach { XposedBridge.hookMethod(it, XC_MethodReplacement.returnConstant(true)) }
        }
        if (on("app_msg_rcs")) safe("app_msg_rcs") {
            yes(feature, setOf("isRcsSupported", "getRcsCscEnabled"))
            yes(rcs, setOf("getRcsEnabled", "isDualRcsSupported"))
            runCatching {
                val d = XposedHelpers.findClass("$rcs\$RcsEnableData", cl)
                XposedBridge.hookAllMethods(d, "isValid", object : XC_MethodHook() {
                    override fun afterHookedMethod(p: MethodHookParam) {
                        if (p.result != true && !(XposedHelpers.getObjectField(p.thisObject, "mRcsProfile") as? String).isNullOrBlank()) p.result = true
                    }
                })
            }
        }
        if (on("app_msg_spam")) safe("app_msg_spam") {
            val c = XposedHelpers.findClass(feature, cl)
            listOf("isSupportBlockNumber", "isSupportBlockPhrase", "isBlockNumberSettingEnable", "isSupportPhishingReport", "enableAlwaysSendSpamReport",
                "getEnableBotSpamReport", "getEnableSpamReport4Kor", "isSupportMaliciousMessageDetection", "isSupportMaliciousMessageDetectionAndSpamBlocker",
                "isSupportBlockSpamByAi", "isSupportMcsAiSpamMessage", "isSupportMcsSpamOrMaliciousMessage", "isSupportSuggestAiSpamFilter",
                "isSupportSuggestMaliciousSpamFilter", "isSupportMcs").forEach { n ->
                c.declaredMethods.filter { it.name == n }.forEach { runCatching { XposedBridge.hookMethod(it, XC_MethodReplacement.returnConstant(true)) } }
            }
        }
    }

    /** Application oluştuktan sonra çalıştır (handleLoadPackage anında henüz yoktur). */
    private fun onApp(name: String, block: (android.app.Application) -> Unit) {
        XposedBridge.hookAllMethods(android.app.Application::class.java, "attach", object : XC_MethodHook() {
            var done = false
            override fun afterHookedMethod(p: MethodHookParam) {
                if (done) return
                done = true
                safe(name) { block(p.thisObject as android.app.Application) }
            }
        })
    }

    private fun myFiles() {
        val c = Class.forName("android.app.SharedPreferencesImpl")
        val ver = runCatching {
            val a = android.app.AndroidAppHelper.currentApplication()
            a.packageManager.getPackageInfo(a.packageName, 0).longVersionCode.toInt()
        }.getOrDefault(0)
        XposedHelpers.findAndHookMethod(c, "getInt", String::class.java, Int::class.javaPrimitiveType, object : XC_MethodHook() {
            override fun beforeHookedMethod(p: MethodHookParam) { if (p.args[0] == "myfiles_latest_version" && ver != 0) p.result = ver }
        })
        XposedHelpers.findAndHookMethod(c, "getBoolean", String::class.java, Boolean::class.javaPrimitiveType, object : XC_MethodHook() {
            override fun beforeHookedMethod(p: MethodHookParam) { if (p.args[0] == "avail_app_update") p.result = false }
        })
    }

    /** NFC: kart UID listesine göre okumayı yok say (1 = listedekileri engelle, 2 = sadece listedekilere izin ver). */
    private fun nfc(cl: ClassLoader) {
        val h = XposedHelpers.findClass("com.android.nfc.NfcService\$NfcServiceHandler", cl)
        val ep = XposedHelpers.findClass("com.android.nfc.DeviceHost\$TagEndpoint", cl)
        val rm = XposedHelpers.findClass("com.android.nfc.NfcService\$ReaderModeParams", cl)
        XposedHelpers.findAndHookMethod(h, "dispatchTagEndpoint", ep, rm, object : XC_MethodHook() {
            override fun beforeHookedMethod(p: MethodHookParam) {
                if (p.args[1] != null) return
                val uid = (XposedHelpers.callMethod(p.args[0], "getUid") as? ByteArray)?.joinToString("") { "%02X".format(it) } ?: return
                prefs.reload()
                val list = (prefs.getString("nfc_cards", "") ?: "").uppercase().split(',', ' ', '\n').filter { it.isNotBlank() }
                val mode = int("nfc_mode", 1)
                val listed = uid in list
                if ((mode == 1 && listed) || (mode == 2 && !listed)) p.result = null
            }
        })
    }

    private fun weather(cl: ClassLoader) {
        val c = XposedHelpers.findClass("com.samsung.android.weather.domain.WeatherRegion", cl)
        val h = object : XC_MethodHook() { override fun beforeHookedMethod(p: MethodHookParam) { p.args[0] = "CN" } }
        listOf("getActiveCp", "isChina", "isGlobal", "isJapan", "isKorea").forEach { n -> XposedBridge.hookAllMethods(c, n, h) }
        runCatching {
            XposedBridge.hookAllMethods(XposedHelpers.findClass("com.samsung.android.weather.domain.entity.forecast.ForecastProvider", cl), "dispatchByCountryCode", h)
        }
    }

    /** Pil çizilirken şarj / güç tasarrufu bayraklarını geçici olarak kapatır; çizimden sonra geri koyar. */
    private fun hideBatteryMarks(cl: ClassLoader) {
        val c = runCatching { XposedHelpers.findClass("com.android.systemui.battery.SamsungBatteryMeterDrawable", cl) }
            .getOrElse { XposedHelpers.findClass("com.android.settingslib.graph.ThemedBatteryDrawable", cl) }
        val mark = Regex("charging|powersav|directpower", RegexOption.IGNORE_CASE)
        fun flags(o: Any) = o.javaClass.declaredFields
            .filter { it.type == Boolean::class.javaPrimitiveType && !java.lang.reflect.Modifier.isStatic(it.modifiers) && mark.containsMatchIn(it.name) }
            .onEach { it.isAccessible = true }.filter { it.getBoolean(o) }.map { it to o }
        XposedBridge.hookAllMethods(c, "draw", object : XC_MethodHook() {
            override fun beforeHookedMethod(p: MethodHookParam) {
                runCatching {
                    val d = p.thisObject
                    val state = listOf("batteryState", "mBatteryState").firstNotNullOfOrNull { n -> runCatching { XposedHelpers.getObjectField(d, n) }.getOrNull() }
                    val on = flags(d) + (state?.let { flags(it) } ?: emptyList())
                    on.forEach { (f, o) -> f.setBoolean(o, false) }
                    p.setObjectExtra("a_marks", on)
                }
            }
            override fun afterHookedMethod(p: MethodHookParam) {
                @Suppress("UNCHECKED_CAST")
                (p.getObjectExtra("a_marks") as? List<Pair<java.lang.reflect.Field, Any>>)?.forEach { (f, o) -> runCatching { f.setBoolean(o, true) } }
            }
        })
    }

    /** SemCscFeature.getString(key[, def]) sonucunu koşula göre değiştirir. */
    /**
     * CSC özelliğini değiştirir. One UI 7+ bazı anahtarları SIM yuvasıyla (int ilk argüman) ya da
     * SemCarrierFeature üzerinden sorar; bu yüzden anahtar herhangi bir String argümanda aranır.
     */
    private fun cscString(cl: ClassLoader, match: (String) -> Boolean, value: () -> String) {
        val h = object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                if (p.method.let { it is java.lang.reflect.Method && it.returnType != String::class.java }) return
                if (p.args.any { it is String && "Feature_" in it && (match(it) || match(it.replace("CarrierFeature_", "CscFeature_"))) }) p.result = value()
            }
        }
        var n = 0
        listOf("com.samsung.android.feature.SemCscFeature", "com.samsung.android.feature.SemCarrierFeature").forEach { name ->
            runCatching { n += XposedBridge.hookAllMethods(XposedHelpers.findClass(name, cl), "getString", h).size }
        }
        if (n == 0) throw ClassNotFoundException("SemCscFeature/SemCarrierFeature")
    }

    private fun sketchbook(cl: ClassLoader) {
        safe("app_sketch_wm.combine") {
            XposedBridge.hookAllMethods(XposedHelpers.findClass("com.samsung.android.app.sketchbook.common.utils.watermark.WatermarkUtils", cl), "combineWatermark",
                object : XC_MethodHook() { override fun beforeHookedMethod(p: MethodHookParam) { p.result = p.args[1] } })
        }
        safe("app_sketch_wm.overlay") {
            XposedBridge.hookAllMethods(XposedHelpers.findClass("com.samsung.android.app.sketchbook.common.utils.watermark.WatermarkOverlayUtils", cl), "setupWatermarkOverlay", XC_MethodReplacement.DO_NOTHING)
        }
    }

    private fun spenTranslate(cl: ClassLoader) {
        safe("app_spen_google.validation") {
            val v = XposedHelpers.findClass("com.samsung.sdk.clickstreamanalytics.internal.policy.Validation", cl)
            XposedBridge.hookAllMethods(v, "isChinaModel", XC_MethodReplacement.returnConstant(false))
            XposedBridge.hookAllMethods(v, "getCountryCode", XC_MethodReplacement.returnConstant("CN"))
        }
        safe("app_spen_google.csc") {
            cscString(cl, { it.contains("translate", true) || it.contains("SPen_ConfigDefTranslatorSolution", true) || it == "DefaultCscFeature_Spen_Translation" || it == "CscFeature_Spen_Translation" }) { "GOOGLE" }
        }
    }

    private fun gallery(cl: ClassLoader) {
        safe("app_gallery_all.features") {
            val f = XposedHelpers.findClass("com.samsung.android.gallery.support.utils.Features", cl)
            listOf("SUPPORT_AUTO_CREATE_STORY", "SUPPORT_CMH_PROVIDER_PERMISSION", "SUPPORT_TRASH", "SUPPORT_HEIF_CONVERSION", "SUPPORT_HDR10PLUS_CONVERSION", "SUPPORT_AUDIO_ERASER").forEach { n ->
                runCatching {
                    val inst = XposedHelpers.getStaticObjectField(f, n)
                    inst.javaClass.declaredMethods.filter { it.name == "getEnabling" }.forEach { XposedBridge.hookMethod(it, XC_MethodReplacement.returnConstant(true)) }
                }
            }
        }
        safe("app_gallery_all.trash") {
            val sp = XposedHelpers.findClass("com.samsung.android.gallery.module.settings.SettingPreference", cl)
            val t = XposedHelpers.getStaticObjectField(sp, "Trash")
            t.javaClass.declaredMethods.filter { it.name == "support" && it.parameterTypes.contentEquals(arrayOf(Context::class.java)) }
                .forEach { XposedBridge.hookMethod(it, XC_MethodReplacement.returnConstant(true)) }
        }
        if (on("app_gallery_nostudio")) safe("app_gallery_nostudio") {
            XposedBridge.hookAllMethods(XposedHelpers.findClass("com.samsung.android.gallery.app.ui.list.viewer.BottomMenuItem\$Studio", cl), "support", XC_MethodReplacement.returnConstant(false))
        }
    }

    private fun browser(cl: ClassLoader) {
        val pkg = "com.sec.android.app.sbrowser"
        if (on("app_br_speed")) safe("app_br_speed") {
            XposedHelpers.findAndHookMethod("$pkg.common.device.setting_preference.SettingPreference", cl, "getPlaybackRateViewVisibility", XC_MethodReplacement.returnConstant(true))
            XposedHelpers.findAndHookMethod("$pkg.media.common.MediaFeatureGlobalConfigUtils\$Companion", cl, "isPlaybackSpeedEnabled", Context::class.java, XC_MethodReplacement.returnConstant(true))
            val v = XposedHelpers.findClass("$pkg.media.player.fullscreen.view.MPFullScreenPlaybackRateView", cl)
            val rates = doubleArrayOf(0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0, 3.0, 4.0)
            XposedHelpers.findAndHookMethod(v, "init", android.widget.LinearLayout::class.java, object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    runCatching {
                        XposedHelpers.setStaticObjectField(v, "sPlaybackRates", rates)
                        val g = XposedHelpers.getObjectField(p.thisObject, "mPlaybackSpeedRadioGroup") as android.widget.RadioGroup
                        val t = g.getChildAt(0) as android.widget.RadioButton
                        listOf("3.0", "4.0").forEach { txt ->
                            g.addView(android.widget.RadioButton(t.context).apply {
                                id = View.generateViewId(); text = txt; textSize = 12f; setTextColor(t.currentTextColor)
                                buttonDrawable = t.buttonDrawable; textAlignment = View.TEXT_ALIGNMENT_CENTER; typeface = t.typeface; setPadding(0, 0, 0, 0)
                                layoutParams = android.widget.RadioGroup.LayoutParams(t.layoutParams).apply { weight = 1f; setMargins(0, 0, 0, 0) }
                            })
                        }
                        val rv = XposedHelpers.getObjectField(p.thisObject, "mPlaybackRateView") as View
                        rv.layoutParams = rv.layoutParams.apply { width = (380 * rv.resources.displayMetrics.density).toInt() }
                    }
                }
            })
        }
        if (on("app_br_country")) safe("app_br_country") {
            val code = (prefs.getString("br_country", "US") ?: "US").uppercase().ifBlank { "US" }
            runCatching { XposedHelpers.findAndHookMethod("$pkg.common.application.AppInfo", cl, "isCnApk", XC_MethodReplacement.returnConstant(code == "CN")) }
            XposedHelpers.findAndHookMethod("$pkg.common.device.CountryUtil", cl, "getCountryIsoCode", XC_MethodReplacement.returnConstant(code))
            XposedHelpers.findAndHookMethod("$pkg.common.device.SystemProperties", cl, "getCountryCodeintoLocaleForGED", XC_MethodReplacement.returnConstant(code))
            XposedHelpers.findAndHookMethod("$pkg.common.device.SystemProperties", cl, "getCscCountryIsoCode", XC_MethodReplacement.returnConstant(code))
        }
        if (on("app_br_customtab")) safe("app_br_customtab") {
            XposedHelpers.findAndHookMethod("$pkg.customtabs.CustomTabActivity", cl, "onCreate", android.os.Bundle::class.java, object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) {
                    val a = p.thisObject as android.app.Activity
                    val orig = a.intent ?: return
                    val sch = orig.data?.scheme?.lowercase()
                    if (sch != "http" && sch != "https") return
                    val clean = android.content.Intent(orig).apply {
                        component = null; `package` = pkg; addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        extras?.keySet()?.filter { it.startsWith("androidx.browser.customtabs.extra.") || it.startsWith("android.support.customtabs.extra.") || it.startsWith("org.chromium.chrome.browser.customtabs.") }?.forEach { removeExtra(it) }
                        putExtra("com.android.browser.application_id", pkg); putExtra("create_new_tab", true)
                    }
                    a.startActivity(clean); a.finish(); orig.data = null
                }
            })
        }
    }

    private fun watchManager(cl: ClassLoader) {
        val mode = int("watch_mode", 0)
        val a = "com.samsung.android.app"
        if (on("app_watch_region")) {
            safe("watch.region") { XposedBridge.hookAllMethods(XposedHelpers.findClass("$a.twatchmanager.connectionmanager.util.BluetoothUuidUtil", cl), "checkDeviceRegion", XC_MethodReplacement.returnConstant(false)) }
            safe("watch.csc") { XposedBridge.hookAllMethods(XposedHelpers.findClass("$a.global.utils.PlatformUtils", cl), "isSamsungChinaModel", XC_MethodReplacement.returnConstant(false)) }
            safe("watch.getcsc") { XposedBridge.hookAllMethods(XposedHelpers.findClass("$a.twatchmanager.util.PlatformNetworkUtils", cl), "getCSC", XC_MethodReplacement.returnConstant("TGY")) }
            safe("watch.problem") {
                XposedBridge.hookAllMethods(XposedHelpers.findClass("$a.watchmanager.setupwizard.pairing.PairingProblemChecker", cl), "problemCheckAfterPairing", object : XC_MethodHook() {
                    override fun afterHookedMethod(p: MethodHookParam) {
                        if (p.result?.toString() == "WEAR_OS_NOT_SUPPORTED_PHONE") p.result = XposedHelpers.getStaticObjectField(p.result.javaClass, "NO_PROBLEM")
                    }
                })
            }
        }
        if (mode != 0) safe("watch.edition") {
            XposedBridge.hookAllMethods(XposedHelpers.findClass("$a.global.utils.GoogleRequirementUtils", cl), "isChinaEdition", XC_MethodReplacement.returnConstant(mode == 1))
        }
        if (mode == 1 && on("app_watch_gms")) safe("watch.gms") {
            XposedBridge.hookAllMethods(XposedHelpers.findClass("$a.watchmanager.setupwizard.downloadinstall.HMConnectFragment", cl), "makePackageListToDownload", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    @Suppress("UNCHECKED_CAST") val s = (p.result as? Set<String>)?.toMutableSet() ?: return
                    s.add("com.google.android.wearable.app.cn"); p.result = s
                }
            })
        }
    }

    private fun launcher(cl: ClassLoader) {
        val h = "com.honeyspace.ui"
        safe("icon_over") { IconHooks.install(cl, prefs) }
        safe("homeup") { HomeUp.install(cl, prefs) }
        if (on("lau_badge")) safe("lau_badge") {
            runCatching {
                XposedBridge.hookAllMethods(XposedHelpers.findClass("$h.common.iconview.AppShortcutBadgeCreator", cl), "create", XC_MethodReplacement.returnConstant(null))
            }
            runCatching {
                XposedBridge.hookAllMethods(XposedHelpers.findClass("$h.common.iconview.DeepShortcutIconSupplier", cl), "drawSmallIcon", XC_MethodReplacement.DO_NOTHING)
            }
        }
        if (on("lau_closeall")) safe("lau_closeall") {
            XposedBridge.hookAllConstructors(XposedHelpers.findClass("$h.honeypots.tasklist.presentation.CloseAllButton", cl), object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    val b = p.thisObject as View
                    val hide = { b.visibility = View.GONE; b.right = b.left }
                    hide(); b.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> hide() }
                }
            })
        }
        if (on("lau_search")) safe("lau_search") {
            XposedBridge.hookAllConstructors(XposedHelpers.findClass("$h.honeypots.appscreen.presentation.AppsSearchBar", cl), object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    val b = p.thisObject as View
                    b.visibility = View.GONE
                    b.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) { v.visibility = View.GONE }
                        override fun onViewDetachedFromWindow(v: View) {}
                    })
                    b.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> if (v.visibility != View.GONE) v.visibility = View.GONE }
                }
            })
        }
        if (on("lau_dock")) safe("lau_dock") {
            XposedBridge.hookAllMethods(XposedHelpers.findClass("$h.honeypots.hotseat.presentation.HotseatCellLayout", cl), "onLayout", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) = runCatching {
                    val l = p.thisObject as android.view.ViewGroup
                    val c = l.resources.configuration
                    if (c.orientation != android.content.res.Configuration.ORIENTATION_PORTRAIT || c.smallestScreenWidthDp >= 600 || l.childCount == 0) return@runCatching
                    val icon = l.getChildAt(0)
                    val st = XposedHelpers.callMethod(icon, "getItemStyle") ?: return@runCatching
                    val pos = XposedHelpers.callMethod(st, "getPosition") as android.graphics.Point
                    val balloon = l.parent as View; val dock = balloon.parent as View
                    val bottom = balloon.top + l.top + icon.top + pos.y + (XposedHelpers.callMethod(st, "getItemSize") as Int)
                    val pad = Math.round(int("lau_dock_dp", 20) * l.resources.displayMetrics.density)
                    val lp = dock.layoutParams as android.view.ViewGroup.MarginLayoutParams
                    val top = dock.rootView.height - pad - bottom
                    if (lp.topMargin != top) { lp.topMargin = top; dock.layoutParams = lp }
                    dock.setPadding(dock.paddingLeft, dock.paddingTop, dock.paddingRight, 0)
                }.let { }
            })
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

    private val LOGGED = setOf("android", "com.android.systemui", "com.sec.android.app.launcher", "com.android.settings",
        "com.samsung.android.dialer", "com.samsung.android.incallui", "com.samsung.android.app.telephonyui", "dev.xumutkx.a")

    private inline fun safe(name: String, block: () -> Unit) {
        try { block() } catch (t: Throwable) { XposedBridge.log("A[$name]: ${t.javaClass.simpleName}: ${t.message}") }
    }
}
