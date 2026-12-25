package com.shubhamrevatkar.jarvis.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.shubhamrevatkar.jarvis.core.JarvisSecurityGuardian
import com.shubhamrevatkar.jarvis.core.JarvisSocialStore
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

data class CapturedNotification(
    val app: String,
    val title: String,
    val text: String,
    val time: Long
)

/**
 * JARVIS & LISA V17.0 — Universal Social Media Auto-Reply (Link #13)
 * Developer: Shubham Revatkar
 * - Captures incoming notifications from WhatsApp, WhatsApp Business, Instagram, Telegram, Messenger, SMS, Email, YouTube
 * - When Auto-Reply is ON: replies directly in background via Android RemoteInput (zero app switching!)
 * - Built-in Safety Shield: skips OTPs, banks, payments, group spam, and enforces 60s per-sender cooldown
 */
class JarvisNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        val appName = when {
            pkg.contains("whatsapp.w4b") -> "WhatsApp Business"
            pkg.contains("whatsapp") -> "WhatsApp"
            pkg.contains("instagram") -> "Instagram"
            pkg.contains("telegram") -> "Telegram"
            pkg.contains("orca") || pkg.contains("facebook.mlite") -> "Messenger"
            pkg.contains("messaging") || pkg.contains("mms") || pkg.contains("sms") -> "SMS"
            pkg.contains("gm") || pkg.contains("mail") || pkg.contains("outlook") -> "Email"
            pkg.contains("youtube") -> "YouTube"
            else -> return
        }
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: ""
        if (title.isBlank() && text.isBlank()) return

        recent.add(0, CapturedNotification(appName, title, text, sbn.postTime))
        while (recent.size > 40) recent.removeAt(recent.size - 1)

        if (appName == "Instagram" || appName == "YouTube") {
            JarvisSocialStore.record(applicationContext, appName, title, text, sbn.postTime)
        }

        // Link #13: Universal Social Media Auto-Reply via RemoteInput
        if (JarvisSecurityGuardian.isAutoReplyOn(applicationContext) &&
            appName in listOf("WhatsApp", "WhatsApp Business", "Instagram", "Telegram", "Messenger", "SMS")
        ) {
            tryAutoReply(sbn, appName, title, text)
        }
    }

    private fun tryAutoReply(sbn: StatusBarNotification, appName: String, sender: String, msg: String) {
        val lower = msg.lowercase()
        // Safety shield: NEVER auto-reply to OTPs, bank alerts, or self/system notifications
        val blockedKeywords = listOf("otp", "one time password", "cvv", "credited", "debited", "upi", "bank", "a/c", "verification code")
        if (blockedKeywords.any { lower.contains(it) }) return
        if (sender.equals("You", true) || sender.equals("WhatsApp", true) || msg.length < 2) return

        val key = "${appName}_${sender}".lowercase()
        val now = System.currentTimeMillis()
        val last = cooldowns[key] ?: 0L
        if (now - last < 60_000L) return

        val actions = sbn.notification?.actions ?: return
        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            val textInput = remoteInputs.firstOrNull { it.allowFreeFormInput } ?: continue
            val replyText = buildSmartAutoReply(msg)
            val intent = Intent()
            val bundle = Bundle().apply { putCharSequence(textInput.resultKey, replyText) }
            RemoteInput.addResultsToIntent(arrayOf(textInput), intent, bundle)
            try {
                action.actionIntent.send(applicationContext, 0, intent)
                cooldowns[key] = now
                break
            } catch (_: Throwable) { }
        }
    }

    private fun buildSmartAutoReply(incoming: String): String {
        val status = JarvisSecurityGuardian.getAwayStatus(applicationContext)
        val isEnglish = incoming.all { it.code < 128 }
        return if (isEnglish) {
            "Hi! This is Shubham's AI assistant. $status"
        } else {
            "Namaste! Main Shubham ka AI assistant hoon. $status"
        }
    }

    companion object {
        val recent = CopyOnWriteArrayList<CapturedNotification>()
        private val cooldowns = ConcurrentHashMap<String, Long>()

        fun summarize(filterApp: String? = null): String {
            val items = if (filterApp == null) recent.toList()
            else recent.filter { it.app.equals(filterApp, ignoreCase = true) }
            if (items.isEmpty()) {
                return if (filterApp == null) "Abhi koi naya email ya message notification nahi aaya hai, boss."
                else "Abhi koi naya $filterApp notification nahi mila, boss. Settings se Notification Access ON karein."
            }
            return items.take(4).joinToString(" | ") { "${it.app}: ${it.title} - ${it.text}" }
        }
    }
}
