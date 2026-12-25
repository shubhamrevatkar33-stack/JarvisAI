package com.shubhamrevatkar.jarvis.core

import android.content.Context
import org.json.JSONObject

/**
 * V26.0 ULTIMATE — Smart Contact Nickname Memory & Personal Vault
 * Remembers aliases like "bhai" -> "Rahul", "mummy" -> "Rekha Sharma" locally with 0 API calls.
 */
object JarvisMemoryVault {
    private const val PREF = "jarvis_memory_vault_v26"
    private const val KEY_ALIASES = "contact_aliases_json"

    private fun loadMap(context: Context): MutableMap<String, String> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_ALIASES, "{}") ?: "{}"
        val out = mutableMapOf<String, String>()
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k.lowercase().trim()] = obj.optString(k, "").trim()
            }
        }
        return out
    }

    private fun saveMap(context: Context, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) obj.put(k, v) }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_ALIASES, obj.toString()).apply()
    }

    fun saveAlias(context: Context, nickname: String, realName: String) {
        val nick = nickname.lowercase().trim()
        val real = realName.trim()
        if (nick.isBlank() || real.isBlank()) return
        val map = loadMap(context)
        map[nick] = real
        saveMap(context, map)
    }

    fun resolveAlias(context: Context, rawName: String): String {
        val clean = rawName.lowercase().trim()
        if (clean.isBlank()) return rawName
        val map = loadMap(context)
        return map[clean] ?: rawName
    }

    fun getAllAliases(context: Context): Map<String, String> = loadMap(context)

    fun summary(context: Context): String {
        val map = loadMap(context)
        if (map.isEmpty()) {
            return if (JarvisPrefs.isLisa(context)) {
                "Abhi koi nickname save nahi hai boss. Bolo: 'yaad rakho bhai matlab Rahul', main yaad rakhungi!"
            } else {
                "Abhi koi nickname save nahi hai boss. Bolo: 'yaad rakho bhai matlab Rahul', main save kar dunga."
            }
        }
        val list = map.entries.joinToString(", ") { "${it.key} = ${it.value}" }
        return "Mere paas ye nicknames yaad hain boss: $list"
    }

    /**
     * Parses commands like:
     * "yaad rakho bhai matlab Rahul"
     * "remember mummy means Rekha"
     * "bhai = Rahul save karo"
     */
    fun tryHandleAliasCommand(context: Context, raw: String): String? {
        val text = raw.trim()
        val lower = text.lowercase()
        val isLisa = JarvisPrefs.isLisa(context)

        if (listOf("meri yaadash", "saved nickname", "kaun kaun yaad", "aliases dikhao", "nickname list").any { lower.contains(it) }) {
            return summary(context)
        }

        val patterns = listOf(
            Regex("""(?:yaad\s*rakho|remember|save\s*karo|याद\s*रखो)\s+(?:ki\s+)?([a-zA-Z\u0900-\u097F]+)\s+(?:matlab|means|=|ka\s*naam|मतलब|का\s*नाम)\s+([a-zA-Z\u0900-\u097F\s]{2,30})""", RegexOption.IGNORE_CASE),
            Regex("""^([a-zA-Z\u0900-\u097F]+)\s*=\s*([a-zA-Z\u0900-\u097F\s]{2,30})(?:\s+save\s*karo)?$""", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val m = p.find(text) ?: continue
            val nick = m.groupValues[1].trim()
            val real = m.groupValues[2].trim().trimEnd('.', '।', '!')
            if (nick.length >= 2 && real.length >= 2) {
                saveAlias(context, nick, real)
                return if (isLisa) {
                    "Pakka boss! Yaad rakh liya — '$nick' matlab '$real'. Ab direct naam bolna, main samajh jaungi!"
                } else {
                    "Save ho gaya boss! '$nick' matlab '$real'."
                }
            }
        }
        return null
    }
}
