package com.shubhamrevatkar.jarvis.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import com.shubhamrevatkar.jarvis.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Clean Living Front HUD (V24.4) for BOTH JARVIS & LISA
 * - Minimal top bar: Settings Gear (left) | Title/Switch (center) | All Options Grid (right)
 * - Continuous 60fps animated holographic body for BOTH:
 *   * JARVIS: Front-facing cyan robotic bust (floating, rotating halo, swaying antennas, blinking eyes, lip-sync mouth, pulsing reactor)
 *   * LISA: Straight front-facing cyan-gold holographic female silhouette (breathing torso, flowing hair strands, rotating HUD rings, blinking eyes, lip-sync glow)
 * - Clean bottom input bar ("Yahan type karo...") + Mic + Send buttons
 */
@Composable
fun JarvisCleanFrontHud(
    persona: String,
    statusText: String,
    lastReply: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    amplitude: Float,
    liveCodeOverlay: String = "",
    onOpenSettings: () -> Unit,
    onOpenAllOptions: () -> Unit,
    onSwitchPersona: () -> Unit,
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSendText: (String) -> Unit
) {
    val isLisa = persona.equals("LISA", ignoreCase = true)
    val accent = if (isLisa) Color(0xFF4BE8FF) else Color(0xFF00E5FF)
    val secondary = if (isLisa) Color(0xFFFFCF6E) else Color(0xFF0091EA)

    var draft by remember { mutableStateOf("") }

    val inf = rememberInfiniteTransition(label = "livingHud")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing)),
        label = "phase"
    )
    val rotSlow by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)),
        label = "rotSlow"
    )
    val scanY by inf.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(3400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scanY"
    )
    val breath by inf.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    val subtitle = when {
        isListening -> if (isLisa) "Sun rahi hoon..." else "Sun raha hoon..."
        isThinking -> if (isLisa) "Soch rahi hoon..." else "Soch raha hoon..."
        lastReply.isNotBlank() -> lastReply
        statusText.isNotBlank() -> statusText
        isLisa -> "Namaste Boss, main Lisa hoon."
        else -> "Namaste Sir, main online hoon."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF020B12), Color(0xFF04141F), Color(0xFF02080E))
                )
            )
            .border(
                width = if (isListening || isSpeaking || isThinking) 3.dp else 1.5.dp,
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFF00E5FF), Color(0xFF3B82F6),
                        Color(0xFFA855F7), Color(0xFFEC4899),
                        Color(0xFF00E5FF)
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        // Live Translucent Scrolling Code Overlay behind Avatar (during coding/website builds)
        if (liveCodeOverlay.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 80.dp, bottom = 115.dp, start = 14.dp, end = 14.dp)
                    .background(Color(0xFF020A14).copy(alpha = 0.36f), RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = liveCodeOverlay.takeLast(1400),
                    color = Color(0xFF4BE8FF).copy(alpha = 0.55f),
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    maxLines = 36
                )
            }
        }
        // REAL 6-Pose 60fps Living Animated LISA Actor (Blink + Talk + Happy Jump + Sad + Dance/Wave!)
        if (isLisa) {
            val energyLive = (amplitude * 1.6f).coerceIn(0f, 1f)
            val lowerSub = (lastReply + " " + statusText).lowercase()
            val isHappy = listOf("happy", "khush", "awesome", "great", "congrats", "haha", "yay", "mazza", "maza", "shabaash", "wah", "love", "jump", "party", "balle").any { lowerSub.contains(it) }
            val isSad = listOf("sad", "sorry", "maaf", "dukhi", "udaas", "nahi ho paya", "busy hai", "fail", "galat").any { lowerSub.contains(it) }
            val isDance = listOf("dance", "naach", "music", "gaana", "song", "namaste", "hello", "hi ", "bye", "wave", "welcome").any { lowerSub.contains(it) }
            val isBlinkingLisa = !isSpeaking && !isHappy && (sin(phase * 1.1f) > 0.94f)
            val speakCycle = (sin(phase * 10.5f) > -0.15f)
            val idleWaveMoment = !isSpeaking && !isListening && !isSad && (sin(phase * 0.45f) > 0.65f)

            val lisaRes = when {
                isHappy -> if (isSpeaking && !speakCycle) R.drawable.lisa_custom_wave else R.drawable.lisa_custom_happy
                isSad -> R.drawable.lisa_custom_sad
                isDance -> if (isSpeaking && speakCycle) R.drawable.lisa_custom_speak else R.drawable.lisa_custom_wave
                isSpeaking -> when {
                    energyLive > 0.35f || speakCycle -> R.drawable.lisa_custom_speak
                    sin(phase * 3.0f) > 0.55f -> R.drawable.lisa_custom_wave
                    else -> R.drawable.lisa_custom_idle
                }
                isBlinkingLisa -> R.drawable.lisa_custom_blink
                idleWaveMoment -> R.drawable.lisa_custom_wave
                else -> R.drawable.lisa_custom_idle
            }

            // Dynamic human-like physics per mood (Jump bounce / Dance sway / Sad droop / Talk nod!)
            val jumpBounce = if (isHappy) -kotlin.math.abs(sin(phase * 4.8f)) * 28f else 0f
            val danceSway = if (isDance) sin(phase * 3.2f) * 24f else 0f
            val sadDroop = if (isSad) 14f + breath * 4f else 0f
            val talkNod = if (isSpeaking) -kotlin.math.abs(sin(phase * 5.6f)) * 10f else 0f

            val heroScale = 1.045f + (breath * 0.018f) + (if (isHappy) 0.03f else if (isSpeaking) energyLive * 0.030f else 0f)
            val heroShiftX = danceSway + sin(phase * if (isSpeaking) 2.0f else 0.75f) * (if (isSpeaking) 13f else 7f)
            val heroShiftY = breath * 10f + jumpBounce + sadDroop + talkNod + (if (isListening) -6f else 0f)
            val heroTiltZ = when {
                isHappy -> sin(phase * 4.0f) * 2.8f
                isDance -> sin(phase * 3.2f) * 3.2f
                isSad -> -1.4f + sin(phase * 0.6f) * 0.4f
                isSpeaking -> sin(phase * 1.9f) * 1.9f
                else -> sin(phase * 0.8f) * 0.75f
            }

            Image(
                painter = painterResource(id = lisaRes),
                contentDescription = "LISA Living Animated AI",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = heroScale
                        scaleY = heroScale
                        translationX = heroShiftX
                        translationY = heroShiftY
                        rotationZ = heroTiltZ
                    }
            )
            // Soft top/bottom navy vignette so status text & input bar stay ultra-crisp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xAA020916),
                            0.18f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1.0f to Color(0xCC020916)
                        )
                    )
            )
        }

        // Living 60fps Animated Hologram Canvas (Particles + Scanline + Floor Rings + JARVIS Bust)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 64.dp, bottom = 112.dp)
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f

            // Ambient drifting particles
            for (i in 0 until 26) {
                val seed = i * 1.73f
                val px = ((sin(seed * 7.1f + phase * 0.25f) * 0.5f + 0.5f) * w)
                val py = (((i / 26f) - (phase / (2f * PI).toFloat()) * 0.18f + 2f) % 1f) * h
                val pr = if (i % 5 == 0) 3.2f else 1.8f
                val pc = if (isLisa && i % 3 == 0) secondary else accent
                drawCircle(pc.copy(alpha = 0.35f + 0.25f * pulse), radius = pr, center = Offset(px, py))
            }

            // Sweeping horizontal hologram scanline
            val sy = h * scanY
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, accent.copy(alpha = 0.45f), Color.Transparent)
                ),
                start = Offset(w * 0.12f, sy),
                end = Offset(w * 0.88f, sy),
                strokeWidth = 2.5f
            )

            // Rotating concentric floor projection rings
            val floorY = h * 0.90f
            val ringSpread = 1f + 0.03f * breath
            for (r in listOf(0.36f, 0.26f, 0.16f)) {
                val rx = w * r * ringSpread
                val ry = rx * 0.22f
                drawOval(
                    color = accent.copy(alpha = if (r == 0.16f) 0.7f else 0.32f),
                    topLeft = Offset(cx - rx, floorY - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(
                        width = if (r == 0.16f) 3f else 2f,
                        pathEffect = if (r == 0.26f) PathEffect.dashPathEffect(floatArrayOf(18f, 14f), rotSlow) else null
                    )
                )
            }

            val floatY = breath * 10f
            val energy = (amplitude * 1.4f).coerceIn(0f, 1f)
            val isBlinking = sin(phase * 1.4f) > 0.94f

            if (isLisa) {
                // Real animated full-body LISA sprite rendered above — skip old wireframe outline!
            } else if (false) {
                drawLivingLisaStraight(
                    cx = cx,
                    h = h,
                    floatY = floatY,
                    breath = breath,
                    rotSlow = rotSlow,
                    phase = phase,
                    pulse = pulse,
                    energy = energy,
                    isSpeaking = isSpeaking,
                    isBlinking = isBlinking,
                    accent = accent,
                    gold = secondary
                )
            } else {
                // V27.4.0 APPROVED: Circular Orbital Command Wheel + Quantum Core (Black + Gold + Arc-Cyan)
                drawQuantumOrbitalWheel(
                    cx = cx,
                    cy = h * 0.46f + floatY * 0.5f,
                    baseR = minOf(size.width, h) * 0.36f,
                    rotSlow = rotSlow,
                    phase = phase,
                    pulse = pulse,
                    energy = energy,
                    isSpeaking = isSpeaking,
                    isListening = isListening,
                    gold = Color(0xFFF5D76E),
                    goldDim = Color(0xFFD4AF37),
                    cyan = accent
                )
            }
        }

        // Top Bar: Settings (Left) | Title (Center) | All Options (Right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF061E2C).copy(alpha = 0.85f))
                    .border(1.5.dp, accent.copy(alpha = 0.8f), CircleShape)
                    .clickable { onOpenSettings() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = accent, modifier = Modifier.size(24.dp))
            }

            Text(
                text = if (isLisa) "L  I  S  A" else "J  A  R  V  I  S",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                modifier = Modifier.clickable { onSwitchPersona() }
            )

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF061E2C).copy(alpha = 0.85f))
                    .border(1.5.dp, accent.copy(alpha = 0.8f), CircleShape)
                    .clickable { onOpenAllOptions() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.GridView, contentDescription = "All Options", tint = accent, modifier = Modifier.size(23.dp))
            }
        }

        // Bottom Area: Subtitle + Clean Pill Input + Mic + Send
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = subtitle,
                color = Color(0xFFE7F9FF),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(Color(0xFF04141F).copy(alpha = 0.9f))
                        .border(1.3.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(25.dp))
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (draft.isEmpty()) {
                        Text("Yahan type karo...", color = Color(0xFF83B3C7), fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (draft.isNotBlank()) {
                                val t = draft.trim()
                                draft = ""
                                onSendText(t)
                            }
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Mic / Stop Button
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(if (isListening || isSpeaking) accent.copy(alpha = 0.25f) else Color(0xFF061E2C))
                        .border(1.6.dp, accent, CircleShape)
                        .clickable { if (isSpeaking) onStopSpeaking() else onMicClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = "Voice",
                        tint = accent,
                        modifier = Modifier.size(23.dp)
                    )
                }

                // Send Button
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF061E2C))
                        .border(1.6.dp, accent, CircleShape)
                        .clickable {
                            if (draft.isNotBlank()) {
                                val t = draft.trim()
                                draft = ""
                                onSendText(t)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = "Send", tint = accent, modifier = Modifier.size(21.dp))
                }
            }
        }
    }
}

private fun DrawScope.drawLivingJarvisBust(
    cx: Float,
    h: Float,
    floatY: Float,
    breath: Float,
    rotSlow: Float,
    phase: Float,
    pulse: Float,
    energy: Float,
    isSpeaking: Boolean,
    isBlinking: Boolean,
    accent: Color
) {
    val headCy = h * 0.36f + floatY
    val s = (size.minDimension / 680f).coerceIn(0.65f, 1.55f)

    // Rotating top halo ring
    drawOval(
        color = accent.copy(alpha = 0.6f),
        topLeft = Offset(cx - 120f * s, headCy - 185f * s),
        size = Size(240f * s, 38f * s),
        style = Stroke(width = 2.5f * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 14f), rotSlow))
    )

    // Soft glow behind bust
    drawCircle(
        brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent), center = Offset(cx, headCy + 20f * s), radius = 260f * s),
        center = Offset(cx, headCy + 20f * s),
        radius = 260f * s
    )

    // Swaying Dual Antennas
    val sway = sin(phase * 1.1f) * 8f * s
    val leftBase = Offset(cx - 115f * s, headCy - 20f * s)
    val leftTip = Offset(cx - 155f * s + sway, headCy - 135f * s)
    drawLine(accent, leftBase, leftTip, strokeWidth = 4f * s, cap = StrokeCap.Round)
    drawCircle(accent, radius = 9f * s * (0.9f + 0.2f * pulse), center = leftTip)

    val rightBase = Offset(cx + 115f * s, headCy - 20f * s)
    val rightTip = Offset(cx + 155f * s - sway, headCy - 135f * s)
    drawLine(accent, rightBase, rightTip, strokeWidth = 4f * s, cap = StrokeCap.Round)
    drawCircle(accent, radius = 9f * s * (0.9f + 0.2f * pulse), center = rightTip)

    // Head outline
    val headPath = Path().apply {
        moveTo(cx - 95f * s, headCy - 75f * s)
        lineTo(cx - 45f * s, headCy - 125f * s)
        lineTo(cx + 45f * s, headCy - 125f * s)
        lineTo(cx + 95f * s, headCy - 75f * s)
        lineTo(cx + 102f * s, headCy + 55f * s)
        lineTo(cx + 68f * s, headCy + 112f * s)
        lineTo(cx - 68f * s, headCy + 112f * s)
        lineTo(cx - 102f * s, headCy + 55f * s)
        close()
    }
    drawPath(headPath, color = accent.copy(alpha = 0.14f))
    drawPath(headPath, color = accent, style = Stroke(width = 4f * s))

    // Ear modules
    drawRoundRect(accent.copy(alpha = 0.16f), Offset(cx - 128f * s, headCy - 35f * s), Size(26f * s, 90f * s), CornerRadius(10f * s))
    drawRoundRect(accent, Offset(cx - 128f * s, headCy - 35f * s), Size(26f * s, 90f * s), CornerRadius(10f * s), style = Stroke(width = 3f * s))
    drawRoundRect(accent.copy(alpha = 0.16f), Offset(cx + 102f * s, headCy - 35f * s), Size(26f * s, 90f * s), CornerRadius(10f * s))
    drawRoundRect(accent, Offset(cx + 102f * s, headCy - 35f * s), Size(26f * s, 90f * s), CornerRadius(10f * s), style = Stroke(width = 3f * s))

    // Forehead hexagon core dot
    drawCircle(Color.White.copy(alpha = 0.9f), radius = 10f * s * (0.85f + 0.25f * pulse), center = Offset(cx, headCy - 72f * s))
    drawCircle(accent, radius = 18f * s, center = Offset(cx, headCy - 72f * s), style = Stroke(width = 2.5f * s))

    // Visor & blinking eyes
    drawRoundRect(Color(0xFF02111B), Offset(cx - 78f * s, headCy - 30f * s), Size(156f * s, 48f * s), CornerRadius(12f * s))
    drawRoundRect(accent, Offset(cx - 78f * s, headCy - 30f * s), Size(156f * s, 48f * s), CornerRadius(12f * s), style = Stroke(width = 3f * s))
    val eyeH = if (isBlinking) 3f * s else 14f * s
    val eyeDrift = sin(phase * 0.7f) * 6f * s
    drawOval(Color.White, Offset(cx - 56f * s + eyeDrift, headCy - 6f * s - eyeH / 2f), Size(38f * s, eyeH))
    drawOval(Color.White, Offset(cx + 18f * s + eyeDrift, headCy - 6f * s - eyeH / 2f), Size(38f * s, eyeH))

    // Animated lip-sync mouth bars
    drawRoundRect(Color(0xFF02111B), Offset(cx - 42f * s, headCy + 56f * s), Size(84f * s, 26f * s), CornerRadius(8f * s))
    drawRoundRect(accent, Offset(cx - 42f * s, headCy + 56f * s), Size(84f * s, 26f * s), CornerRadius(8f * s), style = Stroke(width = 2.5f * s))
    for (b in 0 until 6) {
        val bx = cx - 28f * s + b * 11.2f * s
        val barFactor = if (isSpeaking) (0.35f + energy * 0.75f * (0.6f + 0.4f * sin(phase * 5f + b))) else (0.3f + 0.15f * sin(phase * 2f + b))
        val bh = (18f * s * barFactor).coerceAtLeast(4f * s)
        drawLine(Color.White, Offset(bx, headCy + 69f * s - bh / 2f), Offset(bx, headCy + 69f * s + bh / 2f), strokeWidth = 3.5f * s, cap = StrokeCap.Round)
    }

    // Neck & Breathing Shoulders
    val chestY = headCy + 145f * s + breath * 3f * s
    drawLine(accent, Offset(cx - 32f * s, headCy + 112f * s), Offset(cx - 32f * s, chestY), strokeWidth = 3.5f * s)
    drawLine(accent, Offset(cx + 32f * s, headCy + 112f * s), Offset(cx + 32f * s, chestY), strokeWidth = 3.5f * s)

    val torsoPath = Path().apply {
        moveTo(cx - 60f * s, chestY)
        lineTo(cx - 185f * s, chestY + 42f * s)
        lineTo(cx - 160f * s, chestY + 135f * s)
        lineTo(cx - 85f * s, chestY + 150f * s)
        lineTo(cx + 85f * s, chestY + 150f * s)
        lineTo(cx + 160f * s, chestY + 135f * s)
        lineTo(cx + 185f * s, chestY + 42f * s)
        lineTo(cx + 60f * s, chestY)
        close()
    }
    drawPath(torsoPath, color = accent.copy(alpha = 0.12f))
    drawPath(torsoPath, color = accent, style = Stroke(width = 4f * s))

    // Pulsing Chest Arc Reactor Core
    val coreCenter = Offset(cx, chestY + 68f * s)
    val coreR = (30f * s) * (0.94f + 0.08f * pulse + energy * 0.15f)
    drawCircle(accent.copy(alpha = 0.25f), radius = coreR * 1.45f, center = coreCenter)
    drawCircle(accent, radius = coreR, center = coreCenter, style = Stroke(width = 5f * s))
    drawCircle(Color.White, radius = coreR * 0.52f, center = coreCenter)
}

/**
 * Straight, symmetrical, front-facing living holographic LISA silhouette (inspired by 1000011848.png).
 */
private fun DrawScope.drawLivingLisaStraight(
    cx: Float,
    h: Float,
    floatY: Float,
    breath: Float,
    rotSlow: Float,
    phase: Float,
    pulse: Float,
    energy: Float,
    isSpeaking: Boolean,
    isBlinking: Boolean,
    accent: Color,
    gold: Color
) {
    val s = (size.minDimension / 720f).coerceIn(0.65f, 1.55f)
    val headCy = h * 0.27f + floatY
    val torsoCy = h * 0.56f + floatY * 0.6f + breath * 3.5f * s

    // Dual Rotating Holographic HUD Rings behind LISA
    rotate(degrees = rotSlow, pivot = Offset(cx, torsoCy - 40f * s)) {
        drawCircle(
            color = accent.copy(alpha = 0.42f),
            radius = 225f * s,
            center = Offset(cx, torsoCy - 40f * s),
            style = Stroke(width = 2.2f * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 14f), 0f))
        )
    }
    rotate(degrees = -rotSlow * 1.4f, pivot = Offset(cx, torsoCy - 40f * s)) {
        drawCircle(
            color = gold.copy(alpha = 0.36f),
            radius = 185f * s,
            center = Offset(cx, torsoCy - 40f * s),
            style = Stroke(width = 2f * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 18f), 0f))
        )
    }

    // Orbiting Hexagon HUD markers
    for (i in 0 until 4) {
        val ang = (rotSlow * PI / 180.0) + i * (PI / 2.0)
        val hx = cx + cos(ang).toFloat() * 225f * s
        val hy = (torsoCy - 40f * s) + sin(ang).toFloat() * 225f * s
        val rHex = 11f * s
        val hex = Path().apply {
            for (k in 0 until 6) {
                val a = k * (PI / 3.0)
                val px = hx + cos(a).toFloat() * rHex
                val py = hy + sin(a).toFloat() * rHex
                if (k == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(hex, color = if (i % 2 == 0) gold else accent, style = Stroke(width = 2.4f * s))
    }

    // Ambient halo glow
    drawCircle(
        brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.24f), Color.Transparent), center = Offset(cx, headCy + 70f * s), radius = 260f * s),
        center = Offset(cx, headCy + 70f * s),
        radius = 260f * s
    )

    // Flowing animated symmetrical hair strands
    val hairSway = sin(phase * 1.2f) * 10f * s
    for (side in listOf(-1f, 1f)) {
        val hair = Path().apply {
            moveTo(cx + side * 46f * s, headCy - 42f * s)
            cubicTo(
                cx + side * 95f * s, headCy - 20f * s,
                cx + side * 112f * s + hairSway, headCy + 55f * s,
                cx + side * 86f * s + hairSway * 1.2f, headCy + 118f * s
            )
        }
        drawPath(hair, color = accent.copy(alpha = 0.72f), style = Stroke(width = 3f * s, cap = StrokeCap.Round))
        val hairGold = Path().apply {
            moveTo(cx + side * 38f * s, headCy - 52f * s)
            cubicTo(
                cx + side * 82f * s, headCy - 30f * s,
                cx + side * 96f * s + hairSway * 0.8f, headCy + 42f * s,
                cx + side * 74f * s + hairSway, headCy + 98f * s
            )
        }
        drawPath(hairGold, color = gold.copy(alpha = 0.55f), style = Stroke(width = 2f * s, cap = StrokeCap.Round))
    }

    // Straight, symmetrical front-facing head
    val face = Path().apply {
        moveTo(cx, headCy - 66f * s)
        cubicTo(cx + 50f * s, headCy - 66f * s, cx + 52f * s, headCy + 20f * s, cx, headCy + 58f * s)
        cubicTo(cx - 52f * s, headCy + 20f * s, cx - 50f * s, headCy - 66f * s, cx, headCy - 66f * s)
        close()
    }
    drawPath(face, color = accent.copy(alpha = 0.14f))
    drawPath(face, color = accent, style = Stroke(width = 3.2f * s))

    // Luminous blinking eyes (straight forward!)
    val eyeH = if (isBlinking) 2.5f * s else 10f * s
    drawOval(Color.White, Offset(cx - 28f * s, headCy - 10f * s - eyeH / 2f), Size(20f * s, eyeH))
    drawOval(Color.White, Offset(cx + 8f * s, headCy - 10f * s - eyeH / 2f), Size(20f * s, eyeH))
    drawCircle(accent, radius = 14f * s, center = Offset(cx - 18f * s, headCy - 10f * s), style = Stroke(width = 1.5f * s))
    drawCircle(accent, radius = 14f * s, center = Offset(cx + 18f * s, headCy - 10f * s), style = Stroke(width = 1.5f * s))

    // Expressive Talking Lip-Sync Mouth (real open/close + glow synced to TTS audio!)
    val mouthWave = if (isSpeaking) (0.35f + 0.65f * kotlin.math.abs(sin(phase * 7.5f))) else 0f
    val mouthW = (24f + if (isSpeaking) energy * 8f else 0f) * s
    val mouthH = if (isSpeaking) (4.5f * s + (energy * 0.7f + mouthWave * 0.6f) * 11f * s) else 3.5f * s
    if (isSpeaking) {
        drawOval(
            color = Color(0xFF091A2A),
            topLeft = Offset(cx - mouthW / 2f, headCy + 25f * s - mouthH / 2f),
            size = Size(mouthW, mouthH)
        )
    }
    drawOval(
        color = if (isSpeaking) accent.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.75f),
        topLeft = Offset(cx - mouthW / 2f, headCy + 25f * s - mouthH / 2f),
        size = Size(mouthW, mouthH),
        style = Stroke(width = if (isSpeaking) 2.6f * s else 2.0f * s)
    )

    // Straight, symmetrical neck + shoulders + holographic torso wireframe
    val neckY = headCy + 58f * s
    val shY = neckY + 42f * s
    drawLine(accent, Offset(cx - 18f * s, neckY), Offset(cx - 24f * s, shY), strokeWidth = 2.6f * s)
    drawLine(accent, Offset(cx + 18f * s, neckY), Offset(cx + 24f * s, shY), strokeWidth = 2.6f * s)

    val body = Path().apply {
        moveTo(cx - 24f * s, shY)
        cubicTo(cx - 96f * s, shY + 6f * s, cx - 108f * s, shY + 58f * s, cx - 84f * s, shY + 130f * s)
        cubicTo(cx - 64f * s, shY + 182f * s, cx - 50f * s, shY + 215f * s, cx - 64f * s, shY + 275f * s)
        lineTo(cx - 88f * s, shY + 355f * s)
        lineTo(cx + 88f * s, shY + 355f * s)
        lineTo(cx + 64f * s, shY + 275f * s)
        cubicTo(cx + 50f * s, shY + 215f * s, cx + 64f * s, shY + 182f * s, cx + 84f * s, shY + 130f * s)
        cubicTo(cx + 108f * s, shY + 58f * s, cx + 96f * s, shY + 6f * s, cx + 24f * s, shY)
        close()
    }
    drawPath(body, color = accent.copy(alpha = 0.13f))
    drawPath(body, color = accent.copy(alpha = 0.92f), style = Stroke(width = 3.2f * s))

    // Holographic wireframe accent lines + pulsing heart/core
    val corePos = Offset(cx, shY + 86f * s)
    drawCircle(gold.copy(alpha = 0.30f), radius = 34f * s * (0.9f + 0.14f * pulse + energy * 0.2f), center = corePos)
    drawCircle(accent, radius = 20f * s, center = corePos, style = Stroke(width = 2.6f * s))
    drawCircle(Color.White, radius = 8f * s * (0.85f + 0.2f * pulse), center = corePos)

    // Gold vertical neural energy lines
    drawLine(gold.copy(alpha = 0.65f), Offset(cx, shY + 108f * s), Offset(cx, shY + 340f * s), strokeWidth = 2f * s)
    drawLine(accent.copy(alpha = 0.5f), Offset(cx - 58f * s, shY + 150f * s), Offset(cx + 58f * s, shY + 150f * s), strokeWidth = 1.6f * s)
    drawLine(gold.copy(alpha = 0.45f), Offset(cx - 48f * s, shY + 225f * s), Offset(cx + 48f * s, shY + 225f * s), strokeWidth = 1.6f * s)

    // Dynamic Expressive Arms (gesturing/waving while speaking, swaying while listening/idle!)
    val armSway = sin(phase * if (isSpeaking) 2.2f else 0.9f) * (if (isSpeaking) 16f else 7f) * s
    val speakLift = if (isSpeaking) (-28f * s * kotlin.math.abs(sin(phase * 2.1f))) else 0f
    for (side in listOf(-1f, 1f)) {
        val lift = if (side == 1f) speakLift else speakLift * 0.4f
        val arm = Path().apply {
            moveTo(cx + side * 90f * s, shY + 28f * s)
            cubicTo(
                cx + side * 128f * s, shY + 110f * s + lift * 0.4f,
                cx + side * 136f * s + armSway * side, shY + 205f * s + lift * 0.7f,
                cx + side * 118f * s + armSway * side, shY + 298f * s + lift
            )
        }
        drawPath(arm, color = accent.copy(alpha = 0.92f), style = Stroke(width = 2.9f * s, cap = StrokeCap.Round))
    }
}


/**
 * V27.4.0 QUANTUM ORBITAL COMMAND WHEEL
 * Pure 60fps Canvas recreation of the approved NOVATRIX Black + Gold + Cyan Orbital HUD.
 */
private fun DrawScope.drawQuantumOrbitalWheel(
    cx: Float,
    cy: Float,
    baseR: Float,
    rotSlow: Float,
    phase: Float,
    pulse: Float,
    energy: Float,
    isSpeaking: Boolean,
    isListening: Boolean,
    gold: Color,
    goldDim: Color,
    cyan: Color
) {
    val activeBoost = if (isSpeaking) 0.16f + energy * 0.22f else if (isListening) 0.12f else 0f
    val coreR = baseR * (0.38f + pulse * 0.03f + activeBoost * 0.18f)

    // 1. Soft void-black radial aura behind wheel
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                cyan.copy(alpha = 0.20f + activeBoost * 0.25f),
                goldDim.copy(alpha = 0.10f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = baseR * 1.45f
        ),
        radius = baseR * 1.45f,
        center = Offset(cx, cy)
    )

    // 2. Outer subtle gold telemetry arcs (top-left RAM / BAT, top-right 5G)
    val arcR = baseR * 1.18f
    val arcTopLeft = Offset(cx - arcR, cy - arcR)
    val arcSize = Size(arcR * 2f, arcR * 2f)
    drawArc(
        color = goldDim.copy(alpha = 0.22f),
        startAngle = 195f,
        sweepAngle = 55f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = 3f, cap = StrokeCap.Round)
    )
    drawArc(
        color = gold.copy(alpha = 0.85f),
        startAngle = 198f,
        sweepAngle = 38f + pulse * 6f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = 5f, cap = StrokeCap.Round)
    )
    drawArc(
        color = cyan.copy(alpha = 0.22f),
        startAngle = 290f,
        sweepAngle = 55f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = 3f, cap = StrokeCap.Round)
    )
    drawArc(
        color = cyan.copy(alpha = 0.85f),
        startAngle = 293f,
        sweepAngle = 40f + pulse * 5f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = 5f, cap = StrokeCap.Round)
    )

    // 3. Outer dashed compass dial ring (rotates slowly)
    rotate(degrees = rotSlow * 0.35f, pivot = Offset(cx, cy)) {
        drawCircle(
            color = goldDim.copy(alpha = 0.42f),
            radius = baseR * 1.04f,
            center = Offset(cx, cy),
            style = Stroke(
                width = 1.6f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            )
        )
        // Precision tick marks
        for (i in 0 until 36) {
            val ang = (i * 10.0) * PI / 180.0
            val rIn = baseR * if (i % 3 == 0) 0.90f else 0.94f
            val rOut = baseR * 0.99f
            drawLine(
                color = if (i % 3 == 0) gold.copy(alpha = 0.65f) else cyan.copy(alpha = 0.28f),
                start = Offset(cx + cos(ang).toFloat() * rIn, cy + sin(ang).toFloat() * rIn),
                end = Offset(cx + cos(ang).toFloat() * rOut, cy + sin(ang).toFloat() * rOut),
                strokeWidth = if (i % 3 == 0) 2.2f else 1.2f
            )
        }
    }

    // 4. Mid translucent curved frosted-glass orbital arc blades
    rotate(degrees = -rotSlow * 0.55f, pivot = Offset(cx, cy)) {
        val midR = baseR * 0.72f
        val midTL = Offset(cx - midR, cy - midR)
        val midSz = Size(midR * 2f, midR * 2f)
        for (seg in 0 until 4) {
            drawArc(
                color = cyan.copy(alpha = 0.22f),
                startAngle = seg * 90f + 12f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = midTL,
                size = midSz,
                style = Stroke(width = 18f, cap = StrokeCap.Butt)
            )
            drawArc(
                color = gold.copy(alpha = 0.72f),
                startAngle = seg * 90f + 12f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = midTL,
                size = midSz,
                style = Stroke(width = 2.2f, cap = StrokeCap.Round)
            )
        }
    }

    // 5. Six orbiting circular glass nodes (Website, Globe, Route, Trading, SOS, Overlay)
    val nodeOrbitR = baseR * 0.96f
    for (i in 0 until 6) {
        val deg = i * 60.0 - 90.0 + sin(phase * 0.35f) * 2.5
        val rad = deg * PI / 180.0
        val nx = cx + cos(rad).toFloat() * nodeOrbitR
        val ny = cy + sin(rad).toFloat() * nodeOrbitR
        val nr = baseR * 0.14f

        // Connecting energy tether
        drawLine(
            color = if (i % 2 == 0) goldDim.copy(alpha = 0.30f) else cyan.copy(alpha = 0.25f),
            start = Offset(cx + cos(rad).toFloat() * (coreR * 1.15f), cy + sin(rad).toFloat() * (coreR * 1.15f)),
            end = Offset(cx + cos(rad).toFloat() * (nodeOrbitR - nr), cy + sin(rad).toFloat() * (nodeOrbitR - nr)),
            strokeWidth = 1.4f
        )

        drawCircle(
            color = Color(0xFF0A121C).copy(alpha = 0.88f),
            radius = nr,
            center = Offset(nx, ny)
        )
        drawCircle(
            color = if (i % 2 == 0) gold.copy(alpha = 0.88f) else cyan.copy(alpha = 0.88f),
            radius = nr,
            center = Offset(nx, ny),
            style = Stroke(width = 2.2f)
        )
        drawCircle(
            color = if (i % 2 == 0) cyan.copy(alpha = 0.65f) else gold.copy(alpha = 0.65f),
            radius = nr * 0.42f,
            center = Offset(nx, ny)
        )
    }

    // 6. Central 3D Quantum Core Sphere (gyroscope gold + electric cyan rings)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f),
                cyan.copy(alpha = 0.85f),
                goldDim.copy(alpha = 0.45f),
                Color(0xFF040910).copy(alpha = 0.95f)
            ),
            center = Offset(cx, cy),
            radius = coreR * 1.2f
        ),
        radius = coreR,
        center = Offset(cx, cy)
    )

    // Intersecting gyroscopic ellipses
    for (g in 0 until 3) {
        rotate(degrees = rotSlow * (if (g % 2 == 0) 1.2f else -1.5f) + g * 60f, pivot = Offset(cx, cy)) {
            drawOval(
                color = if (g == 0) gold.copy(alpha = 0.92f) else cyan.copy(alpha = 0.78f),
                topLeft = Offset(cx - coreR * 1.28f, cy - coreR * 0.44f),
                size = Size(coreR * 2.56f, coreR * 0.88f),
                style = Stroke(width = if (isSpeaking) 3.4f else 2.4f)
            )
        }
    }

    // Live audio-reactive pulse rings
    val waveCount = if (isSpeaking) 3 else 1
    for (w in 0 until waveCount) {
        val wr = coreR * (1.28f + w * 0.16f + energy * 0.25f)
        drawCircle(
            color = cyan.copy(alpha = ((0.55f - w * 0.16f) * (0.6f + energy)).coerceIn(0f, 0.75f)),
            radius = wr,
            center = Offset(cx, cy),
            style = Stroke(width = 2f)
        )
    }
}
