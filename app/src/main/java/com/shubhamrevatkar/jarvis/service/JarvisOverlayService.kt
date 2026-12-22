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
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.shubhamrevatkar.jarvis.MainActivity
import com.shubhamrevatkar.jarvis.ai.JarvisBrain
import com.shubhamrevatkar.jarvis.core.JarvisActionExecutor
import com.shubhamrevatkar.jarvis.core.JarvisPrefs
import com.shubhamrevatkar.jarvis.voice.JarvisVoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * JARVIS Floating Orb Service v8.0 — Developer: Shubham Revatkar
 * - Supports BOTH Pure Tap-to-Speak AND Silent Hands-Free Background Wake Mode!
 * - In Hands-Free mode, temporarily mutes Android system mic beep while idling so it NEVER beeps repeatedly!
 * - Wake word: "Jarvis" / "जार्विस" (or direct command right after "Jarvis ...")
 */
class JarvisOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var container: LinearLayout
    private lateinit var orbView: TextView
    private lateinit var brain: JarvisBrain
    private lateinit var executor: JarvisActionExecutor
    private lateinit var voice: JarvisVoiceEngine
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isSpeaking = false
    private var isDestroyedFlag = false
    private var originalSysVol = -1
    private var bgWakeLock: android.os.PowerManager.WakeLock? = null

    private val restartRunnable = Runnable {
        if (!isDestroyedFlag && JarvisPrefs.isHandsFreeEnabled(this) && !isSpeaking && !isListening) {
            startListening(silentBg = true)
        }
    }

    override fun onCreate() {
        super.onCreate()
        brain = JarvisBrain(this)
        executor = JarvisActionExecutor(this)
        voice = JarvisVoiceEngine(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        setupOverlay()

        if (JarvisPrefs.isHandsFreeEnabled(this)) {
            acquireBgWakeLock()
            handler.postDelayed(restartRunnable, 900L)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CLOSE) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_TOGGLE_HANDS_FREE) {
            val next = !JarvisPrefs.isHandsFreeEnabled(this)
            JarvisPrefs.setHandsFreeEnabled(this, next)
            updateOrbVisual(if (next) "●" else "J", if (next) "#00E676" else "#00E5FF")
            if (next) { acquireBgWakeLock(); handler.postDelayed(restartRunnable, 500L) }
            else { handler.removeCallbacks(restartRunnable); releaseBgWakeLock(); restoreBeepVolume() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isDestroyedFlag = true
        handler.removeCallbacksAndMessages(null)
        releaseBgWakeLock()
        restoreBeepVolume()
        try { speechRecognizer?.destroy() } catch (_: Exception) {}
        voice.stop()
        scope.cancel()
        try { windowManager.removeView(container) } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquireBgWakeLock() {
        try {
            if (bgWakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                bgWakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "JarvisAI::HandsFreeCPU")
            }
            if (bgWakeLock?.isHeld == false) bgWakeLock?.acquire(60 * 60 * 1000L)
        } catch (_: Exception) { }
    }

    private fun releaseBgWakeLock() {
        try {
            if (bgWakeLock?.isHeld == true) bgWakeLock?.release()
        } catch (_: Exception) { }
    }

    private fun muteBeepTemporarily() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (originalSysVol == -1) originalSysVol = am.getStreamVolume(AudioManager.STREAM_SYSTEM)
            am.setStreamVolume(AudioManager.STREAM_SYSTEM, 0, 0)
        } catch (_: Exception) { }
    }

    private fun restoreBeepVolume() {
        try {
            if (originalSysVol >= 0) {
                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.setStreamVolume(AudioManager.STREAM_SYSTEM, originalSysVol, 0)
                originalSysVol = -1
            }
        } catch (_: Exception) { }
    }

    private fun setupOverlay() {
        val density = resources.displayMetrics.density
        val size = (58 * density).toInt()

        container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        orbView = TextView(this).apply {
            text = if (JarvisPrefs.isHandsFreeEnabled(context)) "●" else "J"
            setTextColor(Color.WHITE)
            textSize = 22f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC041526"))
                setStroke((2.5f * density).toInt(), Color.parseColor(if (JarvisPrefs.isHandsFreeEnabled(context)) "#00E676" else "#00E5FF"))
            }
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 11f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CCFF3B5C"))
            }
            setOnClickListener { stopSelf() }
        }

        container.addView(orbView, LinearLayout.LayoutParams(size, size))
        container.addView(closeBtn, LinearLayout.LayoutParams((24 * density).toInt(), (24 * density).toInt()).apply {
            leftMargin = (6 * density).toInt()
        })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 28
            y = 320
        }

        var initialX = 0; var initialY = 0
        var touchX = 0f; var touchY = 0f
        var moved = false

        orbView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x; initialY = params.y
                    touchX = event.rawX; touchY = event.rawY
                    moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) {
                        moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        windowManager.updateViewLayout(container, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        handler.removeCallbacks(restartRunnable)
                        startListening(silentBg = false)
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(container, params)
    }

    private fun updateOrbVisual(label: String, strokeHex: String) {
        orbView.text = label
        val bg = orbView.background as? GradientDrawable
        bg?.setStroke((2.5f * resources.displayMetrics.density).toInt(), Color.parseColor(strokeHex))
    }

    private fun startListening(silentBg: Boolean) {
        if (isListening || isSpeaking || isDestroyedFlag) return
        if (silentBg) muteBeepTemporarily()

        try { speechRecognizer?.destroy() } catch (_: Exception) {}
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    updateOrbVisual(if (silentBg) "●" else "◉", if (silentBg) "#00E676" else "#00FFB3")
                }
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() { isListening = false }
                override fun onError(error: Int) {
                    isListening = false
                    updateOrbVisual("J", if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService)) "#00E676" else "#00E5FF")
                    if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService) && !isSpeaking) {
                        handler.removeCallbacks(restartRunnable)
                        handler.postDelayed(restartRunnable, 3400L)
                    } else restoreBeepVolume()
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim() ?: ""
                    if (spoken.isBlank()) {
                        if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService)) handler.postDelayed(restartRunnable, 3000L)
                        return
                    }

                    val lower = spoken.lowercase()
                    if (silentBg) {
                        val hasWake = listOf("jarvis", "जार्विस", "lisa", "लीसा", "wake up", "वेक अप", "hey jarvis", "hey lisa").any { lower.contains(it) }
                        if (!hasWake) {
                            handler.postDelayed(restartRunnable, 2600L)
                            return
                        }
                        val cmd = lower
                            .replace("hey jarvis", "").replace("ok jarvis", "").replace("jarvis", "").replace("lisa", "").replace("लीसा", "")
                            .replace("हे जार्विस", "").replace("जार्विस", "").trim()
                        if (cmd.isBlank()) {
                            runVoiceReply("Ji boss, kahiye?")
                        } else {
                            handleCommand(cmd)
                        }
                    } else {
                        handleCommand(spoken)
                    }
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
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 750L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 600L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 500L)
        }
        try {
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            isListening = false
        }
    }

    private fun handleCommand(cmd: String) {
        updateOrbVisual("…", "#A855F7")
        scope.launch {
            val action = brain.processCommand(cmd)
            val reply = executor.execute(action)
            runVoiceReply(reply)
        }
    }

    private fun runVoiceReply(reply: String) {
        restoreBeepVolume()
        isSpeaking = true
        scope.launch {
            voice.speak(
                text = reply,
                onStart = { updateOrbVisual("✦", "#00E5FF") },
                onComplete = {
                    isSpeaking = false
                    updateOrbVisual(if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService)) "●" else "J",
                        if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService)) "#00E676" else "#00E5FF")
                    if (JarvisPrefs.isHandsFreeEnabled(this@JarvisOverlayService)) {
                        handler.postDelayed(restartRunnable, 900L)
                    }
                }
            )
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL_ID, "JARVIS Floating Orb", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val openPi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val closePi = PendingIntent.getService(this, 1, Intent(this, JarvisOverlayService::class.java).setAction(ACTION_CLOSE), PendingIntent.FLAG_IMMUTABLE)
        val hfPi = PendingIntent.getService(this, 2, Intent(this, JarvisOverlayService::class.java).setAction(ACTION_TOGGLE_HANDS_FREE), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("J.A.R.V.I.S. v8.0 Active")
            .setContentText(if (JarvisPrefs.isHandsFreeEnabled(this)) "Silent Hands-Free ON · Say Jarvis" else "Tap Orb to Speak")
            .setContentIntent(openPi)
            .addAction(0, "Hands-Free", hfPi)
            .addAction(0, "Close", closePi)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "jarvis_orb_v8"
        const val NOTIF_ID = 8001
        const val ACTION_CLOSE = "com.shubhamrevatkar.jarvis.ACTION_CLOSE_ORB"
        const val ACTION_TOGGLE_HANDS_FREE = "com.shubhamrevatkar.jarvis.ACTION_TOGGLE_HF"
    }
}
