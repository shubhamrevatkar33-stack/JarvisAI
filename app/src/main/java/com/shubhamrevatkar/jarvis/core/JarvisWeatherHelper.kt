package com.shubhamrevatkar.jarvis.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object JarvisWeatherHelper {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * Exact live weather for the user's CURRENT GPS village/town/city & state.
     * ZERO hardcoded Indore/Bhopal fallback!
     */
    suspend fun getLiveGpsWeather(context: Context): String {
        val loc = JarvisLocationHelper.getLastLocation(context)
            ?: return "Aapka live GPS nahi mila Boss. Phone ka Location (GPS) ON karein, phir poochein!"
        val label = JarvisLocationHelper.reverseGeocode(context, loc.latitude, loc.longitude)
        return getWeatherByCoords(loc.latitude, loc.longitude, label)
    }

    suspend fun getWeatherReport(cityRaw: String): String = withContext(Dispatchers.IO) {
        val city = cityRaw.trim()
        if (city.isBlank()) {
            return@withContext "Shahar ya gaon ka naam batayein Boss, ya GPS ON rakhein!"
        }
        try {
            val encoded = URLEncoder.encode(city, "UTF-8")
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
            val geoReq = Request.Builder().url(geoUrl).build()
            val (lat, lon, resolvedName) = client.newCall(geoReq).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext "Weather location lookup fail hua, boss."
                val results = JSONObject(resp.body?.string() ?: "{}").optJSONArray("results")
                if (results == null || results.length() == 0) {
                    return@withContext "$city jagah nahi mili, boss. Thoda clear naam boliye."
                }
                val first = results.getJSONObject(0)
                val name = first.optString("name", city)
                val admin1 = first.optString("admin1", "")
                val full = listOf(name, admin1).filter { it.isNotBlank() }.joinToString(", ")
                Triple(
                    first.getDouble("latitude"),
                    first.getDouble("longitude"),
                    full
                )
            }
            getWeatherByCoords(lat, lon, resolvedName)
        } catch (e: Exception) {
            "Weather report ke liye internet check karein, boss."
        }
    }

    suspend fun getWeatherByCoords(lat: Double, lon: Double, label: String = "Aapki live location"): String = withContext(Dispatchers.IO) {
        try {
            val wxUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code&timezone=auto"
            val wxReq = Request.Builder().url(wxUrl).build()
            client.newCall(wxReq).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext "Weather data fetch nahi hua, boss."
                val cur = JSONObject(resp.body?.string() ?: "{}").optJSONObject("current")
                    ?: return@withContext "Weather data empty aaya, boss."
                val temp = cur.optDouble("temperature_2m", 0.0)
                val feels = cur.optDouble("apparent_temperature", temp)
                val hum = cur.optInt("relative_humidity_2m", 0)
                val wind = cur.optDouble("wind_speed_10m", 0.0)
                val desc = codeToHindi(cur.optInt("weather_code", 0))
                "$label mein abhi ${"%.1f".format(temp)}°C temperature hai (feels like ${"%.1f".format(feels)}°C), $desc. Humidity $hum% aur hawa ${"%.1f".format(wind)} km/h chal rahi hai, boss."
            }
        } catch (_: Exception) {
            "Weather report ke liye internet check karein, boss."
        }
    }

    private fun codeToHindi(code: Int): String = when (code) {
        0 -> "aasman saaf hai"
        1, 2, 3 -> "halke baadal hain"
        45, 48 -> "kohra hai"
        51, 53, 55, 61, 63, 65 -> "baarish ho rahi hai"
        71, 73, 75 -> "barf gir rahi hai"
        80, 81, 82 -> "tez baarish ki sambhavna hai"
        95, 96, 99 -> "aandhi-toofan aur bijli hai"
        else -> "mausam normal hai"
    }
}
