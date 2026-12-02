package com.kamlesh.butki

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private val geminiApiKey = "AQ.Ab8RN6KwyCkgv7Q2HyS0tkWIpRNdC3TnIjCKPq5uL2WNn1gxmA"

    private lateinit var tts: TextToSpeech
    private lateinit var tvStatus: TextView
    private lateinit var tvReply: TextView
    private lateinit var etPrompt: EditText
    private lateinit var spinnerVoiceStyle: Spinner

    private val voiceStyles = listOf(
        "सामान्य बुटकी (Normal)",
        "प्यारी / मीठी (Sweet)",
        "तेज़ और चुलबुली (Energetic)",
        "शांत और गंभीर (Calm)",
        "धीमी और स्पष्ट (Slow Clear)"
    )

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                etPrompt.setText(spokenText)
                askGemini(spokenText)
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        updateStatus("अनुमतियां अपडेट हो गईं")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tts = TextToSpeech(this, this)

        tvStatus = findViewById(R.id.tvStatus)
        tvReply = findViewById(R.id.tvReply)
        etPrompt = findViewById(R.id.etPrompt)
        spinnerVoiceStyle = findViewById(R.id.spinnerVoiceStyle)

        val btnAsk: Button = findViewById(R.id.btnAsk)
        val btnSpeak: Button = findViewById(R.id.btnSpeak)
        val btnNotifPermission: Button = findViewById(R.id.btnNotifPermission)
        val btnCallPermission: Button = findViewById(R.id.btnCallPermission)

        spinnerVoiceStyle.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            voiceStyles
        )

        requestRuntimePermissions()

        btnAsk.setOnClickListener {
            val text = etPrompt.text.toString().trim()
            if (text.isNotEmpty()) {
                askGemini(text)
            }
        }

        btnSpeak.setOnClickListener {
            startVoiceInput()
        }

        btnNotifPermission.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        btnCallPermission.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = getSystemService(RoleManager::class.java)
                val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                startActivity(intent)
            }
        }
    }

    private fun requestRuntimePermissions() {
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "बुटकी सुन रही है...")
        }
        speechLauncher.launch(intent)
    }

    private fun applySelectedVoiceStyle() {
        when (spinnerVoiceStyle.selectedItemPosition) {
            1 -> {
                tts.setPitch(1.25f)
                tts.setSpeechRate(1.05f)
            }
            2 -> {
                tts.setPitch(1.15f)
                tts.setSpeechRate(1.22f)
            }
            3 -> {
                tts.setPitch(0.92f)
                tts.setSpeechRate(0.95f)
            }
            4 -> {
                tts.setPitch(1.0f)
                tts.setSpeechRate(0.80f)
            }
            else -> {
                tts.setPitch(1.05f)
                tts.setSpeechRate(1.0f)
            }
        }
    }

    private fun speakHindi(text: String) {
        applySelectedVoiceStyle()
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "butki_utterance")
    }

    private fun updateStatus(message: String) {
        tvStatus.text = "स्थिति: $message"
    }

    private fun askGemini(userPrompt: String) {
        updateStatus("बुटकी जवाब सोच रही है...")
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$geminiApiKey")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    doOutput = true
                }

                val systemInstruction = "तुम्हारा नाम बुटकी है। हमेशा सरल, मददगार और स्वाभाविक हिंदी में जवाब दो।"
                val payload = JSONObject().apply {
                    put("systemInstruction", JSONObject().apply {
                        put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                    })
                    put("contents", JSONArray().put(JSONObject().apply {
                        put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    }))
                }

                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }

                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                val jsonResponse = JSONObject(responseText)
                val candidates = jsonResponse.optJSONArray("candidates")
                val reply = candidates
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?: "माफ़ कीजिए, मैं अभी जवाब नहीं दे पाई।"

                withContext(Dispatchers.Main) {
                    tvReply.text = reply
                    updateStatus("तैयार है")
                    speakHindi(reply)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    val err = "जवाब लाने में समस्या आई: ${e.localizedMessage}"
                    tvReply.text = err
                    updateStatus("त्रुटि")
                }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val hiResult = tts.setLanguage(Locale("hi", "IN"))
            if (hiResult == TextToSpeech.LANG_MISSING_DATA || hiResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.language = Locale.US
            }
        }
    }

    override fun onDestroy() {
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
        super.onDestroy()
    }
}
