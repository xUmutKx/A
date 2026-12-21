package dev.xumutkx.a

import android.app.Activity
import android.os.Bundle
import kotlin.concurrent.thread

/** Güç menüsündeki özel düğmeler. Manifestte REBOOT izniyle korunur: yalnızca sistem (SystemUI) açabilir. */
class RebootActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val cmd = when (intent.action) {
            "restart_recovery" -> "reboot recovery"
            "restart_download" -> "reboot download"
            "soft_reboot" -> "setprop ctl.restart zygote"
            else -> null
        }
        if (cmd != null) thread { Root.execBlocking(cmd) }
        finish()
    }
}
