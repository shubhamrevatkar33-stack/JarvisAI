package com.shubhamrevatkar.jarvis.service

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import android.util.Log
import com.shubhamrevatkar.jarvis.core.JarvisPrefs

/**
 * JARVIS Busy Mode Call Manager — Developer: Shubham Revatkar
 * Inspired by the "Managing calls with Jarvis" workflow:
 * When Busy Mode is ON, incoming carrier calls are declined & sent an auto-reply SMS.
 */
class JarvisCallReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        if (!JarvisPrefs.isBusyModeEnabled(context)) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (state != TelephonyManager.EXTRA_STATE_RINGING) return

        @Suppress("DEPRECATION")
        val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
                @Suppress("DEPRECATION")
                tm.endCall()
                Log.i(TAG, "Auto-declined incoming call")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not decline call: ${e.message}")
        }

        if (!incomingNumber.isNullOrBlank()) {
            try {
                val msg = JarvisPrefs.getBusyMessage(context)
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                smsManager.sendTextMessage(incomingNumber, null, msg, null, null)
                Log.i(TAG, "Sent busy auto-reply SMS to $incomingNumber")
            } catch (e: Exception) {
                Log.e(TAG, "Could not send busy SMS: ${e.message}")
            }
        }
    }

    companion object {
        private const val TAG = "JarvisCallReceiver"
    }
}
