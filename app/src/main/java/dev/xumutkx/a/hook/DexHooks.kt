package dev.xumutkx.a.hook

import android.app.AndroidAppHelper
import android.content.Context
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.wrap.DexMethod
import java.io.File
import java.lang.reflect.Modifier

/**
 * DexKit tabanlı hook'lar: karıştırılmış (obfuscated) Samsung uygulamalarında metot adı yerine
 * içindeki sabit yazılarla hedef bulunur. Bulunan imza, uygulama sürümüne göre hedef uygulamanın
 * filesDir'inde önbelleğe alınır.
 */
object DexHooks {
    @Volatile var modulePath: String? = null
    private var loaded = false

    private fun load(): Boolean {
        if (loaded) return true
        val apk = modulePath ?: return false
        val dir = File(apk).parentFile ?: return false
        val abi = android.os.Build.SUPPORTED_64_BIT_ABIS.firstOrNull() ?: return false
        val folder = if (abi == "arm64-v8a") "arm64" else abi
        val lib = listOf(File(dir, "lib/$folder/libdexkit.so"), File(dir, "lib/$abi/libdexkit.so")).firstOrNull { it.exists() } ?: return false
        System.load(lib.absolutePath)
        loaded = true
        return true
    }

    private fun Context.ver(): Long = packageManager.getPackageInfo(packageName, 0).longVersionCode

    /** Önbellekten oku; yoksa DexKit ile bul ve yaz. */
    private fun Context.cached(key: String, find: (DexKitBridge) -> List<String>?): List<String>? {
        val f = File(filesDir, "a_dex_$key.txt")
        runCatching {
            val l = f.readLines()
            if (l.firstOrNull() == ver().toString() && l.size > 1) return l.drop(1)
        }
        if (!load()) { XposedBridge.log("A[$key]: libdexkit yüklenemedi"); return null }
        val r = DexKitBridge.create(classLoader, true).use { find(it) } ?: return null
        runCatching { f.writeText((listOf(ver().toString()) + r).joinToString("\n")) }
        return r
    }

    /** DexKit bazen kurucu (<init>) döndürür; o zaman Constructor olarak çöz. */
    private fun Context.method(sig: String): java.lang.reflect.Member =
        DexMethod(sig).let { if (it.name == "<init>") it.getConstructorInstance(classLoader) else it.getMethodInstance(classLoader) }

    private var attached = false

    /** handleLoadPackage anında Application henüz yoktur; attach sonrasını bekle. */
    fun apply(pkg: String, cl: ClassLoader, on: (String) -> Boolean) {
        XposedBridge.hookAllMethods(android.app.Application::class.java, "attach", object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                if (attached) return
                attached = true
                val ctx = p.thisObject as android.app.Application
                run(pkg, ctx.classLoader, ctx, on)
            }
        })
    }

    private fun run(pkg: String, cl: ClassLoader, ctx: Context, on: (String) -> Boolean) {
        fun safe(n: String, b: () -> Unit) = try { b() } catch (t: Throwable) { XposedBridge.log("A[$n]: ${t.javaClass.simpleName}: ${t.message}") }
        when (pkg) {
            "com.samsung.android.dialer" -> if (on("dex_call_geo")) safe("dex_call_geo") { callGeo(ctx) }
            "com.samsung.android.video" -> if (on("dex_video_speed")) safe("dex_video_speed") { videoSpeeds(ctx) }
            "com.sec.android.app.samsungapps" -> {
                if (on("dex_store_tabs")) safe("dex_store_tabs") { storeTabs(ctx) }
                if (on("dex_store_ads")) safe("dex_store_ads") { storeAds(ctx) }
            }
            "com.samsung.android.bixby.agent", "com.samsung.android.bixby.wakeup" ->
                if (on("dex_bixby_wake") || on("dex_bixby_bypass")) safe("dex_bixby") { bixby(ctx, on("dex_bixby_wake"), on("dex_bixby_bypass")) }
            "com.sec.android.app.camera" -> safe("dex_camera") { if (on("dex_cam_menus") || on("dex_cam_temp")) camera(ctx, on("dex_cam_menus"), on("dex_cam_temp")) }
            "com.samsung.android.shealthmonitor" -> if (on("dex_healthmon")) safe("dex_healthmon") {
                val sig = ctx.cached("hm") { b ->
                    val t = b.findClass { matcher { superClass = "java.lang.Enum"; usingStrings("ALL_SUPPORT", "MCC_NOT_SUPPORT", "CSC_NOT_SUPPORT") } }.singleOrNull() ?: return@cached null
                    val m = b.findMethod { matcher { modifiers = Modifier.PUBLIC or Modifier.STATIC; returnType = t.name; usingStrings("fake country not set") } }.singleOrNull() ?: return@cached null
                    listOf(m.toDexMethod().serialize())
                } ?: return@safe
                val enumCls = cl.loadClass("com.samsung.android.shealthmonitor.util.CommonConstants\$SupportedType")
                val all = enumCls.enumConstants?.filterIsInstance<Enum<*>>()?.firstOrNull { it.name == "ALL_SUPPORT" } ?: return@safe
                XposedBridge.hookMethod(ctx.method(sig[0]), XC_MethodReplacement.returnConstant(all))
            }
            "com.sec.android.app.shealth" -> if (on("dex_shealth_discover")) safe("dex_shealth_discover") {
                val sig = ctx.cached("sh") { b ->
                    val a = b.findMethod { matcher { usingEqStrings("isDiscoverPlusSupported()"); returnType = "boolean"; paramCount = 0 } }.singleOrNull() ?: return@cached null
                    val p = b.findClass { matcher { usingEqStrings("SHEALTH#PromotionManager", "restorePromotions started") } }.findMethod {
                        matcher { modifiers = Modifier.PUBLIC or Modifier.STATIC; returnType = "boolean"; paramCount = 0 }
                    }.singleOrNull() ?: return@cached null
                    listOf(a.toDexMethod().serialize(), p.toDexMethod().serialize())
                } ?: return@safe
                sig.forEach { XposedBridge.hookMethod(ctx.method(it), XC_MethodReplacement.returnConstant(false)) }
            }
            "com.sec.android.mimage.photoretouching" -> if (on("dex_retouch_wm")) safe("dex_retouch_wm") {
                val sig = ctx.cached("pr") { b ->
                    val m = b.findMethod { matcher {
                        usingStrings = listOf("getWatermarkBitmap : requiredSize = ", "saveWatermark : canvas shortAxis = ")
                        returnType = "void"; paramTypes("android.graphics.Canvas", "android.content.Context")
                    } }.singleOrNull() ?: return@cached null
                    listOf(m.toDexMethod().serialize())
                } ?: return@safe
                XposedBridge.hookMethod(ctx.method(sig[0]), XC_MethodReplacement.DO_NOTHING)
            }
            "com.samsung.android.sm_cn" -> if (on("dex_smcn_official")) safe("dex_smcn_official") {
                val sig = ctx.cached("sm") { b ->
                    val m = b.findMethod {
                        excludePackages(listOf("android", "androidx", "cleanwx", "clear", "com", "kotlin", "kotlinx", "mobilesmart", "okhttp3", "retrofit2"))
                        matcher { usingStrings("ro.boot.flash.locked", "device status : ", "rooting:su located at : ") }
                    }.singleOrNull() ?: return@cached null
                    listOf(m.toDexMethod().serialize())
                } ?: return@safe
                XposedBridge.hookMethod(ctx.method(sig[0]), XC_MethodReplacement.returnConstant(1))
            }
        }
    }

    // ───────── Telefon: son aramalarda konum ─────────
    private fun alloc(c: Class<*>): Any {
        val u = Class.forName("sun.misc.Unsafe"); val f = u.getDeclaredField("theUnsafe"); f.isAccessible = true
        return u.getMethod("allocateInstance", Class::class.java).invoke(f.get(null), c)!!
    }

    /** toString çıktısında `key` sonrasında hangi String alanı yazılıyor? */
    private fun fieldFor(obj: Any, key: String, text: (Any) -> String): java.lang.reflect.Field? {
        val tokens = obj.javaClass.declaredFields.filter { it.type == String::class.java && !Modifier.isStatic(it.modifiers) }.associateBy { f ->
            f.isAccessible = true; "TOKEN_${f.name}".also { f.set(obj, it) }
        }
        val after = text(obj).substringAfter(key, "")
        return tokens.entries.sortedByDescending { it.key.length }.firstOrNull { after.startsWith(it.key) }?.value
    }

    private fun callGeo(ctx: Context) {
        val skip = listOf("android", "androidx", "appfunctions_aggregated_deps", "com", "dagger", "kotlin", "kotlinx")
        val sig = ctx.cached("geo") { b ->
            fun cls(t: String) = b.findClass {
                excludePackages(skip); matcher { modifiers = Modifier.PUBLIC or Modifier.FINAL; superClass = "java.lang.Object"; usingStrings(t) }
            }.singleOrNull()
            val logCls = cls("BaseCallLog(id=") ?: return@cached null
            val geo = fieldFor(alloc(logCls.getInstance(ctx.classLoader)), "geoCodedLocation=") { it.toString() } ?: return@cached null
            val itemData = cls("CallLogViewItem {id=") ?: return@cached null
            val toStr = itemData.findMethod { matcher { usingStrings("CallLogViewItem {id=") } }.singleOrNull() ?: return@cached null
            val group = cls("CallLogGroup(isDateChanged=")?.getInstance(ctx.classLoader)
            val itemCls = itemData.getInstance(ctx.classLoader)
            val item = runCatching {
                val k = itemCls.declaredConstructors.first { it.parameterTypes.size == 1 && it.parameterTypes[0] == group }
                k.isAccessible = true; k.newInstance(alloc(group!!))
            }.getOrElse { alloc(itemCls) }
            val m = toStr.getMethodInstance(ctx.classLoader).apply { isAccessible = true }
            val sub = fieldFor(item, "subText=") { o -> (if (m.parameterTypes.isEmpty()) m.invoke(o) else m.invoke(null, o)) as String } ?: return@cached null
            val set = b.findClass {
                excludePackages(skip); matcher { modifiers = Modifier.PUBLIC or Modifier.FINAL; usingStrings("screencall;autopickupreply") }
            }.findMethod {
                matcher {
                    paramCount = 2; returnType = "void"; usingStrings("screencall;autopickupreply")
                    addUsingField { name = sub.name; declaredClass(sub.declaringClass) }
                }
            }.singleOrNull() ?: return@cached null
            listOf(set.toDexMethod().serialize(), geo.declaringClass.name, geo.name, sub.declaringClass.name, sub.name)
        } ?: return
        fun field(c: String, n: String) = ctx.classLoader.loadClass(c).getDeclaredField(n).apply { isAccessible = true }
        val geo = field(sig[1], sig[2]); val sub = field(sig[3], sig[4])
        val target = ctx.method(sig[0]) as java.lang.reflect.Method
        val cb = object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                runCatching {
                    val place = geo.get(p.args[0]) as? String
                    if (place.isNullOrBlank()) return
                    val old = (sub.get(p.args[1]) as? String).orEmpty()
                    if (!old.endsWith(place)) sub.set(p.args[1], "$old $place".trim())
                }
            }
        }
        generateSequence<Class<*>>(target.declaringClass) { it.superclass }
            .mapNotNull { c -> c.declaredMethods.singleOrNull { it.name == target.name && it.parameterTypes.contentEquals((target as java.lang.reflect.Method).parameterTypes) } }
            .forEach { XposedBridge.hookMethod(it, cb) }
    }

    // ───────── Video: 3x / 4x ─────────
    private fun videoSpeeds(ctx: Context) {
        val skip = listOf("android", "androidx", "com", "kotlin", "kotlinx", "srib")
        val sig = ctx.cached("vid") { b ->
            val util = b.findClass {
                excludePackages(skip)
                matcher {
                    modifiers = Modifier.PUBLIC or Modifier.ABSTRACT; superClass = "java.lang.Object"
                    fields { count = 1; add {
                        modifiers = Modifier.PUBLIC or Modifier.STATIC or Modifier.FINAL
                        type { modifiers = Modifier.PUBLIC or Modifier.FINAL; superClass = "java.lang.Object"; interfaceCount(1); usingStrings("PlaybackSvcUtil") }
                    } }
                    methodCount(1)
                }
            }.singleOrNull()?.fields?.singleOrNull() ?: return@cached null
            val set = util.type.findMethod { matcher { modifiers = Modifier.PUBLIC or Modifier.FINAL; returnType = "void"; paramTypes("int"); usingStrings("setPlaySpeed() - service is not ready.") } }.singleOrNull() ?: return@cached null
            val info = b.findClass { excludePackages(skip); matcher { modifiers = Modifier.PUBLIC or Modifier.FINAL; superClass = "java.lang.Object"; usingStrings("set recommended PlaySpeed :  ") } }.singleOrNull() ?: return@cached null
            val inst = info.findField { matcher { modifiers = Modifier.PUBLIC or Modifier.STATIC or Modifier.FINAL; type = info.name } }.singleOrNull() ?: return@cached null
            val reset = info.findMethod { matcher { modifiers = Modifier.PUBLIC or Modifier.FINAL; returnType = "void"; paramCount = 0; usingStrings("resetPlaySpeed E") } }.singleOrNull() ?: return@cached null
            val speed = reset.usingFields.singleOrNull()?.field ?: return@cached null
            listOf(util.declaredClassName, util.name, set.name, inst.declaredClassName, inst.name, speed.name)
        } ?: return
        val cl = ctx.classLoader
        fun static(c: String, n: String) = cl.loadClass(c).getDeclaredField(n).apply { isAccessible = true }.get(null)!!
        val popup = cl.loadClass("com.samsung.android.video.player.popup.PlaySpeedPopup")
        val buttons = java.util.WeakHashMap<Any, List<android.widget.TextView>>()
        XposedBridge.hookAllMethods(popup, "inflateView", object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                runCatching {
                    val self = p.thisObject
                    val root = de.robv.android.xposed.XposedHelpers.getObjectField(self, "mAnimationLayout") as android.view.ViewGroup
                    val row = root.getChildAt(1) as android.widget.LinearLayout
                    row.setPadding(0, 0, 0, 0)
                    val id = root.context.resources.getIdentifier("play_speed_select", "drawable", "com.samsung.android.video")
                    val made = ArrayList<android.widget.TextView>()
                    for ((label, value) in listOf("3.0" to 12, "4.0" to 16)) {
                        val t = android.widget.TextView(root.context)
                        t.text = label; t.setTextColor(android.graphics.Color.WHITE); t.gravity = android.view.Gravity.CENTER
                        t.setOnClickListener {
                            made.forEach { b -> b.background = null; b.text = b.text.toString().removeSuffix("x") }
                            t.text = "${label}x"; if (id != 0) t.background = root.context.getDrawable(id)
                            de.robv.android.xposed.XposedHelpers.setIntField(static(sig[3], sig[4]), sig[5], value)
                            de.robv.android.xposed.XposedHelpers.callMethod(static(sig[0], sig[1]), sig[2], value)
                            de.robv.android.xposed.XposedHelpers.callMethod(self, "updateCurrentPlaySpeed", value)
                            de.robv.android.xposed.XposedHelpers.callMethod(self, "removeMessage", 1)
                            de.robv.android.xposed.XposedHelpers.callMethod(self, "sendMessage", 1, 3000L)
                        }
                        made.add(t); row.addView(t)
                    }
                    buttons[self] = made
                }.onFailure { XposedBridge.log("A[dex_video_speed]: ${it.message}") }
            }
        })
        XposedBridge.hookAllMethods(popup, "onClick", object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                buttons[p.thisObject]?.forEach { b -> b.background = null; b.text = b.text.toString().removeSuffix("x") }
            }
        })
    }

    // ───────── Galaxy Store ─────────
    private fun storeTabs(ctx: Context) {
        val sig = ctx.cached("gst") { b ->
            val r = b.getClassData("com.sec.android.app.commonlib.doc.GetCommonInfoResult") ?: return@cached null
            listOf("discoverTabSupport", "benefitsTabSupport").map { f ->
                r.findMethod { matcher { paramCount = 0; returnType = "java.lang.String"; addUsingField { name = f } } }.singleOrNull()?.toDexMethod()?.serialize() ?: return@cached null
            }
        } ?: return
        sig.forEach { XposedBridge.hookMethod(ctx.method(it), XC_MethodReplacement.returnConstant("N")) }
    }

    private fun storeAds(ctx: Context) {
        val sig = ctx.cached("gsa") { b ->
            val popups = b.findMethod {
                searchPackages("com.sec.android.app.samsungapps.detail.activity")
                matcher { returnType = "void"; paramCount = 0; usingEqStrings("detail_game_download_count") }
            }
            val hide = b.findMethod { matcher { returnType = "boolean"; paramTypes(String::class.java); usingEqStrings("WEB_VIEW_POPUP_HIDE_DAY", "WEB_VIEW_POPUP_HIDE_DAY_CLOSEDPOPUP") } }.singleOrNull() ?: return@cached null
            val put = b.findClass {
                searchPackages("com.samsung.android.game.cloudgame.sdk")
                matcher { modifiers = Modifier.PUBLIC; superClass = "java.lang.Object"; usingStrings("IP20-SHELL", "Occurred NoSuchAlgorithmException. So will be return default value(yyyyMMddHH). GalaxyApps's hashValue : ") }
            }.findMethod {
                matcher { modifiers = Modifier.PUBLIC or Modifier.FINAL; returnType = "void"; paramTypes(String::class.java, String::class.java, Boolean::class.javaPrimitiveType!!); usingEqStrings("") }
            }.singleOrNull { "IMEI" !in it.usingStrings } ?: return@cached null
            val group = b.getClassData("com.sec.android.app.samsungapps.curate.ad.AdInventoryGroup")?.findMethod {
                matcher { modifiers = Modifier.PUBLIC or Modifier.STATIC; returnType = "com.sec.android.app.samsungapps.curate.ad.AdDataGroupParent"; paramTypes(List::class.java); usingStrings("ListPortWithBanner", "ListLandSearchPage") }
            }?.singleOrNull() ?: return@cached null
            val avail = b.findMethod { matcher { declaredClass = "com.sec.android.app.samsungapps.slotpage.GalaxyAppsMainActivity"; returnType = "void"; paramTypes("com.sec.android.app.samsungapps.curate.ad.AdInventoryManager\$PLATFORM") } }.singleOrNull() ?: return@cached null
            listOf(hide, put, group, avail).map { it.toDexMethod().serialize() } + popups.map { it.toDexMethod().serialize() }
        } ?: return
        XposedBridge.hookMethod(ctx.method(sig[0]), XC_MethodReplacement.returnConstant(true))
        XposedBridge.hookMethod(ctx.method(sig[1]), object : XC_MethodHook() {
            override fun beforeHookedMethod(p: MethodHookParam) {
                when (p.args[0]) {
                    "pengtaiInfo", "tencentReportInfoSupport", "chinaInfo" -> p.result = null
                    "adInfoList" -> p.args[1] = "N"
                }
            }
        })
        XposedBridge.hookMethod(ctx.method(sig[2]), object : XC_MethodReplacement() {
            override fun replaceHookedMethod(p: MethodHookParam): Any =
                ctx.classLoader.loadClass("com.sec.android.app.samsungapps.curate.ad.AdDataGroupParent").constructors.first { it.parameterTypes.isEmpty() }.newInstance()
        })
        XposedBridge.hookMethod(ctx.method(sig[3]), XC_MethodReplacement.DO_NOTHING)
        sig.drop(4).forEach { XposedBridge.hookMethod(ctx.method(it), XC_MethodReplacement.DO_NOTHING) }
    }

    // ───────── Bixby özel uyandırma ─────────
    private fun bixby(ctx: Context, support: Boolean, bypass: Boolean) {
        val agent = ctx.packageName == "com.samsung.android.bixby.agent"
        val sig = ctx.cached("bx") { b ->
            val sup = b.findMethod { matcher { declaredClass = "com.samsung.android.bixby.agent.common.util.datamanager.LabsFeatureManager"; returnType = "boolean"; paramCount(0..1) } }
                .filter { it.name == "isLabsMenuSupported" && it.paramCount == 0 || it.name in listOf("isSupported", "isAvailable", "isEnabled", "isLabs") && it.paramTypeNames == listOf("java.lang.String") }
            val valid = if (agent) b.findMethod { matcher { declaredClass = "com.samsung.voicewakeup.wwv.WakeupWordValidator"; paramCount(4..5) } }.filter {
                val t = it.paramTypeNames
                it.returnTypeName == "boolean" && t.count { x -> x == "java.util.Locale" } == 1 && t.all { x -> x == "java.lang.String" || x == "java.util.Locale" } ||
                    it.returnTypeName == "int" && t == listOf("android.content.Context", "java.lang.String", "java.util.Locale", "java.lang.String")
            } else b.findMethod {
                searchPackages("com.samsung.voicewakeup.kwv")
                matcher { returnType = "boolean"; paramTypes(String::class.java, java.util.Locale::class.java); usingStrings("WordTypeChecker locale: ") }
            }
            sup.map { "S" + it.toDexMethod().serialize() } + valid.map { "V" + it.toDexMethod().serialize() }
        } ?: return
        sig.forEach { line ->
            val m = ctx.method(line.drop(1))
            if (line[0] == 'V' && bypass) {
                val bool = (m as java.lang.reflect.Method).returnType == Boolean::class.javaPrimitiveType
                XposedBridge.hookMethod(m, XC_MethodReplacement.returnConstant(if (bool) true else 0))
            }
            if (line[0] == 'S' && support) XposedBridge.hookMethod(m, object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { if (p.args.isEmpty() || p.args[0] == "labs_custom_wakeup") p.result = true }
            })
        }
    }

    private fun camera(ctx: Context, menus: Boolean, noTemp: Boolean) {
        val usingString = "initializeBooleanFeatureMap : Tag size = "
        val sig = ctx.cached("cam") { b ->
            val c = b.findClass {
                excludePackages(listOf("androidx", "camera", "co", "com", "kotlin", "vizinsight"))
                matcher { usingStrings(usingString) }
            }.singleOrNull() ?: return@cached null
            val m = c.findMethod { matcher { returnType = "void"; paramCount = 0; usingStrings(usingString) } }.singleOrNull() ?: return@cached null
            listOf(m.toDexMethod().serialize())
        } ?: return
        val on = listOf("SUPPORT_SHUTTER_SOUND_MENU", "SUPPORT_AUTO_HDR_MENU", "SUPPORT_LOG_VIDEO", "SUPPORT_FRONT_LOG_VIDEO",
            "SUPPORT_MOTION_PHOTO_CAPTURE_MODE", "SUPPORT_MOTION_PHOTO_BEFORE_AND_AFTER_AS_DEFAULT_CAPTURE_MODE",
            "SUPPORT_FRAME_WATERMARK", "SUPPORT_WATERMARK_FONT_SAMSUNG_SHARP_SANS")
        val m = ctx.method(sig[0])
        XposedBridge.hookMethod(m, object : XC_MethodHook() {
            @Suppress("UNCHECKED_CAST")
            override fun afterHookedMethod(p: MethodHookParam) {
                val f = p.thisObject.javaClass.declaredFields.firstOrNull { java.util.EnumMap::class.java.isAssignableFrom(it.type) } ?: return
                f.isAccessible = true
                val map = f.get(p.thisObject) as MutableMap<Any, Any?>
                val consts = map.keys.firstOrNull()?.javaClass?.enumConstants?.filterIsInstance<Enum<*>>() ?: return
                fun set(n: String, v: Boolean) { consts.firstOrNull { it.name == n }?.let { map[it] = v } }
                if (menus) on.forEach { set(it, true) }
                if (noTemp) set("SUPPORT_THERMISTOR_TEMPERATURE", false)
            }
        })
    }
}
