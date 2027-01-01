package dev.xumutkx.a

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SHOW_FIRST = listOf("com.samsung.android.dialer", "com.google.android.dialer", "com.sec.android.app.camera", "com.sec.android.gallery3d", "com.android.settings",
    "com.whatsapp", "com.sec.android.app.myfiles", "com.samsung.android.messaging", "com.google.android.youtube", "com.instagram.android", "com.android.chrome", "com.android.vending")

private fun canDelete(p: PackInfo) = p.kind == PackInfo.Kind.SAVED || p.kind == PackInfo.Kind.LAUNCHER || p.id == "@tplast"

/** İkon paketleri: her satırda 7 ikonluk önizleme; sağdan tek tek ya da seçerek toplu silme. */
@Composable
fun PackList(packs: List<PackInfo>, onOpen: (PackInfo) -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pick by remember { mutableStateOf(false) }
    var sel by remember(packs) { mutableStateOf(emptySet<String>()) }
    var ask by remember { mutableStateOf<List<PackInfo>>(emptyList()) }
    val mine = packs.filter { it.kind == PackInfo.Kind.SAVED }
    if (packs.any(::canDelete)) PillRow {
        Pill(if (pick) "Bitti" else "Seç", pick) { pick = !pick; sel = emptySet() }
        // packs yeniden eskiye sıralı gelir; uygulanan ve en yeni kayıt kalır
        if (pick && mine.size > 1) Pill("Eskileri seç") { val newest = mine.maxByOrNull { it.time }?.id; sel = mine.filter { !it.active && it.id != newest }.map { it.id }.toSet() }
        if (sel.isNotEmpty()) Pill(tr("Seçilenleri sil") + " (${sel.size})", true, icon = Icons.Rounded.Delete) { ask = packs.filter { it.id in sel } }
    }
    packs.forEach { p -> key(p.id) {
        val del = canDelete(p)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { if (!pick) onOpen(p) else if (del) sel = if (p.id in sel) sel - p.id else sel + p.id }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (pick) Checkbox(p.id in sel, { if (del) sel = if (it) sel + p.id else sel - p.id }, enabled = del, colors = CheckboxDefaults.colors(checkedColor = NRed))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.label, Modifier.weight(1f, false), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (p.active) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.CheckCircle, tr("Uygulanan"), Modifier.size(16.dp), tint = NRed) }
                }
                val date = if (p.time > 0) " · " + java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale(if (L.en) "en" else "tr")).format(java.util.Date(p.time * 1000)) else ""
                Text(tr(when (p.kind) {
                    PackInfo.Kind.SAVED -> "Theme Park paketin"
                    PackInfo.Kind.FILES -> if (p.active) "Theme Park · uygulanan ikonlar" else "Silinmiş paketin yedeği"
                    PackInfo.Kind.OWN -> "Theme Park'taki gibi sıfırdan paket yap"
                    PackInfo.Kind.LAUNCHER -> "Launcher ikon paketi"
                    else -> if (p.active) "Aktif ikon paketi" else "Galaxy Themes paketi" }) + date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val icons by produceState<List<Bitmap>>(emptyList(), p) {
                    value = withContext(Dispatchers.IO) {
                        val d = IconPacks.load(ctx, p); val own = d.items.filter { it.pkgs.isNotEmpty() }
                        (SHOW_FIRST.mapNotNull { d.forPkg(it) } + own + d.items.take(20)).distinct().asSequence().mapNotNull { it.bitmap() }.take(7).toList()
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).height(34.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    icons.forEach { b -> Image(remember(b) { b.asImageBitmap() }, null, Modifier.size(34.dp)) }
                }
            }
            if (del && !pick) IconButton({ ask = listOf(p) }) { Icon(Icons.Rounded.Delete, tr("Sil"), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    } }
    if (ask.isNotEmpty()) { val l = ask
        Confirm(if (l.size == 1) "Paket silinsin mi?" else "Paketler silinsin mi?",
            l.joinToString("\n") { "• " + it.label } + "\n\n" + tr("Theme Park'taki kayıt ve A'daki yedeği kalıcı silinir, launcher paketleri kaldırılır. Ekrandaki ikonların değişmez."),
            onYes = { scope.launch { ThemeApply.deletePacks(ctx, l); pick = false; onChanged() } }, onDismiss = { ask = emptyList() })
    }
}
