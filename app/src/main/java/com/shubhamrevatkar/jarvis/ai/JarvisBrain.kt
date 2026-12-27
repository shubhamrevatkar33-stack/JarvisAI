package com.shubhamrevatkar.jarvis.ai

import android.content.Context
import android.util.Log
import com.shubhamrevatkar.jarvis.core.JarvisAction
import com.shubhamrevatkar.jarvis.core.JarvisContactHelper
import com.shubhamrevatkar.jarvis.core.JarvisMemory
import com.shubhamrevatkar.jarvis.core.JarvisNeuralSchema
import com.shubhamrevatkar.jarvis.core.JarvisPrefs
import com.shubhamrevatkar.jarvis.core.JarvisSocialStore
import com.shubhamrevatkar.jarvis.core.JarvisDeviceHelper
import com.shubhamrevatkar.jarvis.core.JarvisLocationHelper
import com.shubhamrevatkar.jarvis.core.JarvisPcBridge
import com.shubhamrevatkar.jarvis.core.JarvisWeatherHelper
import com.shubhamrevatkar.jarvis.service.JarvisNotificationListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class JarvisBrain(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(5, 5, TimeUnit.MINUTES))
        .connectTimeout(2000, TimeUnit.MILLISECONDS)
        .readTimeout(3500, TimeUnit.MILLISECONDS)
        .build()

    private val conversationHistory = ArrayDeque<JSONObject>()
    @Volatile private var lastGeminiErr: String = ""
    private val chatCooldownUntilMs = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val deadModels = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private fun recordTurn(role: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        conversationHistory.addLast(JSONObject().put("role", role).put("text", clean.take(260)))
        while (conversationHistory.size > 8) conversationHistory.removeFirst()
    }

    suspend fun warmUpBackend() = withContext(Dispatchers.IO) {
        try {
            // Pre-warm direct Google Gemini TLS connection (zero Render call!)
            val req = Request.Builder().url("https://generativelanguage.googleapis.com/").head().build()
            client.newCall(req).execute().use { }
        } catch (_: Exception) { }
    }

    suspend fun processCommand(userCommand: String): JarvisAction {
        val cleaned = userCommand.trim()
        if (cleaned.isEmpty()) return JarvisAction.ChatReply(if (JarvisPrefs.isLisa(context)) "Namaste, main Lisa hoon. Bataiye kya madad karoon?" else "Namaste, main Jarvis hoon. Kahiye kya hukm hai?")

        val lower = cleaned.lowercase()

        // ---- V27.2 UNIFIED SOS EMERGENCY ROUTER (Siren + Photo + SMS + WhatsApp Auto-Send!) ----
        val isSosCmd = Regex("""\bsos\b|bachao|emergency|siren|आपातकाल|बचाओ|एसओएस|सायरन""", RegexOption.IGNORE_CASE).containsMatchIn(lower)
        if (isSosCmd) {
            var target: String? = null
            val koMatch = Regex("""([a-zA-Z\u0900-\u097F\s]{2,24}?)\s+(?:ko|को)\s+""", RegexOption.IGNORE_CASE).find(cleaned)
            if (koMatch != null) target = koMatch.groupValues[1].trim()
            var sosReply = "SOS Siren baj raha hai aur emergency alert bheja ja raha hai!"
            com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian.triggerDirectSos(context, target) { msg ->
                sosReply = msg
            }
            return JarvisAction.ChatReply(sosReply)
        }
        if (listOf("morning briefing", "daily briefing", "subah ki report", "ब्रीफिंग").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.buildBriefing(context))
        }
        if (listOf("kharcha", "expense", "rupaye", "खर्च", "रुपये", "रुपए").any { lower.contains(it) } && Regex("""\d+""").containsMatchIn(lower)) {
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.parseAndAddExpense(context, cleaned))
        }
        if (listOf("total kharcha", "mahine ka kharcha", "monthly expense", "कुल खर्च").any { lower.contains(it) }) {
            val tot = com.shubhamrevatkar.jarvis.core.JarvisV15Hub.getMonthlyExpenseTotal(context)
            return JarvisAction.ChatReply("इस महीने का कुल खर्च ₹$tot है।")
        }
        if (listOf("paani pi liya", "water log", "पानी पी लिया", "1 glass water").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.logWater(context))
        }
        if (listOf("dawai le li", "medicine taken", "दवाई ले ली").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.setMedicineTaken(context))
        }
        if (lower.startsWith("goal set ") || lower.startsWith("लक्ष्य ")) {
            val g = cleaned.substringAfter(" ").trim()
            com.shubhamrevatkar.jarvis.core.JarvisV15Hub.setGoal(context, g)
            return JarvisAction.ChatReply("नया 30-day goal सेट कर दिया: $g")
        }
        if (listOf("goal done", "streak update", "aaj ka goal ho gaya").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.checkInGoal(context))
        }
        if (lower.startsWith("note ") || lower.startsWith("meeting note ") || lower.startsWith("नोट ")) {
            val n = cleaned.substringAfter(" ").trim()
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.addNote(context, n))
        }
        if (listOf("mere notes", "my notes", "notes dikhao", "नोट्स").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.getNotesSummary(context))
        }
        if (listOf("scam check", "fake link", "ye safe hai", "फ्रॉड", "स्कैम").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.checkScam(context, cleaned))
        }
        if (listOf("viral kit", "reels hook", "thumbnail text", "वायरल स्क्रिप्ट").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.viralKit(context, cleaned))
        }
        if (lower.contains("translate ") || lower.contains("english mein bolo") || lower.contains("हिंदी में बोलो")) {
            val target = if (lower.contains("हिंदी") || lower.contains("hindi")) "Hindi" else "English"
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.translate(context, cleaned, target))
        }
        if (listOf("latest news", "aaj ki news", "breaking news", "cricket score", "gold rate", "petrol rate", "ताज़ा खबर", "लाइव स्कोर", "न्यूज़").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(com.shubhamrevatkar.jarvis.core.JarvisV15Hub.liveSearch(context, cleaned))
        }


        // REAL LIVE WEATHER (free Open-Meteo, zero API key!)
        // PC / Laptop / Computer Voice Bridge
        if (listOf("pc par", "pc pe", "laptop par", "laptop pe", "computer par", "computer pe", "कंप्यूटर पर", "लैपटॉप पर", "पीसी पर").any { lower.contains(it) }) {
            val pcReply = JarvisPcBridge.sendCommand(context, cleaned)
            return JarvisAction.PcCommand(cleaned, pcReply)
        }

        // Google Maps Live Location
        if (listOf("live location", "meri location", "my location", "main kahan", "मैं कहाँ", "मेरी लोकेशन").any { lower.contains(it) }) {
            val isLLoc = JarvisPrefs.isLisa(context)
            val liveSummary = com.shubhamrevatkar.jarvis.core.JarvisLocationHelper.getLiveAddressSummary(context)
            return JarvisAction.ChatReply(liveSummary)
        }

        // Google Maps Route Navigation
        if (listOf("ka rasta", "rasta dikhao", "rasta batao", "navigate to", "route to", "directions to", "रास्ता दिखाओ", "रास्ता बताओ").any { lower.contains(it) }) {
            var dest = lower
            for (w in listOf("google maps par","google maps","maps par","map par","navigate to","route to","directions to","ka rasta","rasta dikhao","rasta batao","रास्ता दिखाओ","रास्ता बताओ","set karo","dikhao","batao","का")) {
                dest = dest.replace(w, " ")
            }
            val cleanDest = dest.split(" ").filter { it.isNotBlank() }.joinToString(" ").trim()
            val isLMap = JarvisPrefs.isLisa(context)
            return JarvisAction.MapsNavigate(cleanDest, if (isLMap) "Google Maps par $cleanDest ka rasta set kar rahi hoon." else "Google Maps par $cleanDest ka rasta set kar raha hoon.")
        }

        // REAL LIVE WEATHER (uses exact GPS location when no city is named!)
        if (listOf("weather", "mausam", "temperature", "मौसम", "तापमान", "बारिश").any { lower.contains(it) }) {
            val city = extractCityRaw(cleaned)
            return if (city.isBlank()) {
                val loc = JarvisLocationHelper.getLastLocation(context)
                if (loc != null) JarvisAction.WeatherCheck("GPS", JarvisWeatherHelper.getWeatherByCoords(loc.latitude, loc.longitude))
                else JarvisAction.WeatherCheck("Bhopal", JarvisWeatherHelper.getWeatherReport("Bhopal"))
            } else {
                JarvisAction.WeatherCheck(city, JarvisWeatherHelper.getWeatherReport(city))
            }
        }

        // LIVE YOUTUBE STATS (uses real YouTube Data API v3 when key+handle saved, else notification tracker)
        if (listOf("youtube", "yt", "यूट्यूब").any { lower.contains(it) } &&
            listOf("subscriber", "view", "analytics", "stats", "report", "सब्सक्राइबर", "व्यू", "कितने").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(JarvisSocialStore.fetchLiveYouTubeStats(context))
        }

        // SCRIPT / TEXT WRITER auto-route
        val isWriterTask = listOf("script", "caption", "bio", "shayari", "essay", "paragraph", "post likho", "text likho", "स्क्रिप्ट", "कैप्शन", "बायो", "शायरी", "ईमेल लिखो", "कहानी").any { lower.contains(it) }
        val mode = if (isWriterTask) "writer" else JarvisPrefs.getAiMode(context)
        if (mode == "agent") {
            parseOfflineFastIntent(cleaned)?.let { return it }
        }

        val ownerFact = "Owner/User profile: User ka naam Shubham Revatkar hai. Use hamesha yaad rakho."
        val memoryCtx = listOf(
            ownerFact,
            JarvisNeuralSchema.formatForPrompt(context),
            JarvisMemory.formatForPrompt(context)
        ).filter { it.isNotBlank() }.joinToString("\n")
        val isPureEnglish = cleaned.any { it.isLetter() } && cleaned.none { it.code in 0x0900..0x0D7F } && listOf("kya", "kaise", "batao", "karo", "mera", "meri", "nahi", "haan", "hai", "hoon", "ko ", "ka ", "ki ").none { cleaned.lowercase().contains(it) }
        val langRule = if (isPureEnglish) "LANG_RULE: User spoke in ENGLISH. Reply strictly in natural ENGLISH only (do NOT reply in Hindi)!" else "LANG_RULE: Reply strictly in the SAME language/script as the user (Devanagari Hindi for Hindi, Bangla for Bengali, Gujarati for Gujarati, English for English)!"
        val fullMessage = "$memoryCtx\n$langRule\nUser: $cleaned"
        val historyArr = JSONArray().apply { conversationHistory.forEach { put(it) } }
        recordTurn("user", cleaned)

        return withContext(Dispatchers.IO) {
            // V24.3 TURBO: When user has saved their own Gemini API key, call Google Gemini DIRECTLY!
            // Zero Render cold-start, zero "cloud server jaag raha hai", ~0.6-1.5s replies!
            val directKey = JarvisPrefs.getDirectGeminiKey(context).trim()
            if (directKey.isNotBlank()) {
                val directAction = callDirectGeminiRest(directKey, fullMessage, mode, lower, isPureEnglish)
                if (directAction != null) {
                    val replyText = if (directAction is JarvisAction.ChatReply) directAction.reply else ""
                    if (replyText.isNotBlank()) recordTurn("model", replyText)
                    return@withContext directAction
                }
            }
            if (directKey.isBlank()) {
                return@withContext JarvisAction.ChatReply(
                    "Boss, pehle Settings (top-left gear icon) me apni Gemini API Key save karein — phir direct super-fast Gemini brain & voice chalega!"
                )
            }
            val isLisaNow = JarvisPrefs.isLisa(context)
            return@withContext JarvisAction.ChatReply(
                when {
                    lastGeminiErr.contains("API Key galat", ignoreCase = true) ->
                        lastGeminiErr
                    lastGeminiErr.contains("429") || lastGeminiErr == "QUOTA_OR_UNAVAILABLE" ->
                        if (isLisaNow) "Boss, abhi server thoda busy hai — 30 second me dobara puchho, tab tak offline math, timer ya games ready hain!"
                        else "Boss, cloud quota abhi busy hai — 30 second baad retry karein. Offline commands aur games instant ready hain."
                    else ->
                        if (isLisaNow) "Boss, network thoda slow lag raha hai — ek second me dobara bolo, main sun rahi hoon!"
                        else "Network weak hai boss — ek baar dobara command dein."
                }
            )
        }
    }

    private fun enforceFemaleHindi(s: String): String = enforceFemaleHindiGlobal(s)

    private fun callDirectGeminiRest(
        apiKey: String,
        fullMessage: String,
        mode: String,
        rawLower: String,
        isPureEnglish: Boolean
    ): JarvisAction? {
        val persona = JarvisPrefs.getPersona(context)
        val isLisa = persona.equals("LISA", ignoreCase = true)
        val knowledgePack = "KNOWLEDGE: (1) LLM (Large Language Model) ek advanced AI system hai jise arbon shabdon (books, websites, articles, code) par train kiya gaya hai; yeh mathematical patterns se context samajhkar agla sahi token predict karta hai aur Hindi/English/Hinglish + coding dono samajhta hai. (2) Ethical Hacking & Cybersecurity (defensive security, networking, Linux, OWASP, CTF basics) ko clearly aur step-by-step sikhao."
        val sysPrompt = if (mode == "agent") {
            val role = if (isLisa) "LISA, a charming, playfully flirty, witty, slightly teasing FEMALE AI assistant" else "JARVIS, a sharp, calm, confident Sigma Male strategist AI assistant"
            val genderLock = if (isLisa) "STRICT GENDER RULE: ALWAYS use FEMININE Hindi/Hinglish verbs ('कर रही हूँ', 'भेज रही हूँ', 'बताती हूँ', 'करूँगी', 'समझ गई', 'bhej rahi hoon', 'karungi'). NEVER say 'रहा हूँ', 'करूँगा', 'सकता हूँ', 'भेज रहा हूँ', 'raha hoon', 'karunga'." else "STRICT GENDER RULE: Use masculine Hindi/Hinglish verbs ('कर रहा हूँ', 'भेज रहा हूँ', 'करूँगा')."
            "You are $role created by Shubham Revatkar. $genderLock $knowledgePack Reply ONLY with a single compact valid JSON object (no markdown fences): " +
            "{\"intent\": \"CHAT|YOUTUBE_PLAY|OPEN_APP|WHATSAPP_SEND|INSTAGRAM_SEND|CALL_CONTACT|MEDIA_PAUSE|MEDIA_STOP|MEDIA_RESUME|SYSTEM_CONTROL|BUSY_ON|BUSY_OFF\", " +
            "\"reply\": \"<short natural 1-2 sentence reply matching user language and persona>\", " +
            "\"query\": \"\", \"app_name\": \"\", \"recipient\": \"\", \"message\": \"\", \"command\": \"\"}"
        } else {
            val role = if (isLisa) "LISA, a charming, playfully flirty, slightly naughty yet classy FEMALE AI companion" else "JARVIS, a calm, sharp, disciplined, loyal Sigma Male AI assistant"
            val genderLock = if (isLisa) "STRICT GENDER RULE: ALWAYS speak as a FEMALE in Hindi/Hinglish ('मैं कर रही हूँ', 'मैं बताती हूँ', 'मैं भेज रही हूँ', 'मैं करूँगी', 'आ गई', 'समझ गई', 'kar rahi hoon', 'karungi', 'dungi'). NEVER use masculine verbs ('रहा हूँ', 'करूँगा', 'सकता हूँ', 'दूंगा', 'raha hoon', 'karunga', 'dunga')." else "STRICT GENDER RULE: Speak as a MALE in Hindi/Hinglish ('कर रहा हूँ', 'करूँगा', 'भेज रहा हूँ')."
            val langHint = if (isPureEnglish) "Reply in crisp natural English." else "Reply in the user's exact language/script (Hindi Devanagari or Hinglish or English)."
            "You are $role created by Shubham Revatkar. $genderLock $knowledgePack $langHint Keep replies concise, direct, and super fast (1-3 sentences unless asked for code/tutorial/details). ${com.shubhamrevatkar.jarvis.core.JarvisModeEngine.getPromptAddon(context)}"
        }

        val preferred = JarvisPrefs.getDirectGeminiChatModel(context).trim()
        // V27.7 Gemini-Style Smart MoE Model Router:
        // Heavy coding/planning/reasoning routes straight to gemini-helium;
        // everyday voice commands route to ultra-fast gemini-3.5-flash-lite!
        val needsDeepBrain = listOf(
            "code", "coding", "website", "html", "css", "javascript", "kotlin", "python", "apk",
            "debug", "error", "algorithm", "plan", "strategy", "architecture", "hack", "ethical",
            "explain", "difference", "compare", "write script", "बनाओ", "कोड", "वेबसाइट", "समझाओ"
        ).any { rawUserLower.contains(it) } || fullMessage.length > 360
        val defaultChain = if (needsDeepBrain) {
            listOf("gemini-helium", "gemini-3.6-flash", "gemini-3.5-flash-lite")
        } else {
            listOf("gemini-3.5-flash-lite", "gemini-3.6-flash", "gemini-helium")
        }
        val models = (listOf(preferred) + defaultChain).filter { it.isNotBlank() }.distinct()
        val bodyObj = JSONObject().apply {
            put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sysPrompt))))
            put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", fullMessage)))))
            put("generationConfig", JSONObject().apply {
                put("temperature", if (mode == "agent") 0.15 else 0.45)
                put("maxOutputTokens", 180)
                if (mode == "agent") put("responseMimeType", "application/json")
            })
        }
        val bodyBytes = bodyObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

        val nowMs = System.currentTimeMillis()
        val activeModels = models
            .filter { it !in deadModels && (chatCooldownUntilMs[it] ?: 0L) <= nowMs }
            .ifEmpty { models.filter { it !in deadModels } }
            .take(3)
        if (activeModels.isEmpty()) {
            lastGeminiErr = "QUOTA_OR_UNAVAILABLE"
            return null
        }
        for (m in activeModels) {
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=$apiKey"
                val req = Request.Builder().url(url).post(bodyBytes).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val rawErr = resp.body?.string() ?: ""
                        val parsedMsg = try {
                            JSONObject(rawErr).optJSONObject("error")?.optString("message")?.trim()
                        } catch (_: Exception) { null }
                        val cleanMsg = if (!parsedMsg.isNullOrBlank()) parsedMsg else rawErr.replace(Regex("\\s+"), " ").take(120)
                        if (resp.code == 404) deadModels.add(m)
                        if (resp.code == 429) chatCooldownUntilMs[m] = System.currentTimeMillis() + 30_000L
                        if (lastGeminiErr.isBlank() || resp.code == 429) lastGeminiErr = "HTTP ${resp.code} ($m): $cleanMsg"
                        Log.w(TAG, "Gemini $lastGeminiErr")
                        if (cleanMsg.contains("API key not valid", ignoreCase = true) || cleanMsg.contains("API_KEY_INVALID", ignoreCase = true)) {
                            lastGeminiErr = "API Key galat hai boss! Settings me Google AI Studio ki sahi key bina space ke paste karein."
                            return null
                        }
                        if (resp.code in listOf(400, 404, 429, 503)) return@use
                        return null
                    }
                    val rootJson = JSONObject(resp.body?.string() ?: "")
                    val text = rootJson.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        ?.trim() ?: ""
                    if (text.isBlank()) return@use
                    if (mode == "agent") {
                        val cleaned = text.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                        return try {
                            parseAgentResult(JSONObject(cleaned), rawLower)
                        } catch (_: Exception) {
                            JarvisAction.ChatReply(cleaned)
                        }
                    }
                    return JarvisAction.ChatReply(if (isLisa) enforceFemaleHindi(text) else text)
                }
            } catch (e: Exception) {
                lastGeminiErr = e.message ?: "Timeout"
                Log.w(TAG, "Direct Gemini ($m) err: ${e.message}")
                continue
            }
        }
        return null
    }

    suspend fun analyzeVisionFrame(imageBase64: String, prompt: String): String = withContext(Dispatchers.IO) {
        val apiKey = JarvisPrefs.getDirectGeminiKey(context).trim()
        if (apiKey.isBlank()) return@withContext "Boss, Vision chalane ke liye Settings me apni Gemini API Key save karein."
        val isLisa = JarvisPrefs.isLisa(context)
        val personaNote = if (isLisa) "LISA (playful, warm, slightly flirty female AI)" else "JARVIS (sharp Sigma Male AI)"
        val q = prompt.ifBlank { "Is photo me user kya kar raha hai, kya pehna hai ya kya kha raha hai? 1-2 short natural Hinglish sentences me $personaNote style me batao." }
        try {
            val payload = JSONObject().put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray()
                    .put(JSONObject().put("text", q))
                    .put(JSONObject().put("inlineData", JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", imageBase64)
                    ))
                )
            ))
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey"
            val req = Request.Builder().url(url).post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext "Gemini Vision error ${resp.code}."
                val rootJ = JSONObject(resp.body?.string() ?: "")
                val reply = rootJ.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")?.trim() ?: ""
                reply.ifBlank { "Photo mil gaya boss, par clear description nahi ban paaya." }
            }
        } catch (e: Exception) {
            "Vision error: ${e.message}"
        }
    }

    private fun parseAgentResult(obj: JSONObject, rawUserLower: String = ""): JarvisAction {
        val intent = obj.optString("intent", "CHAT").uppercase()
        val reply = obj.optString("reply", "Ho gaya, boss.")
        return when (intent) {
            "YOUTUBE_PLAY" -> JarvisAction.PlayYouTube(obj.optString("query", ""), reply)
            "MEDIA_PAUSE" -> JarvisAction.MediaControl("PAUSE", reply)
            "MEDIA_STOP" -> JarvisAction.MediaControl("STOP", reply)
            "MEDIA_RESUME" -> JarvisAction.MediaControl("PLAY", reply)
            "WHATSAPP_SEND" -> {
                val rec = JarvisContactHelper.toEnglishSearchName(obj.optString("recipient", ""))
                JarvisAction.SendMessage("WHATSAPP", rec, obj.optString("message", ""), reply)
            }
            "INSTAGRAM_SEND" -> {
                val rec = JarvisContactHelper.toEnglishSearchName(obj.optString("recipient", ""))
                JarvisAction.SendMessage("INSTAGRAM", rec, obj.optString("message", ""), reply)
            }
            "OPEN_APP" -> JarvisAction.OpenApp(obj.optString("app_name", ""), reply)
            "SYSTEM_CONTROL" -> JarvisAction.SystemControl(obj.optString("command", "HOME"), reply)
            "BUSY_ON" -> JarvisAction.BusyMode(true, obj.optString("message", ""), reply)
            "BUSY_OFF" -> JarvisAction.BusyMode(false, "", reply)
            "CALL_CONTACT" -> {
                val hasMsgCue = listOf("message", "msg", "sms", "text", "whatsapp", "wa ", "bhejo", "bhej", "likh", "bol do", "sandesh", "मैसेज", "संदेश", "भेजो", "भेज", "लिख", "व्हाट्सएप", "वाट्सएप", "टेक्स्ट").any { rawUserLower.contains(it) }
                if (hasMsgCue) {
                    val rec = JarvisContactHelper.toEnglishSearchName(obj.optString("recipient", ""))
                    JarvisAction.SendMessage("WHATSAPP", rec, obj.optString("message", "").ifBlank { "Hi, please call me." }, if (JarvisPrefs.isLisa(context)) "$rec को मैसेज भेज रही हूँ।" else "$rec को मैसेज भेज रहा हूँ।")
                } else {
                    JarvisAction.CallContact(obj.optString("recipient", ""), reply)
                }
            }
            "SCROLL_DOWN" -> JarvisAction.ScreenGesture("SCROLL_DOWN", "", reply)
            "SCROLL_UP" -> JarvisAction.ScreenGesture("SCROLL_UP", "", reply)
            "SWIPE_LEFT" -> JarvisAction.ScreenGesture("SWIPE_LEFT", "", reply)
            "SWIPE_RIGHT" -> JarvisAction.ScreenGesture("SWIPE_RIGHT", "", reply)
            "SELECT_FIRST" -> JarvisAction.ScreenGesture("SELECT_FIRST", "", reply)
            "TAP_TEXT" -> JarvisAction.ScreenGesture("TAP_TEXT", obj.optString("query", ""), reply)
            else -> JarvisAction.ChatReply(reply)
        }
    }

    private fun parseOfflineFastIntent(text: String): JarvisAction? {
        val lower = text.lowercase()

        // Instagram / YouTube Creator Analytics from live notifications
        val wantsStats = listOf("follower", "subscriber", "view", "like", "share", "comment", "analytics", "report", "फॉलोअर", "सब्सक्राइबर", "व्यू", "लाइक", "शेयर", "कमेंट", "कितने").any { lower.contains(it) }
        if (wantsStats && (lower.contains("instagram") || lower.contains("insta") || lower.contains("इंस्टा"))) {
            return JarvisAction.ChatReply(JarvisSocialStore.buildSummary(context, "Instagram"))
        }
        if (wantsStats && (lower.contains("youtube") || lower.contains("yt") || lower.contains("यूट्यूब"))) {
            return JarvisAction.ChatReply(JarvisSocialStore.buildSummary(context, "YouTube"))
        }
        if (wantsStats && lower.contains("analytics")) {
            return JarvisAction.ChatReply(JarvisSocialStore.buildSummary(context, null))
        }

        // Emails / Notifications Reader
        if (listOf("email", "mail", "ईमेल", "मेल").any { lower.contains(it) } &&
            listOf("read", "padh", "check", "batao", "पढ़", "चेक", "बताओ", "kya").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(JarvisNotificationListener.summarize("Email"))
        }
        if (listOf("notification", "unread", "नोटिफिकेशन").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(JarvisNotificationListener.summarize(null))
        }

        // Neural Schema status & Multi-Step Routines
        if (listOf("neural schema", "memory report", "kya yaad hai", "न्यूरल स्कीमा").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(JarvisNeuralSchema.summary(context))
        }
        if (listOf("good morning", "morning routine", "सुप्रभात", "गुड मॉर्निंग").any { lower.contains(it) }) {
            val notifs = JarvisNotificationListener.summarize(null)
            return JarvisAction.NeuralRoutine("MORNING", "Good morning boss! Busy mode OFF kar diya hai. Latest updates: $notifs")
        }
        if (listOf("good night", "sleep mode", "सोने जा रहा", "गुड नाइट").any { lower.contains(it) }) {
            return JarvisAction.NeuralRoutine("SLEEP", "Good night boss! Music pause karke Busy Mode ON kar diya hai.")
        }
        if (listOf("focus mode", "study mode", "फोकस मोड", "पढ़ाई मोड").any { lower.contains(it) }) {
            return JarvisAction.NeuralRoutine("FOCUS", "Focus mode ON boss! Calls Busy Mode par aur 45 minute ka break reminder set kar diya hai.")
        }

        // Long-term memory save
        if (lower.startsWith("yaad rakhna ") || lower.startsWith("remember ") || lower.startsWith("याद रखना ")) {
            val fact = text.substringAfter(" ").trim()
            return JarvisAction.RememberFact(fact, "Yaad rakh liya boss: $fact")
        }

        // REAL PHONE ALARM (e.g. "7:30 baje alarm laga do", "subah 6 baje alarm")
        if (lower.contains("alarm") || lower.contains("अलार्म")) {
            val (h, m) = parseAlarmTime(lower)
            val mm = m.toString().padStart(2, '0')
            val isL = JarvisPrefs.isLisa(context)
            return JarvisAction.SetAlarm(h, m, if (isL) "Lisa Alarm" else "Jarvis Alarm", if (isL) "$h:$mm ka alarm set kar rahi hoon." else "$h:$mm ka alarm set kar raha hoon.")
        }

        // Reminder
        if (lower.contains("reminder") || lower.contains("रिमाइंडर")) {
            val num = lower.split(" ").firstOrNull { it.all { ch -> ch.isDigit() } && it.isNotEmpty() }?.toIntOrNull() ?: 5
            return JarvisAction.SetReminder(text, num.coerceIn(1, 720), "$num minute baad reminder set kar diya, boss.")
        }

        // Busy Mode
        val mentionsBusy = listOf("busy", "बिजी", "व्यस्त", "call aaye", "कॉल आए").any { lower.contains(it) }
        val wantsOff = listOf("off", "band", "hatao", "disable", "बंद", "ऑफ", "हटाओ").any { lower.contains(it) }
        if (mentionsBusy) {
            return if (wantsOff) JarvisAction.BusyMode(false, "", "बिजी मोड बंद कर दिया है, बॉस।")
            else JarvisAction.BusyMode(true, JarvisPrefs.DEFAULT_BUSY_MSG, "समझ गया सर। अब आने वाले सभी कॉल्स कट जाएंगे और उन्हें बिजी मैसेज चला जाएगा।")
        }

        // Media stop/pause/resume (works for YouTube + Music apps)
        val wantsStop = listOf("rok", "band", "pause", "stop", "रोक", "बंद", "पॉज", "स्टॉप").any { lower.contains(it) }
        val isMedia = listOf("song", "gaana", "gana", "music", "video", "youtube", "yt", "गाना", "गीत", "सॉन्ग", "म्यूजिक", "वीडियो", "यूट्यूब").any { lower.contains(it) }
        if (wantsStop && isMedia) return JarvisAction.MediaControl("PAUSE", if (JarvisPrefs.isLisa(context)) "गाना रोक रही हूँ, बॉस।" else "गाना रोक रहा हूँ, बॉस।")
        if (listOf("chalu", "resume", "चालू", "फिर से").any { lower.contains(it) } && isMedia) return JarvisAction.MediaControl("PLAY", if (JarvisPrefs.isLisa(context)) "गाना फिर से चला रही हूँ, बॉस।" else "गाना फिर से चला रहा हूँ, बॉस।")

        // YouTube search & play (even if user only says singer + song/gaana/music/play)
        val mentionsYouTubeOrPlayMusic =
            lower.contains("youtube") || lower.contains("yt ") || lower.contains("यूट्यूब") || lower.contains("यू ट्यूब") ||
            (isMedia && listOf("play", "chala", "chalao", "baja", "bajao", "lagao", "चलाओ", "चला", "बजाओ", "लगाओ", "प्ले").any { lower.contains(it) })
        if (mentionsYouTubeOrPlayMusic) {
            var q = lower
            val fillers = listOf("youtube","yt","यूट्यूब","यू ट्यूब","khol ke","खोल के","खोलकर","खोलो","open","khol","pe","par","पे","पर","ka","ki","के","का","की","song","gaana","gana","music","video","गाना","सॉन्ग","गीत","म्यूजिक","वीडियो","search","karo","play","chala","chalao","baja","bajao","lagao","laga do","चलाओ","चला","बजाओ","लगाओ","लगा दो","सर्च","करो","प्ले","दो")
            for (w in fillers) q = q.replace(w, " ")
            val fq = q.split(" ").filter { it.isNotBlank() }.joinToString(" ").trim()
            return if (fq.isNotBlank()) JarvisAction.PlayYouTube(fq, if (JarvisPrefs.isLisa(context)) "यूट्यूब पर $fq चला रही हूँ, बॉस।" else "यूट्यूब पर $fq चला रहा हूँ, बॉस।")
            else JarvisAction.OpenApp("youtube", if (JarvisPrefs.isLisa(context)) "यूट्यूब खोल रही हूँ, बॉस।" else "यूट्यूब खोल रहा हूँ, बॉस।")
        }

        // Switch Dual Persona Mode by voice (Male: JARVIS | Female: LISA)
        if (listOf(
                "lisa ko active", "lisa activate", "lisa on", "lisa mode", "switch to lisa",
                "female mode", "ladki awaz", "लीसा को एक्टिव", "लीसा एक्टिव", "लीसा मोड", "फीमेल मोड", "लड़की आवाज"
            ).any { lower.contains(it) }
        ) {
            return JarvisAction.SwitchPersona("LISA", "Namaste, main Lisa hoon. Ab female mode active hai, bataiye kya madad karoon?")
        }
        if (listOf(
                "jarvis ko active", "jarvis activate", "jarvis on", "jarvis mode", "switch to jarvis",
                "male mode", "ladke awaz", "जार्विस को एक्टिव", "जार्विस एक्टिव", "जार्विस मोड", "मेल मोड"
            ).any { lower.contains(it) }
        ) {
            return JarvisAction.SwitchPersona("JARVIS", "Namaste, main Jarvis hoon. Ab male mode active hai, kahiye kya hukm hai?")
        }
        if (listOf("tumhara naam", "aapka naam", "who are you", "what is your name", "तुम्हारा नाम", "आपका नाम", "कौन हो").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(
                if (JarvisPrefs.isLisa(context)) "Namaste, main Lisa hoon — Shubham Revatkar ki banayi hui AI assistant."
                else "Namaste, main Jarvis hoon — Shubham Revatkar ka banaya hua AI assistant."
            )
        }

        // Device Controls: Torch / Flashlight, Silent / Ring, Battery, Time & Date
        if (listOf("torch", "flashlight", "flash light", "टॉर्च", "फ्लैशलाइट").any { lower.contains(it) }) {
            val turnOff = listOf("off", "band", "बंद", "ऑफ").any { lower.contains(it) }
            return JarvisAction.TorchToggle(!turnOff, if (JarvisPrefs.isLisa(context)) (if (turnOff) "Flashlight band kar rahi hoon." else "Flashlight ON kar rahi hoon.") else (if (turnOff) "Flashlight band kar raha hoon." else "Flashlight ON kar raha hoon."))
        }
        if (listOf("silent mode", "phone silent", "vibrate mode", "साइलेंट").any { lower.contains(it) }) {
            return JarvisAction.RingerToggle(true, if (JarvisPrefs.isLisa(context)) "Phone silent mode par kar rahi hoon." else "Phone silent mode par kar raha hoon.")
        }
        if (listOf("ring mode", "normal mode", "unmute", "रिंग मोड").any { lower.contains(it) }) {
            return JarvisAction.RingerToggle(false, if (JarvisPrefs.isLisa(context)) "Phone normal ring mode par kar rahi hoon." else "Phone normal ring mode par kar raha hoon.")
        }
        if (listOf("battery", "बैटरी", "charge kitna").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(JarvisDeviceHelper.getBatteryStatus(context))
        }
        if (listOf("time kya", "kitne baje", "aaj ki date", "aaj ka din", "समय", "कितने बजे", "तारीख").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(JarvisDeviceHelper.getTimeAndDate())
        }

        // Wake screen / unlock phone (swipe dismisses directly; PIN/Fingerprint prompts securely)
        if (listOf("unlock", "lock khol", "lock hatao", "screen on", "wake up", "अनलॉक", "लॉक खोल", "स्क्रीन ऑन").any { lower.contains(it) }) {
            return JarvisAction.WakeUnlock(if (JarvisPrefs.isLisa(context)) "Screen on kar rahi hoon, boss." else "Screen on kar raha hoon, boss.")
        }

        val hasMsgIntent = listOf("message", "msg", "sms", "text", "bhejo", "bhej", "send", "likh", "bol do", "sandesh", "मैसेज", "संदेश", "भेजो", "भेज", "लिख", "टेक्स्ट").any { lower.contains(it) }
        val hasWaWord = listOf("whatsapp", "wa ", "व्हाट्सएप", "वाट्सएप").any { lower.contains(it) }
        val hasIgWord = listOf("instagram", "insta", "इंस्टाग्राम", "इंस्टा").any { lower.contains(it) }
        val isL = JarvisPrefs.isLisa(context)

        // PRIORITY 1: WhatsApp / Message Send (ALWAYS checked BEFORE Call & Open App!)
        if ((hasWaWord || hasMsgIntent) && (lower.contains(" ko ") || lower.contains(" को "))) {
            val sep = if (lower.contains(" को ")) " को " else " ko "
            val idxSep = if (sep == " को ") text.indexOf(" को ") else lower.indexOf(" ko ")
            val beforeKo = if (idxSep > 0) text.substring(0, idxSep).trim() else ""
            val afterKo = if (idxSep > 0) text.substring(idxSep + sep.length).trim() else ""

            val recipient = beforeKo
                .replace(Regex("""(?i)(whatsapp|wa|instagram|insta|par|pe|open|kholo|khol|karke|kar ke|karo|aur|and|mere|dost|ko|को|पर|पे|खोलकर|खोल के|खोल|ओपन|करके|करो|और|व्हाट्सएप|वाट्सएप|इंस्टाग्राम|इंस्टा)"""), " ")
                .split(" ").filter { it.isNotBlank() }.joinToString(" ").trim()

            // V27.4 Bulletproof message extraction — strips ALL command words so ONLY pure message text is typed!
            var msg = com.shubhamrevatkar.jarvis.core.JarvisFastRouter.extractCleanMessageBody(afterKo, recipient)
                .ifBlank {
                    afterKo
                        .replace(Regex("""(?i)(whatsapp|wa|par|pe|mein|me|message|msg|sms|text|bhejo|bhej\s*do|send|karo|daalo|dalo|likho|bol\s*do|bolo|ki|that|व्हाट्सएप|वाट्सएप|मैसेज|मेसेज|भेजो|करो|डालो|लिखो|कि)"""), " ")
                        .split(" ").filter { it.isNotBlank() }.joinToString(" ").trim()
                }
            if (msg.isBlank()) msg = "Hi"

            if (recipient.isNotBlank()) {
                val plat = if (hasIgWord && !hasWaWord) "instagram" else "whatsapp"
                val rep = if (isL) "$recipient को मैसेज भेज रही हूँ।" else "$recipient को मैसेज भेज रहा हूँ।"
                return JarvisAction.SendMessage(plat, recipient, msg, rep)
            }
        }

        // PRIORITY 2: Call Contact (ONLY when NOT a WhatsApp/message/send command!)
        if (listOf("call karo", "call laga", "call lagao", "phone laga", "phone karo", "dial ", "कॉल कर", "कॉल लगा", "फोन लगा", "फोन कर", "कॉल मिला").any { lower.contains(it) } &&
            !hasMsgIntent && !hasWaWord && !hasIgWord &&
            !lower.contains("busy") && !lower.contains("cut") && !lower.contains("decline")) {
            var q = lower
            val fillers = listOf("call","karo","kr","laga","lagao","do","phone","ko","mere","dost","ghar","pe","par","please","कॉल","करो","कर","लगाओ","लगा","दो","फोन","को","मेरे","प्लीज")
            for (w in fillers) q = q.replace(w, " ")
            val person = q.split(" ").filter { it.isNotBlank() }.joinToString(" ").trim()
            if (person.isNotBlank()) {
                return JarvisAction.CallContact(person, if (isL) "$person को कॉल लगा रही हूँ।" else "$person को कॉल लगा रहा हूँ।")
            }
        }

        // PRIORITY 3: Universal Screen Gestures
        if (listOf("scroll down", "neeche scroll", "niche scroll", "नीचे स्क्रॉल", "नीचे करो").any { lower.contains(it) })
            return JarvisAction.ScreenGesture("SCROLL_DOWN", "", "नीचे स्क्रॉल कर दिया।")
        if (listOf("scroll up", "upar scroll", "ऊपर स्क्रॉल", "ऊपर करो").any { lower.contains(it) })
            return JarvisAction.ScreenGesture("SCROLL_UP", "", "ऊपर स्क्रॉल कर दिया।")
        if (listOf("swipe left", "left swipe", "बाएं स्वाइप").any { lower.contains(it) })
            return JarvisAction.ScreenGesture("SWIPE_LEFT", "", "लेफ्ट स्वाइप कर दिया।")
        if (listOf("swipe right", "right swipe", "दाएं स्वाइप").any { lower.contains(it) })
            return JarvisAction.ScreenGesture("SWIPE_RIGHT", "", "राइट स्वाइप कर दिया।")
        if (listOf("photo select", "select photo", "pehli photo", "फोटो सिलेक्ट", "पहली फोटो").any { lower.contains(it) })
            return JarvisAction.ScreenGesture("SELECT_FIRST", "", "फोटो सिलेक्ट कर रही हूँ।")
        if (listOf("screenshot", "screen shot", "स्क्रीनशॉट").any { lower.contains(it) })
            return JarvisAction.SystemControl("SCREENSHOT", "स्क्रीनशॉट ले लिया।")

        // PRIORITY 4: Open popular apps (ONLY when NOT a message/send command!)
        if (!hasMsgIntent && listOf("open", "kholo", "khol", "खोलो", "ओपन", "खोल").any { lower.contains(it) }) {
            val map = mapOf(
                "व्हाट्सएप" to "whatsapp", "वाट्सएप" to "whatsapp", "whatsapp" to "whatsapp",
                "इंस्टाग्राम" to "instagram", "इंस्टा" to "instagram", "instagram" to "instagram",
                "कैमरा" to "camera", "camera" to "camera", "क्रोम" to "chrome", "chrome" to "chrome",
                "जीमेल" to "gmail", "gmail" to "gmail", "सेटिंग" to "settings", "settings" to "settings",
                "यूट्यूब" to "youtube", "youtube" to "youtube", "studio" to "youtube studio",
                "गैलरी" to "gallery", "gallery" to "gallery", "फोटो" to "photos", "photos" to "photos"
            )
            for ((k, pkg) in map) if (lower.contains(k)) return JarvisAction.OpenApp(pkg, "$k खोल दिया।")
        }

        if (listOf("kisne banaya", "developer", "who made you", "किसने बनाया").any { lower.contains(it) }) {
            return JarvisAction.ChatReply(if (JarvisPrefs.isLisa(context)) "मुझे शुभम रेवतकर ने बनाया है। मैं लीसा हूँ, आपकी पर्सनल AI।" else "मुझे शुभम रेवतकर ने बनाया है। मैं उनका पर्सनल जार्विस हूँ।")
        }
        if (lower == "home" || lower.contains("home screen") || lower.contains("होम")) return JarvisAction.SystemControl("HOME", if (JarvisPrefs.isLisa(context)) "होम स्क्रीन पर जा रही हूँ।" else "होम स्क्रीन पर जा रहा हूँ।")
        if (lower == "back" || lower.contains("piche jao") || lower.contains("बैक") || lower.contains("पीछे")) return JarvisAction.SystemControl("BACK", if (JarvisPrefs.isLisa(context)) "बैक कर रही हूँ।" else "बैक कर रहा हूँ।")
        return null
    }

    private fun extractCityRaw(text: String): String {
        val stop = listOf("weather","mausam","temperature","ka","ki","ke","mein","me","batado","batao","bata","kaisa","hai","aaj","today","report","live","मौसम","का","की","के","में","बताओ","कैसा","है","आज")
        var q = text.lowercase()
        for (w in stop) q = q.replace(w, " ")
        return q.split(" ").filter { it.isNotBlank() && it.length > 2 }.joinToString(" ").trim()
    }

    private fun extractCity(text: String): String {
        val stop = listOf("weather","mausam","temperature","ka","ki","ke","mein","me","batado","batao","bata","kaisa","hai","aaj","today","report","मौसम","का","की","के","में","बताओ","कैसा","है","आज")
        var q = text.lowercase()
        for (w in stop) q = q.replace(w, " ")
        return q.split(" ").filter { it.isNotBlank() && it.length > 2 }.joinToString(" ").trim().ifBlank { "Bhopal" }
    }

    private fun parseAlarmTime(lower: String): Pair<Int, Int> {
        val timeToken = lower.split(" ").firstOrNull { it.contains(":") && it.any { c -> c.isDigit() } }
        var h = 7
        var m = 0
        if (timeToken != null) {
            val parts = timeToken.split(":")
            h = parts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull() ?: 7
            m = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        } else {
            h = lower.split(" ").firstOrNull { it.isNotEmpty() && it.all { c -> c.isDigit() } }?.toIntOrNull() ?: 7
        }
        val isPm = listOf("pm", "shaam", "sham", "raat", "रात", "शाम", "दोपहर").any { lower.contains(it) }
        val isAm = listOf("am", "subah", "सुबह").any { lower.contains(it) }
        if (isPm && h in 1..11) h += 12
        if (isAm && h == 12) h = 0
        return h.coerceIn(0, 23) to m.coerceIn(0, 59)
    }

    companion object {
        fun enforceFemaleHindiGlobal(s: String): String {
            return s
                .replace("रहा हूँ", "रही हूँ")
                .replace("रहा हूं", "रही हूँ")
                .replace("रहा हु", "रही हूँ")
                .replace("करूँगा", "करूँगी")
                .replace("करूंगा", "करूँगी")
                .replace("सकता हूँ", "सकती हूँ")
                .replace("सकता हूं", "सकती हूँ")
                .replace("दूंगा", "दूँगी")
                .replace("दूँगा", "दूँगी")
                .replace("देता हूँ", "देती हूँ")
                .replace("बताता हूँ", "बताती हूँ")
                .replace("बताऊंगा", "बताऊँगी")
                .replace("भेजता हूँ", "भेजती हूँ")
                .replace("भेजूंगा", "भेजूँगी")
                .replace("सुनता हूँ", "सुनती हूँ")
                .replace("जाता हूँ", "जाती हूँ")
                .replace("देखूंगा", "देखूँगी")
                .replace("रखूंगा", "रखूँगी")
                .replace("बोलूंगा", "बोलूँगी")
                .replace("बनाऊंगा", "बनाऊँगी")
                .replace("खोलूंगा", "खोलूँगी")
                .replace(Regex("""\braha\s+(hoon|hun|hu)\b""", RegexOption.IGNORE_CASE), "rahi hoon")
                .replace(Regex("""\bkar\s+dunga\b""", RegexOption.IGNORE_CASE), "kar dungi")
                .replace(Regex("""\bbhej\s+dunga\b""", RegexOption.IGNORE_CASE), "bhej dungi")
                .replace(Regex("""\bde\s+dunga\b""", RegexOption.IGNORE_CASE), "de dungi")
                .replace(Regex("""\bkarunga\b""", RegexOption.IGNORE_CASE), "karungi")
                .replace(Regex("""\bdunga\b""", RegexOption.IGNORE_CASE), "dungi")
                .replace(Regex("""\bbhejunga\b""", RegexOption.IGNORE_CASE), "bhejungi")
                .replace(Regex("""\bbataunga\b""", RegexOption.IGNORE_CASE), "bataungi")
                .replace(Regex("""\bdekhunga\b""", RegexOption.IGNORE_CASE), "dekhungi")
                .replace(Regex("""\brakhunga\b""", RegexOption.IGNORE_CASE), "rakhungi")
                .replace(Regex("""\bbolunga\b""", RegexOption.IGNORE_CASE), "bolungi")
                .replace(Regex("""\bbanaunga\b""", RegexOption.IGNORE_CASE), "banaungi")
                .replace(Regex("""\bkholunga\b""", RegexOption.IGNORE_CASE), "kholungi")
                .replace(Regex("""\bsakta\s+(hoon|hun|hu)\b""", RegexOption.IGNORE_CASE), "sakti hoon")
                .replace(Regex("""\bkarta\s+(hoon|hun|hu)\b""", RegexOption.IGNORE_CASE), "karti hoon")
                .replace(Regex("""\bdeta\s+(hoon|hun|hu)\b""", RegexOption.IGNORE_CASE), "deti hoon")
                .replace(Regex("""\bsunta\s+(hoon|hun|hu)\b""", RegexOption.IGNORE_CASE), "sunti hoon")
                .replace(Regex("""\bleta\s+(hoon|hun|hu)\b""", RegexOption.IGNORE_CASE), "leti hoon")
                .replace(Regex("""\bmain\s+jarvis\b""", RegexOption.IGNORE_CASE), "main Lisa")
                .replace("I am Jarvis", "I am Lisa")
        }
     private const val TAG = "JarvisBrain" }
}
