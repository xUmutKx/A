package dev.xumutkx.a

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val boot = i.action == Intent.ACTION_BOOT_COMPLETED
        if (!boot && i.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        QsGrid.init(c)
        val r = goAsync()
        kotlin.concurrent.thread { runCatching { Root.execBlocking(QsGrid.cmd() + "; " + QsGrid.later(10, 20)) }; if (!boot) runCatching { kotlinx.coroutines.runBlocking { IconSkip.once(c) } }; r.finish() }
        if (!boot) return
        if (CoreService.needed(c)) CoreService.start(c)
        RoutineStore.scheduleAll(c)
        RoutineStore.fire(c, "boot")
    }
}
