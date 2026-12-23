package dev.xumutkx.a

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

/** LockStar yerine: kilit ekranı parçalarının yeri ve boyutu. */
@Composable
fun LockLayout() {
    val prefs = LocalContext.current.hookPrefs()
    var part by remember { mutableStateOf("icon") }
    var rev by remember { mutableIntStateOf(0) }

    @Composable
    fun row(title: String, key: String, def: Int, range: ClosedFloatingPointRange<Float>) {
        var v by remember(key, rev) { mutableIntStateOf(prefs.getString(key, null)?.toIntOrNull() ?: def) }
        Text(tr(title) + ": $v", style = MaterialTheme.typography.bodyMedium)
        Slider(v.toFloat(), { v = it.roundToInt() }, valueRange = range,
            onValueChangeFinished = { prefs.edit().putString(key, v.toString()).apply(); Restart.need("sui_lock_layout") },
            colors = SliderDefaults.colors(thumbColor = NRed, activeTrackColor = NRed))
    }

    Label("Yer ve boyut")
    NCard {
        PillRow {
            listOf("icon" to "Kilit simgesi", "shortcut" to "Alt kısayollar", "owner" to "İletişim yazısı", "punch" to "Yüz halkası").forEach { (k, n) ->
                Pill(n, part == k) { part = k }
            }
        }
        row("Sağa / sola", "lk_${part}_x", 0, -200f..200f)
        row("Aşağı / yukarı", "lk_${part}_y", 0, -400f..400f)
        row("Boyut %", "lk_${part}_s", 100, 50f..200f)
        NOutlined("Sıfırla", androidx.compose.ui.Modifier) {
            prefs.edit().remove("lk_${part}_x").remove("lk_${part}_y").remove("lk_${part}_s").apply()
            rev++; Restart.need("sui_lock_layout")
        }
    }
}
