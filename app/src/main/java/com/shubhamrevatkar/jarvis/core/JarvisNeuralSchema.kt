package com.shubhamrevatkar.jarvis.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * JARVIS Neural Schema v9.0 — Developer: Shubham Revatkar
 * - Structured categorized memory graph: people | preferences | routines | habits | projects | facts
 * - Exports clean prompt context for cloud AI
 * - Supports multi-step Neural Routines (1 voice command -> multiple chained actions!)
 */
object JarvisNeuralSchema {
    private const val PREF = "jarvis_neural_schema_v9"
    private const val KEY_GRAPH = "schema_graph_json"

    val categories = listOf("people", "preferences", "routines", "habits", "projects", "facts")

    fun addNode(context: Context, category: String, text: String) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) return
        val cat = category.lowercase().takeIf { it in categories } ?: "facts"

        val root = loadGraph(context)
        val arr = root.optJSONArray(cat) ?: JSONArray()
        val items = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val v = arr.optString(i).trim()
            if (v.isNotBlank() && !v.equals(cleanText, ignoreCase = true)) items.add(v)
        }
        items.add(0, cleanText)
        val trimmed = items.take(20)
        val newArr = JSONArray()
        trimmed.forEach { newArr.put(it) }
        root.put(cat, newArr)
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_GRAPH, root.toString()).apply()
    }

    fun inferCategory(text: String): String {
        val l = text.lowercase()
        return when {
            listOf("bhai", "dost", "friend", "mummy", "papa", "boss", "sir", "sister", "brother", "भाई", "दोस्त", "मम्मी", "पापा").any { l.contains(it) } -> "people"
            listOf("pasand", "favorite", "favourite", "like", "love", "prefer", "पसंद").any { l.contains(it) } -> "preferences"
            listOf("routine", "subah", "raat", "daily", "morning", "night", "रोज़", "सुबह", "रात").any { l.contains(it) } -> "routines"
            listOf("habit", "aadat", "gym", "workout", "study", "आदत", "जिम", "पढ़ाई").any { l.contains(it) } -> "habits"
            listOf("project", "app", "youtube", "channel", "play store", "code", "प्रोजेक्ट", "चैनल").any { l.contains(it) } -> "projects"
            else -> "facts"
        }
    }

    fun formatForPrompt(context: Context): String {
        val root = loadGraph(context)
        val lines = mutableListOf<String>()
        for (cat in categories) {
            val arr = root.optJSONArray(cat) ?: continue
            if (arr.length() == 0) continue
            val vals = mutableListOf<String>()
            for (i in 0 until minOf(arr.length(), 4)) vals.add(arr.optString(i))
            if (vals.isNotEmpty()) lines.add("${cat.uppercase()}: ${vals.joinToString("; ")}")
        }
        return if (lines.isEmpty()) "" else "[NEURAL_SCHEMA] " + lines.joinToString(" | ")
    }

    fun totalNodes(context: Context): Int {
        val root = loadGraph(context)
        var count = 0
        for (cat in categories) count += root.optJSONArray(cat)?.length() ?: 0
        return count
    }

    fun summary(context: Context): String {
        val root = loadGraph(context)
        val parts = mutableListOf<String>()
        for (cat in categories) {
            val n = root.optJSONArray(cat)?.length() ?: 0
            if (n > 0) parts.add("$cat: $n")
        }
        return if (parts.isEmpty()) "Neural Schema abhi khaali hai, boss. 'Yaad rakhna ...' bol kar nodes add karein."
        else "Neural Schema Active (${totalNodes(context)} nodes) — ${parts.joinToString(", ")}"
    }

    fun clearAll(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun loadGraph(context: Context): JSONObject {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_GRAPH, "{}") ?: "{}"
        return try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
    }
}
