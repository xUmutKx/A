package dev.xumutkx.a

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Icn(val alias: String, val name: String, val bg: Color, val fg: Int)

private val ICONS = listOf(
    Icn("IconDefault", "Siyah", Color.Black, R.drawable.ic_fg),
    Icn("IconLight", "Beyaz", Color.White, R.drawable.ic_fg_light),
    Icn("IconRed", "Kırmızı", NRed, R.drawable.ic_fg_red),
    Icn("IconMono", "Kırmızı nokta", Color.Black, R.drawable.ic_fg_dot),
)

private fun component(ctx: Context, alias: String) = ComponentName(ctx.packageName, "dev.xumutkx.a.$alias")

@Composable
fun AppIconSection() {
    val ctx = LocalContext.current
    var sel by remember { mutableStateOf(Rules.str(ctx, "app_icon", "IconDefault")) }
    Label("Uygulama ikonu")
    NCard {
        Hint("Seçince ana ekrandaki kısayol kaybolursa uygulama çekmecesinden yeniden ekle.")
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            ICONS.forEach { i ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(i.bg)
                        .border(if (sel == i.alias) 3.dp else 1.dp, if (sel == i.alias) NRed else MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable {
                            val pm = ctx.packageManager
                            // önce yenisini aç: aradaki anda hiç başlatıcı simgesi kalmasın
                            (listOf(i) + (ICONS - i)).forEach {
                                pm.setComponentEnabledSetting(component(ctx, it.alias),
                                    if (it == i) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                    PackageManager.DONT_KILL_APP)
                            }
                            sel = i.alias; Rules.setStr(ctx, "app_icon", i.alias)
                        }, contentAlignment = Alignment.Center) {
                        Icon(painterResource(i.fg), tr(i.name), Modifier.requiredSize(96.dp), tint = Color.Unspecified)
                    }
                    Text(tr(i.name), fontSize = 11.sp, fontFamily = Mono)
                }
            }
        }
    }
}
