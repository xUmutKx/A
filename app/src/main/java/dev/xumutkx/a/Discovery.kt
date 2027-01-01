package dev.xumutkx.a

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val MODULE_PKG = Regex(
    "goodlock|qstuner|notilus|notistar|lockstar|clockface|multistar|navillera|navstar|homestar|pentastic|keyscafe|soundassistant|" +
        "themedesigner|themestar|themepark|wonderland|sidegesturepad|onehand|goodcatch|nicecatch|captureplugin|niceshot|routineplus|" +
        "galaxyregistry|displayassistant|cameraassistant|guardian|appbooster|edgetouch|edgelighting|dropship|hexnext|hexinstaller|oneuix"
)
private val MODULE_LABEL = Regex(
    "^(good lock|quickstar|notistar|lockstar|clockface|multistar|navstar|home up|pentastic|keys ?cafe|sound assistant|theme park|" +
        "wonderland|one hand operation.*|nice ?catch|nice ?shot|routines\\+|registar|display assistant|camera assistant|.*guardian|" +
        "good guardians|galaxy app booster|edge (lighting|touch).*|dropship|hex.*(themer|installer).*)$", RegexOption.IGNORE_CASE
)

/** Telefonda kurulu bütün Good Lock / tema modülleri: sabit liste + paket ya da uygulama adından bulunanlar. */
fun samsungApps(ctx: Context): List<Pair<String, String>> {
    val pm = ctx.packageManager
    val found = pm.getInstalledApplications(0).mapNotNull { a ->
        if (a.packageName == ctx.packageName) return@mapNotNull null
        val label = a.loadLabel(pm).toString()
        val known = SAMSUNG_PKGS.firstOrNull { it.first == a.packageName }
        // Theme Park'ın ürettiği tema paketleri modül değil
        if (known != null || ((MODULE_PKG.containsMatchIn(a.packageName) || MODULE_LABEL.matches(label.trim())) && ".theme." !in a.packageName))
            a.packageName to (known?.second ?: label) else null
    }
    return found.sortedBy { it.second.lowercase() }.ifEmpty { SAMSUNG_PKGS }
}

@Composable
private fun Grid(images: List<Pair<ImageBitmap, String?>>, mark: Set<Int> = emptySet(), onTap: ((Int) -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        images.chunked(6).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { c, (img, name) ->
                    val idx = r * 6 + c
                    Column(Modifier.weight(1f).then(if (onTap != null) Modifier.clickable { onTap(idx) } else Modifier), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box { Image(img, name, Modifier.size(42.dp)); if (idx in mark) Box(Modifier.size(8.dp).align(Alignment.TopEnd).background(NRed, CircleShape)) }
                        if (name != null) Text(name, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Uygulanan tema / ikon paketi, kurulu paketler ve telefondaki ikonların şu anki hali. */
@Composable
fun ThemeInventory() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var packs by remember { mutableStateOf<List<PackInfo>?>(null) }
    var icons by remember { mutableStateOf<List<Pair<ImageBitmap, String?>>?>(null) }
    var iconPkgs by remember { mutableStateOf<List<String>>(emptyList()) }
    var edit by remember { mutableStateOf<Pair<String, String>?>(null) }
    var overs by remember { mutableStateOf(IconStore.list(ctx).keys) }
    var capMsg by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    var all by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { packs = IconPacks.list(ctx) }
    // A'nın değiştirdikleri A'daki haliyle: PackageManager bu süreçte hâlâ sistemdeki ikonu verir
    fun loadIcons() = scope.launch {
        val apps = AppCache.load(ctx)
        val rows = withContext(Dispatchers.IO) {
            val mine = IconStore.list(ctx).keys
            apps.mapNotNull { a -> runCatching {
                val b = (if (a.pkg in mine) IconStore.preview(ctx, a.pkg) else null) ?: ctx.packageManager.getApplicationIcon(a.pkg).toBitmap(128, 128)
                Triple(b.asImageBitmap(), a.label as String?, a.pkg)
            }.getOrNull() }
        }
        iconPkgs = rows.map { it.third }
        icons = rows.map { it.first to it.second }
    }
    fun changed() { overs = IconStore.list(ctx).keys; if (icons != null) loadIcons(); scope.launch { packs = IconPacks.list(ctx) } }

    Label("Tema ve ikon paketim")
    NCard {
        val l = packs
        if (l == null) Hint("Kontrol ediliyor…")
        else if (l.isEmpty()) Hint("Kurulu tema ya da ikon paketi bulunamadı.")
        l?.forEach { p ->
            SettingRow(p.label, when (p.kind) {
                PackInfo.Kind.SAVED -> if (p.active) "Theme Park paketin · uygulanan · düzenle" else "Theme Park paketin · düzenle"
                PackInfo.Kind.FILES -> if (!p.active) "Silinmiş paketin yedeği · düzenle" else "Theme Park · uygulanan ikonlar · düzenle"
                PackInfo.Kind.OWN -> "Theme Park'taki gibi sıfırdan paket yap"
                PackInfo.Kind.LAUNCHER -> "Launcher ikon paketi · düzenle"
                else -> if (p.active) "Aktif ikon paketi · düzenle" else "Galaxy Themes paketi · düzenle" },
                if (p.active) Icons.Rounded.CheckCircle else Icons.Rounded.Palette, onClick = { open = p.id })
        }
        NButton("Tüm uygulama ikonları", Modifier.fillMaxWidth()) { all = true }
        Hint("Launcher'da ikonu olmayan, son uygulamalarda ya da bildirimde çıkan uygulamalar dahil.")
        if (capMsg.isNotBlank() && icons == null) Text(capMsg, style = MonoStyle, color = NRed)
        NOutlined(if (icons == null) "İkonlarımın şu anki halini göster" else "Gizle", Modifier.fillMaxWidth()) {
            if (icons != null) icons = null else loadIcons()
        }
        if (icons != null) {
            Spacer(Modifier.height(6.dp))
            Hint("Bir ikona dokun: değiştir, efekt ver (nabız, zıplama, dönme…) ya da GIF/WebP ile hareketli yap. Kırmızı nokta: A değiştirmiş.")
            NOutlined("Şu anki (temalı) ikonları A'ya al", Modifier.fillMaxWidth()) {
                scope.launch {
                    capMsg = tr("Alınıyor…")
                    val n = withContext(Dispatchers.IO) {
                        var k = 0
                        val have = IconStore.list(ctx).keys
                        iconPkgs.forEach { p -> if (p !in have) runCatching {
                            val d = ctx.packageManager.getApplicationIcon(p)
                            if (!isDefaultIcon(ctx, d)) { IconStore.saveBitmap(ctx, p, d.toBitmap(192, 192), "none"); k++ } } }
                        k
                    }
                    changed()
                    IconStore.refreshLauncher(ctx)
                    capMsg = tr("A'ya alındı: ") + n + tr(" ikon. Samsung ikon paketini silsen de bunlar kalır.")
                }
            }
            if (overs.isNotEmpty()) NOutlined(tr("A'nın tüm ikon değişikliklerini sıfırla") + " (${overs.size})", Modifier.fillMaxWidth()) {
                IconStore.clearAll(ctx); changed(); scope.launch { IconStore.refreshLauncher(ctx) }
            }
            if (capMsg.isNotBlank()) Text(capMsg, style = MonoStyle, color = NRed)
        }
        icons?.let { l ->
            Spacer(Modifier.height(8.dp))
            val marks = l.indices.filter { iconPkgs.getOrNull(it) in overs }.toSet()
            Grid(l, marks) { i -> iconPkgs.getOrNull(i)?.let { edit = it to (l[i].second ?: it) } }
        }
        if (all) AllAppIcons { all = false; changed() }
        open?.let { id -> packs?.firstOrNull { it.id == id }?.let { p -> PackEditor(p) { open = null; changed() } } }
        edit?.let { (p, n) -> IconEditDialog(p, n, { edit = null }, { changed() }) }
    }
}
