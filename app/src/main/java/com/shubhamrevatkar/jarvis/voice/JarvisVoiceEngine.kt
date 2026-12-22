package com.shubhamrevatkar.jarvis.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.shubhamrevatkar.jarvis.core.JarvisPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * JARVIS Neural Voice Engine v8.0 — Developer: Shubham Revatkar
 * - Clear, smooth, non-stuttering neural voice (strips markdown symbols before TTS)
 * - Fast pooled OkHttp client
 * - NO default Android robotic TTS, NO ElevenLabs, ZERO random beeps
 */
class JarvisVoiceEngine(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null

    private val client = OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(5, 5, TimeUnit.MINUTES))
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun playWakeUpGreeting(onComplete: () -> Unit = {}) {
        val played = playRawResourceByName("wake_up_hindi", onComplete)
        if (!played) onComplete()
    }

    suspend fun speak(
        text: String,
        onStart: () -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        val cleanText = cleanForNaturalSpeech(text)
        if (cleanText.isBlank()) {
            withContext(Dispatchers.Main) { onComplete() }
            return
        }

        withContext(Dispatchers.Main) { onStart() }

        if (!JarvisPrefs.isLisa(context) && (cleanText.contains("जाग रहा", ignoreCase = true) || cleanText.contains("jaag raha", ignoreCase = true))) {
            if (playRawResourceByName("wake_up_hindi", onComplete)) return
        }

        val serverUrl = JarvisPrefs.getCustomVoiceServerUrl(context)
        if (serverUrl.isNotBlank()) {
            var audioFile = synthesizeFromCustomVoiceServer(serverUrl, cleanText)
            if (audioFile == null || !audioFile.exists() || audioFile.length() <= 500L) {
                // Render cold-start 1-time automatic retry so intro hologram NEVER stays silent!
                kotlinx.coroutines.delay(1100L)
                audioFile = synthesizeFromCustomVoiceServer(serverUrl, cleanText)
            }
            if (audioFile != null && audioFile.exists() && audioFile.length() > 500L) {
                withContext(Dispatchers.Main) {
                    playFile(audioFile, deleteAfter = true, onComplete = onComplete)
                }
                return
            }
        }

        withContext(Dispatchers.Main) { onComplete() }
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
        return stripEmojis(raw)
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
            .take(220)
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
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .build()
            )
            mp.setOnCompletionListener { releasePlayer(); onComplete() }
            mp.setOnErrorListener { _, _, _ -> releasePlayer(); onComplete(); true }
            mp.start()
            true
        } catch (e: Exception) {
            releasePlayer()
            false
        }
    }

    private fun playFile(file: File, deleteAfter: Boolean, onComplete: () -> Unit) {
        try {
            releasePlayer()
            val mp = MediaPlayer()
            mediaPlayer = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .build()
            )
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener {
                releasePlayer()
                if (deleteAfter) file.delete()
                onComplete()
            }
            mp.setOnErrorListener { _, _, _ ->
                releasePlayer()
                if (deleteAfter) file.delete()
                onComplete()
                true
            }
            mp.setOnPreparedListener { it.start() }
            mp.prepareAsync()
        } catch (e: Exception) {
            Log.e(TAG, "playFile error: ${e.message}")
            releasePlayer()
            if (deleteAfter) file.delete()
            onComplete()
        }
    }

    private suspend fun synthesizeFromCustomVoiceServer(serverUrl: String, text: String): File? =
        withContext(Dispatchers.IO) {
            try {
                val persona = JarvisPrefs.getPersona(context)
                val cacheKey = "${persona}_${text}".hashCode().toString()
                val cached = File(context.cacheDir, "tts_v143_$cacheKey.mp3")
                if (cached.exists() && cached.length() > 800L) {
                    val copy = File(context.cacheDir, "jarvis_voice_${System.currentTimeMillis()}.mp3")
                    cached.copyTo(copy, overwrite = true)
                    return@withContext copy
                }
                val payload = JSONObject().apply {
                    put("text", text)
                    put("lang", "hi")
                    put("persona", persona)
                }
                val req = Request.Builder()
                    .url(serverUrl)
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext null
                    val bytes = resp.body?.bytes() ?: return@withContext null
                    if (bytes.size > 800) {
                        cached.writeBytes(bytes)
                    }
                    val f = File(context.cacheDir, "jarvis_voice_${System.currentTimeMillis()}.mp3")
                    f.writeBytes(bytes)
                    f
                }
            } catch (e: Exception) {
                Log.w(TAG, "Voice server unreachable: ${e.message}")
                null
            }
        }

    suspend fun preCacheCommonPhrases() = withContext(Dispatchers.IO) {
        val url = JarvisPrefs.getCustomVoiceServerUrl(context)
        if (url.isBlank()) return@withContext
        val persona = JarvisPrefs.getPersona(context)
        val phrases = if (persona.equals("LISA", ignoreCase = true)) {
            listOf(
                "नमस्ते, मैं लीसा हूँ।",
                "हो गया।",
                "नीचे स्क्रॉल कर दिया।",
                "ऊपर स्क्रॉल कर दिया।",
                "स्क्रीनशॉट ले लिया।"
            )
        } else {
            listOf(
                "नमस्ते, मैं जार्विस हूँ।",
                "हो गया।",
                "नीचे स्क्रॉल कर दिया।",
                "ऊपर स्क्रॉल कर दिया।",
                "स्क्रीनशॉट ले लिया।"
            )
        }
        for (p in phrases) {
            try { synthesizeFromCustomVoiceServer(url, p) } catch (_: Exception) { }
        }
    }

    fun stop() = releasePlayer()

    private fun releasePlayer() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.reset()
            mediaPlayer?.release()
        } catch (_: Exception) { }
        mediaPlayer = null
    }

    companion object {
        private const val TAG = "JarvisVoiceEngine"
    }
}
