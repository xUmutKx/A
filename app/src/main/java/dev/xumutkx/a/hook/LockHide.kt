package dev.xumutkx.a.hook

import android.view.View
import android.view.ViewTreeObserver
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers

/** LockStar yerine: kilit ekranı parçalarını SystemUI'daki görünüm adlarından bulup gizler, taşır, boyutlandırır. */
object LockHide {
    private val PARTS = mapOf(
        "icon" to listOf("sec_lock_icon_view", "sec_lock_icon", "lock_icon"),
        "shortcut" to listOf("keyguard_bottom_shortcut_area"),
        "owner" to listOf("carrier_owner_info"),
        "punch" to listOf("keyguard_punch_hole_vi_view"),
    )

    private class Edit(val hide: Boolean, val x: Int, val y: Int, val scale: Int)

    fun install(on: (String) -> Boolean, int: (String, Int) -> Int) {
        val edits = PARTS.keys.associateWith { Edit(on("sui_lock_no_$it"), int("lk_${it}_x", 0), int("lk_${it}_y", 0), int("lk_${it}_s", 100)) }
            .filterValues { it.hide || it.x != 0 || it.y != 0 || it.scale != 100 }
        if (edits.isEmpty()) return
        var ids: Map<Int, Edit>? = null
        XposedHelpers.findAndHookMethod(View::class.java, "onAttachedToWindow", object : XC_MethodHook() {
            override fun afterHookedMethod(p: MethodHookParam) {
                val v = p.thisObject as View
                if (v.id == View.NO_ID) return
                val map = ids ?: buildMap {
                    edits.forEach { (part, e) ->
                        PARTS.getValue(part).forEach { n ->
                            val id = v.resources.getIdentifier(n, "id", "com.android.systemui")
                            if (id != 0) put(id, e)
                        }
                    }
                }.also { ids = it }
                val e = map[v.id] ?: return
                val apply = ViewTreeObserver.OnPreDrawListener {
                    runCatching { if (e.hide) {
                        if (v.visibility == View.VISIBLE) v.visibility = View.INVISIBLE
                    } else {
                        // x, y: dp kaydırma; scale: yüzde
                        val d = v.resources.displayMetrics.density
                        if (e.x != 0 && v.translationX != e.x * d) v.translationX = e.x * d
                        if (e.y != 0 && v.translationY != e.y * d) v.translationY = e.y * d
                        val s = e.scale / 100f
                        if (e.scale != 100 && v.scaleX != s) { v.scaleX = s; v.scaleY = s }
                    } }
                    true
                }
                v.viewTreeObserver.addOnPreDrawListener(apply)
                v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(x: View) {}
                    override fun onViewDetachedFromWindow(x: View) {
                        x.viewTreeObserver.removeOnPreDrawListener(apply)
                        x.removeOnAttachStateChangeListener(this)
                    }
                })
            }
        })
    }
}
