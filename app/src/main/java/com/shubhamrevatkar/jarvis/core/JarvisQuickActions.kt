package com.shubhamrevatkar.jarvis.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.security.MessageDigest

/**
 * Ultra-fast local action dispatcher (< 40ms) for V17.0:
 *  - Link #9: Instant Voice Shopping Search (Amazon / Flipkart / Meesho / Google)
 *  - Link #12: SHA-256 hash helper for Website Admin Panel credentials (no plaintext!)
 *  - Link #11 / #14: Quick route query parser
 */
object JarvisQuickActions {

    fun openShoppingSearch(ctx: Context, rawText: String): String {
        val lower = rawText.lowercase()
        val platform = when {
            lower.contains("flipkart") || lower.contains("फ्लिपकार्ट") -> "flipkart"
            lower.contains("meesho") || lower.contains("मीशो") -> "meesho"
            lower.contains("google") || lower.contains("गूगल") -> "google"
            else -> "amazon"
        }
        val query = lower
            .replace(Regex("(jarvis|lisa|hey|ok|search|find me|find|buy|show me|dikhao|dhundho|on amazon|amazon|flipkart|meesho|google|par|pe|for|a good|good|best|please|जार्विस|लीसा|अमेज़न|फ्लिपकार्ट|मीशो|खोजो|दिखाओ|पर)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "best seller" }
        val encoded = Uri.encode(query)
        val url = when (platform) {
            "flipkart" -> "https://www.flipkart.com/search?q=$encoded"
            "meesho" -> "https://www.meesho.com/search?q=$encoded"
            "google" -> "https://www.google.com/search?q=$encoded"
            else -> "https://www.amazon.in/s?k=$encoded"
        }
        return try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
            val label = platform.replaceFirstChar { it.uppercase() }
            "$label par '$query' search open kar diya Boss!"
        } catch (_: Exception) {
            "Browser open nahi ho paya Boss."
        }
    }

    fun sha256Hex(input: String): String {
        return try {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            bytes.joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            ""
        }
    }

    fun parseRouteDestination(raw: String): String {
        return raw.lowercase()
            .replace(Regex("(jarvis|lisa|route to|route|directions to|directions|map to|ka rasta|rasta dikhao|rasta|dikhao|chalo|jaana hai|navigate to|navigate|open map|map|जार्विस|लीसा|रास्ता|दिखाओ|मैप)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Indore to Bhopal" }
    }
}
