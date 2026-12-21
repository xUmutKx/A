package dev.xumutkx.a

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Başlığın yanındaki küçük (i) — dokununca açıklama + önizleme açılır. */
@Composable
fun InfoDot(title: String) {
    val info = infoFor(title) ?: return
    var open by remember { mutableStateOf(false) }
    Icon(Icons.Outlined.Info, null, Modifier.padding(start = 6.dp).size(16.dp).clip(CircleShape).clickable { open = true },
        tint = MaterialTheme.colorScheme.onSurfaceVariant)
    if (open) InfoSheet(title, info) { open = false }
}

@Composable
fun InfoSheet(title: String, info: Info, onDismiss: () -> Unit) {
    var on by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { while (true) { delay(1800); on = !on } }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(tr(title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(info.text, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
            PhonePreview(info.p, on)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(if (L.en) "Off" else "Kapalı", !on) { on = false }
                Pill(if (L.en) "On" else "Açık", on) { on = true }
            }
        }
    }
}

/** Ayarın etkilediği ekran bölgesini gösteren canlı telefon çizimi. */
@Composable
fun PhonePreview(p: P, on: Boolean) {
    val cs = MaterialTheme.colorScheme
    val pulse by rememberInfiniteTransition(label = "pv").animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pl")
    val hl = NRed.copy(alpha = pulse)
    val t by animateFloatAsState(if (on) 1f else 0f, tween(450), label = "t")
    val fg = cs.onSurface
    val dim = cs.onSurface.copy(alpha = .18f)

    Box(Modifier.width(170.dp).height(330.dp)) {
        // yan tuşlar
        Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = 70.dp).size(4.dp, 44.dp).clip(RoundedCornerShape(2.dp))
            .background(if (p == P.KEYS) hl else dim))
        Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = 124.dp).size(4.dp, 26.dp).clip(RoundedCornerShape(2.dp))
            .background(if (p == P.KEYS) hl else dim))
        Column(
            Modifier.padding(end = 4.dp).fillMaxSize().clip(RoundedCornerShape(26.dp)).background(Color.Black)
                .border(2.dp, cs.outline, RoundedCornerShape(26.dp)).padding(8.dp)
        ) {
            if (p == P.BACK) { BackOfPhone(t, hl); return@Column }
            // ── durum çubuğu ──
            Row(
                Modifier.fillMaxWidth().height(16.dp).then(if (p == P.STATUS) Modifier.border(1.dp, hl, RoundedCornerShape(6.dp)) else Modifier)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (p == P.STATUS && on) "12:34:56" else "12:34", color = Color.White, fontSize = 8.sp, fontFamily = Mono)
                Spacer(Modifier.weight(1f))
                repeat(if (p == P.STATUS && on) 1 else 3) { Box(Modifier.padding(start = 3.dp).size(5.dp).clip(CircleShape).background(Color.White.copy(.7f))) }
                Box(Modifier.padding(start = 4.dp).size(12.dp, 6.dp).border(1.dp, Color.White, RoundedCornerShape(2.dp)))
                if (p == P.STATUS && on) Text(" 85%", color = Color.White, fontSize = 7.sp)
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (p) {
                    P.NOTIF -> Column {
                        repeat(3) { k ->
                            val h = if (k == 0) (22 + 26 * t).dp else 22.dp
                            Box(Modifier.fillMaxWidth().padding(bottom = 4.dp).height(h).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1C1C1C))
                                .then(if (k == 0) Modifier.border(1.dp, hl, RoundedCornerShape(8.dp)) else Modifier)) {
                                Column(Modifier.padding(6.dp)) {
                                    Box(Modifier.size(50.dp, 4.dp).background(Color.White.copy(.8f)))
                                    Spacer(Modifier.height(3.dp)); Box(Modifier.size(80.dp, 3.dp).background(Color.White.copy(.4f)))
                                    if (k == 0 && t > .5f) { Spacer(Modifier.height(3.dp)); repeat(3) { Box(Modifier.padding(bottom = 3.dp).size(110.dp, 3.dp).background(Color.White.copy(.3f))) } }
                                }
                            }
                        }
                    }
                    P.QS -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF151515)).border(1.dp, hl, RoundedCornerShape(12.dp)).padding(8.dp)) {
                        repeat(3) { r -> Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(4) { c ->
                                val act = (r * 4 + c) % 3 == 0 && t > .5f
                                Box(Modifier.size(26.dp).clip(CircleShape).background(if (act) NRed else Color(0xFF2A2A2A)))
                            }
                        } }
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color(0xFF2A2A2A))) {
                            Box(Modifier.fillMaxWidth(0.3f + 0.5f * t).fillMaxHeight().clip(CircleShape).background(Color.White))
                        }
                    }
                    P.LOCK -> Column(Modifier.fillMaxSize().border(1.dp, hl, RoundedCornerShape(12.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(30.dp))
                        Text("12:34", color = Color.White, fontSize = 30.sp, fontFamily = Mono)
                        Text("Pzt 21 Ara", color = Color.White.copy(.6f), fontSize = 8.sp)
                        Spacer(Modifier.weight(1f))
                        Row(Modifier.alpha(1f - t * .9f).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(60.dp)) {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(Color.White.copy(.5f))); Box(Modifier.size(16.dp).clip(CircleShape).background(Color.White.copy(.5f)))
                        }
                    }
                    P.CAMERA -> Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Color(0xFF202A30)).border(1.dp, hl, RoundedCornerShape(10.dp))) {
                        Box(Modifier.align(Alignment.Center).size((50 + 20 * t).dp).border(1.dp, Color.White.copy(.6f), RoundedCornerShape(4.dp)))
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).size(34.dp).clip(CircleShape).background(Color.White)
                            .border(3.dp, if (t > .5f) NRed else Color.Gray, CircleShape))
                    }
                    P.VOLUME -> Box(Modifier.fillMaxSize()) {
                        AppGrid(dim)
                        Box(Modifier.align(Alignment.CenterEnd).width(26.dp).height(120.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF1C1C1C)).border(1.dp, hl, RoundedCornerShape(13.dp))) {
                            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.25f + 0.55f * t).clip(RoundedCornerShape(13.dp)).background(Color.White))
                        }
                    }
                    P.BATTERY -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Box(Modifier.size(50.dp, 90.dp).border(2.dp, hl, RoundedCornerShape(8.dp)).padding(4.dp)) {
                            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.3f + 0.55f * t).clip(RoundedCornerShape(4.dp)).background(if (t > .5f) Color(0xFF00C853) else Color.White))
                        }
                        Text("${(30 + 55 * t).toInt()}%", color = Color.White, fontFamily = Mono, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                    P.WINDOW -> Column(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1C1C1C)).border(1.dp, hl, RoundedCornerShape(8.dp)))
                        Box(Modifier.height((4 + 2 * t).dp))
                        Box(Modifier.fillMaxWidth().weight(0.4f + 0.6f * t).clip(RoundedCornerShape(8.dp)).background(Color(0xFF262626)).border(1.dp, hl, RoundedCornerShape(8.dp)))
                    }
                    P.THERMAL -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Box(Modifier.size(18.dp, 110.dp).clip(CircleShape).background(Color(0xFF222222)).border(1.dp, hl, CircleShape)) {
                            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.85f - 0.4f * t).clip(CircleShape).background(NRed))
                        }
                        Text("${(46 - 9 * t).toInt()}°C", color = Color.White, fontFamily = Mono, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                    P.MEMORY -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                        Text("RAM", color = Color.White, fontSize = 9.sp, fontFamily = Mono)
                        Row(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(4.dp)).border(1.dp, hl, RoundedCornerShape(4.dp))) {
                            Box(Modifier.weight(0.35f).fillMaxHeight().background(Color.White))
                            Box(Modifier.weight(0.05f + 0.3f * t).fillMaxHeight().background(NRed))
                            Box(Modifier.weight(0.6f - 0.3f * t).fillMaxHeight().background(Color(0xFF2A2A2A)))
                        }
                        Spacer(Modifier.height(10.dp))
                        repeat(4) { k -> Box(Modifier.padding(bottom = 4.dp).fillMaxWidth().height(14.dp).alpha(if (k < 2 || t > .5f) 1f else .2f).clip(RoundedCornerShape(4.dp)).background(Color(0xFF1C1C1C))) }
                    }
                    P.SCREEN -> Box(Modifier.fillMaxSize().border(1.dp, hl, RoundedCornerShape(10.dp))) {
                        AppGrid(Color.White.copy(.5f))
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f * (1 - t))))
                    }
                    else -> AppGrid(if (p == P.APPS || p == P.SYSTEM) Color.White.copy(.25f + .5f * t) else dim, p == P.APPS && t > .5f)
                }
            }
            // ── gezinme çubuğu ──
            val navA by animateFloatAsState(if (p == P.NAV && on) 0f else 1f, tween(400), label = "nav")
            Box(Modifier.fillMaxWidth().height(14.dp).then(if (p == P.NAV) Modifier.border(1.dp, hl, RoundedCornerShape(6.dp)) else Modifier), contentAlignment = Alignment.Center) {
                Box(Modifier.alpha(navA).size(44.dp, 4.dp).clip(CircleShape).background(Color.White.copy(.8f)))
            }
        }
    }
}

@Composable
private fun AppGrid(c: Color, badges: Boolean = false) {
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(4) { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(4) { k -> Box { Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(c))
                if (badges && k % 2 == 0) Box(Modifier.align(Alignment.TopEnd).offset(3.dp, (-3).dp).size(8.dp).clip(CircleShape).background(NRed)) } }
        } }
    }
}

@Composable
private fun BackOfPhone(t: Float, hl: Color) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.padding(6.dp).size(46.dp, 60.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF1C1C1C)))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            repeat(2) { k -> Box(Modifier.padding(4.dp).size((14 + 26 * t * (k + 1) / 2).dp).clip(CircleShape).border(2.dp, hl, CircleShape)) }
            Text(if (t > .5f) "tap · tap" else "", color = Color.White, fontSize = 9.sp, fontFamily = Mono)
        }
    }
}

