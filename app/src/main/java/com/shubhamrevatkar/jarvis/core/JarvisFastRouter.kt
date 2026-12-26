package com.shubhamrevatkar.jarvis.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * V22.0 ROCKET — Local Instant Command Router (< 50ms, ZERO network wait!)
 * - Clean WhatsApp message extraction: strips command prefix up to "कि"/"ki"/"likho"/"bolo ki"
 *   so ONLY the actual message text is typed & sent (NEVER the whole voice command!)
 * - Instant local handling for Open App, YouTube, Call, Battery, Time, Date, Torch, Volume, Silent.
 */
object JarvisFastRouter {

    /**
     * Extracts ONLY the intended WhatsApp message text from a full Hindi/Hinglish/English command.
     * Example: "व्हाट्सएप पर मैसेज डालो कि फ्री होने के बाद कॉल करना" -> "फ्री होने के बाद कॉल करना"
     */
    fun extractCleanMessageBody(raw: String, recipientHint: String = ""): String {
        val text = raw.trim()
        val lower = text.lowercase()
        // 1. Explicit markers first ("... bhejo ki <MSG>", "... कि <MSG>", "... saying <MSG>")
        val explicitMarkers = listOf(
            "मैसेज डालो कि", "मैसेज भेजो कि", "मैसेज लिखो कि", "मेसेज डालो कि", "मेसेज भेजो कि",
            "बोलो कि", "लिखो कि", "भेजो कि", "डालो कि", "मैसेज कि", "कि ",
            "message dalo ki", "message bhejo ki", "message likho ki", "msg dalo ki",
            "msg bhejo ki", "msg likho ki", "bolo ki", "likho ki", "bhejo ki", "dalo ki",
            "message likho", "msg likho", "message dalo", "msg dalo", "message bhejo", "msg bhejo",
            "मैसेज लिखो", "मेसेज लिखो", "मैसेज भेजो", "मैसेज डालो", "likho", "लिखो",
            " ki ", "saying that", "saying ", "that "
        )
        for (m in explicitMarkers) {
            val idx = lower.indexOf(m)
            if (idx >= 0) {
                val after = text.substring(idx + m.length).trim()
                    .trimStart(':', ',', '-', '"', '\'')
                    .trimEnd('"', '\'')
                if (after.isNotBlank()) return after
            }
        }
        // 2. Strip wake word, recipient prefix, and WhatsApp/command words from start & end
        var body = text
        body = body.replace(Regex("^(hey|ok|hi|hello|are|yaar|jarvis|lisa|जार्विस|लीसा)[,\\s]+", RegexOption.IGNORE_CASE), "").trim()
        if (recipientHint.isNotBlank()) {
            val recEsc = Regex.escape(recipientHint.trim())
            body = body.replace(Regex("^$recEsc\\s*(ko|को|ke\\s*liye|to)?\\s*", RegexOption.IGNORE_CASE), "").trim()
        } else {
            body = body.replace(Regex("^\\S+\\s+(ko|को)\\s+", RegexOption.IGNORE_CASE), "").trim()
        }
        val cmdPatterns = listOf(
            "(wake\\s*up\\s+)?(jarvis|lisa|जार्विस|लीसा|लिसा)",
            "(on\\s+)?(whatsapp|whats\\s*app|wa|व्हाट्सएप|वाट्सएप)\\s*(par|pe|पर|पे|mein|me|में|pe)?",
            "(message|msg|text|sms|मैसेज|मेसेज|संदेश)\\s*(dalo|bhejo|bhej\\s*do|send\\s*karo|send|karo|likho|daalo|डालो|भेजो|भेज\\s*दो|करो|लिखो)?",
            "(bhej\\s*do|bhejo|bhej|bhejna|daalo|dalo|likho|likh\\s*do|bolo|bol\\s*do|send\\s*karo|send|karo|kar\\s*do|भेज\\s*दो|भेजो|भेज|डालो|लिखो|बोलो|करो|कर\\s*दो)",
            "(par|pe|mein|me|to|ko|पर|पे|में|को)"
        )
        for (pass in 0..4) {
            for (pat in cmdPatterns) {
                body = body.replace(Regex("^\\s*$pat\\s*", RegexOption.IGNORE_CASE), "").trim()
                body = body.replace(Regex("\\s*$pat\\s*$", RegexOption.IGNORE_CASE), "").trim()
            }
            if (recipientHint.isNotBlank()) {
                val recEsc = Regex.escape(recipientHint.trim())
                body = body.replace(Regex("^\\s*$recEsc\\s*(ko|को|to)?\\s*", RegexOption.IGNORE_CASE), "").trim()
            }
        }
        if (recipientHint.isNotBlank()) {
            val recEsc = Regex.escape(recipientHint.trim())
            body = body.replace(Regex("^(to|को)\\s*$recEsc\\s*", RegexOption.IGNORE_CASE), "").trim()
        }
        return body.trim(':', ',', '-', '"', '\'', ' ')
    }

    /**
     * Tries to handle common commands INSTANTLY on-device (0 cloud delay).
     * Returns spoken pure-Hindi reply if handled, or null to let other handlers / AI cloud run.
     */
    fun tryInstantCommand(context: Context, raw: String): String? {
        val clean = raw.trim()
        val l = clean.lowercase()

        // 1. Battery percentage (< 10ms)
        if (l.contains("battery") || l.contains("बैटरी") || l.contains("charge") || l.contains("चार्ज")) {
            val bi = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val lvl = bi?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = bi?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = bi?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val pct = if (lvl >= 0 && scale > 0) (lvl * 100 / scale) else -1
            if (pct >= 0) {
                val chg = if (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL) {
                    "और अभी चार्ज हो रही है"
                } else {
                    "और अभी चार्ज नहीं हो रही"
                }
                return if (JarvisPrefs.isLisa(context)) {
                    "हाँ बॉस, बैटरी $pct परसेंट है $chg। कुछ और मदद चाहिए?"
                } else {
                    "बॉस, बैटरी अभी $pct परसेंट है $chg।"
                }
            }
        }

        // 2. Time / Date (< 10ms)
        if (listOf("time kya", "kitne baje", "samay kya", "समय क्या", "कितने बजे", "टाइम क्या", "what time").any { l.contains(it) }) {
            val t = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            return "अभी $t बज रहे हैं बॉस।"
        }
        if (listOf("aaj ki date", "aaj kya tarikh", "आज की तारीख", "आज कौन सा दिन", "today date").any { l.contains(it) }) {
            val d = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("hi", "IN")).format(Date())
            return "आज $d है बॉस।"
        }

        // 3. Torch ON / OFF (< 20ms)
        if (l.contains("torch") || l.contains("flashlight") || l.contains("टॉर्च") || l.contains("फ्लैशलाइट") || l.contains("light on") || l.contains("light off")) {
            val turnOff = listOf("off", "band", "बंद", "ऑफ").any { l.contains(it) }
            return JarvisDeviceHelper.setTorch(context, !turnOff)
        }

        // 4. Volume UP / DOWN / Silent (< 20ms)
        if (l.contains("volume up") || l.contains("awaaz badha") || l.contains("आवाज़ बढ़ा") || l.contains("आवाज बढ़ा") || l.contains("वॉल्यूम बढ़ा")) {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            return "आवाज़ बढ़ा दी है बॉस।"
        }
        if (l.contains("volume down") || l.contains("awaaz kam") || l.contains("आवाज़ कम") || l.contains("आवाज कम") || l.contains("वॉल्यूम कम")) {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            return "आवाज़ कम कर दी है बॉस।"
        }
        if (l.contains("silent mode") || l.contains("साइलेंट मोड") || l.contains("phone silent")) {
            return JarvisDeviceHelper.setRingerMode(context, true)
        }

        // 5. WhatsApp CLEAN message send (strips full command prefix!)
        val hasDirectMsgAction = (l.contains("message") || l.contains("msg") || l.contains("मैसेज") || l.contains("मेसेज") || l.contains("संदेश")) &&
            (l.contains("bhej") || l.contains("भेज") || l.contains("dalo") || l.contains("डालो") || l.contains("likho") || l.contains("लिखो") || l.contains("send") || l.contains("karo") || l.contains("करो"))
        val isWaMsg = ((l.contains("whatsapp") || l.contains("व्हाट्सएप") || l.contains("whats app")) &&
            (l.contains("message") || l.contains("msg") || l.contains("मैसेज") || l.contains("मेसेज") || l.contains("bhej") || l.contains("भेज") || l.contains("dalo") || l.contains("डालो") || l.contains("likho") || l.contains("लिखो"))) ||
            (hasDirectMsgAction && (l.contains(" ko ") || l.contains(" को ")))
        if (isWaMsg) {
            val recipient = JarvisV16Agent.extractRecipientName(clean)
            val msgBody = extractCleanMessageBody(clean, recipient)
            if (msgBody.isBlank()) {
                return "बॉस, मैसेज में क्या लिखकर भेजना है? सिर्फ मैसेज बताओ।"
            }
            val acc = com.shubhamrevatkar.jarvis.service.JarvisAccessibilityService.instance
            if (recipient.isNotBlank()) {
                val contact = JarvisContactHelper.findContact(context, recipient)
                if (contact != null) {
                    val waUrl = "https://api.whatsapp.com/send?phone=${contact.phoneDigits}&text=${Uri.encode(msgBody)}"
                    return try {
                        acc?.queueWhatsAppDirectSend(msgBody)
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                            setPackage("com.whatsapp")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                        if (JarvisPrefs.isLisa(context)) "${contact.displayName} को व्हाट्सएप मैसेज डाल रही हूँ बॉस।" else "${contact.displayName} को व्हाट्सएप मैसेज डाल रहा हूँ बॉस।"
                    } catch (_: Exception) {
                        "व्हाट्सएप खुल नहीं पाया बॉस।"
                    }
                }
            }
            // No recipient named -> open WhatsApp share/picker with ONLY clean message body!
            return try {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage("com.whatsapp")
                    putExtra(Intent.EXTRA_TEXT, msgBody)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(share)
                if (recipient.isNotBlank()) "बॉस, कॉन्टैक्ट \"$recipient\" फ़ोन में नहीं मिला — Contacts permission ON है क्या? WhatsApp में मैसेज तैयार है।" else "बॉस, नाम साफ नहीं सुना — WhatsApp में सिर्फ मैसेज तैयार है, कॉन्टैक्ट चुन लो।"
            } catch (_: Exception) {
                "व्हाट्सएप खुल नहीं पाया बॉस।"
            }
        }

        // 6. Instant App Open (< 40ms)
        val appOpens = listOf(
            listOf("whatsapp kholo", "open whatsapp", "व्हाट्सएप खोलो") to ("com.whatsapp" to "व्हाट्सएप खोल दिया बॉस।"),
            listOf("youtube kholo", "open youtube", "यूट्यूब खोलो") to ("com.google.android.youtube" to "यूट्यूब खोल दिया बॉस।"),
            listOf("instagram kholo", "open instagram", "इंस्टाग्राम खोलो") to ("com.instagram.android" to "इंस्टाग्राम खोल दिया बॉस।"),
            listOf("chrome kholo", "open chrome", "क्रोम खोलो") to ("com.android.chrome" to "क्रोम खोल दिया बॉस।"),
            listOf("camera kholo", "open camera", "कैमरा खोलो") to ("camera" to "कैमरा खोल दिया बॉस।")
        )
        for ((triggers, pair) in appOpens) {
            if (triggers.any { l.contains(it) }) {
                val (pkg, ack) = pair
                return try {
                    val i = if (pkg == "camera") {
                        Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
                    } else {
                        context.packageManager.getLaunchIntentForPackage(pkg)
                    }
                    if (i != null) {
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(i)
                        ack
                    } else "यह ऐप फोन में नहीं मिला बॉस।"
                } catch (_: Exception) {
                    "ऐप खुल नहीं पाया बॉस।"
                }
            }
        }

        return null
    }
}
