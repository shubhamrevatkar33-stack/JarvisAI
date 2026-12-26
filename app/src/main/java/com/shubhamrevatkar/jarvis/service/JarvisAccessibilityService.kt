package com.shubhamrevatkar.jarvis.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.shubhamrevatkar.jarvis.core.JarvisContactHelper

/**
 * JARVIS Accessibility Controller v6.0 — Developer: Shubham Revatkar
 * - Direct WhatsApp Send (for api.whatsapp.com/send deep links — zero search lag!)
 * - Hindi Devanagari -> English Roman fallback search for WhatsApp & Instagram
 * - Reliable YouTube first-video auto-play (English + Hindi UI + duration format)
 */
class JarvisAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    private enum class PendingTaskType {
        NONE,
        YOUTUBE_AUTO_PLAY_FIRST,
        WHATSAPP_DIRECT_SEND,
        SEND_CHAT_MESSAGE
    }

    private var pendingTask = PendingTaskType.NONE
    private var pendingPkg = ""
    private var pendingRecipient = ""
    private var pendingRecipientAlt = ""
    private var pendingMessage = ""
    private var step = 0
    private var expiresAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
        instance = null
    }

    override fun onInterrupt() = clearTask()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (pendingTask == PendingTaskType.NONE) return
        if (System.currentTimeMillis() > expiresAt) { clearTask(); return }
        processStep()
    }

    private fun schedulePoll(delayMs: Long = 600L) {
        handler.removeCallbacks(pollRunnable)
        handler.postDelayed(pollRunnable, delayMs)
    }

    private val pollRunnable = Runnable {
        if (pendingTask != PendingTaskType.NONE && System.currentTimeMillis() <= expiresAt) {
            processStep()
            if (pendingTask != PendingTaskType.NONE) schedulePoll(650L)
        } else {
            clearTask()
        }
    }

    fun queueYouTubeAutoPlay() {
        pendingTask = PendingTaskType.YOUTUBE_AUTO_PLAY_FIRST
        pendingPkg = "com.google.android.youtube"
        expiresAt = System.currentTimeMillis() + 14_000L
        schedulePoll(1900L)
    }

    fun queueWhatsAppDirectSend(message: String) {
        pendingTask = PendingTaskType.WHATSAPP_DIRECT_SEND
        pendingPkg = "com.whatsapp"
        pendingMessage = message.trim()
        step = 0
        expiresAt = System.currentTimeMillis() + 18_000L
        schedulePoll(1200L)
    }

    fun queueSendMessage(platform: String, recipient: String, message: String) {
        val englishName = JarvisContactHelper.toEnglishSearchName(recipient)
        pendingPkg = if (platform.uppercase() == "INSTAGRAM") "com.instagram.android" else "com.whatsapp"
        pendingRecipient = englishName.ifBlank { recipient.trim() }
        pendingRecipientAlt = recipient.trim()
        pendingMessage = message.trim()
        pendingTask = PendingTaskType.SEND_CHAT_MESSAGE
        step = 0
        expiresAt = System.currentTimeMillis() + 32_000L
        schedulePoll(950L)
    }

    fun performGlobalCommand(command: String): Boolean = when (command.uppercase()) {
        "HOME" -> performGlobalAction(GLOBAL_ACTION_HOME)
        "BACK" -> performGlobalAction(GLOBAL_ACTION_BACK)
        "RECENTS" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
        "NOTIFICATIONS" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        "SCREENSHOT" -> if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) else false
        else -> false
    }


    fun performScreenGesture(gesture: String, targetText: String = ""): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()
        return when (gesture.uppercase()) {
            "SCROLL_DOWN" -> swipePath(w * 0.5f, h * 0.78f, w * 0.5f, h * 0.25f, 360L)
            "SCROLL_UP" -> swipePath(w * 0.5f, h * 0.28f, w * 0.5f, h * 0.78f, 360L)
            "SWIPE_LEFT" -> swipePath(w * 0.85f, h * 0.5f, w * 0.15f, h * 0.5f, 300L)
            "SWIPE_RIGHT" -> swipePath(w * 0.15f, h * 0.5f, w * 0.85f, h * 0.5f, 300L)
            "SELECT_FIRST" -> {
                val root = rootInActiveWindow ?: return false
                val firstImg = findFirst(root) { n ->
                    val d = n.contentDescription?.toString()?.lowercase() ?: ""
                    val cls = n.className?.toString()?.lowercase() ?: ""
                    n.isClickable && (cls.contains("image") || d.contains("photo") || d.contains("image") || d.contains("video") || d.contains("फोटो"))
                }
                if (firstImg != null) { firstImg.performAction(AccessibilityNodeInfo.ACTION_CLICK); true }
                else tapPoint(w * 0.22f, h * 0.30f)
            }
            "TAP_TEXT" -> {
                val root = rootInActiveWindow ?: return false
                val q = targetText.lowercase().trim()
                val match = findFirst(root) { n ->
                    val t = (n.text?.toString() ?: "").lowercase()
                    val d = (n.contentDescription?.toString() ?: "").lowercase()
                    (t.contains(q) || d.contains(q)) && q.isNotBlank()
                }
                if (match != null) {
                    var target: AccessibilityNodeInfo? = match
                    while (target != null && !target.isClickable) target = target.parent
                    target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
                } else false
            }
            else -> false
        }
    }

    private fun swipePath(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long): Boolean {
        val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun tapPoint(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 80L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun processStep() {
        val root = rootInActiveWindow ?: return
        when (pendingTask) {
            PendingTaskType.YOUTUBE_AUTO_PLAY_FIRST -> handleYouTube(root)
            PendingTaskType.WHATSAPP_DIRECT_SEND -> handleWhatsAppDirectSend(root)
            PendingTaskType.SEND_CHAT_MESSAGE -> handleChat(root)
            PendingTaskType.NONE -> Unit
        }
    }

    private fun handleWhatsAppDirectSend(root: AccessibilityNodeInfo) {
        val pkg = root.packageName?.toString() ?: return
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return

        // If message box is empty for any reason, fill it first
        val msgBox = findFirst(root) { n ->
            val id = n.viewIdResourceName?.lowercase() ?: ""
            id == "com.whatsapp:id/entry" || id == "com.whatsapp.w4b:id/entry"
        }
        if (msgBox != null && pendingMessage.isNotBlank()) {
            val currentTxt = msgBox.text?.toString()?.trim() ?: ""
            if (currentTxt.isEmpty() || currentTxt.equals("Message", ignoreCase = true)) {
                injectText(msgBox, pendingMessage)
                schedulePoll(450L)
                return
            }
        }

        val sendBtn = findFirst(root) { n ->
            val id = n.viewIdResourceName?.lowercase() ?: ""
            val d = n.contentDescription?.toString()?.lowercase() ?: ""
            val isSend = id == "com.whatsapp:id/send" || id == "com.whatsapp.w4b:id/send" ||
                d == "send" || d.contains("send") || d.contains("भेज")
            isSend && (n.isClickable || n.parent?.isClickable == true)
        }
        if (sendBtn != null) {
            val target = if (sendBtn.isClickable) sendBtn else sendBtn.parent
            val clicked = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
            if (!clicked) {
                val rect = android.graphics.Rect()
                (target ?: sendBtn).getBoundsInScreen(rect)
                if (!rect.isEmpty) {
                    tapPoint(rect.exactCenterX(), rect.exactCenterY())
                }
            }
            Log.i(TAG, "WhatsApp direct message sent! clicked=$clicked")
            clearTask()
        } else {
            schedulePoll(350L)
        }
    }

    private fun handleYouTube(root: AccessibilityNodeInfo) {
        if (root.packageName?.toString() != "com.google.android.youtube") return
        val first = findFirst(root) { node ->
            val d = node.contentDescription?.toString()?.lowercase() ?: ""
            val isDuration = d.contains(":") && d.any { it.isDigit() }
            val hasKeyword = d.contains("minute") || d.contains("views") || d.contains("ago") ||
                d.contains("second") || d.contains("मिनट") || d.contains("व्यू") ||
                d.contains("पहले") || d.contains("सेकंड") || d.contains("play video")
            node.isClickable && d.length > 14 && (hasKeyword || isDuration) &&
                !d.contains("search") && !d.contains("filter") && !d.contains("voice") &&
                !d.contains("home") && !d.contains("shorts")
        }
        if (first != null) {
            first.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            Log.i(TAG, "YouTube first video clicked!")
            clearTask()
        }
    }

    private fun handleChat(root: AccessibilityNodeInfo) {
        val pkg = root.packageName?.toString() ?: return
        if (pkg != pendingPkg && !(pendingPkg == "com.whatsapp" && pkg == "com.whatsapp.w4b")) return

        when (step) {
            0 -> {
                val search = findFirst(root) { n ->
                    val d = n.contentDescription?.toString()?.lowercase() ?: ""
                    val t = n.text?.toString()?.lowercase() ?: ""
                    val id = n.viewIdResourceName?.lowercase() ?: ""
                    id.contains("menuitem_search") ||
                        id.contains("action_bar_search_edit_text") ||
                        (n.isEditable && (d.contains("search") || t.contains("search") || d.contains("खोज"))) ||
                        (n.isClickable && (d == "search" || d.contains("direct") || d.contains("messages") || d.contains("खोज")))
                }
                if (search != null) {
                    if (search.isEditable) {
                        injectText(search, pendingRecipient)
                        step = 2
                    } else {
                        search.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        step = 1
                    }
                    schedulePoll(750L)
                }
            }
            1 -> {
                val box = findFirst(root) { it.isEditable }
                if (box != null) {
                    injectText(box, pendingRecipient)
                    step = 2
                    schedulePoll(950L)
                }
            }
            2 -> {
                val r1 = pendingRecipient.lowercase()
                val r2 = pendingRecipientAlt.lowercase()
                val match = findFirst(root) { n ->
                    val label = (n.text?.toString() ?: "").lowercase()
                    !n.isEditable && label.isNotBlank() && (
                        (r1.isNotBlank() && label.contains(r1)) ||
                        (r2.isNotBlank() && label.contains(r2)) ||
                        (r1.contains(" ") && label.contains(r1.substringBefore(" ")))
                    )
                }
                if (match != null) {
                    var target: AccessibilityNodeInfo? = match
                    while (target != null && !target.isClickable) target = target.parent
                    target?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    step = 3
                    schedulePoll(1100L)
                }
            }
            3 -> {
                val msgBox = findFirst(root) { n ->
                    val id = n.viewIdResourceName?.lowercase() ?: ""
                    val hint = n.hintText?.toString()?.lowercase() ?: ""
                    val cls = n.className?.toString() ?: ""
                    id == "com.whatsapp:id/entry" ||
                        id == "com.whatsapp.w4b:id/entry" ||
                        (n.isEditable && (cls.contains("EditText") || hint.contains("message") || hint.contains("मैसेज") || hint.contains("type")))
                }
                if (msgBox != null && pendingMessage.isNotBlank()) {
                    msgBox.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    injectText(msgBox, pendingMessage)
                    step = 4
                    schedulePoll(600L)
                } else if (pendingMessage.isBlank()) {
                    clearTask()
                }
            }
            4 -> {
                val sendBtn = findFirst(root) { n ->
                    val id = n.viewIdResourceName?.lowercase() ?: ""
                    val d = n.contentDescription?.toString()?.lowercase() ?: ""
                    val t = n.text?.toString()?.lowercase() ?: ""
                    n.isClickable && (
                        id == "com.whatsapp:id/send" ||
                        id == "com.whatsapp.w4b:id/send" ||
                        d == "send" || d.contains("send") || d.contains("भेज") || t == "send"
                    )
                }
                if (sendBtn != null) {
                    sendBtn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    Log.i(TAG, "Message sent automatically on $pkg")
                    clearTask()
                }
            }
        }
    }

    private fun injectText(node: AccessibilityNodeInfo, text: String) {
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findFirst(root: AccessibilityNodeInfo, p: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (p(root)) return root
        for (i in 0 until root.childCount) {
            val c = root.getChild(i) ?: continue
            val m = findFirst(c, p)
            if (m != null) return m
        }
        return null
    }

    private fun clearTask() {
        handler.removeCallbacks(pollRunnable)
        pendingTask = PendingTaskType.NONE
        pendingPkg = ""
        pendingRecipient = ""
        pendingRecipientAlt = ""
        pendingMessage = ""
        step = 0
    }

    companion object {
        private const val TAG = "JarvisAccessibility"
        @Volatile var instance: JarvisAccessibilityService? = null
            private set
        fun isEnabled(): Boolean = instance != null
        fun isEnabled(ctx: android.content.Context): Boolean {
            if (instance != null) return true
            return try {
                val enabled = android.provider.Settings.Secure.getString(
                    ctx.contentResolver,
                    android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                enabled.contains(ctx.packageName, ignoreCase = true) &&
                    enabled.contains("JarvisAccessibilityService", ignoreCase = true)
            } catch (_: Throwable) {
                false
            }
        }
    }
}
