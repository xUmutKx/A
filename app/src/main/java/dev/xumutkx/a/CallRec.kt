package dev.xumutkx.a

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val CALL_PKGS = listOf("com.samsung.android.dialer", "com.samsung.android.incallui", "com.samsung.android.app.telephonyui")

/** Arama kaydı: tek düğmeyle aç, telefon uygulamalarını yenile, hook çalıştı mı LSPosed günlüğünden kontrol et. */
@Composable
fun CallRecCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var out by remember { mutableStateOf("") }
    val ok = tr("Açıldı. Şimdi bir arama yap ve kayıt düğmesine bak, sonra Kontrol et.")
    val none = tr("Günlükte kayıt yok: LSPosed → Modüller → A → kapsamda Telefon, Arama ve Telefon arayüzü uygulamalarını işaretleyip telefonu yeniden başlat.")
    val noApp = tr("Samsung Telefon uygulaması bulunamadı. Kayıt yalnızca Samsung Telefon'da çalışır.")
    Label(tr("Arama kaydı"))
    NCard {
        Text(tr("Karşı tarafa kayıt aldığını söyle; izinsiz kayıt yasal sorun çıkarabilir."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        NButton("Aç ve Telefon'u yenile", Modifier.fillMaxWidth().padding(top = 8.dp)) {
            if (runCatching { ctx.packageManager.getPackageInfo(CALL_PKGS[0], 0) }.isFailure) { out = noApp; return@NButton }
            ctx.hookPrefs().edit().putBoolean("call_rec", true).commit()
            scope.launch { Root.exec(CALL_PKGS.joinToString("; ") { "am force-stop $it" }); out = ok }
        }
        NOutlined(tr("Kontrol et"), Modifier.fillMaxWidth().padding(top = 6.dp)) {
            scope.launch {
                val r = Root.exec("grep -rhE 'A\\[(load|call_rec|dex)' /data/adb/lspd/log/ 2>/dev/null | tail -n 8")
                out = r.out.trim().ifBlank { none }
            }
        }
        if (out.isNotBlank()) Text(out, fontSize = 11.sp, color = NRed, modifier = Modifier.padding(top = 6.dp))
    }
}
