package com.example.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "VoiceCommandManager"

enum class VoiceCommand(val primaryPhrase: String) {
    CAPTURE("التقط"),
    REPLAY("أعد القراءة"),
    WHAT_DO_YOU_DO("ما الذي تفعله"),
    STOP("توقف"),
    REPEAT_INSTRUCTIONS("تكرار التعليمات")
}

object VoiceCommandParser {
    fun normalizeArabic(input: String): String =
        input.trim()
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "") // strip diacritics
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace(Regex("\\s+"), " ")
            .lowercase()

    fun parse(utterance: String): VoiceCommand? {
        val norm = normalizeArabic(utterance)
        if (norm.isBlank()) return null

        return when {
            norm.contains("توقف") || norm == "قف" || norm.contains("ايقاف") || norm.contains("اسكت") ->
                VoiceCommand.STOP
            norm.contains("التقط") || norm.contains("التقاط") || norm.contains("صور") ->
                VoiceCommand.CAPTURE
            norm.contains("اعد القراءه") || norm.contains("اعاده القراءه") || norm.contains("كرر النتيجه") ->
                VoiceCommand.REPLAY
            norm.contains("ما الذي تفعله") || norm.contains("ماذا تفعل") || norm.contains("ما وظيفتك") ->
                VoiceCommand.WHAT_DO_YOU_DO
            norm.contains("تكرار التعليمات") || norm.contains("التعليمات") || norm.contains("اشرح") ->
                VoiceCommand.REPEAT_INSTRUCTIONS
            else -> null
        }
    }
}

@Singleton
class VoiceCommandManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var onCommandCallback: ((VoiceCommand) -> Unit)? = null
    private var onUnrecognizedCallback: ((String) -> Unit)? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _lastHeardText = MutableStateFlow<String?>(null)
    val lastHeardText: StateFlow<String?> = _lastHeardText.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun startListening(
        onCommand: (VoiceCommand) -> Unit,
        onUnrecognized: (String) -> Unit = {}
    ) {
        onCommandCallback = onCommand
        onUnrecognizedCallback = onUnrecognized

        if (!hasAudioPermission()) {
            _voiceError.value = "يلزم منح إذن الميكروفون لاستخدام الأوامر الصوتية."
            return
        }
        if (!isAvailable()) {
            _voiceError.value = "خدمة التعرف الصوتي غير متوفرة على هذا الجهاز."
            return
        }

        mainHandler.post {
            try {
                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                        setRecognitionListener(createListener())
                    }
                }
                _voiceError.value = null
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                _isListening.value = true
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                _isListening.value = false
                _voiceError.value = "تعذر تشغيل الاستماع الصوتي حالياً."
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            }
            _isListening.value = false
        }
    }

    fun destroy() {
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            _isListening.value = false
        }
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _isListening.value = true
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _isListening.value = false
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _voiceError.value = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "لم أتمكن من سماع أمر واضح. قل: التقط، أو أعد القراءة، أو توقف."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يرجى منح إذن الميكروفون للأوامر الصوتية."
                SpeechRecognizer.ERROR_AUDIO -> "حدث خطأ في التقاط الصوت من الميكروفون."
                else -> "تعذر التعرف على الصوت، حاول مرة أخرى."
            }
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val heard = matches.firstOrNull().orEmpty()
            _lastHeardText.value = heard
            val command = matches.firstNotNullOfOrNull { VoiceCommandParser.parse(it) }
            if (command != null) {
                onCommandCallback?.invoke(command)
            } else if (heard.isNotBlank()) {
                onUnrecognizedCallback?.invoke(heard)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
