package com.shubhamrevatkar.jarvis.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun CosmicIntroOverlay(
    persona: String,
    onSpeakLine: (String, () -> Unit) -> Unit,
    onWarmUp: () -> Unit = {},
    onFinish: () -> Unit
) {
    val isLisa = persona.equals("LISA", ignoreCase = true)
    val accent = if (isLisa) Color(0xFFFF66B2) else Color(0xFF00E5FF)
    var step by remember { mutableStateOf(0) } // 0: tap light, 1: intro, 2: memory, 3: capabilities, 4: ready
    var speechFinishedForStep by remember { mutableStateOf(-1) }

    val stars = remember {
        val rng = Random(42)
        List(75) { Triple(rng.nextFloat(), rng.nextFloat(), rng.nextFloat() * 2.2f + 0.8f) }
    }

    val trans = rememberInfiniteTransition(label = "cosmic")
    val spin by trans.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)),
        label = "cosmicSpin"
    )
    val pulse by trans.animateFloat(
        initialValue = 0.90f, targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "cosmicPulse"
    )

    // Warm up Render voice server immediately when intro screen appears
    LaunchedEffect(Unit) {
        onWarmUp()
    }

    // Play each line COMPLETELY before moving to next step — zero overlap, zero silence!
    LaunchedEffect(step) {
        val line = when (step) {
            1 -> if (isLisa) "नमस्ते, मैं लीसा हूँ। मैं जाग रही हूँ।" else "नमस्ते, मैं जार्विस हूँ। मैं जाग रहा हूँ।"
            2 -> if (isLisa) "तुम जो कहोगे, मैं याद रखूँगी।" else "तुम जो कहोगे, मैं याद रखूँगा।"
            3 -> if (isLisa) "कॉल, अलार्म, गाने, व्हाट्सएप, यूट्यूब, सब मैं संभाल लूँगी।" else "कॉल, अलार्म, गाने, व्हाट्सएप, यूट्यूब, सब मैं संभाल लूँगा।"
            4 -> if (isLisa) "लीसा — तुम्हारी AI, तुम्हारी आवाज़। चलो शुरू करते हैं।" else "जार्विस — तुम्हारा AI, तुम्हारी आवाज़। चलो शुरू करते हैं।"
            else -> ""
        }
        if (line.isNotBlank()) {
            val currentStep = step
            var advanced = false
            onSpeakLine(line) {
                speechFinishedForStep = currentStep
                if (!advanced && currentStep in 1..3) {
                    advanced = true
                }
            }
            // Wait until speech actually finishes (with 12s safety cap only if offline)
            var waited = 0
            while (speechFinishedForStep != currentStep && waited < 12000 && step == currentStep) {
                delay(120L)
                waited += 120
            }
            if (currentStep in 1..3 && step == currentStep) {
                delay(420L)
                step = currentStep + 1
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF040914), Color(0xFF0A1428), Color(0xFF050B16))
                )
            )
            .clickable { if (step == 0) step = 1 }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val c = Offset(w / 2f, h * 0.44f)

            stars.forEach { (sx, sy, sr) ->
                drawCircle(
                    color = Color.White.copy(alpha = (0.35f + sr * 0.16f).coerceIn(0.2f, 0.85f)),
                    radius = sr,
                    center = Offset(sx * w, sy * h)
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White, accent.copy(alpha = 0.78f), accent.copy(alpha = 0.12f), Color.Transparent),
                    center = c,
                    radius = 120f * pulse
                ),
                radius = 120f * pulse,
                center = c
            )

            val ringCount = if (step == 0) 1 else if (step == 1) 3 else 5
            for (ring in 1..ringCount) {
                val rr = 58f * ring * (if (step >= 2) 1.0f else 0.78f)
                val pts = 24
                for (i in 0 until pts) {
                    val a = ((i * 360f / pts) + spin * (if (ring % 2 == 0) 0.35f else -0.25f)) * PI / 180.0
                    val p = Offset(c.x + (cos(a) * rr).toFloat(), c.y + (sin(a) * rr).toFloat())
                    val aNext = (((i + 1) * 360f / pts) + spin * (if (ring % 2 == 0) 0.35f else -0.25f)) * PI / 180.0
                    val pNext = Offset(c.x + (cos(aNext) * rr).toFloat(), c.y + (sin(aNext) * rr).toFloat())
                    drawLine(accent.copy(alpha = 0.18f), p, pNext, strokeWidth = 1.0f)
                    if (ring >= 2 && i % 2 == 0) {
                        drawLine(accent.copy(alpha = 0.13f), c, p, strokeWidth = 0.8f)
                    }
                    val dotColor = if (ring % 3 == 0 && i % 4 == 0) Color(0xFFFFC857) else accent
                    drawCircle(dotColor.copy(alpha = 0.85f), radius = if (i % 3 == 0) 3.0f else 1.8f, center = p)
                }
            }
        }

        Text(
            "Chhodo",
            color = Color(0xFF9FB8D4),
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .clickable { onFinish() }
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 72.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (step) {
                0 -> {
                    Text("Roshni ko chhuo", color = Color(0xFFD6EAFF), fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                    Text("Tap light to wake ${if (isLisa) "LISA" else "JARVIS"}", color = Color(0xFF7D9EC0), fontSize = 12.sp)
                }
                1 -> Text(if (isLisa) "Namaste, main Lisa hoon." else "Namaste, main Jarvis hoon.", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                2 -> Text(if (isLisa) "Tum jo kahoge,\nmain yaad rakhungi." else "Tum jo kahoge,\nmain yaad rakhunga.", color = Color.White, fontSize = 22.sp, textAlign = TextAlign.Center)
                3 -> {
                    Text("Call · WhatsApp · YouTube\nAlarm · Gaane · Vision · Maps", color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Text(if (isLisa) "Sab main sambhal lungi." else "Sab main sambhal lunga.", color = Color.White, fontSize = 18.sp)
                }
                4 -> {
                    Text(if (isLisa) "L I S A" else "J A R V I S", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Light, letterSpacing = 8.sp)
                    Text(if (isLisa) "Tumhari AI, Tumhari Awaaz." else "Tumhara AI, Tumhari Awaaz.", color = Color(0xFFC2DCFA), fontSize = 16.sp)
                    Text("Developer: Shubham Revatkar", color = Color(0xFF7D9EC0), fontSize = 11.sp)
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .background(Color(0xFF143154), RoundedCornerShape(28.dp))
                            .border(1.2.dp, accent, RoundedCornerShape(28.dp))
                            .clickable { onFinish() }
                            .padding(horizontal = 28.dp, vertical = 13.dp)
                    ) {
                        Text("→  Chalo, shuru karte hain", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
