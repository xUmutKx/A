package dev.xumutkx.a

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private data class Check(val name: String, val ok: Boolean, val detail: String)

/** Her modülün dayandığı şeyi salt okuyarak dener. */
@Composable
fun CheckScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<Check>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var guard by remember { mutableStateOf(false) }

    fun run() = scope.launch {
        busy = true; list = emptyList()
        suspend fun sh(name: String, cmd: String, good: (Res) -> Boolean = { it.ok && it.out.isNotBlank() }) {
            val r = Root.exec(cmd)
            list = list + Check(name, good(r), (r.out + " " + r.err).trim().take(160))
        }
        suspend fun bridge(name: String, vararg a: String) {
            val r = Bridge.run(*a)
            list = list + Check(name, r["ERR"] == null, (r["ERR"] ?: r["result"] ?: "").take(160))
        }
        sh("Root", "id") { "uid=0" in it.out }
        sh("İçe aktar · diğer uygulamaların verisi", Root.global("ls /data/user/0 | wc -l")) { (it.out.trim().toIntOrNull() ?: 0) > 3 }
        list = list + samsungApps(ctx).let { a -> Check("İçe aktar · modüller", a.isNotEmpty(), a.filter { p -> runCatching { ctx.packageManager.getPackageInfo(p.first, 0) }.isSuccess }.joinToString { it.second }) }
        list = list + Check("OneUIX", readOneUix() != null, "preference.json")
        sh("Display · QuickStar · ayar yazma", "settings put global a_selftest 1 && settings get global a_selftest; settings delete global a_selftest >/dev/null") { it.out.startsWith("1") }
        sh("Theme · Hex · overlay", "cmd overlay list | head -3")
        sh("Sound · Camera · resetprop", "command -v resetprop")
        sh("Battery", "dumpsys battery | grep level")
        bridge("Sound · App volume (Samsung)", "sem", Bridge.SOUND, "ctx", "getMediaVolumeInterval")
        bridge("Camera Assistant", "call", Bridge.CAM, "get", "450020000", "as=${Bridge.CAM_ASSIST}")
        bridge("Thermal Guardian", "sem", Bridge.HEALTH, "new", "getThermalThrottlingDelta")
        list = list + Check("Erişilebilirlik servisi (kurallar, ses paneli)", ctx.a11yOn(), "")
        sh("LSPosed kurulu", Root.global("ls -d /data/adb/lspd 2>/dev/null"))
        val sui = HookState.systemUi(ctx)
        guard = sui == HookState.Sui.GUARD_OFF
        list = list + Check("LSPosed · SystemUI kancaları", sui == HookState.Sui.ON || sui == HookState.Sui.OLD, when (sui) {
            HookState.Sui.ON -> tr("çalışıyor")
            HookState.Sui.GUARD_OFF -> tr("çökme koruması kapattı. Aşağıdan yeniden aç.")
            HookState.Sui.OLD -> tr("çalışıyor (güncellemeden sonra yeniden başlatmadıysan eski sürüm olabilir)")
            HookState.Sui.NONE -> tr("yüklenmemiş: LSPosed → A → kapsamda Sistem kullanıcı arayüzü, sonra yeniden başlat")
        })
        list = list + Check("LSPosed · A uygulaması kapsamda", HookState.active(), if (HookState.active()) "" else tr("isteğe bağlı; SystemUI çalışıyorsa sorun değil"))
        sh("LSPosed · A'nın yüklendiği uygulamalar", Root.global("grep -h 'A\\[load\\]' /data/adb/lspd/log/*.log 2>/dev/null | sed 's/.*A\\[load\\]: //' | cut -d' ' -f1 | sort -u | tr '\\n' ' '"))
        val errs = Root.exec(Root.global("grep -h 'A\\[' /data/adb/lspd/log/*.log 2>/dev/null | grep -v 'A\\[load\\]' | tail -n 12")).out.trim()
        list = list + Check("LSPosed · son hatalar", errs.isBlank(), errs.ifBlank { tr("yok") }.take(1200))
        busy = false
    }
    LaunchedEffect(Unit) { run() }

    NotifTest()
    NCard {
        Hint("Hiçbir şeyi değiştirmez. Kırmızı olanın görüntüsünü ya da kopyasını gönder.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NButton(if (busy) "Kontrol ediliyor…" else "Tekrar dene", Modifier.weight(1f)) { if (!busy) run() }
            NOutlined("Kopyala", Modifier.weight(1f)) {
                ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("A",
                    "${android.os.Build.MODEL} · SDK ${android.os.Build.VERSION.SDK_INT}\n" + list.joinToString("\n") { (if (it.ok) "OK   " else "HATA ") + it.name + " · " + it.detail }))
            }
        }
    }
    if (guard) {
        Spacer(Modifier.height(10.dp))
        NCard {
            Hint("SystemUI kısa sürede çok kez yeniden başladığı için A kancalarını kapattı. Bu yüzden saat, kilit ekranı ve ikon ayarları çalışmıyor.")
            NButton("Kancaları yeniden aç", Modifier.fillMaxWidth()) { scope.launch { Root.exec(HookState.UNGUARD); kotlinx.coroutines.delay(6000); run() } }
        }
    }
    Spacer(Modifier.height(10.dp))
    NCard {
        list.forEach { c ->
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Icon(if (c.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel, null, tint = if (c.ok) Color(0xFF00C853) else NRed)
                Spacer(Modifier.width(10.dp))
                Column { Text(tr(c.name)); if (c.detail.isNotBlank()) Text(c.detail, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}
