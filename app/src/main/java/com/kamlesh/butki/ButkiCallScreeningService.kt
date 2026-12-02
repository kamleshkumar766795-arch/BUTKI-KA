package com.kamlesh.butki

import android.telecom.Call
import android.telecom.CallScreeningService
import android.speech.tts.TextToSpeech
import java.util.Locale

class ButkiCallScreeningService : CallScreeningService() {

    private var tts: TextToSpeech? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")
            }
        }
    }

    override fun onScreenCall(callDetails: Call.Details) {
        val number = callDetails.handle?.schemeSpecificPart ?: "अज्ञात नंबर"
        tts?.speak("$number से कॉल आ रही है", TextToSpeech.QUEUE_FLUSH, null, "call_screen")

        val response = CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSilenceCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()

        respondToCall(callDetails, response)
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
