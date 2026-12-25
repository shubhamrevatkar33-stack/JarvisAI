package com.shubhamrevatkar.jarvis.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.core.content.ContextCompat
import android.net.Uri
import android.provider.AlarmClock
import android.view.KeyEvent
import com.shubhamrevatkar.jarvis.service.JarvisAccessibilityService
import com.shubhamrevatkar.jarvis.service.JarvisReminderReceiver

class JarvisActionExecutor(private val context: Context) {

    fun execute(action: JarvisAction): String = when (action) {
        is JarvisAction.ChatReply -> action.reply
        is JarvisAction.PlayYouTube -> { openYouTubeSearch(action.query); action.reply }
        is JarvisAction.MediaControl -> { sendMediaKey(action.command); action.reply }
        is JarvisAction.SendMessage -> launchMessaging(action.platform, action.recipient, action.message)
        is JarvisAction.OpenApp -> if (openAppByName(action.appName)) action.reply else "${action.appName} app nahi mila, boss."
        is JarvisAction.SystemControl -> {
            val cmd = action.command.uppercase()
            if (cmd == "VOLUME_UP" || cmd == "VOLUME_DOWN") { adjustVolume(cmd == "VOLUME_UP"); action.reply }
            else {
                val ok = JarvisAccessibilityService.instance?.performGlobalCommand(cmd) ?: false
                if (ok) action.reply else "Is action ke liye Accessibility ON karein, boss."
            }
        }
        is JarvisAction.BusyMode -> {
            JarvisPrefs.setBusyModeEnabled(context, action.enabled)
            if (action.customMessage.isNotBlank()) JarvisPrefs.setBusyMessage(context, action.customMessage)
            action.reply
        }
        is JarvisAction.SetReminder -> { scheduleReminder(action.title, action.minutes); action.reply }
        is JarvisAction.RememberFact -> {
            JarvisMemory.addFact(context, action.fact)
            val cat = JarvisNeuralSchema.inferCategory(action.fact)
            JarvisNeuralSchema.addNode(context, cat, action.fact)
            "Neural Schema [$cat] mein save kar liya, boss: ${action.fact}"
        }
        is JarvisAction.NeuralRoutine -> runNeuralRoutine(action.name, action.reply)
        is JarvisAction.MapsNavigate -> JarvisLocationHelper.navigateTo(context, action.destination)
        is JarvisAction.LiveLocation -> JarvisLocationHelper.openLiveLocationOnMaps(context)
        is JarvisAction.PcCommand -> action.reply
        is JarvisAction.SwitchPersona -> { JarvisPrefs.setPersona(context, action.persona); action.reply }
        is JarvisAction.TorchToggle -> JarvisDeviceHelper.setTorch(context, action.enabled)
        is JarvisAction.RingerToggle -> JarvisDeviceHelper.setRingerMode(context, action.silent)
        is JarvisAction.SetAlarm -> { setClockAlarm(action.hour, action.minute, action.label); action.reply }
        is JarvisAction.WeatherCheck -> action.reply
        is JarvisAction.CallContact -> callContactNow(action.recipient)
        is JarvisAction.WakeUnlock -> JarvisScreenHelper.wakeAndPromptUnlock(context)
        is JarvisAction.ScreenGesture -> {
            val ok = JarvisAccessibilityService.instance?.performScreenGesture(action.gesture, action.targetText) ?: false
            if (ok) action.reply else "Is action ke liye Accessibility Service ON karein, boss."
        }
    }



    private fun runNeuralRoutine(name: String, reply: String): String {
        return when (name.uppercase()) {
            "SLEEP" -> {
                JarvisPrefs.setBusyModeEnabled(context, true)
                sendMediaKey("PAUSE")
                reply
            }
            "FOCUS" -> {
                JarvisPrefs.setBusyModeEnabled(context, true)
                scheduleReminder("Focus break", 45)
                reply
            }
            "MORNING" -> {
                JarvisPrefs.setBusyModeEnabled(context, false)
                reply
            }
            else -> reply
        }
    }

    private fun callContactNow(rawRecipient: String): String {
        val contact = JarvisContactHelper.findContact(context, rawRecipient)
        val englishName = JarvisContactHelper.toEnglishSearchName(rawRecipient)
        if (contact == null) {
            return "$englishName contact list mein nahi mila, boss. Contacts permission ON hai?"
        }
        val uri = Uri.parse("tel:+${contact.phoneDigits}")
        val hasCallPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val intent = Intent(if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (hasCallPerm) if (JarvisPrefs.isLisa(context)) "${contact.displayName} ko call laga rahi hoon, boss." else "${contact.displayName} ko call laga raha hoon, boss."
            else "${contact.displayName} ka number dialer mein khol diya hai, boss."
        } catch (e: Exception) {
            "Call lagane mein error aaya: ${e.message}"
        }
    }

    private fun setClockAlarm(hour: Int, minute: Int, label: String) {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "JARVIS Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (_: Exception) { }
    }

    private fun scheduleReminder(title: String, minutes: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, JarvisReminderReceiver::class.java).putExtra("title", title)
        val pi = PendingIntent.getBroadcast(
            context, (System.currentTimeMillis() % 10000).toInt(), intent, PendingIntent.FLAG_IMMUTABLE
        )
        am.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + minutes * 60_000L, pi)
    }

    private fun openYouTubeSearch(query: String) {
        val cleanQuery = query.trim()
        val acc = JarvisAccessibilityService.instance
        if (acc != null) acc.queueYouTubeAutoPlay()

        // Try direct YouTube search intent first (opens YouTube search list cleanly)
        val ytIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", cleanQuery)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(ytIntent)
        } catch (_: Exception) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(cleanQuery)}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        }
    }

    private fun sendMediaKey(command: String) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val key = when (command.uppercase()) {
            "PLAY" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "STOP" -> KeyEvent.KEYCODE_MEDIA_STOP
            "NEXT" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "PREVIOUS" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PAUSE
        }
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }

    private fun launchMessaging(platform: String, recipient: String, message: String): String {
        val isIg = platform.uppercase() == "INSTAGRAM"
        val englishRecipient = JarvisContactHelper.toEnglishSearchName(recipient)
        val acc = JarvisAccessibilityService.instance

        if (!isIg) {
            // BEST PATH: Resolve exact English contact phone number -> open WhatsApp chat directly with message pre-filled!
            val contact = JarvisContactHelper.findContact(context, recipient)
            if (contact != null) {
                val url = "https://api.whatsapp.com/send?phone=${contact.phoneDigits}&text=${Uri.encode(message)}"
                val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    setPackage("com.whatsapp")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return try {
                    if (acc != null) acc.queueWhatsAppDirectSend(message)
                    context.startActivity(waIntent)
                    if (acc != null) if (JarvisPrefs.isLisa(context)) "${contact.displayName} ko WhatsApp message bhej rahi hoon, boss." else "${contact.displayName} ko WhatsApp message bhej raha hoon, boss."
                    else "${contact.displayName} ki chat message ke saath khol di hai. Auto-send ke liye Accessibility ON karein."
                } catch (_: Exception) {
                    launchFallbackSearch("WHATSAPP", englishRecipient, message)
                }
            }
            return launchFallbackSearch("WHATSAPP", englishRecipient, message)
        }

        return launchFallbackSearch("INSTAGRAM", englishRecipient, message)
    }

    private fun launchFallbackSearch(platform: String, englishRecipient: String, message: String): String {
        val pkg = if (platform == "INSTAGRAM") "com.instagram.android" else "com.whatsapp"
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: return "${platform.lowercase()} install nahi hai, boss."
        val acc = JarvisAccessibilityService.instance
        if (acc != null) acc.queueSendMessage(platform, englishRecipient, message)
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return if (acc != null) if (JarvisPrefs.isLisa(context)) "$platform par $englishRecipient ko search karke message bhej rahi hoon, boss." else "$platform par $englishRecipient ko search karke message bhej raha hoon, boss."
        else "$platform khol diya hai. Auto-type & send ke liye Accessibility ON karein."
    }

    private fun openAppByName(appName: String): Boolean {
        val target = JarvisContactHelper.toEnglishSearchName(appName).lowercase().trim()
        val pm = context.packageManager
        for (app in pm.getInstalledApplications(0)) {
            val label = pm.getApplicationLabel(app).toString().lowercase()
            if (label.contains(target) || app.packageName.lowercase().contains(target)) {
                val i = pm.getLaunchIntentForPackage(app.packageName) ?: continue
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                return true
            }
        }
        return false
    }

    private fun adjustVolume(increase: Boolean) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (increase) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
    }
}
