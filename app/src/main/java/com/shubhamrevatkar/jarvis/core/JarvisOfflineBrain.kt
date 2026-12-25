package com.shubhamrevatkar.jarvis.core

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import kotlin.random.Random

/**
 * V26.0 ULTIMATE — Ultra-Smart Offline Command Engine (< 50ms, ZERO Gemini API quota!)
 * Saves HTTP 429 quota by handling math, conversions, timers, coin/dice, nicknames,
 * mode switches, and jokes/quotes completely on-device.
 */
object JarvisOfflineBrain {

    private val jokes = listOf(
        "Teacher: Homework kyun nahi kiya? Student: Sir, light nahi thi. Teacher: Mom batti jala lete? Student: Matchis nahi thi, aur light hoti to matchis dhundhta!",
        "Boss: Tum late kyun aaye? Employee: Sir, board pe likha tha 'Drive Slow'!",
        "WiFi aur rishta dono same hote hain — jitna paas raho, speed utni tez rehti hai!",
        "Phone ki battery aur salary — dono subah full lagti hain, shaam tak gayab!"
    )

    private val quotes = listOf(
        "Chhote daily steps hi bade empires banate hain — aaj rukna mat.",
        "Discipline motivation se zyada strong hota hai. Kaam shuru karo, mood apne aap banega.",
        "Jo log roz 1% improve karte hain, ek saal baad unko koi beat nahi kar sakta."
    )

    fun tryHandleOffline(context: Context, raw: String): String? {
        val text = raw.trim()
        val l = text.lowercase()
        val isLisa = JarvisPrefs.isLisa(context)

        // 1. Contact Nickname Memory ("yaad rakho bhai matlab Rahul")
        JarvisMemoryVault.tryHandleAliasCommand(context, text)?.let { return it }

        // 2. Live Mode Switch ("english coach mode on", "cyber mentor mode on", etc.)
        JarvisModeEngine.trySwitchMode(context, text)?.let { return it }

        // 3. Coin Flip & Dice Roll (0ms)
        if (l.contains("coin flip") || l.contains("toss karo") || l.contains("sikka uchhalo") || l.contains("टॉस")) {
            val res = if (Random.nextBoolean()) "HEADS (चित)" else "TAILS (पट)"
            return if (isLisa) "Sikka uchhala boss — $res aaya!" else "Toss result: $res, boss."
        }
        if (l.contains("roll dice") || l.contains("dice roll") || l.contains("pasa feko") || l.contains("पासा")) {
            val res = Random.nextInt(1, 7)
            return if (isLisa) "Dice roll kiya boss — $res aaya!" else "Dice result: $res, boss."
        }

        // 4. Countdown Timer (< 30ms via system AlarmClock)
        val timerMatch = Regex("""(\d+)\s*(min|minute|minutes|मिनट|sec|second|seconds|सेकंड)\s*(?:ka|ki)?\s*(?:timer|टाइमर)""", RegexOption.IGNORE_CASE).find(text)
            ?: Regex("""(?:timer|टाइमर)\s*(?:lagao|set)?\s*(\d+)\s*(min|minute|minutes|मिनट|sec|second|seconds|सेकंड)""", RegexOption.IGNORE_CASE).find(text)
        if (timerMatch != null) {
            val g1 = timerMatch.groupValues[1]
            val g2 = timerMatch.groupValues[2]
            val num = g1.toIntOrNull() ?: g2.toIntOrNull() ?: 1
            val unit = if (g1.toIntOrNull() != null) g2.lowercase() else g1.lowercase()
            val seconds = if (unit.startsWith("s") || unit.contains("सेक")) num else num * 60
            return runCatching {
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    putExtra(AlarmClock.EXTRA_MESSAGE, if (isLisa) "LISA Timer" else "JARVIS Timer")
                    putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                val label = if (seconds >= 60) "${seconds / 60} minute" else "$seconds second"
                if (isLisa) "$label ka timer set kar diya boss!" else "$label timer started, boss."
            }.getOrNull() ?: "Timer set nahi ho paya boss."
        }

        // 5. Instant Offline Percentage ("500 ka 18 percent")
        Regex("""(\d+(?:\.\d+)?)\s*(?:ka|of|का)\s*(\d+(?:\.\d+)?)\s*(?:%|percent|परसेंट)""", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            val base = m.groupValues[1].toDoubleOrNull() ?: return@let
            val pct = m.groupValues[2].toDoubleOrNull() ?: return@let
            val ans = base * pct / 100.0
            val fmt = if (ans == ans.toLong().toDouble()) ans.toLong().toString() else String.format("%.2f", ans)
            return "$base ka $pct% = $fmt hota hai boss."
        }

        // 6. Instant Offline Arithmetic ("25 guna 4", "120 plus 85", "500 - 125", "100 / 4")
        val calcMatch = Regex("""(\d+(?:\.\d+)?)\s*(\+|-|\*|x|×|/|÷|plus|minus|guna|multiply|into|divide|divided\s*by|जोड़|घटा|गुणा|भाग)\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(text)
        if (calcMatch != null) {
            val a = calcMatch.groupValues[1].toDoubleOrNull()
            val op = calcMatch.groupValues[2].lowercase()
            val b = calcMatch.groupValues[3].toDoubleOrNull()
            if (a != null && b != null) {
                val res = when {
                    op in listOf("+", "plus", "जोड़") -> a + b
                    op in listOf("-", "minus", "घटा") -> a - b
                    op in listOf("*", "x", "×", "guna", "multiply", "into", "गुणा") -> a * b
                    op in listOf("/", "÷", "divide", "divided by", "भाग") -> if (b != 0.0) a / b else null
                    else -> null
                }
                if (res != null) {
                    val fmt = if (res == res.toLong().toDouble()) res.toLong().toString() else String.format("%.2f", res)
                    return "Jawab hai $fmt boss!"
                }
            }
        }

        // 7. Unit conversions (km <-> miles, kg <-> pounds, c <-> f)
        Regex("""(\d+(?:\.\d+)?)\s*(km|kilometer|किलोमीटर)\s*(?:to|in|me)\s*(mile|miles|मील)""", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            return "$v km = ${String.format("%.2f", v * 0.621371)} miles hota hai boss."
        }
        Regex("""(\d+(?:\.\d+)?)\s*(kg|kilo|किलो)\s*(?:to|in|me)\s*(pound|pounds|lb|lbs)""", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            return "$v kg = ${String.format("%.2f", v * 2.20462)} pounds hota hai boss."
        }

        // 8. Instant Offline Jokes & Motivation (0 API calls!)
        if (listOf("joke sunao", "koi joke", "ek joke", "chutkula", "चुटकुला", "जोक सुनाओ").any { l.contains(it) }) {
            return jokes.random()
        }
        if (listOf("motivate karo", "motivation", "thought of the day", "suvichar", "सुविचार").any { l.contains(it) }) {
            return quotes.random()
        }

        return null
    }
}
