package dev.xumutkx.a

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** OneUIX'te açık olanlar A'da da açık görünür; kullanıcının A'da kendi seçtiklerine dokunulmaz. */
object UixSync {
    var found by mutableStateOf<List<UixItem>>(emptyList())
    var rev by mutableIntStateOf(0)

    suspend fun run(ctx: Context) {
        val items = readOneUix()?.let { runCatching { parseOneUix(it) }.getOrNull() }.orEmpty().filter { it.key != null }
        val prefs = ctx.hookPrefs()
        val fresh = items.filter { !prefs.contains(it.key) }
        if (fresh.isNotEmpty()) { applyOneUix(prefs, fresh); rev++ }
        found = items
    }
}

/** 0: gerek yok · 1: One UI yenile · 2: telefonu yeniden başlat */
object Restart {
    var level by mutableIntStateOf(0)
    fun need(key: String) {
        val system = HOOK_GROUPS.first().second.any { it.key == key }
        level = maxOf(level, if (system) 2 else 1)
    }
}

/** Ekranın altında: OneUIX devri ve yeniden başlatma uyarısı. */
@Composable
fun StatusBanners(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val su = rememberSu()
    var askReboot by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val sig = UixSync.found.mapNotNull { it.key }.sorted().joinToString(",")
    var hidden by remember { mutableStateOf(Rules.str(ctx, "uix_hidden")) }
    Column(modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (sig.isNotEmpty() && sig != hidden) Banner(Icons.Rounded.Sync,
            msg.ifEmpty { tr("OneUIX'te açık ayarlar A'da da açıldı. Çakışmasın diye OneUIX'tekileri kapat.") + " (${UixSync.found.size})" },
            "OneUIX'te kapat", { hidden = sig; Rules.setStr(ctx, "uix_hidden", sig) }) {
            scope.launch {
                if (!HookState.active()) msg = tr("Önce LSPosed'da A modülünü aç ve telefonu yeniden başlat.")
                else if (turnOffInOneUix(sig.split(',').toSet()) > 0) { UixSync.found = emptyList(); Restart.level = 2 }
                else msg = tr("OneUIX ayarı yazılamadı.")
            }
        }
        if (Restart.level > 0) {
            val full = Restart.level == 2
            Banner(Icons.Rounded.RestartAlt,
                tr(if (full) "Değişiklik için telefonu yeniden başlat." else "Değişiklik için One UI'ı yenile."),
                if (full) "Yeniden başlat" else "One UI yenile", { Restart.level = 0 }) {
                if (full) askReboot = true else { su(REFRESH_ONEUI); Restart.level = 0 }
            }
        }
    }
    if (askReboot) Confirm("Yeniden başlat", "Telefon şimdi yeniden başlatılacak. Devam?", onYes = { su("svc power reboot || reboot") }, onDismiss = { askReboot = false })
}

@Composable
private fun Banner(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, action: String, onClose: () -> Unit, onAction: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainerHigh).border(1.dp, NRed, RoundedCornerShape(20.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, 34, Color.White, NRed)
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClose) { Text(tr("SONRA"), color = cs.onSurface, fontFamily = Mono) }
            TextButton(onAction) { Text(tr(action), color = NRed, fontFamily = Mono) }
        }
    }
}
