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
    private const val KEY_DIRECT_GEMINI_ENABLED = "direct_gemini_enabled"
    private const val KEY_DIRECT_GEMINI_KEY = "direct_gemini_api_key"
    private const val KEY_DIRECT_GEMINI_MODEL = "direct_gemini_model"
    private const val KEY_DIRECT_CHAT_MODEL = "direct_chat_model"
    private const val KEY_TRANSCRIBE_MODEL = "direct_transcribe_model"
    private const val KEY_GEMINI_VOICE_MALE = "gemini_voice_male"
    private const val KEY_GEMINI_VOICE_FEMALE = "gemini_voice_female"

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

    // Optional Direct Gemini Live Mode (Personal Ultra-Fast Mode — user enters OWN key in Settings!)
    fun isDirectGeminiEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DIRECT_GEMINI_ENABLED, false)

    fun setDirectGeminiEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DIRECT_GEMINI_ENABLED, enabled).apply()
    }

    fun getDirectGeminiKey(context: Context): String =
        (context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DIRECT_GEMINI_KEY, "") ?: "").replace(Regex("\\s+"), "")

    fun setDirectGeminiKey(context: Context, key: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_DIRECT_GEMINI_KEY, key.replace(Regex("\\s+"), "")).apply()
    }

    fun getDirectGeminiModel(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DIRECT_GEMINI_MODEL, "gemini-3.8-live") ?: "gemini-3.8-live"

    fun setDirectGeminiModel(context: Context, model: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_DIRECT_GEMINI_MODEL, model.trim()).apply()
    }

    fun getDirectGeminiVoiceMale(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GEMINI_VOICE_MALE, "Charon") ?: "Charon"

    fun setDirectGeminiVoiceMale(context: Context, voice: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_GEMINI_VOICE_MALE, voice.trim()).apply()
    }

    fun getDirectGeminiVoiceFemale(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GEMINI_VOICE_FEMALE, "Aoede") ?: "Aoede"

    fun setDirectGeminiVoiceFemale(context: Context, voice: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_GEMINI_VOICE_FEMALE, voice.trim()).apply()
    }

    fun getDirectGeminiChatModel(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DIRECT_CHAT_MODEL, "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite"

    fun setDirectGeminiChatModel(context: Context, model: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_DIRECT_CHAT_MODEL, model.trim()).apply()
    }

    fun getTranscribeModel(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TRANSCRIBE_MODEL, "gemini-3.5-transcribe-live") ?: "gemini-3.5-transcribe-live"

    fun setTranscribeModel(context: Context, model: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_TRANSCRIBE_MODEL, model.trim()).apply()
    }

    fun getDirectGeminiVoice(context: Context): String =
        if (isLisa(context)) getDirectGeminiVoiceFemale(context) else getDirectGeminiVoiceMale(context)
}
