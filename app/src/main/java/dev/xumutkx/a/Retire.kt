package dev.xumutkx.a

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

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

/** Görünümü taşıyan modüller: SystemUI, launcher ya da tema servisine eklenti olarak yüklenirler; silinince o düzen de gider. */
val LOOK_MODULES = linkedMapOf(
    "com.samsung.android.themedesigner" to "İkonlarını A devralır.",
    "com.samsung.android.qstuner" to "Saat yerini ve ikon ayarlarını A devralır.",
    "com.samsung.android.app.homestar" to "Izgara, klasör, animasyon ve son uygulamaları A devralır.",
    "com.samsung.systemui.lockstar" to "Kilit ekranı parçaları A'da. Saati kilit ekranına uzun basıp ayarla.",
)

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

fun disableScript(pkgs: List<String>) = keepBar(pkgs.joinToString("; ") { "pm disable-user --user 0 $it; am force-stop $it" } + "; echo tamam")
fun enableScript(pkgs: List<String>) = Root.global((pkgs.map { "pm enable $it" } + "echo tamam").joinToString("; "))

/** Yedeği olmayanı asla silmez. -k: veriyi tutar, geri yüklemek kolay olur. */
// Gizli ikonlar ve saat konumu sistem ayarında durur; modül kapanırken/kalkarken silinirse geri yazılır.
private fun keepBar(body: String) = Root.global(
    "BL=\$(settings get secure icon_blacklist); CS=\$(settings get secure clock_seconds); " + body +
    "; sleep 3; [ \"\$BL\" != null ] && settings put secure icon_blacklist \"\$BL\"; [ \"\$CS\" != null ] && settings put secure clock_seconds \"\$CS\"; true"
)

fun uninstallScript(pkgs: List<String>) = keepBar(pkgs.joinToString("; ") {
    "if ls $RBK/apks/$it/*.apk >/dev/null 2>&1; then pm uninstall -k --user 0 $it >/dev/null 2>&1 && echo \"silindi: $it\" || echo \"silinemedi: $it\"; else echo \"ATLANDI (yedek yok): $it\"; fi"
})

/** Silinenleri yedekten geri kurar, ayarları ve tema anahtarlarını geri yazar. */
val RETIRE_RESTORE get() = Root.global("""
BK=$RBK; NEW=" "
for d in ${'$'}BK/apks/*; do p=${'$'}(basename ${'$'}d); [ "${'$'}p" = "_themes" ] && continue
  pm path ${'$'}p >/dev/null 2>&1 && { pm enable ${'$'}p >/dev/null 2>&1; continue; }
  pm install-existing --user 0 ${'$'}p >/dev/null 2>&1 || { n=${'$'}(ls ${'$'}d/*.apk | wc -l); [ ${'$'}n = 1 ] && pm install -r ${'$'}d/*.apk >/dev/null 2>&1 || pm install-multiple -r ${'$'}d/*.apk >/dev/null 2>&1; }
  NEW="${'$'}NEW${'$'}p "; echo "kuruldu: ${'$'}p"
done
for d in ${'$'}BK/apks/_themes/*; do p=${'$'}(basename ${'$'}d); [ -d ${'$'}d ] || continue; pm path ${'$'}p >/dev/null 2>&1 && continue
  n=${'$'}(ls ${'$'}d/*.apk 2>/dev/null | wc -l); [ ${'$'}n = 1 ] && pm install -r ${'$'}d/*.apk >/dev/null 2>&1 || pm install-multiple -r ${'$'}d/*.apk >/dev/null 2>&1
  echo "tema: ${'$'}p"
done
while IFS='=' read -r k v; do [ -n "${'$'}v" ] && [ "${'$'}v" != "null" ] && { c=${'$'}(settings get system ${'$'}k); [ -z "${'$'}c" ] || [ "${'$'}c" = "null" ]; } && settings put system ${'$'}k "${'$'}v"; done < ${'$'}BK/_system/theme_keys.txt
for d in ${'$'}BK/*; do p=${'$'}(basename ${'$'}d); case "${'$'}NEW" in *" ${'$'}p "*) ;; *) continue;; esac; [ -d /data/data/${'$'}p ] || continue
  am force-stop ${'$'}p; u=${'$'}(stat -c %u /data/data/${'$'}p); cp -rf ${'$'}d/shared_prefs ${'$'}d/databases ${'$'}d/files ${'$'}d/no_backup /data/data/${'$'}p/ 2>/dev/null; chown -R ${'$'}u:${'$'}u /data/data/${'$'}p; restorecon -R /data/data/${'$'}p
done
echo geri-yuklendi
""".trimIndent())

/** Ekrandaki temalı ikonları A'ya al; böylece Samsung ikon paketi silinse de A hepsini uygular. */
suspend fun captureIcons(ctx: Context): Int = withContext(Dispatchers.IO) {
    val have = IconStore.list(ctx).keys + IconSkip.get(ctx)
    var k = 0
    AppCache.load(ctx).forEach { a ->
        if (a.pkg !in have) runCatching { val d = ctx.packageManager.getApplicationIcon(a.pkg); if (!isDefaultIcon(ctx, d)) { IconStore.saveBitmap(ctx, a.pkg, d.toBitmap(192, 192), "none"); k++ } }
    }
    k
}

private fun mb(kb: Long) = if (kb < 1024) "$kb KB" else "%.1f MB".format(Locale.US, kb / 1024.0)

/** Satır: "paket apkKB veriKB". */
private fun sizeScript(pkgs: List<String>) = Root.global("for p in ${pkgs.joinToString(" ")}; do " +
    "a=\$(pm path \$p 2>/dev/null | sed 's/^package://' | while read f; do du -k \"\$f\" | cut -f1; done | awk '{s+=\$1} END {print s+0}'); " +
    "d=\$(du -sk /data/data/\$p /data/user_de/0/\$p 2>/dev/null | awk '{s+=\$1} END {print s+0}'); echo \"\$p \$a \$d\"; done; true")

/** Yedeği olan, kurulu olmayan ama verisi duran modüller. */
private val LEFTOVERS get() = Root.global("for x in $RBK/apks/com.*; do p=\$(basename \"\$x\"); [ -d \"\$x\" ] || continue; pm path \$p >/dev/null 2>&1 && continue; " +
    "[ -d /data/data/\$p ] || continue; echo \"\$p 0 \$(du -sk /data/data/\$p | cut -f1)\"; done; true")

private fun purgeScript(pkgs: List<String>) = Root.global(pkgs.filter { it.matches(Regex("com\\.samsung\\.[A-Za-z0-9_.]+")) }.joinToString("; ") {
    "if pm path $it >/dev/null 2>&1; then echo 'kurulu, atlandı: $it'; elif [ ! -d $RBK/$it ]; then echo 'yedek yok, atlandı: $it'; else pm uninstall $it >/dev/null 2>&1; rm -rf /data/user/0/$it /data/user_de/0/$it; echo 'temizlendi: $it'; fi"
} + "; true")

private fun parseSizes(o: String) = o.lines().mapNotNull { l ->
    val p = l.trim().split(' '); if (p.size == 3) p[0] to ((p[1].toLongOrNull() ?: 0L) to (p[2].toLongOrNull() ?: 0L)) else null
}.toMap()

@Composable
private fun ModuleRow(pkg: String, name: String, size: Pair<Long, Long>?, look: String?, on: Boolean, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val img = remember(pkg) { runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (img != null) Image(img, null, Modifier.size(40.dp)) else Spacer(Modifier.size(40.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.bodyLarge)
                if (look != null) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.Info, null, Modifier.size(16.dp), tint = NRed) }
            }
            Text(if (size == null) "…" else "APK ${mb(size.first)} · ${tr("veri")} ${mb(size.second)}", style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (look != null) Text(tr(look), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Checkbox(on, { onClick() }, colors = CheckboxDefaults.colors(checkedColor = NRed, checkmarkColor = Color.White))
    }
}

/** Samsung'u emekli et: tam yedek → Samsung'dan kapat → sil (hepsi geri alınabilir). */
@Composable
fun RetireCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var ver by remember { mutableIntStateOf(0) }
    val cand = remember(ver) { retireCandidates(ctx) }
    var sizes by remember { mutableStateOf<Map<String, Pair<Long, Long>>>(emptyMap()) }
    var left by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var askLeft by remember { mutableStateOf(false) }
    LaunchedEffect(ver) {
        sizes = parseSizes(Root.exec(sizeScript(cand.map { it.first })).out)
        left = parseSizes(Root.exec(LEFTOVERS).out).mapValues { it.value.second }.filterValues { it > 0 }
    }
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
            busy = false; ver++
        }
    }
    // Modül kapanmadan/silinmeden ÖNCE yaptığı işi A'ya alır; alınamazsa hiçbir şey yapılmaz
    suspend fun takeOver(list: List<String>): Boolean {
        if (list.any { it in LOOK_MODULES && it != "com.samsung.android.themedesigner" } && !HookState.anywhere(ctx)) {
            out = when (HookState.systemUi(ctx)) {
                HookState.Sui.GUARD_OFF -> tr("Durduruldu: SystemUI kancaları çökme koruması yüzünden kapalı. Kendini test et → Kancaları yeniden aç. Hiçbir şey değişmedi.")
                else -> tr("Durduruldu: LSPosed'da A açık değil ya da kapsamda Sistem kullanıcı arayüzü seçili değil. Seç, yeniden başlat. Hiçbir şey değişmedi.")
            }
            return false
        }
        busy = true; out = tr("Alınıyor…")
        try {
            if ("com.samsung.android.themedesigner" in list) {
                captureIcons(ctx)
                val have = IconStore.list(ctx).keys
                val apps = AppCache.load(ctx)
                if (apps.count { it.pkg in have } < apps.size * 0.7) {
                    out = tr("Durduruldu: ikonların çoğu alınamadı. Hiçbir şey değişmedi."); return false
                }
            }
            if ("com.samsung.android.app.homestar" in list) withContext(Dispatchers.IO) {
                importHomeUpOnce(ctx, true); importHomeUpMoreOnce(ctx, true)
            }
        } finally { busy = false }
        return true
    }
    val pk = cand.map { it.first }.filter { it in sel }

    Label("Samsung'u emekli et")
    NCard {
        Hint("Sıra: 1) Tam yedek  2) Samsung'dan kapat  3) Sil. Silmek yedeği olmayan paketi atlar; Veri (-k) kalır, hepsi geri yüklenebilir.")
        if (cand.isEmpty()) Hint("Silinebilecek Samsung modülü bulunamadı.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {}
        cand.sortedBy { it.first !in LOOK_MODULES }.forEach { (p, n) ->
            ModuleRow(p, n, sizes[p], LOOK_MODULES[p], p in sel) { sel = if (p in sel) sel - p else sel + p }
        }
        if (cand.any { it.first in LOOK_MODULES }) Hint("Kapatınca A devralır. Beğenmezsen Geri aç.")
        if (pk.isNotEmpty()) Text(tr("Seçili") + ": ${pk.size} · APK ${mb(pk.sumOf { sizes[it]?.first ?: 0L })} · " + tr("veri") + " ${mb(pk.sumOf { sizes[it]?.second ?: 0L })}", style = MonoStyle)
        Spacer(Modifier.height(8.dp))
        NButton("1 · Tam yedek (APK + veri + tema + ayarlar)", Modifier.fillMaxWidth()) {
            if (pk.isNotEmpty()) run("Yedekleniyor", fullBackupScript(pk))
        }
        Spacer(Modifier.height(6.dp))
        NOutlined("2 · Samsung'dan kapat", Modifier.fillMaxWidth()) {
            if (pk.isNotEmpty() && !busy) scope.launch {
                if (takeOver(pk)) run("Kapatılıyor", disableScript(pk)) { Root.exec(REFRESH_ONEUI) }
            }
        }
        Spacer(Modifier.height(6.dp))
        NOutlined(tr("3 · Seçilenleri sil") + " (${pk.size})", Modifier.fillMaxWidth()) { if (pk.isNotEmpty()) askDelete = true }
        Spacer(Modifier.height(6.dp))
        NOutlined("Geri aç / yedekten geri kur", Modifier.fillMaxWidth()) {
            run("Geri yükleniyor", enableScript(pk) + "; " + RETIRE_RESTORE)
        }
        if (left.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(tr("Silinenlerden kalan veri") + " · " + mb(left.values.sum()))
            left.forEach { (p, k) -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { Text(p.substringAfterLast('.'), Modifier.weight(1f), style = MonoStyle); Text(mb(k), style = MonoStyle) } }
            NOutlined("Kalan veriyi de sil", Modifier.fillMaxWidth()) { if (!busy) askLeft = true }
        }
        if (out.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(out, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (askLeft) Confirm("Kalan veri silinsin mi?", tr("Uygulama ayarları telefondan silinir; A yedeğindeki kopya kalır.") + "\n\n" + left.keys.joinToString("\n"), onYes = {
        askLeft = false; run("Siliniyor", purgeScript(left.keys.toList()))
    }, onDismiss = { askLeft = false })
    if (askDelete) Confirm(
        "Samsung modülleri silinsin mi?",
        pk.joinToString("\n") { p -> "• " + (cand.firstOrNull { it.first == p }?.second ?: p) } +
            pk.filter { it in LOOK_MODULES }.joinToString("") { "\n\n" + tr(LOOK_MODULES.getValue(it)) } +
            "\n\nÖnce yedek alınmış olmalı (yoksa atlanır). Geri kurulabilir.",
        onYes = {
            val theme = "com.samsung.android.themedesigner" in pk
            if (!busy) scope.launch {
                if (takeOver(pk)) run("Siliniyor", uninstallScript(pk)) {
                    if (theme) IconStore.refreshLauncher(ctx)
                    Root.exec(REFRESH_ONEUI)
                }
            }
        },
        onDismiss = { askDelete = false },
    )
}
