package dev.xumutkx.a

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Display Assistant + Sound Assistant: uygulama başına kurallar. */
@Composable
fun RulesScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    var apps by remember { mutableStateOf<List<AppRow>?>(null) }
    var q by remember { mutableStateOf("") }
    var onlyRules by remember { mutableStateOf(false) }
    var rules by remember { mutableStateOf(Rules.all(ctx)) }
    var edit by remember { mutableStateOf<AppRow?>(null) }
    var a11y by remember { mutableStateOf(ctx.a11yOn()) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val launch = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).map { it.activityInfo.packageName }.toSet()
            pm.getInstalledApplications(0).filter { it.packageName in launch && it.packageName != ctx.packageName }.map {
                AppRow(it.loadLabel(pm).toString(), it.packageName, (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0, it.enabled)
            }.sortedBy { it.label.lowercase() }
        }
    }
    val list = remember(apps, q, onlyRules, rules) {
        apps.orEmpty().filter { (!onlyRules || it.pkg in rules) && (q.isBlank() || it.label.contains(q, true) || it.pkg.contains(q, true)) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
        item {
            if (!a11y) NCard(Modifier.padding(bottom = 10.dp)) {
                SettingRow(tr("Servis kapalı"), tr("Kurallar için erişilebilirlik servisi gerekli. Root ile aç."), Icons.Rounded.Accessibility)
                NButton(tr("Servisi aç"), Modifier.fillMaxWidth()) { su(ENABLE_A11Y); a11y = true }
            }
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Uygulama ara…")) }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, colors = nFieldColors(), textStyle = MonoStyle, shape = RoundedCornerShape(18.dp))
            Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill((if (L.en) "With rules" else "Kuralı olanlar") + " (${rules.size})", onlyRules) { onlyRules = !onlyRules }
            }
            if (apps == null) LinearProgressIndicator(Modifier.fillMaxWidth(), color = NRed, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        }
        items(list, key = { it.pkg }) { a ->
            val r = rules[a.pkg]
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer).clickable { edit = a }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(a.pkg)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(r?.let { summary(it) } ?: a.pkg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (r != null) NRed else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    edit?.let { a ->
        RuleDialog(a, Rules.get(ctx, a.pkg), onSave = { nr -> Rules.set(ctx, a.pkg, nr); rules = Rules.all(ctx) }, onDismiss = { edit = null })
    }
}

fun summary(r: Rule) = listOfNotNull(
    r.hz.takeIf { it > 0 }?.let { "$it Hz" },
    r.timeoutSec.takeIf { it > 0 }?.let { "${it}sn" },
    tr("açık tut").takeIf { r.keepOn },
    r.brightMax.takeIf { it >= 0 }?.let { (if (L.en) "brightness" else "parlaklık") + " ≤${it * 100 / 255}%" },
    r.mediaVol.takeIf { it >= 0 }?.let { (if (L.en) "volume " else "ses %") + "$it" + (if (L.en) "%" else "") },
    when (r.rotate) { 0 -> tr("dikey"); 1 -> tr("otomatik döndür"); else -> null },
).joinToString(" · ")

@Composable
fun RuleDialog(a: AppRow, init: Rule, onSave: (Rule) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var r by remember { mutableStateOf(init) }
    val modes = remember {
        (ctx.getSystemService(android.content.Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager)
            .getDisplay(0)?.supportedModes?.map { it.refreshRate.roundToInt() }?.distinct()?.sorted() ?: listOf(60, 120)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Row(verticalAlignment = Alignment.CenterVertically) { AppIcon(a.pkg); Spacer(Modifier.width(10.dp)); Text(a.label, fontFamily = Mono, maxLines = 1) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr("Yenileme hızı"), style = MaterialTheme.typography.labelSmall); Spacer(Modifier.height(6.dp))
                PillRow { Pill(tr("Varsayılan"), r.hz < 0) { r = r.copy(hz = -1) }; modes.forEach { hz -> Pill("$hz", r.hz == hz) { r = r.copy(hz = hz) } } }
                Spacer(Modifier.height(12.dp))
                Text(tr("Ekran zaman aşımı"), style = MaterialTheme.typography.labelSmall); Spacer(Modifier.height(6.dp))
                PillRow {
                    Pill(tr("Varsayılan"), r.timeoutSec < 0) { r = r.copy(timeoutSec = -1) }
                    listOf(30 to "30sn", 60 to "1dk", 300 to "5dk", 600 to "10dk", 1800 to "30dk").forEach { (s, l) -> Pill(l, r.timeoutSec == s) { r = r.copy(timeoutSec = s) } }
                }
                Spacer(Modifier.height(12.dp))
                Text(tr("Döndürme"), style = MaterialTheme.typography.labelSmall); Spacer(Modifier.height(6.dp))
                PillRow { Pill(tr("Varsayılan"), r.rotate < 0) { r = r.copy(rotate = -1) }; Pill(tr("Dikey kilit"), r.rotate == 0) { r = r.copy(rotate = 0) }; Pill(tr("Otomatik"), r.rotate == 1) { r = r.copy(rotate = 1) } }
                Spacer(Modifier.height(6.dp))
                SwitchRow(tr("Ekranı açık tut"), null, r.keepOn, Icons.Rounded.WbSunny) { r = r.copy(keepOn = it) }
                SwitchRow(tr("Parlaklık sınırı"), null, r.brightMax >= 0, Icons.Rounded.BrightnessMedium) { r = r.copy(brightMax = if (it) 180 else -1) }
                if (r.brightMax >= 0) ValueSlider(tr("En fazla"), r.brightMax.toFloat(), 10f..255f, fmt = { "${(it * 100 / 255).roundToInt()}%" }, onChange = { r = r.copy(brightMax = it.roundToInt()) }, onDone = {})
                SwitchRow("Uygulama sesi (medya)", null, r.mediaVol >= 0, Icons.Rounded.GraphicEq) { r = r.copy(mediaVol = if (it) 50 else -1) }
                if (r.mediaVol >= 0) ValueSlider("Ses", r.mediaVol.toFloat(), 0f..100f, fmt = { "%${it.roundToInt()}" }, onChange = { r = r.copy(mediaVol = it.roundToInt()) }, onDone = {})
            }
        },
        confirmButton = { TextButton({ onSave(r); onDismiss() }) { Text("KAYDET", color = NRed, fontFamily = Mono) } },
        dismissButton = { TextButton({ onSave(Rule()); onDismiss() }) { Text(tr("TEMİZLE"), color = MaterialTheme.colorScheme.onSurface, fontFamily = Mono) } },
    )
}

@Composable
fun AppIcon(pkg: String, size: Int = 36) {
    val ctx = LocalContext.current
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val d = ctx.packageManager.getApplicationIcon(pkg)
                val px = (size * ctx.resources.displayMetrics.density).toInt()
                val b = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888)
                val c = android.graphics.Canvas(b); d.setBounds(0, 0, px, px); d.draw(c)
                b.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        bmp?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize()) }
    }
}
