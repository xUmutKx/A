package dev.xumutkx.a

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import kotlin.concurrent.thread

/**
 * Display Assistant (uygulama başına Hz / zaman aşımı / ekranı açık tut / parlaklık sınırı / döndürme),
 * Sound Assistant (uygulama başına medya sesi, ses tuşuyla müzik kontrolü) ve ekran perdesi.
 */
class AService : AccessibilityService() {
    companion object {
        @Volatile var instance: AService? = null
        fun setCurtain(on: Boolean) = instance?.main?.post { instance?.curtain(on) }
    }

    private val main = Handler(Looper.getMainLooper())
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val am by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }
    private var keepView: View? = null
    private var curtainView: View? = null
    private var lastPkg = ""
    private var lastCmd = ""
    private var savedVol = -1

    private val power = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: android.content.Intent) {
            RoutineStore.fire(c, "charge", if (i.action == android.content.Intent.ACTION_POWER_CONNECTED) "on" else "off")
        }
    }

    override fun onServiceConnected() {
        instance = this
        Rules.saveDefaults(this)
        registerReceiver(power, android.content.IntentFilter().apply {
            addAction(android.content.Intent.ACTION_POWER_CONNECTED); addAction(android.content.Intent.ACTION_POWER_DISCONNECTED)
        })
    }

    override fun onDestroy() { instance = null; runCatching { unregisterReceiver(power) }; super.onDestroy() }
    override fun onInterrupt() {}

    private val IGNORE = setOf("com.android.systemui", "android", "com.samsung.android.honeyboard", "com.google.android.inputmethod.latin")

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == lastPkg || pkg in IGNORE || pkg == packageName) return
        lastPkg = pkg
        apply(pkg)
        RoutineStore.fire(this, "app", pkg)
    }

    private fun apply(pkg: String) {
        val r = Rules.get(this, pkg)
        val d = Rules.defaults(this)
        val c = mutableListOf<String>()
        if (r.hz > 0) { c += put(Ns.SYSTEM, "peak_refresh_rate", "${r.hz}.0"); c += put(Ns.SYSTEM, "min_refresh_rate", "${r.hz}.0") }
        else {
            d.getString("hz", "")?.takeIf { it.isNotBlank() && it != "null" }?.let { c += put(Ns.SYSTEM, "peak_refresh_rate", it) }
            d.getString("minhz", "")?.takeIf { it.isNotBlank() && it != "null" }?.let { c += put(Ns.SYSTEM, "min_refresh_rate", it) }
        }
        c += put(Ns.SYSTEM, "screen_off_timeout", if (r.timeoutSec > 0) "${r.timeoutSec * 1000}" else d.getString("t", "30000")!!)
        c += put(Ns.SYSTEM, "accelerometer_rotation", if (r.rotate >= 0) "${r.rotate}" else d.getString("r", "1")!!)
        if (r.brightMax >= 0) {
            val cur = readSetting(Ns.SYSTEM, "screen_brightness")?.toIntOrNull() ?: 0
            if (cur > r.brightMax) c += put(Ns.SYSTEM, "screen_brightness", "${r.brightMax}")
        }
        val cmd = c.joinToString("; ")
        if (cmd != lastCmd) { lastCmd = cmd; thread { Root.execBlocking(cmd) } }

        // medya sesi (root gerekmez)
        try {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (r.mediaVol >= 0) {
                if (savedVol < 0) savedVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, (r.mediaVol * max / 100f).toInt(), 0)
            } else if (savedVol >= 0) {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, savedVol, 0); savedVol = -1
            }
        } catch (_: Exception) {}
        keepOn(r.keepOn || Rules.flag(this, "keep_on_global"))
    }

    private fun lp(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    fun keepOn(on: Boolean) {
        if (on && keepView == null) {
            keepView = View(this).also { runCatching { wm.addView(it, lp(1, 1, WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)) } }
        } else if (!on && keepView != null) {
            runCatching { wm.removeView(keepView) }; keepView = null
        }
    }

    /** Ekran perdesi: ekran siyah, dokunma çalışmaya devam eder. */
    fun curtain(on: Boolean) {
        if (on && curtainView == null) {
            curtainView = View(this).apply { setBackgroundColor(Color.BLACK) }
                .also { runCatching { wm.addView(it, lp(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, 0)) } }
        } else if (!on && curtainView != null) {
            runCatching { wm.removeView(curtainView) }; curtainView = null
        }
    }

    // ── ses tuşları: uzun bas = sonraki / önceki parça ──
    private var downAt = 0L
    private var longFired = false
    private val longPress = Runnable {
        longFired = true
        media(if (pendingKey == KeyEvent.KEYCODE_VOLUME_UP) KeyEvent.KEYCODE_MEDIA_NEXT else KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }
    private var pendingKey = 0

    override fun onKeyEvent(e: KeyEvent): Boolean {
        if (!Rules.flag(this, "vol_music")) return false
        val k = e.keyCode
        if (k != KeyEvent.KEYCODE_VOLUME_UP && k != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        if (Rules.flag(this, "vol_music_only_playing") && !am.isMusicActive) return false
        when (e.action) {
            KeyEvent.ACTION_DOWN -> if (e.repeatCount == 0) {
                downAt = SystemClock.uptimeMillis(); longFired = false; pendingKey = k
                main.postDelayed(longPress, 450)
            }
            KeyEvent.ACTION_UP -> {
                main.removeCallbacks(longPress)
                if (!longFired) am.adjustSuggestedStreamVolume(
                    if (k == KeyEvent.KEYCODE_VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                    AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI)
            }
        }
        return true
    }

    private fun media(code: Int) {
        val t = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
        am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0))
    }
}

fun Context.a11yOn(): Boolean = readSetting(Ns.SECURE, "enabled_accessibility_services")?.contains(A11Y) == true
