package com.shubhamrevatkar.jarvis.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object JarvisDeviceHelper {

    fun setTorch(context: Context, on: Boolean): String {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val camId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "Is phone mein flashlight nahi mili."
            cm.setTorchMode(camId, on)
            if (on) "Flashlight ON kar di hai." else "Flashlight OFF kar di hai."
        } catch (e: Exception) {
            "Flashlight control error: camera busy ho sakta hai."
        }
    }

    fun setRingerMode(context: Context, silent: Boolean): String {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.ringerMode = if (silent) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
            if (silent) "Phone vibrate/silent mode par kar diya hai." else "Phone normal ring mode par kar diya hai."
        } catch (_: Exception) {
            "Sound mode change karne ke liye Do Not Disturb permission check karein."
        }
    }

    fun getBatteryStatus(context: Context): String {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return if (charging) "Battery abhi $pct% hai aur charge ho rahi hai." else "Battery abhi $pct% bachi hai."
    }

    fun getTimeAndDate(): String {
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault())
        val now = Date()
        return "Abhi ${timeFmt.format(now)} hue hain, aur aaj ${dateFmt.format(now)} hai."
    }
}
