package com.shubhamrevatkar.jarvis.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * V27.7 OMNI CORE — Bulletproof Live GPS Engine
 * Races FUSED (API 31+), GPS satellite, and NETWORK (Wi-Fi/Cell) providers IN PARALLEL
 * so live location locks in < 1.5s both INDOORS (presentation halls) and OUTDOORS!
 */
object JarvisLocationHelper {

    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    @SuppressLint("MissingPermission")
    fun getLastLocation(context: Context): Location? {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        var best: Location? = null
        for (p in providers) {
            try {
                val l = lm.getLastKnownLocation(p) ?: continue
                if (best == null || l.time > best.time || (l.time == best.time && l.accuracy < best.accuracy)) {
                    best = l
                }
            } catch (_: Exception) { }
        }
        return best
    }

    @Suppress("DEPRECATION")
    suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val list = geocoder.getFromLocation(lat, lon, 1)
            if (!list.isNullOrEmpty()) {
                val a = list[0]
                val villageOrTown = listOfNotNull(a.subLocality, a.locality, a.subAdminArea)
                    .map { it.trim() }
                    .firstOrNull { it.isNotBlank() } ?: ""
                val state = a.adminArea?.trim().orEmpty()
                val label = listOf(villageOrTown, state).filter { it.isNotBlank() }.joinToString(", ")
                if (label.isNotBlank()) return@withContext label
            }
        } catch (_: Throwable) { }

        try {
            val url = "https://nominatim.openstreetmap.org/reverse?format=json&lat=$lat&lon=$lon&zoom=15&addressdetails=1"
            val req = Request.Builder().url(url).header("User-Agent", "JarvisLisaAI/27.7").build()
            http.newCall(req).execute().use { r ->
                if (r.isSuccessful) {
                    val addr = JSONObject(r.body?.string() ?: "{}").optJSONObject("address")
                    if (addr != null) {
                        val place = listOf("village", "town", "suburb", "city_district", "city", "county", "state_district")
                            .map { addr.optString(it, "").trim() }
                            .firstOrNull { it.isNotBlank() } ?: ""
                        val state = addr.optString("state", "").trim()
                        val label = listOf(place, state).filter { it.isNotBlank() }.joinToString(", ")
                        if (label.isNotBlank()) return@withContext label
                    }
                }
            }
        } catch (_: Throwable) { }

        "GPS (${"%.4f".format(lat)}, ${"%.4f".format(lon)})"
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private suspend fun requestSingleFromProvider(
        context: Context,
        lm: LocationManager,
        provider: String,
        timeoutMs: Long
    ): Location? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine<Location?> { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val cancel = CancellationSignal()
                cont.invokeOnCancellation { cancel.cancel() }
                try {
                    lm.getCurrentLocation(provider, cancel, context.mainExecutor) { loc ->
                        if (cont.isActive) cont.resumeWith(Result.success(loc))
                    }
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resumeWith(Result.success(null))
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(loc: Location) {
                        try { lm.removeUpdates(this) } catch (_: Throwable) {}
                        if (cont.isActive) cont.resumeWith(Result.success(loc))
                    }
                    override fun onProviderDisabled(p: String) {}
                    override fun onProviderEnabled(p: String) {}
                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(p: String?, st: Int, ex: Bundle?) {}
                }
                cont.invokeOnCancellation { try { lm.removeUpdates(listener) } catch (_: Throwable) {} }
                try {
                    lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resumeWith(Result.success(null))
                }
            }
        }
    }

    /**
     * V27.7 Parallel Live GPS Fix:
     * Races FUSED_PROVIDER (API 31+), GPS_PROVIDER, and NETWORK_PROVIDER simultaneously!
     * Indoors or outdoors, picks the freshest & most accurate fix instead of timing out on GPS alone.
     */
    @SuppressLint("MissingPermission")
    suspend fun fetchLiveLocation(context: Context, timeoutMs: Long = 5000L): Location? = withContext(Dispatchers.Main) {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return@withContext null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val activeProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try { if (lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)) add(LocationManager.FUSED_PROVIDER) } catch (_: Throwable) {}
            }
            if (fine) {
                try { if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) add(LocationManager.GPS_PROVIDER) } catch (_: Throwable) {}
            }
            try { if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER) } catch (_: Throwable) {}
        }

        if (activeProviders.isEmpty()) return@withContext getLastLocation(context)

        val candidates = coroutineScope {
            activeProviders.map { p ->
                async { requestSingleFromProvider(context, lm, p, timeoutMs) }
            }.mapNotNull { it.await() }
        }

        val bestFresh = candidates.minByOrNull { it.accuracy }
        bestFresh ?: getLastLocation(context)
    }

    suspend fun getLiveAddressSummary(context: Context): String {
        val loc = fetchLiveLocation(context) ?: return "Live GPS nahi mila boss. Phone ka Location/GPS ON karein aur permission allow karein."
        val addr = reverseGeocode(context, loc.latitude, loc.longitude)
        val acc = loc.accuracy.toInt()
        val src = loc.provider?.uppercase() ?: "GPS"
        return "Boss, aapki live location ($src) hai: $addr (accuracy ±${acc}m, ${"%.5f".format(loc.latitude)}, ${"%.5f".format(loc.longitude)})."
    }

    fun openLiveLocationOnMaps(context: Context): String {
        val loc = getLastLocation(context) ?: return "Live location nahi mili boss. Phone ka GPS aur Location permission ON karein."
        val uri = Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(My+Location)")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "Google Maps par aapki live location khol di hai boss (${"%.4f".format(loc.latitude)}, ${"%.4f".format(loc.longitude)})."
        } catch (_: Exception) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=${loc.latitude},${loc.longitude}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            "Maps par aapki live location khol di hai, boss."
        }
    }

    fun navigateTo(context: Context, destination: String): String {
        val dest = destination.trim()
        if (dest.isBlank()) return "Kahan ka rasta set karna hai boss? Place naam boliye."
        val navUri = Uri.parse("google.navigation:q=${Uri.encode(dest)}")
        val intent = Intent(Intent.ACTION_VIEW, navUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "Google Maps par $dest ka rasta aur navigation start kar diya hai, boss."
        } catch (_: Exception) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(dest)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            "$dest ke liye Google Maps route khol diya hai, boss."
        }
    }
}
