package com.shubhamrevatkar.jarvis.core

import android.content.Context

/**
 * V26.0 ULTIMATE — Live Mode & Tutor Switch
 * Switches JARVIS / LISA between DEFAULT, ENGLISH_COACH, CYBER_MENTOR, and FOCUS_COACH.
 */
object JarvisModeEngine {
    private const val PREF = "jarvis_mode_engine_v26"
    private const val KEY_MODE = "active_live_mode"

    const val MODE_DEFAULT = "DEFAULT"
    const val MODE_ENGLISH_COACH = "ENGLISH_COACH"
    const val MODE_CYBER_MENTOR = "CYBER_MENTOR"
    const val MODE_FOCUS_COACH = "FOCUS_COACH"

    fun getMode(context: Context): String =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_MODE, MODE_DEFAULT) ?: MODE_DEFAULT

    fun setMode(context: Context, mode: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODE, mode).apply()
    }

    fun getPromptAddon(context: Context): String = when (getMode(context)) {
        MODE_ENGLISH_COACH ->
            "ACTIVE MODE: ENGLISH SPEAKING COACH. Gently correct any grammar mistake in the user's message and show 1 natural fluent sentence, while staying friendly."
        MODE_CYBER_MENTOR ->
            "ACTIVE MODE: CYBERSECURITY & ETHICAL HACKING MENTOR. Teach defensive security, networking, Linux, OWASP Top 10, and CTF concepts clearly step-by-step."
        MODE_FOCUS_COACH ->
            "ACTIVE MODE: DISCIPLINE & FOCUS COACH. Be crisp, motivating, no excuses, push the user toward immediate action."
        else -> ""
    }

    fun trySwitchMode(context: Context, raw: String): String? {
        val l = raw.lowercase().trim()
        val isLisa = JarvisPrefs.isLisa(context)
        return when {
            l.contains("english coach") || l.contains("english tutor") || l.contains("english mode") -> {
                setMode(context, MODE_ENGLISH_COACH)
                if (isLisa) "English Coach mode ON kar diya boss! Ab English me baat karo, main pyaar se galtiyan sudharungi."
                else "English Coach mode ON hai boss. Speak freely, I'll refine your grammar."
            }
            l.contains("cyber mentor") || l.contains("hacking tutor") || l.contains("cyber mode") -> {
                setMode(context, MODE_CYBER_MENTOR)
                if (isLisa) "Cybersecurity Mentor mode ON hai boss! Networking, Linux, OWASP ya CTF — kya seekhna hai?"
                else "Cybersecurity Mentor mode ON hai boss. Ask any defensive security or Linux concept."
            }
            l.contains("focus mode") || l.contains("discipline mode") || l.contains("strict mode") -> {
                setMode(context, MODE_FOCUS_COACH)
                if (isLisa) "Focus Coach mode ON! Ab zero distractions, seedha kaam pe dhyan denge boss."
                else "Focus Mode activated. Zero distractions. State your target."
            }
            l.contains("normal mode") || l.contains("default mode") || l.contains("coach off") -> {
                setMode(context, MODE_DEFAULT)
                if (isLisa) "Normal playful LISA mode wapas ON hai boss!"
                else "Normal JARVIS mode restored, boss."
            }
            else -> null
        }
    }
}
