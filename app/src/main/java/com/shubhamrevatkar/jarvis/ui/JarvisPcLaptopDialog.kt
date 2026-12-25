package com.shubhamrevatkar.jarvis.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import com.shubhamrevatkar.jarvis.core.JarvisPcBridge
import com.shubhamrevatkar.jarvis.core.JarvisV16Agent
import kotlinx.coroutines.launch

/**
 * V22.0 ROCKET — Dedicated Futuristic PC / Laptop / Computer Connect & Call Deck
 * - Completely separate panel from mobile controls!
 * - Connect PC, Laptop, or Computer via Wi-Fi URL + Secret Token or Quick Pair code.
 * - PC <-> Mobile Call / Alert Bridge (ring PC or wake via Wake-on-LAN).
 * - Wide-screen Desktop HUD info (`pc_companion/jarvis_pc_dashboard.html` in backend zip).
 */
@Composable
fun JarvisPcLaptopDialog(
    onSpeak: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var selDev by remember { mutableStateOf(JarvisPcBridge.getActiveDevice(ctx)) }
    var pcUrl by remember { mutableStateOf(JarvisPcBridge.getUrl(ctx, selDev)) }
    var pcToken by remember { mutableStateOf(JarvisPcBridge.getToken(ctx, selDev)) }
    var quickPair by remember { mutableStateOf("") }
    var macAddr by remember { mutableStateOf(JarvisV16Agent.getLastMac(ctx)) }
    var statusText by remember { mutableStateOf("Select PC / Laptop / Computer and tap Test Ping.") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF030814))
                .padding(14.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("PC / LAPTOP / COMPUTER DECK", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Futuristic Desktop HUD Mode · Voice Call Bridge", color = Color(0xFF7B9CC0), fontSize = 11.sp)
                }
                TextButton(onClick = onDismiss) { Text("✕", color = Color(0xFFFF4F70), fontSize = 18.sp) }
            }

            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF081428), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Column {
                    Text("Desktop Wide-Screen Hologram HUD", color = Color(0xFF00E676), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Jab aap PC/Laptop par `jarvis_pc_dashboard.html` kholenge, wahan mobile jaisa nahi balki full wide-screen futuristic JARVIS/LISA desktop hologram HUD dikhega (Live Clock, Arc Reactor Core, Live Crypto/Stock Graph & Voice Command).",
                        color = Color(0xFFD0E4F8), fontSize = 11.sp, lineHeight = 16.sp
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("SELECT DEVICE", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JarvisPcBridge.DEVICES.forEach { dev ->
                    Button(
                        onClick = {
                            selDev = dev
                            JarvisPcBridge.setActiveDevice(ctx, dev)
                            pcUrl = JarvisPcBridge.getUrl(ctx, dev)
                            pcToken = JarvisPcBridge.getToken(ctx, dev)
                            statusText = "$dev selected."
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selDev == dev) Color(0xFF00E5FF) else Color(0xFF10223B)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(dev, color = if (selDev == dev) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pcUrl, onValueChange = { pcUrl = it },
                label = { Text("1) Wi-Fi URL (e.g. http://192.168.1.10:8765)", fontSize = 11.sp) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF1F385C))
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = pcToken, onValueChange = { pcToken = it },
                label = { Text("Secret Pair Token", fontSize = 11.sp) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF1F385C))
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = quickPair, onValueChange = { quickPair = it },
                label = { Text("2) Quick Pair Code (IP:8765:TOKEN)", fontSize = 11.sp) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFF00E5FF), unfocusedBorderColor = Color(0xFF1F385C))
            )

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        JarvisPcBridge.saveDeviceConfig(ctx, selDev, pcUrl, pcToken)
                        statusText = "$selDev config saved!"
                        Toast.makeText(ctx, "$selDev saved!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A8E8))
                ) { Text("SAVE $selDev", fontWeight = FontWeight.Bold, fontSize = 11.sp) }

                Button(
                    onClick = {
                        if (JarvisPcBridge.parseAndSaveQuickPair(ctx, selDev, quickPair)) {
                            pcUrl = JarvisPcBridge.getUrl(ctx, selDev)
                            pcToken = JarvisPcBridge.getToken(ctx, selDev)
                            statusText = "$selDev Quick Paired!"
                        } else statusText = "Format: IP:8765:TOKEN"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853))
                ) { Text("QUICK PAIR", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp) }

                Button(
                    onClick = {
                        statusText = "Pinging $selDev..."
                        scope.launch { statusText = JarvisPcBridge.testConnection(ctx, selDev) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5E35B1))
                ) { Text("TEST PING", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
            }

            Spacer(Modifier.height(12.dp))
            Text("PC ↔ MOBILE CALL & WAKE BRIDGE", color = Color(0xFFFFB703), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = macAddr, onValueChange = { macAddr = it; JarvisV16Agent.saveLastMac(ctx, it) },
                label = { Text("PC MAC Address (AA:BB:CC:DD:EE:FF)", fontSize = 11.sp) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFFFFB703), unfocusedBorderColor = Color(0xFF1F385C))
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            val ok = JarvisV16Agent.sendWakeOnLan(macAddr)
                            statusText = if (ok) "Wake-on-LAN signal sent to $selDev!" else "Invalid MAC address format."
                            onSpeak(if (ok) "$selDev ऑन हो रहा है बॉस।" else "MAC एड्रेस सही नहीं है बॉस।")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706))
                ) { Text("WAKE UP PC", fontWeight = FontWeight.Bold, fontSize = 11.sp) }

                Button(
                    onClick = {
                        statusText = "Sending Voice Call Alert to $selDev..."
                        scope.launch {
                            val res = JarvisPcBridge.testConnection(ctx, selDev)
                            statusText = if (res.contains("ONLINE", true) || res.contains("OK", true)) {
                                "$selDev Call Bridge ready! Speak 'PC par call karo'."
                            } else {
                                "PC Companion offline ($res). Start jarvis_pc.py on $selDev."
                            }
                            onSpeak(if (res.contains("ONLINE", true) || res.contains("OK", true)) "$selDev कॉल ब्रिज रेडी है बॉस।" else "पीसी अभी ऑफलाइन है बॉस, पहले लैपटॉप पर पीसी स्क्रिप्ट चलाएं।")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD81B60))
                ) { Text("CALL $selDev", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val cb = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("PC Cmd", "python jarvis_pc.py --voice"))
                    Toast.makeText(ctx, "PC Command Copied!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF102A4A))
            ) { Text("Copy PC Companion Launch Command", fontSize = 11.sp, fontWeight = FontWeight.Bold) }

            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A1426), RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0xFF1F3B61), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Text("STATUS: $statusText", color = Color(0xFF66FFE0), fontSize = 12.sp)
            }
        }
    }
}
