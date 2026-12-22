package dev.xumutkx.a

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Icon
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CH = "a_test"
private const val BASE = 7000

private fun numberIcon(n: Int): Icon {
    val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; textSize = if (n < 10) 90f else 72f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    Canvas(b).drawText("$n", 48f, 48f - (p.ascent() + p.descent()) / 2, p)
    return Icon.createWithBitmap(b)
}

/** Her biri ayrı grupta: sistem tek simgede toplamasın, numaradan sayılabilsin. */
private fun post(ctx: Context, count: Int) {
    val nm = ctx.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel(CH, "Test", NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); enableVibration(false) })
    for (i in 1..count) nm.notify(BASE + i, Notification.Builder(ctx, CH).setSmallIcon(numberIcon(i))
        .setContentTitle("Test $i / $count").setGroup("a_test_$i").build())
}

private fun clear(ctx: Context) {
    val nm = ctx.getSystemService(NotificationManager::class.java)
    for (i in 1..30) nm.cancel(BASE + i)
}

@Composable
fun NotifTest() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf("") }

    fun send(n: Int) = scope.launch {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) { Root.exec("pm grant ${ctx.packageName} android.permission.POST_NOTIFICATIONS"); delay(500) }
        clear(ctx); post(ctx, n)
        info = if (nm.areNotificationsEnabled()) "" else tr("A* için bildirim izni kapalı.")
    }
    fun status() = scope.launch {
        val r = Root.exec("echo \"status_bar_show_notification_icon=$(settings get system status_bar_show_notification_icon)\"; " +
            "grep -h 'A-hook' /data/adb/lspd/log/modules_*.log 2>/dev/null | tail -25")
        info = if ("A-hook" in r.out) r.out else r.out + "\n" + tr("Modül SystemUI'da bu ayarla yüklenmemiş. LSPosed'de SystemUI seçili mi bak, sonra SystemUI'ı yeniden başlat.")
    }

    Label("Bildirim testi")
    NCard {
        Hint("Numaralı bildirim gönderir; durum çubuğunda kaç numara görüyorsan sınır odur.")
        PillRow {
            listOf(3, 6, 12, 20).forEach { n -> Pill("$n", icon = Icons.Rounded.Notifications) { send(n) } }
            Pill("Temizle", icon = Icons.Rounded.ClearAll) { clear(ctx); info = "" }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NOutlined("Modül durumu", Modifier.weight(1f)) { status() }
            NOutlined("SystemUI'ı yeniden başlat", Modifier.weight(1f)) { scope.launch { Root.exec(REFRESH_ONEUI) } }
        }
        if (info.isNotBlank()) Text(info, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(10.dp))
}
