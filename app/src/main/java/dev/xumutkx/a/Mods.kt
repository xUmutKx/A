package dev.xumutkx.a

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** LSPosed modülü aktifken Hook sınıfı bunu true döndürecek şekilde değiştirir. */
object HookState {
    @JvmStatic fun active(): Boolean = System.getProperty("a.hook.never") == "x"

    enum class Sui { ON, GUARD_OFF, OLD, NONE }

    /**
     * SystemUI'da A'nın kancaları bu sürümle çalışıyor mu? Hook, SystemUI her açıldığında
     * a_guard dosyasına APK yolunu ve açık/kapalı durumunu yazar; root ile okunur.
     * A'nın kendisi LSPosed kapsamında seçili olmasa da doğru sonuç verir.
     */
    suspend fun systemUi(ctx: Context): Sui {
        val l = Root.exec(Root.global("cat $SUI_GUARD 2>/dev/null")).out.lines()
        if (l.size < 2 || l[0].isBlank()) return Sui.NONE
        if (l[1].trim() == "off") return Sui.GUARD_OFF
        val src = ctx.applicationInfo.sourceDir
        return if (l[0].trim() == src || l[0].trim() == "null" || l[0].trim().substringBeforeLast('/') == src.substringBeforeLast('/')) Sui.ON else Sui.OLD
    }

    /** LSPosed modülü bir yerde çalışıyor mu: A'nın kendi süreci ya da SystemUI. */
    suspend fun anywhere(ctx: Context): Boolean = active() || systemUi(ctx).let { it == Sui.ON || it == Sui.OLD }

    /** Çökme koruması kapattıysa sayacı silip SystemUI'ı yeniden başlatır. */
    const val UNGUARD = SYSUI_RESTART
}

@Suppress("DEPRECATION")
fun Context.hookPrefs(): SharedPreferences = try {
    getSharedPreferences("hooks", Context.MODE_WORLD_READABLE)
} catch (_: SecurityException) {
    getSharedPreferences("hooks", Context.MODE_PRIVATE)
}

data class HookItem(val key: String, val title: String, val sub: String?, val icon: ImageVector)

data class HookField(val key: String, val label: String, val def: String, val single: Boolean = true)

val HOOK_INPUTS: Map<String, List<HookField>> = mapOf(
    "sui_sb_pad" to listOf(HookField("sb_pad_l", "Sol boşluk (dp)", "10"), HookField("sb_pad_r", "Sağ boşluk (dp)", "10")),
    "sui_batt_scale" to listOf(HookField("batt_sx", "Genişlik %", "100"), HookField("batt_sy", "Yükseklik %", "100")),
    "sui_clock_scale" to listOf(HookField("clock_scale", "Boyut %", "100")),
    "sui_clock_fmt" to listOf(HookField("clock_fmt", "Kalıp (örn. HH:mm:ss)", "HH:mm")),
    "sui_notif_max" to listOf(HookField("notif_max", "Simge sayısı", "20")),
    "sui_ongoing_media" to listOf(HookField("ongoing_pkgs", "Paket adları (virgülle)", "", false)),
    "app_nfc_filter" to listOf(HookField("nfc_mode", "Mod: 1=listedekini engelle, 2=sadece listedekine izin", "1"), HookField("nfc_cards", "Kart UID'leri (HEX, virgülle)", "", false)),
    "app_br_country" to listOf(HookField("br_country", "Ülke kodu", "US")),
    "lau_dock" to listOf(HookField("lau_dock_dp", "Alt boşluk (dp)", "20")),
    "app_watch_region" to listOf(HookField("watch_mode", "Wear OS: 0=normal, 1=Çin, 2=Global", "0")),
)

val HOOK_GROUPS = listOf(
    "Sistem" to listOf(
        HookItem("no_72h_pin", "72 saatte bir PIN sorma", "Güçlü kimlik doğrulama zamanlayıcısını kapatır", Icons.Rounded.Pin),
        HookItem("keep_open_max", "“Açık tut” uygulama sınırı", "Sınır aşağıdan ayarlanır", Icons.Rounded.PushPin),
        HookItem("no_wake_unplug", "Şarjdan çıkınca ekranı açma", null, Icons.Rounded.PowerOff),
        HookItem("fcm_unlimit", "FCM ağ sınırını kaldır", "Çin/HK yazılımlarında bildirim gecikmesi", Icons.Rounded.Notifications),
        HookItem("flag_secure", "Ekran görüntüsü kısıtını kaldır", "FLAG_SECURE uygulamalarda da görüntü/kayıt", Icons.Rounded.Screenshot),
        HookItem("notif_blockable", "Tüm sistem bildirim kategorilerini kapatılabilir yap", null, Icons.Rounded.NotificationsOff),
        HookItem("app_jump_block", "Uygulama yönlendirme engelleme", "Uygulamaların seni başka uygulamaya atmasını engelleme seçeneğini açar (One UI 7+)", Icons.Rounded.Block),
        HookItem("rotation_all", "Tüm döndürme açılarına izin ver", "180° dahil", Icons.Rounded.ScreenRotation),
    ),
    "SystemUI" to listOf(
        HookItem("sui_no_emergency", "Kilit ekranında acil arama butonunu gizle", null, Icons.Rounded.LocalHospital),
        HookItem("sui_lock_no_icon", "Kilit ekranında kilit simgesini gizle", null, Icons.Rounded.LockOpen),
        HookItem("sui_lock_no_shortcut", "Kilit ekranında alt kısayolları gizle", null, Icons.Rounded.TouchApp),
        HookItem("sui_lock_no_owner", "Kilit ekranında iletişim yazısını gizle", null, Icons.Rounded.ContactPhone),
        HookItem("sui_lock_no_punch", "Yüz tanıma kamera halkasını gizle", null, Icons.Rounded.Face),
        HookItem("sui_no_shot_sound", "Ekran görüntüsü sesini kapat", null, Icons.Rounded.VolumeOff),
        HookItem("sui_no_grouping", "Bildirim gruplamayı kapat", "Tüm uygulamalarda. Tek tek seçmek için “Bildirim grupları” modülü", Icons.Rounded.ViewAgenda),
        HookItem("sui_expand_notif", "Bildirimleri hep genişletilmiş göster", null, Icons.Rounded.UnfoldMore),
        HookItem("sui_hide_devctl", "Hızlı ayarlarda Cihaz kontrolü kutucuğunu gizle", null, Icons.Rounded.Devices),
        HookItem("sui_hide_smartview", "Hızlı ayarlarda Smart View kutucuğunu gizle", null, Icons.Rounded.Cast),
        HookItem("sui_hide_datausage", "Hızlı ayarlarda veri kullanımı çubuğunu gizle", null, Icons.Rounded.DataUsage),
        HookItem("sui_no_hbm_dialog", "Yüksek parlaklık uyarısını kapat", null, Icons.Rounded.BrightnessHigh),
        HookItem("sui_dt2s", "Durum çubuğuna çift dokun: ekranı kapat", null, Icons.Rounded.TouchApp),
        HookItem("sui_hide_lock_sb", "Kilit ekranında durum çubuğunu gizle", null, Icons.Rounded.VisibilityOff),
        HookItem("sui_carrier", "Özel operatör adı", "Aşağıya yaz", Icons.Rounded.Edit),
        HookItem("sui_aod_no_sb", "AOD'de durum çubuğunu gizle", null, Icons.Rounded.VisibilityOff),
        HookItem("sui_aod_bright", "AOD parlaklık sınırını kaldır", null, Icons.Rounded.BrightnessHigh),
        HookItem("sui_flashlight_low", "Düşük pilde feneri engelleme", null, Icons.Rounded.FlashlightOn),
        HookItem("sui_sb_top", "Durum çubuğu içeriğini üste hizala", null, Icons.Rounded.VerticalAlignTop),
        HookItem("sui_sb_pad", "Durum çubuğu yan boşlukları", null, Icons.Rounded.SpaceBar),
        HookItem("sui_batt_scale", "Pil simgesi boyutu", null, Icons.Rounded.BatteryFull),
        HookItem("sui_batt_nobolt", "Pilde şarj / güç tasarrufu işaretini gizle", "LSPosed gerekir; One UI yenile", Icons.Rounded.OfflineBolt),
        HookItem("sui_batt_nosign", "Pil yüzdesinde % işaretini gizle", null, Icons.Rounded.Percent),
        HookItem("sui_batt_text", "Pil seviyesini yazıyla ekle", null, Icons.Rounded.Numbers),
        HookItem("sui_batt_text_nosign", "Pil yazısında % işaretini gizle", null, Icons.Rounded.Percent),
        HookItem("sui_clock_sec", "Saati saniyeli göster", null, Icons.Rounded.Timer),
        HookItem("sui_clock_scale", "Saat yazı boyutu", null, Icons.Rounded.FormatSize),
        HookItem("sui_clock_fmt", "Saat biçimi (özel)", null, Icons.Rounded.Schedule),
        HookItem("sui_hide_secfolder", "Güvenli Klasör simgesini gizle", null, Icons.Rounded.FolderOff),
        HookItem("sui_bt_icon", "Bluetooth simgesini geri getir", null, Icons.Rounded.Bluetooth),
        HookItem("sui_notif_max", "Durum çubuğu bildirim simgesi sayısı", null, Icons.Rounded.Notifications),
        HookItem("sui_notif_color", "Renkli bildirim simgeleri", null, Icons.Rounded.Palette),
        HookItem("sui_netspeed", "Ağ hızını gerçek zamanlı göster", null, Icons.Rounded.NetworkCheck),
        HookItem("sui_qs_5g", "Hızlı ayarlarda 5G kutucuğu", null, Icons.Rounded.SignalCellular4Bar),
        HookItem("sui_qs_chunk", "Kutucuk bölümünü hep açık tut", null, Icons.Rounded.UnfoldMore),
        HookItem("sui_qs_eraser", "Ses silici bannerını gizle", null, Icons.Rounded.MusicOff),
        HookItem("sui_aod_wall", "AOD: sadece duvar kâğıdı", null, Icons.Rounded.Wallpaper),
        HookItem("sui_aod_charge", "AOD: şarj bilgisini gizle", null, Icons.Rounded.BatteryChargingFull),
        HookItem("sui_aod_lunar", "AOD/Kilit: ay takvimi", null, Icons.Rounded.Event),
        HookItem("sui_ongoing_media", "Medya devam eden etkinliğini gizle", null, Icons.Rounded.PlayDisabled),
    ),
    "Ayarlar" to listOf(
        HookItem("set_peak_refresh", "Geliştirici: “En yüksek yenileme hızını zorla”", null, Icons.Rounded.Speed),
        HookItem("set_any_font", "Her fontu kullanabil", null, Icons.Rounded.FontDownload),
        HookItem("set_battery_info", "Daha fazla pil bilgisi", "Döngü sayısı, üretim tarihi", Icons.Rounded.BatteryStd),
        HookItem("set_outdoor", "Dış mekan modunu aç", null, Icons.Rounded.WbSunny),
        HookItem("set_wifi_speed", "Wi-Fi bağlantı hızını göster", null, Icons.Rounded.Wifi),
        HookItem("set_official", "Telefon durumu: Resmi", "Root/özel yazılım uyarısını gizler", Icons.Rounded.VerifiedUser),
    ),
    "Uygulamalar" to listOf(
        HookItem("call_rec", "Arama kaydını etkinleştir", "Telefon uygulamasında kayıt düğmesi. LSPosed kapsamında Telefon ve Arama uygulamalarını işaretle", Icons.Rounded.Mic),
        HookItem("call_rec_menu", "Arama kaydı: düğme yerine menüde", null, Icons.Rounded.MoreVert),
        HookItem("call_cn_style", "Telefon: Çin tarzı arama ekranı seçenekleri", null, Icons.Rounded.Phone),
        HookItem("dex_call_geo", "Son aramalarda numara konumu", null, Icons.Rounded.LocationOn),
        HookItem("dex_video_speed", "Video oynatıcı: 3x ve 4x hız", null, Icons.Rounded.Speed),
        HookItem("dex_store_ads", "Galaxy Store: reklam ve açılır pencereleri engelle", null, Icons.Rounded.Block),
        HookItem("dex_store_tabs", "Galaxy Store: Keşfet ve Avantajlar sekmelerini gizle", null, Icons.Rounded.VisibilityOff),
        HookItem("dex_bixby_wake", "Bixby: özel uyandırma sözü", null, Icons.Rounded.RecordVoiceOver),
        HookItem("dex_bixby_bypass", "Bixby: uyandırma sözü kısıtlarını kaldır", null, Icons.Rounded.LockOpen),
        HookItem("bixby_offline", "Bixby: cihazda işlemeyi aç", null, Icons.Rounded.CloudOff),
        HookItem("app_dual_all", "Dual Messenger: tüm uygulamalar", null, Icons.Rounded.ContentCopy),
        HookItem("app_theme_trial", "Tema denemeleri hiç bitmesin", null, Icons.Rounded.Palette),
        HookItem("app_notes_all", "Samsung Notes: tüm AI özellikleri", null, Icons.Rounded.EditNote),
        HookItem("lau_badge", "Launcher: kısayol rozetini kaldır", null, Icons.Rounded.Badge),
        HookItem("lau_closeall", "Launcher: “Tümünü kapat” düğmesini gizle", null, Icons.Rounded.ClearAll),
        HookItem("lau_search", "Launcher: uygulama aramasını gizle", null, Icons.Rounded.SearchOff),
        HookItem("lau_dock", "Launcher: dock alt boşluğu", null, Icons.Rounded.Dock),
        HookItem("dex_cam_menus", "Kamera: gizli menüler", null, Icons.Rounded.CameraAlt),
        HookItem("dex_cam_temp", "Kamera: sıcaklık kısıtını kapat", null, Icons.Rounded.DeviceThermostat),
        HookItem("dex_healthmon", "Health Monitor: ülke kontrolünü atla", null, Icons.Rounded.MonitorHeart),
        HookItem("dex_shealth_discover", "Samsung Health: Keşfet/promosyon gizle", null, Icons.Rounded.HealthAndSafety),
        HookItem("dex_retouch_wm", "Fotoğraf düzenleme: AI filigranı kaldır", null, Icons.Rounded.AutoFixHigh),
        HookItem("dex_smcn_official", "Smart Manager CN: Resmi durum", null, Icons.Rounded.VerifiedUser),
        HookItem("app_msg_rcs", "Mesajlar: RCS’i aç", null, Icons.Rounded.Chat),
        HookItem("app_msg_spam", "Mesajlar: spam/engelleme özellikleri", null, Icons.Rounded.Block),
        HookItem("app_myfiles_update", "Dosyalarım: güncelleme yönlendirmesini düzelt", null, Icons.Rounded.FolderOpen),
        HookItem("app_nfc_filter", "NFC: kart filtresi", null, Icons.Rounded.Nfc),
        HookItem("app_weather_cn", "Hava durumu: Çin sağlayıcısı", null, Icons.Rounded.WbCloudy),
        HookItem("app_calendar_holiday", "Takvim: yerel tatil gösterimi", null, Icons.Rounded.CalendarMonth),
        HookItem("app_mdec_cn", "Diğer cihazlarda arama/SMS", null, Icons.Rounded.Devices),
        HookItem("app_sketch_wm", "SketchBook: AI filigranı kaldır", null, Icons.Rounded.Brush),
        HookItem("app_spen_google", "S Pen çeviri: Google", null, Icons.Rounded.Translate),
        HookItem("app_gallery_all", "Galeri: tüm ayarlar", null, Icons.Rounded.PhotoLibrary),
        HookItem("app_gallery_nostudio", "Galeri: Studio menüsünü gizle", null, Icons.Rounded.VideoLibrary),
        HookItem("app_br_speed", "Tarayıcı: daha fazla oynatma hızı", null, Icons.Rounded.Speed),
        HookItem("app_br_country", "Tarayıcı: ülke kodu", null, Icons.Rounded.Public),
        HookItem("app_br_customtab", "Tarayıcı: özel sekmeyi normal aç", null, Icons.Rounded.OpenInBrowser),
        HookItem("app_watch_region", "Watch: bölge kontrolünü atla", null, Icons.Rounded.Watch),
        HookItem("app_watch_gms", "Watch: Çin Wear OS GMS paketi", null, Icons.Rounded.Download),
    ),
)

@Composable
fun HookRow(h: HookItem, prefs: SharedPreferences, onToggle: (Boolean) -> Unit = {}) {
    var v by remember(h.key, UixSync.rev) { mutableStateOf(prefs.getBoolean(h.key, false)) }
    val uixOff = rememberUixOff()
    SwitchRow(h.title, h.sub, v, h.icon) { v = it; prefs.edit().putBoolean(h.key, it).apply(); uixOff(h.key); Restart.need(h.key); onToggle(it) }
    if (h.key == "sui_carrier" && v) {
        var cn by remember { mutableStateOf(prefs.getString("carrier_name", "") ?: "") }
        OutlinedTextField(cn, { cn = it; prefs.edit().putString("carrier_name", it).apply() }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(tr("Operatör adı")) }, colors = nFieldColors())
    }
    if (v) HOOK_INPUTS[h.key]?.forEach { f ->
        var t by remember(f.key) { mutableStateOf(prefs.getString(f.key, f.def) ?: f.def) }
        OutlinedTextField(t, { t = it; prefs.edit().putString(f.key, it).apply() }, Modifier.fillMaxWidth(), singleLine = f.single,
            label = { Text(tr(f.label)) }, colors = nFieldColors())
    }
    if (h.key == "keep_open_max" && v) {
        var n by remember { mutableStateOf(prefs.getString("keep_open_num", "10") ?: "10") }
        PillRow { listOf("5", "10", "15", "20", "30").forEach { x -> Pill(x, n == x) { n = x; prefs.edit().putString("keep_open_num", x).apply() } } }
    }
}

private val APP_PREFIX = listOf(
    "call_" to "Telefon", "dex_call" to "Telefon", "lau_" to "Launcher", "dex_cam" to "Kamera", "dex_healthmon" to "Health Monitor",
    "dex_shealth" to "Samsung Health", "dex_retouch" to "Fotoğraf düzenleme", "dex_smcn" to "Smart Manager", "app_msg" to "Mesajlar",
    "app_myfiles" to "Dosyalarım", "app_nfc" to "NFC", "app_weather" to "Hava durumu", "app_calendar" to "Takvim", "app_mdec" to "Diğer cihazlar",
    "app_sketch" to "SketchBook", "app_spen" to "S Pen", "app_gallery" to "Galeri", "app_br" to "Tarayıcı", "app_watch" to "Watch",
    "dex_store" to "Galaxy Store", "dex_bixby" to "Bixby", "bixby_" to "Bixby", "dex_video" to "Video", "app_dual" to "Dual Messenger",
    "app_theme" to "Tema", "app_notes" to "Samsung Notes",
)
private fun appOf(key: String) = APP_PREFIX.firstOrNull { key.startsWith(it.first) }?.second ?: "Diğer"

/** Yalnızca saat ya da Çin yazılımı olanların işine yarayanlar: ayrı, kapalı bölümde. */
@Suppress("unused") private val NICHE = setOf("app_watch_region", "app_watch_gms", "app_weather_cn", "dex_smcn_official", "app_calendar_holiday", "app_mdec_cn", "fcm_unlimit")

@Composable
fun LsposedScreen() {
    val ctx = LocalContext.current
    val su = rememberSu()
    val prefs = remember { ctx.hookPrefs() }
    val active = remember { HookState.active() }
    var q by rememberSaveable { mutableStateOf("") }
    var onlyOn by rememberSaveable { mutableStateOf(false) }
    var rev by remember { mutableIntStateOf(0) }
    var niche by rememberSaveable { mutableStateOf(false) }
    var askOff by remember { mutableStateOf(false) }
    val count = remember(rev) { HOOK_GROUPS.sumOf { g -> g.second.count { prefs.getBoolean(it.key, false) } } }
    OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(top = 12.dp), placeholder = { Text(tr("Hook ara…")) }, singleLine = true,
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = { if (q.isNotEmpty()) IconButton({ q = "" }) { Icon(Icons.Rounded.Close, null) } },
        colors = nFieldColors(), shape = RoundedCornerShape(22.dp))
    Row(Modifier.padding(top = 10.dp)) { Pill(tr("Açık olanlar") + " ($count)", onlyOn) { onlyOn = !onlyOn } }
    fun matches(h: HookItem) = (!onlyOn || prefs.getBoolean(h.key, false)) && (q.isBlank() || listOf(h.title, tr(h.title), h.sub ?: "", tr(h.sub ?: ""),
        INFO[h.title]?.tr ?: "", INFO[h.title]?.en ?: "").any { it.contains(q.trim(), ignoreCase = true) })
    Label("Durum")
    NCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (active) Color(0xFF00C853) else NRed))
            Spacer(Modifier.width(10.dp))
            Text(tr(if (active) "LSPosed modülü aktif" else "LSPosed modülü aktif değil"), style = MaterialTheme.typography.bodyLarge)
        }
        Hint("LSPosed Manager → Modüller → A'yı aç. Kapsam: Sistem çerçevesi, Sistem UI, Ayarlar. Değişiklikler ilgili uygulama yeniden başlayınca uygulanır.")
        PillRow {
            Pill("One UI yenile") { su(REFRESH_ONEUI) }
            Pill("SystemUI yenile") { su(SYSUI_RESTART) }
            Pill("Ayarları yeniden başlat") { su("am force-stop com.android.settings") }
            Pill("Hızlı yeniden başlat") { su("setprop ctl.restart zygote") }
            Pill("Tüm hook'ları kapat") { askOff = true }
        }
    }
    var found = 0
    var openApps by rememberSaveable { mutableStateOf("") }
    val sections = remember { HOOK_GROUPS.flatMap { (g, l) -> l.map { (if (g == "Uygulamalar") appOf(it.key) else g) to it } }.groupBy({ it.first }, { it.second }) }
    Label("Uygulamaya göre")
    sections.forEach { (app, items) ->
        val shown = items.filter { matches(it) || (q.isNotBlank() && app.contains(q, true)) }
        if (shown.isNotEmpty()) {
            found += shown.size
            val open = q.isNotBlank() || onlyOn || app in openApps.split('|')
            val onCount = remember(rev, UixSync.rev, openApps) { items.count { prefs.getBoolean(it.key, false) } }
            NCard {
                SettingRow(app, "$onCount / ${items.size}", Icons.Rounded.Apps, onClick = {
                    val l = openApps.split('|').filter { it.isNotEmpty() }
                    openApps = (if (app in l) l - app else l + app).joinToString("|")
                }) { Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null) }
                if (open) shown.forEach { h -> key(h.key, rev) { HookRow(h, prefs) { rev++ } } }
            }
            if (open && app == "Telefon") CallRecCard()
            Spacer(Modifier.height(8.dp))
        }
    }
    if (found == 0) Hint("Sonuç yok")
    if (askOff) Confirm("Tüm hook'ları kapat", "Bütün LSPosed anahtarları kapatılacak ve One UI yenilenecek. Devam?", onYes = {
        val e = prefs.edit()
        HOOK_GROUPS.forEach { g -> g.second.forEach { e.putBoolean(it.key, false) } }
        e.putBoolean("pm_custom", false).putBoolean("icon_order_on", false).putString("ungroup_pkgs", "").apply()
        rev++; su(REFRESH_ONEUI)
    }, onDismiss = { askOff = false })
}

// ───────────────────────── YEDEK / GERİ DÖNÜŞ ─────────────────────────

private const val SNAP = "/sdcard/A/snapshots"

/** settings system/secure/global + A'nın tercihleri anlık görüntüsü. */
fun snapshotCmd(name: String): String {
    val d = "$SNAP/$name"
    return "mkdir -p $d && for n in system secure global; do settings list \$n > $d/\$n.txt; done; " +
        "cp -r /data/data/dev.xumutkx.a/shared_prefs $d/a_prefs 2>/dev/null; echo ok"
}

/** Anlık görüntüye dön: değeri değişmiş anahtarları geri yazar. */
fun restoreCmd(name: String): String {
    val d = "$SNAP/$name"
    return """
        for n in system secure global; do
          [ -f $d/${'$'}n.txt ] || continue
          settings list ${'$'}n > /data/local/tmp/a_cur.txt
          while IFS= read -r line; do
            k=${'$'}{line%%=*}; v=${'$'}{line#*=}
            c=${'$'}(grep -m1 "^${'$'}k=" /data/local/tmp/a_cur.txt | cut -d= -f2-)
            [ "${'$'}c" = "${'$'}v" ] || settings put ${'$'}n "${'$'}k" "${'$'}v" >/dev/null 2>&1
          done < $d/${'$'}n.txt
        done
        rm -f /data/local/tmp/a_cur.txt; echo ok
    """.trimIndent()
}

@Composable
fun BackupScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<String>>(emptyList()) }
    var ask by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun refresh() = scope.launch { list = Root.exec("ls -1 $SNAP 2>/dev/null").out.lines().filter { it.isNotBlank() }.sortedDescending() }
    LaunchedEffect(Unit) {
        // ilk açılışta temel yedek (hiçbir şey değişmeden önceki hal)
        if (!Rules.flag(ctx, "baseline_done")) { Root.exec(snapshotCmd("0-ilk-durum")); Rules.setFlag(ctx, "baseline_done", true) }
        refresh()
    }
    Label("Yedek al")
    NCard {
        Hint(tr("Tüm sistem ayarlarının (system / secure / global) ve A'nın kendi ayarlarının anlık görüntüsü. Bir şey bozulursa seçtiğin ana tek dokunuşla dönersin."))
        NButton(if (busy) "…" else tr("Şimdi yedek al"), Modifier.fillMaxWidth()) {
            busy = true
            scope.launch { Root.exec(snapshotCmd(SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()))); busy = false; refresh() }
        }
        Spacer(Modifier.height(6.dp))
        NOutlined(tr("Good Lock yedeği → Samsung uygulamalarına geri yükle"), Modifier.fillMaxWidth()) {
            scope.launch { Root.exec(SAMSUNG_RESTORE) }
        }
    }
    Label("Geri dönüş noktaları")
    NCard {
        if (list.isEmpty()) Hint(tr("Henüz yedek yok."))
        list.forEach { n ->
            SettingRow(if (n == "0-ilk-durum") tr("İlk durum (A kurulmadan önce)") else n, "$SNAP/$n", Icons.Rounded.Restore, onClick = { ask = n })
        }
    }
    ask?.let { n ->
        Confirm(tr("Geri dön"), tr("Sistem ayarları bu yedekteki hale döndürülecek. Devam?"), onYes = {
            scope.launch { busy = true; Root.exec(restoreCmd(n)); busy = false }
        }, onDismiss = { ask = null })
    }
}
