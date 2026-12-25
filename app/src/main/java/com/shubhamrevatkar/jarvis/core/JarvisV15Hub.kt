package com.shubhamrevatkar.jarvis.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.SmsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * JARVIS / LISA v15.0 Ultimate Feature Hub — Developer: Shubham Revatkar
 * Includes:
 * - Voice Expense & Bill Tracker
 * - 30-Day Goal & Streak Coach
 * - Smart Water & Medicine Tracker
 * - Class / Meeting Notes & To-Do Taker
 * - Digital Detox Guard
 * - Custom Nickname & Style Studio (FRIEND | MENTOR | STARK | SOFT)
 * - Secret Voice SOS Alert (SMS + Live GPS Maps Link)
 * - Morning / Night Voice Briefing Builder
 * - Local Scam / Fake Link Guard + Cloud AI Endpoints (Search, Debate, Translate, Viral Kit)
 * - Google AdMob Play Store Ready Config (PRO/OWNER 100% Ad-Free)
 */
object JarvisV15Hub {
    private const val PREF = "jarvis_lisa_v15_hub"
    private val http = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()

    // Play Store Google AdMob Ready Config (Swap test IDs with real AdMob IDs on Play Store launch)
    const val ADMOB_USING_TEST_IDS = true
    const val ADMOB_TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
    const val ADMOB_TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"

    fun shouldShowAds(context: Context): Boolean = !JarvisBillingHelper.isPro(context)

    private fun p(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun monthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    // --- Custom Nickname & Style Studio ---
    val STYLES = listOf("FRIEND", "MENTOR", "STARK", "SOFT")
    fun getNickname(c: Context): String = p(c).getString("nickname", "Shubham") ?: "Shubham"
    fun setNickname(c: Context, name: String) { p(c).edit().putString("nickname", name.trim().ifBlank { "Shubham" }).apply() }
    fun getStyle(c: Context): String = p(c).getString("style", "FRIEND") ?: "FRIEND"
    fun setStyle(c: Context, style: String) {
        val s = style.uppercase().takeIf { it in STYLES } ?: "FRIEND"
        p(c).edit().putString("style", s).apply()
    }

    // --- Voice Expense & Bill Tracker ---
    fun addExpense(c: Context, amount: Int, label: String): String {
        val arr = JSONArray(p(c).getString("expenses", "[]") ?: "[]")
        arr.put(JSONObject().put("amt", amount).put("label", label.take(60)).put("month", monthKey()).put("date", todayKey()))
        while (arr.length() > 120) arr.remove(0)
        p(c).edit().putString("expenses", arr.toString()).apply()
        val total = getMonthlyExpenseTotal(c)
        return "₹$amount ($label) save कर लिया। इस महीने का कुल खर्च ₹$total हो गया।"
    }

    fun getMonthlyExpenseTotal(c: Context): Int {
        val arr = JSONArray(p(c).getString("expenses", "[]") ?: "[]")
        val mk = monthKey()
        var sum = 0
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optString("month") == mk) sum += obj.optInt("amt", 0)
        }
        return sum
    }

    fun parseAndAddExpense(c: Context, raw: String): String {
        val num = Regex("""\d+""").find(raw)?.value?.toIntOrNull() ?: return "खर्च की राशि (जैसे 120 रुपये चाय) साफ बोलें।"
        val label = raw.replace(Regex("""(?i)(aaj|आज|rupaye|rupees|rs|₹|ka|ke|ki|kharcha|expense|add|note|save|करो|रुपये|रुपए|का|खर्च|\d+)"""), " ")
            .split(" ").filter { it.isNotBlank() }.joinToString(" ").ifBlank { "General" }
        return addExpense(c, num, label)
    }

    // --- 30-Day Goal & Streak Coach ---
    fun setGoal(c: Context, title: String) {
        p(c).edit().putString("goal_title", title.trim()).putInt("goal_streak", 0).putString("goal_last_day", "").apply()
    }
    fun getGoalTitle(c: Context): String = p(c).getString("goal_title", "") ?: ""
    fun getGoalStreak(c: Context): Int = p(c).getInt("goal_streak", 0)

    fun checkInGoal(c: Context): String {
        val title = getGoalTitle(c).ifBlank { "Daily Self-Growth" }
        val last = p(c).getString("goal_last_day", "") ?: ""
        val today = todayKey()
        var streak = getGoalStreak(c)
        if (last != today) {
            streak += 1
            p(c).edit().putInt("goal_streak", streak).putString("goal_last_day", today).apply()
        }
        return "शाबाश ${getNickname(c)}! '$title' का streak अब $streak दिन का हो गया।"
    }

    // --- Smart Water & Medicine Tracker ---
    fun logWater(c: Context): String {
        val key = "water_${todayKey()}"
        val count = p(c).getInt(key, 0) + 1
        p(c).edit().putInt(key, count).apply()
        return "पानी का गिलास #$count नोट कर लिया। बहुत अच्छा ${getNickname(c)}!"
    }
    fun getWaterCount(c: Context): Int = p(c).getInt("water_${todayKey()}", 0)

    fun setMedicineTaken(c: Context): String {
        p(c).edit().putString("med_last", todayKey()).apply()
        return "आज की दवाई नोट कर ली। सेहत का ख्याल रखो ${getNickname(c)}।"
    }

    // --- Class / Meeting Notes & To-Do Taker ---
    fun addNote(c: Context, text: String): String {
        val arr = JSONArray(p(c).getString("notes", "[]") ?: "[]")
        arr.put(JSONObject().put("t", text.trim().take(180)).put("d", todayKey()))
        while (arr.length() > 40) arr.remove(0)
        p(c).edit().putString("notes", arr.toString()).apply()
        return "नोट सेव कर लिया: ${text.take(60)}"
    }

    fun getNotesSummary(c: Context): String {
        val arr = JSONArray(p(c).getString("notes", "[]") ?: "[]")
        if (arr.length() == 0) return "अभी कोई नोट सेव नहीं है।"
        val sb = StringBuilder("आपके ताज़ा नोट्स: ")
        val start = (arr.length() - 3).coerceAtLeast(0)
        for (i in start until arr.length()) {
            sb.append("${arr.optJSONObject(i)?.optString("t") ?: ""}. ")
        }
        return sb.toString()
    }

    // --- Digital Detox Guard ---
    fun setDetoxLimitMinutes(c: Context, mins: Int) {
        p(c).edit().putInt("detox_limit", mins.coerceIn(10, 240)).apply()
    }
    fun getDetoxLimitMinutes(c: Context): Int = p(c).getInt("detox_limit", 45)

    // --- Secret Voice SOS Alert ---
    fun setSosNumber(c: Context, phone: String) {
        p(c).edit().putString("sos_phone", phone.trim()).apply()
    }
    fun getSosNumber(c: Context): String = p(c).getString("sos_phone", "") ?: ""

    fun triggerSos(c: Context): String {
        val phone = getSosNumber(c)
        if (phone.isBlank()) return "SOS के लिए Ctrl -> V15 Hub में trusted family number सेव करें।"
        val loc = JarvisLocationHelper.getLastLocation(c)
        val link = if (loc != null) "https://maps.google.com/?q=${loc.latitude},${loc.longitude}" else "Location unavailable"
        val msg = "EMERGENCY SOS from ${getNickname(c)}! Need help immediately. Live Location: $link"
        return try {
            val sms = SmsManager.getDefault()
            sms.sendTextMessage(phone, null, msg, null, null)
            "SOS अलर्ट और लाइव लोकेशन $phone पर भेज दी गई है!"
        } catch (_: Exception) {
            val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                putExtra("sms_body", msg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            c.startActivity(i)
            "SOS मैसेज खोल दिया है — तुरंत send दबाएं!"
        }
    }

    // --- Location-Based Routine Preset ---
    fun setRoutinePreset(c: Context, place: String) {
        p(c).edit().putString("active_preset", place.uppercase()).apply()
    }
    fun getRoutinePreset(c: Context): String = p(c).getString("active_preset", "HOME") ?: "HOME"

    // --- Morning / Night Briefing ---
    suspend fun buildBriefing(c: Context): String {
        val isLisa = JarvisPrefs.isLisa(c)
        val nick = getNickname(c)
        val timeStr = SimpleDateFormat("h:mm a, EEE d MMM", Locale.getDefault()).format(Date())
        val loc = JarvisLocationHelper.getLastLocation(c)
        val weather = if (loc != null) JarvisWeatherHelper.getWeatherByCoords(loc.latitude, loc.longitude) else "मौसम अपडेट के लिए GPS ऑन रखें"
        val exp = getMonthlyExpenseTotal(c)
        val water = getWaterCount(c)
        val streak = getGoalStreak(c)
        val intro = if (isLisa) "नमस्ते $nick, मैं लीसा हूँ।" else "नमस्ते $nick, मैं जार्विस हूँ।"
        return "$intro अभी $timeStr है। $weather। आज आपने $water गिलास पानी पिया, आपका goal streak $streak दिन है और इस महीने का खर्च ₹$exp है।"
    }

    // --- Fast Local Scam Risk Pre-Check ---
    fun quickLocalScamHint(text: String): String {
        val low = text.lowercase()
        val redFlags = listOf("lottery", "kyc expire", "otp share", "click immediately", "bank block", "bit.ly", "free iphone", "winner", "upi pin")
        val hits = redFlags.filter { low.contains(it) }
        return if (hits.isNotEmpty()) "HIGH RISK — संदिग्ध शब्द मिले (${hits.joinToString()}). कोई OTP या लिंक न खोलें।"
        else "Checking deeper with AI..."
    }

    // --- Cloud V15 Helper POST ---
    private suspend fun postEndpoint(c: Context, path: String, jsonBody: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            try {
                val base = JarvisPrefs.getBackendUrl(c).trimEnd('/')
                val req = Request.Builder()
                    .url("$base$path")
                    .post(jsonBody.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext JSONObject().put("reply", "Server error ${resp.code}")
                    JSONObject(resp.body?.string() ?: "{}")
                }
            } catch (_: Exception) {
                JSONObject().put("reply", "इंटरनेट या सर्वर चेक करें।")
            }
        }

    private suspend fun fetchDirectHindiNews(query: String): String = withContext(Dispatchers.IO) {
        try {
            val cleanQ = query.replace(Regex("(?i)(aaj ki|latest|breaking|news|batao|sunao|taaza|taaja|khabar|न्यूज़|ताज़ा|खबर|आज की|बताओ)"), " ")
                .split(" ").filter { it.isNotBlank() }.joinToString("+")
            val url = if (cleanQ.isBlank()) {
                "https://news.google.com/rss?hl=hi&gl=IN&ceid=IN:hi"
            } else {
                "https://news.google.com/rss/search?q=$cleanQ&hl=hi&gl=IN&ceid=IN:hi"
            }
            val req = Request.Builder().url(url).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext ""
                val xml = resp.body?.string() ?: return@withContext ""
                val titles = Regex("""<item>.*?<title>(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?</title>""", setOf(RegexOption.DOT_MATCHES_ALL))
                    .findAll(xml)
                    .map { it.groupValues[1].substringBefore(" - ").trim() }
                    .filter { it.length > 8 }
                    .take(3)
                    .toList()
                if (titles.isEmpty()) "" else "आज की ताज़ा खबरें: " + titles.joinToString("। ") + "।"
            }
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun liveSearch(c: Context, query: String): String {
        val backendAns = postEndpoint(c, "/search", JSONObject().put("query", query).put("persona", JarvisPrefs.getPersona(c)))
            .optString("reply", "")
        if (backendAns.isNotBlank() && !backendAns.contains("404") && !backendAns.contains("Server error")) {
            return backendAns
        }
        val rss = fetchDirectHindiNews(query)
        return rss.ifBlank { "अभी लाइव न्यूज़ लोड नहीं हो सकी, इंटरनेट चेक करें।" }
    }

    suspend fun runDebate(c: Context, topic: String): Triple<String, String, String> {
        val j = postEndpoint(c, "/debate", JSONObject().put("query", topic))
        return Triple(
            j.optString("jarvis", "प्रैक्टिकल स्टेप से शुरुआत करें।"),
            j.optString("lisa", "क्रिएटिव और आसान तरीका बेहतर रहेगा।"),
            j.optString("verdict", j.optString("reply", "दोनों का संतुलन सबसे अच्छा है।"))
        )
    }

    suspend fun checkScam(c: Context, text: String): String =
        postEndpoint(c, "/scam-check", JSONObject().put("query", text)).optString("reply", quickLocalScamHint(text))

    suspend fun translate(c: Context, text: String, targetLang: String): String =
        postEndpoint(c, "/translate", JSONObject().put("query", text).put("target_lang", targetLang)).optString("reply", text)

    suspend fun viralKit(c: Context, topic: String): String =
        postEndpoint(c, "/viral-kit", JSONObject().put("query", topic)).optString("reply", "स्क्रिप्ट अभी तैयार नहीं हो सकी।")
}
