package com.shubhamrevatkar.jarvis.voice

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.net.Uri
import android.os.BatteryManager
import android.util.Base64
import com.shubhamrevatkar.jarvis.core.JarvisPrefs
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.math.sqrt

/**
 * Direct Gemini Live WebSocket Voice Engine for JARVIS & LISA
 * - Bypasses Render backend for ultra-fast (< 1s) real-time replies & native Charon / Aoede audio
 * - Optional: only runs when user enters their OWN Gemini API key in Settings (Play Store safe!)
 * - Uses v1beta BidiGenerateContent + binary ByteString decoding + auto model fallback
 * - Strong full-duplex mic (1.8x gain + AEC + NS + AGC)
 * - Instant local tool execution (torch, time, battery, open_app, set_volume, play_youtube)
 */
class JarvisDirectLiveManager(
    private val context: Context,
    private val onStatus: (String) -> Unit,
    private val onAmplitude: (Float) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .connectTimeout(12, TimeUnit.SECONDS)
        .build()

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val inputRate = 16000
    private val outputRate = 24000
    private val micGain = 1.8f

    private var ws: WebSocket? = null
    @Volatile var isRunning: Boolean = false
        private set
    @Volatile private var setupReady: Boolean = false
    private var triedFallback = false

    private var recorder: AudioRecord? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null
    private var player: AudioTrack? = null
    private var recordThread: Thread? = null

    fun start(overrideModel: String? = null) {
        val apiKey = JarvisPrefs.getDirectGeminiKey(context).trim()
        if (apiKey.isBlank()) {
            onStatus("API Key missing — Settings me key dalein")
            return
        }
        stop(silent = true)
        isRunning = true
        triedFallback = false
        startAudio()
        connectWs(apiKey, overrideModel ?: JarvisPrefs.getDirectGeminiModel(context))
    }

    private fun connectWs(apiKey: String, model: String) {
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        setupReady = false
        val persona = JarvisPrefs.getPersona(context)
        val voice = JarvisPrefs.getDirectGeminiVoice(context)
        onStatus("Connecting ($persona / $voice)...")

        val req = Request.Builder().url(url).build()
        ws = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onStatus("Setting up $model...")
                sendSetup(webSocket, model, persona, voice)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerJson(webSocket, text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                handleServerJson(webSocket, bytes.utf8())
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                setupReady = false
                if (isRunning) {
                    val msg = t.message ?: "Connection failed"
                    onStatus("Error: ${msg.take(36)}")
                    stopAudio()
                    isRunning = false
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                val wasReady = setupReady
                setupReady = false
                if (isRunning && !wasReady && !triedFallback && code != 1000) {
                    triedFallback = true
                    val fallbacks = listOf(
                        "gemini-4-live",
                        "gemini-live-1",
                        "gemini-live-duplex-1",
                        "gemini-3.8-live"
                    )
                    val fb = fallbacks.firstOrNull { it != model } ?: "gemini-3.8-live"
                    onStatus("Retrying fallback: $fb")
                    connectWs(apiKey, fb)
                    return
                }
                if (isRunning) {
                    onStatus(if (reason.isNotBlank()) "Closed: ${reason.take(28)}" else "Offline")
                    stopAudio()
                    isRunning = false
                }
            }
        })
    }

    private fun sendSetup(socket: WebSocket, model: String, persona: String, voice: String) {
        val fullModel = if (model.startsWith("models/")) model else "models/$model"
        val personality = if (persona.equals("LISA", ignoreCase = true)) {
            "You are LISA, a warm, sweet, smart, expressive Hindi/Hinglish/English AI assistant created by Developer Shubham Revatkar. Keep replies natural, concise, and helpful."
        } else {
            "You are JARVIS, a calm, sharp, confident Hindi/Hinglish/English AI assistant created by Developer Shubham Revatkar. Keep replies natural, concise, and helpful."
        }
        val sysText = listOf(
            personality,
            "TOOL RULES:",
            "- Never guess time, date, or battery status. Always call get_time or get_battery first.",
            "- Flashlight/torch ON or OFF -> call set_torch(on=true/false).",
            "- Open any installed app -> call open_app(name).",
            "- Volume percentage (0-100) -> call set_volume(percent).",
            "- Play any song/video on YouTube -> call play_youtube(query)."
        ).joinToString("\n")

        val setup = JSONObject().put(
            "setup", JSONObject()
                .put("model", fullModel)
                .put(
                    "generationConfig", JSONObject()
                        .put("responseModalities", JSONArray().put("AUDIO"))
                        .put(
                            "speechConfig", JSONObject().put(
                                "voiceConfig", JSONObject().put(
                                    "prebuiltVoiceConfig", JSONObject().put("voiceName", voice)
                                )
                            )
                        )
                )
                .put(
                    "systemInstruction", JSONObject().put(
                        "parts", JSONArray().put(JSONObject().put("text", sysText))
                    )
                )
                .put(
                    "tools", JSONArray().put(
                        JSONObject().put("functionDeclarations", buildToolDeclarations())
                    )
                )
        )
        socket.send(setup.toString())
    }

    private fun buildToolDeclarations(): JSONArray {
        fun decl(name: String, desc: String, props: JSONObject, required: List<String> = emptyList()): JSONObject {
            val schema = JSONObject().put("type", "OBJECT").put("properties", props)
            if (required.isNotEmpty()) schema.put("required", JSONArray(required))
            return JSONObject().put("name", name).put("description", desc).put("parameters", schema)
        }
        return JSONArray()
            .put(decl("set_torch", "Turn phone flashlight ON or OFF.", JSONObject().put("on", JSONObject().put("type", "BOOLEAN").put("description", "true for ON, false for OFF")), listOf("on")))
            .put(decl("get_time", "Get current exact phone date, day, and time.", JSONObject()))
            .put(decl("get_battery", "Get current battery percentage and charging status.", JSONObject()))
            .put(decl("open_app", "Open any installed app on the phone by name.", JSONObject().put("name", JSONObject().put("type", "STRING").put("description", "App name e.g. WhatsApp, YouTube, Instagram")), listOf("name")))
            .put(decl("set_volume", "Set media volume percentage (0-100).", JSONObject().put("percent", JSONObject().put("type", "INTEGER").put("description", "Volume 0-100")), listOf("percent")))
            .put(decl("play_youtube", "Search and open a song or video on YouTube.", JSONObject().put("query", JSONObject().put("type", "STRING").put("description", "Song or video name")), listOf("query")))
    }

    private fun handleServerJson(socket: WebSocket, text: String) {
        try {
            val root = JSONObject(text)
            if (root.has("error")) {
                val errMsg = root.optJSONObject("error")?.optString("message") ?: "API error"
                onStatus("Error: ${errMsg.take(36)}")
                return
            }
            if (root.has("setupComplete")) {
                setupReady = true
                onStatus("Live Listening (${JarvisPrefs.getDirectGeminiVoice(context)})...")
                return
            }
            if (root.has("toolCall")) {
                val calls = root.getJSONObject("toolCall").optJSONArray("functionCalls") ?: JSONArray()
                val responses = JSONArray()
                for (i in 0 until calls.length()) {
                    val call = calls.getJSONObject(i)
                    val id = call.optString("id")
                    val fnName = call.optString("name")
                    val args = call.optJSONObject("args") ?: JSONObject()
                    val result = runLocalTool(fnName, args)
                    responses.put(
                        JSONObject()
                            .put("id", id)
                            .put("name", fnName)
                            .put("response", JSONObject().put("result", result))
                    )
                }
                socket.send(
                    JSONObject().put(
                        "toolResponse", JSONObject().put("functionResponses", responses)
                    ).toString()
                )
                return
            }
            val sc = root.optJSONObject("serverContent") ?: return
            if (sc.optBoolean("interrupted", false)) clearOutput()
            if (sc.optBoolean("turnComplete", false)) {
                onStatus("Live Listening (${JarvisPrefs.getDirectGeminiVoice(context)})...")
            }
            val parts = sc.optJSONObject("modelTurn")?.optJSONArray("parts") ?: return
            for (i in 0 until parts.length()) {
                val inline = parts.getJSONObject(i).optJSONObject("inlineData") ?: continue
                if (inline.optString("mimeType").startsWith("audio/pcm")) {
                    val b64 = inline.optString("data")
                    if (b64.isNotEmpty()) {
                        onStatus("Speaking (${JarvisPrefs.getDirectGeminiVoice(context)})...")
                        playPcm24k(Base64.decode(b64, Base64.DEFAULT))
                    }
                }
            }
        } catch (e: Exception) {
            onStatus("Parse err: ${e.message?.take(24)}")
        }
    }

    private fun runLocalTool(name: String, args: JSONObject): String {
        return try {
            when (name) {
                "set_torch" -> {
                    val on = args.optBoolean("on", true)
                    val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                    val camId = cm.cameraIdList.firstOrNull() ?: return "No camera flash found"
                    cm.setTorchMode(camId, on)
                    if (on) "Flashlight turned ON" else "Flashlight turned OFF"
                }
                "get_time" -> {
                    SimpleDateFormat("EEEE, dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                }
                "get_battery" -> {
                    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                    val pct = if (scale > 0 && level >= 0) (level * 100) / scale else -1
                    "Battery $pct%, charging=$charging"
                }
                "set_volume" -> {
                    val pct = args.optInt("percent", 50).coerceIn(0, 100)
                    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (max * pct) / 100, 0)
                    "Media volume set to $pct%"
                }
                "open_app" -> {
                    val q = args.optString("name").trim().lowercase()
                    val pm = context.packageManager
                    val apps = pm.getInstalledApplications(0)
                    val hit = apps.firstOrNull { app ->
                        val label = pm.getApplicationLabel(app).toString().lowercase()
                        label == q || label.contains(q)
                    }
                    if (hit != null) {
                        val li = pm.getLaunchIntentForPackage(hit.packageName)
                        if (li != null) {
                            li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(li)
                            "Opened ${pm.getApplicationLabel(hit)}"
                        } else "Cannot launch $q"
                    } else "App not found: $q"
                }
                "play_youtube" -> {
                    val q = args.optString("query").trim()
                    val url = "https://www.youtube.com/results?search_query=" + Uri.encode(q)
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Opened YouTube search for $q"
                }
                else -> "Unknown tool: $name"
            }
        } catch (e: Exception) {
            "Tool error: ${e.message}"
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAudio() {
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = true
        }
        val minOut = AudioTrack.getMinBufferSize(
            outputRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        player = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(outputRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minOut * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            .apply { play() }

        val minIn = AudioRecord.getMinBufferSize(
            inputRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)

        recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            inputRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minIn * 2
        )
        val sid = recorder?.audioSessionId ?: 0
        if (sid != 0) {
            if (AcousticEchoCanceler.isAvailable()) {
                aec = runCatching { AcousticEchoCanceler.create(sid)?.apply { enabled = true } }.getOrNull()
            }
            if (NoiseSuppressor.isAvailable()) {
                ns = runCatching { NoiseSuppressor.create(sid)?.apply { enabled = true } }.getOrNull()
            }
            if (AutomaticGainControl.isAvailable()) {
                agc = runCatching { AutomaticGainControl.create(sid)?.apply { enabled = true } }.getOrNull()
            }
        }
        recorder?.startRecording()
        recordThread = thread(name = "JarvisDirectMic") {
            val buf = ByteArray(1600)
            while (isRunning) {
                val read = recorder?.read(buf, 0, buf.size) ?: -1
                if (read > 0) {
                    val boosted = applyGain(buf, read, micGain)
                    if (setupReady) sendPcm16k(boosted)
                    onAmplitude(calcRms(boosted))
                }
            }
        }
    }

    private fun sendPcm16k(pcm: ByteArray) {
        val socket = ws ?: return
        val b64 = Base64.encodeToString(pcm, Base64.NO_WRAP)
        val payload = JSONObject().put(
            "realtimeInput", JSONObject().put(
                "mediaChunks", JSONArray().put(
                    JSONObject().put("mimeType", "audio/pcm;rate=16000").put("data", b64)
                )
            )
        )
        socket.send(payload.toString())
    }

    private fun playPcm24k(pcm: ByteArray) {
        if (!isRunning || pcm.isEmpty()) return
        runCatching {
            player?.write(pcm, 0, pcm.size)
            onAmplitude((calcRms(pcm) * 1.4f).coerceIn(0f, 1f))
        }
    }

    private fun clearOutput() {
        runCatching {
            player?.pause()
            player?.flush()
            player?.play()
        }
    }

    private fun applyGain(src: ByteArray, len: Int, gain: Float): ByteArray {
        val out = ByteArray(len)
        var i = 0
        while (i + 1 < len) {
            val sample = ((src[i + 1].toInt() shl 8) or (src[i].toInt() and 0xFF)).toShort().toFloat()
            val scaled = (sample * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = (scaled and 0xFF).toByte()
            out[i + 1] = ((scaled shr 8) and 0xFF).toByte()
            i += 2
        }
        return out
    }

    private fun calcRms(bytes: ByteArray): Float {
        if (bytes.size < 2) return 0f
        var sum = 0.0
        val count = bytes.size / 2
        var i = 0
        while (i + 1 < bytes.size) {
            val sample = ((bytes[i + 1].toInt() shl 8) or (bytes[i].toInt() and 0xFF)).toShort().toDouble()
            sum += sample * sample
            i += 2
        }
        val rms = sqrt(sum / count.coerceAtLeast(1)) / 32768.0
        return (rms * 4.5).toFloat().coerceIn(0f, 1f)
    }

    private fun stopAudio() {
        runCatching { recordThread?.join(350) }
        recordThread = null
        runCatching { aec?.release() }; aec = null
        runCatching { ns?.release() }; ns = null
        runCatching { agc?.release() }; agc = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { audioManager.mode = AudioManager.MODE_NORMAL }
        onAmplitude(0f)
    }

    fun stop(silent: Boolean = false) {
        isRunning = false
        setupReady = false
        runCatching { ws?.close(1000, "Stopped") }
        ws = null
        stopAudio()
        if (!silent) onStatus("Offline")
    }
}
