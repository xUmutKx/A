package dev.xumutkx.a.hook

import android.view.View
import android.view.ViewTreeObserver
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers

/** LockStar yerine: kilit ekranı parçalarını SystemUI'daki görünüm adlarından bulup gizler. */
object LockHide {
    private val PARTS = mapOf(
        "sui_lock_no_icon" to listOf("lock_icon_view", "sec_lock_icon_view", "sec_lock_icon"),
        "sui_lock_no_shortcut" to listOf("keyguard_bottom_shortcut_area", "left_shortcut_area", "right_shortcut_area"),
        "sui_lock_no_punch" to listOf("keyguard_punch_hole_vi_view"),
    )

    fun install(on: (String) -> Boolean) {
        val names = PARTS.filterKeys(on).values.flatten().toSet()
        if (names.isEmpty()) return
        var ids: Set<Int>? = null
        XposedHelpers.findAndHookMethod(View::class.java, "onAttachedToWindow", object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                val v = p.thisObject as View
                if (v.id == View.NO_ID) return
                val set = ids ?: names.map { v.resources.getIdentifier(it, "id", "com.android.systemui") }.filter { it != 0 }.toSet().also { ids = it }
                if (v.id !in set) return
                val hide = ViewTreeObserver.OnPreDrawListener { if (v.visibility == View.VISIBLE) v.visibility = View.INVISIBLE; true }
                v.viewTreeObserver.addOnPreDrawListener(hide)
                v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(x: View) {}
                    override fun onViewDetachedFromWindow(x: View) {
                        x.viewTreeObserver.removeOnPreDrawListener(hide)
                        x.removeOnAttachStateChangeListener(this)
                    }
                })
            }
        })
    }
}
