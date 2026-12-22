package dev.xumutkx.a

import android.content.Context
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

private const val RBK = "/data/media/0/A/samsung"

/** Silinebilecek Samsung modülleri: yüklü olan com.samsung.* paketleri. Tema/ikon paketlerine ve Tema Merkezi'ne dokunulmaz. */
fun retireCandidates(ctx: Context): List<Pair<String, String>> {
    val pm = ctx.packageManager
    return samsungApps(ctx).filter { (p, _) ->
        p.startsWith("com.samsung.") && ".theme." !in p && !p.startsWith("com.samsung.themedesigner.") &&
            !p.contains("themedesigner_") && !p.startsWith("com.samsung.android.themecenter") && !p.startsWith("com.samsung.android.themestore") &&
            runCatching { pm.getApplicationInfo(p, 0); true }.getOrDefault(false)
    }
}

/** Tam yedek: APK'lar (bölünmüşler dahil), uygulama verisi, ayar dökümleri, tema/ikon paketleri ve etkin tema anahtarları. */
fun fullBackupScript(pkgs: List<String>): String {
    val list = pkgs.joinToString(" ")
    return Root.global("""
BK=$RBK; mkdir -p ${'$'}BK/apks ${'$'}BK/_system
for p in $list; do
  pm path ${'$'}p >/dev/null 2>&1 || continue
  mkdir -p ${'$'}BK/apks/${'$'}p; rm -f ${'$'}BK/apks/${'$'}p/*.apk
  pm path ${'$'}p | sed 's/^package://' | while read f; do cp -f "${'$'}f" ${'$'}BK/apks/${'$'}p/; done
  mkdir -p ${'$'}BK/${'$'}p
  for d in /data/data/${'$'}p; do for s in shared_prefs databases files no_backup; do [ -d ${'$'}d/${'$'}s ] && cp -rf ${'$'}d/${'$'}s ${'$'}BK/${'$'}p/ 2>/dev/null; done; done
  [ -d /data/user_de/0/${'$'}p/shared_prefs ] && { mkdir -p ${'$'}BK/${'$'}p/_de; cp -rf /data/user_de/0/${'$'}p/shared_prefs ${'$'}BK/${'$'}p/_de/ 2>/dev/null; }
done
mkdir -p ${'$'}BK/apks/_themes
for p in ${'$'}(pm list packages -3 | sed 's/^package://' | grep -E '\.theme\.|themedesigner[._]|^com\.hexnext\.|\.themepark'); do
  mkdir -p ${'$'}BK/apks/_themes/${'$'}p; rm -f ${'$'}BK/apks/_themes/${'$'}p/*.apk
  pm path ${'$'}p | sed 's/^package://' | while read f; do cp -f "${'$'}f" ${'$'}BK/apks/_themes/${'$'}p/; done
done
for ns in system secure global; do settings list ${'$'}ns > ${'$'}BK/_system/${'$'}ns.txt 2>/dev/null; done
: > ${'$'}BK/_system/theme_keys.txt
for k in current_sec_active_themepackage current_sec_appicon_theme_package current_sec_aod_theme_package; do
  v=${'$'}(settings get system ${'$'}k); echo "${'$'}k=${'$'}v" >> ${'$'}BK/_system/theme_keys.txt
done
cp -rf /data/system/theme ${'$'}BK/_system/theme 2>/dev/null
echo "yedek: ${'$'}(ls ${'$'}BK/apks | wc -l) paket · ${'$'}(du -sh ${'$'}BK | cut -f1)"
""".trimIndent())
}

fun disableScript(pkgs: List<String>) = Root.global(pkgs.joinToString("; ") { "pm disable-user --user 0 $it; am force-stop $it" } + "; echo tamam")
fun enableScript(pkgs: List<String>) = Root.global(pkgs.joinToString("; ") { "pm enable $it" } + "; echo tamam")

/** Yedeği olmayanı asla silmez. -k: veriyi tutar, geri yüklemek kolay olur. */
fun uninstallScript(pkgs: List<String>) = Root.global(pkgs.joinToString("; ") {
    "if ls $RBK/apks/$it/*.apk >/dev/null 2>&1; then pm uninstall -k --user 0 $it >/dev/null 2>&1 && echo \"silindi: $it\" || echo \"silinemedi: $it\"; else echo \"ATLANDI (yedek yok): $it\"; fi"
})

/** Silinenleri yedekten geri kurar, ayarları ve tema anahtarlarını geri yazar. */
val RETIRE_RESTORE get() = Root.global("""
BK=$RBK
for d in ${'$'}BK/apks/*; do p=${'$'}(basename ${'$'}d); [ "${'$'}p" = "_themes" ] && continue
  pm path ${'$'}p >/dev/null 2>&1 && { pm enable ${'$'}p >/dev/null 2>&1; continue; }
  pm install-existing --user 0 ${'$'}p >/dev/null 2>&1 || { n=${'$'}(ls ${'$'}d/*.apk | wc -l); [ ${'$'}n = 1 ] && pm install -r ${'$'}d/*.apk >/dev/null 2>&1 || pm install-multiple -r ${'$'}d/*.apk >/dev/null 2>&1; }
  echo "kuruldu: ${'$'}p"
done
for d in ${'$'}BK/apks/_themes/*; do p=${'$'}(basename ${'$'}d); [ -d ${'$'}d ] || continue; pm path ${'$'}p >/dev/null 2>&1 && continue
  n=${'$'}(ls ${'$'}d/*.apk 2>/dev/null | wc -l); [ ${'$'}n = 1 ] && pm install -r ${'$'}d/*.apk >/dev/null 2>&1 || pm install-multiple -r ${'$'}d/*.apk >/dev/null 2>&1
  echo "tema: ${'$'}p"
done
while IFS='=' read -r k v; do [ -n "${'$'}v" ] && [ "${'$'}v" != "null" ] && settings put system ${'$'}k "${'$'}v"; done < ${'$'}BK/_system/theme_keys.txt
for d in ${'$'}BK/*; do p=${'$'}(basename ${'$'}d); case ${'$'}p in apks|_system) continue;; esac; [ -d /data/data/${'$'}p ] || continue
  am force-stop ${'$'}p; u=${'$'}(stat -c %u /data/data/${'$'}p); cp -rf ${'$'}d/shared_prefs ${'$'}d/databases ${'$'}d/files ${'$'}d/no_backup /data/data/${'$'}p/ 2>/dev/null; chown -R ${'$'}u:${'$'}u /data/data/${'$'}p; restorecon -R /data/data/${'$'}p
done
echo geri-yuklendi
""".trimIndent())

/** Ekrandaki temalı ikonları A'ya al; böylece Samsung ikon paketi silinse de A hepsini uygular. */
suspend fun captureIcons(ctx: Context): Int = withContext(Dispatchers.IO) {
    val have = IconStore.list(ctx).keys
    var k = 0
    AppCache.load(ctx).forEach { a ->
        if (a.pkg !in have) runCatching { IconStore.saveBitmap(ctx, a.pkg, ctx.packageManager.getApplicationIcon(a.pkg).toBitmap(192, 192), "none"); k++ }
    }
    k
}

/** Samsung'u emekli et: tam yedek → Samsung'dan kapat → sil (hepsi geri alınabilir). */
@Composable
fun RetireCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cand = remember { retireCandidates(ctx) }
    var sel by remember { mutableStateOf(cand.map { it.first }.toSet()) }
    var out by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }

    fun run(label: String, cmd: String, after: (suspend () -> Unit)? = null) {
        if (busy) return
        busy = true; out = tr(label) + "…"
        scope.launch {
            val r = Root.exec(cmd)
            after?.invoke()
            out = (if (r.ok) "✓ " else "✗ ") + r.out.takeLast(900).ifBlank { r.err.take(300) }
            busy = false
        }
    }
    val pk = cand.map { it.first }.filter { it in sel }

    Label("Samsung'u emekli et")
    NCard {
        Hint("Sıra: 1) Tam yedek  2) Samsung'dan kapat  3) Sil. Silmek yedeği olmayan paketi atlar; tema ve ikon paketlerine dokunmaz. Veri (-k) kalır, hepsi geri yüklenebilir.")
        if (cand.isEmpty()) Hint("Silinebilecek Samsung modülü bulunamadı.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {}
        cand.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (p, n) -> Pill(n, p in sel) { sel = if (p in sel) sel - p else sel + p } }
            }
        }
        Spacer(Modifier.height(8.dp))
        NButton("1 · Tam yedek (APK + veri + tema + ayarlar)", Modifier.fillMaxWidth()) {
            if (pk.isNotEmpty()) run("Yedekleniyor", fullBackupScript(pk))
        }
        Spacer(Modifier.height(6.dp))
        NOutlined("2 · Samsung'dan kapat", Modifier.fillMaxWidth()) {
            if (pk.isNotEmpty()) run("Kapatılıyor", disableScript(pk))
        }
        Spacer(Modifier.height(6.dp))
        NOutlined("3 · Samsung'ları sil (${pk.size})", Modifier.fillMaxWidth()) { if (pk.isNotEmpty()) askDelete = true }
        Spacer(Modifier.height(6.dp))
        NOutlined("Geri aç / yedekten geri kur", Modifier.fillMaxWidth()) {
            run("Geri yükleniyor", enableScript(pk) + "; " + RETIRE_RESTORE)
        }
        if (out.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(out, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (askDelete) Confirm(
        "Samsung modülleri silinsin mi?",
        pk.joinToString("\n") { p -> "• " + (cand.firstOrNull { it.first == p }?.second ?: p) } +
            "\n\nÖnce yedek alınmış olmalı (yoksa atlanır). Ekrandaki ikonlar A'ya alınır; Samsung'un ikon/tema paketine dokunulmaz. Geri kurulabilir.",
        onYes = {
            run("Siliniyor", uninstallScript(pk)) {
                captureIcons(ctx); IconStore.refreshLauncher()
            }
        },
        onDismiss = { askDelete = false },
    )
}
