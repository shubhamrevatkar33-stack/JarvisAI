package com.shubhamrevatkar.jarvis.core

import android.content.Context
import java.util.concurrent.CopyOnWriteArrayList

data class SocialEvent(
    val platform: String, // "Instagram" | "YouTube"
    val kind: String,     // "comment" | "follower" | "like" | "share" | "dm" | "update"
    val text: String,
    val time: Long
)

object JarvisSocialStore {
    private const val PREF = "jarvis_social_v6"
    val events = CopyOnWriteArrayList<SocialEvent>()

    fun record(context: Context, platform: String, title: String, text: String, time: Long) {
        val combined = "$title $text".lowercase()
        val kind = when {
            combined.contains("comment") || combined.contains("replied") || combined.contains("कमेंट") -> "comment"
            combined.contains("follow") || combined.contains("subscriber") || combined.contains("subscribed") || combined.contains("फॉलो") || combined.contains("सब्सक्राइब") -> "follower"
            combined.contains("like") || combined.contains("liked") || combined.contains("लाइक") -> "like"
            combined.contains("share") || combined.contains("shared") || combined.contains("शेयर") -> "share"
            combined.contains("message") || combined.contains("sent you") || combined.contains("dm") -> "dm"
            else -> "update"
        }
        events.add(0, SocialEvent(platform, kind, "$title: $text".trim(), time))
        while (events.size > 60) events.removeAt(events.size - 1)

        val p = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val key = "${platform.lowercase()}_$kind"
        p.edit().putInt(key, p.getInt(key, 0) + 1).apply()
    }

    fun count(context: Context, platform: String, kind: String): Int =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getInt("${platform.lowercase()}_$kind", 0)

    fun resetCounts(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply()
        events.clear()
    }

    fun buildSummary(context: Context, filterPlatform: String? = null): String {
        val igFollow = count(context, "Instagram", "follower")
        val igComment = count(context, "Instagram", "comment")
        val igLike = count(context, "Instagram", "like")
        val igShare = count(context, "Instagram", "share")
        val ytSub = count(context, "YouTube", "follower")
        val ytComment = count(context, "YouTube", "comment")
        val ytLike = count(context, "YouTube", "like")

        return when (filterPlatform?.lowercase()) {
            "instagram" -> "Instagram notifications report, boss: $igFollow naye followers, $igComment comments, $igLike likes, aur $igShare shares track hue hain. Poora private dashboard dekhne ke liye Instagram Insights khol sakte hain."
            "youtube" -> "YouTube notifications report, boss: $ytSub naye subscribers, $ytComment comments, aur $ytLike likes track hue hain. Live channel views ke liye YouTube Studio open karein."
            else -> "Creator report boss: Instagram par $igFollow followers, $igComment comments, $igLike likes, $igShare shares. YouTube par $ytSub subscribers aur $ytComment comments track hue hain."
        }
    }

    fun setYouTubeChannelHandle(context: Context, handle: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("yt_handle", handle.trim()).apply()
    }

    fun getYouTubeChannelHandle(context: Context): String =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("yt_handle", "") ?: ""

    suspend fun fetchLiveYouTubeStats(context: Context): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val apiKey = getYouTubeApiKey(context)
        val handle = getYouTubeChannelHandle(context).removePrefix("@")
        if (apiKey.isBlank() || handle.isBlank()) {
            return@withContext buildSummary(context, "YouTube")
        }
        try {
            val client = okhttp3.OkHttpClient()
            val url = if (handle.startsWith("UC") && handle.length >= 20) {
                "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&id=$handle&key=$apiKey"
            } else {
                "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&forHandle=$handle&key=$apiKey"
            }
            val req = okhttp3.Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext "YouTube API error ${resp.code}: API Key ya Channel Handle check karein, boss."
                val items = org.json.JSONObject(resp.body?.string() ?: "{}").optJSONArray("items")
                if (items == null || items.length() == 0) return@withContext "YouTube channel @$handle nahi mila, boss."
                val ch = items.getJSONObject(0)
                val title = ch.getJSONObject("snippet").optString("title", handle)
                val st = ch.getJSONObject("statistics")
                val subs = st.optString("subscriberCount", "0")
                val views = st.optString("viewCount", "0")
                val vids = st.optString("videoCount", "0")
                "Live YouTube Report ($title): $subs subscribers, $views total views, aur $vids videos uploaded hain, boss!"
            }
        } catch (e: Exception) {
            "YouTube live data error: internet ya API key check karein."
        }
    }

    fun setYouTubeApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("yt_api_key", key.trim()).apply()
    }

    fun getYouTubeApiKey(context: Context): String =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("yt_api_key", "") ?: ""

    fun setInstagramToken(context: Context, token: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("ig_token", token.trim()).apply()
    }

    fun getInstagramToken(context: Context): String =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("ig_token", "") ?: ""
}
