package dev.xumutkx.a

import androidx.compose.foundation.combinedClickable
import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Rule
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class Mod(val id: String, val title: String, val sub: String, val icon: ImageVector)

val MODULES = listOf(
    Mod("import", "İçe aktar", "Samsung ayarlarını oku · yedekle", Icons.Rounded.CloudDownload),
    Mod("display", "Display", "Hz · DPI · perde · zaman aşımı", Icons.Rounded.Smartphone),
    Mod("rules", "Uygulama kuralları", "Uygulama başına Hz · ses · parlaklık", Icons.AutoMirrored.Rounded.Rule),
    Mod("appvol", "App volume", "Uygulama başına ayrı ses (Samsung)", Icons.Rounded.SpeakerGroup),
    Mod("sound", "Sound", "Ekolayzır · adım · tuşla müzik", Icons.Rounded.GraphicEq),
    Mod("camera", "Camera", "Deklanşör · HAL3 · lensler", Icons.Rounded.PhotoCamera),
    Mod("quick", "QuickStar", "Durum çubuğu · saat · paneller", Icons.Rounded.Tune),
    Mod("regi", "RegiStar", "Back‑Tap · güç menüsü · tuşlar", Icons.Rounded.TouchApp),
    Mod("theme", "Theme", "Monet · overlay · yazı", Icons.Rounded.Palette),
    Mod("matyou", "Material You", "Renk paleti · stiller · hazır temalar", Icons.Rounded.Colorize),
    Mod("hex", "Hex Themer", "Panel · ses · güç · kilit renkleri", Icons.Rounded.ColorLens),
    Mod("apps", "Home Up", "Dondur · hareketler · görev", Icons.Rounded.Apps),
    Mod("battery", "Battery", "Koruma · hızlı şarj", Icons.Rounded.BatteryChargingFull),
    Mod("guard", "Guardians", "Thermal + Memory Guardian", Icons.Rounded.Thermostat),
    Mod("multi", "MultiStar · NavStar", "Çoklu pencere · gezinme çubuğu", Icons.Rounded.VerticalSplit),
    Mod("notif", "Bildirim grupları", "Uygulama başına ayrı / gruplu", Icons.Rounded.ViewAgenda),
    Mod("volpanel", "Ses paneli", "Kendi panelin: yer · renk · boyut", Icons.Rounded.VolumeUp),
    Mod("icons", "İkon · panel dizilimi", "Hızlı panel · durum çubuğu sırası", Icons.Rounded.DragIndicator),
    Mod("lock", "Kilit ekranı", "AOD · kilit · operatör adı", Icons.Rounded.Lock),
    Mod("power", "Güç menüsü", "Düğme ekle · çıkar · sırala", Icons.Rounded.PowerSettingsNew),
    Mod("lsposed", "LSPosed", "One UI hook'ları (OneUIX tarzı)", Icons.Rounded.Extension),
    Mod("backup", "Yedek · geri dön", "Sistem ayarları anlık görüntüsü", Icons.Rounded.Restore),
    Mod("routines", "Routines+", "Saat · uygulama · şarj → makro", Icons.Rounded.AutoMode),
    Mod("shell", "Shell", "Root konsol", Icons.Rounded.Terminal),
    Mod("check", "Kendini test et", "Her modül çalışıyor mu", Icons.Rounded.FactCheck),
)

/** Açılış animasyonları süreç başına bir kez oynar. */
private object Intro { var splash = false; var cards = false }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) Kept.pos.clear()
        val prefs = getSharedPreferences("a", MODE_PRIVATE)
        L.en = prefs.getString("lang", "en") == "en"
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        CoreService.sync(this)
        kotlin.concurrent.thread { runCatching { QsGrid.fix(this) }; runCatching { showAllIconsOnce(this) }; runCatching { importHomeUpOnce(this) }; runCatching { importHomeUpMoreOnce(this) }; runCatching { clockRightOnce(this) }; runCatching { kotlinx.coroutines.runBlocking { IconSkip.once(this@MainActivity) } }; runCatching { if (IconStore.purgeDefaults(this) > 0) Root.execBlocking("$ICON_CACHE; $REFRESH_ONEUI") } }
        setContent {
            var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
            LaunchedEffect(dark) {
                val bar = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(bar, bar)
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()))
            }
            ATheme(dark) {
                var onboarded by remember { mutableStateOf(prefs.getBoolean("onboarded", false)) }
                var splash by rememberSaveable { mutableStateOf(!Intro.splash) }
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    DotGrid(Modifier.fillMaxSize())
                    AnimatedContent(
                        targetState = when { splash -> 0; !onboarded -> 1; else -> 2 },
                        transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(300)) }, label = "root"
                    ) { s ->
                        when (s) {
                            0 -> Splash { splash = false; Intro.splash = true }
                            1 -> Onboarding { onboarded = true; prefs.edit().putBoolean("onboarded", true).apply() }
                            else -> App(dark) { dark = it; prefs.edit().putBoolean("dark", it).apply() }
                        }
                    }
                    GuardDialog()
                }
            }
        }
    }
}

// ───────────────────────── SPLASH ─────────────────────────
@Composable
fun Splash(done: () -> Unit) {
    val scale = remember { Animatable(0.6f) }
    val dot = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 600f))
        dot.animateTo(1f, tween(150))
        delay(100); done()
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.scale(scale.value)) {
            Text("A", style = MaterialTheme.typography.displaySmall, fontSize = 120.sp)
            Box(Modifier.padding(top = 30.dp).size(18.dp).scale(dot.value).clip(CircleShape).background(NRed))
        }
    }
}

// ───────────────────────── ONBOARDING ─────────────────────────
@Composable
fun Onboarding(finish: () -> Unit) {
    val su = rememberSu()
    var step by remember { mutableIntStateOf(0) }
    var root by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(step, root) { if (step == 1 && root == null) root = Root.check() }

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(4) { i ->
                val w by animateDpAsState(if (i == step) 28.dp else 8.dp, label = "dot")
                Box(Modifier.height(8.dp).width(w).clip(CircleShape).background(if (i <= step) NRed else MaterialTheme.colorScheme.outline))
            }
        }
        AnimatedContent(step, Modifier.weight(1f), transitionSpec = {
            (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
        }, label = "ob") { s ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                when (s) {
                    0 -> {
                        IconBadge(Icons.Rounded.AutoAwesome, 72, Color.White, NRed)
                        Spacer(Modifier.height(24.dp))
                        Text(tr("Hoş geldin."), style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(10.dp))
                        Text(tr("Good Lock'un dokuz uygulaması tek bir 1 MB'lık uygulamada: Display, Sound, Camera, QuickStar, RegiStar, Theme Park, Home Up ve Hex."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    1 -> {
                        IconBadge(Icons.Rounded.Security, 72, Color.White, if (root == false) NRed else Color.Black)
                        Spacer(Modifier.height(24.dp))
                        Text(tr("Root erişimi"), style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(10.dp))
                        Text(when (root) {
                            true -> tr("✓ Root verildi. Magisk / KernelSU / APatch hepsi çalışır.")
                            false -> tr("Root bulunamadı. Root yöneticinde A'ya izin ver ve tekrar dene.")
                            null -> tr("Kontrol ediliyor…")
                        }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (root == false) { Spacer(Modifier.height(16.dp)); NOutlined(tr("Tekrar dene")) { root = null } }
                    }
                    2 -> {
                        IconBadge(Icons.Rounded.Accessibility, 72, Color.White, Color.Black)
                        Spacer(Modifier.height(24.dp))
                        Text(tr("Arka plan servisi"), style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(10.dp))
                        Text(tr("Uygulama başına kurallar, ekran perdesi ve ses tuşuyla müzik kontrolü için erişilebilirlik servisi root ile açılır."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        NButton(tr("Servisi aç")) { su(ENABLE_A11Y) }
                    }
                    else -> {
                        IconBadge(Icons.Rounded.CloudDownload, 72, Color.White, NRed)
                        Spacer(Modifier.height(24.dp))
                        Text(tr("Samsung'dan taşı"), style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(10.dp))
                        Text(tr("Good Lock modülleri hâlâ yüklüyse “İçe aktar” bölümünden tüm açık/kapalı ayarlarını okuyup yedekleyebilirsin."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) TextButton({ step-- }) { Text(tr("GERİ"), fontFamily = Mono, color = MaterialTheme.colorScheme.onSurface) }
            Spacer(Modifier.weight(1f))
            NButton(if (step == 3) tr("Başla") else tr("İleri")) { if (step == 3) finish() else step++ }
        }
    }
}

// ───────────────────────── APP SHELL ─────────────────────────
@Composable
fun App(dark: Boolean, setDark: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    var screen by rememberSaveable { mutableStateOf("home") }
    LaunchedEffect(screen) { Rules.setStr(ctx, "last_screen", screen) }
    val holder = rememberSaveableStateHolder()
    var root by remember { mutableStateOf(Root.available) }
    LaunchedEffect(Unit) { if (root == null) root = Root.check() }
    BackHandler(screen != "home") { screen = "home" }
    LaunchedEffect(Unit) { UixSync.run(ctx) }

    Box(Modifier.fillMaxSize()) {
    AnimatedContent(screen, transitionSpec = {
        if (targetState != "home")
            (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(260))) togetherWith
                (fadeOut(tween(180)) + scaleOut(targetScale = 0.96f))
        else
            (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f)) togetherWith
                (slideOutHorizontally(tween(260)) { it / 4 } + fadeOut(tween(200)))
    }, label = "nav") { s ->
        holder.SaveableStateProvider(s) { Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (s == "home") Home(root, dark, setDark) { screen = it }
            else {
                val m = MODULES.first { it.id == s }
                Header(m, onBack = { screen = "home" })
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (s) {
                        "display" -> Page(s) { DisplayScreen() }
                        "rules" -> RulesScreen()
                        "sound" -> Page(s) { SoundScreen() }
                        "appvol" -> AppVolumeScreen()
                        "camera" -> Page(s) { CameraScreen() }
                        "quick" -> Page(s) { QuickScreen() }
                        "regi" -> Page(s) { RegiScreen() }
                        "theme" -> ThemeScreen()
                        "matyou" -> MaterialYouScreen()
                        "apps" -> AppsScreen()
                        "battery" -> Page(s) { BatteryScreen() }
                        "shell" -> ShellScreen()
                        "hex" -> Page(s) { HexScreen() }
                        "check" -> Page(s) { CheckScreen() }
                        "guard" -> Page(s) { ThermalSection(); MemorySection() }
                        "multi" -> Page(s) { MultiNavSection() }
                        "lsposed" -> Page(s) { LsposedScreen() }
                        "backup" -> Page(s) { BackupScreen() }
                        "routines" -> Page(s) { RoutinesScreen() }
                        "import" -> ImportScreen()
                        "notif" -> NotifGroupScreen()
                        "volpanel" -> Page(s) { VolumePanelScreen() }
                        "icons" -> Page(s) { IconLayoutScreen() }
                        "lock" -> Page(s) { LockScreen() }
                        "power" -> Page(s) { PowerMenuScreen() }
                    }
                }
            }
        } }
    }
    StatusBanners(Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
fun Page(key: String, content: @Composable ColumnScope.() -> Unit) {
    DisposableEffect(key) { onDispose { Kept.pos.remove(key) } } // bölümden çıkıp girince en baştan
    Column(Modifier.fillMaxSize().verticalScroll(rememberKeptScroll(key)).padding(horizontal = 16.dp)) {
        content()
        Spacer(Modifier.navigationBarsPadding().height(48.dp))
    }
}

@Composable
fun Header(m: Mod, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Geri")) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(tr(m.title).uppercase(), style = MaterialTheme.typography.headlineSmall, maxLines = 1)
            Text(tr(m.sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        IconBadge(m.icon, 40, Color.White, NRed)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Home(root: Boolean?, dark: Boolean, setDark: (Boolean) -> Unit, open: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val su = rememberSu()
    var curtain by remember { mutableStateOf(false) }
    var keep by remember { mutableStateOf(Rules.flag(ctx, "keep_on_global")) }
    var shown by remember { mutableStateOf(Intro.cards) }
    var q by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { shown = true; delay(800); Intro.cards = true }
    val results = remember(q, L.en) {
        if (q.isBlank()) emptyList() else SEARCH_INDEX.entries.filter { (t, _) ->
            val info = INFO[t]
            listOf(t, tr(t), info?.tr ?: "", info?.en ?: "").any { it.contains(q.trim(), ignoreCase = true) }
        }.take(60)
    }

    // SystemUI kancaları çökme koruması yüzünden kapandıysa ya da yeni sürüm yeniden başlatma bekliyorsa ana ekranda söyle
    var sui by remember { mutableStateOf<HookState.Sui?>(null) }
    val scopeH = rememberCoroutineScope()
    LaunchedEffect(root) { if (root == true) sui = HookState.systemUi(ctx) }

    LazyVerticalGrid(
        state = rememberKeptGrid("home"),
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().navigationBarsPadding()
    ) {
        if (sui == HookState.Sui.GUARD_OFF) item(span = { GridItemSpan(2) }) {
            NCard {
                Hint("SystemUI kancaları kapalı: SystemUI kısa sürede çok kez yeniden başladı. Saat, kilit ekranı ve ikon ayarları bu yüzden çalışmıyor.")
                NButton("Kancaları yeniden aç", Modifier.fillMaxWidth()) {
                    scopeH.launch { Root.exec(HookState.UNGUARD); delay(6000); sui = HookState.systemUi(ctx) }
                }
            }
        }
        item(span = { GridItemSpan(2) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.combinedClickable(onLongClick = { open("shell") }, onClick = {}), verticalAlignment = Alignment.Top) {
                        Text("A", style = MaterialTheme.typography.displaySmall, fontSize = 56.sp)
                        Box(Modifier.padding(top = 14.dp).size(10.dp).clip(CircleShape).background(NRed))
                    }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(44.dp).clip(CircleShape).border(1.dp, cs.outline, CircleShape).clickable {
                        L.en = !L.en; Rules.setStr(ctx, "lang", if (L.en) "en" else "tr")
                    }, contentAlignment = Alignment.Center) { Text(if (L.en) "EN" else "TR", fontFamily = Mono, fontSize = 13.sp) }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(44.dp).clip(CircleShape).border(1.dp, cs.outline, CircleShape).clickable { setDark(!dark) }, contentAlignment = Alignment.Center) {
                        Icon(if (dark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, "Tema")
                    }
                }
                Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(26.dp)).background(cs.primary).padding(18.dp)) {
                    Text(Build.MODEL.uppercase(), color = cs.onPrimary, fontFamily = Mono, fontSize = 22.sp)
                    Text("Android ${Build.VERSION.RELEASE} · SDK ${Build.VERSION.SDK_INT} · ${Build.MANUFACTURER}", color = cs.onPrimary.copy(alpha = .6f), fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (root == true) Color(0xFF00C853) else NRed))
                        Spacer(Modifier.width(8.dp))
                        Text(when (root) { true -> "ROOT AKTİF"; false -> tr("ROOT YOK"); null -> tr("KONTROL…") }, color = cs.onPrimary, style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(14.dp))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (ctx.a11yOn()) Color(0xFF00C853) else cs.onPrimary.copy(alpha = .3f)))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("SERVİS"), color = cs.onPrimary, style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(top = 12.dp), placeholder = { Text(tr("Ayarlarda ara…")) }, singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = { if (q.isNotEmpty()) IconButton({ q = "" }) { Icon(Icons.Rounded.Close, null) } },
                    colors = nFieldColors(), shape = RoundedCornerShape(22.dp))
                if (q.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    if (results.isEmpty()) Hint(tr("Sonuç yok"))
                    results.forEach { (t, mod) ->
                        val m = MODULES.firstOrNull { it.id == mod }
                        SettingRow(t, (m?.let { tr(it.title) + " · " } ?: "") + (INFO[t]?.text ?: ""), m?.icon ?: Icons.Rounded.Settings,
                            onClick = { Focus.title = t; q = ""; open(mod) })
                    }
                    return@Column
                }
                Label(tr("Hızlı"))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickTile(Icons.Rounded.Contrast, tr("Perde"), curtain, Modifier.weight(1f)) { curtain = !curtain; AService.setCurtain(curtain) }
                    QuickTile(Icons.Rounded.WbSunny, tr("Açık tut"), keep, Modifier.weight(1f)) { keep = !keep; Rules.setFlag(ctx, "keep_on_global", keep); AService.instance?.keepOn(keep) }
                    QuickTile(Icons.Rounded.RestartAlt, "One UI", false, Modifier.weight(1f)) { su(REFRESH_ONEUI) }
                    QuickTile(Icons.Rounded.Healing, tr("Kurtar"), false, Modifier.weight(1f)) { curtain = false; AService.setCurtain(false); su(PANIC_CMD) }
                    QuickTile(Icons.Rounded.Screenshot, tr("Görüntü"), false, Modifier.weight(1f)) { su("sleep 1; input keyevent 120") }
                }
                Label(tr("Modüller"))
            }
        }
        if (q.isBlank()) itemsIndexed(MODULES.filter { it.id != "shell" }) { i, m ->
            val a by animateFloatAsState(if (shown) 1f else 0f, tween(300, delayMillis = 25 * minOf(i, 8)), label = "in")
            val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val down by src.collectIsPressedAsState()
            val zoom by animateFloatAsState(if (down) 0.95f else 1f, spring(dampingRatio = 0.55f), label = "card")
            Column(
                Modifier
                    .graphicsLayer { alpha = a; translationY = (1 - a) * 40f; scaleX = zoom; scaleY = zoom }
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(cs.surfaceContainer)
                    .border(1.dp, cs.outline, RoundedCornerShape(26.dp))
                    .clickable(src, androidx.compose.foundation.LocalIndication.current) { open(m.id) }
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(m.icon, 40, if (i == 0) Color.White else cs.onSurface, if (i == 0) NRed else cs.surfaceContainerHighest)
                    Spacer(Modifier.weight(1f))
                    Text("%02d".format(i + 1), fontFamily = Mono, color = cs.onSurfaceVariant, fontSize = 12.sp)
                }
                Spacer(Modifier.weight(1f))
                Text(tr(m.title), fontFamily = Mono, fontSize = 17.sp, maxLines = 1, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(tr(m.sub), color = cs.onSurfaceVariant, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2)
            }
        }
    }
}

@Composable
fun QuickTile(icon: ImageVector, label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (on) NRed else cs.surfaceContainer, label = "qt")
    val touch = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f), label = "press")
    Column(
        modifier.scale(press).clip(RoundedCornerShape(20.dp)).background(bg).border(1.dp, if (on) NRed else cs.outline, RoundedCornerShape(20.dp))
            .clickable(touch, androidx.compose.foundation.LocalIndication.current, onClick = onClick).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = if (on) Color.White else cs.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 11.sp, fontFamily = Mono, color = if (on) Color.White else cs.onSurface, maxLines = 1)
    }
}
