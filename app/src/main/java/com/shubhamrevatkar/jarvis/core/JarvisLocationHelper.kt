package com.shubhamrevatkar.jarvis.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.core.content.ContextCompat

object JarvisLocationHelper {

    @SuppressLint("MissingPermission")
    fun getLastLocation(context: Context): Location? {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        var best: Location? = null
        for (p in providers) {
            try {
                val l = lm.getLastKnownLocation(p) ?: continue
                if (best == null || l.accuracy < best.accuracy) best = l
            } catch (_: Exception) { }
        }
        return best
    }

    fun openLiveLocationOnMaps(context: Context): String {
        val loc = getLastLocation(context) ?: return "Live location nahi mili boss. GPS aur Location permission ON karein."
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
