package dev.xumutkx.a

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Android'in "ikon yok" robotu mu? Böyle bir ikon asla A'ya kaydedilmez. */
fun isDefaultIcon(ctx: Context, d: Drawable): Boolean = runCatching {
    val n = 192
    fun px(x: Drawable) = IntArray(n * n).also { x.toBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888).getPixels(it, 0, n, 0, 0, n, n) }
    val a = px(d); val b = px(ctx.packageManager.defaultActivityIcon)
    var diff = 0L
    for (i in a.indices) for (s in intArrayOf(0, 8, 16, 24)) diff += kotlin.math.abs((a[i] shr s and 255) - (b[i] shr s and 255))
    diff / (a.size * 4) < 4
}.getOrDefault(false)

/** Yalnızca launcher'ın ikon önbelleğini siler; ana ekran düzenine dokunmaz. */
val ICON_CACHE get() = Root.global("am force-stop com.sec.android.app.launcher; rm -f /data/data/com.sec.android.app.launcher/databases/app_icons*.db*; rm -rf /data/data/com.sec.android.app.launcher/cache/*; true")

/**
 * A'nın görünümle ilgili her değişikliğini geri alır ve emekli edilen Samsung modüllerini geri kurar.
 * Önce o anki halin yedeği alınır.
 */
private suspend fun repairAll(ctx: Context, step: (String) -> Unit): String {
    step("Yedek alınıyor")
    Root.exec(snapshotCmd("onarim-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())))
    step("Renkler ve ikonlar sıfırlanıyor")
    Root.exec("$MY_RESET; $HEX_RESET")
    withContext(Dispatchers.IO) { IconStore.clearAll(ctx) }; ThemeApply.push(ctx)
    step("Samsung modülleri geri kuruluyor")
    val r = Root.exec(RETIRE_RESTORE)
    step("Ekran yenileniyor")
    Root.exec("$ICON_CACHE; $REFRESH_ONEUI")
    return r.out.takeLast(700).ifBlank { r.err.take(300) }
}

@Composable
fun RepairCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var out by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf(false) }
    Label("Onarım")
    NCard {
        Hint("İkonlar bozulduysa ya da bir şeyler kaybolduysa: A'nın renk ve ikon değişiklikleri sıfırlanır, silinen Samsung modülleri yedekten geri kurulur. Sonra telefonu yeniden başlat.")
        Spacer(Modifier.height(8.dp))
        NButton(if (busy) "…" else "Her şeyi eski haline getir", Modifier.fillMaxWidth()) { if (!busy) ask = true }
        Spacer(Modifier.height(6.dp))
        NOutlined("Yalnızca ikonları onar", Modifier.fillMaxWidth()) {
            if (!busy) scope.launch {
                busy = true; out = tr("Uygulanıyor…")
                withContext(Dispatchers.IO) { IconStore.clearAll(ctx) }; ThemeApply.push(ctx)
                Root.exec("$ICON_CACHE; $REFRESH_ONEUI")
                val pack = Root.exec("settings get system current_sec_appicon_theme_package").out.trim()
                out = tr("Bitti. Şimdi telefonu yeniden başlat.") + "\n" + tr("Sistemdeki ikon paketi") + ": " + pack.ifBlank { "-" }
                busy = false
            }
        }
        Hint("A'nın koyduğu ikonlar ve launcher'ın ikon önbelleği silinir, Theme Park'ta uygulanan paket görünür.")
        if (out.isNotBlank()) Text(out, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (ask) Confirm("Her şeyi eski haline getir", "A'nın ikon ve renk ayarları sıfırlanır (LSPosed anahtarların kalır); Samsung modülleri geri kurulur. Devam?", onYes = {
        ask = false; busy = true
        scope.launch {
            val r = repairAll(ctx) { out = tr(it) + "…" }
            out = tr("Bitti. Şimdi telefonu yeniden başlat.") + "\n" + r
            busy = false
        }
    }, onDismiss = { ask = false })
}
