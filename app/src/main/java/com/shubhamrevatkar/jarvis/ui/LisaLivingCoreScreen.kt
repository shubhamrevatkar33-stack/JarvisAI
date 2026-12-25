package com.shubhamrevatkar.jarvis.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shubhamrevatkar.jarvis.R
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * LISA AI 3D Living Animated UI Core — faithfully built from user's concept (`1000001486.png`)
 * Developer: Shubham Revatkar
 * - Sensor-based 3D parallax tilt (accelerometer)
 * - Subtle breathing/floating body animation + voice-reactive headphone/chest glow
 * - Timed eye-blink overlay + audio-reactive lip-sync mouth shimmer when speaking
 * - Rotating 3D wireframe hologram globe + tilted neon concentric orbit rings + floating particles
 * - Emotion-reactive aura colors (HAPPY | EXCITED | THINKING | ALERT | CALM)
 * - Live scrolling code overlay behind HUD when building a website in background!
 * - Every single button/dock/badge is real, live, and clickable.
 */
@Composable
fun LisaLivingCoreScreen(
    statusText: String,
    lastReply: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    isHandsFree: Boolean,
    amplitude: Float,
    mood: String,
    weatherSummary: String,
    voiceEngineLabel: String,
    liveCodeOverlay: String,
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSwitchToJarvis: () -> Unit,
    onSmartControl: () -> Unit,
    onToggleHandsFree: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenYouTube: () -> Unit,
    onPlayMusic: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenVoiceGuardian: () -> Unit,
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

    // Live ticking clock
    var nowTime by remember { mutableStateOf(SimpleDateFormat("hh:mm a", Locale.US).format(Date())) }
    var nowDate by remember { mutableStateOf(SimpleDateFormat("EEE, d MMM", Locale.US).format(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            val d = Date()
            nowTime = SimpleDateFormat("hh:mm a", Locale.US).format(d)
            nowDate = SimpleDateFormat("EEE, d MMM", Locale.US).format(d)
            delay(15_000L)
        }
    }

    // Accelerometer 3D tilt parallax
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    DisposableEffect(context) {
        val sm = try { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager } catch (_: Throwable) { null }
        val accel = try { sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) } catch (_: Throwable) { null }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val e = event ?: return
                tiltX = (tiltX * 0.85f) + (e.values[0].coerceIn(-5f, 5f) * 0.15f)
                tiltY = (tiltY * 0.85f) + ((e.values[1] - 5f).coerceIn(-5f, 5f) * 0.15f)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        try { if (accel != null) sm?.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI) } catch (_: Throwable) {}
        onDispose { try { sm?.unregisterListener(listener) } catch (_: Throwable) {} }
    }

    // Continuous alive animations
    val inf = rememberInfiniteTransition(label = "lisa_alive")
    val orbitDeg by inf.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "orbit"
    )
    val breath by inf.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Reverse),
        label = "breath"
    )
    val wavePhase by inf.animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "wave"
    )
    val particleShift by inf.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(6500, easing = LinearEasing)),
        label = "particles"
    )

    // Timed realistic blink
    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay((2800L..5200L).random())
            isBlinking = true
            delay(140L)
            isBlinking = false
        }
    }

    // Emotion-reactive aura color
    val auraColor = when {
        isListening -> Color(0xFF00E676)
        isThinking -> Color(0xFFA855F7)
        mood == "ALERT" -> Color(0xFFFF3B5C)
        mood == "EXCITED" -> Color(0xFFFFC107)
        mood == "HAPPY" -> Color(0xFFFF4FC3)
        else -> Color(0xFF00D4FF)
    }

    val activeAmp = when {
        isSpeaking -> amplitude.coerceIn(0.25f, 1f)
        isListening -> 0.55f + 0.35f * sin(wavePhase * 1.4f).let { kotlin.math.abs(it) }
        else -> 0.18f + 0.08f * breath
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020816))
    ) {
        // 1) Animated Parallax Hero Background (breathing/floating LISA)
        Image(
            painter = painterResource(id = R.drawable.lisa_hero_bg),
            contentDescription = "LISA AI 3D Core",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scaleBase = 1.08f + 0.025f * breath + (if (isSpeaking) 0.02f * activeAmp else 0f)
                    scaleX = scaleBase
                    scaleY = scaleBase
                    translationX = -tiltX * 9f
                    translationY = -tiltY * 7f - (breath * 8f)
                    rotationZ = sin(orbitDeg * PI / 180.0).toFloat() * 0.4f
                }
        )

        // Subtle dark sci-fi vignette for crisp readability of live HUD panels
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xAA02091A),
                            Color(0x33020A1C),
                            Color(0x88020816)
                        )
                    )
                )
        )

        // 2) Live Scrolling Code Overlay behind HUD when Website Builder is working!
        if (liveCodeOverlay.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 68.dp)
                    .background(Color(0x88010B18), RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0x8800E5FF), RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = liveCodeOverlay,
                    color = Color(0xFF66FFE0),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 13.sp,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.75f)
                        .verticalScroll(rememberScrollState())
                )
            }
        }

        // 3) Living 3D Canvas Layer: Orbiting Neon Rings + Wireframe Globe + Particles + Lip-Sync & Blink Glow
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = tiltX * 5f
                    translationY = tiltY * 4f
                }
        ) {
            val w = size.width
            val h = size.height
            val cx = w * 0.50f
            val baseY = h * 0.67f

            // Glowing concentric tilted hologram rings orbiting LISA
            for (i in 0..2) {
                val rw = w * (0.42f + i * 0.14f)
                val rh = h * (0.06f + i * 0.025f)
                rotate(degrees = (if (i % 2 == 0) 6f else -5f) + sin(orbitDeg * PI / 180.0).toFloat() * 3f, pivot = Offset(cx, baseY)) {
                    drawOval(
                        color = auraColor.copy(alpha = (0.35f + 0.25f * activeAmp) - i * 0.07f),
                        topLeft = Offset(cx - rw / 2f, baseY - rh / 2f + i * 18f),
                        size = Size(rw, rh),
                        style = Stroke(width = (3f - i * 0.5f) * (1f + activeAmp * 0.5f))
                    )
                }
            }

            // Floating 3D Rotating Hologram Globe (upper-center right aura)
            val gx = w * 0.68f
            val gy = h * 0.44f - sin(breath * PI).toFloat() * 10f
            val gr = w * 0.095f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(auraColor.copy(alpha = 0.28f + 0.18f * activeAmp), Color.Transparent),
                    center = Offset(gx, gy),
                    radius = gr * 1.6f
                ),
                center = Offset(gx, gy),
                radius = gr * 1.6f
            )
            drawCircle(
                color = auraColor.copy(alpha = 0.72f),
                center = Offset(gx, gy),
                radius = gr,
                style = Stroke(width = 2f)
            )
            // Latitude & rotating longitude arcs
            for (lat in listOf(-0.45f, 0f, 0.45f)) {
                val ly = gy + gr * lat
                val lr = gr * kotlin.math.sqrt((1f - lat * lat).coerceAtLeast(0.01f))
                drawOval(
                    color = auraColor.copy(alpha = 0.45f),
                    topLeft = Offset(gx - lr, ly - lr * 0.25f),
                    size = Size(lr * 2f, lr * 0.5f),
                    style = Stroke(width = 1.4f)
                )
            }
            val spinX = cos(orbitDeg * PI / 180.0).toFloat() * gr
            drawOval(
                color = Color.White.copy(alpha = 0.5f),
                topLeft = Offset(gx - kotlin.math.abs(spinX).coerceAtLeast(4f), gy - gr),
                size = Size(kotlin.math.abs(spinX).coerceAtLeast(4f) * 2f, gr * 2f),
                style = Stroke(width = 1.5f)
            )
            // Orbiting satellite spark around globe
            val ang = orbitDeg * PI / 180.0
            val sx = gx + (cos(ang) * gr * 1.38f).toFloat()
            val sy = gy + (sin(ang) * gr * 0.42f).toFloat()
            drawCircle(color = Color.White, radius = 4f, center = Offset(sx, sy))

            // Audio-reactive lip-sync pulse near mouth area when speaking
            if (isSpeaking) {
                val mouthX = cx + tiltX * 1.2f
                val mouthY = h * 0.44f
                drawRoundRect(
                    color = Color(0xFFFF8AD4).copy(alpha = 0.30f + 0.35f * activeAmp),
                    topLeft = Offset(mouthX - 18f * activeAmp, mouthY - 5f * activeAmp),
                    size = Size(36f * activeAmp, 10f * activeAmp),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
            // Subtle timed eye-blink shimmer
            if (isBlinking) {
                val ey = h * 0.38f
                drawLine(
                    color = auraColor.copy(alpha = 0.55f),
                    start = Offset(cx - 28f, ey),
                    end = Offset(cx - 8f, ey),
                    strokeWidth = 3f
                )
                drawLine(
                    color = auraColor.copy(alpha = 0.55f),
                    start = Offset(cx + 8f, ey),
                    end = Offset(cx + 28f, ey),
                    strokeWidth = 3f
                )
            }

            // Floating rising energy particles
            for (p in 0..17) {
                val seed = (p * 53 % 100) / 100f
                val px = w * seed
                val py = h * ((1f - ((particleShift + seed) % 1f)) * 0.92f)
                drawCircle(
                    color = auraColor.copy(alpha = 0.25f + (p % 3) * 0.14f),
                    radius = (2f + (p % 3) * 1.4f),
                    center = Offset(px, py)
                )
            }

            // Glowing RGB edge border when actively listening/speaking/building!
            if (isListening || isSpeaking || isThinking || liveCodeOverlay.isNotBlank()) {
                drawRoundRect(
                    color = auraColor.copy(alpha = 0.55f + 0.35f * activeAmp),
                    topLeft = Offset(4f, 4f),
                    size = Size(w - 8f, h - 8f),
                    cornerRadius = CornerRadius(24f, 24f),
                    style = Stroke(width = 7f)
                )
            }
        }

        // 4) Foreground Interactive HUD Overlay
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP ROW: Branding + Live Listening Status & Animated Waveform
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onSwitchToJarvis() }
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color(0x5500D4FF), RoundedCornerShape(10.dp))
                            .border(1.5.dp, auraColor, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF66F0FF), modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("LISA AI", color = Color(0xFF7BE8FF), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x44FFB020))
                                    .border(1.dp, Color(0xFFFFB020), RoundedCornerShape(8.dp))
                                    .clickable { onOpenPro() }
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(proBadgeLabel, color = Color(0xFFFFD54F), fontSize = 7.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Text("Your Personal Assistant", color = Color(0xFFD2ECFF), fontSize = 9.sp)
                    }
                }

                // Top-Right Live Status + Waveform Pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xAA05152C))
                        .border(1.dp, auraColor.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isListening) Color(0xFF00E676) else auraColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            isListening -> "Listening..."
                            isSpeaking -> "Speaking..."
                            isThinking -> "Thinking..."
                            liveCodeOverlay.isNotBlank() -> "Coding..."
                            else -> statusText.take(14)
                        },
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(6.dp))
                    MiniWaveform(phase = wavePhase, amp = activeAmp, color = auraColor)
                }
            }

            // MIDDLE ROW: Left Speech Bubble + Active Buttons  |  Right Quick Action Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // LEFT COLUMN
                Column(
                    modifier = Modifier
                        .width(156.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Dynamic Speech Bubble
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xAA04142B))
                            .border(1.dp, auraColor.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .padding(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = auraColor, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("LISA", color = auraColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = lastReply.ifBlank { "Hello Boss...\nHow can I help you? ♡" },
                            color = Color.White,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Active Feature Panel
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x99041328))
                            .border(1.dp, Color(0x8800C8FF), RoundedCornerShape(16.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LisaPanelBtn(Icons.Rounded.Mic, "Voice Assistant", Color(0xFF00E5FF), onMicClick)
                        LisaPanelBtn(Icons.Rounded.Settings, "Smart Control", Color(0xFF38BDF8), onSmartControl)
                        LisaPanelBtn(
                            Icons.Rounded.AllInclusive,
                            if (isHandsFree) "Wake-Up Mic · ON" else "Wake-Up Mic · OFF",
                            if (isHandsFree) Color(0xFF00E676) else Color(0xFF93C5FD),
                            onToggleHandsFree
                        )
                        LisaPanelBtn(
                            Icons.Rounded.AutoAwesome,
                            if (isOrbRunning) "Display Overlay · ON" else "Display Overlay",
                            if (isOrbRunning) Color(0xFF00E676) else Color(0xFFFFD54F),
                            onToggleOrb
                        )
                    }

                    // Live Clock & Weather Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xAA04142B))
                            .border(1.dp, Color(0x8800C8FF), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(nowTime, color = Color(0xFF7BE8FF), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(nowDate, color = Color(0xFFD1E9FF), fontSize = 10.sp)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("${weatherSummary.take(6)} · ${com.shubhamrevatkar.jarvis.core.JarvisV16Agent.readDiagnostics(context).batteryPct}%", color = Color(0xFF66FFE0), fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }

                // RIGHT COLUMN: Active Quick Dock + Live Engine Badges
                Column(
                    modifier = Modifier
                        .width(122.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xAA041328))
                            .border(1.dp, Color(0x8800C8FF), RoundedCornerShape(16.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        LisaDockItem(Icons.Rounded.Share, "WhatsApp", Color(0xFF25D366), onOpenWhatsApp)
                        LisaDockItem(Icons.Rounded.PlayArrow, "YouTube", Color(0xFFFF3B5C), onOpenYouTube)
                        LisaDockItem(Icons.Rounded.MusicNote, "Play Music", Color(0xFFC084FC), onPlayMusic)
                        LisaDockItem(Icons.Rounded.Apps, "Open App", Color(0xFF38BDF8), onOpenApps)
                        LisaDockItem(Icons.Rounded.Search, "Search", Color(0xFF67E8F9), onOpenSearch)
                        LisaDockItem(Icons.Rounded.MoreHoriz, "More...", Color(0xFFE2E8F0), onOpenMore)
                        LisaDockItem(Icons.Rounded.Security, "Guard", Color(0xFFFFB020), onToggleTouchGuard)
                        LisaDockItem(Icons.Rounded.Public, "3D Globe", Color(0xFF00E5FF), onOpenGlobe)
                        LisaDockItem(Icons.Rounded.Map, "Route", Color(0xFF38BDF8), onOpenRouteMap)
                        LisaDockItem(Icons.Rounded.ShowChart, "Trading", Color(0xFF00E676), onOpenTrading)
                        LisaDockItem(Icons.Rounded.Terminal, "APK Term", Color(0xFFC084FC), onOpenApkTerminal)
                        LisaDockItem(Icons.Rounded.Widgets, "Modules", Color(0xFFFFD166), onOpenV17Hub)
                    }

                    // Bottom-Right Live Badges (clickable for Voice Guardian / Switch Persona)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        LisaBadgeCard(Icons.Rounded.Psychology, "Powered by", "Gemini AI", auraColor) { onSwitchToJarvis() }
                        LisaBadgeCard(Icons.Rounded.GraphicEq, "Voice by", voiceEngineLabel, Color(0xFF38BDF8)) { onOpenVoiceGuardian() }
                    }
                }
            }

            // BOTTOM ROW: Hero Pulsing Mic Button + Switch to JARVIS Pill
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Switch to JARVIS quick button
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xAA04142B))
                            .border(1.dp, Color(0x8838BDF8), CircleShape)
                            .clickable { onSwitchToJarvis() }
                            .padding(10.dp)
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch to JARVIS", tint = Color(0xFF7BE8FF), modifier = Modifier.size(20.dp))
                    }

                    // Hero Mic Circle
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .offset { IntOffset(0, (sin(breath * PI) * -3).roundToInt()) }
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(auraColor.copy(alpha = 0.9f), Color(0xFF042246))
                                )
                            )
                            .border(2.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            .clickable { if (isSpeaking) onStopSpeaking() else onMicClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = "Speak",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    // Voice Guardian Quick Shield
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xAA04142B))
                            .border(1.dp, Color(0x88A855F7), CircleShape)
                            .clickable { onOpenVoiceGuardian() }
                            .padding(10.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Voice Guardian", tint = Color(0xFFD8B4FE), modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xBB031227))
                        .border(1.dp, auraColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isSpeaking) "Tap to Interrupt" else "Tap or Say \"Hello Lisa\"",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun LisaPanelBtn(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 3.dp, horizontal = 2.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LisaDockItem(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .clickable { onClick() }
            .padding(vertical = 2.dp, horizontal = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(tint.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun LisaBadgeCard(icon: ImageVector, top: String, bottom: String, tint: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xAA041328))
            .border(1.dp, tint.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(top, color = Color(0xFFA5D8FF), fontSize = 8.sp)
            Text(bottom, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MiniWaveform(phase: Float, amp: Float, color: Color) {
    Canvas(modifier = Modifier.width(34.dp).height(14.dp)) {
        val bars = 7
        val step = size.width / bars
        for (i in 0 until bars) {
            val hRatio = (0.25f + 0.75f * kotlin.math.abs(sin(phase + i * 0.9f)) * amp).coerceIn(0.18f, 1f)
            val bh = size.height * hRatio
            drawLine(
                color = color,
                start = Offset(i * step + step / 2f, (size.height - bh) / 2f),
                end = Offset(i * step + step / 2f, (size.height + bh) / 2f),
                strokeWidth = 2.6f
            )
        }
    }
}
