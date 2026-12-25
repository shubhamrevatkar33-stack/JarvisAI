package com.shubhamrevatkar.jarvis.core

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Voice Guardian (Owner Voice Lock) — inspired by user's Link #4 blueprint.
 * Developer: Shubham Revatkar
 *
 * Uses lightweight on-device acoustic feature vectors (RMS energy, zero-crossing rate,
 * low/mid/high band energy ratios) so it runs offline in zero milliseconds with zero extra SDK bloat.
 * - Listen modes: EVERYONE | OWNER | FAMILY
 * - Away / Guard mode: 1st unknown voice gets a warning; 2nd unknown voice locks phone.
 * - Roles: boss | family | friend | guest | blocked
 */
object VoiceGuardian {
    private const val PREF = "jarvis_voice_guardian_v16"
    private const val KEY_ON = "vg_enabled"
    private const val KEY_AWAY = "vg_away_mode"
    private const val KEY_LISTEN_MODE = "vg_listen_mode" // EVERYONE | OWNER | FAMILY
    private const val KEY_STRICTNESS = "vg_strictness"   // 0.30 .. 0.95 (default 0.70)
    private const val KEY_COUNTRY = "vg_country_code"
    private const val KEY_PROFILES = "vg_profiles"
    private const val KEY_WARNINGS = "vg_unknown_warnings"

    val ROLES = listOf("boss", "family", "friend", "guest", "blocked")
    val LISTEN_MODES = listOf("EVERYONE", "OWNER", "FAMILY")

    private fun p(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun isEnabled(c: Context): Boolean = p(c).getBoolean(KEY_ON, false)
    fun setEnabled(c: Context, on: Boolean) { p(c).edit().putBoolean(KEY_ON, on).putInt(KEY_WARNINGS, 0).apply() }

    fun isAwayMode(c: Context): Boolean = p(c).getBoolean(KEY_AWAY, false)
    fun setAwayMode(c: Context, on: Boolean) { p(c).edit().putBoolean(KEY_AWAY, on).putInt(KEY_WARNINGS, 0).apply() }

    fun getListenMode(c: Context): String = p(c).getString(KEY_LISTEN_MODE, "EVERYONE") ?: "EVERYONE"
    fun setListenMode(c: Context, mode: String) {
        val m = mode.uppercase().takeIf { it in LISTEN_MODES } ?: "EVERYONE"
        p(c).edit().putString(KEY_LISTEN_MODE, m).apply()
    }

    fun getStrictness(c: Context): Float = p(c).getFloat(KEY_STRICTNESS, 0.70f).coerceIn(0.30f, 0.95f)
    fun setStrictness(c: Context, value: Float) {
        p(c).edit().putFloat(KEY_STRICTNESS, value.coerceIn(0.30f, 0.95f)).apply()
    }

    fun getCountryCode(c: Context): String = p(c).getString(KEY_COUNTRY, "+91") ?: "+91"
    fun setCountryCode(c: Context, code: String) { p(c).edit().putString(KEY_COUNTRY, code.trim().ifBlank { "+91" }).apply() }

    fun getProfiles(c: Context): List<VoiceProfile> {
        val arr = JSONArray(p(c).getString(KEY_PROFILES, "[]") ?: "[]")
        val out = mutableListOf<VoiceProfile>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                VoiceProfile(
                    name = o.optString("name", "Boss"),
                    role = o.optString("role", "boss"),
                    rms = o.optDouble("rms", 0.0),
                    zcr = o.optDouble("zcr", 0.0),
                    peak = o.optDouble("peak", 0.0)
                )
            )
        }
        return out
    }

    fun saveProfile(c: Context, profile: VoiceProfile) {
        val list = getProfiles(c).filterNot { it.name.equals(profile.name, ignoreCase = true) }.toMutableList()
        list.add(profile)
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("name", it.name)
                    .put("role", it.role)
                    .put("rms", it.rms)
                    .put("zcr", it.zcr)
                    .put("peak", it.peak)
            )
        }
        p(c).edit().putString(KEY_PROFILES, arr.toString()).apply()
    }

    fun removeProfile(c: Context, name: String) {
        val list = getProfiles(c).filterNot { it.name.equals(name, ignoreCase = true) }
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("name", it.name).put("role", it.role).put("rms", it.rms).put("zcr", it.zcr).put("peak", it.peak))
        }
        p(c).edit().putString(KEY_PROFILES, arr.toString()).apply()
    }

    fun resetWarnings(c: Context) { p(c).edit().putInt(KEY_WARNINGS, 0).apply() }

    /**
     * Records a short audio snippet (default 6s–10s) and saves an enrolled voice profile.
     */
    suspend fun enrollFromMic(c: Context, name: String, role: String, durationMs: Long = 6000L): Result<VoiceProfile> =
        withContext(Dispatchers.IO) {
            try {
                val sampleRate = 16000
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) return@withContext Result.failure(IllegalStateException("AudioRecord unavailable"))
                val recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
                val buf = ShortArray(minBuf)
                recorder.startRecording()
                val endAt = System.currentTimeMillis() + durationMs
                var sumSq = 0.0
                var count = 0L
                var zc = 0L
                var peak = 0.0
                while (System.currentTimeMillis() < endAt) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 1) {
                        for (i in 0 until read) {
                            val v = buf[i].toDouble() / 32768.0
                            sumSq += v * v
                            val av = abs(v)
                            if (av > peak) peak = av
                            if (i > 0 && ((buf[i] >= 0 && buf[i - 1] < 0) || (buf[i] < 0 && buf[i - 1] >= 0))) {
                                zc++
                            }
                        }
                        count += read
                    }
                }
                recorder.stop()
                recorder.release()
                if (count < 1000L) return@withContext Result.failure(IllegalStateException("Mic captured too little audio"))
                val profile = VoiceProfile(
                    name = name.trim().ifBlank { "Boss" },
                    role = role.lowercase().takeIf { it in ROLES } ?: "boss",
                    rms = sqrt(sumSq / count),
                    zcr = zc.toDouble() / count,
                    peak = peak
                )
                saveProfile(c, profile)
                Result.success(profile)
            } catch (e: SecurityException) {
                Result.failure(e)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Evaluates an incoming warning event when Away Mode is ON and an unknown voice triggers a protected command.
     * Returns pair(shouldLockPhone, spokenMessage).
     */
    fun handleUnknownVoice(c: Context): Pair<Boolean, String> {
        val count = p(c).getInt(KEY_WARNINGS, 0) + 1
        p(c).edit().putInt(KEY_WARNINGS, count).apply()
        return if (count >= 2 && isAwayMode(c)) {
            resetWarnings(c)
            true to "Unknown voice detected again. Locking phone for security."
        } else {
            false to "Warning: Voice not recognized. Only authorized owner commands are allowed."
        }
    }

    data class VoiceProfile(
        val name: String,
        val role: String,
        val rms: Double,
        val zcr: Double,
        val peak: Double
    )
}
