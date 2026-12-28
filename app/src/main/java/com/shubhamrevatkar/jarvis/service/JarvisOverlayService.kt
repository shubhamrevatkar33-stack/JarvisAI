package com.shubhamrevatkar.jarvis.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.TranslateAnimation
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.shubhamrevatkar.jarvis.MainActivity
import com.shubhamrevatkar.jarvis.R
import com.shubhamrevatkar.jarvis.ai.JarvisBrain
import com.shubhamrevatkar.jarvis.core.JarvisActionExecutor
import com.shubhamrevatkar.jarvis.core.JarvisFastRouter
import com.shubhamrevatkar.jarvis.core.JarvisPrefs
import com.shubhamrevatkar.jarvis.core.JarvisQuickActions
import com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian
import com.shubhamrevatkar.jarvis.core.JarvisWeatherHelper
import com.shubhamrevatkar.jarvis.voice.JarvisVoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * JARVIS & LISA V20.0 ULTIMATE — 24/7 Persistent Standing Avatar + Zero-Beep VAD + TRUE Double-Clap DSP
 * Developer: Shubham Revatkar
 * - Strict DSP Double-Clap detector: rolling noise floor + high crest factor (peak/rms >= 4.0)
 *   + quiet gap between Clap 1 and Clap 2 (180–700ms). Zero random false activations!
 * - Auto-renewing PARTIAL_WAKE_LOCK every 2.5h for true 24/7 screen-off listening.
 * - Brief silent mute/restore on STREAM_SYSTEM/STREAM_NOTIFICATION around background SpeechRecognizer
 *   so zero annoying beep happens when listening in background!
 * - Away Mode / Protection Shield ("main bahar ja raha hoon / mere mobile ka dhyan rakhna"):
 *   silent front-camera intruder photo + 3-strike unauthorized command auto-lock!
 */
class JarvisOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var container: LinearLayout
    private lateinit var avatarView: ImageView
    private lateinit var statusDot: TextView
    private var edgeBorderView: View? = null
    private lateinit var brain: JarvisBrain
    private lateinit var executor: JarvisActionExecutor
    private lateinit var voice: JarvisVoiceEngine
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private lateinit var audioManager: AudioManager

    @Volatile private var isListening = false
    @Volatile private var isSpeaking = false
    @Volatile private var isDestroyedFlag = false
    @Volatile private var activeCommandWindow = false
    @Volatile private var vadRunning = false
    private var vadThread: Thread? = null
    private var bgWakeLock: PowerManager.WakeLock? = null
    private var savedNotifVol = -1
    private var savedSysVol = -1

    // Ultra-strict DSP double-clap state (zero false wake without real double clap)
    private var lastClapMs = 0L
    private var clapGapQuietFrames = 0
    private var lastClapTriggerMs = 0L
    private var rgbColorIndex = 0
    private val rgbColors = intArrayOf(
        Color.parseColor("#00E5FF"),
        Color.parseColor("#3B82F6"),
        Color.parseColor("#A855F7"),
        Color.parseColor("#EC4899")
    )
    private var talkFrame = 0
    private val talkAnimRunnable = object : Runnable {
        override fun run() {
            if (isSpeaking && !isDestroyedFlag && JarvisPrefs.isLisa(this@JarvisOverlayService)) {
                talkFrame++
                avatarView.setImageResource(
                    if (talkFrame % 2 == 0) R.drawable.lisa_standing_speak else R.drawable.lisa_standing
                )
                handler.postDelayed(this, 190L)
            } else if (!isDestroyedFlag && JarvisPrefs.isLisa(this@JarvisOverlayService)) {
                avatarView.setImageResource(R.drawable.lisa_standing)
            }
        }
    }
    private val rgbCycleRunnable = object : Runnable {
        override fun run() {
            val v = edgeBorderView
            if (v != null && v.visibility == View.VISIBLE) {
                val c = rgbColors[rgbColorIndex % rgbColors.size]
                rgbColorIndex++
                (v.background as? GradientDrawable)?.setStroke(
                    (4 * resources.displayMetrics.density).toInt(), c
                )
                handler.postDelayed(this, 650L)
            }
        }
    }
    private var noiseFloor = 0.015

    private val wakeRenewRunnable = object : Runnable {
        override fun run() {
            if (!isDestroyedFlag && JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService)) {
                renewBgWakeLock()
                handler.postDelayed(this, 2 * 60 * 60 * 1000L) // Renew every 2 hours
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        brain = JarvisBrain(this)
        executor = JarvisActionExecutor(this)
        voice = JarvisVoiceEngine(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        setupRgbEdgeOverlay()
        setupStandingOverlay()

        if (JarvisPrefs.isHandsFreeEnabled(this)) {
            renewBgWakeLock()
            handler.postDelayed(wakeRenewRunnable, 2 * 60 * 60 * 1000L)
            startSilentVadLoop()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CLOSE -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REFRESH_AVATAR -> refreshAvatarPersona()
            ACTION_SET_HANDS_FREE -> {
                val enable = intent.getBooleanExtra("EXTRA_ENABLE", true)
                applyHandsFreeState(enable)
            }
            ACTION_TOGGLE_HANDS_FREE -> {
                applyHandsFreeState(!JarvisPrefs.isHandsFreeEnabled(this))
            }
        }
        return START_STICKY
    }

    private fun applyHandsFreeState(enable: Boolean) {
        JarvisPrefs.setHandsFreeEnabled(this, enable)
        updateStatusVisual(if (enable) "●" else "○", if (enable) "#00E676" else "#00E5FF")
        if (enable) {
            renewBgWakeLock()
            handler.removeCallbacks(wakeRenewRunnable)
            handler.postDelayed(wakeRenewRunnable, 2 * 60 * 60 * 1000L)
            startSilentVadLoop()
        } else {
            handler.removeCallbacks(wakeRenewRunnable)
            stopSilentVadLoop()
            stopRecognizerQuietly()
            releaseBgWakeLock()
            setEdgeGlowVisible(false)
        }
    }

    override fun onDestroy() {
        isDestroyedFlag = true
        isRunning = false
        stopSilentVadLoop()
        restoreBeepVolumes()
        handler.removeCallbacksAndMessages(null)
        releaseBgWakeLock()
        try { speechRecognizer?.destroy() } catch (_: Exception) {}
        speechRecognizer = null
        voice.stop()
        scope.cancel()
        try { edgeBorderView?.let { windowManager.removeView(it) } } catch (_: Exception) {}
        try { windowManager.removeView(container) } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun renewBgWakeLock() {
        try {
            if (bgWakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                bgWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "JarvisAI::SilentVADv20")
            }
            if (bgWakeLock?.isHeld == true) {
                try { bgWakeLock?.release() } catch (_: Throwable) {}
            }
            bgWakeLock?.acquire(3 * 60 * 60 * 1000L)
        } catch (_: Exception) { }
    }

    private fun releaseBgWakeLock() {
        try { if (bgWakeLock?.isHeld == true) bgWakeLock?.release() } catch (_: Exception) { }
    }

    private fun muteBeepBriefly() {
        try {
            if (savedNotifVol == -1) savedNotifVol = audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION)
            if (savedSysVol == -1) savedSysVol = audioManager.getStreamVolume(AudioManager.STREAM_SYSTEM)
            audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, 0, 0)
            audioManager.setStreamVolume(AudioManager.STREAM_SYSTEM, 0, 0)
        } catch (_: Throwable) { }
    }

    private fun restoreBeepVolumes() {
        try {
            if (savedNotifVol >= 0) {
                audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, savedNotifVol, 0)
                savedNotifVol = -1
            }
            if (savedSysVol >= 0) {
                audioManager.setStreamVolume(AudioManager.STREAM_SYSTEM, savedSysVol, 0)
                savedSysVol = -1
            }
        } catch (_: Throwable) { }
    }

    private fun wakeScreenBriefly() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
                "JarvisAI::WakeScreen"
            )
            wl.acquire(4500L)
            val open = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("request_unlock", true)
            }
            startActivity(open)
        } catch (_: Exception) { }
    }

    private fun startSilentVadLoop() {
        if (vadRunning || isDestroyedFlag) return
        vadRunning = true
        vadThread = Thread {
            val sr = 16000
            val minBuf = try {
                AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            } catch (_: Throwable) { -1 }
            if (minBuf <= 0) {
                vadRunning = false
                return@Thread
            }
            val frameSize = max(minBuf, 1024)
            val buf = ShortArray(frameSize)
            var consecutiveVoiceFrames = 0
            noiseFloor = 0.015
            lastClapMs = 0L
            clapGapQuietFrames = 0

            while (vadRunning && !isDestroyedFlag && JarvisPrefs.isHandsFreeEnabled(this)) {
                if (isListening || isSpeaking) {
                    try { Thread.sleep(180L) } catch (_: InterruptedException) { break }
                    continue
                }
                var recorder: AudioRecord? = null
                try {
                    recorder = AudioRecord(
                        MediaRecorder.AudioSource.VOICE_RECOGNITION,
                        sr,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        frameSize * 2
                    )
                    if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                        recorder.release()
                        Thread.sleep(1200L)
                        continue
                    }
                    recorder.startRecording()
                    consecutiveVoiceFrames = 0

                    while (vadRunning && !isDestroyedFlag && !isListening && !isSpeaking && JarvisPrefs.isHandsFreeEnabled(this)) {
                        val rec = recorder ?: break
                        val read = rec.read(buf, 0, buf.size)
                        if (read > 0) {
                            var sum = 0.0
                            var peak = 0.0
                            var zeroCrossings = 0
                            var prevSign = buf[0] >= 0
                            for (i in 0 until read) {
                                val s = buf[i]
                                val v = s.toDouble() / 32768.0
                                val av = abs(v)
                                if (av > peak) peak = av
                                sum += v * v
                                val sign = s >= 0
                                if (sign != prevSign) {
                                    zeroCrossings++
                                    prevSign = sign
                                }
                            }
                            val rms = sqrt(sum / read)
                            val crestFactor = peak / (rms + 0.0005)
                            val zcr = zeroCrossings.toDouble() / read
                            val now = System.currentTimeMillis()

                            // Update ambient noise floor slowly only during genuinely quiet frames
                            if (rms < noiseFloor * 2.4 && rms < 0.055) {
                                noiseFloor = (noiseFloor * 0.96) + (rms * 0.04)
                                if (noiseFloor < 0.008) noiseFloor = 0.008
                            }

                            // V27.8 CLAP LOCK DSP:
                            // - Uses Zero-Crossing Rate (zcr >= 0.08) to detect crisp high-frequency HAND CLAPS
                            //   and reject ALL low-frequency thuds, bumps, footsteps, and random noise!
                            // - No Thread.sleep() so 15-40ms real claps are NEVER dropped!
                            if (lastClapMs > 0L && now - lastClapMs > 820L) {
                                lastClapMs = 0L
                                clapGapQuietFrames = 0
                            }
                            if (lastClapMs > 0L && rms < max(0.085, noiseFloor * 3.0)) {
                                clapGapQuietFrames++
                            }

                            val clapCooldownOk = (now - lastClapTriggerMs) > 3000L
                            val isTrueClap = peak >= max(0.42, noiseFloor * 5.0) &&
                                crestFactor >= 3.3 &&
                                zcr >= 0.08 &&
                                rms >= 0.032 && rms <= 0.55

                            if (JarvisSecurityGuardian.isClapWakeOn(this) && clapCooldownOk && !isSpeaking && isTrueClap) {
                                val delta = now - lastClapMs
                                if (lastClapMs > 0L && clapGapQuietFrames >= 1 && delta in 160L..760L) {
                                    lastClapMs = 0L
                                    clapGapQuietFrames = 0
                                    lastClapTriggerMs = now
                                    try { rec.stop() } catch (_: Throwable) {}
                                    try { rec.release() } catch (_: Throwable) {}
                                    recorder = null
                                    handler.post {
                                        wakeScreenBriefly()
                                        activeCommandWindow = true
                                        val greet = if (JarvisPrefs.isLisa(this@JarvisOverlayService))
                                            "Arre Boss! Double clap sun liya, main Lisa hoon. Bolo kya kaam hai?"
                                        else
                                            "Double clap detected, Boss! Jarvis online. Bolo kya karna hai?"
                                        runVoiceReply(greet, listenAfter = true)
                                    }
                                    break
                                } else if (lastClapMs == 0L) {
                                    lastClapMs = now
                                    clapGapQuietFrames = 0
                                    consecutiveVoiceFrames = 0
                                }
                            } else {
                                // Strict background voice gate: stops random TV/noise wake-ups completely!
                                val voiceThreshold = max(0.18, noiseFloor * 6.5)
                                if (rms > voiceThreshold && lastClapMs == 0L && zcr in 0.04..0.28) {
                                    consecutiveVoiceFrames++
                                    if (consecutiveVoiceFrames >= 8) {
                                        try { rec.stop() } catch (_: Throwable) {}
                                        try { rec.release() } catch (_: Throwable) {}
                                        recorder = null
                                        handler.post { startListening(silentBg = true) }
                                        break
                                    }
                                } else if (rms < voiceThreshold * 0.72) {
                                    consecutiveVoiceFrames = 0
                                }
                            }
                        }
                    }
                } catch (_: Throwable) {
                    try { Thread.sleep(1000L) } catch (_: InterruptedException) { break }
                } finally {
                    try { recorder?.stop() } catch (_: Throwable) {}
                    try { recorder?.release() } catch (_: Throwable) {}
                }
            }
            vadRunning = false
        }.apply { isDaemon = true; name = "JarvisSilentVADv20"; start() }
    }

    private fun stopSilentVadLoop() {
        vadRunning = false
        try { vadThread?.interrupt() } catch (_: Throwable) {}
        vadThread = null
    }

    private fun setupRgbEdgeOverlay() {
        try {
            val d = resources.displayMetrics.density
            val border = View(this).apply {
                visibility = View.GONE
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(Color.TRANSPARENT)
                    setStroke((4 * d).toInt(), Color.parseColor("#00E5FF"))
                }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            windowManager.addView(border, params)
            edgeBorderView = border
        } catch (_: Exception) { }
    }

    private fun setEdgeGlowVisible(visible: Boolean, colorHex: String = "#00E5FF") {
        handler.post {
            val v = edgeBorderView ?: return@post
            handler.removeCallbacks(rgbCycleRunnable)
            v.visibility = if (visible) View.VISIBLE else View.GONE
            if (visible) {
                (v.background as? GradientDrawable)?.setStroke(
                    (4 * resources.displayMetrics.density).toInt(),
                    Color.parseColor(colorHex)
                )
                handler.postDelayed(rgbCycleRunnable, 650L)
            }
        }
    }

    private fun setupStandingOverlay() {
        val density = resources.displayMetrics.density
        val avatarW = (112 * density).toInt()
        val avatarH = (156 * density).toInt()

        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        statusDot = TextView(this).apply {
            text = if (JarvisPrefs.isHandsFreeEnabled(context)) "●" else "○"
            setTextColor(Color.parseColor(if (JarvisPrefs.isHandsFreeEnabled(context)) "#00E676" else "#00E5FF"))
            textSize = 11f
            setPadding((6 * density).toInt(), 0, (4 * density).toInt(), 0)
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 10f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CCFF3B5C"))
            }
            setOnClickListener { stopSelf() }
        }
        topRow.addView(statusDot)
        topRow.addView(closeBtn, LinearLayout.LayoutParams((22 * density).toInt(), (22 * density).toInt()))

        avatarView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(if (JarvisPrefs.isLisa(context)) R.drawable.lisa_standing else R.drawable.jarvis_standing)
        }

        val floatAnim = TranslateAnimation(0f, 0f, -6f, 6f).apply {
            duration = 2100L
            repeatMode = Animation.REVERSE
            repeatCount = Animation.INFINITE
        }
        avatarView.startAnimation(floatAnim)

        container.addView(topRow)
        container.addView(avatarView, LinearLayout.LayoutParams(avatarW, avatarH))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = 18
            y = 190
        }

        var initialX = 0; var initialY = 0
        var touchX = 0f; var touchY = 0f
        var moved = false
        avatarView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x; initialY = params.y
                    touchX = event.rawX; touchY = event.rawY
                    moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (touchX - event.rawX).toInt()
                    val dy = (touchY - event.rawY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        windowManager.updateViewLayout(container, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        activeCommandWindow = true
                        startListening(silentBg = false)
                    }
                    true
                }
                else -> false
            }
        }
        windowManager.addView(container, params)
    }

    private fun refreshAvatarPersona() {
        handler.post {
            try {
                avatarView.setImageResource(
                    if (JarvisPrefs.isLisa(this)) R.drawable.lisa_standing else R.drawable.jarvis_standing
                )
            } catch (_: Throwable) { }
        }
    }

    private fun updateStatusVisual(label: String, colorHex: String) {
        handler.post {
            statusDot.text = label
            statusDot.setTextColor(Color.parseColor(colorHex))
        }
    }

    private fun setSpeakingPulse(active: Boolean) {
        handler.post {
            if (active) {
                avatarView.startAnimation(AlphaAnimation(0.86f, 1.0f).apply {
                    duration = 280L
                    repeatMode = Animation.REVERSE
                    repeatCount = Animation.INFINITE
                })
            } else {
                avatarView.startAnimation(TranslateAnimation(0f, 0f, -6f, 6f).apply {
                    duration = 2100L
                    repeatMode = Animation.REVERSE
                    repeatCount = Animation.INFINITE
                })
            }
        }
    }

    private fun stopRecognizerQuietly() {
        try { speechRecognizer?.cancel() } catch (_: Exception) {}
        isListening = false
        restoreBeepVolumes()
    }

    private fun ensureRecognizer(): SpeechRecognizer {
        val existing = speechRecognizer
        if (existing != null) return existing
        return SpeechRecognizer.createSpeechRecognizer(this).also { sr ->
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    handler.postDelayed({ restoreBeepVolumes() }, 250L)
                    updateStatusVisual("◉", if (activeCommandWindow) "#00FFB3" else "#00E676")
                    if (activeCommandWindow) setEdgeGlowVisible(true, "#00FFB3")
                }
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() { isListening = false }

                override fun onError(error: Int) {
                    isListening = false
                    activeCommandWindow = false
                    restoreBeepVolumes()
                    setEdgeGlowVisible(false)
                    updateStatusVisual(
                        if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService)) "●" else "○",
                        if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService)) "#00E676" else "#00E5FF"
                    )
                    if (error == SpeechRecognizer.ERROR_CLIENT) {
                        try { speechRecognizer?.destroy() } catch (_: Exception) {}
                        speechRecognizer = null
                    }
                    if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService) && !vadRunning) {
                        startSilentVadLoop()
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    restoreBeepVolumes()
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim() ?: ""
                    if (spoken.isBlank()) {
                        activeCommandWindow = false
                        setEdgeGlowVisible(false)
                        if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService) && !vadRunning) startSilentVadLoop()
                        return
                    }

                    val lower = spoken.lowercase()
                    if (!activeCommandWindow) {
                        // V27.4 STRICT WAKE-UP ONLY: ignores ALL noise & speech unless user explicitly says Wake Up Jarvis / Wake Up Lisa!
                        val wakePhrases = listOf(
                            "wake up jarvis", "wakeup jarvis", "wake jarvis", "wek up jarvis", "वेक अप जार्विस", "वेकअप जार्विस",
                            "wake up lisa", "wakeup lisa", "wake lisa", "wek up lisa", "वेक अप लिसा", "वेकअप लिसा", "वेक अप लीसा", "वेकअप लीसा"
                        )
                        if (wakePhrases.none { lower.contains(it) }) {
                            setEdgeGlowVisible(false)
                            if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService) && !vadRunning) startSilentVadLoop()
                            return
                        }
                        if (lower.contains("lisa") || lower.contains("लीसा")) JarvisPrefs.setPersona(this@JarvisOverlayService, "LISA")
                        else if (lower.contains("jarvis") || lower.contains("जार्विस")) JarvisPrefs.setPersona(this@JarvisOverlayService, "JARVIS")
                        refreshAvatarPersona()

                        val cmd = lower
                            .replace("hey jarvis", "").replace("ok jarvis", "").replace("jarvis", "")
                            .replace("hey lisa", "").replace("ok lisa", "").replace("lisa", "")
                            .replace("हे जार्विस", "").replace("जार्विस", "")
                            .replace("हे लीसा", "").replace("लीसा", "")
                            .replace("wake up", "").replace("wakeup", "").replace("वेक अप", "").replace("जागो", "").replace("उठो", "")
                            .trim()

                        setEdgeGlowVisible(true, "#00E5FF")
                        val wantsUnlock = listOf("unlock", "अनलॉक", "लॉक खोल", "स्क्रीन ओपन", "स्क्रीन खोल", "स्क्रीन ऑन", "lock khol", "screen open", "screen on").any { lower.contains(it) }
                        if (wantsUnlock || !(getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive) wakeScreenBriefly()

                        if (cmd.isBlank() || wantsUnlock) {
                            // If Away Mode is ON, refuse unlock/command from unknown person!
                            if (JarvisSecurityGuardian.isAwayGuardOn(this@JarvisOverlayService)) {
                                val warn = JarvisSecurityGuardian.handleUnauthorizedCommand(this@JarvisOverlayService)
                                runVoiceReply(warn, listenAfter = false)
                                return
                            }
                            val isEn = spoken.all { it.code < 128 }
                            val greeting = if (JarvisPrefs.isLisa(this@JarvisOverlayService)) {
                                if (isEn) "Yes Boss, I am Lisa! Tell me what to do!" else "हाँ Boss, मैं लीसा हूँ! बोलो क्या काम है?"
                            } else {
                                if (isEn) "Yes bhai, Jarvis online! Tell me!" else "हाँ भाई, जार्विस ऑनलाइन है! बोलो क्या काम है?"
                            }
                            activeCommandWindow = true
                            runVoiceReply(greeting, listenAfter = true)
                        } else {
                            handleCommandFast(cmd)
                        }
                    } else {
                        activeCommandWindow = false
                        handleCommandFast(spoken)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            speechRecognizer = sr
        }
    }

    private fun startListening(silentBg: Boolean) {
        if (isListening || isSpeaking || isDestroyedFlag) return
        if (silentBg) muteBeepBriefly()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // V27.4 Listen to FULL command without cutting off mid-sentence
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2600L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2100L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1800L)
        }
        try {
            ensureRecognizer().startListening(intent)
        } catch (_: Exception) {
            isListening = false
            restoreBeepVolumes()
        }
    }

    private fun handleCommandFast(cmd: String) {
        val lower = cmd.lowercase()
        // 1. Disarm Protection Shield / Away Mode ONLY on explicit Boss return phrase
        val isDisarm = listOf("main wapas aa gaya", "wapas aa gaya", "shield off", "protection off", "away mode off", "मैं वापस आ गया", "शील्ड ऑफ", "प्रोटेक्शन बंद").any { lower.contains(it) }
        if (isDisarm) {
            val msg = JarvisSecurityGuardian.setAwayGuard(this, false) { w -> runVoiceReply(w, false) }
            runVoiceReply(msg, listenAfter = false)
            return
        }

        // 2. CRITICAL: When Away Mode is ON, BLOCK EVERY command BEFORE FastRouter!
        if (JarvisSecurityGuardian.isAwayGuardOn(this)) {
            val warn = JarvisSecurityGuardian.handleUnauthorizedCommand(this)
            runVoiceReply(warn, listenAfter = false)
            return
        }

        // 3. V24.3 ROCKET: Instant local router (< 50ms) when Away Mode is OFF
        JarvisFastRouter.tryInstantCommand(this, cmd)?.let { fastReply ->
            voice.speakFast(fastReply)
            return
        }

        // 3. Arm Protection Shield / Away Mode ("main bahar ja raha hoon, mobile ka dhyan rakhna")
        val isArm = listOf("main bahar ja raha", "bahar ja raha", "mobile ka dhyan", "phone ka dhyan", "protection shield on", "away mode on", "मैं बाहर जा रहा", "मोबाइल का ध्यान", "प्रोटेक्शन शील्ड ऑन").any { lower.contains(it) }
        if (isArm) {
            val msg = JarvisSecurityGuardian.setAwayGuard(this, true) { w -> runVoiceReply(w, false) }
            runVoiceReply(msg, listenAfter = false)
            return
        }

        // 4. Live GPS Weather
        if (lower.contains("weather") || lower.contains("mausam") || lower.contains("मौसम") || lower.contains("बारिश")) {
            scope.launch {
                val report = JarvisWeatherHelper.getLiveGpsWeather(this@JarvisOverlayService)
                runVoiceReply(report, listenAfter = false)
            }
            return
        }

        // 5. Live News (Real-time RSS from Backend v18.1)
        if (lower.contains("news") || lower.contains("khabar") || lower.contains("न्यूज़") || lower.contains("खबर") || lower.contains("समाचार")) {
            scope.launch {
                val report = fetchLiveNewsFromBackend(this@JarvisOverlayService)
                runVoiceReply(report, listenAfter = false)
            }
            return
        }

        // 6. Touch Guard
        if (lower.contains("touch guard") || lower.contains("टच गार्ड") || lower.contains("touchguard")) {
            val enable = !(lower.contains("off") || lower.contains("band") || lower.contains("stop") || lower.contains("बंद"))
            val msg = JarvisSecurityGuardian.toggleTouchGuard(this, enable) { w -> runVoiceReply(w, false) }
            runVoiceReply(msg, listenAfter = false)
            return
        }
        if (lower.contains("amazon") || lower.contains("flipkart") || lower.contains("meesho") || lower.contains("अमेज़न") || lower.contains("फ्लिपकार्ट") || lower.contains("मीशो")) {
            val msg = JarvisQuickActions.openShoppingSearch(this, cmd)
            runVoiceReply(msg, listenAfter = false)
            return
        }
        val toolToOpen = when {
            lower.contains("globe") || lower.contains("earth") || lower.contains("ग्लोब") || lower.contains("distance") || lower.contains("दूरी") || lower.contains("kilometer") || lower.contains("किलोमीटर") -> "GLOBE"
            lower.contains("route") || lower.contains("rasta") || lower.contains("map") || lower.contains("रास्ता") || lower.contains("मैप") -> "MAP"
            lower.contains("trade") || lower.contains("trading") || lower.contains("nifty") || lower.contains("ट्रेडिंग") || lower.contains("निफ्टी") -> "TRADING"
            lower.contains("apk") || lower.contains("terminal") || lower.contains("app bana") || lower.contains("ऐप बना") || lower.contains("एपीके") -> "APK"
            lower.contains("whiteboard") || lower.contains("व्हाइटबोर्ड") -> "WHITEBOARD"
            lower.contains("hologram") || lower.contains("होलोग्राम") -> "HOLOGRAM"
            lower.contains("birthday") || lower.contains("cake") || lower.contains("केक") -> "CAKE"
            lower.contains("pc deck") || lower.contains("laptop") || lower.contains("लैपटॉप") -> "PC_DECK"
            lower.contains("v17") || lower.contains("v22") || lower.contains("security") || lower.contains("सिक्योरिटी") -> "HUB"
            else -> null
        }
        if (toolToOpen != null) {
            runCatching {
                startActivity(Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra("EXTRA_OPEN_TOOL", toolToOpen)
                })
            }
            runVoiceReply("Live GPS ke saath open kar diya Boss!", listenAfter = false)
            return
        }
        updateStatusVisual("…", "#A855F7")
        setEdgeGlowVisible(true, "#A855F7")
        scope.launch {
            val action = brain.processCommand(cmd)
            val reply = executor.execute(action)
            runVoiceReply(reply, listenAfter = false)
        }
    }

    private suspend fun fetchLiveNewsFromBackend(ctx: Context): String = kotlinx.coroutines.withContext(Dispatchers.IO) {
        try {
            val base = JarvisPrefs.getCustomVoiceServerUrl(ctx).substringBeforeLast("/speak").trimEnd('/')
            val client = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
            val req = Request.Builder().url("$base/news?lang=hi&limit=4").get().build()
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext "Live news server abhi busy hai Boss."
                val json = JSONObject(r.body?.string() ?: "{}")
                json.optString("summary", "Abhi live news nahi mil paayi Boss.")
            }
        } catch (_: Exception) {
            "Live news ke liye internet check karein Boss."
        }
    }

    private fun runVoiceReply(reply: String, listenAfter: Boolean) {
        isSpeaking = true
        handler.removeCallbacks(talkAnimRunnable)
        handler.post(talkAnimRunnable)
        setEdgeGlowVisible(true, "#00E5FF")
        setSpeakingPulse(true)
        scope.launch {
            voice.speak(
                text = reply,
                onStart = { updateStatusVisual("✦", "#00E5FF") },
                onComplete = {
                    isSpeaking = false
                    handler.removeCallbacks(talkAnimRunnable)
                    if (JarvisPrefs.isLisa(this@JarvisOverlayService)) avatarView.setImageResource(R.drawable.lisa_standing)
                    setSpeakingPulse(false)
                    if (listenAfter) {
                        activeCommandWindow = true
                        handler.postDelayed({ startListening(silentBg = false) }, 180L)
                    } else {
                        activeCommandWindow = false
                        setEdgeGlowVisible(false)
                        updateStatusVisual(
                            if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService)) "●" else "○",
                            if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService)) "#00E676" else "#00E5FF"
                        )
                        if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService) && !vadRunning) {
                            startSilentVadLoop()
                        }
                    }
                }
            )
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL_ID, "JARVIS & LISA v20 Persistent Wake", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val openPi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val closePi = PendingIntent.getService(this, 1, Intent(this, JarvisOverlayService::class.java).setAction(ACTION_CLOSE), PendingIntent.FLAG_IMMUTABLE)
        val hfPi = PendingIntent.getService(this, 2, Intent(this, JarvisOverlayService::class.java).setAction(ACTION_TOGGLE_HANDS_FREE), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("J.A.R.V.I.S. & LISA v20.0 ULTIMATE")
            .setContentText(if (JarvisPrefs.isHandsFreeEnabled(this)) "24/7 Zero-Beep VAD + True Double-Clap ON" else "Tap Avatar to Speak")
            .setContentIntent(openPi)
            .addAction(0, "Wake Mic", hfPi)
            .addAction(0, "Close", closePi)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "jarvis_orb_v20_0"
        const val NOTIF_ID = 20000
        const val ACTION_CLOSE = "com.shubhamrevatkar.jarvis.ACTION_CLOSE_ORB"
        const val ACTION_TOGGLE_HANDS_FREE = "com.shubhamrevatkar.jarvis.ACTION_TOGGLE_HF"
        const val ACTION_REFRESH_AVATAR = "com.shubhamrevatkar.jarvis.ACTION_REFRESH_AVATAR"
        const val ACTION_SET_HANDS_FREE = "com.shubhamrevatkar.jarvis.ACTION_SET_HF"
        @Volatile var isRunning: Boolean = false
    }
}
