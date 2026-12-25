package com.shubhamrevatkar.jarvis.core

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import com.shubhamrevatkar.jarvis.MainActivity

object JarvisScreenHelper {

    @Suppress("DEPRECATION")
    fun wakeScreen(context: Context) {
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "JarvisAI::WakeScreen"
            )
            wl.acquire(6000L)
        } catch (_: Exception) { }
    }

    fun wakeAndPromptUnlock(context: Context): String {
        wakeScreen(context)
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (!km.isKeyguardLocked) {
            return "Screen already unlocked hai, boss."
        }

        // Launch MainActivity with turnScreenOn/showWhenLocked so Android shows swipe dismiss or PIN/Fingerprint prompt
        try {
            val i = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("request_unlock", true)
            }
            context.startActivity(i)
        } catch (_: Exception) { }

        return if (km.isDeviceSecure) {
            "Screen on kar di hai boss. Android security ki wajah se PIN ya fingerprint se unlock complete karein."
        } else {
            "Screen on karke lock hata raha hoon, boss."
        }
    }

    fun dismissIfPossible(activity: Activity) {
        try {
            if (Build.VERSION.SDK_INT >= 27) {
                activity.setShowWhenLocked(true)
                activity.setTurnScreenOn(true)
            }
            val km = activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            if (Build.VERSION.SDK_INT >= 26 && km.isKeyguardLocked) {
                km.requestDismissKeyguard(activity, null)
            }
        } catch (_: Exception) { }
    }
}
