package com.kamlesh.butki

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.util.Locale

class ButkiNotificationListener : NotificationListenerService() {

    private var tts: TextToSpeech? = null
    private var isReady = false

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")
                isReady = true
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName != "com.whatsapp" && sbn.packageName != "com.whatsapp.w4b") {
            return
        }
        val extras = sbn.notification?.extras ?: return
        val sender = extras.getString("android.title") ?: "किसी ने"
        val message = extras.getCharSequence("android.text")?.toString() ?: ""

        if (message.isNotBlank() && isReady) {
            val announcement = "$sender का WhatsApp संदेश आया है: $message"
            tts?.speak(announcement, TextToSpeech.QUEUE_ADD, null, "wa_notif")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
