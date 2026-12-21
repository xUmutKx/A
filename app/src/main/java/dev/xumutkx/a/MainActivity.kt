package dev.xumutkx.a

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class Mod(val id: String, val title: String, val sub: String)

val MODULES = listOf(
    Mod("import", "İçe aktar", "Samsung Good Lock ayarlarını oku · yedekle · aktar"),
    Mod("display", "Display", "Hz · çözünürlük · DPI · animasyon"),
    Mod("sound", "Sound", "Ses akışları · adım · mono · denge"),
    Mod("camera", "Camera", "Deklanşör sesi · HAL3 · kamera bilgisi"),
    Mod("quick", "QuickStar", "Durum çubuğu ikonları · saat · pil"),
    Mod("regi", "RegiStar", "Güç menüsü · yeniden başlatma · aksiyonlar"),
    Mod("theme", "Theme", "Monet renk · overlay · yazı boyutu"),
    Mod("apps", "Home Up", "Uygulama dondur · durdur · temizle"),
    Mod("shell", "Shell", "Root konsol"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("a", MODE_PRIVATE)
        setContent {
            var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
            LaunchedEffect(dark) {
                val bar = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(bar, bar)
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()))
            }
            ATheme(dark) {
                App(dark) { dark = it; prefs.edit().putBoolean("dark", it).apply() }
            }
        }
    }
}

@Composable
fun App(dark: Boolean, setDark: (Boolean) -> Unit) {
    var screen by rememberSaveable { mutableStateOf("home") }
    var root by remember { mutableStateOf(Root.available) }
    LaunchedEffect(Unit) { if (root == null) root = Root.check() }
    BackHandler(screen != "home") { screen = "home" }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DotGrid(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            if (screen == "home") Home(root, dark, setDark) { screen = it }
            else {
                val m = MODULES.first { it.id == screen }
                Header(m.title, onBack = { screen = "home" })
                when (screen) {
                    "display" -> Page { DisplayScreen() }
                    "sound" -> Page { SoundScreen() }
                    "camera" -> Page { CameraScreen() }
                    "quick" -> Page { QuickScreen() }
                    "regi" -> Page { RegiScreen() }
                    "theme" -> ThemeScreen()
                    "apps" -> AppsScreen()
                    "shell" -> ShellScreen()
                    "import" -> ImportScreen()
                }
            }
        }
    }
}

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp), content = content)
}

@Composable
fun Header(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) { Text("←", fontSize = 20.sp) }
        Spacer(Modifier.width(14.dp))
        Text(title.uppercase(), style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
fun Home(root: Boolean?, dark: Boolean, setDark: (Boolean) -> Unit, open: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(2) }) {
            Column(Modifier.padding(bottom = 8.dp, top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("A", style = MaterialTheme.typography.displaySmall, fontSize = 56.sp)
                    Box(Modifier.padding(start = 4.dp, bottom = 30.dp).size(10.dp).clip(CircleShape).background(NRed))
                    Spacer(Modifier.weight(1f))
                    Pill(if (dark) "● SİYAH" else "○ BEYAZ") { setDark(!dark) }
                }
                Spacer(Modifier.height(6.dp))
                val (txt, col) = when (root) {
                    true -> "ROOT ERİŞİMİ VAR" to cs.onSurface
                    false -> "ROOT YOK — çoğu özellik çalışmaz" to NRed
                    null -> "ROOT KONTROL EDİLİYOR…" to cs.onSurfaceVariant
                }
                Text(txt, style = MaterialTheme.typography.labelSmall, color = col)
            }
        }
        itemsIndexed(MODULES) { i, m ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (i == 0) cs.primary else cs.surfaceContainer)
                    .border(1.dp, if (i == 0) cs.primary else cs.outline, RoundedCornerShape(26.dp))
                    .clickable { open(m.id) }
                    .padding(16.dp)
            ) {
                val fg = if (i == 0) cs.onPrimary else cs.onSurface
                Text("%02d".format(i + 1), fontFamily = Mono, color = if (i == 0) fg.copy(alpha = .6f) else NRed, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                Text(m.title, color = fg, fontFamily = Mono, fontSize = 20.sp, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(m.sub, color = fg.copy(alpha = .6f), fontSize = 11.sp, lineHeight = 14.sp)
            }
        }
        item(span = { GridItemSpan(2) }) {
            Text("Root gerekli · Magisk / KernelSU / APatch", Modifier.padding(top = 12.dp).fillMaxWidth(),
                style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
    }
}
