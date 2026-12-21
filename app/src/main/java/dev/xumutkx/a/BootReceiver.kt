package dev.xumutkx.a

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Intent.ACTION_BOOT_COMPLETED) return
        if (CoreService.needed(c)) CoreService.start(c)
        RoutineStore.scheduleAll(c)
        RoutineStore.fire(c, "boot")
    }
}
