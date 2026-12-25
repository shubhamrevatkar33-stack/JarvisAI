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
import com.shubhamrevatkar.jarvis.ui.LisaLivingCoreScreen
import com.shubhamrevatkar.jarvis.ui.JarvisMark85Screen
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.shubhamrevatkar.jarvis.voice.JarvisDirectLiveManager
import com.shubhamrevatkar.jarvis.voice.JarvisVoiceEngine
import kotlinx.coroutines.launch

data class ChatBubble(val isUser: Boolean, val text: String)

class MainActivity : ComponentActivity() {

    private lateinit var brain: JarvisBrain
    private lateinit var executor: JarvisActionExecutor
    private lateinit var voice: JarvisVoiceEngine
    private lateinit var directLive: JarvisDirectLiveManager
    private val directLiveStatus = mutableStateOf("Offline")
    private var speechRecognizer: SpeechRecognizer? = null

    private val orbState = mutableStateOf(JarvisMode.IDLE)
    private val statusLabel = mutableStateOf("SYSTEM ONLINE · TAP CORE")
    private val messages = mutableStateListOf<ChatBubble>()
    private val showSettings = mutableStateOf(false)
    private val showVision = mutableStateOf(false)
    private val showCreator = mutableStateOf(false)
    private val showV15Hub = mutableStateOf(false)
    private val showV17Hub = mutableStateOf(false)
    private val showPhotoStudio = mutableStateOf(false)
    private val showMapGlobe = mutableStateOf(false)
    private val mapInitialTab = mutableStateOf(0)
    private val mapInitialQuery = mutableStateOf("")
    private val showApkTerminal = mutableStateOf(false)
    private val showTrading = mutableStateOf(false)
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
    private val showVoiceGuardian = mutableStateOf(false)
    private val showSiteBuilder = mutableStateOf(false)
    private val showWhiteboard = mutableStateOf(false)
    private val showHologram = mutableStateOf(false)
    private val hologramModel = mutableStateOf("SUIT")
    private val showBirthdayCake = mutableStateOf(false)
    private val showPcDeck = mutableStateOf(false)
    private val showGamesDialog = mutableStateOf(false)
    private val gamesInitialTab = mutableStateOf(0)
    private val liveAmp = mutableFloatStateOf(0f)
    private val liveMood = mutableStateOf("CALM")
    private val liveCodeOverlay = mutableStateOf("")
    private val weatherCard = mutableStateOf("28°C")
    private val voiceEngineLabel = mutableStateOf("Neural Voice")
    private val useClassicHud = mutableStateOf(false)
    private val liveGpsLabel = mutableStateOf("Locating GPS...")

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        brain = JarvisBrain(this)
        executor = JarvisActionExecutor(this)
        voice = JarvisVoiceEngine(this)
        directLive = JarvisDirectLiveManager(
            context = this,
            onStatus = { st -> runOnUiThread { directLiveStatus.value = st } },
            onAmplitude = { amp -> runOnUiThread { liveAmp.value = amp } }
        )

        busyModeOn.value = JarvisPrefs.isBusyModeEnabled(this)
        themeName.value = JarvisPrefs.getHudTheme(this)
        showFace.value = JarvisPrefs.isShowAvatarFace(this)
        isProUnlocked.value = JarvisBillingHelper.isPro(this)
        handsFreeOn.value = JarvisPrefs.isHandsFreeEnabled(this)
        orbRunning.value = JarvisOverlayService.isRunning
        personaName.value = JarvisPrefs.getPersona(this)
        lifecycleScope.launch { brain.warmUpBackend() }

        requestRuntimePermissions()

        if (messages.isEmpty()) {
            val greet = timeOfDayGreeting()
            messages.add(ChatBubble(false, "$greet — मैं तैयार हूँ। सभी V24.0 FINAL फीचर्स, 500+ पार्टिकल 3D सूट, इंडिया-ज़ूम अर्थ ग्लोब और गैलेक्सी कोर सक्रिय हैं।"))
        }
        // Auto-open digital cake if today matches JARVIS or LISA birthday
        if (com.shubhamrevatkar.jarvis.ui.JarvisBirthdayStore.isTodayBirthday(this, personaName.value)) {
            showBirthdayCake.value = true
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
        handleOverlayToolIntent(intent)
        if (intent.getBooleanExtra("request_unlock", false)) {
            JarvisScreenHelper.dismissIfPossible(this)
        }
    }

    override fun onResume() {
        super.onResume()
        busyModeOn.value = JarvisPrefs.isBusyModeEnabled(this)
        isProUnlocked.value = JarvisBillingHelper.isPro(this)
        handsFreeOn.value = JarvisPrefs.isHandsFreeEnabled(this)
        orbRunning.value = JarvisOverlayService.isRunning
        personaName.value = JarvisPrefs.getPersona(this)
        lifecycleScope.launch { brain.warmUpBackend() }
        checkAutoMorningGreeting()
        lifecycleScope.launch {
            runCatching {
                val loc = JarvisLocationHelper.getLastLocation(this@MainActivity)
                if (loc != null) {
                    liveGpsLabel.value = JarvisLocationHelper.reverseGeocode(this@MainActivity, loc.latitude, loc.longitude)
                } else {
                    liveGpsLabel.value = "GPS OFF"
                }
            }
            runCatching {
                val rep = JarvisWeatherHelper.getLiveGpsWeather(this@MainActivity)
                val temp = Regex("""(-?\d+(\.\d+)?°C)""").find(rep)?.value
                if (temp != null) weatherCard.value = temp
            }
        }
        handleOverlayToolIntent(intent)
    }

    private fun timeOfDayGreeting(): String {
        val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val nick = JarvisV15Hub.getNickname(this).ifBlank { "Shubham" }
        return when {
            h in 5..11 -> "Good Morning, $nick"
            h in 12..16 -> "Good Afternoon, $nick"
            h in 17..20 -> "Good Evening, $nick"
            else -> "Good Night, $nick"
        }
    }

    private fun checkAutoMorningGreeting() {
        val cal = java.util.Calendar.getInstance()
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val dayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
        val prefs = getSharedPreferences("jarvis_morning_v16", Context.MODE_PRIVATE)
        val lastDay = prefs.getString("last_greet_day", "")
        if (hour in 5..11 && lastDay != dayKey) {
            prefs.edit().putString("last_greet_day", dayKey).apply()
            val d = JarvisV16Agent.readDiagnostics(this)
            val greet = if (personaName.value == "LISA") {
                "Good morning Boss! Battery ${d.batteryPct}% hai aur system bilkul ready hai. Aaj ka din bahut accha jaaye!"
            } else {
                "Good morning, sir. Battery is at ${d.batteryPct} percent and all systems are operational. At your service."
            }
            messages.add(ChatBubble(false, greet))
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ speakNow(greet) }, 2200L)
        }
    }

    override fun onDestroy() {
        runCatching { directLive.stop(silent = true) }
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
        if (Build.VERSION.SDK_INT >= 33) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
            perms.add(Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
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
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L)
        }
        speechRecognizer?.startListening(intent)
    }


    private fun speakNow(text: String, onDone: () -> Unit = {}) {
        val safeText = if (JarvisPrefs.isLisa(this)) JarvisBrain.enforceFemaleHindiGlobal(text) else text
        liveMood.value = JarvisV16Agent.detectEmotion(safeText)
        lifecycleScope.launch {
            voice.speak(
                text = safeText,
                onStart = {
                    orbState.value = JarvisMode.SPEAKING
                    statusLabel.value = "SPEAKING..."
                },
                onAmplitude = { amp -> liveAmp.value = amp },
                onComplete = {
                    liveAmp.value = 0f
                    voiceEngineLabel.value = voice.lastVoiceEngine
                    orbState.value = if (busyModeOn.value) JarvisMode.BUSY else JarvisMode.IDLE
                    statusLabel.value = if (busyModeOn.value) "BUSY MODE · AUTO-DECLINE ON" else "ONLINE · READY"
                    onDone()
                }
            )
        }
    }

    private fun speakFastNow(text: String) {
        val safeText = if (JarvisPrefs.isLisa(this)) JarvisBrain.enforceFemaleHindiGlobal(text) else text
        liveMood.value = JarvisV16Agent.detectEmotion(safeText)
        voice.speakFast(
            text = safeText,
            onStart = {
                orbState.value = JarvisMode.SPEAKING
                statusLabel.value = "SPEAKING..."
            },
            onAmplitude = { amp -> liveAmp.value = amp },
            onComplete = {
                liveAmp.value = 0f
                voiceEngineLabel.value = voice.lastVoiceEngine
                orbState.value = if (busyModeOn.value) JarvisMode.BUSY else JarvisMode.IDLE
                statusLabel.value = if (busyModeOn.value) "BUSY MODE · AUTO-DECLINE ON" else "ONLINE · READY"
            }
        )
    }

    private fun fetchCategorizedNews(category: String, query: String = "") {
        lifecycleScope.launch {
            val report = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val base = JarvisPrefs.getCustomVoiceServerUrl(this@MainActivity).substringBeforeLast("/speak").trimEnd('/')
                    val qParam = if (query.isNotBlank()) "&q=${Uri.encode(query)}" else ""
                    val cl = okhttp3.OkHttpClient.Builder().connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS).readTimeout(10, java.util.concurrent.TimeUnit.SECONDS).build()
                    val rq = okhttp3.Request.Builder().url("$base/news?lang=hi&category=$category&limit=5$qParam").get().build()
                    cl.newCall(rq).execute().use { resp ->
                        if (!resp.isSuccessful) "लाइव न्यूज़ सर्वर अभी व्यस्त है बॉस।"
                        else org.json.JSONObject(resp.body?.string() ?: "{}").optString("summary", "अभी ताज़ा न्यूज़ नहीं मिली बॉस।")
                    }
                } catch (_: Exception) { "लाइव न्यूज़ के लिए इंटरनेट चेक करें बॉस।" }
            }
            messages.add(ChatBubble(false, report)); speakNow(report)
        }
    }

    private fun startWebsiteBuild(prompt: String, theme: String = "dark-neon", shareToContact: String = "") {
        val startMsg = if (personaName.value == "LISA") {
            "Bilkul Boss! Website background me ban rahi hai, jaise hi taiyaar hogi Chrome me khol dungi. Tab tak baat karte hain!"
        } else {
            "Certainly, sir. Building the website in the background now; I shall open it in Chrome upon completion."
        }
        messages.add(ChatBubble(false, startMsg))
        speakNow(startMsg)
        liveCodeOverlay.value = "<!-- Initializing JARVIS/LISA Agentic Builder... -->\n"
        liveMood.value = "THINKING"
        lifecycleScope.launch {
            val res = JarvisV16Agent.buildAndOpenWebsite(
                context = this@MainActivity,
                prompt = prompt,
                theme = theme,
                onCodeUpdate = { chunk -> liveCodeOverlay.value = chunk }
            )
            res.onSuccess { (summary, _) ->
                liveCodeOverlay.value = ""
                liveMood.value = "EXCITED"
                val siteUrl = JarvisV16Agent.getSavedSiteUrl(this@MainActivity)
                if (shareToContact.isNotBlank() && siteUrl.isNotBlank()) {
                    val waStatus = JarvisV16Agent.shareWebsiteOnWhatsApp(
                        this@MainActivity, shareToContact, siteUrl, JarvisV16Agent.getSavedSiteTitle(this@MainActivity)
                    )
                    val fullMsg = "$summary क्रोम में खोल दी है और $waStatus"
                    messages.add(ChatBubble(false, fullMsg))
                    speakNow(fullMsg)
                } else {
                    messages.add(ChatBubble(false, "$summary (Chrome में खोल दी! किसी को भेजना हो तो नाम बताइए।)"))
                    speakNow("$summary क्रोम में खोल दी है बॉस! किसी को व्हाट्सएप पर भेजना हो तो उसका नाम बताइए।")
                }
            }.onFailure { err ->
                liveCodeOverlay.value = ""
                liveMood.value = "ALERT"
                val failMsg = "Website abhi generate nahi ho payi: ${err.message}"
                messages.add(ChatBubble(false, failMsg))
                speakNow(err.message ?: "Website abhi generate nahi ho payi, ek baar aur try karo Boss.")
            }
        }
    }

    private fun handleOverlayToolIntent(intent: Intent?) {
        val tool = intent?.getStringExtra("EXTRA_OPEN_TOOL") ?: return
        intent.removeExtra("EXTRA_OPEN_TOOL")
        when (tool) {
            "MAP" -> { mapInitialTab.value = 0; showMapGlobe.value = true }
            "GLOBE" -> { mapInitialTab.value = 1; showMapGlobe.value = true }
            "TRADING" -> showTrading.value = true
            "APK" -> showApkTerminal.value = true
            "HUB" -> showV17Hub.value = true
            "WHITEBOARD" -> showWhiteboard.value = true
            "HOLOGRAM" -> showHologram.value = true
            "CAKE" -> showBirthdayCake.value = true
            "PC_DECK" -> showPcDeck.value = true
        }
    }

    private fun sendCommand(text: String) {
        val _lc = text.lowercase()
        // V24.3 CRITICAL SECURITY: Check Away Mode FIRST before ANY command or FastRouter!
        if (listOf("main wapas aa gaya", "wapas aa gaya", "shield off", "protection off", "away mode off", "मैं वापस आ गया", "शील्ड ऑफ", "प्रोटेक्शन बंद").any { _lc.contains(it) }) {
            val msg = com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.setAwayGuard(this, false) { speakNow(it) }
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        if (com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.isAwayGuardOn(this)) {
            val warn = com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.handleUnauthorizedCommand(this)
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, warn)); speakNow(warn); return
        }
        // V26.0 ULTIMATE: Voice launch for 2-Player Games Arcade (YOU vs JARVIS/LISA)
        if (listOf("game khelo", "games khelo", "play game", "game hub", "arcade", "chess khelo", "play chess", "शतरंज", "tic tac toe", "connect 4", "rock paper", "mind duel", "गेम खेलो").any { _lc.contains(it) }) {
            val tab = when {
                _lc.contains("tic tac") -> 1
                _lc.contains("connect") -> 2
                _lc.contains("rock") || _lc.contains("paper") -> 3
                _lc.contains("mind") || _lc.contains("guess") || _lc.contains("duel") -> 4
                else -> 0
            }
            gamesInitialTab.value = tab
            showGamesDialog.value = true
            val gReply = if (JarvisPrefs.isLisa(this)) "Chalo boss, game khelein! Ready hoon tumhe harane ke liye!" else "Arcade online, boss. Choose your move."
            messages.add(ChatBubble(true, text))
            messages.add(ChatBubble(false, gReply))
            speakFastNow(gReply)
            return
        }
        // V26.0 ULTIMATE: 0-API Offline Brain (Math, Timers, Conversions, Nicknames, Modes, Jokes)
        com.shubhamrevatkar.jarvis.core.JarvisOfflineBrain.tryHandleOffline(this, text)?.let { offReply ->
            messages.add(ChatBubble(true, text))
            messages.add(ChatBubble(false, offReply))
            speakFastNow(offReply)
            return
        }
        // V24.3 ROCKET: Instant local command router (< 50ms) when Away Mode is OFF
        JarvisFastRouter.tryInstantCommand(this, text)?.let { fastReply ->
            messages.add(ChatBubble(true, text))
            messages.add(ChatBubble(false, fastReply))
            speakFastNow(fastReply)
            return
        }
        // V22.0 Whiteboard + selective bulk mark-done
        if (_lc.contains("whiteboard") || _lc.contains("व्हाइटबोर्ड") || _lc.contains("chhodkar") || _lc.contains("छोड़कर")) {
            if (_lc.contains("chhodkar") || _lc.contains("छोड़कर") || _lc.contains("baaki sab done")) {
                val keep = _lc.substringBefore("ko chhodkar").substringBefore("को छोड़कर").trim().substringAfterLast(" ")
                val count = com.shubhamrevatkar.jarvis.ui.JarvisWhiteboardStore.markAllDoneExcept(this, keep)
                val rep = if (keep.isNotBlank()) "$keep को छोड़कर बाकी $count टास्क डन कर दिए बॉस।" else "$count टास्क डन कर दिए बॉस।"
                messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, rep)); speakFastNow(rep); showWhiteboard.value = true; return
            }
            showWhiteboard.value = true
            val rep = "व्हाइटबोर्ड खोल दिया बॉस।"
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, rep)); speakFastNow(rep); return
        }
        // V22.0 3D Hologram Studio
        if (_lc.contains("hologram") || _lc.contains("होलोग्राम") || _lc.contains("armor suit") || _lc.contains("आर्मर सूट") || _lc.contains("blueprint")) {
            hologramModel.value = when {
                _lc.contains("helmet") || _lc.contains("हेलमेट") -> "HELMET"
                _lc.contains("reactor") || _lc.contains("core") || _lc.contains("कोर") -> "REACTOR"
                _lc.contains("shield") || _lc.contains("शील्ड") -> "SHIELD"
                else -> "SUIT"
            }
            showHologram.value = true
            val rep = "3D होलोग्राम स्टूडियो खोल दिया बॉस।"
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, rep)); speakFastNow(rep); return
        }
        // V22.0 Birthday Digital Cake
        if (_lc.contains("birthday") || _lc.contains("बर्थडे") || _lc.contains("cake") || _lc.contains("केक") || _lc.contains("जन्मदिन")) {
            showBirthdayCake.value = true
            val rep = "बर्थडे केक तैयार है बॉस, चलिए मिलकर काटते हैं!"
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, rep)); speakFastNow(rep); return
        }
        // V22.0 Dedicated PC / Laptop / Computer Deck
        if (_lc.contains("pc connect") || _lc.contains("laptop connect") || _lc.contains("pc deck") || _lc.contains("पीसी कनेक्ट") || _lc.contains("लैपटॉप")) {
            showPcDeck.value = true
            val rep = "पीसी और लैपटॉप डेक खोल दिया बॉस।"
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, rep)); speakFastNow(rep); return
        }
        // V22.0 Opt-In Smart Care Vision check-in
        if (_lc.contains("care vision") || _lc.contains("kya pehna") || _lc.contains("क्या पहना") || _lc.contains("kaisa lag raha") || _lc.contains("कैसा लग रहा")) {
            showVision.value = true
            val rep = "केयर विज़न खोल रहा हूँ बॉस, कैमरा टैप करके दिखाओ।"
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, rep)); speakFastNow(rep); return
        }
        // V20.0 Away Mode / Protection Shield (Disarm / Intruder Block / Arm)
        if (listOf("main wapas aa gaya", "wapas aa gaya", "shield off", "protection off", "away mode off", "मैं वापस आ गया", "शील्ड ऑफ", "प्रोटेक्शन बंद").any { _lc.contains(it) }) {
            val msg = com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.setAwayGuard(this, false) { speakNow(it) }
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        if (com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.isAwayGuardOn(this)) {
            val warn = com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.handleUnauthorizedCommand(this)
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, warn)); speakNow(warn); return
        }
        if (listOf("main bahar ja raha", "bahar ja raha", "mobile ka dhyan", "phone ka dhyan", "protection shield on", "away mode on", "मैं बाहर जा रहा", "मोबाइल का ध्यान", "प्रोटेक्शन शील्ड ऑन").any { _lc.contains(it) }) {
            com.shubhamrevatkar.jarvis.core.JarvisPrefs.setHandsFreeEnabled(this, true)
            runCatching {
                val svc = Intent(this, JarvisOverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)
            }
            val msg = com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.setAwayGuard(this, true) { speakNow(it) }
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        // V20.0 Exact Live GPS Weather
        if (_lc.contains("weather") || _lc.contains("mausam") || _lc.contains("मौसम") || _lc.contains("बारिश")) {
            messages.add(ChatBubble(true, text))
            lifecycleScope.launch {
                val report = com.shubhamrevatkar.jarvis.core.JarvisWeatherHelper.getLiveGpsWeather(this@MainActivity)
                messages.add(ChatBubble(false, report)); speakNow(report)
            }
            return
        }
        // V22.0 Categorized Live & Recent News (top / gold / delhi / market / sports / tech)
        if (listOf("news", "khabar", "न्यूज़", "खबर", "समाचार", "gold", "silver", "सोना", "चांदी").any { _lc.contains(it) }) {
            messages.add(ChatBubble(true, text))
            val cat = when {
                _lc.contains("gold") || _lc.contains("silver") || _lc.contains("सोना") || _lc.contains("चांदी") -> "gold"
                _lc.contains("world") || _lc.contains("international") || _lc.contains("दुनिया") || _lc.contains("विश्व") -> "world"
                _lc.contains("india") || _lc.contains("भारत") -> "india"
                _lc.contains("market") || _lc.contains("share") || _lc.contains("मार्केट") || _lc.contains("शेयर") -> "market"
                _lc.contains("sport") || _lc.contains("cricket") || _lc.contains("क्रिकेट") -> "sports"
                _lc.contains("tech") || _lc.contains("ai") || _lc.contains("टेक") -> "tech"
                else -> "top"
            }
            fetchCategorizedNews(cat)
            return
        }
        if (_lc.contains("touch guard") || _lc.contains("टच गार्ड") || _lc.contains("touchguard")) {
            val en = !(_lc.contains("off") || _lc.contains("band") || _lc.contains("stop"))
            val msg = com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.toggleTouchGuard(this, en) { speakNow(it) }
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        if (_lc.contains("amazon") || _lc.contains("flipkart") || _lc.contains("meesho") || _lc.contains("अमेज़न") || _lc.contains("फ्लिपकार्ट") || _lc.contains("मीशो")) {
            val msg = com.shubhamrevatkar.jarvis.core.JarvisQuickActions.openShoppingSearch(this, text)
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        if (_lc.contains("route") || _lc.contains("rasta") || _lc.contains("directions") || _lc.contains("map") || _lc.contains("रास्ता") || _lc.contains("मैप")) {
            mapInitialQuery.value = com.shubhamrevatkar.jarvis.core.JarvisQuickActions.parseRouteDestination(text)
            mapInitialTab.value = 0; showMapGlobe.value = true
            val msg = "In-app route map open kar diya Boss!"
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        if (_lc.contains("globe") || _lc.contains("3d earth") || _lc.contains("earth") || _lc.contains("kitne km") || _lc.contains("distance") || _lc.contains("ग्लोब") || _lc.contains("दूरी") || _lc.contains("पृथ्वी")) {
            mapInitialQuery.value = com.shubhamrevatkar.jarvis.core.JarvisQuickActions.parseRouteDestination(text)
            mapInitialTab.value = 1; showMapGlobe.value = true
            val msg = "3D Earth Globe open kar diya Boss!"
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        if (_lc.contains("apk") || _lc.contains("terminal") || _lc.contains("app bana") || _lc.contains("एपीके") || _lc.contains("ऐप बना") || _lc.contains("टर्मिनल")) {
            showApkTerminal.value = true
            val msg = "APK Live Terminal open ho gaya Boss!"
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        if (_lc.contains("trade") || _lc.contains("trading") || _lc.contains("nifty") || _lc.contains("banknifty") || _lc.contains("chart") || _lc.contains("ट्रेडिंग") || _lc.contains("निफ्टी") || _lc.contains("चार्ट") || _lc.contains("ट्रेड")) {
            showTrading.value = true
            val msg = "AI Trading Analyzer open kar diya Boss!"
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        if (_lc.contains("v17") || _lc.contains("security guardian") || _lc.contains("सिक्योरिटी") || _lc.contains("ऑटो रिप्लाई") || _lc.contains("auto reply")) {
            showV17Hub.value = true
            val msg = "V17 Ultimate Hub open ho gaya Boss!"
            messages.add(ChatBubble(true, text)); messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        val clean = text.trim()
        if (clean.isEmpty()) return
        messages.add(ChatBubble(true, clean))
        val lCmd = clean.lowercase()
        // V21.0 Send latest Gallery photo on WhatsApp to ANY named contact
        if ((lCmd.contains("gallery") || lCmd.contains("गैलरी")) && (lCmd.contains("photo") || lCmd.contains("फोटो") || lCmd.contains("bhej") || lCmd.contains("भेज"))) {
            val who = JarvisV16Agent.extractRecipientName(clean)
            val msg = JarvisV16Agent.shareLatestGalleryPhotoOnWhatsApp(this, who)
            messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        // V21.0 Send last built website link on WhatsApp to ANY named contact
        if ((lCmd.contains("website") || lCmd.contains("वेबसाइट") || lCmd.contains("link") || lCmd.contains("लिंक")) && (lCmd.contains("bhej") || lCmd.contains("send") || lCmd.contains("भेज")) && !lCmd.contains("bana") && !lCmd.contains("बना")) {
            val who = JarvisV16Agent.extractRecipientName(clean)
            val msg = JarvisV16Agent.shareWebsiteOnWhatsApp(this, who, "", "")
            messages.add(ChatBubble(false, msg)); speakNow(msg); return
        }
        if (listOf("website bana", "create website", "site bana", "web page bana", "वेबसाइट बना", "ग्रीटिंग वेबसाइट").any { lCmd.contains(it) }) {
            val th = if (lCmd.contains("light") || lCmd.contains("white")) "light-minimal" else "dark-neon"
            val who = JarvisV16Agent.extractRecipientName(clean)
            startWebsiteBuild(clean, th, who)
            return
        }
        if (listOf("wake up pc", "pc on karo", "computer on karo", "pc chalu", "कंप्यूटर ऑन", "पीसी ऑन").any { lCmd.contains(it) }) {
            val mac = JarvisV16Agent.getLastMac(this)
            if (mac.isBlank()) {
                val msg = "Pehle Smart Control -> Voice Guardian/PC Wake me apna PC MAC address save kar dein Boss."
                messages.add(ChatBubble(false, msg)); speakNow(msg)
            } else {
                lifecycleScope.launch {
                    val ok = JarvisV16Agent.sendWakeOnLan(mac)
                    val msg = if (ok) "Wake-on-LAN signal bhej diya Boss, aapka PC on ho raha hai." else "MAC address format sahi nahi hai Boss (e.g. AA:BB:CC:DD:EE:FF)."
                    messages.add(ChatBubble(false, msg)); speakNow(msg)
                }
            }
            return
        }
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
            if (!useClassicHud.value) {
                com.shubhamrevatkar.jarvis.ui.JarvisCleanFrontHud(
                    persona = personaName.value,
                    statusText = statusLabel.value,
                    lastReply = messages.lastOrNull { !it.isUser }?.text ?: "",
                    isListening = orbState.value == JarvisMode.LISTENING,
                    isSpeaking = orbState.value == JarvisMode.SPEAKING,
                    isThinking = orbState.value == JarvisMode.THINKING,
                    amplitude = liveAmp.value,
                    onOpenSettings = { showSettings.value = true },
                    onOpenAllOptions = { showV17Hub.value = true },
                    onSwitchPersona = {
                        val next = if (personaName.value == "LISA") "JARVIS" else "LISA"
                        JarvisPrefs.setPersona(this@MainActivity, next)
                        personaName.value = next
                        if (JarvisOverlayService.isRunning) startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_REFRESH_AVATAR))
                        val msg = if (next == "LISA") "Arre wah Boss! Main Lisa hoon, batao kya kaam hai?" else "Certainly, sir. I am Jarvis, at your service."
                        messages.add(ChatBubble(false, msg)); speakNow(msg)
                    },
                    onMicClick = { startListeningOnce() },
                    onStopSpeaking = { voice.stop(); liveAmp.value = 0f; orbState.value = JarvisMode.IDLE },
                    onSendText = { txt -> sendCommand(txt) }
                )
            } else if (false) {
                com.shubhamrevatkar.jarvis.ui.JarvisGalaxyHomeScreen(
                    persona = personaName.value,
                    greeting = timeOfDayGreeting(),
                    gpsLabel = liveGpsLabel.value,
                    weatherText = weatherCard.value,
                    statusText = statusLabel.value,
                    lastReply = messages.lastOrNull { !it.isUser }?.text ?: "",
                    isListening = orbState.value == JarvisMode.LISTENING,
                    isSpeaking = orbState.value == JarvisMode.SPEAKING,
                    nodes = listOf(
                        com.shubhamrevatkar.jarvis.ui.MilkyWayNode("3D Globe", Color(0xFF00E5FF), true, 0f) { mapInitialTab.value = 1; showMapGlobe.value = true },
                        com.shubhamrevatkar.jarvis.ui.MilkyWayNode("Live Chart", Color(0xFF00E676), true, 90f) { showTrading.value = true },
                        com.shubhamrevatkar.jarvis.ui.MilkyWayNode("3D Suit", Color(0xFFFFB703), true, 180f) { hologramModel.value = "SUIT"; showHologram.value = true },
                        com.shubhamrevatkar.jarvis.ui.MilkyWayNode("PC Deck", Color(0xFF00B0FF), true, 270f) { showPcDeck.value = true },
                        com.shubhamrevatkar.jarvis.ui.MilkyWayNode("Route Map", Color(0xFF38BDF8), false, 30f) { mapInitialTab.value = 0; showMapGlobe.value = true },
                        com.shubhamrevatkar.jarvis.ui.MilkyWayNode("Board", Color(0xFF26C6DA), false, 102f) { showWhiteboard.value = true },
                        com.shubhamrevatkar.jarvis.ui.MilkyWayNode("Cake", Color(0xFFFF66B2), false, 174f) { showBirthdayCake.value = true },
                        com.shubhamrevatkar.jarvis.ui.MilkyWayNode("India News", Color(0xFFFFD54F), false, 246f) { fetchCategorizedNews("india") },
                        com.shubhamrevatkar.jarvis.ui.MilkyWayNode("World News", Color(0xFFA855F7), false, 318f) { fetchCategorizedNews("world") }
                    ),
                    onMicClick = { startListeningOnce() },
                    onSwitchPersona = {
                        val next = if (personaName.value == "LISA") "JARVIS" else "LISA"
                        JarvisPrefs.setPersona(this@MainActivity, next)
                        personaName.value = next
                        if (JarvisOverlayService.isRunning) startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_REFRESH_AVATAR))
                        val msg = if (next == "LISA") "Arre wah Boss! Main Lisa hoon, batao kya kaam hai?" else "Certainly, sir. I am Jarvis, at your service."
                        messages.add(ChatBubble(false, msg)); speakNow(msg)
                    },
                    onOpenClassicHud = { useClassicHud.value = true },
                    onOpenAllModules = { showV17Hub.value = true }
                )
            } else {
            if (personaName.value == "LISA") {
                LisaLivingCoreScreen(
                    statusText = statusLabel.value,
                    lastReply = messages.lastOrNull { !it.isUser }?.text ?: "",
                    isListening = orbState.value == JarvisMode.LISTENING,
                    isSpeaking = orbState.value == JarvisMode.SPEAKING,
                    isThinking = orbState.value == JarvisMode.THINKING,
                    isHandsFree = handsFreeOn.value,
                    amplitude = liveAmp.value,
                    mood = liveMood.value,
                    weatherSummary = weatherCard.value,
                    voiceEngineLabel = voiceEngineLabel.value,
                    liveCodeOverlay = liveCodeOverlay.value,
                    onMicClick = { startListeningOnce() },
                    onStopSpeaking = { voice.stop(); liveAmp.value = 0f; orbState.value = JarvisMode.IDLE },
                    onSwitchToJarvis = {
                        JarvisPrefs.setPersona(this@MainActivity, "JARVIS")
                        personaName.value = "JARVIS"
                        if (JarvisOverlayService.isRunning) startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_REFRESH_AVATAR))
                        val msg = "Certainly, sir. I am Jarvis, at your service."
                        messages.add(ChatBubble(false, msg)); speakNow(msg)
                    },
                    onSmartControl = { showSettings.value = true },
                    onToggleHandsFree = {
                        val next = !handsFreeOn.value
                        JarvisPrefs.setHandsFreeEnabled(this@MainActivity, next)
                        handsFreeOn.value = next
                        if (next && !orbRunning.value) toggleOverlayOrb()
                        else if (orbRunning.value) startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_SET_HANDS_FREE).putExtra("EXTRA_ENABLE", next))
                        Toast.makeText(this@MainActivity, if (next) "Silent Wake-Up ON · Say Hey Lisa / Hey Jarvis" else "Wake-Up OFF", Toast.LENGTH_SHORT).show()
                    },
                    onOpenWhatsApp = { sendCommand("WhatsApp kholo") },
                    onOpenYouTube = { sendCommand("YouTube kholo") },
                    onPlayMusic = { sendCommand("YouTube par latest hindi song chalao") },
                    onOpenApps = { showV15Hub.value = true },
                    onOpenSearch = { showSiteBuilder.value = true },
                    onOpenMore = { showV15Hub.value = true },
                    onToggleTouchGuard = {
                        val next = !com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.isTouchGuardOn(this@MainActivity)
                        speakNow(com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.toggleTouchGuard(this@MainActivity, next) { speakNow(it) })
                    },
                    onOpenRouteMap = { mapInitialTab.value = 0; showMapGlobe.value = true },
                    onOpenGlobe = { mapInitialTab.value = 1; showMapGlobe.value = true },
                    onOpenTrading = { showTrading.value = true },
                    onOpenApkTerminal = { showApkTerminal.value = true },
                    onOpenV17Hub = { showV17Hub.value = true },
                    onOpenVoiceGuardian = { showVoiceGuardian.value = true },
                    isOrbRunning = orbRunning.value,
                    proBadgeLabel = if (JarvisBillingHelper.isOwner(this@MainActivity)) "OWNER" else if (isProUnlocked.value) "PRO" else "GO PRO",
                    onToggleOrb = { toggleOverlayOrb() },
                    onOpenPro = { showPro.value = true }
                )
            } else {
                JarvisMark85Screen(
                    statusText = statusLabel.value,
                    lastReply = messages.lastOrNull { !it.isUser }?.text ?: "",
                    isListening = orbState.value == JarvisMode.LISTENING,
                    isSpeaking = orbState.value == JarvisMode.SPEAKING,
                    isThinking = orbState.value == JarvisMode.THINKING,
                    isHandsFree = handsFreeOn.value,
                    amplitude = liveAmp.value,
                    weatherSummary = weatherCard.value,
                    voiceEngineLabel = voiceEngineLabel.value,
                    liveCodeOverlay = liveCodeOverlay.value,
                    onMicClick = { startListeningOnce() },
                    onEmergencyStop = {
                        voice.stop()
                        liveAmp.value = 0f
                        liveCodeOverlay.value = ""
                        orbState.value = JarvisMode.IDLE
                        statusLabel.value = "EMERGENCY STOPPED"
                        Toast.makeText(this@MainActivity, "All tasks stopped", Toast.LENGTH_SHORT).show()
                    },
                    onTakeControl = { showVoiceGuardian.value = true },
                    onSwitchToLisa = {
                        JarvisPrefs.setPersona(this@MainActivity, "LISA")
                        personaName.value = "LISA"
                        if (JarvisOverlayService.isRunning) startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_REFRESH_AVATAR))
                        val msg = "Arre wah Boss! Main Lisa hoon, batao kya kaam hai?"
                        messages.add(ChatBubble(false, msg)); speakNow(msg)
                    },
                    onToggleHandsFree = {
                        val next = !handsFreeOn.value
                        JarvisPrefs.setHandsFreeEnabled(this@MainActivity, next)
                        handsFreeOn.value = next
                        if (next && !orbRunning.value) toggleOverlayOrb()
                        else if (orbRunning.value) startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_SET_HANDS_FREE).putExtra("EXTRA_ENABLE", next))
                        Toast.makeText(this@MainActivity, if (next) "Silent Wake-Up ON · Say Hey Jarvis" else "Wake-Up OFF", Toast.LENGTH_SHORT).show()
                    },
                    onOpenPcConnect = { showPcDeck.value = true },
                    onOpenWebsiteBuilder = { showSiteBuilder.value = true },
                    onOpenVoiceGuardian = { showVoiceGuardian.value = true },
                    onOpenSettings = { showSettings.value = true },
                    onOpenHub = { showV15Hub.value = true },
                    onToggleTouchGuard = {
                        val next = !com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.isTouchGuardOn(this@MainActivity)
                        speakNow(com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.toggleTouchGuard(this@MainActivity, next) { speakNow(it) })
                    },
                    onOpenRouteMap = { mapInitialTab.value = 0; showMapGlobe.value = true },
                    onOpenGlobe = { mapInitialTab.value = 1; showMapGlobe.value = true },
                    onOpenTrading = { showTrading.value = true },
                    onOpenApkTerminal = { showApkTerminal.value = true },
                    onOpenV17Hub = { showV17Hub.value = true },
                    isOrbRunning = orbRunning.value,
                    proBadgeLabel = if (JarvisBillingHelper.isOwner(this@MainActivity)) "OWNER" else if (isProUnlocked.value) "PRO" else "GO PRO",
                    onToggleOrb = { toggleOverlayOrb() },
                    onOpenPro = { showPro.value = true }
                )
            }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 56.dp, end = 12.dp)
                        .background(Color(0xDD041428), RoundedCornerShape(14.dp))
                        .border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(14.dp))
                        .clickable { useClassicHud.value = false }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text("🌌 Galaxy", color = Color(0xFF00E5FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (false) Column(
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
                        if (JarvisOverlayService.isRunning) startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_REFRESH_AVATAR))
                            speakNow(jLine) {
                                JarvisPrefs.setPersona(this@MainActivity, "LISA"); personaName.value = "LISA"
                        if (JarvisOverlayService.isRunning) startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_REFRESH_AVATAR))
                                speakNow(lLine) {
                                    JarvisPrefs.setPersona(this@MainActivity, prev); personaName.value = prev
                                }
                            }
                        }
                    }
                    HudChip("SOS", false, Color(0xFFFF4D6D)) { sendCommand("SOS emergency") }
                    HudChip("V15 Hub", false, Color(0xFF00E676)) { showV15Hub.value = true }
                    HudChip("V17 Hub", true, Color(0xFF00E5FF)) { showV17Hub.value = true }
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

        if (showV17Hub.value) {
            com.shubhamrevatkar.jarvis.ui.JarvisV17HubDialog(
                onOpenMap = { tab -> mapInitialTab.value = tab; showMapGlobe.value = true },
                onOpenApkTerminal = { showApkTerminal.value = true },
                onOpenTrading = { showTrading.value = true },
                onOpenVisionMood = { showVision.value = true },
                onOpenWhiteboard = { showWhiteboard.value = true },
                onOpenHologram = { showHologram.value = true },
                onOpenBirthdayCake = { showBirthdayCake.value = true },
                onOpenPcDeck = { showPcDeck.value = true },
                onOpenGames = { tab -> gamesInitialTab.value = tab; showGamesDialog.value = true },
                onOpenNewsCategory = { cat -> fetchCategorizedNews(cat) },
                onOpenPhotoStudio = { showPhotoStudio.value = true },
                onSpeakStatus = { speakFastNow(it) },
                onDismiss = { showV17Hub.value = false }
            )
        }
        if (showPhotoStudio.value) {
            com.shubhamrevatkar.jarvis.ui.JarvisPhotoStudioDialog(
                onSpeakStatus = { speakFastNow(it) },
                onDismiss = { showPhotoStudio.value = false }
            )
        }
        if (showWhiteboard.value) {
            com.shubhamrevatkar.jarvis.ui.JarvisWhiteboardDialog(onDismiss = { showWhiteboard.value = false })
        }
        if (showHologram.value) {
            com.shubhamrevatkar.jarvis.ui.JarvisHologramStudioDialog(
                initialModel = hologramModel.value,
                onDismiss = { showHologram.value = false }
            )
        }
        if (showBirthdayCake.value) {
            com.shubhamrevatkar.jarvis.ui.JarvisBirthdayCakeDialog(
                onSpeak = { speakNow(it) },
                onDismiss = { showBirthdayCake.value = false }
            )
        }
        if (showPcDeck.value) {
            com.shubhamrevatkar.jarvis.ui.JarvisPcLaptopDialog(
                onSpeak = { speakFastNow(it) },
                onDismiss = { showPcDeck.value = false }
            )
        }
        if (showGamesDialog.value) {
            com.shubhamrevatkar.jarvis.ui.JarvisGamesDialog(
                initialGame = gamesInitialTab.value,
                onSpeak = { speakFastNow(it) },
                onDismiss = { showGamesDialog.value = false }
            )
        }
        if (showMapGlobe.value) {
            com.shubhamrevatkar.jarvis.ui.JarvisMapGlobeDialog(
                initialQuery = mapInitialQuery.value,
                initialTab = mapInitialTab.value,
                onDismiss = { showMapGlobe.value = false }
            )
        }
        if (showApkTerminal.value) {
            com.shubhamrevatkar.jarvis.ui.JarvisLiveTerminalDialog(
                onDismiss = { showApkTerminal.value = false }
            )
        }
        if (showTrading.value) {
            com.shubhamrevatkar.jarvis.ui.JarvisTradingDialog(
                onDismiss = { showTrading.value = false }
            )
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
            if (showVoiceGuardian.value) VoiceGuardianDialog(accent) { showVoiceGuardian.value = false }
            if (showSiteBuilder.value) WebsiteBuilderDialog(accent) { showSiteBuilder.value = false }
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
                        if (JarvisOverlayService.isRunning) startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_REFRESH_AVATAR))
                    }
                    HudChip("LISA (Female)", personaName.value == "LISA", Color(0xFFFF66B2)) {
                        JarvisPrefs.setPersona(ctx, "LISA"); personaName.value = "LISA"
                        if (JarvisOverlayService.isRunning) startService(Intent(this@MainActivity, JarvisOverlayService::class.java).setAction(JarvisOverlayService.ACTION_REFRESH_AVATAR))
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
                    if (JarvisAccessibilityService.isEnabled(this@MainActivity)) "Accessibility: ON ✓" else "Enable Accessibility Service",
                    JarvisAccessibilityService.isEnabled(this@MainActivity), Color(0xFF00E676)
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
                Text("Direct Gemini Live Mode (Ultra-Fast)", color = Color(0xFF00E676), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                var directEnabled by remember { mutableStateOf(JarvisPrefs.isDirectGeminiEnabled(ctx)) }
                var directKey by remember { mutableStateOf(JarvisPrefs.getDirectGeminiKey(ctx)) }
                var directModel by remember { mutableStateOf(JarvisPrefs.getDirectGeminiModel(ctx)) }
                var maleVoice by remember { mutableStateOf(JarvisPrefs.getDirectGeminiVoiceMale(ctx)) }
                var femaleVoice by remember { mutableStateOf(JarvisPrefs.getDirectGeminiVoiceFemale(ctx)) }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    HudChip(
                        if (directEnabled) "Direct Live: ON" else "Direct Live: OFF",
                        directEnabled,
                        Color(0xFF00E676)
                    ) {
                        directEnabled = !directEnabled
                        JarvisPrefs.setDirectGeminiEnabled(ctx, directEnabled)
                        if (!directEnabled) directLive.stop()
                    }
                    HudChip(
                        if (directLive.isRunning) "Stop Live" else "Start Live Voice",
                        directLive.isRunning,
                        if (directLive.isRunning) Color(0xFFFF5252) else Color(0xFF00E5FF)
                    ) {
                        if (directLive.isRunning) {
                            directLive.stop()
                        } else {
                            JarvisPrefs.setDirectGeminiKey(ctx, directKey)
                            JarvisPrefs.setDirectGeminiModel(ctx, directModel)
                            JarvisPrefs.setDirectGeminiEnabled(ctx, true)
                            directEnabled = true
                            directLive.start()
                        }
                    }
                }
                OutlinedTextField(
                    value = directKey,
                    onValueChange = { directKey = it },
                    label = { Text("Gemini API Key (saved only on phone)", fontSize = 10.sp) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HudChip("Save Key & Live Settings", true, Color(0xFF00E676)) {
                    JarvisPrefs.setDirectGeminiKey(ctx, directKey)
                    JarvisPrefs.setDirectGeminiModel(ctx, directModel)
                    JarvisPrefs.setDirectGeminiVoiceMale(ctx, maleVoice)
                    JarvisPrefs.setDirectGeminiVoiceFemale(ctx, femaleVoice)
                    Toast.makeText(ctx, "Direct Live settings saved!", Toast.LENGTH_SHORT).show()
                }
                Text("Live Voice (JARVIS Male)", color = Color(0xFF9AC2DF), fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Charon", "Fenrir", "Puck").forEach { v ->
                        HudChip(v, maleVoice == v, Color(0xFF00E5FF)) {
                            maleVoice = v
                            JarvisPrefs.setDirectGeminiVoiceMale(ctx, v)
                        }
                    }
                }
                Text("Live Voice (LISA Female)", color = Color(0xFF9AC2DF), fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Aoede", "Kore").forEach { v ->
                        HudChip(v, femaleVoice == v, Color(0xFFFF66B2)) {
                            femaleVoice = v
                            JarvisPrefs.setDirectGeminiVoiceFemale(ctx, v)
                        }
                    }
                }
                var chatModel by remember { mutableStateOf(JarvisPrefs.getDirectGeminiChatModel(ctx)) }
                Text("Gemini Brain / Chat Model (Latest)", color = Color(0xFF9AC2DF), fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(
                        "gemini-3.5-flash-lite" to "3.5-lite (Free⚡)",
                        "gemini-4-hydrogen" to "4-hydrogen (Free)",
                        "gemini-3.8-flash" to "3.8-flash",
                        "gemini-helium" to "helium",
                        "gemini-4-neon" to "4-neon",
                        "gemini-4-carbon" to "4-carbon"
                    ).forEach { (id, label) ->
                        HudChip(label, chatModel == id, accent) {
                            chatModel = id
                            JarvisPrefs.setDirectGeminiChatModel(ctx, id)
                        }
                    }
                }
                Text("Gemini Live Voice Model (Latest)", color = Color(0xFF9AC2DF), fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(
                        "gemini-3.8-live" to "3.8-live",
                        "gemini-4-live" to "4-live",
                        "gemini-live-1" to "live-1",
                        "gemini-live-duplex-1" to "duplex-1"
                    ).forEach { (id, label) ->
                        HudChip(label, directModel == id, Color(0xFF00E5FF)) {
                            directModel = id
                            JarvisPrefs.setDirectGeminiModel(ctx, id)
                        }
                    }
                }
                var transcribeModel by remember { mutableStateOf(JarvisPrefs.getTranscribeModel(ctx)) }
                Text("Gemini Transcribe / Mic Model (Latest)", color = Color(0xFF9AC2DF), fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(
                        "gemini-3.5-transcribe-live" to "3.5-transcribe-live (⚡)",
                        "gemini-3.5-transcribe" to "3.5-transcribe",
                        "android" to "Android Mic (Offline)"
                    ).forEach { (id, label) ->
                        HudChip(label, transcribeModel == id, Color(0xFFFFD54F)) {
                            transcribeModel = id
                            JarvisPrefs.setTranscribeModel(ctx, id)
                        }
                    }
                }
                Text("Live Status: ${directLiveStatus.value}", color = Color(0xFF8FB8D8), fontSize = 10.sp)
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
                HudChip(if (useClassicHud.value) "Use Clean Living Front HUD" else "Switch to Classic Detailed HUD", false, accent) {
                    useClassicHud.value = !useClassicHud.value
                    showSettings.value = false
                }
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

    @Composable
    private fun VoiceGuardianDialog(accent: Color, onDismiss: () -> Unit) {
        val ctx = LocalContext.current
        var enabled by remember { mutableStateOf(VoiceGuardian.isEnabled(ctx)) }
        var away by remember { mutableStateOf(VoiceGuardian.isAwayMode(ctx)) }
        var listenMode by remember { mutableStateOf(VoiceGuardian.getListenMode(ctx)) }
        var strictness by remember { mutableFloatStateOf(VoiceGuardian.getStrictness(ctx)) }
        var country by remember { mutableStateOf(VoiceGuardian.getCountryCode(ctx)) }
        var macAddr by remember { mutableStateOf(JarvisV16Agent.getLastMac(ctx)) }
        var enrollName by remember { mutableStateOf("Boss") }
        var enrollRole by remember { mutableStateOf("boss") }
        var enrollStatus by remember { mutableStateOf("") }
        var profiles by remember { mutableStateOf(VoiceGuardian.getProfiles(ctx)) }

        Dialog(onDismissRequest = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .background(Color(0xFF041224), RoundedCornerShape(18.dp))
                    .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Voice Guardian & PC Wake", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("✕", color = Color(0xFFAEC6DC), fontSize = 18.sp, modifier = Modifier.clickable { onDismiss() })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudChip(if (enabled) "Guardian: ON" else "Guardian: OFF", enabled, Color(0xFF00E676)) {
                        enabled = !enabled; VoiceGuardian.setEnabled(ctx, enabled)
                    }
                    HudChip(if (away) "Away Lock: ON" else "Away Lock: OFF", away, Color(0xFFFF5252)) {
                        away = !away; VoiceGuardian.setAwayMode(ctx, away)
                    }
                }
                Text("Listen Mode", color = Color(0xFF9AC2DF), fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VoiceGuardian.LISTEN_MODES.forEach { m ->
                        HudChip(m, listenMode == m, accent) {
                            listenMode = m; VoiceGuardian.setListenMode(ctx, m)
                        }
                    }
                }
                Text("Match Strictness: ${"%.2f".format(strictness)}", color = Color(0xFF9AC2DF), fontSize = 11.sp)
                Slider(value = strictness, onValueChange = { strictness = it; VoiceGuardian.setStrictness(ctx, it) }, valueRange = 0.30f..0.95f)
                OutlinedTextField(value = enrollName, onValueChange = { enrollName = it }, label = { Text("Enroll Name", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    VoiceGuardian.ROLES.forEach { r ->
                        HudChip(r, enrollRole == r, Color(0xFFA855F7)) { enrollRole = r }
                    }
                }
                HudChip("Record 6s Voice Profile", true, accent) {
                    enrollStatus = "Recording 6s... speak normally!"
                    lifecycleScope.launch {
                        val res = VoiceGuardian.enrollFromMic(ctx, enrollName, enrollRole, 6000L)
                        res.onSuccess {
                            profiles = VoiceGuardian.getProfiles(ctx)
                            enrollStatus = "Saved '${it.name}' (${it.role})!"
                        }.onFailure { enrollStatus = "Mic error: ${it.message}" }
                    }
                }
                if (enrollStatus.isNotBlank()) Text(enrollStatus, color = Color(0xFF66FFE0), fontSize = 10.sp)
                profiles.forEach { pf ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("• ${pf.name} (${pf.role})", color = Color.White, fontSize = 11.sp)
                        Text("Remove", color = Color(0xFFFF5252), fontSize = 10.sp, modifier = Modifier.clickable {
                            VoiceGuardian.removeProfile(ctx, pf.name); profiles = VoiceGuardian.getProfiles(ctx)
                        })
                    }
                }
                OutlinedTextField(value = country, onValueChange = { country = it; VoiceGuardian.setCountryCode(ctx, it) }, label = { Text("Country Code (e.g. +91)", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = macAddr, onValueChange = { macAddr = it; JarvisV16Agent.saveLastMac(ctx, it) }, label = { Text("PC Wake-on-LAN MAC (AA:BB:CC:DD:EE:FF)", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                HudChip("Wake Up PC Now (WoL)", false, Color(0xFFFFB020)) {
                    lifecycleScope.launch {
                        val ok = JarvisV16Agent.sendWakeOnLan(macAddr)
                        Toast.makeText(ctx, if (ok) "Wake-on-LAN sent!" else "Invalid MAC address", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    @Composable
    private fun WebsiteBuilderDialog(accent: Color, onDismiss: () -> Unit) {
        var sitePrompt by remember { mutableStateOf("") }
        var theme by remember { mutableStateOf("dark-neon") }
        Dialog(onDismissRequest = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF041224), RoundedCornerShape(18.dp))
                    .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("AI Website Builder (Live Code)", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("✕", color = Color(0xFFAEC6DC), fontSize = 18.sp, modifier = Modifier.clickable { onDismiss() })
                }
                OutlinedTextField(
                    value = sitePrompt,
                    onValueChange = { sitePrompt = it },
                    label = { Text("Kaisi website chahiye? (e.g. Diwali greeting card, Portfolio)", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("dark-neon", "light-minimal", "festive").forEach { t ->
                        HudChip(t, theme == t, accent) { theme = t }
                    }
                }
                HudChip("Build & Auto-Open in Chrome", true, Color(0xFF00E676)) {
                    if (sitePrompt.isNotBlank()) {
                        startWebsiteBuild(sitePrompt, theme)
                        onDismiss()
                    }
                }
            }
        }
    }
}
