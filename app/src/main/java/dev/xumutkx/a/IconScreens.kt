package dev.xumutkx.a

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tam ekran pencere: başlık, arama ve içerik. */
@Composable
internal fun FullDialog(title: String, q: String, hint: String, onQ: (String) -> Unit, onDismiss: () -> Unit, onRefresh: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // Pencere durum çubuğunun altından başlayıp ekran boyunda ölçülüyordu, alttaki düğme taşıyordu: tam ekran yap
        val view = LocalView.current; val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { w ->
                @Suppress("DEPRECATION") w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                w.setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT, android.view.WindowManager.LayoutParams.MATCH_PARENT)
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    w.attributes = w.attributes.apply { fitInsetsTypes = 0; layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }
                    val bars = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                    w.insetsController?.setSystemBarsAppearance(if (light) bars else 0, bars)
                }
            }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), fontFamily = Mono, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onRefresh) { Icon(Icons.Rounded.Refresh, tr("Yenile")) }
                    IconButton(onDismiss) { Icon(Icons.Rounded.Close, tr("Kapat")) }
                }
                OutlinedTextField(q, onQ, Modifier.fillMaxWidth(), placeholder = { Text(tr(hint)) }, singleLine = true, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    colors = nFieldColors(), textStyle = MonoStyle, shape = RoundedCornerShape(18.dp))
                content()
            }
        }
    }
}

@Composable
private fun PackCell(item: PackItem, onPick: (Bitmap) -> Unit) {
    val img by produceState<Bitmap?>(null, item) { value = withContext(Dispatchers.IO) { item.bitmap() } }
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { img?.let { onPick(it.copy(Bitmap.Config.ARGB_8888, false)) } }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(52.dp)) { img?.let { b -> Image(remember(b) { b.asImageBitmap() }, item.label, Modifier.fillMaxSize()) } }
        Text(item.label, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

private object PickerState { var pack: String? = null }

/**
 * İkon paketi seçici: telefondaki bütün paketler, arama, kaydırma. pkg verilirse o uygulamaya uyan ikonlar en üstte.
 */
@Composable
fun PackPicker(pkg: String?, title: String, onDismiss: () -> Unit, onPick: (Bitmap) -> Unit) {
    val ctx = LocalContext.current
    var packs by remember { mutableStateOf<List<PackInfo>?>(null) }
    var sel by remember { mutableStateOf<PackInfo?>(null) }
    var q by remember { mutableStateOf("") }
    var ver by remember { mutableIntStateOf(0) }
    LaunchedEffect(ver) {
        packs = null
        val l = IconPacks.list(ctx); packs = l
        sel = l.firstOrNull { it.id == PickerState.pack } ?: l.firstOrNull()
    }
    val data by produceState<PackData?>(null, sel, ver) { value = null; value = sel?.let { IconPacks.load(ctx, it) } }
    val tray by produceState<Bitmap?>(null, data, pkg) {
        value = null
        val d = data; if (d != null && pkg != null && d.forPkg(pkg) == null) value = withContext(Dispatchers.IO) { IconPacks.onTray(ctx, pkg, d) }
    }
    val words = remember(title, pkg) { (title.lowercase().split(' ') + pkg?.substringAfterLast('.').orEmpty()).filter { it.length >= 3 }.distinct() }
    val d = data
    val match = remember(d, q) { if (d == null || q.isNotBlank() || pkg == null) emptyList() else d.items.filter { i -> pkg in i.pkgs || words.any { it in i.name.lowercase() } }.sortedByDescending { pkg in it.pkgs }.take(20) }
    val list = remember(d, q) { d?.items.orEmpty().filter { i -> q.isBlank() || i.label.contains(q, true) || i.name.contains(q, true) || i.pkgs.any { it.contains(q, true) } } }

    FullDialog(title, q, "İkon ara…", { q = it }, onDismiss, { IconPacks.forget(); ver++ }) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            packs.orEmpty().forEach { p -> Pill((if (p.active) "● " else "") + p.label, sel?.id == p.id) { sel = p; PickerState.pack = p.id } }
        }
        if (packs == null || (d == null && sel != null)) LinearProgressIndicator(Modifier.fillMaxWidth(), color = NRed, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        if (packs?.isEmpty() == true) Hint("Telefonda ikon paketi bulunamadı. Theme Park paketleri için root izni gerekir.")
        if (d != null && d.items.isEmpty()) Hint("Bu pakette gösterilebilir ikon yok.")
        LazyVerticalGrid(GridCells.Adaptive(66.dp), Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (match.isNotEmpty() || (tray != null && q.isBlank())) {
                item(span = { GridItemSpan(maxLineSpan) }) { Label("Önerilen") }
                tray?.let { t -> if (q.isBlank()) item { PackCell(remember(t) { PackItem("tray", emptySet(), tr("Paket zemini"), "tray/${sel?.id}/$pkg", load = { t }) }, onPick) } }
                items(match) { PackCell(it, onPick) }
                item(span = { GridItemSpan(maxLineSpan) }) { Label(tr("Tümü") + " (${list.size})") }
            }
            items(list) { PackCell(it, onPick) }
        }
    }
}

private class IconApp(val pkg: String, val label: String, val launcher: Boolean, val secure: Boolean)

/** Bildirimi ya da son uygulamalarda kartı olan paketler (root). */
private suspend fun seenPackages(): Pair<Set<String>, Set<String>> {
    val n = HashSet<String>(); val r = HashSet<String>()
    val np = Regex("""(?:\bpkg=|AppSettings: )([A-Za-z][\w.]+)"""); val rp = Regex("""(?:cmp=|realActivity=\{?|baseActivity=(?:ComponentInfo)?\{?)([A-Za-z][\w.]+)/""")
    Root.lines("dumpsys notification") { l -> np.findAll(l).forEach { n += it.groupValues[1] } }
    Root.lines("dumpsys activity recents") { l -> rp.findAll(l).forEach { r += it.groupValues[1] } }
    return n to r
}

/** Yüklü bütün paketler: launcher ikonu olmayan, ama son uygulamalarda ya da bildirimde görünenler dahil. */
@Composable
fun AllAppIcons(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("İkonu olmayan") }
    var ver by remember { mutableIntStateOf(0) }
    var overs by remember { mutableStateOf(IconStore.list(ctx)) }
    var edit by remember { mutableStateOf<IconApp?>(null) }
    val apps by produceState<List<IconApp>?>(null, ver) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val la = pm.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER), 0).map { it.activityInfo.packageName }.toSet()
            val sf = SecureFolder.load(ctx)
            (pm.getInstalledApplications(0) + sf.mapNotNull { SecureFolder.info(it) }).distinctBy { it.packageName }.map { a: ApplicationInfo -> IconApp(a.packageName, a.loadLabel(pm).toString(), a.packageName in la, a.packageName in sf) }.sortedBy { it.label.lowercase() }
        }
    }
    val seen by produceState<Pair<Set<String>, Set<String>>?>(null, ver) { value = seenPackages() }
    val list = remember(apps, seen, mode, q, overs) {
        apps.orEmpty().filter { a ->
            (when (mode) {
                "İkonu olmayan" -> !a.launcher
                "Bildirim" -> seen?.first?.contains(a.pkg) == true
                "Son kullanılan" -> seen?.second?.contains(a.pkg) == true
                "Değiştirilen" -> a.pkg in overs
                "Secure Folder" -> a.secure
                else -> true
            }) && (q.isBlank() || a.label.contains(q, true) || a.pkg.contains(q, true))
        }
    }
    FullDialog(tr("Tüm uygulama ikonları"), q, "Uygulama ara…", { q = it }, onDismiss, { ver++ }) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("İkonu olmayan", "Bildirim", "Son kullanılan", "Değiştirilen", "Secure Folder", "Tümü").forEach { m -> Pill(m, mode == m) { mode = m } }
        }
        if (apps == null || (seen == null && (mode == "Bildirim" || mode == "Son kullanılan"))) LinearProgressIndicator(Modifier.fillMaxWidth(), color = NRed, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Hint("Dokun, paketten ikon seç, düzenle, uygula. Son uygulamalar, bildirimler ve Ayarlar'da görünür. Eski bildirim ikonu kalırsa SystemUI'ı yenile.")
                NOutlined("SystemUI yenile", Modifier.fillMaxWidth()) { scope.launch { Root.exec(REFRESH_ONEUI) } }
                Spacer(Modifier.height(6.dp))
            }
            items(list, key = { it.pkg }) { a ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { edit = a }.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val mine by produceState<ImageBitmap?>(null, a.pkg, overs) {
                        value = if (a.pkg !in overs) (if (SecureFolder.info(a.pkg) == null) null else withContext(Dispatchers.IO) { iconLayer(ctx, a.pkg, "orig")?.asImageBitmap() }) else withContext(Dispatchers.IO) { IconStore.bytes(ctx, a.pkg)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap() }
                    }
                    val im = mine
                    if (im != null) Image(im, null, Modifier.size(36.dp)) else AppIcon(a.pkg)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(a.pkg, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (a.pkg in overs) Box(Modifier.size(8.dp).background(NRed, CircleShape))
                }
            }
        }
    }
    edit?.let { a -> IconEditDialog(a.pkg, a.label, { edit = null }, { overs = IconStore.list(ctx) }) }
}
