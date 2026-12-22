package com.shubhamrevatkar.jarvis.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object JarvisPcBridge {
    private const val PREF = "jarvis_pc_bridge_v14"
    val DEVICES = listOf("PC", "LAPTOP", "COMPUTER")

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .build()

    private fun prefs(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun setActiveDevice(context: Context, device: String) {
        val d = device.uppercase().takeIf { it in DEVICES } ?: "PC"
        prefs(context).edit().putString("active_device", d).apply()
    }

    fun getActiveDevice(context: Context): String =
        prefs(context).getString("active_device", "PC") ?: "PC"

    fun saveDeviceConfig(context: Context, device: String, url: String, token: String) {
        val d = device.uppercase().takeIf { it in DEVICES } ?: "PC"
        var cleanUrl = url.trim().trimEnd('/')
        if (cleanUrl.isNotBlank() && !cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            cleanUrl = "http://$cleanUrl"
        }
        prefs(context).edit()
            .putString("${d}_url", cleanUrl)
            .putString("${d}_token", token.trim())
            .putString("active_device", d)
            .apply()
    }

    /** Parses quick-pair code like "192.168.1.10:8765:mysecret" or "http://192.168.1.10:8765|mysecret" */
    fun parseAndSaveQuickPair(context: Context, device: String, rawCode: String): Boolean {
        val clean = rawCode.trim()
        if (clean.isBlank()) return false
        val parts = if (clean.contains("|")) clean.split("|") else {
            val noScheme = clean.removePrefix("http://").removePrefix("https://")
            val segs = noScheme.split(":")
            if (segs.size >= 3) listOf("${segs[0]}:${segs[1]}", segs.drop(2).joinToString(":"))
            else if (segs.size == 2) listOf("${segs[0]}:${segs[1]}", "")
            else return false
        }
        if (parts.isEmpty() || parts[0].isBlank()) return false
        saveDeviceConfig(context, device, parts[0], parts.getOrNull(1) ?: "")
        return true
    }

    fun getUrl(context: Context, device: String = getActiveDevice(context)): String =
        prefs(context).getString("${device.uppercase()}_url", "") ?: ""

    fun getToken(context: Context, device: String = getActiveDevice(context)): String =
        prefs(context).getString("${device.uppercase()}_token", "") ?: ""

    fun saveConfig(context: Context, url: String, token: String) =
        saveDeviceConfig(context, getActiveDevice(context), url, token)

    suspend fun testConnection(context: Context, device: String = getActiveDevice(context)): String =
        withContext(Dispatchers.IO) {
            val baseUrl = getUrl(context, device)
            if (baseUrl.isBlank()) return@withContext "$device ka URL abhi set nahi hai."
            try {
                val req = Request.Builder().url(baseUrl).get().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) "$device ONLINE aur connected hai!"
                    else "$device reachable hai (HTTP ${resp.code}), token check karein."
                }
            } catch (_: Exception) {
                "$device OFFLINE hai. Same Wi-Fi aur jarvis_pc.py check karein."
            }
        }

    suspend fun sendCommand(context: Context, command: String, preferredDevice: String? = null): String =
        withContext(Dispatchers.IO) {
            val target = preferredDevice?.uppercase()?.takeIf { it in DEVICES } ?: detectDevice(command, context)
            val baseUrl = getUrl(context, target).ifBlank { getUrl(context, getActiveDevice(context)) }
            if (baseUrl.isBlank()) {
                return@withContext "$target connect karne ke liye Ctrl -> PC/Laptop/Computer Link mein IP ya Quick Pair Code daalein."
            }
            val token = getToken(context, target).ifBlank { getToken(context, getActiveDevice(context)) }
            try {
                val payload = JSONObject().put("command", command.trim()).toString()
                    .toRequestBody("application/json; charset=utf-8".toMediaType())
                val req = Request.Builder()
                    .url("$baseUrl/command")
                    .addHeader("X-Jarvis-PC-Token", token)
                    .post(payload)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext "$target error ${resp.code}: URL/token check karein."
                    JSONObject(resp.body?.string() ?: "{}").optString("reply", "$target par command bhej di gayi.")
                }
            } catch (_: Exception) {
                "$target unreachable hai. Check karein ki $target ON hai aur jarvis_pc.py chal raha hai."
            }
        }

    private fun detectDevice(command: String, context: Context): String {
        val low = command.lowercase()
        return when {
            low.contains("laptop") || low.contains("लैपटॉप") -> "LAPTOP"
            low.contains("computer") || low.contains("कंप्यूटर") -> "COMPUTER"
            low.contains("pc") || low.contains("पीसी") -> "PC"
            else -> getActiveDevice(context)
        }
    }
}
