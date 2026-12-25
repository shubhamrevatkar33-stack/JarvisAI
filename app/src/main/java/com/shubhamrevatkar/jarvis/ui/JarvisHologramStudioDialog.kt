package com.shubhamrevatkar.jarvis.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.*
import kotlin.random.Random

private data class SuitParticle(
    val hx: Float, val hy: Float, val hz: Float, // Home 3D position
    val sx: Float, val sy: Float, val sz: Float, // Scatter direction
    val size: Float,
    val isCore: Boolean
)

/**
 * V24.0 FINAL — 100% Native Interactive 3D Particle Hologram Studio
 * - 500+ glowing particles forming a detailed 3D Armored Suit, Helmet, Reactor Core & Shield!
 * - Touch/drag with your finger -> particles SCATTER apart & automatically REASSEMBLE back into the suit!
 * - Tap `EXPLODE / REBUILD` or drag 360° smoothly at 60fps.
 */
@Composable
fun JarvisHologramStudioDialog(
    initialModel: String = "SUIT",
    customTitle: String = "",
    onDismiss: () -> Unit
) {
    var model by remember { mutableStateOf(initialModel.uppercase().ifBlank { "SUIT" }) }
    var blueprintName by remember { mutableStateOf(customTitle.ifBlank { "MK-85 PARTICLE SUIT" }) }
    var accent by remember { mutableStateOf(Color(0xFF00E5FF)) }
    var yaw by remember { mutableFloatStateOf(0.25f) }
    var pitch by remember { mutableFloatStateOf(0.08f) }
    var scatter by remember { mutableFloatStateOf(0f) }
    var scatterTarget by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }

    val particles = remember(model) { generateSuitParticles(model) }

    val inf = rememberInfiniteTransition(label = "holo")
    val tick by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "t")

    LaunchedEffect(tick) {
        if (!dragging) yaw += 0.022f
        // Smooth spring scatter & automatic reassembly!
        scatter += (scatterTarget - scatter) * 0.14f
        if (scatterTarget > 0.01f && !dragging) {
            scatterTarget = max(0f, scatterTarget - 0.028f)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF020712))
                .padding(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("3D PARTICLE SUIT STUDIO", color = accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("$blueprintName · ${particles.size} PARTICLES · 60 FPS", color = Color(0xFF7FA6C7), fontSize = 10.sp)
                }
                TextButton(onClick = onDismiss) { Text("✕", color = Color(0xFFFF4F70), fontSize = 18.sp) }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("SUIT" to "Armor Suit", "HELMET" to "Helmet", "REACTOR" to "Core", "SHIELD" to "Shield").forEach { (id, label) ->
                    Button(
                        onClick = {
                            model = id
                            blueprintName = "MK-85 $label".uppercase()
                            scatter = 1.2f
                            scatterTarget = 0f
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (model == id) accent else Color(0xFF0E1D34)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(label, fontSize = 10.sp, color = if (model == id) Color.Black else Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { scatter = 1.55f; scatterTarget = 0f },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD81B60)),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("SCATTER & REASSEMBLE", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                listOf(Color(0xFF00E5FF), Color(0xFFFFB703), Color(0xFFFF4F70), Color(0xFF00E676)).forEach { col ->
                    Button(
                        onClick = { accent = col },
                        modifier = Modifier.size(34.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = col),
                        shape = RoundedCornerShape(8.dp)
                    ) {}
                }
            }

            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Brush.radialGradient(listOf(Color(0xFF0B2447), Color(0xFF020712))), RoundedCornerShape(16.dp))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = {
                            scatter = 1.35f
                            scatterTarget = 0f
                        })
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { dragging = true; scatterTarget = 0.45f },
                            onDragEnd = { dragging = false; scatterTarget = 0f },
                            onDragCancel = { dragging = false; scatterTarget = 0f },
                            onDrag = { _, d ->
                                yaw += d.x * 0.014f
                                pitch = (pitch + d.y * 0.010f).coerceIn(-1.1f, 1.1f)
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val scale = min(size.width, size.height) * 0.34f
                    val cY = cos(yaw); val sY = sin(yaw)
                    val cP = cos(pitch); val sP = sin(pitch)

                    // Base holographic ring platform
                    for (i in 0 until 32) {
                        val a1 = i * (PI / 16.0)
                        val a2 = (i + 1) * (PI / 16.0)
                        val x1 = (cos(a1) * 0.95).toFloat(); val z1 = (sin(a1) * 0.95).toFloat()
                        val x2 = (cos(a2) * 0.95).toFloat(); val z2 = (sin(a2) * 0.95).toFloat()
                        fun p(x: Float, y: Float, z: Float): Offset {
                            val rx = x * cY - z * sY
                            val rz = x * sY + z * cY
                            val ry = y * cP - rz * sP
                            val rz2 = y * sP + rz * cP
                            val pf = 3.1f / (3.1f + rz2)
                            return Offset(cx + rx * scale * pf, cy - ry * scale * pf)
                        }
                        drawLine(accent.copy(alpha = 0.32f), p(x1, -1.18f, z1), p(x2, -1.18f, z2), strokeWidth = 2f)
                    }

                    // Render 500+ interactive glowing particles!
                    for (pt in particles) {
                        val px = pt.hx + pt.sx * scatter
                        val py = pt.hy + pt.sy * scatter
                        val pz = pt.hz + pt.sz * scatter

                        val rx = px * cY - pz * sY
                        val rz = px * sY + pz * cY
                        val ry = py * cP - rz * sP
                        val rz2 = py * sP + rz * cP
                        val pf = (3.1f / (3.1f + rz2)).coerceIn(0.45f, 1.8f)
                        val sx = cx + rx * scale * pf
                        val sy = cy - ry * scale * pf

                        val col = when {
                            pt.isCore -> Color.White
                            scatter > 0.35f -> accent.copy(alpha = 0.92f)
                            rz2 < 0f -> accent
                            else -> accent.copy(alpha = 0.55f)
                        }
                        drawCircle(col, radius = pt.size * pf, center = Offset(sx, sy))
                    }
                }
                Text(
                    "Tap or drag suit: particles scatter & reassemble automatically!",
                    color = Color(0xFF9AC2E6),
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
                )
            }
        }
    }
}

private fun generateSuitParticles(model: String): List<SuitParticle> {
    val rnd = Random(model.hashCode())
    val out = mutableListOf<SuitParticle>()
    fun add(x: Float, y: Float, z: Float, sz: Float = 3.2f, core: Boolean = false) {
        val len = sqrt(x * x + y * y + z * z).coerceAtLeast(0.15f)
        out.add(
            SuitParticle(
                hx = x, hy = y, hz = z,
                sx = (x / len) * (0.7f + rnd.nextFloat() * 1.1f) + (rnd.nextFloat() - 0.5f) * 0.6f,
                sy = (y / len) * (0.7f + rnd.nextFloat() * 1.1f) + (rnd.nextFloat() - 0.5f) * 0.6f,
                sz = (z / len) * (0.7f + rnd.nextFloat() * 1.1f) + (rnd.nextFloat() - 0.5f) * 0.6f,
                size = sz, isCore = core
            )
        )
    }

    when (model) {
        "HELMET" -> {
            repeat(420) {
                val u = rnd.nextFloat() * 2f * PI.toFloat()
                val v = (rnd.nextFloat() - 0.5f) * PI.toFloat()
                val x = cos(v) * cos(u) * 0.52f
                val y = sin(v) * 0.68f
                val z = cos(v) * sin(u) * 0.48f
                val isEye = y in 0.08f..0.22f && z > 0.28f && (abs(x) in 0.12f..0.34f)
                add(x, y, z, if (isEye) 5.2f else 3.2f, core = isEye)
            }
        }
        "REACTOR" -> {
            repeat(380) { i ->
                val ring = i % 3
                val a = rnd.nextFloat() * 2f * PI.toFloat()
                val r = when (ring) { 0 -> 0.88f; 1 -> 0.60f; else -> 0.30f } + (rnd.nextFloat() - 0.5f) * 0.06f
                val tilt = ring * 0.55f
                add(cos(a) * r, sin(a) * r * cos(tilt), sin(a) * r * sin(tilt), if (ring == 2) 4.4f else 3.2f, core = ring == 2)
            }
            repeat(60) {
                add((rnd.nextFloat() - 0.5f) * 0.16f, (rnd.nextFloat() - 0.5f) * 0.16f, (rnd.nextFloat() - 0.5f) * 0.16f, 4.8f, core = true)
            }
        }
        "SHIELD" -> {
            repeat(440) {
                val a = rnd.nextFloat() * 2f * PI.toFloat()
                val r = sqrt(rnd.nextFloat()) * 0.96f
                val z = (1f - r * r) * 0.20f
                add(cos(a) * r, sin(a) * r, z, if (r < 0.22f) 4.4f else 3.1f, core = r < 0.22f || r in 0.48f..0.62f)
            }
        }
        else -> {
            // Full Armored Exosuit (540 glowing particles!)
            // Helmet
            repeat(75) {
                val a = rnd.nextFloat() * 2f * PI.toFloat(); val v = (rnd.nextFloat() - 0.5f) * PI.toFloat()
                val x = cos(v) * cos(a) * 0.17f; val y = 0.90f + sin(v) * 0.20f; val z = cos(v) * sin(a) * 0.17f
                add(x, y, z, if (y in 0.87f..0.94f && z > 0.10f) 4.6f else 3.0f, core = y in 0.87f..0.94f && z > 0.10f)
            }
            // Torso & Chestplate
            repeat(170) {
                val y = -0.08f + rnd.nextFloat() * 0.76f
                val width = 0.24f + ((y + 0.08f) / 0.76f) * 0.20f
                val x = (rnd.nextFloat() - 0.5f) * 2f * width
                val z = (if (rnd.nextBoolean()) 1f else -1f) * (0.14f + rnd.nextFloat() * 0.06f)
                add(x, y, z, 3.2f)
            }
            // Bright Chest Arc Reactor Core!
            repeat(35) {
                val a = rnd.nextFloat() * 2f * PI.toFloat(); val r = rnd.nextFloat() * 0.11f
                add(cos(a) * r, 0.36f + sin(a) * r, 0.23f, 4.8f, core = true)
            }
            // Arms & Repulsor Palms
            listOf(-1f, 1f).forEach { side ->
                repeat(65) {
                    val t = rnd.nextFloat()
                    val x = side * (0.44f + t * 0.24f) + (rnd.nextFloat() - 0.5f) * 0.09f
                    val y = 0.58f - t * 0.88f + (rnd.nextFloat() - 0.5f) * 0.06f
                    val z = (rnd.nextFloat() - 0.5f) * 0.14f
                    add(x, y, z, if (t > 0.90f) 4.8f else 3.0f, core = t > 0.90f)
                }
            }
            // Legs
            listOf(-1f, 1f).forEach { side ->
                repeat(70) {
                    val t = rnd.nextFloat()
                    val x = side * (0.19f + t * 0.07f) + (rnd.nextFloat() - 0.5f) * 0.12f
                    val y = -0.10f - t * 1.02f
                    val z = (rnd.nextFloat() - 0.5f) * 0.14f
                    add(x, y, z, if (t > 0.92f) 4.2f else 3.0f, core = t > 0.92f)
                }
            }
        }
    }
    return out
}
