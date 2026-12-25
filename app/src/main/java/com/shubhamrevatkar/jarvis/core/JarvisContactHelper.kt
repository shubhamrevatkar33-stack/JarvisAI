package com.shubhamrevatkar.jarvis.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

data class ResolvedContact(
    val displayName: String,
    val phoneDigits: String
)

object JarvisContactHelper {

    private val devanagariConsonants = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'श' to "sh",
        'ष' to "sh", 'स' to "s", 'ह' to "h", 'ळ' to "l",
        'क़' to "q", 'ख़' to "kh", 'ग़' to "g", 'ज़' to "z", 'ड़' to "r", 'ढ़' to "rh", 'फ़' to "f"
    )

    private val devanagariVowels = mapOf(
        'अ' to "a", 'आ' to "a", 'इ' to "i", 'ई' to "i", 'उ' to "u", 'ऊ' to "u",
        'ऋ' to "ri", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au"
    )

    private val devanagariMatras = mapOf(
        'ा' to "a", 'ि' to "i", 'ी' to "i", 'ु' to "u", 'ू' to "u",
        'ृ' to "ri", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au",
        'ं' to "n", 'ँ' to "n", 'ः' to "h"
    )

    private val commonHindiNames = mapOf(
        "चिरायु" to "chirayu",
        "भाई" to "bhai",
        "मम्मी" to "mummy",
        "माँ" to "maa",
        "पापा" to "papa",
        "भैया" to "bhaiya",
        "दीदी" to "didi",
        "दोस्त" to "dost",
        "सर" to "sir",
        "शुभम" to "shubham",
        "राहुल" to "rahul",
        "अमित" to "amit",
        "रोहित" to "rohit",
        "विकास" to "vikas",
        "आकाश" to "akash",
        "प्रिया" to "priya",
        "नेहा" to "neha",
        "पूजा" to "pooja",
        "अर्जुन" to "arjun",
        "विवेक" to "vivek",
        "सौरभ" to "saurabh",
        "मोहित" to "mohit",
        "अंकित" to "ankit",
        "संजय" to "sanjay",
        "दीपक" to "deepak",
        "सुनील" to "sunil",
        "अनिल" to "anil",
        "विजय" to "vijay",
        "अजय" to "ajay"
    )

    fun containsDevanagari(text: String): Boolean =
        text.any { it in '\u0900'..'\u097F' }

    fun toEnglishSearchName(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return ""
        if (!containsDevanagari(cleaned)) return cleaned

        val words = cleaned.split(" ").filter { it.isNotBlank() }
        return words.joinToString(" ") { w ->
            commonHindiNames[w] ?: transliterateWord(w)
        }.trim()
    }

    private fun transliterateWord(word: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < word.length) {
            val ch = word[i]
            val next = if (i + 1 < word.length) word[i + 1] else '\u0000'
            when {
                devanagariVowels.containsKey(ch) -> sb.append(devanagariVowels[ch])
                devanagariConsonants.containsKey(ch) -> {
                    sb.append(devanagariConsonants[ch])
                    if (next == '्') {
                        i++ // skip virama (halant)
                    } else if (devanagariMatras.containsKey(next)) {
                        sb.append(devanagariMatras[next])
                        i++
                    } else if (i < word.length - 1) {
                        sb.append("a")
                    }
                }
                devanagariMatras.containsKey(ch) -> sb.append(devanagariMatras[ch])
                ch == '्' || ch == '़' -> Unit
                else -> sb.append(ch)
            }
            i++
        }
        return sb.toString()
    }

    private fun normalizeToken(s: String): String =
        s.lowercase().filter { it.isLetterOrDigit() }

    private fun skeleton(s: String): String =
        normalizeToken(s).replace("aa", "a").replace("ee", "i").replace("oo", "u")
            .replace("ph", "f").replace("w", "v").replace("sh", "s")
            .filterNot { it in listOf('a', 'e', 'i', 'o', 'u') }

    fun findContact(context: Context, rawName: String): ResolvedContact? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return null

        val cleanInput = rawName
            .replace(Regex("""(whatsapp|whats\s*app|par|pe|mein|me|message|msg|text|sms|bhej|bhejo|dalo|likho|bolo|send|hey|jarvis|lisa|ko|to)""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""(व्हाट्सएप|वाट्सएप|मैसेज|मेसेज|भेजो|डालो|लिखो|बोलो|जार्विस|लीसा|पर|पे|को)"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val aliasResolved = JarvisMemoryVault.resolveAlias(context, cleanInput.ifBlank { rawName.trim() })
        val effectiveName = aliasResolved.ifBlank { rawName.trim() }
        val romanQuery = toEnglishSearchName(effectiveName).lowercase().trim()
        if (romanQuery.isBlank()) return null
        val rawLower = effectiveName.lowercase().trim()
        val queryTokens = romanQuery.split(" ").map { normalizeToken(it) }.filter { it.isNotBlank() }
        val querySkel = skeleton(romanQuery)

        var bestScore = 0
        var best: ResolvedContact? = null

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx)?.trim() ?: continue
                    val rawPhone = cursor.getString(numIdx)?.trim() ?: continue
                    val phone = normalizeWhatsAppPhone(rawPhone)
                    if (phone.length < 10) continue

                    val nameLower = name.lowercase()
                    val nameNorm = normalizeToken(nameLower)
                    val qNorm = normalizeToken(romanQuery)
                    val score = when {
                        nameLower == rawLower || nameLower == romanQuery || nameNorm == qNorm -> 100
                        nameLower.contains(romanQuery) || (rawLower.isNotBlank() && nameLower.contains(rawLower)) -> 85
                        romanQuery.contains(nameLower) && nameLower.length >= 3 -> 78
                        queryTokens.isNotEmpty() && queryTokens.all { tok -> nameLower.contains(tok) } -> 82
                        queryTokens.isNotEmpty() && queryTokens.any { tok -> tok.length >= 3 && nameLower.contains(tok) } -> 65
                        querySkel.length >= 3 && skeleton(nameLower).contains(querySkel) -> 60
                        else -> 0
                    }
                    if (score > bestScore) {
                        bestScore = score
                        best = ResolvedContact(name, phone)
                    }
                }
            }
        } catch (_: Exception) {
            return null
        }
        return if (bestScore >= 60) best else null
    }

    fun normalizeWhatsAppPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits" // Default India country code
            digits.length == 11 && digits.startsWith("0") -> "91${digits.substring(1)}"
            else -> digits
        }
    }
}
