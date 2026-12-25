package com.shubhamrevatkar.jarvis.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class GalaxyPlanetNode(
    val label: String,
    val color: Color,
    val innerRing: Boolean,
    val baseAngleDeg: Float,
    val onClick: () -> Unit
)

/**
 * V23.0 GALAXY — Live Milky Way Orbiting Options Overlay!
 * - Displays dynamic Time-of-Day greeting ("Good Morning / Afternoon / Evening / Night, Shubham")
 *   + live temperature badge right at the top of the home screen.
 * - Renders 2 elliptical glowing Milky Way orbit rings around the central JARVIS / LISA core.
 * - Every option orbits smoothly like planets around the galaxy & is 100% tappable!
 */
@Composable
fun JarvisGalaxyOverlay(
    greeting: String,
    weatherText: String,
    accent: Color,
    nodes: List<GalaxyPlanetNode>,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "galaxy")
    val angleInner by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing)),
        label = "inner"
    )
    val angleOuter by inf.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(34000, easing = LinearEasing)),
        label = "outer"
    )

    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val cx = wPx / 2f
        val cy = hPx * 0.44f
        val rxInner = wPx * 0.34f
        val ryInner = hPx * 0.145f
        val rxOuter = wPx * 0.44f
        val ryOuter = hPx * 0.215f

        // 1. Subtle glowing Milky Way elliptical orbit rings
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawOval(
                color = accent.copy(alpha = 0.24f),
                topLeft = Offset(cx - rxInner, cy - ryInner),
                size = androidx.compose.ui.geometry.Size(rxInner * 2f, ryInner * 2f),
                style = Stroke(width = 1.6f)
            )
            drawOval(
                color = accent.copy(alpha = 0.16f),
                topLeft = Offset(cx - rxOuter, cy - ryOuter),
                size = androidx.compose.ui.geometry.Size(rxOuter * 2f, ryOuter * 2f),
                style = Stroke(width = 1.3f)
            )
            // Star dust particles twinkling gently
            val dust = listOf(0.1f, 0.22f, 0.37f, 0.51f, 0.68f, 0.83f, 0.94f)
            dust.forEachIndexed { idx, frac ->
                val a = (angleOuter + idx * 51f) * (PI / 180.0)
                val sx = cx + (rxOuter * (0.72f + frac * 0.28f)) * cos(a).toFloat()
                val sy = cy + (ryOuter * (0.72f + frac * 0.28f)) * sin(a).toFloat()
                drawCircle(color = Color.White.copy(alpha = 0.45f), radius = 2.4f, center = Offset(sx, sy))
            }
        }

        // 2. Top Futuristic Greeting + Live Weather Pill (clearly visible!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xCC041024), Color(0xBB092042), Color(0xCC041024))
                    ),
                    RoundedCornerShape(14.dp)
                )
                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    greeting,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "GALAXY CORE V23.0 · TAP ANY ORBITING PLANET",
                    color = accent.copy(alpha = 0.88f),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .background(accent.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(weatherText, color = Color(0xFF00E676), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 3. Orbiting Interactive Planet Buttons!
        nodes.forEach { node ->
            val deg = node.baseAngleDeg + if (node.innerRing) angleInner else angleOuter
            val rad = deg * (PI / 180.0)
            val rx = if (node.innerRing) rxInner else rxOuter
            val ry = if (node.innerRing) ryInner else ryOuter
            val px = cx + rx * cos(rad).toFloat()
            val py = cy + ry * sin(rad).toFloat()
            val pillHalfW = with(density) { 38.dp.toPx() }
            val pillHalfH = with(density) { 14.dp.toPx() }

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset((px - pillHalfW).roundToInt(), (py - pillHalfH).roundToInt())
                    }
                    .background(
                        Color(0xD8051329),
                        RoundedCornerShape(50)
                    )
                    .border(1.2.dp, node.color.copy(alpha = 0.85f), RoundedCornerShape(50))
                    .clickable { node.onClick() }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    node.label,
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
