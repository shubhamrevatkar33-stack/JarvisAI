package com.shubhamrevatkar.jarvis.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * JARVIS & LISA v16.0 Agent Engine — Developer: Shubham Revatkar
 * - Agentic Website Builder (/build-site -> live scrolling code overlay -> auto-open in Chrome)
 * - Real Wake-on-LAN (UDP Magic Packet) for waking up a sleeping/off PC (Link #1)
 * - Live Android Device Diagnostics (RAM, Storage, Battery, Network, Uptime)
 * - Emotion/Mood sensing for reactive LISA/JARVIS 3D aura colors
 */
object JarvisV16Agent {

    private const val PREF = "jarvis_v16_agent"
    @Volatile var lastBuiltSiteUrl: String = ""
    @Volatile var lastBuiltSiteTitle: String = ""
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    fun getLastMac(c: Context): String =
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("pc_mac", "") ?: ""

    fun saveLastMac(c: Context, mac: String) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("pc_mac", mac.trim()).apply()
    }

    /**
     * Sends a real UDP Wake-on-LAN magic packet on LAN Wi-Fi (`255.255.255.255:9`).
     */
    suspend fun sendWakeOnLan(macAddress: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val clean = macAddress.replace(":", "").replace("-", "").trim()
            if (clean.length != 12) return@withContext false
            val macBytes = ByteArray(6) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            val packetBytes = ByteArray(6 + 16 * 6)
            for (i in 0 until 6) packetBytes[i] = 0xFF.toByte()
            for (i in 6 until packetBytes.size step 6) {
                System.arraycopy(macBytes, 0, packetBytes, i, 6)
            }
            val address = InetAddress.getByName("255.255.255.255")
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.send(DatagramPacket(packetBytes, packetBytes.size, address, 9))
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Calls backend `/build-site`, streams lines to `onCodeLine` for the cinematic live scrolling code
     * overlay behind LISA/JARVIS, writes HTML file locally, and opens it directly in Chrome / Browser!
     */
    suspend fun buildAndOpenWebsite(
        context: Context,
        prompt: String,
        theme: String = "dark-neon",
        onCodeUpdate: (String) -> Unit
    ): Result<Pair<String, File>> = withContext(Dispatchers.IO) {
        try {
            val apiKey = JarvisPrefs.getDirectGeminiKey(context).trim().replace(Regex("\\s+"), "")
            if (apiKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Settings mein Gemini API key daalo Boss!"))
            }
            val isLisa = JarvisPrefs.getPersona(context).equals("LISA", ignoreCase = true)
            val sysPrompt = "Return ONLY a complete, mobile-responsive single-file HTML5 website with inline CSS and JS (no markdown fences, no explanations). Theme: $theme. Make it stunning, modern, interactive, and fast-loading."
            val fastClient = OkHttpClient.Builder()
                .connectTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            val models = listOf("gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-3.6-flash", "gemini-4-hydrogen")
            var html = ""
            var lastErr = "Gemini se website nahi ban payi, ek baar aur try karo."
            for (model in models) {
                try {
                    val bodyJson = JSONObject().apply {
                        put("contents", org.json.JSONArray().put(
                            JSONObject().put("parts", org.json.JSONArray().put(
                                JSONObject().put("text", "$sysPrompt\n\nUser Request: $prompt")
                            ))
                        ))
                        put("generationConfig", JSONObject().put("temperature", 0.45).put("maxOutputTokens", 4096))
                    }
                    val req = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
                        .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()
                    fastClient.newCall(req).execute().use { r ->
                        val raw = r.body?.string().orEmpty()
                        if (!r.isSuccessful) {
                            lastErr = if (r.code == 429) "Free tier limit hit hui hai, 30 sec baad try karo." else "HTTP ${r.code}"
                        } else {
                            val cand = JSONObject(raw).optJSONArray("candidates")?.optJSONObject(0)
                            val txt = cand?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text", "").orEmpty()
                            val cleaned = txt.replace(Regex("^```html\\s*", RegexOption.IGNORE_CASE), "")
                                .replace(Regex("^```\\s*"), "")
                                .replace(Regex("\\s*```$"), "")
                                .trim()
                            if (cleaned.contains("<html", ignoreCase = true) || cleaned.contains("<!doctype", ignoreCase = true) || cleaned.length > 180) {
                                html = cleaned
                            }
                        }
                    }
                    if (html.isNotBlank()) break
                } catch (e: Exception) {
                    lastErr = e.message?.take(80) ?: lastErr
                }
            }
            if (html.isBlank()) return@withContext Result.failure(IllegalStateException(lastErr))
            val titleMatch = Regex("<title[^>]*>(.*?)</title>", RegexOption.IGNORE_CASE).find(html)
            val title = titleMatch?.groupValues?.get(1)?.trim()?.take(48).takeUnless { it.isNullOrBlank() } ?: "AI Website"
            val summary = if (isLisa) "Website taiyaar ho gayi hai Boss! Chrome mein khol rahi hoon." else "Website is ready, sir. Opening in Chrome now." 

            // Stream generated HTML for the cinematic live scrolling code overlay behind the avatar
            val lines = html.lines()
            val preview = StringBuilder()
            val step = (lines.size / 14).coerceAtLeast(1)
            for (i in lines.indices step step) {
                preview.append(lines.subList(i, (i + step).coerceAtMost(lines.size)).joinToString("\n")).append("\n")
                val snapshot = preview.toString().takeLast(1400)
                withContext(Dispatchers.Main) { onCodeUpdate(snapshot) }
                delay(30L)
            }

            val dir = File(context.cacheDir, "generated_sites").apply { mkdirs() }
            val safeName = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "jarvis_site" }
            val outFile = File(dir, "${safeName}_${System.currentTimeMillis() % 10000}.html")
            outFile.writeText(html, Charsets.UTF_8)

            // Also try opening in Chrome via FileProvider or data URI fallback
            withContext(Dispatchers.Main) {
                openHtmlInBrowser(context, outFile, html)
            }
            Result.success(summary to outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun openHtmlInBrowser(context: Context, file: File, rawHtml: String) {
        try {
            val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/html")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            try {
                val encoded = android.util.Base64.encodeToString(rawHtml.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                val dataIntent = Intent(Intent.ACTION_VIEW, Uri.parse("data:text/html;base64,$encoded")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(dataIntent)
            } catch (_: Exception) { }
        }
    }

    fun detectEmotion(text: String): String {
        val l = text.lowercase()
        return when {
            listOf("alert", "warning", "danger", "scam", "error", "sos", "stop", "खतरा", "वार्निंग").any { l.contains(it) } -> "ALERT"
            listOf("wah", "awesome", "great", "amazing", "congrat", "shabash", "yay", "वाह", "शाबाश", "बधाई", "मज़ा").any { l.contains(it) } -> "EXCITED"
            listOf("pyaar", "love", "care", "sweet", "thank", "happy", "khush", "प्यार", "धन्यवाद", "खुश").any { l.contains(it) } -> "HAPPY"
            listOf("soch", "check", "analyz", "loading", "building", "ban rahi", "working", "सोच").any { l.contains(it) } -> "THINKING"
            else -> "CALM"
        }
    }

    data class Diagnostics(
        val ramPct: Int,
        val storagePct: Int,
        val batteryPct: Int,
        val networkLabel: String,
        val uptimeLabel: String,
        val healthScore: Int
    )

    fun readDiagnostics(c: Context): Diagnostics {
        val ramPct = try {
            val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            if (mi.totalMem > 0) (((mi.totalMem - mi.availMem) * 100L) / mi.totalMem).toInt().coerceIn(5, 99) else 45
        } catch (_: Throwable) { 45 }

        val storagePct = try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val avail = stat.availableBytes
            if (total > 0) (((total - avail) * 100L) / total).toInt().coerceIn(5, 99) else 50
        } catch (_: Throwable) { 50 }

        val batteryPct = try {
            val bIntent = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = bIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = bIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 80
        } catch (_: Throwable) { 80 }

        val netLabel = try {
            val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.getNetworkCapabilities(cm.activeNetwork)
            when {
                net == null -> "Offline"
                net.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Fast"
                net.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "4G / 5G"
                else -> "Online"
            }
        } catch (_: Throwable) { "Online" }

        val uptime = try {
            val mins = (SystemClock.elapsedRealtime() / 60000L).toInt()
            val hrs = mins / 60
            val days = hrs / 24
            if (days > 0) "${days}d ${hrs % 24}h" else "${hrs}h ${mins % 60}m"
        } catch (_: Throwable) { "1h 0m" }

        val health = (100 - (ramPct * 0.25f + storagePct * 0.15f - batteryPct * 0.1f).toInt()).coerceIn(60, 99)
        return Diagnostics(ramPct, storagePct, batteryPct, netLabel, uptime, health)
    }

    fun getSavedSiteUrl(c: Context): String =
        lastBuiltSiteUrl.ifBlank {
            c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("last_site_url", "") ?: ""
        }

    fun getSavedSiteTitle(c: Context): String =
        lastBuiltSiteTitle.ifBlank {
            c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("last_site_title", "Website") ?: "Website"
        }

    /**
     * Extracts ANY contact name from Hindi/Hinglish/English commands:
     * e.g. "Rahul ke liye website banao", "Mummy ko gallery se photo bhej do", "Amit ko link bhejo"
     */
    fun extractRecipientName(raw: String): String {
        val stopWords = setOf(
            "mere", "mera", "meri", "mujhe", "usko", "isko", "ek", "ye", "yah", "koi",
            "whatsapp", "whats", "app", "par", "pe", "me", "mein", "on", "ko", "to",
            "message", "msg", "text", "sms", "send", "share", "bhej", "bhejo", "dalo",
            "likho", "bolo", "website", "site", "photo", "link", "gallery", "hey", "ok",
            "jarvis", "lisa", "bhai", "yaar", "are",
            "यह", "मेरे", "मुझे", "एक", "कोई", "व्हाट्सएप", "वाट्सएप", "पर", "पे", "में", "को",
            "मैसेज", "मेसेज", "संदेश", "भेज", "भेजो", "डालो", "लिखो", "बोलो", "जार्विस", "लीसा"
        )
        val fillerSet = stopWords - setOf("bhai")

        fun cleanCandidate(cand: String): String {
            val words = cand.trim()
                .replace(Regex("""[^a-zA-Z0-9ऀ-ॿ\s]"""), " ")
                .split(Regex("""\s+"""))
                .filter { it.isNotBlank() }
                .dropWhile { it.lowercase() in fillerSet }
                .dropLastWhile { it.lowercase() in fillerSet }
            // Keep at most last 2 words if long phrase accidentally leaked before "ko"
            val trimmed = if (words.size > 2) words.takeLast(2) else words
            return trimmed.joinToString(" ").trim()
        }

        val cleanedRaw = raw.trim()
            .replace(Regex("""^(hey|ok|hi|hello|are|yaar|jarvis|lisa|जार्विस|लीसा)[,\s]+""", RegexOption.IGNORE_CASE), "")
            .trim()

        // 1. MOST COMMON Hindi/Hinglish pattern: "<name> ko ..." or "<name> को ..." (regardless of next word!)
        val koMatches = Regex("""([a-zA-Z0-9ऀ-ॿ]+(?:\s+[a-zA-Z0-9ऀ-ॿ]+){0,3})\s+(?:ko|को)(?:\s|$)""", RegexOption.IGNORE_CASE)
            .findAll(cleanedRaw)
        for (mr in koMatches) {
            val cand = cleanCandidate(mr.groupValues[1])
            if (cand.length >= 2 && cand.lowercase() !in fillerSet) return cand
        }

        // 2. Other standard patterns: "ke liye", "to <name>", "send/bhejo ... to <name>"
        val patterns = listOf(
            Regex("""([a-zA-Z0-9ऀ-ॿ]+(?:\s+[a-zA-Z0-9ऀ-ॿ]+){0,2})\s+(?:ke liye|ke vaaste|के लिए)""", RegexOption.IGNORE_CASE),
            Regex("""(?:message|msg|text|whatsapp|send|share|bhej|bhejo|dalo|likho|bolo|मैसेज|भेजो|डालो)\s+(?:on\s+whatsapp\s+)?(?:to|ko|को)\s+([a-zA-Z0-9ऀ-ॿ]+(?:\s+[a-zA-Z0-9ऀ-ॿ]+){0,2})""", RegexOption.IGNORE_CASE),
            Regex("""(?:to)\s+([a-zA-Z0-9ऀ-ॿ]+(?:\s+[a-zA-Z0-9ऀ-ॿ]+)?)\s*(?:ki|saying|that|$)""", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val m = p.find(cleanedRaw)?.groupValues?.getOrNull(1)?.trim() ?: continue
            val cand = cleanCandidate(m)
            if (cand.length >= 2 && cand.lowercase() !in fillerSet) return cand
        }
        return ""
    }

    /**
     * Shares ANY website link (live HTTPS URL) on WhatsApp directly to ANY named contact.
     */
    fun shareWebsiteOnWhatsApp(context: Context, recipientName: String, siteUrl: String, siteTitle: String): String {
        val url = siteUrl.ifBlank { getSavedSiteUrl(context) }
        if (url.isBlank()) return if (JarvisPrefs.isLisa(context)) "पहले कोई वेबसाइट बनवाइए बॉस, फिर मैं लिंक व्हाट्सएप पर भेज दूँगी।" else "पहले कोई वेबसाइट बनवाइए बॉस, फिर मैं लिंक व्हाट्सएप पर भेज दूंगा।"
        val target = recipientName.trim()
        if (target.isBlank()) return "किस को भेजना है बॉस? कॉन्टैक्ट का नाम बताइए।"
        val contact = JarvisContactHelper.findContact(context, target)
            ?: return "$target नाम का कॉन्टैक्ट नहीं मिला बॉस। कृपया पूरा नाम बताइए।"
        val msg = "नमस्ते! यह $siteTitle वेबसाइट आपके लिए बनाई गई है: $url"
        val waUrl = "https://api.whatsapp.com/send?phone=${contact.phoneDigits}&text=${Uri.encode(msg)}"
        return try {
            val acc = com.shubhamrevatkar.jarvis.service.JarvisAccessibilityService.instance
            acc?.queueWhatsAppDirectSend(msg)
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(i)
            if (JarvisPrefs.isLisa(context)) "${contact.displayName} को वेबसाइट लिंक व्हाट्सएप पर भेज रही हूँ बॉस।" else "${contact.displayName} को वेबसाइट लिंक व्हाट्सएप पर भेज रहा हूँ बॉस।"
        } catch (_: Exception) {
            "व्हाट्सएप खुल नहीं पाया बॉस। लिंक सेव है: $url"
        }
    }

    /**
     * Sends the LATEST photo from phone Gallery on WhatsApp directly to ANY named contact!
     */
    fun shareLatestGalleryPhotoOnWhatsApp(context: Context, recipientName: String): String {
        val target = recipientName.trim()
        if (target.isBlank()) return "गैलरी से फोटो किस को भेजनी है बॉस? कॉन्टैक्ट का नाम बताइए।"
        val contact = JarvisContactHelper.findContact(context, target)
            ?: return "$target नाम का कॉन्टैक्ट नहीं मिला बॉस।"

        val latestUri: Uri? = try {
            val proj = arrayOf(android.provider.MediaStore.Images.Media._ID)
            val sort = "${android.provider.MediaStore.Images.Media.DATE_ADDED} DESC"
            context.contentResolver.query(
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                proj, null, null, sort
            )?.use { c ->
                if (c.moveToFirst()) {
                    val id = c.getLong(0)
                    android.content.ContentUris.withAppendedId(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                } else null
            }
        } catch (_: Throwable) { null }

        if (latestUri == null) {
            return "गैलरी से फोटो नहीं मिली बॉस। कृपया फोटो/मीडिया परमिशन ऑन करें।"
        }
        return try {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "image/*"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_STREAM, latestUri)
                putExtra("jid", "${contact.phoneDigits}@s.whatsapp.net")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(i)
            if (JarvisPrefs.isLisa(context)) "गैलरी की ताज़ा फोटो ${contact.displayName} को व्हाट्सएप पर भेज रही हूँ बॉस।" else "गैलरी की ताज़ा फोटो ${contact.displayName} को व्हाट्सएप पर भेज रहा हूँ बॉस।"
        } catch (_: Exception) {
            "व्हाट्सएप शेयर खुल नहीं पाया बॉस।"
        }
    }
}
