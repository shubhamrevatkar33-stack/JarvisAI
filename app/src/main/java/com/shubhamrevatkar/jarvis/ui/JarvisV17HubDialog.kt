package com.shubhamrevatkar.jarvis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian

/**
 * JARVIS & LISA V22.0 ROCKET Command Hub
 * Central control panel for ALL existing + V22.0 modules without losing ANY prior feature!
 */
@Composable
fun JarvisV17HubDialog(
    onOpenMap: (Int) -> Unit,
    onOpenApkTerminal: () -> Unit,
    onOpenTrading: () -> Unit,
    onOpenVisionMood: () -> Unit,
    onOpenWhiteboard: () -> Unit = {},
    onOpenHologram: () -> Unit = {},
    onOpenBirthdayCake: () -> Unit = {},
    onOpenPcDeck: () -> Unit = {},
    onOpenGames: (Int) -> Unit = {},
    onOpenNewsCategory: (String) -> Unit = {},
    onOpenPhotoStudio: () -> Unit = {},
    onSpeakStatus: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var touchGuard by remember { mutableStateOf(JarvisSecurityGuardian.isTouchGuardOn(ctx)) }
    var armed by remember { mutableStateOf(JarvisSecurityGuardian.isSecurityArmed(ctx)) }
    var autoReply by remember { mutableStateOf(JarvisSecurityGuardian.isAutoReplyOn(ctx)) }
    var clapWake by remember { mutableStateOf(JarvisSecurityGuardian.isClapWakeOn(ctx)) }
    var sosPhone by remember { mutableStateOf(JarvisSecurityGuardian.getSosPhone(ctx)) }
    var awayTargetName by remember { mutableStateOf(JarvisSecurityGuardian.getAwayTargetName(ctx)) }
    var awayMsg by remember { mutableStateOf(JarvisSecurityGuardian.getAwayStatus(ctx)) }
    var jarvisStyle by remember { mutableStateOf(JarvisSecurityGuardian.getJarvisVoiceStyle(ctx)) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040914))
                .padding(14.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("A-to-Z CONTROLS DECK · V27.3 LIVING LISA", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                TextButton(onClick = onDismiss) { Text("✕", color = Color(0xFFFF4F70), fontSize = 18.sp) }
            }
            Text("Developer: Shubham Revatkar  ·  All 27 Features Unified", color = Color(0xFF7B93B2), fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))

            // 0a. V27.0 AI PHOTO STUDIO (Generate & Cinematic Edit)
            HubCard("🎨 AI Photo Studio (Generate & Cinematic Edit)") {
                Text("Devta / Wallpaper / Custom Art · Apni Photo Cinematic Edit", color = Color(0xFF9AC2DF), fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { onDismiss(); onOpenPhotoStudio() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899))
                ) {
                    Text("✨ Open AI Photo Studio", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            // 0. V26.0 ARCADE: 2-Player Games (YOU vs JARVIS / LISA!)
            HubCard("🎮 2-Player Games Arcade (YOU vs AI)") {
                Text("Chess 6×6 · Tic-Tac-Toe · Connect 4 · RPS Bo5 · Mind Duel", color = Color(0xFF9AC2DF), fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { onOpenGames(0) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B8D4))
                ) {
                    Text("▶ Play Games vs JARVIS / LISA", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            // 1. MAIN: Security Guardian + Touch Guard
            HubCard("🛡️ Security Guardian & Touch Guard") {
                ToggleRow("Touch Guard Shield (Accidental / Anti-Tamper)", touchGuard) { next ->
                    touchGuard = next
                    onSpeakStatus(JarvisSecurityGuardian.toggleTouchGuard(ctx, next, onSpeakStatus))
                }
                ToggleRow("Away Mode Auto-Detect & Phone Lock", armed) { next ->
                    armed = next
                    onSpeakStatus(JarvisSecurityGuardian.armSecurity(ctx, next, onSpeakStatus))
                }
                OutlinedTextField(
                    value = awayTargetName,
                    onValueChange = { awayTargetName = it; JarvisSecurityGuardian.setAwayTargetName(ctx, it) },
                    label = { Text("Away/SOS Contact Name (e.g. Shubham Dada)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF1F385C)
                    )
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = sosPhone,
                    onValueChange = { sosPhone = it; JarvisSecurityGuardian.setSosPhone(ctx, it) },
                    label = { Text("SOS Mobile Backup (+91...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF1F385C)
                    )
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        JarvisSecurityGuardian.triggerDirectSos(ctx, awayTargetName, onSpeakStatus)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD50032))
                ) {
                    Text("🚨 TRIGGER SOS SIREN & ALERT NOW", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            // 2. Wake & Universal Social Auto-Reply
            HubCard("⚡ Wake, Clap & Social Auto-Reply") {
                Button(
                    onClick = {
                        runCatching {
                            val i = android.content.Intent(
                                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                android.net.Uri.parse("package:${ctx.packageName}")
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            ctx.startActivity(i)
                        }
                        onSpeakStatus("बैटरी अनरिस्ट्रिक्टेड ऑन कर दो बॉस, स्क्रीन ऑफ पर भी माइक जगा रहेगा!")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E4D64))
                ) { Text("Keep Screen-Off Wake Mic Alive (Battery)", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(4.dp))
                ToggleRow("Double-Clap to Wake (Mobile + PC)", clapWake) { next ->
                    clapWake = next
                    JarvisSecurityGuardian.setClapWakeOn(ctx, next)
                }
                ToggleRow("Universal Social Auto-Reply (WA/IG/TG/SMS)", autoReply) { next ->
                    autoReply = next
                    JarvisSecurityGuardian.setAutoReplyOn(ctx, next)
                    onSpeakStatus(if (next) "ऑटो रिप्लाई ऑन कर दिया बॉस।" else "ऑटो रिप्लाई ऑफ कर दिया बॉस।")
                }
                OutlinedTextField(
                    value = awayMsg,
                    onValueChange = { awayMsg = it; JarvisSecurityGuardian.setAwayStatus(ctx, it) },
                    label = { Text("Auto-Reply Status") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF1F385C)
                    )
                )
            }

            // 3. JARVIS Male Voice Style
            HubCard("🎙️ JARVIS Male Voice Style") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { jarvisStyle = "bhaichara"; JarvisSecurityGuardian.setJarvisVoiceStyle(ctx, "bhaichara") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = if (jarvisStyle == "bhaichara") Color(0xFF00E676) else Color(0xFF1A2B45))
                    ) { Text("REAL BHAI", color = if (jarvisStyle == "bhaichara") Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    Button(
                        onClick = { jarvisStyle = "british"; JarvisSecurityGuardian.setJarvisVoiceStyle(ctx, "british") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = if (jarvisStyle == "british") Color(0xFF00E5FF) else Color(0xFF1A2B45))
                    ) { Text("BRITISH", color = if (jarvisStyle == "british") Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                }
            }

            // 4. V22.0 ROCKET New Tools
            HubCard("🚀 V22.0 ROCKET Power Tools") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onDismiss(); onOpenWhiteboard() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B8D4))) {
                        Text("Whiteboard", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { onDismiss(); onOpenHologram() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5E35B1))) {
                        Text("3D Hologram", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onDismiss(); onOpenBirthdayCake() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD81B60))) {
                        Text("Birthday Cake", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { onDismiss(); onOpenVisionMood() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E4D64))) {
                        Text("Care Vision", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { onDismiss(); onOpenNewsCategory("india") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F3B61))) {
                        Text("India News", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { onDismiss(); onOpenNewsCategory("gold") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB8860B))) {
                        Text("Gold/Silver", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { onDismiss(); onOpenNewsCategory("world") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F3B61))) {
                        Text("World News", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 4b. Dedicated PC / Laptop / Computer Connect & Call Panel
            HubCard("💻 PC / Laptop / Computer Deck (Separate)") {
                Button(
                    onClick = { onDismiss(); onOpenPcDeck() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF))
                ) { Text("Open PC / Laptop Connect & Call HUD", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }

            // 5. Existing Tools (Kept 100% intact)
            HubCard("🧭 Maps, Trading & APK Builder") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onDismiss(); onOpenMap(0) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A8E8))) {
                        Text("Route Map", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { onDismiss(); onOpenMap(1) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0088CC))) {
                        Text("3D Globe", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onDismiss(); onOpenApkTerminal() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6A4C93))) {
                        Text("APK Terminal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { onDismiss(); onOpenTrading() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B8A5A))) {
                        Text("AI Trading", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun HubCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .background(Color(0xFF0A1426), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFF1C3A5E), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(title, color = Color(0xFF00E5FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFFD6E6FA), fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
