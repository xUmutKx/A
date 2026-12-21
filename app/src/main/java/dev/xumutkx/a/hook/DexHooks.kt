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

    private fun Context.method(sig: String) = DexMethod(sig).getMethodInstance(classLoader)

    fun apply(pkg: String, cl: ClassLoader, on: (String) -> Boolean) {
        val ctx = AndroidAppHelper.currentApplication() ?: return
        fun safe(n: String, b: () -> Unit) = try { b() } catch (t: Throwable) { XposedBridge.log("A[$n]: ${t.javaClass.simpleName}: ${t.message}") }
        when (pkg) {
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
