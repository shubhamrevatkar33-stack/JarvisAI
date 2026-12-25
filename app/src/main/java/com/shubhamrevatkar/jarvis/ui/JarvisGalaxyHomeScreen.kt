package com.shubhamrevatkar.jarvis.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shubhamrevatkar.jarvis.R
import kotlin.math.*
import kotlin.random.Random

data class MilkyWayNode(
    val label: String,
    val color: Color,
    val inner: Boolean,
    val baseDeg: Float,
    val onClick: () -> Unit
)

/**
 * V24.0 FINAL — Clean, ZERO-OVERLAP Universal Milky Way Galaxy Home Screen!
 * - Deep-space swirling particle nebula (130+ twinkling stardust droplets rotating continuously).
 * - Clean Top HUD: Time-of-Day greeting ("Good Afternoon, Shubham") + Live GPS & Weather badge.
 * - Center: Glowing Holographic JARVIS / LISA Face inside rotating energy rings.
 * - Smooth orbiting tappable Planet Options around the center core (NO cluttered cards behind!).
 * - Bottom Dock: Talk Mic + Switch Persona + Classic HUD toggle (ZERO old options lost!).
 */
@Composable
fun JarvisGalaxyHomeScreen(
    persona: String,
    greeting: String,
    gpsLabel: String,
    weatherText: String,
    statusText: String,
    lastReply: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    nodes: List<MilkyWayNode>,
    onMicClick: () -> Unit,
    onSwitchPersona: () -> Unit,
    onOpenClassicHud: () -> Unit,
    onOpenAllModules: () -> Unit
) {
    val isLisa = persona.equals("LISA", ignoreCase = true)
    val accent = if (isLisa) Color(0xFFFF66B2) else Color(0xFF00E5FF)
    val inf = rememberInfiniteTransition(label = "mw")
    val spinSlow by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(36000, easing = LinearEasing)), label = "s1")
    val spinFast by inf.animateFloat(360f, 0f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "s2")
    val pulse by inf.animateFloat(0.92f, 1.10f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "p")

    val stars = remember {
        val rnd = Random(2026)
        List(130) {
            Triple(rnd.nextFloat() * 360f, 0.16f + rnd.nextFloat() * 0.42f, 1.4f + rnd.nextFloat() * 2.8f)
        }
    }
    val density = LocalDensity.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(if (isLisa) Color(0xFF1E0826) else Color(0xFF061C38), Color(0xFF02060F), Color(0xFF010308))
                )
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Clean Top Header (Zero Overlap!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xAA041024), RoundedCornerShape(14.dp))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(greeting, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Text("GPS: $gpsLabel", color = Color(0xFF00E676), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .background(accent.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(weatherText, color = Color(0xFF00E676), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 2. Center Universal Milky Way Galaxy Core + Orbiting Planets!
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val wPx = with(density) { maxWidth.toPx() }
            val hPx = with(density) { maxHeight.toPx() }
            val cx = wPx / 2f
            val cy = hPx / 2f
            val rxIn = wPx * 0.34f
            val ryIn = hPx * 0.21f
            val rxOut = wPx * 0.42f
            val ryOut = hPx * 0.34f

            // Swirling Milky Way stardust particles + glowing orbit ellipses
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawOval(accent.copy(alpha = 0.24f), Offset(cx - rxIn, cy - ryIn), androidx.compose.ui.geometry.Size(rxIn * 2f, ryIn * 2f), style = Stroke(1.6f))
                drawOval(accent.copy(alpha = 0.15f), Offset(cx - rxOut, cy - ryOut), androidx.compose.ui.geometry.Size(rxOut * 2f, ryOut * 2f), style = Stroke(1.3f))

                // Rotating particle spiral arms
                stars.forEachIndexed { idx, (a0, radFrac, sz) ->
                    val speed = if (idx % 2 == 0) spinSlow else spinFast
                    val rad = (a0 + speed) * (PI / 180.0)
                    val sx = cx + (min(wPx, hPx) * radFrac) * cos(rad).toFloat()
                    val sy = cy + (min(wPx, hPx) * radFrac * 0.82f) * sin(rad).toFloat()
                    val col = when {
                        idx % 5 == 0 -> accent
                        idx % 7 == 0 -> Color(0xFFFFB703)
                        else -> Color.White.copy(alpha = 0.55f)
                    }
                    drawCircle(col, radius = sz, center = Offset(sx, sy))
                }
                // Glowing core aura
                drawCircle(
                    brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent), Offset(cx, cy), 145f * pulse),
                    radius = 145f * pulse, center = Offset(cx, cy)
                )
            }

            // Center JARVIS / LISA Holographic Face!
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .border(2.5.dp, accent, CircleShape)
                    .background(Color(0xFF06162C))
                    .clickable { onMicClick() },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = if (isLisa) R.drawable.lisa_avatar else R.drawable.jarvis_standing),
                    contentDescription = persona,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Smoothly Orbiting Planet Buttons (Zero overlap with any cards!)
            nodes.forEach { n ->
                val deg = n.baseDeg + if (n.inner) spinFast else spinSlow
                val rad = deg * (PI / 180.0)
                val rx = if (n.inner) rxIn else rxOut
                val ry = if (n.inner) ryIn else ryOut
                val px = cx + rx * cos(rad).toFloat()
                val py = cy + ry * sin(rad).toFloat()
                val halfW = with(density) { 38.dp.toPx() }
                val halfH = with(density) { 14.dp.toPx() }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset((px - halfW).roundToInt(), (py - halfH).roundToInt()) }
                        .background(Color(0xDD041226), RoundedCornerShape(50))
                        .border(1.3.dp, n.color, RoundedCornerShape(50))
                        .clickable { n.onClick() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(n.label, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 3. Clean AI Status / Reply Strip
        Text(
            text = when {
                isListening -> "Listening (Hindi / English)..."
                isSpeaking -> "$persona speaking..."
                lastReply.isNotBlank() -> lastReply.take(100)
                else -> statusText
            },
            color = accent.copy(alpha = 0.92f),
            fontSize = 11.sp,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x99041024), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp)
        )

        Spacer(Modifier.height(8.dp))

        // 4. Clean Bottom Control Dock (Zero Old Features Lost!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(Color(0xFF0A1D35), RoundedCornerShape(12.dp))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable { onOpenClassicHud() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Classic HUD", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(if (isListening) Color(0xFF00E676) else accent)
                    .clickable { onMicClick() },
                contentAlignment = Alignment.Center
            ) {
                Text(if (isListening) "●" else "MIC", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(Color(0xFF0A1D35), RoundedCornerShape(12.dp))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable { onSwitchPersona() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(if (isLisa) "JARVIS" else "LISA", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(Color(0xFF1B1238), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFA855F7), RoundedCornerShape(12.dp))
                    .clickable { onOpenAllModules() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("All", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
