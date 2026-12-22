package com.shubhamrevatkar.jarvis.core

import android.content.Context
import org.json.JSONArray

object JarvisMemory {
    private const val PREF_NAME = "jarvis_long_term_memory"
    private const val KEY_FACTS = "facts_json"

    fun addFact(context: Context, fact: String) {
        val clean = fact.trim()
        if (clean.isEmpty()) return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val arr = try { JSONArray(prefs.getString(KEY_FACTS, "[]")) } catch (_: Exception) { JSONArray() }
        arr.put(clean)
        // Keep last 40 facts
        val trimmed = JSONArray()
        val start = (arr.length() - 40).coerceAtLeast(0)
        for (i in start until arr.length()) trimmed.put(arr.getString(i))
        prefs.edit().putString(KEY_FACTS, trimmed.toString()).apply()
    }

    fun getFacts(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val arr = try { JSONArray(prefs.getString(KEY_FACTS, "[]")) } catch (_: Exception) { JSONArray() }
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "")
            if (s.isNotBlank()) list.add(s)
        }
        return list
    }

    fun formatForPrompt(context: Context): String {
        val facts = getFacts(context)
        if (facts.isEmpty()) return ""
        return "User memory: " + facts.takeLast(10).joinToString("; ")
    }
}
