package dev.xumutkx.a

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ayarlar ana sayfasındaki girişleri gizleme. Kurallar ve biçim hook (SettingsHomeHook) ile ortak. */
object SettingsHome {
    /** Gizlenen anahtarlar, satır satır. Hiç yazılmadıysa [auto] geçerlidir. */
    const val PREF = "set_home_hide"
    /** Hook'un yazdığı liste (Settings.Global): her satır "anahtar<sekme>başlık". */
    const val LIST = "a_settings_home"

    private val AI_KEY = Regex("(^|[_.])ai([_.]|$)|galaxy_?ai|artificial", RegexOption.IGNORE_CASE)
    private val AI_TITLE = Regex("\\bAI\\b|yapay zek|artificial intelligence", RegexOption.IGNORE_CASE)
    private val EXTRA = Regex("wellbeing|forest|parental|tips|manual|remote_?support|suggestion|dijital denge|ebeveyn|ipuçları|kılavuz|uzaktan destek|öneri", RegexOption.IGNORE_CASE)

    /** Varsayılan: Google ve yapay zekâ girişleri gizli. */
    fun auto(key: String, title: String) = key.contains("top_level_google", true) || title.startsWith("Google", true) || AI_KEY.containsMatchIn(key) || AI_TITLE.containsMatchIn(title)
    /** "Gereksizleri seç": ek olarak dijital denge, ipuçları, öneriler. */
    fun extra(key: String, title: String) = auto(key, title) || EXTRA.containsMatchIn(key) || EXTRA.containsMatchIn(title)

    fun parse(s: String): List<Pair<String, String>> = s.lines().mapNotNull { l -> l.split('\t').takeIf { it.size == 2 && it[0].isNotBlank() }?.let { it[0] to it[1] } }
}

@Composable
fun SettingsHomeCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var saved by remember { mutableStateOf(ctx.hookPrefs().getString(SettingsHome.PREF, null)?.lines()?.filter { it.isNotBlank() }?.toSet()) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val hidden = saved ?: list.filter { SettingsHome.auto(it.first, it.second) }.map { it.first }.toSet()
    suspend fun read() { list = SettingsHome.parse(Root.exec("settings get global ${SettingsHome.LIST}").out) }
    fun set(s: Set<String>) {
        saved = s
        ctx.hookPrefs().edit().putString(SettingsHome.PREF, s.joinToString("\n")).commit()
        scope.launch { Root.exec("am force-stop com.android.settings") }
    }
    LaunchedEffect(Unit) { read() }

    Label("Ayarlar menüsü")
    NCard {
        Hint("Ayarlar'ın ana sayfasındaki girişleri gizler. Google ve yapay zekâ girişleri baştan gizlidir. Yalnızca menüden kalkarlar, özellikler çalışmaya devam eder.")
        NOutlined(if (busy) "…" else if (list.isEmpty()) "Girişleri listele" else "Listeyi yenile", Modifier.fillMaxWidth()) {
            if (!busy) scope.launch {
                busy = true; msg = ""
                Root.exec("settings delete global ${SettingsHome.LIST}; am force-stop com.android.settings; am start -a android.settings.SETTINGS")
                for (i in 1..12) { delay(500); read(); if (list.isNotEmpty()) break }
                delay(1500); read() // geç yüklenen girişler
                Root.exec("am start -n ${ctx.packageName}/.MainActivity --activity-single-top --activity-reorder-to-front")
                if (list.isEmpty()) msg = tr("Liste alınamadı. LSPosed → A → kapsamda Ayarlar işaretli olmalı; A'yı güncellediysen telefonu yeniden başlat.")
                busy = false
            }
        }
        if (msg.isNotBlank()) Text(msg, style = MonoStyle, color = NRed)
        if (list.isNotEmpty()) PillRow {
            Pill("Gereksizleri gizle") { set(hidden + list.filter { SettingsHome.extra(it.first, it.second) }.map { it.first }) }
            Pill("Hepsini göster") { set(emptySet()) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            list.forEach { (k, t) -> key(k) { SwitchRow(t, null, k !in hidden) { show -> set(if (show) hidden - k else hidden + k) } } }
        }
    }
}
