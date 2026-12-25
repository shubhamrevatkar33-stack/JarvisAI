package com.shubhamrevatkar.jarvis.core

enum class JarvisMode(val label: String) {
    BOOTING("CORE ONLINE"),
    IDLE("READY"),
    LISTENING("SUN RAHA HOON..."),
    THINKING("SOCH RAHA HOON..."),
    SPEAKING("BOL RAHA HOON..."),
    ACTING("EXECUTING..."),
    BUSY("BUSY MODE • AUTO-DECLINE ON")
}

data class JarvisMessage(
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

sealed class JarvisAction {
    data class ChatReply(val reply: String) : JarvisAction()
    data class PlayYouTube(val query: String, val reply: String) : JarvisAction()
    data class MediaControl(val command: String, val reply: String) : JarvisAction()
    data class SendMessage(val platform: String, val recipient: String, val message: String, val reply: String) : JarvisAction()
    data class OpenApp(val appName: String, val reply: String) : JarvisAction()
    data class SystemControl(val command: String, val reply: String) : JarvisAction()
    data class BusyMode(val enabled: Boolean, val customMessage: String, val reply: String) : JarvisAction()
    data class SetReminder(val title: String, val minutes: Int, val reply: String) : JarvisAction()
    data class RememberFact(val fact: String, val reply: String) : JarvisAction()
    data class SetAlarm(val hour: Int, val minute: Int, val label: String, val reply: String) : JarvisAction()
    data class WeatherCheck(val city: String, val reply: String) : JarvisAction()
    data class CallContact(val recipient: String, val reply: String) : JarvisAction()
    data class ScreenGesture(val gesture: String, val targetText: String, val reply: String) : JarvisAction()
    data class WakeUnlock(val reply: String) : JarvisAction()
    data class NeuralRoutine(val name: String, val reply: String) : JarvisAction()
    data class MapsNavigate(val destination: String, val reply: String) : JarvisAction()
    data class LiveLocation(val reply: String) : JarvisAction()
    data class PcCommand(val command: String, val reply: String) : JarvisAction()
    data class SwitchPersona(val persona: String, val reply: String) : JarvisAction()
    data class TorchToggle(val enabled: Boolean, val reply: String) : JarvisAction()
    data class RingerToggle(val silent: Boolean, val reply: String) : JarvisAction()
}
