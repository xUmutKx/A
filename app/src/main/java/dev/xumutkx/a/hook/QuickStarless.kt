package dev.xumutkx.a.hook

import android.content.Context
import android.os.Handler
import android.os.Looper
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * QuickStar olmadan QuickStar ayarları.
 *
 * One UI SystemUI, QuickStar eklentisi bağlı değilse (SlimIndicatorPluginMediator.mIsSPluginConnected = false):
 *  - her açılışta SlimIndicatorSettingsBackUpManager.onPluginDisconnected() ile icon_blacklist'i "rotate,headset"e,
 *    hızlı panel düğme ızgarasını (quickstar_qs_tile_layout_custom_matrix) 0'a ve saat tarih biçimini sıfırlar,
 *  - saat yeri (sol/orta/sağ), saniye, tarih, operatör adı, pil simgesi/yüzdesi gizleme gibi QuickStar anahtarlarını
 *    yok sayar.
 * Bu yüzden A'dan yapılan ayarlar SystemUI her yeniden başladığında siliniyordu. Burada sıfırlama durdurulur ve
 * QuickStar kurulu değilse SystemUI'a eklenti bağlıymış gibi davranılır; ayarları SystemUI'ın kendi kodu uygular.
 */
object QuickStarless {
    private const val PKG = "com.android.systemui.slimindicator"
    private const val MEDIATOR = "$PKG.SlimIndicatorViewMediatorImpl"
    private const val BACKUP = "$PKG.SlimIndicatorSettingsBackUpManager"
    private const val QUICKSTAR = "com.samsung.android.qstuner"

    private const val GRID = "quickstar_qs_tile_layout_custom_matrix"

    /** A'daki düğme düzenini (qs_grid: 0..10, -1 kapalı) SystemUI içinden yazar ve sıfırlanırsa geri koyar. */
    private fun keepGrid(ctx: Context, prefs: XSharedPreferences) {
        val cr = ctx.contentResolver; var left = 20
        fun fix() {
            prefs.reload(); val w = prefs.getInt("qs_grid", -1)
            if (w < 0 || left <= 0) return
            val g = android.provider.Settings.Global.getInt(cr, GRID, 0); val gw = android.provider.Settings.Global.getInt(cr, GRID + "_width", -1)
            if (g == 1 && gw == w) return
            left--
            android.provider.Settings.Global.putInt(cr, GRID + "_width", w); android.provider.Settings.Global.putInt(cr, GRID, 1)
        }
        val h = Handler(Looper.getMainLooper())
        // A önce tercihi, sonra ayarı yazar; kısa bekleme tercihin diske inmesi için
        val task = Runnable { runCatching { fix() } }
        cr.registerContentObserver(android.provider.Settings.Global.getUriFor(GRID), false, object : android.database.ContentObserver(h) {
            override fun onChange(self: Boolean) { h.removeCallbacks(task); h.postDelayed(task, 1500) }
        })
        h.postDelayed(task, 3000)
    }

    fun install(cl: ClassLoader, prefs: XSharedPreferences) {
        runCatching {
            val n = XposedBridge.hookAllMethods(XposedHelpers.findClass(BACKUP, cl), "onPluginDisconnected", object : XC_MethodReplacement() {
                override fun replaceHookedMethod(p: MethodHookParam): Any? { XposedBridge.log("A[qs_less]: QuickStar sıfırlaması engellendi"); return null }
            }).size
            if (n == 0) XposedBridge.log("A[qs_less]: onPluginDisconnected bulunamadı")
        }.onFailure { XposedBridge.log("A[qs_less]: sıfırlama kancası: $it") }

        val c = XposedHelpers.findClass(MEDIATOR, cl)
        XposedBridge.hookAllConstructors(c, object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                val ctx = p.args.firstOrNull { it is Context } as? Context ?: return
                val med = p.thisObject
                // Kurucu bitince alanlar dolu olsun diye ana iş parçacığında
                Handler(Looper.getMainLooper()).post { runCatching { connect(med, ctx) }.onFailure { XposedBridge.log("A[qs_less]: bağlama: $it") }; runCatching { if (!quickStarOn(ctx)) keepGrid(ctx, prefs) } }
            }
        })

        // Eski One UI sürümlerinde saat yeri bu sorularla belirleniyordu; aynı listeye göre yanıtla
        fun answer(method: String, value: (String) -> Boolean) = XposedBridge.hookAllMethods(c, method, object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                val list = runCatching { XposedHelpers.callMethod(XposedHelpers.getObjectField(p.thisObject, "mSettingsHelper"), "getIconBlacklist") as? String }.getOrNull()
                    ?: runCatching { android.provider.Settings.Secure.getString(android.app.AndroidAppHelper.currentApplication().contentResolver, "icon_blacklist") }.getOrNull()
                    ?: return
                runCatching { p.result = value(list) }
            }
        })
        answer("isLeftClockPosition") { "right_clock_position" !in it && "middle_clock_position" !in it }
        answer("isMiddleClockPosition") { "middle_clock_position" in it }
        answer("isRightClockPosition") { "right_clock_position" in it }
        answer("shouldShowSecondsClock") { "slimindicator_show_seconds" in it }
    }

    private fun quickStarOn(ctx: Context) = runCatching { ctx.packageManager.getApplicationInfo(QUICKSTAR, 0).enabled }.getOrDefault(false)

    private fun connect(med: Any, ctx: Context) {
        if (quickStarOn(ctx)) { XposedBridge.log("A[qs_less]: QuickStar kurulu, ona bırakıldı"); return }
        val plugin = XposedHelpers.getObjectField(med, "mPluginMediator")
        if (XposedHelpers.getBooleanField(plugin, "mIsSPluginConnected")) return
        val m = plugin.javaClass.declaredMethods.firstOrNull { it.name == "onPluginConnected" && it.parameterTypes.size == 2 }
        if (m == null) {
            // Son çare: yalnızca bayrağı aç ve görünümleri yenilet
            XposedHelpers.setBooleanField(plugin, "mIsSPluginConnected", true)
            runCatching { XposedHelpers.callMethod(med, "notifyNewsToSubscribers") }
            XposedBridge.log("A[qs_less]: bayrak açıldı (onPluginConnected yok)")
            return
        }
        m.isAccessible = true
        m.invoke(plugin, null, ctx)
        XposedBridge.log("A[qs_less]: QuickStar yerine bağlandı")
    }
}
