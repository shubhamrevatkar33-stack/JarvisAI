package com.shubhamrevatkar.jarvis.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.shubhamrevatkar.jarvis.core.JarvisSocialStore
import java.util.concurrent.CopyOnWriteArrayList

data class CapturedNotification(
    val app: String,
    val title: String,
    val text: String,
    val time: Long
)

class JarvisNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        val appName = when {
            pkg.contains("gm") || pkg.contains("mail") || pkg.contains("outlook") -> "Email"
            pkg.contains("whatsapp") -> "WhatsApp"
            pkg.contains("instagram") -> "Instagram"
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
    }

    companion object {
        val recent = CopyOnWriteArrayList<CapturedNotification>()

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
