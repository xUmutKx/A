package dev.xumutkx.a

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

/** Home Up yerine: ana ekran, klasör ve son uygulamalar (One UI Home'a LSPosed ile). */
@Composable
fun HomeLayout() {
    val prefs = LocalContext.current.hookPrefs()
    var rev by remember { mutableIntStateOf(0) }
    fun changed() { rev++; Restart.need("lau_homeup") }

    @Composable
    fun gridPick(title: String, key: String, options: List<String>) {
        val cur = remember(rev) { prefs.getString(key, "") ?: "" }
        Hint(title)
        PillRow {
            (listOf("") + options).forEach { o ->
                Pill(if (o.isEmpty()) "Olduğu gibi" else o, cur == o) { prefs.edit().putString(key, o).apply(); changed() }
            }
        }
    }

    @Composable
    fun flag(title: String, key: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
        val v = remember(rev) { prefs.getBoolean(key, false) }
        SwitchRow(title, null, v, icon) { prefs.edit().putBoolean(key, it).apply(); changed() }
    }

    Label("Ana ekran · son uygulamalar")
    NCard {
        Hint("Home Up olmadan çalışır. LSPosed'da A açık olmalı; değişiklikten sonra One UI'ı yenile.")
        gridPick("Ana ekran ızgarası", "hu_home", listOf("4x5", "4x6", "5x6", "6x6"))
        gridPick("Uygulama listesi ızgarası", "hu_apps", listOf("4x6", "5x6", "6x6"))
        flag("Sayfa noktalarını gizle", "hu_dots", Icons.Rounded.MoreHoriz)
        flag("Klasör simgesinde 4 sütun", "hu_folder4", Icons.Rounded.GridView)
        flag("Büyük klasör", "hu_bigfolder", Icons.Rounded.Folder)
        flag("Ana ekran sayfaları başa dönsün", "hu_loop", Icons.Rounded.Loop)
        flag("Uygulama listesi başa dönsün", "hu_apploop", Icons.Rounded.Autorenew)
        flag("Arka plan bulanıklığını kapat", "hu_noblur", Icons.Rounded.BlurOff)
        if (remember(rev) { prefs.getString("hu_anim", "") ?: "" }.isNotEmpty()) flag("Home Up'taki açılış animasyonum", "hu_anim_on", Icons.Rounded.Animation)
        flag("Son uygulamalar: açık olanı ortala", "hu_rec_center", Icons.Rounded.CenterFocusStrong)
        flag("Son uygulamalar: uygulama adı", "hu_rec_label", Icons.Rounded.Label)
        flag("Son uygulamalar: arama çubuğu", "hu_rec_search", Icons.Rounded.Search)
        flag("Son uygulamalar: mini görünüm", "hu_rec_mini", Icons.Rounded.ViewCompact)
    }
}

/** Bir kere: yedekteki Home Up ayarlarını A'ya alır. Yedek yoksa dokunmaz. */
private const val HU = "com.samsung.android.app.homestar/shared_prefs/com.samsung.android.app.homestar"

/** Home Up'ın o anki ayarı (kuruluysa), yoksa yedekteki. */
private fun homeUpXml(file: String) = Root.execBlocking("cat /data/data/$HU$file 2>/dev/null || cat /sdcard/A/samsung/$HU$file").out

fun importHomeUpOnce(ctx: Context, force: Boolean = false) {
    val state = ctx.getSharedPreferences("bar", Context.MODE_PRIVATE)
    if (!force && state.getBoolean("homeup_v1", false)) return
    val xml = homeUpXml("_preferences.xml") + homeUpXml(".v2.preferences.xml")
    if ("<map>" !in xml) return
    fun num(k: String) = Regex("name=\"$k\" value=\"(\\d+)\"").find(xml)?.groupValues?.get(1)
    fun yes(k: String) = "name=\"$k\" value=\"true\"" in xml
    ctx.hookPrefs().edit().apply {
        val hx = num("home_grid_num_cols"); val hy = num("home_grid_num_rows")
        if (hx != null && hy != null) putString("hu_home", "${hx}x$hy")
        val ax = num("apps_grid_num_cols"); val ay = num("apps_grid_num_rows")
        if (ax != null && ay != null) putString("hu_apps", "${ax}x$ay")
        putBoolean("hu_dots", yes("pref_key_home_hide_page_indicator"))
        putBoolean("hu_bigfolder", yes("pref_key_large_folder"))
        putBoolean("hu_rec_center", yes("taskchanger_center-running-app"))
        putBoolean("hu_rec_label", yes("pref_show_app_label"))
        putBoolean("hu_rec_search", yes("pref_show_search_bar"))
    }.apply()
    state.edit().putBoolean("homeup_v1", true).apply()
}

/** Bir kere: yedekteki açılış animasyonu, sayfa döngüsü ve bulanıklık ayarı. */
fun importHomeUpMoreOnce(ctx: Context, force: Boolean = false) {
    val state = ctx.getSharedPreferences("bar", Context.MODE_PRIVATE)
    if (!force && state.getBoolean("homeup_v2", false)) return
    val r = Res(0, homeUpXml(".v2.preferences.xml"), "")
    if ("<map>" !in r.out) return
    fun yes(k: String) = "name=\"$k\" value=\"true\"" in r.out
    val anim = Regex("name=\"gesture_gesture-app-open-tuning-data\">([^<]*)<").find(r.out)?.groupValues?.get(1)
        ?.replace("&quot;", "\"")?.replace("&amp;", "&")
    ctx.hookPrefs().edit().apply {
        if (anim != null && anim.startsWith("{")) {
            putString("hu_anim", anim)
            putBoolean("hu_anim_on", yes("gesture_gesture-app-open-tuning"))
        }
        putBoolean("hu_loop", yes("home_page-looping"))
        putBoolean("hu_apploop", yes("home_apps-page-looping"))
        putBoolean("hu_noblur", yes("home_bg-blur_disable-all"))
    }.apply()
    state.edit().putBoolean("homeup_v2", true).apply()
}
