package com.shubhamrevatkar.jarvis.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shubhamrevatkar.jarvis.core.JarvisV16Agent
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * JARVIS Mark-85 3D Living Command Center UI — faithfully adapted from user's concept (`1000008607.webp`)
 * Commander: Shubham Revatkar (zero fake third-party names!)
 * - Real Android diagnostics (RAM, Storage, Battery, Network, Uptime, Health %)
 * - 3D rotating blue neural sphere + tilted golden-amber & cyan orbit rings
 * - 4-stage live pipeline: LISTENING | THINKING | PLANNING | EXECUTING
 * - Active Tasks, Quick Actions, Emergency Stop, Take Control, PC Connect, Switch to LISA
 */
@Composable
fun JarvisMark85Screen(
    statusText: String,
    lastReply: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    isHandsFree: Boolean,
    amplitude: Float,
    weatherSummary: String,
    voiceEngineLabel: String,
    liveCodeOverlay: String,
    onMicClick: () -> Unit,
    onEmergencyStop: () -> Unit,
    onTakeControl: () -> Unit,
    onSwitchToLisa: () -> Unit,
    onToggleHandsFree: () -> Unit,
    onOpenPcConnect: () -> Unit,
    onOpenWebsiteBuilder: () -> Unit,
    onOpenVoiceGuardian: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHub: () -> Unit,
    isOrbRunning: Boolean = false,
    proBadgeLabel: String = "GO PRO",
    onToggleOrb: () -> Unit = {},
    onOpenPro: () -> Unit = {},
    onToggleTouchGuard: () -> Unit = {},
    onOpenRouteMap: () -> Unit = {},
    onOpenGlobe: () -> Unit = {},
    onOpenTrading: () -> Unit = {},
    onOpenApkTerminal: () -> Unit = {},
    onOpenV17Hub: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("COMMAND", "AI CORE", "VOICE", "SETTINGS")

    var nowClock by remember { mutableStateOf(SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date())) }
    var diag by remember { mutableStateOf(JarvisV16Agent.readDiagnostics(context)) }
    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            nowClock = SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date())
            if (tick % 3 == 0) diag = JarvisV16Agent.readDiagnostics(context)
            tick++
            delay(1000L)
        }
    }

    val inf = rememberInfiniteTransition(label = "jarvis_m85")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "spin")
    val pulse by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse), label = "pulse")
    val wavePhase by inf.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(900, easing = LinearEasing)), label = "wave")

    val cyan = Color(0xFF00E5FF)
    val gold = Color(0xFFF5D76E)
    val bgDeep = Color(0xFF050508)
    val cardBg = Color(0xCC0B0D14)

    val stageIndex = when {
        isListening -> 0
        isThinking -> 1
        liveCodeOverlay.isNotBlank() -> 2
        isSpeaking -> 3
        else -> -1
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF010814), bgDeep, Color(0xFF010A1A)))
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // TOP BAR: Logo + Clock + Status + Commander Shubham Revatkar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(cardBg)
                .border(1.dp, cyan.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("J.A.R.V.I.S.", color = cyan, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Text(nowClock, color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x3300E676))
                    .border(1.dp, Color(0xFF00E676), RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF00E676)))
                Spacer(Modifier.width(5.dp))
                Text("OPERATIONAL", color = Color(0xFF8CFFBC), fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x33FFB020))
                    .border(1.dp, gold, RoundedCornerShape(10.dp))
                    .clickable { onOpenPro() }
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(proBadgeLabel, color = gold, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.clickable { onSwitchToLisa() }) {
                Text("COMMANDER", color = Color(0xFF84C5FF), fontSize = 7.sp)
                Text("Shubham Revatkar", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }

        // TAB BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) Color(0xFF073A6B) else Color(0x88031227))
                        .border(1.dp, if (active) cyan else Color(0x4400C8FF), RoundedCornerShape(9.dp))
                        .clickable {
                            selectedTab = idx
                            if (idx == 3) onOpenSettings()
                        }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active) Color.White else Color(0xFF7CB7E8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // MAIN CONTENT
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // MARK 85 3D NEURAL SPHERE HERO
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(215.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, cyan.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.66f
                    val cy = size.height * 0.50f
                    val r = size.height * 0.27f

                    // Glowing aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(cyan.copy(alpha = 0.30f + 0.16f * pulse), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = r * 1.9f
                        ),
                        center = Offset(cx, cy),
                        radius = r * 1.9f
                    )
                    // Outer concentric rings
                    drawCircle(cyan.copy(alpha = 0.35f), r * 1.38f, Offset(cx, cy), style = Stroke(2f))
                    // Tilted golden-amber orbit ring
                    rotate(degrees = -18f + sin(spin * PI / 180.0).toFloat() * 5f, pivot = Offset(cx, cy)) {
                        drawOval(
                            color = gold.copy(alpha = 0.85f),
                            topLeft = Offset(cx - r * 1.55f, cy - r * 0.35f),
                            size = Size(r * 3.10f, r * 0.70f),
                            style = Stroke(3.2f)
                        )
                    }
                    // Tilted cyan counter-orbit ring
                    rotate(degrees = 22f - sin(spin * PI / 180.0).toFloat() * 4f, pivot = Offset(cx, cy)) {
                        drawOval(
                            color = cyan.copy(alpha = 0.8f),
                            topLeft = Offset(cx - r * 1.48f, cy - r * 0.30f),
                            size = Size(r * 2.96f, r * 0.60f),
                            style = Stroke(2.4f)
                        )
                    }
                    // 3D Neural Sphere mesh
                    drawCircle(cyan.copy(alpha = 0.9f), r, Offset(cx, cy), style = Stroke(2.5f))
                    for (lat in listOf(-0.55f, -0.2f, 0.2f, 0.55f)) {
                        val ly = cy + r * lat
                        val lr = r * sqrt((1f - lat * lat).coerceAtLeast(0.01f))
                        drawOval(cyan.copy(alpha = 0.45f), Offset(cx - lr, ly - lr * 0.22f), Size(lr * 2f, lr * 0.44f), style = Stroke(1.3f))
                    }
                    val spinW = abs(cos(spin * PI / 180.0).toFloat()) * r
                    drawOval(Color.White.copy(alpha = 0.55f), Offset(cx - spinW.coerceAtLeast(4f), cy - r), Size(spinW.coerceAtLeast(4f) * 2f, r * 2f), style = Stroke(1.5f))
                }

                // Mark 85 title + live diagnostics on left side
                Column(
                    modifier = Modifier
                        .padding(10.dp)
                        .width(126.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("QUANTUM DECK", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF00E676).copy(alpha = 0.4f + 0.6f * pulse))); Spacer(Modifier.width(4.dp)); Text("LIVE TELEMETRY", color = cyan, fontSize = 7.sp, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(4.dp))
                    DiagRow("HEALTH", "${diag.healthScore}%", Color(0xFF00E676))
                    DiagRow("RAM", "${diag.ramPct}%", cyan)
                    DiagRow("STORAGE", "${diag.storagePct}%", cyan)
                    DiagRow("BATTERY", "${diag.batteryPct}%", if (diag.batteryPct < 20) Color(0xFFFF3B5C) else Color(0xFF66FFE0))
                    DiagRow("NETWORK", diag.networkLabel, gold)
                    DiagRow("UPTIME", diag.uptimeLabel, Color(0xFFCBD5E1))
                }

                // Center sphere text label
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(start = 104.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("JARVIS", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Text("QUANTUM v27.4", color = cyan, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }

                // Live Scrolling Code Overlay when building website
                if (liveCodeOverlay.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xAA010B18))
                            .padding(10.dp)
                    ) {
                        Text(liveCodeOverlay, color = Color(0xFF66FFE0), fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 12)
                    }
                }
            }

            // LIVE VOICE & 4-STAGE PIPELINE STRIP
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
                    .border(1.dp, cyan.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isListening -> "LISTENING..."
                            isThinking -> "THINKING..."
                            isSpeaking -> "SPEAKING ($voiceEngineLabel)"
                            else -> statusText.ifBlank { "READY" }
                        },
                        color = cyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                        val bars = 26
                        val step = size.width / bars
                        val a = if (isSpeaking || isListening) amplitude.coerceIn(0.35f, 1f) else 0.22f
                        for (i in 0 until bars) {
                            val h = size.height * (0.18f + 0.82f * abs(sin(wavePhase + i * 0.48f)) * a)
                            drawLine(
                                color = if (i % 3 == 0) Color.White else cyan,
                                start = Offset(i * step + step / 2f, (size.height - h) / 2f),
                                end = Offset(i * step + step / 2f, (size.height + h) / 2f),
                                strokeWidth = 3f
                            )
                        }
                    }
                    Text(
                        text = lastReply.ifBlank { "Say \"Hey Jarvis, wake up\", or tap the mic to talk." },
                        color = Color(0xFFD5EEFF),
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf("LISTENING", "THINKING", "PLANNING", "EXECUTING").forEachIndexed { i, st ->
                        val on = i == stageIndex
                        Text(
                            text = if (on) "● $st" else "○ $st",
                            color = if (on) Color(0xFF00FFB3) else Color(0xFF6488AA),
                            fontSize = 8.sp,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // QUICK ACTIONS & ACTIVE TASKS GRID
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("ACTIVE TASKS", color = cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("Website Builder", color = Color.White, fontSize = 10.sp)
                    LinearProgressIndicator(
                        progress = if (liveCodeOverlay.isNotBlank()) 0.65f else 1f,
                        color = cyan,
                        trackColor = Color(0xFF082342),
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Text("Voice Guardian", color = Color.White, fontSize = 10.sp)
                    LinearProgressIndicator(
                        progress = 0.85f,
                        color = Color(0xFF00E676),
                        trackColor = Color(0xFF082342),
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("QUICK ACTIONS", color = cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    JarvisActionBtn("BUILD WEBSITE", Color(0xFF00D8FF), onOpenWebsiteBuilder)
                    JarvisActionBtn("VOICE GUARDIAN", Color(0xFFA855F7), onOpenVoiceGuardian)
                    JarvisActionBtn(if (isOrbRunning) "OVERLAY ORB: ON" else "DISPLAY OVERLAY", if (isOrbRunning) Color(0xFF00E676) else cyan, onToggleOrb)
                    JarvisActionBtn(if (isHandsFree) "WAKE-UP MIC: ON" else "WAKE-UP MIC: OFF", if (isHandsFree) Color(0xFF00E676) else gold, onToggleHandsFree)
                    JarvisActionBtn("OPEN V15 HUB", gold, onOpenHub)
                }
            }

            // V17.1 DIRECT POWER TOOLS STRIP (Purely additive — zero old buttons touched!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                val tgOn = com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.isTouchGuardOn(context)
                JarvisV17Pill(if (tgOn) "🛡️ GUARD: ON" else "🛡️ TOUCH GUARD", if (tgOn) Color(0xFF00E676) else Color(0xFFFFB020), onToggleTouchGuard)
                JarvisV17Pill("🌍 3D GLOBE", Color(0xFF00E5FF), onOpenGlobe)
                JarvisV17Pill("🗺 ROUTE MAP", Color(0xFF38BDF8), onOpenRouteMap)
                JarvisV17Pill("📈 AI TRADING", Color(0xFF00E676), onOpenTrading)
                JarvisV17Pill("⚙ APK TERM", Color(0xFFA855F7), onOpenApkTerminal)
                JarvisV17Pill("⚡ ALL MODULES", gold, onOpenV17Hub)
            }

                        // EMERGENCY STOP + TAKE CONTROL ROW
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC991B1B))
                        .border(1.dp, Color(0xFFFF5252), RoundedCornerShape(12.dp))
                        .clickable { onEmergencyStop() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("EMERGENCY STOP", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC0C4A6E))
                        .border(1.dp, cyan, RoundedCornerShape(12.dp))
                        .clickable { onTakeControl() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("TAKE CONTROL", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // BOTTOM STATUS & HERO TALK BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xEE031227))
                .border(1.dp, cyan.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.clickable { onSwitchToLisa() }) {
                Text(weatherSummary.take(10), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("Switch LISA", color = cyan, fontSize = 8.sp)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF0077B6), Color(0xFF00B4D8))))
                    .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(22.dp))
                    .clickable { if (isSpeaking) onEmergencyStop() else onMicClick() }
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Icon(if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isSpeaking) "STOP" else "TALK TO JARVIS", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.VolumeUp,
                    contentDescription = "Hands-Free",
                    tint = if (isHandsFree) Color(0xFF00E676) else Color(0xFF7CB7E8),
                    modifier = Modifier.size(20.dp).clickable { onToggleHandsFree() }
                )
                Icon(
                    Icons.Rounded.Computer,
                    contentDescription = "Connect PC",
                    tint = cyan,
                    modifier = Modifier.size(20.dp).clickable { onOpenPcConnect() }
                )
                Icon(
                    Icons.Rounded.SwapHoriz,
                    contentDescription = "LISA",
                    tint = Color(0xFFFF8AD4),
                    modifier = Modifier.size(20.dp).clickable { onSwitchToLisa() }
                )
            }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String, valueColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color(0xFF84B4DC), fontSize = 8.sp)
        Text(value, color = valueColor, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun JarvisActionBtn(label: String, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}


@Composable
private fun JarvisV17Pill(label: String, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.20f))
            .border(1.dp, tint.copy(alpha = 0.80f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
