package dev.xumutkx.a

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Paket düzenlemesi: base bütün ikonlara, own tek tek düzenlenenlere. Değiştirilen resimler aynı klasörde <paket>.png.
 * Kaydedildiği için paket sonra kaldığı yerden yeniden düzenlenebilir; orijinal paket hiç değişmez.
 */
private class PackEdit(val base: Design?, val own: Map<String, Design>, val rest: Boolean, val fit: Boolean)

private fun editDir(ctx: Context, id: String) = File(ctx.filesDir, "packedit/" + id.map { if (it.isLetterOrDigit() || it == '.') it else '_' }.joinToString("") + "-" + Integer.toHexString(id.hashCode()))

internal fun dropEdit(ctx: Context, id: String) { editDir(ctx, id).deleteRecursively() }

private fun readEdit(ctx: Context, id: String): PackEdit = runCatching {
    val o = JSONObject(File(editDir(ctx, id), "edit.json").readText()); val m = o.getJSONObject("own")
    PackEdit(Design.decode(o.getString("base")), m.keys().asSequence().mapNotNull { k -> Design.decode(m.getString(k))?.let { k to it } }.toMap(), o.optBoolean("rest", true), o.optBoolean("fit2", true))
}.getOrDefault(PackEdit(null, emptyMap(), true, true))

private fun writeEdit(ctx: Context, id: String, e: PackEdit) {
    val d = editDir(ctx, id).apply { mkdirs() }
    File(d, "edit.json").writeText(JSONObject().put("base", e.base?.encode() ?: "").put("rest", e.rest).put("fit2", e.fit).put("own", JSONObject(e.own.mapValues { it.value.encode() })).toString())
}

private class EditApp(val pkg: String, val label: String, val item: PackItem?, val launcher: Boolean, val secure: Boolean = false)

/** İkonun son hali. own: bu ikona özel düzenleme; yoksa paketin düzenlemesi, ikonun kayıtlı rengi/efekti korunarak. */
private fun renderApp(ctx: Context, app: EditApp, data: PackData, base: Design, own: Design?, swap: File?, size: Int = 192, fit: Boolean = false): Bitmap? = runCatching {
    // fit: pakette olup görünüme uymayan (renkli kalan) ikon, pakette yokmuş gibi temaya uydurulur
    val a = if (fit && swap == null && app.item != null && !data.fits(app.item)) EditApp(app.pkg, app.label, null, app.launcher) else app
    // Boyları eşitle: elle konum, boy ya da efekt verilmiş ikona dokunma
    val st = data.style?.takeIf { it.mono && fit && data.d0.fx == "none" && (own == null || own.copy(shape = "orig", plate = 0, plate2 = 0, rim = 0, depth = false) == Design(rimW = own.rimW, angle = own.angle, c1 = own.c1, c2 = own.c2, power = own.power, light = own.light, flat = own.flat)) }
    val ready = if (st == null) null else if (swap != null) BitmapFactory.decodeFile(swap.path)?.takeIf { st.fits(it) } else a.item?.bitmap()
    val even = ready?.let { st!!.resize(it, data.tray) }
    if (swap != null && even == null) return BitmapFactory.decodeFile(swap.path)?.let { applyDesign(it, own ?: base, size) }
    if (even == null && own == null && base == data.d0) a.item?.bitmap()?.let { return Bitmap.createScaledBitmap(it, size, size, true) } // dokunulmadı: paketteki haliyle
    val l = even ?: (if (a.item != null) a.item.layers() else IconPacks.trayLayers(ctx, a.pkg, data))
        ?: return a.item?.bitmap()?.let { applyDesign(it, own ?: base, size) }
    val d = own ?: run {
        var x = base
        if (base.fx == data.d0.fx && base == base.withFx(data.d0)) x = x.withFx(l.d0)
        if (base.tint == data.d0.tint) x = x.copy(tint = l.d0.tint)
        if (base.shape == "orig") x = x.copy(shape = l.d0.shape)
        x
    }
    renderLayers(l, d, size)
}.getOrNull()

/** Theme Park'ın "ikon paketi" ekranının karşılığı: canlı önizleme, hepsine birden düzenleme, ikona dokununca tek tek. */
@Composable
fun PackEditor(pack: PackInfo, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val start = remember { readEdit(ctx, pack.id) }
    var base by remember { mutableStateOf<Design?>(null) }
    var own by remember { mutableStateOf(start.own) }
    var rest by remember { mutableStateOf(start.rest) }
    var fit by remember { mutableStateOf(start.fit) }
    var show by remember { mutableStateOf("Tümü") }
    var swapVer by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf<PackData?>(null) }
    var apps by remember { mutableStateOf<List<EditApp>?>(null) }
    var q by remember { mutableStateOf("") }
    var one by remember { mutableStateOf<EditApp?>(null) }
    var panel by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var ver by remember { mutableIntStateOf(0) }
    var skip by remember { mutableStateOf(IconSkip.get(ctx)) }
    val swaps = remember(swapVer) { editDir(ctx, pack.id).listFiles { f -> f.extension == "png" }.orEmpty().associateBy { it.nameWithoutExtension } }

    LaunchedEffect(ver) {
        apps = null; data = null
        val d = IconPacks.load(ctx, pack)
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val la = pm.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER), 0).map { it.activityInfo.packageName }.toSet()
            val sf = SecureFolder.load(ctx)
            IconPacks.loadDonors(ctx, pack.id)
            d.style
            // ikonu olan her paket: dosya seçici, WebUI, yükleyici gibi launcher'da görünmeyenler de
            (pm.getInstalledApplications(0) + sf.mapNotNull { SecureFolder.info(it) }).distinctBy { it.packageName }.filter { it.icon != 0 || it.packageName in la || d.forPkg(it.packageName) != null }
                .parallelStream().map { EditApp(it.packageName, it.loadLabel(pm).toString(), d.forPkg(it.packageName), it.packageName in la, it.packageName in sf) }.toArray().map { it as EditApp }
                .sortedWith(compareByDescending<EditApp> { it.launcher }.thenByDescending { it.item != null }.thenBy { it.label.lowercase() })
        }
        if (base == null) base = start.base ?: d.d0
        data = d
    }
    val d = data; val b = base
    fun keep() = b?.let { writeEdit(ctx, pack.id, PackEdit(it, own, rest, fit)) }
    val list = remember(apps, q, rest, swaps, show, skip) { apps.orEmpty().filter { a -> (when (show) { "Ana ekran" -> a.launcher; "Sistem ve gizli" -> !a.launcher; "Secure Folder" -> a.secure; "Pakette yok" -> a.item == null; "Dokunulmayan" -> a.pkg in skip; else -> true }) && (rest || a.item != null || a.pkg in swaps || a.pkg in skip) && (q.isBlank() || a.label.contains(q, true) || a.pkg.contains(q, true)) } }

    FullDialog(pack.label, q, "Uygulama ara…", { q = it }, { keep(); onDismiss() }, { IconPacks.forget(); ver++ }) {
        if (d == null || b == null) { LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp), color = NRed, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest); return@FullDialog }
        if (d.items.isEmpty()) Hint("Bu pakette gösterilebilir ikon yok.")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf("Tümü", "Ana ekran", "Sistem ve gizli", "Pakette yok", "Dokunulmayan") + if (apps.orEmpty().any { it.secure }) listOf("Secure Folder") else emptyList()).forEach { m -> Pill(m, show == m) { show = m } }
        }
        if (show == "Secure Folder") Hint("Ana tarafta da kurulu olan uygulamanın ikonu iki tarafta aynıdır.")
        LazyVerticalGrid(GridCells.Adaptive(66.dp), Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
            items(list, key = { it.pkg }) { a ->
                val img by produceState<Bitmap?>(null, a, b, own[a.pkg], swaps[a.pkg], fit, a.pkg in skip) { withContext(Dispatchers.Default) { if (a.pkg in skip) iconLayer(ctx, a.pkg, "orig") else renderApp(ctx, a, d, b, own[a.pkg], swaps[a.pkg], 128, fit) }?.let { value = it } }
                Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { one = a }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(52.dp)) {
                        img?.let { i -> Image(remember(i) { i.asImageBitmap() }, a.label, Modifier.fillMaxSize()) }
                        if (a.pkg in skip) Icon(Icons.Rounded.Block, tr("Dokunulmayan"), Modifier.size(16.dp).align(Alignment.TopEnd).background(MaterialTheme.colorScheme.background, CircleShape), tint = NRed)
                        else if (a.pkg in own || a.pkg in swaps) Box(Modifier.size(8.dp).align(Alignment.TopEnd).background(NRed, CircleShape))
                    }
                    Text(a.label, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        // Arama yazılırken alttaki kumanda kapanır: sonuçlar arama kutusunun hemen altında, klavyenin üstünde kalsın
        val typing = q.isNotBlank() || WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
        if (!typing) NOutlined(if (panel) "Düzenlemeyi gizle" else "Tüm ikonları düzenle", Modifier.fillMaxWidth()) { panel = !panel }
        if (panel && !typing) Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Hint("Aşağısı bütün ikonlara uygulanır. Tek ikon için ona dokun.")
            DesignControls(b, d.d0) { base = it }
            PillRow {
                Pill("Pakette olmayanlar da", rest) { rest = !rest }
                Pill("Uymayanları temaya uydur", fit) { fit = !fit }
                if (own.isNotEmpty() || swaps.isNotEmpty()) Pill("Tek tek düzenlenenleri sıfırla") { own = emptyMap(); swaps.values.forEach { it.delete() }; swapVer++ }
            }
        }
        if (msg.isNotBlank() && !typing) Text(msg, style = MonoStyle, color = NRed)
        if (!typing) NButton(if (busy) "…" else "UYGULA", Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            if (!busy) scope.launch {
                busy = true; msg = tr("Uygulanıyor…"); keep(); LastDesign.d = b
                val todo = apps.orEmpty().filter { it.pkg !in skip && (rest || it.item != null || it.pkg in swaps) }.associateBy { it.pkg }
                val done = withContext(Dispatchers.Default) {
                    val k = java.util.concurrent.atomic.AtomicInteger()
                    IconStore.saveAll(ctx, todo.keys.toList()) { p -> val i = k.incrementAndGet(); if (i % 10 == 0) msg = tr("Hazırlanıyor") + " $i/${todo.size}"; renderApp(ctx, todo.getValue(p), d, b, own[p], swaps[p], 192, fit) }
                }
                msg = tr("Sisteme yazılıyor…"); withContext(Dispatchers.IO) { IconSkip.clean(ctx) }
                val n = IconStore.refreshLauncher(ctx, true)
                msg = if (n != null) tr("Uygulandı") + ": $n" else tr("Sisteme yazılamadı. İkonlar yalnızca LSPosed'da A açıksa görünür.")
                android.widget.Toast.makeText(ctx.applicationContext, msg, android.widget.Toast.LENGTH_LONG).show()
                val home = done.filter { todo.getValue(it).launcher }.toSet(); val self = pack.label.endsWith(" A")
                ThemeApply.saveLater(ctx.applicationContext, pack, home) { copy ->
                    if (copy != null && self) dropEdit(ctx, pack.id) // kayıt artık bu halde; düzenleme iki kez binmesin
                    if (copy != null) { msg = tr("Uygulandı") + ": $n · Theme Park: $copy"; IconPacks.forget() }
                }
                busy = false
                if (self && pack.kind == PackInfo.Kind.SAVED) onDismiss()
            }
        }
    }
    one?.let { a ->
        if (d != null && b != null) OneIcon(ctx, a, d, b, own[a.pkg], swaps[a.pkg], fit, onDismiss = { one = null },
            skip = a.pkg in skip, onSkip = { on -> skip = if (on) skip + a.pkg else skip - a.pkg; IconSkip.set(ctx, skip) },
            onSwap = { bmp -> File(editDir(ctx, pack.id).apply { mkdirs() }, a.pkg + ".png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }; swapVer++ },
            onReset = { swaps[a.pkg]?.delete(); swapVer++; own = own - a.pkg; one = null }) { n -> own = own + (a.pkg to n); one = null }
    }
}

/** Paketin içindeki tek ikon: kendi konumu, şekli, rengi, efekti ya da başka bir resim. */
@Composable
private fun OneIcon(ctx: Context, a: EditApp, data: PackData, base: Design, own: Design?, swap: File?, fit: Boolean, skip: Boolean, onSkip: (Boolean) -> Unit, onDismiss: () -> Unit, onSwap: (Bitmap) -> Unit, onReset: () -> Unit, onSave: (Design) -> Unit) {
    val first = remember(a) { mutableStateOf(own) }
    var design by remember(a) { mutableStateOf(own ?: base) }
    var pick by remember { mutableStateOf(false) }
    LaunchedEffect(a) {
        // ikonun pakette kayıtlı rengi / efekti başlangıç olsun
        if (first.value == null && swap == null) withContext(Dispatchers.Default) { runCatching { a.item?.layers()?.d0 }.getOrNull() }?.let { l ->
            if (base == data.d0) design = design.withFx(l).copy(tint = l.tint, shape = if (design.shape == "orig") l.shape else design.shape)
        }
    }
    val img by produceState<Bitmap?>(null, design, swap, swap?.lastModified(), skip) { withContext(Dispatchers.Default) { if (skip) iconLayer(ctx, a.pkg, "orig") else renderApp(ctx, a, data, base, design, swap, 192, fit) }?.let { value = it } }
    AlertDialog(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, title = { Text(a.label, fontFamily = Mono, maxLines = 1) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth().height(120.dp).pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val side = 96.dp.toPx()
                        design = design.copy(x = (design.x + pan.x / side).coerceIn(-0.5f, 0.5f), y = (design.y + pan.y / side).coerceIn(-0.5f, 0.5f), scale = (design.scale * zoom).coerceIn(0.3f, 1.8f))
                    }
                }, Alignment.Center) { img?.let { i -> Image(remember(i) { i.asImageBitmap() }, a.label, Modifier.size(96.dp)) } }
                SwitchRow("Bu ikona dokunma", tr("Uygulama kendi ikonuyla kalır. UYGULA'ya basınca geçerli olur."), skip, Icons.Rounded.Block, onSkip)
                if (skip) return@Column
                if (a.pkg == SECURE_FOLDER) SecureFolderHint()
                NOutlined("Başka ikon seç", Modifier.fillMaxWidth()) { pick = true }
                DesignControls(design, base) { design = it }
                if (own != null || swap != null) NOutlined("Pakete uydur", Modifier.fillMaxWidth()) { onReset() }
            }
        },
        confirmButton = { TextButton({ if (skip) onDismiss() else onSave(design) }) { Text(tr("TAMAM"), color = NRed, fontFamily = Mono) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("VAZGEÇ"), color = MaterialTheme.colorScheme.onSurface, fontFamily = Mono) } })
    if (pick) PackPicker(a.pkg, a.label, onDismiss = { pick = false }) { b -> onSwap(b); pick = false }
}

/** One UI 8'den beri Secure Folder ikonunu kendi içinde saklar; paketteki ikon ancak orada sıfırlanınca görünür. */
@Composable
fun SecureFolderHint() {
    val ctx = LocalContext.current
    Hint("Secure Folder kendi ikonunu ayrıca saklar. UYGULA'dan sonra: Secure Folder → ⋮ → Özelleştir → Sıfırla → Kaydet. Verilerin silinmez, yalnızca ad ve ikon sıfırlanır.")
    NOutlined("Secure Folder'ı aç", Modifier.fillMaxWidth()) { runCatching { ctx.startActivity(ctx.packageManager.getLaunchIntentForPackage(SECURE_FOLDER)!!) } }
}
