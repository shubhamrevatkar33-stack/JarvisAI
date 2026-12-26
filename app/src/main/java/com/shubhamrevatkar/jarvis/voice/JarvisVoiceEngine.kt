package com.shubhamrevatkar.jarvis.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.shubhamrevatkar.jarvis.core.JarvisPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * JARVIS & LISA Pure Neural Voice Engine v23.0 GALAXY — Developer: Shubham Revatkar
 * - ZERO robotic Android TextToSpeech! ZERO double/overlapping voices!
 * - Single pure Neural voice per persona:
 *   LISA (Female): hi-IN-SwaraNeural (+12%, +4Hz) — sweet, expressive pure Hindi
 *   JARVIS (Male): hi-IN-MadhurNeural (+14%, -2Hz) — deep warm pure Hindi
 * - Playback mutex + instant cancel on every new command so ONLY ONE voice ever plays.
 * - On-device MP3 caching makes common commands play in < 0.1s in the REAL Neural voice!
 */
class JarvisVoiceEngine(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var ampRunnable: Runnable? = null
    private val speakMutex = Mutex()
    @Volatile private var requestEpoch = 0L
    private val ttsCooldownUntilMs = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val deadTtsModels = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    @Volatile
    var lastVoiceEngine: String = "Neural Voice"
        private set

    private val client = OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(6, 5, TimeUnit.MINUTES))
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun playWakeUpGreeting(onComplete: () -> Unit = {}) {
        val played = playRawResourceByName("wake_up_hindi", onComplete)
        if (!played) onComplete()
    }

    /**
     * Redirected to the REAL cached Neural voice (never Android robotic TTS!).
     */
    fun speakFast(
        text: String,
        onStart: () -> Unit = {},
        onAmplitude: (Float) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        val cleanText = cleanForNaturalSpeech(text)
        if (cleanText.isBlank()) {
            mainHandler.post { onAmplitude(0f); onComplete() }
            return
        }
        val myEpoch = ++requestEpoch
        stopInternal()
        mainHandler.post { onStart() }
        // Play from cache immediately on background thread if available, else fetch real Neural MP3
        Thread {
            val serverUrl = JarvisPrefs.getCustomVoiceServerUrl(context)
            val file = if (serverUrl.isNotBlank()) synthesizeBlocking(serverUrl, cleanText) else null
            if (myEpoch != requestEpoch) {
                file?.delete()
                return@Thread
            }
            if (file != null && file.exists() && file.length() > 500L) {
                mainHandler.post {
                    if (myEpoch == requestEpoch) {
                        playFile(file, deleteAfter = true, onAmplitude = onAmplitude, onComplete = onComplete)
                    } else {
                        file.delete()
                    }
                }
            } else {
                mainHandler.post { onAmplitude(0f); onComplete() }
            }
        }.start()
    }

    suspend fun speak(
        text: String,
        onStart: () -> Unit = {},
        onAmplitude: (Float) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        val cleanText = cleanForNaturalSpeech(text)
        if (cleanText.isBlank()) {
            withContext(Dispatchers.Main) { onAmplitude(0f); onComplete() }
            return
        }

        val myEpoch = ++requestEpoch
        stopInternal()

        speakMutex.withLock {
            if (myEpoch != requestEpoch) return
            withContext(Dispatchers.Main) { onStart() }

            if (!JarvisPrefs.isLisa(context) && (cleanText.contains("जाग रहा", ignoreCase = true) || cleanText.contains("jaag raha", ignoreCase = true))) {
                if (playRawResourceByName("wake_up_hindi", onComplete)) return
            }

            val serverUrl = JarvisPrefs.getCustomVoiceServerUrl(context)
            if (serverUrl.isNotBlank()) {
                val audioFile = withContext(Dispatchers.IO) { synthesizeBlocking(serverUrl, cleanText) }
                if (myEpoch != requestEpoch) {
                    audioFile?.delete()
                    return
                }
                if (audioFile != null && audioFile.exists() && audioFile.length() > 500L) {
                    withContext(Dispatchers.Main) {
                        if (myEpoch == requestEpoch) {
                            playFile(audioFile, deleteAfter = true, onAmplitude = onAmplitude, onComplete = onComplete)
                        } else {
                            audioFile.delete()
                        }
                    }
                    return
                }
            }

            withContext(Dispatchers.Main) { onAmplitude(0f); onComplete() }
        }
    }

    private fun startAmplitudePulse(onAmplitude: (Float) -> Unit) {
        stopAmplitudePulse()
        var phase = 0f
        val r = object : Runnable {
            override fun run() {
                if (mediaPlayer?.isPlaying == true) {
                    phase += 0.55f
                    val wave = 0.45f + 0.35f * kotlin.math.abs(kotlin.math.sin(phase.toDouble())).toFloat() + Random.nextFloat() * 0.2f
                    onAmplitude(wave.coerceIn(0.15f, 1.0f))
                    mainHandler.postDelayed(this, 65L)
                } else {
                    onAmplitude(0f)
                }
            }
        }
        ampRunnable = r
        mainHandler.post(r)
    }

    private fun stopAmplitudePulse() {
        ampRunnable?.let { mainHandler.removeCallbacks(it) }
        ampRunnable = null
    }

    private fun stripEmojis(input: String): String {
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val cp = input.codePointAt(i)
            val charCount = Character.charCount(cp)
            val isEmoji =
                cp in 0x1F000..0x1FAFF ||
                cp in 0x2600..0x27BF ||
                cp in 0x2300..0x23FF ||
                cp in 0x2B00..0x2BFF ||
                cp == 0xFE0F || cp == 0x200D ||
                Character.getType(cp) == Character.OTHER_SYMBOL.toInt()
            if (!isEmoji) sb.appendCodePoint(cp)
            i += charCount
        }
        return sb.toString()
    }

    private fun cleanForNaturalSpeech(raw: String): String {
        val cleaned = stripEmojis(raw)
            .replace("```", " ")
            .replace("**", "")
            .replace("*", "")
            .replace("#", "")
            .replace("`", "")
            .replace("_", " ")
            .replace("|", ", ")
            .replace("•", ", ")
            .split(" ")
            .filter { it.isNotBlank() && !it.startsWith("http") }
            .joinToString(" ")
            .trim()
        if (cleaned.length <= 190) return cleaned
        val cut = cleaned.take(190)
        val lastBreak = maxOf(cut.lastIndexOf('।'), cut.lastIndexOf('.'), cut.lastIndexOf('!'), cut.lastIndexOf('?'))
        return if (lastBreak > 80) cut.substring(0, lastBreak + 1).trim() else cut
    }

    private fun playRawResourceByName(name: String, onComplete: () -> Unit): Boolean {
        val resId = context.resources.getIdentifier(name, "raw", context.packageName)
        if (resId == 0) return false
        return try {
            releasePlayer()
            val mp = MediaPlayer.create(context, resId) ?: return false
            mediaPlayer = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setOnCompletionListener { releasePlayer(); onComplete() }
            mp.setOnErrorListener { _, _, _ -> releasePlayer(); onComplete(); true }
            mp.start()
            true
        } catch (_: Exception) {
            releasePlayer()
            false
        }
    }

    private var audioTrack: AudioTrack? = null

    private fun extractCleanPcm16(bytes: ByteArray): Pair<ByteArray, Int>? {
        val isWav = bytes.size > 44 && bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte()
        var sr = 24000
        var pcmRaw: ByteArray
        if (isWav) {
            val parsedSr = (bytes[24].toInt() and 0xFF) or
                ((bytes[25].toInt() and 0xFF) shl 8) or
                ((bytes[26].toInt() and 0xFF) shl 16) or
                ((bytes[27].toInt() and 0xFF) shl 24)
            if (parsedSr in 8000..48000) sr = parsedSr
            // Scan RIFF chunks to find the exact "data" chunk (avoids trailing metadata crackle!)
            var off = 12
            var foundData: ByteArray? = null
            while (off + 8 <= bytes.size) {
                val id0 = bytes[off].toInt().toChar()
                val id1 = bytes[off + 1].toInt().toChar()
                val id2 = bytes[off + 2].toInt().toChar()
                val id3 = bytes[off + 3].toInt().toChar()
                val cSize = (bytes[off + 4].toInt() and 0xFF) or
                    ((bytes[off + 5].toInt() and 0xFF) shl 8) or
                    ((bytes[off + 6].toInt() and 0xFF) shl 16) or
                    ((bytes[off + 7].toInt() and 0xFF) shl 24)
                val dataStart = off + 8
                if (id0 == 'd' && id1 == 'a' && id2 == 't' && id3 == 'a' && cSize > 0) {
                    val dataEnd = (dataStart + cSize).coerceAtMost(bytes.size)
                    if (dataEnd > dataStart) foundData = bytes.copyOfRange(dataStart, dataEnd)
                    break
                }
                if (cSize < 0) break
                off = dataStart + cSize + (cSize and 1)
            }
            pcmRaw = foundData ?: bytes.copyOfRange(44, bytes.size)
        } else {
            pcmRaw = bytes
        }
        val evenLen = pcmRaw.size and 1.inv()
        if (evenLen < 100) return null
        val samples = evenLen / 2
        val fadeInSamples = (sr * 8 / 1000).coerceAtMost(samples / 4)
        val fadeOutSamples = (sr * 28 / 1000).coerceAtMost(samples / 3)
        // Copy with 100ms trailing zero-silence so hardware drains cleanly with ZERO pop/crackle
        val padBytes = (sr / 10) * 2
        val out = ByteArray(evenLen + padBytes)
        System.arraycopy(pcmRaw, 0, out, 0, evenLen)
        // Smooth 8ms fade-in
        for (i in 0 until fadeInSamples) {
            val bIdx = i * 2
            val s = ((out[bIdx + 1].toInt() shl 8) or (out[bIdx].toInt() and 0xFF)).toShort().toInt()
            val v = (s * i / fadeInSamples.coerceAtLeast(1)).coerceIn(-32768, 32767)
            out[bIdx] = (v and 0xFF).toByte()
            out[bIdx + 1] = ((v shr 8) and 0xFF).toByte()
        }
        // Smooth 28ms fade-out to zero (eliminates end-of-speech "khar-khar / speaker pop")
        for (i in 0 until fadeOutSamples) {
            val sampleIdx = samples - 1 - i
            val bIdx = sampleIdx * 2
            val s = ((out[bIdx + 1].toInt() shl 8) or (out[bIdx].toInt() and 0xFF)).toShort().toInt()
            val v = (s * i / fadeOutSamples.coerceAtLeast(1)).coerceIn(-32768, 32767)
            out[bIdx] = (v and 0xFF).toByte()
            out[bIdx + 1] = ((v shr 8) and 0xFF).toByte()
        }
        return out to sr
    }

    private fun playWavOrPcmWithAudioTrack(bytes: ByteArray, onAmplitude: (Float) -> Unit, onComplete: () -> Unit): Boolean {
        return try {
            val pair = extractCleanPcm16(bytes) ?: return false
            val pcm = pair.first
            val sr = pair.second
            releasePlayer()
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sr)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size.coerceAtLeast(4096))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            audioTrack = track
            track.write(pcm, 0, pcm.size)
            track.setVolume(0.95f)
            track.play()
            val durationMs = ((pcm.size.toLong() * 1000L) / (sr * 2L)).coerceIn(300L, 60000L)
            startAmplitudePulse(onAmplitude)
            mainHandler.postDelayed({
                if (audioTrack === track) {
                    stopAmplitudePulse()
                    releasePlayer()
                    onAmplitude(0f)
                    onComplete()
                }
            }, durationMs + 160L)
            true
        } catch (e: Exception) {
            Log.e(TAG, "AudioTrack error: ${e.message}")
            releasePlayer()
            false
        }
    }

    private fun playFile(
        file: File,
        deleteAfter: Boolean,
        onAmplitude: (Float) -> Unit,
        onComplete: () -> Unit
    ) {
        try {
            if (file.name.endsWith(".wav", ignoreCase = true) && file.exists()) {
                val bytes = file.readBytes()
                val ok = playWavOrPcmWithAudioTrack(bytes, onAmplitude) {
                    if (deleteAfter) file.delete()
                    onComplete()
                }
                if (ok) return
            }
            releasePlayer()
            val mp = MediaPlayer()
            mediaPlayer = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener {
                stopAmplitudePulse()
                releasePlayer()
                onAmplitude(0f)
                if (deleteAfter) file.delete()
                onComplete()
            }
            mp.setOnErrorListener { _, _, _ ->
                stopAmplitudePulse()
                releasePlayer()
                onAmplitude(0f)
                if (deleteAfter) file.delete()
                onComplete()
                true
            }
            mp.setOnPreparedListener {
                it.start()
                startAmplitudePulse(onAmplitude)
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            Log.e(TAG, "playFile error: ${e.message}")
            stopAmplitudePulse()
            releasePlayer()
            onAmplitude(0f)
            if (deleteAfter) file.delete()
            onComplete()
        }
    }

    private fun pcmToWavBytes(pcm: ByteArray, sampleRate: Int = 24000): ByteArray {
        val dataSize = pcm.size
        val byteRate = sampleRate * 2
        val out = java.io.ByteArrayOutputStream(44 + dataSize)
        fun wInt(v: Int) {
            out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF); out.write((v shr 24) and 0xFF)
        }
        fun wShort(v: Int) {
            out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
        }
        out.write("RIFF".toByteArray())
        wInt(36 + dataSize)
        out.write("WAVEfmt ".toByteArray())
        wInt(16); wShort(1); wShort(1)
        wInt(sampleRate); wInt(byteRate); wShort(2); wShort(16)
        out.write("data".toByteArray())
        wInt(dataSize)
        out.write(pcm)
        return out.toByteArray()
    }

    private fun synthesizeDirectGeminiTts(apiKey: String, text: String, voiceName: String): ByteArray? {
        return try {
            val payload = JSONObject().apply {
                put("contents", org.json.JSONArray().put(
                    JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", text)))
                ))
                put("generationConfig", JSONObject().apply {
                    put("responseModalities", org.json.JSONArray().put("AUDIO"))
                    put("speechConfig", JSONObject().put(
                        "voiceConfig", JSONObject().put(
                            "prebuiltVoiceConfig", JSONObject().put("voiceName", voiceName)
                        )
                    ))
                })
            }
            val ttsModels = listOf(
                "gemini-3.8-flash-lite-tts",
                "gemini-3.8-flash-tts",
                "gemini-3.1-flash-tts-preview"
            )
            val nowMs = System.currentTimeMillis()
            val readyModels = ttsModels.filter { it !in deadTtsModels && (ttsCooldownUntilMs[it] ?: 0L) <= nowMs }
            if (readyModels.isEmpty()) {
                lastVoiceEngine = "TTS Quota 429 (Wait 25s)"
                return null
            }
            for (m in readyModels) {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=$apiKey"
                val req = Request.Builder()
                    .url(url)
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                try {
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            val rawErr = resp.body?.string() ?: ""
                            val parsedMsg = try {
                                JSONObject(rawErr).optJSONObject("error")?.optString("message")?.trim()
                            } catch (_: Exception) { null }
                            val cleanMsg = if (!parsedMsg.isNullOrBlank()) parsedMsg.take(70) else "HTTP ${resp.code}"
                            if (resp.code == 404) deadTtsModels.add(m)
                            if (resp.code == 429) {
                                ttsCooldownUntilMs[m] = System.currentTimeMillis() + 25_000L
                                lastVoiceEngine = "TTS Quota 429 (Wait 25s)"
                            } else {
                                lastVoiceEngine = if (cleanMsg.contains("API key not valid", ignoreCase = true)) {
                                    "TTS: API Key invalid"
                                } else {
                                    "TTS ${resp.code}: $cleanMsg"
                                }
                            }
                            Log.w(TAG, "Gemini TTS ($m) $lastVoiceEngine")
                            if (cleanMsg.contains("API key not valid", ignoreCase = true)) return null
                            return@use
                        }
                        val rootJ = JSONObject(resp.body?.string() ?: "")
                        val parts = rootJ.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts") ?: return@use
                        for (i in 0 until parts.length()) {
                            val inline = parts.getJSONObject(i).optJSONObject("inlineData") ?: continue
                            val b64 = inline.optString("data")
                            val mime = inline.optString("mimeType").lowercase()
                            if (b64.isBlank()) continue
                            val raw = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                            if (raw.size < 600) continue
                            return if (raw.size > 4 && raw[0] == 'R'.code.toByte() && raw[1] == 'I'.code.toByte() && raw[2] == 'F'.code.toByte() && raw[3] == 'F'.code.toByte()) {
                                raw
                            } else {
                                val srMatch = Regex("rate=(\\d+)").find(mime)
                                val sr = srMatch?.groupValues?.get(1)?.toIntOrNull() ?: 24000
                                pcmToWavBytes(raw, sr)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Gemini TTS ($m) err: ${e.message}")
                }
            }
            null
        } catch (e: Exception) {
            Log.w(TAG, "Direct Gemini TTS err: ${e.message}")
            null
        }
    }

    private fun synthesizeBlocking(serverUrl: String, text: String): File? {
        return try {
            val persona = JarvisPrefs.getPersona(context)
            val gemVoice = JarvisPrefs.getDirectGeminiVoice(context)
            val directKey = JarvisPrefs.getDirectGeminiKey(context).trim()
            val cacheKey = "v25_gem_${persona}_${gemVoice}_$text".hashCode().toString()
            val cachedWav = File(context.cacheDir, "tts_$cacheKey.wav")
            val cachedMp3 = File(context.cacheDir, "tts_$cacheKey.mp3")
            val hit = when {
                cachedWav.exists() && cachedWav.length() > 800L -> cachedWav
                cachedMp3.exists() && cachedMp3.length() > 800L -> cachedMp3
                else -> null
            }
            if (hit != null) {
                val ext = if (hit.name.endsWith(".wav")) "wav" else "mp3"
                val copy = File(context.cacheDir, "jarvis_voice_${System.currentTimeMillis()}.$ext")
                hit.copyTo(copy, overwrite = true)
                return copy
            }
            // V25.2: 100% DIRECT GEMINI TTS (Charon / Aoede / Kore) — ZERO Mobile TTS!
            if (directKey.isBlank()) {
                mainHandler.post { Toast.makeText(context, "Gemini API Key blank hai — Settings me save karein!", Toast.LENGTH_SHORT).show() }
                return null
            }
            val gemBytes = synthesizeDirectGeminiTts(directKey, text, gemVoice)
            if (gemBytes != null && gemBytes.size > 800) {
                lastVoiceEngine = "Gemini $gemVoice"
                cachedWav.writeBytes(gemBytes)
                val f = File(context.cacheDir, "jarvis_voice_${System.currentTimeMillis()}.wav")
                f.writeBytes(gemBytes)
                return f
            }
            val statusMsg = lastVoiceEngine
            if (statusMsg.contains("API Key", ignoreCase = true) || statusMsg.contains("429") || statusMsg.contains("TTS")) {
                mainHandler.post { Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show() }
            }
            null
        } catch (e: Exception) {
            Log.w(TAG, "Direct Gemini voice error: ${e.message}")
            null
        }
    }

    suspend fun preCacheCommonPhrases() = withContext(Dispatchers.IO) {
        // V26.1 FIX: Disabled startup 6-call Gemini TTS burst!
        // Firing 6 back-to-back TTS calls on launch was instantly exhausting Google's
        // Free Tier RPM quota and triggering HTTP 429 before the user even spoke.
        // Audio is now cached lazily on first real use (0 wasted API calls!).
        return@withContext
    }

    fun stop() {
        requestEpoch++
        stopInternal()
    }

    private fun stopInternal() {
        mainHandler.post {
            stopAmplitudePulse()
            releasePlayer()
        }
    }

    private fun releasePlayer() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.reset()
            mediaPlayer?.release()
        } catch (_: Exception) { }
        mediaPlayer = null
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) { }
        audioTrack = null
    }

    companion object {
        private const val TAG = "JarvisVoiceEngine"
    }
}
