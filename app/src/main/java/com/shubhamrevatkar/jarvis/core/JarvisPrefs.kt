package com.shubhamrevatkar.jarvis.core

import android.content.Context

object JarvisPrefs {
    private const val PREF_NAME = "jarvis_v5_prefs"
    private const val KEY_BACKEND_URL = "backend_url"
    private const val KEY_FIRST_RUN = "first_run_completed"
    private const val KEY_BUSY_MODE = "busy_mode_enabled"
    private const val KEY_BUSY_MSG = "busy_auto_reply_msg"
    private const val KEY_AI_MODE = "ai_mode"
    private const val KEY_THEME = "hud_theme"
    private const val KEY_SHOW_FACE = "show_avatar_face"
    private const val KEY_HANDS_FREE = "hands_free_bg_listen"
    private const val KEY_PERSONA = "assistant_persona"

    const val DEFAULT_BACKEND_URL = "https://jarvis-backend-k8po.onrender.com"
    const val DEFAULT_BUSY_MSG = "Abhi main busy hoon, thodi der baad call karta hoon. - JARVIS (Shubham Revatkar)"

    fun getBackendUrl(context: Context): String {
        val saved = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BACKEND_URL, "") ?: ""
        return saved.trimEnd('/').ifBlank { DEFAULT_BACKEND_URL }
    }

    fun getCustomVoiceServerUrl(context: Context): String = "${getBackendUrl(context)}/speak"
    fun getChatUrl(context: Context): String = "${getBackendUrl(context)}/chat"

    fun getAiMode(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_AI_MODE, "agent") ?: "agent"

    fun setAiMode(context: Context, mode: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_AI_MODE, mode).apply()
    }

    // CYAN | GOLD | EMERALD | VIOLET | CRIMSON
    fun getHudTheme(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME, "CYAN") ?: "CYAN"

    fun setHudTheme(context: Context, theme: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_THEME, theme).apply()
    }

    fun isShowAvatarFace(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_FACE, true)

    fun setShowAvatarFace(context: Context, show: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_FACE, show).apply()
    }

    fun isBusyModeEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BUSY_MODE, false)

    fun setBusyModeEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BUSY_MODE, enabled).apply()
    }

    fun getBusyMessage(context: Context): String {
        val msg = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BUSY_MSG, "") ?: ""
        return msg.ifBlank { DEFAULT_BUSY_MSG }
    }

    fun setBusyMessage(context: Context, msg: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_BUSY_MSG, msg.trim()).apply()
    }

    // "JARVIS" (Male: hi-IN-MadhurNeural) | "LISA" (Female: hi-IN-SwaraNeural)
    fun getPersona(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PERSONA, "JARVIS") ?: "JARVIS"

    fun setPersona(context: Context, persona: String) {
        val clean = if (persona.uppercase() == "LISA") "LISA" else "JARVIS"
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_PERSONA, clean).apply()
    }

    fun isLisa(context: Context): Boolean = getPersona(context).equals("LISA", ignoreCase = true)

    fun isHandsFreeEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_HANDS_FREE, false)

    fun setHandsFreeEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HANDS_FREE, enabled).apply()
    }

    fun isFirstRun(context: Context): Boolean =
        !context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_FIRST_RUN, false)

    fun markFirstRunDone(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_FIRST_RUN, true).apply()
    }
}
