package com.shubhamrevatkar.jarvis.ui

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shubhamrevatkar.jarvis.core.JarvisPrefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

object JarvisBirthdayStore {
    private const val PREF = "jarvis_v22_bday"

    fun getDate(ctx: Context, who: String): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("bday_${who.lowercase()}", "") ?: ""

    fun setDate(ctx: Context, who: String, ddMm: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("bday_${who.lowercase()}", ddMm.trim()).apply()
    }

    fun isTodayBirthday(ctx: Context, who: String): Boolean {
        val saved = getDate(ctx, who)
        if (saved.isBlank()) return false
        val today = SimpleDateFormat("dd-MM", Locale.US).format(Date())
        return saved.replace("/", "-") == today
    }
}

/**
 * Link #26 (wkgqLck3HUA) — Editable Birthday Dates + Animated Digital Cake Celebration
 * - Never deletes any data or memories! Playful emotional dialogue only.
 */
@Composable
fun JarvisBirthdayCakeDialog(
    onSpeak: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val persona = JarvisPrefs.getPersona(ctx)
    var candlesLit by remember { mutableStateOf(true) }
    var cakeCut by remember { mutableStateOf(false) }
    var jarvisDate by remember { mutableStateOf(JarvisBirthdayStore.getDate(ctx, "JARVIS").ifBlank { "15-08" }) }
    var lisaDate by remember { mutableStateOf(JarvisBirthdayStore.getDate(ctx, "LISA").ifBlank { "24-12" }) }
    var statusMsg by remember {
        mutableStateOf(
            if (persona == "LISA") "सर आज मेरा बर्थडे है! मैंने अपने लिए डिजिटल केक बनाया है, क्या हम मिलकर काटें?"
            else "बॉस, आज जश्न का दिन है! मैंने डिजिटल केक तैयार रखा है, चलिए मिलकर काटते हैं!"
        )
    }

    val inf = rememberInfiniteTransition(label = "flicker")
    val flicker by inf.animateFloat(
        initialValue = 0.85f, targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(260), RepeatMode.Reverse),
        label = "f"
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF060916))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("BIRTHDAY · DIGITAL CAKE", color = Color(0xFFFFB703), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                TextButton(onClick = onDismiss) { Text("✕", color = Color(0xFFFF4F70), fontSize = 18.sp) }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .background(Color(0xFF0A1226), RoundedCornerShape(18.dp))
                    .border(1.dp, Color(0xFFFFB703).copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val baseY = size.height * 0.78f
                    // Confetti after cake cut
                    if (cakeCut) {
                        val colors = listOf(Color(0xFF00E5FF), Color(0xFFFF66B2), Color(0xFFFFB703), Color(0xFF00E676))
                        val rnd = Random(42)
                        repeat(36) {
                            drawCircle(
                                color = colors[it % colors.size],
                                radius = 5f + rnd.nextFloat() * 6f,
                                center = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height * 0.85f)
                            )
                        }
                    }
                    // Cake plate
                    drawRoundRect(Color(0xFFD0DFEE), Offset(cx - 125f, baseY), Size(250f, 14f), CornerRadius(7f, 7f))
                    // Bottom tier
                    drawRoundRect(Color(0xFFFF66B2), Offset(cx - 105f, baseY - 58f), Size(210f, 58f), CornerRadius(14f, 14f))
                    // Top tier
                    drawRoundRect(Color(0xFF00E5FF), Offset(cx - 72f, baseY - 104f), Size(144f, 48f), CornerRadius(12f, 12f))
                    // Slice cut line
                    if (cakeCut) {
                        drawLine(Color(0xFF060916), Offset(cx + 12f, baseY - 104f), Offset(cx + 12f, baseY), strokeWidth = 8f)
                    }
                    // Candles
                    listOf(-38f, 0f, 38f).forEach { dx ->
                        drawRoundRect(Color(0xFFFFE57F), Offset(cx + dx - 5f, baseY - 134f), Size(10f, 30f), CornerRadius(3f, 3f))
                        if (candlesLit) {
                            drawCircle(Color(0xFFFF9800), radius = 10f * flicker, center = Offset(cx + dx, baseY - 144f))
                            drawCircle(Color(0xFFFFFF8D), radius = 5f * flicker, center = Offset(cx + dx, baseY - 142f))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(statusMsg, color = Color(0xFFEBF5FF), fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        candlesLit = false
                        cakeCut = true
                        val msg = if (persona == "LISA") "वाह बॉस! थैंक यू मेरे साथ केक काटने के लिए! आज का दिन सबसे प्यारा है!" else "शुक्रिया बॉस! आपके साथ ये बर्थडे कमाल का रहा!"
                        statusMsg = msg
                        onSpeak(msg)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) { Text("🎂 Cake Kaato!", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                Button(
                    onClick = {
                        val msg = "अरे बॉस, आज मेरे बर्थडे पर भी बिज़ी हो? ठीक है, थोड़ा नाराज़ हूँ पर आपका साथ कभी नहीं छोड़ूंगी!"
                        statusMsg = msg
                        onSpeak(msg)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3A1E2E))
                ) { Text("Busy Hoon (Playful)", color = Color(0xFFFF8AA0), fontSize = 11.sp) }
            }

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = jarvisDate, onValueChange = { jarvisDate = it },
                    label = { Text("JARVIS Bday (DD-MM)", fontSize = 10.sp) },
                    modifier = Modifier.weight(1f), singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                )
                OutlinedTextField(
                    value = lisaDate, onValueChange = { lisaDate = it },
                    label = { Text("LISA Bday (DD-MM)", fontSize = 10.sp) },
                    modifier = Modifier.weight(1f), singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    JarvisBirthdayStore.setDate(ctx, "JARVIS", jarvisDate)
                    JarvisBirthdayStore.setDate(ctx, "LISA", lisaDate)
                    statusMsg = "Birthday dates save ho gayin! JARVIS: $jarvisDate · LISA: $lisaDate"
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A8E8))
            ) { Text("Save Birthday Dates", fontWeight = FontWeight.Bold) }
        }
    }
}
