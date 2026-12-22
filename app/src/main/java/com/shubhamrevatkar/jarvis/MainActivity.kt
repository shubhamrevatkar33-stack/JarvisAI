package com.shubhamrevatkar.jarvis

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.shubhamrevatkar.jarvis.ai.JarvisBrain
import com.shubhamrevatkar.jarvis.core.*
import com.shubhamrevatkar.jarvis.service.JarvisAccessibilityService
import com.shubhamrevatkar.jarvis.service.JarvisOverlayService
import com.shubhamrevatkar.jarvis.ui.JarvisHologramCore
import com.shubhamrevatkar.jarvis.ui.CosmicIntroOverlay
import com.shubhamrevatkar.jarvis.ui.JarvisVisionDialog
import com.shubhamrevatkar.jarvis.voice.JarvisVoiceEngine
import kotlinx.coroutines.launch

data class ChatBubble(val isUser: Boolean, val text: String)

class MainActivity : ComponentActivity() {

    private lateinit var brain: JarvisBrain
    private lateinit var executor: JarvisActionExecutor
    private lateinit var voice: JarvisVoiceEngine
    private var speechRecognizer: SpeechRecognizer? = null

    private val orbState = mutableStateOf(JarvisMode.IDLE)
    private val statusLabel = mutableStateOf("SYSTEM ONLINE · TAP CORE")
    private val messages = mutableStateListOf<ChatBubble>()
    private val showSettings = mutableStateOf(false)
    private val showVision = mutableStateOf(false)
    private val showCreator = mutableStateOf(false)
    private val showV15Hub = mutableStateOf(false)
    private val showPro = mutableStateOf(false)
    private val showPrivacy = mutableStateOf(false)
    private val visionStatus = mutableStateOf("")
    private val orbRunning = mutableStateOf(false)
    private val busyModeOn = mutableStateOf(false)
    private val themeName = mutableStateOf("CYAN")
    private val showFace = mutableStateOf(true)
    private val isProUnlocked = mutableStateOf(false)
    private val handsFreeOn = mutableStateOf(false)
    private val personaName = mutableStateOf("JARVIS")
    private val showBootIntro = mutableStateOf(true)

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        brain = JarvisBrain(this)
        executor = JarvisActionExecutor(this)
        voice = JarvisVoiceEngine(this)

        busyModeOn.value = JarvisPrefs.isBusyModeEnabled(this)
        themeName.value = JarvisPrefs.getHudTheme(this)
        showFace.value = JarvisPrefs.isShowAvatarFace(this)
        isProUnlocked.value = JarvisBillingHelper.isPro(this)
        handsFreeOn.value = JarvisPrefs.isHandsFreeEnabled(this)
        personaName.value = JarvisPrefs.getPersona(this)
        lifecycleScope.launch { brain.warmUpBackend() }

        requestRuntimePermissions()

        if (messages.isEmpty()) {
            messages.add(ChatBubble(false, "मैं जाग रहा हूँ, बॉस। WhatsApp (हिंदी नाम → इंग्लिश संपर्क), YouTube, Camera Vision, Creator Hub और PRO सब तैयार है।"))
        }

        showBootIntro.value = true

        if (intent?.getBooleanExtra("request_unlock", false) == true) {
            JarvisScreenHelper.dismissIfPossible(this)
        }
        setContent {
            JarvisV6Screen()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("request_unlock", false)) {
            JarvisScreenHelper.dismissIfPossible(this)
        }
    }

    override fun onResume() {
        super.onResume()
        busyModeOn.value = JarvisPrefs.isBusyModeEnabled(this)
        isProUnlocked.value = JarvisBillingHelper.isPro(this)
        personaName.value = JarvisPrefs.getPersona(this)
        lifecycleScope.launch { brain.warmUpBackend() }
        handsFreeOn.value = JarvisPrefs.isHandsFreeEnabled(this)
        personaName.value = JarvisPrefs.getPersona(this)
        lifecycleScope.launch { brain.warmUpBackend() }
    }

    override fun onDestroy() {
        try { speechRecognizer?.cancel(); speechRecognizer?.destroy() } catch (_: Exception) {}
        voice.stop()
        super.onDestroy()
    }

    private fun requestRuntimePermissions() {
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CAMERA,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.SEND_SMS
        )
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        val needed = perms.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) permLauncher.launch(needed.toTypedArray())
    }

    private fun themeAccent(name: String): Color = when (name.uppercase()) {
        "GOLD" -> Color(0xFFFFB703)
        "EMERALD" -> Color(0xFF00E676)
        "VIOLET" -> Color(0xFFBB86FC)
        "CRIMSON" -> Color(0xFFFF4D6D)
        else -> Color(0xFF00E5FF)
    }

    private fun startListeningOnce() {
        try { voice.stop() } catch (_: Exception) {} // Barge-In: stop speaking instantly when user taps/interrupts!
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestRuntimePermissions()
            return
        }
        try { speechRecognizer?.cancel(); speechRecognizer?.destroy() } catch (_: Exception) {}
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    orbState.value = JarvisMode.LISTENING
                    statusLabel.value = "LISTENING (HINDI / ENGLISH)..."
                }
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    orbState.value = JarvisMode.THINKING
                    statusLabel.value = "PROCESSING..."
                }
                override fun onError(error: Int) {
                    orbState.value = JarvisMode.IDLE
                    statusLabel.value = "ONLINE · TAP CORE"
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim() ?: ""
                    if (spoken.isNotBlank()) sendCommand(spoken)
                    else { orbState.value = JarvisMode.IDLE; statusLabel.value = "ONLINE · TAP CORE" }
                }
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 700L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 600L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 500L)
        }
        speechRecognizer?.startListening(intent)
    }


    private fun speakNow(text: String, onDone: () -> Unit = {}) {
        lifecycleScope.launch {
            voice.speak(
                text = text,
                onStart = {
                    orbState.value = JarvisMode.SPEAKING
                    statusLabel.value = "SPEAKING..."
                },
                onComplete = {
                    orbState.value = if (busyModeOn.value) JarvisMode.BUSY else JarvisMode.IDLE
                    statusLabel.value = if (busyModeOn.value) "BUSY MODE · AUTO-DECLINE ON" else "ONLINE · TAP CORE"
                    onDone()
                }
            )
        }
    }

    private fun sendCommand(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        messages.add(ChatBubble(true, clean))
        orbState.value = JarvisMode.THINKING
        statusLabel.value = "THINKING..."
        lifecycleScope.launch {
            val action = brain.processCommand(clean)
            val reply = executor.execute(action)
            busyModeOn.value = JarvisPrefs.isBusyModeEnabled(this@MainActivity)
            personaName.value = JarvisPrefs.getPersona(this@MainActivity)
            speakNow(reply)
            messages.add(ChatBubble(false, reply))
        }
    }

    private fun toggleOverlayOrb() {
        if (orbRunning.value) {
            stopService(Intent(this, JarvisOverlayService::class.java))
            orbRunning.value = false
            Toast.makeText(this, "Floating Orb band ho gaya", Toast.LENGTH_SHORT).show()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val i = Intent(this, JarvisOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        orbRunning.value = true
        Toast.makeText(this, "Floating Orb ON (Tap-to-Speak)", Toast.LENGTH_SHORT).show()
    }

    @Composable
    private fun JarvisV6Screen() {
        val accent = if (personaName.value == "LISA" && themeName.value == "CYAN") Color(0xFFFF66B2) else themeAccent(themeName.value)
        var draft by remember { mutableStateOf("") }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF02070F), Color(0xFF051324), Color(0xFF02070F))
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (personaName.value == "LISA") "LISA · Instant v15.6" else "JARVIS · Instant v15.6", color = accent, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                            Box(
                                modifier = Modifier
                                    .background(if (isProUnlocked.value) Color(0xFFFFB703).copy(alpha = 0.25f) else accent.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                    .border(1.dp, if (isProUnlocked.value) Color(0xFFFFB703) else accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .clickable { showPro.value = true }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    if (JarvisBillingHelper.isOwner(this@MainActivity)) "OWNER" else if (isProUnlocked.value) "PRO" else "GO PRO",
                                    color = if (isProUnlocked.value) Color(0xFFFFB703) else accent,
                                    fontSize = 10.sp, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text("Developer: Shubham Revatkar · Mark-LVIII Mobile", color = Color(0xFF8FB4D1), fontSize = 10.sp)
                    }
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF0A1D31), RoundedCornerShape(10.dp))
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable { showSettings.value = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Ctrl", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Mark-LVIII Hologram Core + Avatar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                        .clickable { startListeningOnce() },
                    contentAlignment = Alignment.Center
                ) {
                    JarvisHologramCore(
                        mode = orbState.value,
                        themeName = themeName.value,
                        showAvatarFace = showFace.value,
                        persona = personaName.value,
                        modifier = Modifier.size(205.dp),
                        coreSize = 205.dp
                    )
                }

                Text(
                    statusLabel.value,
                    color = accent.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                // Quick Action Strip (scrollable)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    HudChip(if (personaName.value == "LISA") "Mode: LISA (F)" else "Mode: JARVIS (M)", personaName.value == "LISA", if (personaName.value == "LISA") Color(0xFFFF66B2) else accent) {
                        val next = if (personaName.value == "LISA") "JARVIS" else "LISA"
                        JarvisPrefs.setPersona(this@MainActivity, next)
                        personaName.value = next
                        val msg = if (next == "LISA") "Namaste, main Lisa hoon." else "Namaste, main Jarvis hoon."
                        messages.add(ChatBubble(false, msg))
                        speakNow(msg)
                    }
                    HudChip(if (orbRunning.value) "Close Orb" else "Open Orb", orbRunning.value, accent) { toggleOverlayOrb() }
                    HudChip(if (handsFreeOn.value) "Hands-Free: ON" else "Hands-Free", handsFreeOn.value, Color(0xFF00E676)) {
                        val next = !handsFreeOn.value
                        JarvisPrefs.setHandsFreeEnabled(this@MainActivity, next)
                        handsFreeOn.value = next
                        if (orbRunning.value) {
                            startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_TOGGLE_HANDS_FREE))
                        }
                        Toast.makeText(this@MainActivity, if (next) "Silent Hands-Free ON · Say Jarvis" else "Tap-to-Speak Mode ON", Toast.LENGTH_SHORT).show()
                    }
                    HudChip("Vision", false, accent) {
                        if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                            requestRuntimePermissions()
                        } else showVision.value = true
                    }
                    HudChip("Weather", false, accent) { sendCommand("Aaj ka weather batao") }
                    HudChip("Maps", false, accent) { sendCommand("Meri live location dikhao") }
                    HudChip("Script", false, accent) { JarvisPrefs.setAiMode(this@MainActivity, "writer"); Toast.makeText(this@MainActivity, "Script/Text Writer Mode ON", Toast.LENGTH_SHORT).show() }
                    HudChip("Creator Hub", false, accent) { showCreator.value = true }
                    HudChip(if (busyModeOn.value) "Busy: ON" else "Busy", busyModeOn.value, Color(0xFFFFB703)) {
                        val next = !busyModeOn.value
                        JarvisPrefs.setBusyModeEnabled(this@MainActivity, next)
                        busyModeOn.value = next
                    }
                    HudChip(if (showFace.value) "Face: ON" else "Core", showFace.value, accent) {
                        val next = !showFace.value
                        JarvisPrefs.setShowAvatarFace(this@MainActivity, next)
                        showFace.value = next
                    }
                    HudChip("Stop/Barge-In", false, Color(0xFFFF4D6D)) {
                        voice.stop(); orbState.value = JarvisMode.IDLE; statusLabel.value = "STOPPED · READY"
                    }
                    HudChip("Briefing", false, Color(0xFF70C5FF)) { sendCommand("Morning briefing do") }
                    HudChip("Live News", false, accent) { sendCommand("Aaj ki latest news batao") }
                    HudChip("Debate", false, Color(0xFFA855F7)) {
                        val topic = draft.ifBlank { "AI future aur career" }
                        messages.add(ChatBubble(true, "Debate: $topic"))
                        orbState.value = JarvisMode.THINKING
                        lifecycleScope.launch {
                            val (jLine, lLine, vLine) = JarvisV15Hub.runDebate(this@MainActivity, topic)
                            messages.add(ChatBubble(false, "JARVIS: $jLine\nLISA: $lLine\nVerdict: $vLine"))
                            val prev = JarvisPrefs.getPersona(this@MainActivity)
                            JarvisPrefs.setPersona(this@MainActivity, "JARVIS"); personaName.value = "JARVIS"
                            speakNow(jLine) {
                                JarvisPrefs.setPersona(this@MainActivity, "LISA"); personaName.value = "LISA"
                                speakNow(lLine) {
                                    JarvisPrefs.setPersona(this@MainActivity, prev); personaName.value = prev
                                }
                            }
                        }
                    }
                    HudChip("SOS", false, Color(0xFFFF4D6D)) { sendCommand("SOS emergency") }
                    HudChip("V15 Hub", false, Color(0xFF00E676)) { showV15Hub.value = true }
                    HudChip("PRO", isProUnlocked.value, Color(0xFFFFB703)) { showPro.value = true }
                }

                // Quick Live Info Cards (Mausam · Aaj · Persona)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val today = remember { java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(java.util.Date()) }
                    val dayName = remember { java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(java.util.Date()) }
                    InfoMiniCard("Mausam", "Live GPS", accent, Modifier.weight(1f)) { sendCommand("Aaj ka weather batao") }
                    InfoMiniCard("Aaj", "$dayName, $today", Color(0xFF70C5FF), Modifier.weight(1f)) { sendCommand("Time kya hua hai") }
                    InfoMiniCard("Persona", if (personaName.value == "LISA") "LISA (F)" else "JARVIS (M)", if (personaName.value == "LISA") Color(0xFFFF66B2) else Color(0xFF00E676), Modifier.weight(1f)) {
                        val next = if (personaName.value == "LISA") "JARVIS" else "LISA"
                        JarvisPrefs.setPersona(this@MainActivity, next)
                        personaName.value = next
                        val msg = if (next == "LISA") "Namaste, main Lisa hoon." else "Namaste, main Jarvis hoon."
                        messages.add(ChatBubble(false, msg)); speakNow(msg)
                    }
                }

                // Chat log
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF040D18), RoundedCornerShape(14.dp))
                        .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages) { m ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.isUser) Arrangement.End else Arrangement.Start) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 285.dp)
                                    .background(
                                        if (m.isUser) accent.copy(alpha = 0.18f) else Color(0xFF0B1F33),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (m.isUser) accent.copy(alpha = 0.5f) else Color(0xFF1F3C5A),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 11.dp, vertical = 8.dp)
                            ) {
                                Text(m.text, color = Color(0xFFE9F5FF), fontSize = 13.sp, lineHeight = 18.sp)
                            }
                        }
                    }
                }

                // Input Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Bolein ya type karein (e.g. Chirayu bhai ko hi bhejo)...", color = Color(0xFF6B8DA8), fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = accent,
                            unfocusedBorderColor = accent.copy(alpha = 0.35f)
                        )
                    )
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(accent.copy(alpha = 0.2f), CircleShape)
                            .border(1.dp, accent, CircleShape)
                            .clickable {
                                if (draft.isNotBlank()) {
                                    val t = draft
                                    draft = ""
                                    sendCommand(t)
                                } else {
                                    startListeningOnce()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (draft.isNotBlank()) "➤" else "🎙", color = accent, fontSize = 18.sp)
                    }
                }
            }
        }


        if (showBootIntro.value) {
            CosmicIntroOverlay(
                persona = personaName.value,
                onSpeakLine = { line, onDone -> speakNow(line, onDone) },
                onWarmUp = { lifecycleScope.launch { brain.warmUpBackend(); voice.preCacheCommonPhrases() } },
                onFinish = { showBootIntro.value = false }
            )
        }

        if (showV15Hub.value) {
            val ctx15 = LocalContext.current
            var nickInput by remember { mutableStateOf(JarvisV15Hub.getNickname(ctx15)) }
            var styleSel by remember { mutableStateOf(JarvisV15Hub.getStyle(ctx15)) }
            var sosInput by remember { mutableStateOf(JarvisV15Hub.getSosNumber(ctx15)) }
            var goalInput by remember { mutableStateOf(JarvisV15Hub.getGoalTitle(ctx15)) }
            var expenseInput by remember { mutableStateOf("") }
            var scamInput by remember { mutableStateOf("") }
            var hubMsg by remember { mutableStateOf("Expense: ₹${JarvisV15Hub.getMonthlyExpenseTotal(ctx15)} · Water: ${JarvisV15Hub.getWaterCount(ctx15)} · Streak: ${JarvisV15Hub.getGoalStreak(ctx15)}d") }
            Dialog(onDismissRequest = { showV15Hub.value = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF061221), RoundedCornerShape(18.dp))
                        .border(1.2.dp, accent, RoundedCornerShape(18.dp))
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("JARVIS & LISA V15 SUPER HUB", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(hubMsg, color = Color(0xFFB8DAF5), fontSize = 11.sp)
                    Text("Nickname & Style Studio", color = Color(0xFF7FA6C7), fontSize = 11.sp)
                    OutlinedTextField(value = nickInput, onValueChange = { nickInput = it }, label = { Text("Your Nickname", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        JarvisV15Hub.STYLES.forEach { st ->
                            HudChip(st, styleSel == st, accent) { styleSel = st; JarvisV15Hub.setStyle(ctx15, st) }
                        }
                    }
                    OutlinedTextField(value = goalInput, onValueChange = { goalInput = it }, label = { Text("30-Day Goal", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        HudChip("Save Style/Goal", true, accent) {
                            JarvisV15Hub.setNickname(ctx15, nickInput)
                            if (goalInput.isNotBlank()) JarvisV15Hub.setGoal(ctx15, goalInput)
                            hubMsg = "Saved! Nick: ${JarvisV15Hub.getNickname(ctx15)} · Style: $styleSel"
                        }
                        HudChip("Goal Done +1", false, Color(0xFF00E676)) { hubMsg = JarvisV15Hub.checkInGoal(ctx15) }
                        HudChip("+1 Water", false, Color(0xFF70C5FF)) { hubMsg = JarvisV15Hub.logWater(ctx15) }
                        HudChip("Medicine OK", false, Color(0xFFFFB703)) { hubMsg = JarvisV15Hub.setMedicineTaken(ctx15) }
                    }
                    OutlinedTextField(value = expenseInput, onValueChange = { expenseInput = it }, label = { Text("Expense (e.g. 120 chai)", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudChip("Add Expense", false, accent) { hubMsg = JarvisV15Hub.parseAndAddExpense(ctx15, expenseInput); expenseInput = "" }
                        HudChip("Notes", false, Color(0xFFA855F7)) { hubMsg = JarvisV15Hub.getNotesSummary(ctx15) }
                    }
                    OutlinedTextField(value = scamInput, onValueChange = { scamInput = it }, label = { Text("Scam / Link Check", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    HudChip("Check Scam Risk", false, Color(0xFFFF4D6D)) {
                        hubMsg = JarvisV15Hub.quickLocalScamHint(scamInput)
                        lifecycleScope.launch { hubMsg = JarvisV15Hub.checkScam(ctx15, scamInput) }
                    }
                    OutlinedTextField(value = sosInput, onValueChange = { sosInput = it }, label = { Text("Trusted SOS Phone Number", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudChip("Save SOS", false, Color(0xFFFF4D6D)) { JarvisV15Hub.setSosNumber(ctx15, sosInput); hubMsg = "SOS number saved!" }
                        HudChip("AdMob: ${if (JarvisV15Hub.shouldShowAds(ctx15)) "FREE" else "AD-FREE"}", false, Color(0xFFFFB703)) {
                            hubMsg = if (JarvisV15Hub.ADMOB_USING_TEST_IDS) "AdMob Ready (Test IDs). Swap on Play Store upload." else "AdMob Live"
                        }
                    }
                    HudChip("Close V15 Hub", true, accent) { showV15Hub.value = false }
                }
            }
        }

        if (showVision.value) {
            JarvisVisionDialog(
                accent = accent,
                statusText = visionStatus.value,
                onAnalyzeFrame = { b64 ->
                    visionStatus.value = "Dekh raha hoon boss..."
                    lifecycleScope.launch {
                        val res = brain.analyzeVisionFrame(b64, "Is image me user kya kar raha hai? Short friendly Hindi/Hinglish me batao.")
                        visionStatus.value = res
                        messages.add(ChatBubble(false, "Vision: $res"))
                        speakNow(res)
                    }
                },
                onDismiss = { showVision.value = false }
            )
        }

        if (showCreator.value) CreatorHubDialog(accent) { showCreator.value = false }
        if (showPro.value) ProUpgradeDialog(accent) { showPro.value = false }
        if (showSettings.value) SettingsDialog(accent) { showSettings.value = false }
        if (showPrivacy.value) PrivacyDialog(accent) { showPrivacy.value = false }
    }

    @Composable
    private fun InfoMiniCard(title: String, value: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
        Column(
            modifier = modifier
                .background(Color(0xFF081626), RoundedCornerShape(12.dp))
                .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .clickable { onClick() }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, color = Color(0xFF8FB4D1), fontSize = 10.sp, fontWeight = FontWeight.Medium)
            Text(value, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    @Composable
    private fun HudChip(label: String, active: Boolean, color: Color, onClick: () -> Unit) {
        Box(
            modifier = Modifier
                .background(if (active) color.copy(alpha = 0.25f) else Color(0xFF0A1D31), RoundedCornerShape(10.dp))
                .border(1.dp, if (active) color else color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .clickable { onClick() }
                .padding(horizontal = 11.dp, vertical = 7.dp)
        ) {
            Text(label, color = if (active) Color.White else color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }

    @Composable
    private fun CreatorHubDialog(accent: Color, onDismiss: () -> Unit) {
        val ctx = LocalContext.current
        var ytKey by remember { mutableStateOf(JarvisSocialStore.getYouTubeApiKey(ctx)) }
        var ytHandle by remember { mutableStateOf(JarvisSocialStore.getYouTubeChannelHandle(ctx)) }
        var igTok by remember { mutableStateOf(JarvisSocialStore.getInstagramToken(ctx)) }

        Dialog(onDismissRequest = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF06101B), RoundedCornerShape(18.dp))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("CREATOR HUB · IG & YT", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("✕", color = Color(0xFFAEC6DC), fontSize = 18.sp, modifier = Modifier.clickable { onDismiss() })
                }
                Text("Live tracked notifications (zero login required):", color = Color(0xFF9AC2DF), fontSize = 11.sp)
                Text(
                    "Instagram: ${JarvisSocialStore.count(ctx, "Instagram", "follower")} Followers · ${JarvisSocialStore.count(ctx, "Instagram", "comment")} Comments · ${JarvisSocialStore.count(ctx, "Instagram", "like")} Likes · ${JarvisSocialStore.count(ctx, "Instagram", "share")} Shares",
                    color = Color.White, fontSize = 12.sp
                )
                Text(
                    "YouTube: ${JarvisSocialStore.count(ctx, "YouTube", "follower")} Subs · ${JarvisSocialStore.count(ctx, "YouTube", "comment")} Comments · ${JarvisSocialStore.count(ctx, "YouTube", "like")} Likes",
                    color = Color.White, fontSize = 12.sp
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudChip("Open YT Studio", true, Color(0xFFFF4D6D)) {
                        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://studio.youtube.com"))) } catch (_: Exception) {}
                    }
                    HudChip("Open Instagram", true, accent) {
                        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com"))) } catch (_: Exception) {}
                    }
                }
                Text(
                    "Full private analytics & auto-comment reply ke liye official YouTube Data API / Instagram Graph API OAuth tokens zaroori hote hain:",
                    color = Color(0xFF8FB4D1), fontSize = 10.sp
                )
                OutlinedTextField(
                    value = ytKey, onValueChange = { ytKey = it },
                    label = { Text("YouTube Data API Key (live subs/views)", fontSize = 11.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ytHandle, onValueChange = { ytHandle = it },
                    label = { Text("YouTube @handle or Channel ID", fontSize = 11.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = igTok, onValueChange = { igTok = it },
                    label = { Text("Instagram Graph Token (optional)", fontSize = 11.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudChip("Save Tokens", true, accent) {
                        JarvisSocialStore.setYouTubeApiKey(ctx, ytKey)
                        JarvisSocialStore.setYouTubeChannelHandle(ctx, ytHandle)
                        JarvisSocialStore.setInstagramToken(ctx, igTok)
                        Toast.makeText(ctx, "Creator API settings saved", Toast.LENGTH_SHORT).show()
                    }
                    HudChip("Speak Report", false, Color(0xFF00E676)) {
                        val rep = JarvisSocialStore.buildSummary(ctx, null)
                        messages.add(ChatBubble(false, rep))
                        speakNow(rep)
                        onDismiss()
                    }
                }
            }
        }
    }

    @Composable
    private fun ProUpgradeDialog(accent: Color, onDismiss: () -> Unit) {
        val ctx = LocalContext.current
        var ownerCode by remember { mutableStateOf("") }
        Dialog(onDismissRequest = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF06101B), RoundedCornerShape(18.dp))
                    .border(1.dp, Color(0xFFFFB703).copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("JARVIS PRO · PREMIUM", color = Color(0xFFFFB703), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Text("✕", color = Color(0xFFAEC6DC), fontSize = 18.sp, modifier = Modifier.clickable { onDismiss() })
                }
                Text("Play Store Billing ready plans (sandbox preview mode — live payment Play Console SKU ke baad connect hoga):", color = Color(0xFF9AC2DF), fontSize = 11.sp)
                JarvisBillingHelper.plans.forEach { plan ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0A1D31), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFFFFB703).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(plan.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(plan.badge, color = Color(0xFFFFB703), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(plan.priceDisplay, color = accent, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        plan.perks.forEach { perk -> Text("• $perk", color = Color(0xFFD5EAF9), fontSize = 11.sp) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFFFB703).copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFFFFB703), RoundedCornerShape(8.dp))
                                .clickable {
                                    JarvisBillingHelper.activatePreviewPro(ctx, plan.id)
                                    isProUnlocked.value = true
                                    Toast.makeText(ctx, "PRO Preview Activated!", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Activate Preview", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                OutlinedTextField(
                    value = ownerCode, onValueChange = { ownerCode = it },
                    label = { Text("Creator / Owner Passcode (Free Lifetime)", fontSize = 10.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                HudChip("Unlock Owner Free Lifetime", JarvisBillingHelper.isOwner(ctx), Color(0xFF00E676)) {
                    if (ownerCode.isNotBlank()) {
                        lifecycleScope.launch {
                            val (ok, msg) = JarvisBillingHelper.verifyOwnerPasscode(ctx, ownerCode)
                            isProUnlocked.value = JarvisBillingHelper.isPro(ctx)
                            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                            if (ok) onDismiss()
                        }
                    }
                }
                if (isProUnlocked.value) {
                    Text(
                        "Switch back to Free tier",
                        color = Color(0xFF8FB4D1), fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally).clickable {
                            JarvisBillingHelper.restoreFree(ctx)
                            isProUnlocked.value = false
                            onDismiss()
                        }
                    )
                }
            }
        }
    }

    @Composable
    private fun SettingsDialog(accent: Color, onDismiss: () -> Unit) {
        val ctx = LocalContext.current
        var busyMsg by remember { mutableStateOf(JarvisPrefs.getBusyMessage(ctx)) }
        var aiMode by remember { mutableStateOf(JarvisPrefs.getAiMode(ctx)) }
        var pcUrl by remember { mutableStateOf(JarvisPcBridge.getUrl(ctx)) }
        var pcToken by remember { mutableStateOf(JarvisPcBridge.getToken(ctx)) }

        Dialog(onDismissRequest = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF06101B), RoundedCornerShape(18.dp))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("JARVIS CONTROL PANEL", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("✕", color = Color(0xFFAEC6DC), fontSize = 18.sp, modifier = Modifier.clickable { onDismiss() })
                }
                Text("Assistant Persona (Voice & Name)", color = Color(0xFF9AC2DF), fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    HudChip("JARVIS (Male)", personaName.value == "JARVIS", Color(0xFF00E5FF)) {
                        JarvisPrefs.setPersona(ctx, "JARVIS"); personaName.value = "JARVIS"
                    }
                    HudChip("LISA (Female)", personaName.value == "LISA", Color(0xFFFF66B2)) {
                        JarvisPrefs.setPersona(ctx, "LISA"); personaName.value = "LISA"
                    }
                }
                Text("AI Mode", color = Color(0xFF9AC2DF), fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("agent", "writer", "coder", "chat").forEach { m ->
                        HudChip(m.uppercase(), aiMode == m, accent) {
                            aiMode = m
                            JarvisPrefs.setAiMode(ctx, m)
                        }
                    }
                }
                Text("HUD Appearance Color", color = Color(0xFF9AC2DF), fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("CYAN", "GOLD", "EMERALD", "VIOLET", "CRIMSON").forEach { t ->
                        HudChip(t, themeName.value == t, themeAccent(t)) {
                            themeName.value = t
                            JarvisPrefs.setHudTheme(ctx, t)
                        }
                    }
                }
                OutlinedTextField(
                    value = busyMsg, onValueChange = { busyMsg = it },
                    label = { Text("Busy Auto-Reply SMS", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                HudChip("Save Busy Message", true, accent) {
                    JarvisPrefs.setBusyMessage(ctx, busyMsg)
                    Toast.makeText(ctx, "Saved!", Toast.LENGTH_SHORT).show()
                }
                HudChip(
                    if (JarvisAccessibilityService.isEnabled()) "Accessibility: ON ✓" else "Enable Accessibility Service",
                    JarvisAccessibilityService.isEnabled(), Color(0xFF00E676)
                ) {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                HudChip("Neural Schema (${JarvisNeuralSchema.totalNodes(ctx)} nodes)", false, Color(0xFFA855F7)) {
                    val rep = JarvisNeuralSchema.summary(ctx)
                    messages.add(ChatBubble(false, rep))
                    speakNow(rep)
                    onDismiss()
                }
                HudChip("Enable Email & Notification Reader", false, accent) {
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
                Text("Connect PC / Laptop / Computer (3 Easy Ways)", color = Color(0xFF9AC2DF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                var selDev by remember { mutableStateOf(JarvisPcBridge.getActiveDevice(ctx)) }
                var quickPair by remember { mutableStateOf("") }
                var pcStatus by remember { mutableStateOf("Status: Tap Test Ping to check") }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    JarvisPcBridge.DEVICES.forEach { dev ->
                        HudChip(dev, selDev == dev, accent) {
                            selDev = dev
                            JarvisPcBridge.setActiveDevice(ctx, dev)
                            pcUrl = JarvisPcBridge.getUrl(ctx, dev)
                            pcToken = JarvisPcBridge.getToken(ctx, dev)
                            pcStatus = "$dev selected"
                        }
                    }
                }
                OutlinedTextField(
                    value = pcUrl, onValueChange = { pcUrl = it },
                    label = { Text("1) Wi-Fi URL (192.168.1.10:8765)", fontSize = 10.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pcToken, onValueChange = { pcToken = it },
                    label = { Text("Secret Token", fontSize = 10.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = quickPair, onValueChange = { quickPair = it },
                    label = { Text("2) Quick Pair Code (IP:8765:TOKEN)", fontSize = 10.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    HudChip("Save $selDev", true, accent) {
                        JarvisPcBridge.saveDeviceConfig(ctx, selDev, pcUrl, pcToken)
                        pcStatus = "$selDev saved!"
                        Toast.makeText(ctx, "$selDev saved!", Toast.LENGTH_SHORT).show()
                    }
                    HudChip("Quick Pair", false, Color(0xFF00E676)) {
                        if (JarvisPcBridge.parseAndSaveQuickPair(ctx, selDev, quickPair)) {
                            pcUrl = JarvisPcBridge.getUrl(ctx, selDev)
                            pcToken = JarvisPcBridge.getToken(ctx, selDev)
                            pcStatus = "$selDev paired!"
                            Toast.makeText(ctx, "$selDev Quick Paired!", Toast.LENGTH_SHORT).show()
                        } else Toast.makeText(ctx, "Format: IP:8765:TOKEN", Toast.LENGTH_SHORT).show()
                    }
                    HudChip("Test Ping", false, Color(0xFF70C5FF)) {
                        pcStatus = "Checking $selDev..."
                        lifecycleScope.launch { pcStatus = JarvisPcBridge.testConnection(ctx, selDev) }
                    }
                    HudChip("3) Copy PC Cmd", false, Color(0xFFFFB703)) {
                        val cb = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cb.setPrimaryClip(android.content.ClipData.newPlainText("PC Setup", "python jarvis_pc.py --voice"))
                        Toast.makeText(ctx, "Command copied! Run on PC/Laptop.", Toast.LENGTH_SHORT).show()
                    }
                }
                Text(pcStatus, color = Color(0xFF8FB8D8), fontSize = 10.sp)
                HudChip("Replay Cosmic Boot Intro", false, Color(0xFF70C5FF)) {
                    showSettings.value = false
                    showBootIntro.value = true
                }
                HudChip("Privacy Policy & Terms (Play Store)", false, Color(0xFF8FB4D1)) {
                    showSettings.value = false
                    showPrivacy.value = true
                }
            }
        }
    }

    @Composable
    private fun PrivacyDialog(accent: Color, onDismiss: () -> Unit) {
        Dialog(onDismissRequest = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF06101B), RoundedCornerShape(18.dp))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Privacy Policy & Disclosures", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Developer: Shubham Revatkar\n\n" +
                    "• Microphone: Sirf user ke tap karne par voice command सुनने के लिए.\n" +
                    "• Contacts: Sirf Hindi/English naam se WhatsApp recipient number match karne ke liye.\n" +
                    "• Camera: Sirf user ke 'Vision' button dabane par optical analysis ke liye.\n" +
                    "• Accessibility & Notifications: User-requested WhatsApp/YouTube automation aur notification summary ke liye.\n" +
                    "• Play Store publishing se pehle is policy ka public web URL Play Console me upload karein.",
                    color = Color(0xFFD5EAF9), fontSize = 12.sp, lineHeight = 17.sp
                )
                HudChip("Close", true, accent, onDismiss)
            }
        }
    }
}
