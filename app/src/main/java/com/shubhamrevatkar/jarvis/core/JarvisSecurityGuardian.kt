package com.shubhamrevatkar.jarvis.core

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.shubhamrevatkar.jarvis.service.JarvisAccessibilityService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sqrt

/**
 * JARVIS & LISA V20.0 ULTIMATE — Security Guardian, Away Mode & Touch Guard
 * Developer: Shubham Revatkar
 * - Touch Guard Shield overlay (blocks stray touches)
 * - Away Mode ("main bahar ja raha hoon / mere mobile ka dhyan rakhna"):
 *   * Pickup / Motion Accelerometer trigger -> SILENT front-camera intruder photo saved to Gallery/JARVIS_Security/
 *   * Unauthorized Voice Commands -> refuses ("Jab tak Boss wapas nahi aate..."), snaps photo,
 *     and after 3 attempts auto-locks phone + siren + SOS SMS (+91)!
 */
object JarvisSecurityGuardian {

    private const val PREFS = "jarvis_v17_sec"
    private const val KEY_TOUCH_GUARD = "touch_guard_on"
    private const val KEY_SECURITY_ARMED = "security_armed"
    private const val KEY_AWAY_GUARD = "away_guard_on"
    private const val KEY_INTRUDER_COUNT = "intruder_count"
    private const val KEY_LAST_INTRUDER_TIME = "last_intruder_time"
    private const val KEY_LAST_INTRUDER_FILE = "last_intruder_file"
    private const val KEY_SOS_PHONE = "sos_phone"
    private const val KEY_AUTO_REPLY = "social_auto_reply"
    private const val KEY_AWAY_STATUS = "away_status_msg"
    private const val KEY_CLAP_WAKE = "clap_wake_on"
    private const val KEY_JARVIS_STYLE = "jarvis_voice_style"
    private const val KEY_AWAY_TARGET_NAME = "away_target_name"
    private const val KEY_OWNER_PHOTO_URI = "owner_photo_uri"

    private var shieldView: View? = null
    private var sensorManager: SensorManager? = null
    private var motionListener: SensorEventListener? = null
    private var warningCount = 0
    private var unauthStrikeCount = 0
    private var lastTriggerMs = 0L
    private val mainHandler = Handler(Looper.getMainLooper())

    fun isTouchGuardOn(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_TOUCH_GUARD, false)

    fun isSecurityArmed(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SECURITY_ARMED, false)

    fun isAwayGuardOn(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AWAY_GUARD, false)

    fun getIntruderCount(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_INTRUDER_COUNT, 0)

    fun getLastIntruderTime(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST_INTRUDER_TIME, "") ?: ""

    private fun recordIntruderEvent(ctx: Context, fileName: String?) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val count = prefs.getInt(KEY_INTRUDER_COUNT, 0) + 1
        val stamp = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
        prefs.edit()
            .putInt(KEY_INTRUDER_COUNT, count)
            .putString(KEY_LAST_INTRUDER_TIME, stamp)
            .apply { if (!fileName.isNullOrBlank()) putString(KEY_LAST_INTRUDER_FILE, fileName) }
            .apply()
    }

    fun isAutoReplyOn(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_REPLY, false)

    fun isClapWakeOn(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_CLAP_WAKE, false)

    fun getAwayTargetName(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_AWAY_TARGET_NAME, "") ?: ""

    fun setAwayTargetName(ctx: Context, name: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_AWAY_TARGET_NAME, name.trim()).apply()
    }

    fun getOwnerPhotoUri(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_OWNER_PHOTO_URI, "") ?: ""

    fun setOwnerPhotoUri(ctx: Context, uri: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_OWNER_PHOTO_URI, uri.trim()).apply()
    }

    fun triggerDirectSos(ctx: Context, targetName: String? = null, onSpeak: (String) -> Unit) {
        soundShortSiren(ctx)
        JarvisIntruderCamera.captureSilentFrontPhoto(ctx) { saved ->
            recordIntruderEvent(ctx, saved)
        }
        val nameToUse = targetName?.takeIf { it.isNotBlank() } ?: getAwayTargetName(ctx)
        var resolvedPhone = getSosPhone(ctx)
        if (nameToUse.isNotBlank()) {
            try {
                val c = ctx.contentResolver.query(
                    android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    "${android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                    arrayOf("%$nameToUse%"),
                    null
                )
                c?.use {
                    if (it.moveToFirst()) {
                        val num = it.getString(1)
                        if (!num.isNullOrBlank()) resolvedPhone = num
                    }
                }
            } catch (_: Throwable) {}
        }
        val alertText = "EMERGENCY SOS ALERT from Shubham's phone! Immediate attention needed. Please call back right away!"
        if (resolvedPhone.isNotBlank()) {
            try {
                val sm = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java)
                else @Suppress("DEPRECATION") SmsManager.getDefault()
                sm?.sendTextMessage(resolvedPhone, null, alertText, null, null)
            } catch (_: Throwable) {}
            try {
                val clean = resolvedPhone.replace("[^0-9+]".toRegex(), "")
                val waNum = if (clean.startsWith("+")) clean.drop(1) else if (clean.length == 10) "91$clean" else clean
                // Queue Accessibility auto-tap SEND so WhatsApp sends automatically!
                try {
                    JarvisAccessibilityService.instance?.queueWhatsAppDirectSend(alertText)
                } catch (_: Throwable) {}
                val waUri = android.net.Uri.parse("https://wa.me/$waNum?text=" + android.net.Uri.encode(alertText))
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, waUri)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(intent)
            } catch (_: Throwable) {}
            onSpeak("SOS Siren baj raha hai aur alert ${if (nameToUse.isNotBlank()) nameToUse else "SOS contact"} ko bhej diya gaya hai!")
        } else {
            onSpeak("SOS Siren baj raha hai! Controls mein SOS mobile number ya target contact naam daal do.")
        }
    }

    fun setClapWakeOn(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_CLAP_WAKE, on).apply()
    }

    fun setAutoReplyOn(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_AUTO_REPLY, on).apply()
    }

    fun getAwayStatus(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_AWAY_STATUS, "Abhi busy hu, thodi der me reply karunga.")
            ?: "Abhi busy hu, thodi der me reply karunga."

    fun setAwayStatus(ctx: Context, msg: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_AWAY_STATUS, msg.trim()).apply()
    }

    fun getSosPhone(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SOS_PHONE, "") ?: ""

    fun setSosPhone(ctx: Context, phone: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_SOS_PHONE, phone.trim()).apply()
    }

    fun getJarvisVoiceStyle(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_JARVIS_STYLE, "bhaichara") ?: "bhaichara"

    fun setJarvisVoiceStyle(ctx: Context, style: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_JARVIS_STYLE, style).apply()
    }

    /**
     * Enables/Disables Away Protection Shield ("main bahar ja raha hoon, mobile ka dhyan rakhna")
     */
    fun setAwayGuard(ctx: Context, enable: Boolean, onIntruderSpeak: (String) -> Unit): String {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (enable) {
            warningCount = 0
            unauthStrikeCount = 0
            prefs.edit()
                .putBoolean(KEY_AWAY_GUARD, true)
                .putBoolean(KEY_SECURITY_ARMED, true)
                .putInt(KEY_INTRUDER_COUNT, 0)
                .putString(KEY_LAST_INTRUDER_TIME, "")
                .apply()
            startMotionSensor(ctx, onIntruderSpeak)
            return "Ji Boss, aap befikar jaaiye! Protection Shield ON hai. Koi phone ko touch karega toh uski photo Gallery mein save hogi, aur kisi ne 3 baar command dene ki koshish ki toh main phone lock kar dunga."
        } else {
            val count = getIntruderCount(ctx)
            val lastAt = getLastIntruderTime(ctx)
            prefs.edit()
                .putBoolean(KEY_AWAY_GUARD, false)
                .putBoolean(KEY_SECURITY_ARMED, false)
                .apply()
            stopMotionSensor()
            removeTouchShieldOverlay(ctx)
            warningCount = 0
            unauthStrikeCount = 0
            return if (count > 0) {
                "Welcome back Boss! Aapki absence mein $count baar kisi ne phone touch ya command karne ki koshish ki (last: $lastAt). Intruder photo Gallery ke JARVIS_Security folder mein save hai!"
            } else {
                "Welcome back Boss! Protection Shield OFF kar diya. Aapka phone bilkul safe raha."
            }
        }
    }

    /**
     * Handles ANY unauthorized voice command while Protection Shield / Away Mode is ON.
     * - Strike 1 & 2: Refuse + silently capture intruder front-camera photo
     * - Strike 3: Refuse + photo + siren + SOS SMS + auto-lock phone!
     */
    fun handleUnauthorizedCommand(ctx: Context): String {
        unauthStrikeCount++
        JarvisIntruderCamera.captureSilentFrontPhoto(ctx) { saved ->
            recordIntruderEvent(ctx, saved)
        }
        return if (unauthStrikeCount >= 3) {
            unauthStrikeCount = 0
            soundShortSiren()
            sendSosAlert(ctx, "JARVIS Security Alert: 3 unauthorized voice commands detected on Shubham's phone! Locking now.")
            lockPhoneNow(ctx)
            "Teesra unauthorized attempt detect hua! Phone lock kiya ja raha hai aur Boss ko alert bhej diya gaya hai."
        } else {
            "Jab tak Boss wapas nahi aate, main koi command run nahi karunga. Warning $unauthStrikeCount of 3."
        }
    }

    fun toggleTouchGuard(ctx: Context, enable: Boolean, onWarn: ((String) -> Unit)? = null): String {
        if (enable && Build.VERSION.SDK_INT >= 23 && !android.provider.Settings.canDrawOverlays(ctx)) {
            runCatching {
                val i = android.content.Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:${ctx.packageName}")
                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
            }
            return "Pehle Display Overlay permission ON karein Boss, phir Touch Guard chalega!"
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_TOUCH_GUARD, enable).apply()
        if (enable) {
            showTouchShieldOverlay(ctx, onWarn)
            return "Touch Guard ON ho gaya Boss! Screen ab protected hai."
        } else {
            removeTouchShieldOverlay(ctx)
            return "Touch Guard OFF kar diya Boss."
        }
    }

    fun armSecurity(ctx: Context, arm: Boolean, onIntruder: (String) -> Unit): String {
        return setAwayGuard(ctx, arm, onIntruder)
    }

    private fun startMotionSensor(ctx: Context, onIntruder: (String) -> Unit) {
        stopMotionSensor()
        try {
            val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            val listener = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent?) {
                    e ?: return
                    if (!isSecurityArmed(ctx) && !isAwayGuardOn(ctx)) return
                    val mag = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2])
                    val now = System.currentTimeMillis()
                    if (mag > 12.6f && now - lastTriggerMs > 8000L) {
                        lastTriggerMs = now
                        // Silent front-camera intruder photo saved to Gallery/JARVIS_Security/
                        JarvisIntruderCamera.captureSilentFrontPhoto(ctx) { saved ->
                            recordIntruderEvent(ctx, saved)
                        }
                        triggerIntruderEscalation(ctx, "phone uthane ya hilane ki koshish", onIntruder)
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_NORMAL)
            sensorManager = sm
            motionListener = listener
        } catch (_: Throwable) { }
    }

    private fun stopMotionSensor() {
        try {
            motionListener?.let { sensorManager?.unregisterListener(it) }
        } catch (_: Throwable) { }
        motionListener = null
    }

    fun triggerIntruderEscalation(ctx: Context, reason: String, onSpeak: (String) -> Unit) {
        warningCount++
        if (warningCount == 1) {
            onSpeak("Warning! Ye phone protected hai. Kripya bina Boss ki permission touch mat karein.")
        } else {
            onSpeak("Unauthorized access detected! Phone lock kiya ja raha hai aur owner ko alert bheja ja raha hai.")
            soundShortSiren()
            sendSosAlert(ctx, "JARVIS Security Alert: $reason detected on Shubham's phone.")
            lockPhoneNow(ctx)
            warningCount = 0
        }
    }

    fun soundShortSiren(ctx: Context? = null) {
        try {
            if (ctx != null) {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                if (am != null) {
                    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                    try { am.setStreamVolume(AudioManager.STREAM_ALARM, maxVol, 0) } catch (_: Throwable) {}
                }
            }
            val tg = ToneGenerator(AudioManager.STREAM_ALARM, 100)
            tg.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 2400)
            mainHandler.postDelayed({
                try { tg.startTone(ToneGenerator.TONE_CDMA_HIGH_L, 1400) } catch (_: Throwable) {}
            }, 2500L)
            mainHandler.postDelayed({ try { tg.release() } catch (_: Throwable) {} }, 4100L)
        } catch (_: Throwable) { }
    }

    @Suppress("DEPRECATION")
    private fun sendSosAlert(ctx: Context, text: String) {
        val phone = getSosPhone(ctx)
        if (phone.isBlank()) return
        try {
            val sm = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java)
            else SmsManager.getDefault()
            sm?.sendTextMessage(phone, null, text, null, null)
        } catch (_: Throwable) { }
        try {
            var digits = phone.replace(Regex("[^0-9]"), "")
            if (digits.length == 10) digits = "91$digits"
            if (digits.length >= 10) {
                JarvisAccessibilityService.instance?.queueWhatsAppDirectSend(text)
                val waUrl = "https://api.whatsapp.com/send?phone=$digits&text=${android.net.Uri.encode(text)}"
                val i = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(waUrl)).apply {
                    setPackage("com.whatsapp")
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(i)
            }
        } catch (_: Throwable) { }
    }

    fun lockPhoneNow(ctx: Context): Boolean {
        return try {
            val svc = JarvisAccessibilityService.instance
            if (svc != null && Build.VERSION.SDK_INT >= 28) {
                svc.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            } else false
        } catch (_: Throwable) { false }
    }

    private fun showTouchShieldOverlay(ctx: Context, onWarn: ((String) -> Unit)?) {
        mainHandler.post {
            try {
                if (shieldView != null) return@post
                val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val density = ctx.resources.displayMetrics.density
                val tv = TextView(ctx).apply {
                    text = "🛡️ TOUCH GUARD ACTIVE\nHold 2s or say \"Touch Guard off\""
                    setTextColor(Color.parseColor("#B3FFFFFF"))
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setBackgroundColor(Color.parseColor("#40030914"))
                    setPadding((16 * density).toInt(), (16 * density).toInt(), (16 * density).toInt(), (16 * density).toInt())
                }
                var downAt = 0L
                tv.setOnTouchListener { _, ev ->
                    when (ev.action) {
                        MotionEvent.ACTION_DOWN -> {
                            downAt = System.currentTimeMillis()
                            if (isSecurityArmed(ctx) || isAwayGuardOn(ctx)) {
                                JarvisIntruderCamera.captureSilentFrontPhoto(ctx) { saved ->
                                    recordIntruderEvent(ctx, saved)
                                }
                                triggerIntruderEscalation(ctx, "Touch Guard tamper", { msg -> onWarn?.invoke(msg) })
                            }
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (System.currentTimeMillis() - downAt >= 1800L) {
                                toggleTouchGuard(ctx, false, onWarn)
                            }
                            true
                        }
                        else -> true
                    }
                }
                val lp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    else WindowManager.LayoutParams.TYPE_PHONE,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                )
                wm.addView(tv, lp)
                shieldView = tv
            } catch (_: Throwable) { }
        }
    }

    private fun removeTouchShieldOverlay(ctx: Context) {
        mainHandler.post {
            try {
                val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                shieldView?.let { wm.removeView(it) }
            } catch (_: Throwable) { }
            shieldView = null
        }
    }
}
