package com.shubhamrevatkar.jarvis.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.shubhamrevatkar.jarvis.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shubhamrevatkar.jarvis.core.JarvisMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

fun themeBaseColor(themeName: String): Color = when (themeName.uppercase()) {
    "GOLD" -> Color(0xFFFFB020)
    "EMERALD" -> Color(0xFF00FFB3)
    "VIOLET" -> Color(0xFFA855F7)
    "CRIMSON" -> Color(0xFFFF4D6D)
    "ROSE" -> Color(0xFFFF66B2)
    else -> Color(0xFF00E5FF)
}

private data class Vec3(val x: Float, val y: Float, val z: Float)

/**
 * JARVIS / LISA v14.0 Dual 3D Wireframe Face Hologram
 * - Male Mode (JARVIS): Sharp angular jawline, sculpted brow ridge, clean cranium (Cyan/Theme)
 * - Female Mode (LISA): Graceful tapered oval face, arched eyebrows, expressive eyes with lash arcs & flowing 3D hair contours (Rose/Pink/Theme)
 * - Smooth 60fps Jetpack Compose Canvas, zero lag!
 */
@Composable
fun JarvisHologramCore(
    mode: JarvisMode,
    themeName: String = "CYAN",
    showAvatarFace: Boolean = true,
    persona: String = "JARVIS",
    modifier: Modifier = Modifier,
    coreSize: Dp = 240.dp
) {
    val isLisa = persona.equals("LISA", ignoreCase = true)
    val baseHue = if (isLisa && themeName.equals("CYAN", ignoreCase = true)) {
        Color(0xFFFF66B2)
    } else {
        themeBaseColor(themeName)
    }

    val primaryColor by animateColorAsState(
        targetValue = when (mode) {
            JarvisMode.BUSY -> Color(0xFFFF9800)
            JarvisMode.LISTENING -> if (isLisa) Color(0xFFFF9CE3) else Color(0xFF00FFB3)
            JarvisMode.THINKING -> Color(0xFF9D7CFF)
            JarvisMode.ACTING -> Color(0xFFFFB020)
            else -> baseHue
        },
        animationSpec = tween(350),
        label = "dualColor"
    )

    val transition = rememberInfiniteTransition(label = "dual3d")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (mode == JarvisMode.THINKING) 5200 else 12000, easing = LinearEasing)),
        label = "spin"
    )
    val yawWave by transition.animateFloat(
        initialValue = -0.28f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(tween(5600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "yawWave"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val mouthOpen by transition.animateFloat(
        initialValue = 0.14f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(240, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mouthOpen"
    )

    Box(modifier = modifier.size(coreSize), contentAlignment = Alignment.Center) {
        if (isLisa && showAvatarFace) {
            Image(
                painter = painterResource(id = R.drawable.lisa_avatar),
                contentDescription = "Lisa AI Avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(coreSize * 0.72f)
                    .graphicsLayer {
                        val s = if (mode == JarvisMode.SPEAKING) (0.98f + 0.05f * mouthOpen) else (0.98f + 0.03f * (pulse - 0.95f) * 10f)
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .border(2.2.dp, primaryColor.copy(alpha = 0.85f), CircleShape)
            )
        }
        Canvas(modifier = Modifier.size(coreSize)) {
        val c = center
        val r = size.minDimension * 0.46f

        // Ambient Volumetric Glow
        drawCircle(
            brush = Brush.radialGradient(
                listOf(primaryColor.copy(alpha = 0.34f), primaryColor.copy(alpha = 0.08f), Color.Transparent),
                center = c,
                radius = r * 1.15f
            ),
            radius = r * 1.15f,
            center = c
        )

        // Outer Precision Reticle Ring
        drawCircle(
            color = primaryColor.copy(alpha = 0.38f),
            radius = r * 0.96f,
            center = c,
            style = Stroke(width = 2.0f)
        )

        // Tilted 3D Orbital Rings
        drawOrbitalRing3D(c, r * 0.92f, spin * 0.01745f, 0.42f, primaryColor.copy(alpha = 0.50f))
        drawOrbitalRing3D(c, r * 0.84f, -spin * 0.01745f, -0.58f, primaryColor.copy(alpha = 0.30f))

        // 12 Neural Synaptic Nodes
        val nodeCount = 12
        val nodePts = Array(nodeCount) { i ->
            val a = (i * 2.0 * PI / nodeCount) + (spin * PI / 180.0) * 0.55
            val nx = (cos(a) * 0.92).toFloat()
            val ny = (sin(a * 2.0) * 0.28).toFloat()
            val nz = (sin(a) * 0.92).toFloat()
            project3D(Vec3(nx, ny, nz), c, r * 0.95f)
        }
        val linkAlpha = if (mode == JarvisMode.THINKING || mode == JarvisMode.LISTENING) 0.45f else 0.20f
        for (i in 0 until nodeCount) {
            val a = nodePts[i]
            val b = nodePts[(i + 1) % nodeCount]
            drawLine(primaryColor.copy(alpha = linkAlpha * a.z.coerceIn(0.3f, 1f)), Offset(a.x, a.y), Offset(b.x, b.y), strokeWidth = 1.1f)
            drawCircle(
                color = if (i % 3 == 0) Color.White.copy(alpha = 0.85f * a.z.coerceIn(0.3f, 1f)) else primaryColor.copy(alpha = 0.85f * a.z.coerceIn(0.3f, 1f)),
                radius = 3.0f * a.z.coerceIn(0.6f, 1.3f),
                center = Offset(a.x, a.y)
            )
        }

        if (showAvatarFace && !isLisa) {
            val yaw = if (mode == JarvisMode.LISTENING) yawWave * 0.30f else yawWave
            val pitch = (pulse - 1f) * 1.1f
            val scale = r * 0.72f
            val mouthGap = if (mode == JarvisMode.SPEAKING) (0.042f + 0.080f * mouthOpen) else 0.015f

            drawHumanHead3D(c, scale, yaw, pitch, mouthGap, mode, primaryColor, isLisa)
        } else if (!isLisa) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.95f), primaryColor.copy(alpha = 0.8f), Color.Transparent),
                    center = c, radius = r * 0.30f * pulse
                ),
                radius = r * 0.30f * pulse, center = c
            )
        }
        }
    }
}

private fun rotate3D(p: Vec3, yaw: Float, pitch: Float): Vec3 {
    val cy = cos(yaw); val sy = sin(yaw)
    val x1 = p.x * cy + p.z * sy
    val z1 = -p.x * sy + p.z * cy
    val cp = cos(pitch); val sp = sin(pitch)
    val y2 = p.y * cp - z1 * sp
    val z2 = p.y * sp + z1 * cp
    return Vec3(x1, y2, z2)
}

private fun project3D(p: Vec3, center: Offset, scale: Float): Vec3 {
    val dist = 3.0f
    val factor = dist / (dist - p.z).coerceAtLeast(0.8f)
    return Vec3(center.x + p.x * scale * factor, center.y + p.y * scale * factor, factor.coerceIn(0.45f, 1.35f))
}

private fun DrawScope.drawOrbitalRing3D(center: Offset, radius: Float, angle: Float, tilt: Float, color: Color) {
    val segs = 32
    var prev: Vec3? = null
    for (i in 0..segs) {
        val t = (i * 2.0 * PI / segs).toFloat()
        val p = rotate3D(Vec3(cos(t), sin(t) * sin(tilt), sin(t) * cos(tilt)), angle, 0.2f)
        val proj = project3D(p, center, radius)
        if (prev != null) {
            drawLine(color.copy(alpha = color.alpha * proj.z.coerceIn(0.3f, 1f)), Offset(prev.x, prev.y), Offset(proj.x, proj.y), strokeWidth = 1.5f)
        }
        prev = proj
    }
}

private fun DrawScope.drawHumanHead3D(
    center: Offset,
    scale: Float,
    yaw: Float,
    pitch: Float,
    mouthGap: Float,
    mode: JarvisMode,
    color: Color,
    isLisa: Boolean
) {
    fun headPoint(lat: Float, lon: Float): Vec3 {
        val cl = cos(lat); val sl = sin(lat)
        val co = cos(lon); val so = sin(lon)
        var x = cl * so * (if (isLisa) 0.60f else 0.67f)
        val y = sl * (if (isLisa) 0.88f else 0.90f)
        var z = cl * co * (if (isLisa) 0.68f else 0.72f)

        // Female tapered oval jawline vs Male stronger angular jaw
        if (y > 0.08f) {
            val taperFactor = if (isLisa) 0.56f else 0.42f
            val minW = if (isLisa) 0.40f else 0.54f
            val taper = 1f - (y - 0.08f) * taperFactor
            x *= taper.coerceAtLeast(minW)
        }
        if (z > 0f && abs(lon) < 1.25f) {
            val brow = if (!isLisa && y in -0.24f..-0.05f) 0.062f * co else if (isLisa && y in -0.22f..-0.08f) 0.030f * co else 0f
            val cheek = if (y in 0.04f..0.28f && abs(x) in 0.16f..0.44f) (if (isLisa) 0.065f else 0.048f) else 0f
            val chin = if (y > 0.58f && abs(x) < 0.22f) (if (isLisa) 0.040f else 0.062f) else 0f
            val nose = if (y in -0.10f..0.27f && abs(lon) < 0.20f) {
                val nPeak = (1f - abs(lon) / 0.20f) * ((y + 0.10f) / 0.37f).coerceIn(0f, 1f)
                (if (isLisa) 0.135f else 0.175f) * nPeak
            } else 0f
            val eyeSocket = if (y in -0.14f..0.02f && abs(lon) in 0.23f..0.58f) -0.040f else 0f
            z += brow + cheek + chin + nose + eyeSocket
        }
        return rotate3D(Vec3(x, y, z), yaw, pitch)
    }

    val latCount = 12
    val lonCount = 20
    val grid = Array(latCount) { i ->
        val lat = (-1.18f + (2.36f * i / (latCount - 1)))
        Array(lonCount) { j ->
            val lon = (-PI + (2.0 * PI * j / lonCount)).toFloat()
            val p3 = headPoint(lat, lon)
            Pair(p3, project3D(p3, center, scale))
        }
    }

    for (i in 0 until latCount) {
        for (j in 0 until lonCount) {
            val (pA, prA) = grid[i][j]
            val (pB, prB) = grid[i][(j + 1) % lonCount]
            val zAvg = (pA.z + pB.z) * 0.5f
            if (zAvg > -0.35f) {
                val alpha = ((zAvg + 0.35f) / 1.15f).coerceIn(0.08f, 0.72f)
                drawLine(color.copy(alpha = alpha), Offset(prA.x, prA.y), Offset(prB.x, prB.y), strokeWidth = 1.3f)
            }
            if (i < latCount - 1) {
                val (pC, prC) = grid[i + 1][j]
                val zV = (pA.z + pC.z) * 0.5f
                if (zV > -0.35f) {
                    val alphaV = ((zV + 0.35f) / 1.15f).coerceIn(0.07f, 0.58f)
                    drawLine(color.copy(alpha = alphaV), Offset(prA.x, prA.y), Offset(prC.x, prC.y), strokeWidth = 1.05f)
                }
            }
        }
    }

    // LISA: Graceful flowing 3D wireframe hair strands framing temples & cheeks
    if (isLisa) {
        for (side in listOf(-1f, 1f)) {
            for (strand in 0..3) {
                val flare = 0.08f * strand
                var prevH: Vec3? = null
                for (step in 0..8) {
                    val t = step / 8f
                    val hx = side * (0.42f + flare + sin(t * PI.toFloat()) * 0.24f + t * 0.14f)
                    val hy = -0.68f + t * 1.56f
                    val hz = 0.28f - t * 0.32f - flare * 0.45f
                    val hp = project3D(rotate3D(Vec3(hx, hy, hz), yaw, pitch), center, scale)
                    if (prevH != null) {
                        drawLine(
                            color.copy(alpha = (0.72f - strand * 0.12f).coerceAtLeast(0.22f)),
                            Offset(prevH.x, prevH.y),
                            Offset(hp.x, hp.y),
                            strokeWidth = (2.1f - strand * 0.3f).coerceAtLeast(1.0f),
                            cap = StrokeCap.Round
                        )
                    }
                    prevH = hp
                }
            }
        }
        // Soft forehead hair crown arc
        var prevCrown: Vec3? = null
        for (i in 0..14) {
            val a = (-1.15f + 2.30f * i / 14f)
            val cp = project3D(rotate3D(Vec3(sin(a) * 0.56f, -0.78f + abs(sin(a)) * 0.22f, cos(a) * 0.52f), yaw, pitch), center, scale)
            if (prevCrown != null) {
                drawLine(color.copy(alpha = 0.68f), Offset(prevCrown.x, prevCrown.y), Offset(cp.x, cp.y), strokeWidth = 1.8f, cap = StrokeCap.Round)
            }
            prevCrown = cp
        }
    }

    // Glowing 3D Eyes & Eyebrows
    val eyeY = if (isLisa) -0.06f else -0.07f
    val eyeZ = 0.68f
    val eyeGlow = if (mode == JarvisMode.LISTENING) (if (isLisa) Color(0xFFFFD6F1) else Color(0xFF00FFB3)) else Color.White
    for (side in listOf(-1f, 1f)) {
        val ex = side * (if (isLisa) 0.22f else 0.24f)
        val eyeP = project3D(rotate3D(Vec3(ex, eyeY, eyeZ), yaw, pitch), center, scale)
        drawCircle(color.copy(alpha = 0.52f), radius = (if (isLisa) 13.5f else 11.5f) * eyeP.z, center = Offset(eyeP.x, eyeP.y))
        drawCircle(eyeGlow.copy(alpha = 0.96f), radius = (if (isLisa) 5.8f else 5.0f) * eyeP.z, center = Offset(eyeP.x, eyeP.y))

        if (isLisa) {
            // Delicate arched female eyebrow + subtle lash arc
            val b1 = project3D(rotate3D(Vec3(side * 0.11f, -0.21f, 0.67f), yaw, pitch), center, scale)
            val b2 = project3D(rotate3D(Vec3(side * 0.24f, -0.27f, 0.65f), yaw, pitch), center, scale)
            val b3 = project3D(rotate3D(Vec3(side * 0.36f, -0.20f, 0.56f), yaw, pitch), center, scale)
            drawLine(Color.White.copy(alpha = 0.72f), Offset(b1.x, b1.y), Offset(b2.x, b2.y), strokeWidth = 1.8f, cap = StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.72f), Offset(b2.x, b2.y), Offset(b3.x, b3.y), strokeWidth = 1.5f, cap = StrokeCap.Round)
        } else {
            // Crisp straight/angled male eyebrow ridge
            val b1 = project3D(rotate3D(Vec3(side * 0.10f, -0.20f, 0.70f), yaw, pitch), center, scale)
            val b2 = project3D(rotate3D(Vec3(side * 0.35f, -0.23f, 0.60f), yaw, pitch), center, scale)
            drawLine(color.copy(alpha = 0.85f), Offset(b1.x, b1.y), Offset(b2.x, b2.y), strokeWidth = 2.6f, cap = StrokeCap.Round)
        }
    }

    // 3D Sculpted Nose Bridge
    val nTop = project3D(rotate3D(Vec3(0f, -0.10f, 0.70f), yaw, pitch), center, scale)
    val nTip = project3D(rotate3D(Vec3(0f, 0.18f, if (isLisa) 0.80f else 0.85f), yaw, pitch), center, scale)
    drawLine(Color.White.copy(alpha = 0.62f), Offset(nTop.x, nTop.y), Offset(nTip.x, nTip.y), strokeWidth = if (isLisa) 1.6f else 2.1f, cap = StrokeCap.Round)

    // 3D Animated Talking Mouth
    val mWidth = if (isLisa) 0.155f else 0.185f
    val mLeft = project3D(rotate3D(Vec3(-mWidth, 0.40f, 0.61f), yaw, pitch), center, scale)
    val mRight = project3D(rotate3D(Vec3(mWidth, 0.40f, 0.61f), yaw, pitch), center, scale)
    val mTop = project3D(rotate3D(Vec3(0f, 0.40f - mouthGap * 0.5f, 0.66f), yaw, pitch), center, scale)
    val mBot = project3D(rotate3D(Vec3(0f, 0.40f + mouthGap * 0.8f, 0.65f), yaw, pitch), center, scale)
    val mouthColor = if (mode == JarvisMode.SPEAKING) Color.White.copy(alpha = 0.95f) else (if (isLisa) Color(0xFFFF8EC7) else color.copy(alpha = 0.9f))
    drawLine(mouthColor, Offset(mLeft.x, mLeft.y), Offset(mTop.x, mTop.y), strokeWidth = 2.5f, cap = StrokeCap.Round)
    drawLine(mouthColor, Offset(mTop.x, mTop.y), Offset(mRight.x, mRight.y), strokeWidth = 2.5f, cap = StrokeCap.Round)
    drawLine(mouthColor, Offset(mLeft.x, mLeft.y), Offset(mBot.x, mBot.y), strokeWidth = 2.3f, cap = StrokeCap.Round)
    drawLine(mouthColor, Offset(mBot.x, mBot.y), Offset(mRight.x, mRight.y), strokeWidth = 2.3f, cap = StrokeCap.Round)
}
