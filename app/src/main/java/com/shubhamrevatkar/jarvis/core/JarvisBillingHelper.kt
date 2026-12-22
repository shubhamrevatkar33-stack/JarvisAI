package com.shubhamrevatkar.jarvis.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class JarvisPlan(
    val id: String,
    val title: String,
    val priceDisplay: String,
    val badge: String,
    val perks: List<String>
)

object JarvisBillingHelper {
    private const val PREF = "jarvis_pro_v7"
    private const val KEY_PRO = "is_pro_unlocked"
    private const val KEY_OWNER = "is_owner_lifetime"
    private const val KEY_PLAN = "active_plan_id"

    val plans = listOf(
        JarvisPlan(
            id = "jarvis_pro_monthly",
            title = "JARVIS PRO Monthly",
            priceDisplay = "₹99 / month",
            badge = "FLEXIBLE",
            perks = listOf(
                "Unlimited AI Agent, Coder, Script Writer & Chat",
                "Camera Vision Live Watch Mode",
                "Live Weather, Alarm & WhatsApp Auto-Send",
                "All Mark-LVIII Hologram Themes · Zero Ads"
            )
        ),
        JarvisPlan(
            id = "jarvis_pro_yearly",
            title = "JARVIS PRO Yearly",
            priceDisplay = "₹799 / year",
            badge = "BEST VALUE · SAVE 33%",
            perks = listOf(
                "Everything in Monthly PRO",
                "Creator Hub Live YouTube & IG Tracking",
                "Extended Long-Term Memory",
                "Priority Fast Cloud Voice & Vision"
            )
        )
    )

    fun isPro(context: Context): Boolean {
        val p = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return p.getBoolean(KEY_OWNER, false) || p.getBoolean(KEY_PRO, false)
    }

    fun isOwner(context: Context): Boolean =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_OWNER, false)

    fun getActivePlanId(context: Context): String =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_PLAN, "") ?: ""

    fun activatePreviewPro(context: Context, planId: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PRO, true).putString(KEY_PLAN, planId).apply()
    }

    fun restoreFree(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PRO, false).putBoolean(KEY_OWNER, false).putString(KEY_PLAN, "").apply()
    }

    // Verified directly against Render server OWNER_PASSCODE env var (never hardcoded in APK!)
    suspend fun verifyOwnerPasscode(context: Context, passcode: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val url = "${JarvisPrefs.getBackendUrl(context)}/verify-owner"
            val body = JSONObject().put("passcode", passcode.trim()).toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder().url(url).post(body).build()
            OkHttpClient().newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val ok = JSONObject(resp.body?.string() ?: "{}").optBoolean("owner", false)
                    if (ok) {
                        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                            .edit().putBoolean(KEY_OWNER, true).putString(KEY_PLAN, "OWNER_LIFETIME").apply()
                        return@withContext true to "Welcome Creator! Lifetime FREE Owner PRO unlock ho gaya."
                    }
                    return@withContext false to "Galat Owner Passcode."
                }
                false to "Server error ${resp.code}: Render par V7 backend aur OWNER_PASSCODE set karein."
            }
        } catch (e: Exception) {
            false to "Network error: server se connect nahi hua."
        }
    }
}
