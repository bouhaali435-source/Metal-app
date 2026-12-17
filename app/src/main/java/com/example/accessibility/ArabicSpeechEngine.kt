package com.example.accessibility

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ArabicSpeechEngine"

sealed interface TtsStatus {
    data object Initializing : TtsStatus
    data object Ready : TtsStatus
    data class MissingArabicVoice(val instructions: String) : TtsStatus
    data class Error(val message: String) : TtsStatus
}

@Singleton
class ArabicSpeechEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var tts: TextToSpeech? = null
    private val _status = MutableStateFlow<TtsStatus>(TtsStatus.Initializing)
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private var currentSpeechRate: Float = 1.0f
    private var pendingSpeech: Pair<String, Int>? = null

    init {
        initializeTts()
    }

    private fun initializeTts() {
        try {
            tts = TextToSpeech(context) { initStatus ->
                if (initStatus != TextToSpeech.SUCCESS) {
                    _status.value = TtsStatus.Error(
                        "تعذر تشغيل محرك النطق على الجهاز. يُرجى التحقق من إعدادات تحويل النص إلى كلام في النظام."
                    )
                    return@TextToSpeech
                }

                val engine = tts ?: return@TextToSpeech
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                    }
                })

                val arabicLocale = Locale.Builder().setLanguage("ar").setRegion("SA").build()
                var langResult = engine.setLanguage(arabicLocale)
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    langResult = engine.setLanguage(Locale.Builder().setLanguage("ar").build())
                }

                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    _status.value = TtsStatus.MissingArabicVoice(MISSING_ARABIC_VOICE_INSTRUCTIONS)
                    Log.w(TAG, "Arabic TTS language data missing or unsupported: $langResult")
                } else {
                    engine.setSpeechRate(currentSpeechRate)
                    _status.value = TtsStatus.Ready
                    pendingSpeech?.let { (text, mode) ->
                        pendingSpeech = null
                        speak(text, currentSpeechRate, mode)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
            _status.value = TtsStatus.Error("تعذر تهيئة محرك النطق العربي.")
        }
    }

    fun setSpeechRate(rate: Float) {
        currentSpeechRate = rate.coerceIn(0.6f, 1.8f)
        tts?.setSpeechRate(currentSpeechRate)
    }

    fun speak(
        text: String,
        rate: Float = currentSpeechRate,
        queueMode: Int = TextToSpeech.QUEUE_FLUSH
    ) {
        if (text.isBlank()) return
        currentSpeechRate = rate.coerceIn(0.6f, 1.8f)

        when (_status.value) {
            is TtsStatus.Initializing -> {
                pendingSpeech = text to queueMode
            }
            is TtsStatus.Ready -> {
                val engine = tts ?: return
                engine.setSpeechRate(currentSpeechRate)
                val params = Bundle().apply {
                    putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
                }
                engine.speak(text, queueMode, params, UUID.randomUUID().toString())
            }
            is TtsStatus.MissingArabicVoice, is TtsStatus.Error -> {
                playFallbackEarcon()
            }
        }
    }

    fun stop() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun playCaptureEarcon() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tone.startTone(ToneGenerator.TONE_PROP_ACK, 120)
        }
    }

    private fun playFallbackEarcon() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 200)
        }
    }

    fun openSystemTtsSettings() {
        runCatching {
            val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Log.e(TAG, "Could not open TTS settings", it)
        }
    }

    fun openTtsVoiceInstallIntent() {
        runCatching {
            val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            openSystemTtsSettings()
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    companion object {
        const val MISSING_ARABIC_VOICE_INSTRUCTIONS =
            "لا يوجد صوت عربي مثبت على هذا الجهاز. لتثبيت الصوت العربي: افتح إعدادات الجهاز، ثم إمكانية الوصول، ثم تحويل النص إلى كلام، واختر محرك Google، ثم نزّل بيانات الصوت للغة العربية."
    }
}
