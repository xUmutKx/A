package dev.xumutkx.a

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Kara liste: A bu uygulamaların ikonuna hiç dokunmaz. Sistem ikonu paket adına göre verir; Pulse gibi birden çok
 * launcher ikonu olan uygulamaya ikon yazılınca hepsi aynı resme döner.
 */
object IconSkip {
    private const val KEY = "icon_skip"
    /** Liste hiç değiştirilmediyse: Pulse. */
    private fun pulse(pkg: String) = PULSE.any { pkg == it || pkg.startsWith("$it.") }
    private val PULSE = listOf("com.umutk.pulse")

    fun get(ctx: Context): Set<String> = ctx.hookPrefs().getString(KEY, null)?.split(',')?.filter { it.isNotBlank() }?.toSet()
        ?: ctx.packageManager.getInstalledPackages(0).map { it.packageName }.filter(::pulse).toSet().ifEmpty { PULSE.toSet() }

    fun set(ctx: Context, s: Set<String>) { ctx.hookPrefs().edit().putString(KEY, s.joinToString(",")).commit() }

    fun remove(ctx: Context, pkg: String) { val s = get(ctx); if (pkg in s) set(ctx, s - pkg) }

    /** Listedekilere daha önce verilmiş ikonları geri alır. Dönen: geri alınan var mı? */
    fun clean(ctx: Context): Boolean {
        val l = IconStore.list(ctx).keys.filter { it in get(ctx) }
        l.forEach { IconStore.clear(ctx, it) }
        return l.isNotEmpty()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** Listeyi sisteme işler. Pencere kapansa da sürer. */
    fun apply(ctx: Context) { val c = ctx.applicationContext; scope.launch { clean(c); IconStore.refreshLauncher(c, true) } }

    /** Güncellemeden sonra bir kez: Pulse'a önceden yazılmış ikon kalksın. */
    suspend fun once(ctx: Context) {
        if (Rules.flag(ctx, "icon_skip_done")) return
        clean(ctx)
        if (IconStore.list(ctx).keys.any { !it.startsWith("res.") }) IconStore.refreshLauncher(ctx, true)
        Rules.setFlag(ctx, "icon_skip_done", true)
    }
}

private class SkipApp(val pkg: String, val label: String, val icons: Int)

/** A'nın ikonuna dokunmayacağı uygulamaları seçme listesi. Birden çok ikonu olanlar üstte. */
@Composable
fun SkipPicker(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val first = remember { IconSkip.get(ctx) }
    var sel by remember { mutableStateOf(first) }
    var q by remember { mutableStateOf("") }
    var ver by remember { mutableIntStateOf(0) }
    val apps by produceState<List<SkipApp>?>(null, ver) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val n = pm.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER), 0).groupingBy { it.activityInfo.packageName }.eachCount()
            val sf = SecureFolder.load(ctx)
            (pm.getInstalledApplications(0) + sf.mapNotNull { SecureFolder.info(it) }).distinctBy { it.packageName }
                .map { SkipApp(it.packageName, it.loadLabel(pm).toString(), n[it.packageName] ?: 0) }
                .sortedWith(compareByDescending<SkipApp> { it.pkg in first }.thenByDescending { it.icons > 1 }.thenByDescending { it.icons > 0 }.thenBy { it.label.lowercase() })
        }
    }
    val close = { if (sel != first) { IconSkip.set(ctx, sel); IconSkip.apply(ctx) }; onDismiss() }
    FullDialog(tr("Dokunulmayacak uygulamalar"), q, "Uygulama ara…", { q = it }, close, { ver++ }) {
        Hint("İşaretli uygulamaların ikonuna A dokunmaz, kendi ikonlarıyla kalırlar. Kapatınca uygulanır.")
        if (apps == null) LinearProgressIndicator(Modifier.fillMaxWidth(), color = NRed, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(apps.orEmpty().filter { q.isBlank() || it.label.contains(q, true) || it.pkg.contains(q, true) }, key = { it.pkg }) { a ->
                fun flip() { sel = if (a.pkg in sel) sel - a.pkg else sel + a.pkg }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { flip() }.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(a.pkg)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(a.pkg + if (a.icons > 1) " · ${a.icons} " + tr("ikon") else "", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Checkbox(a.pkg in sel, { flip() }, colors = CheckboxDefaults.colors(checkedColor = NRed))
                }
            }
        }
    }
}
