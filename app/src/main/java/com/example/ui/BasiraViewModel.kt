package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.accessibility.ArabicSpeechEngine
import com.example.accessibility.HapticFeedbackManager
import com.example.accessibility.TtsStatus
import com.example.accessibility.VoiceCommand
import com.example.accessibility.VoiceCommandManager
import com.example.data.HistoryRecord
import com.example.data.HistoryRepository
import com.example.data.LocationProvider
import com.example.data.SettingsRepository
import com.example.domain.AnalysisBackendMode
import com.example.domain.AnalysisFailure
import com.example.domain.AnnouncementVerbosity
import com.example.domain.AppSettings
import com.example.domain.LightingCondition
import com.example.domain.MetalAnalysisResult
import com.example.domain.VoiceGuidancePolicy
import com.example.network.MetalAnalysisRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class AwaitingUploadConsent(val pendingJpegBytes: ByteArray) : AnalysisUiState {
        override fun equals(other: Any?): Boolean = other is AwaitingUploadConsent
        override fun hashCode(): Int = javaClass.hashCode()
    }
    data object Analyzing : AnalysisUiState
    data class Success(val result: MetalAnalysisResult) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

@HiltViewModel
class BasiraViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val historyRepository: HistoryRepository,
    private val metalAnalysisRepository: MetalAnalysisRepository,
    private val locationProvider: LocationProvider,
    private val speechEngine: ArabicSpeechEngine,
    private val voiceCommandManager: VoiceCommandManager,
    private val haptics: HapticFeedbackManager,
    private val guidancePolicy: VoiceGuidancePolicy
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val history: StateFlow<List<HistoryRecord>> = historyRepository.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ttsStatus: StateFlow<TtsStatus> = speechEngine.status
    val isSpeaking: StateFlow<Boolean> = speechEngine.isSpeaking
    val isListeningVoiceCommand: StateFlow<Boolean> = voiceCommandManager.isListening
    val voiceCommandError: StateFlow<String?> = voiceCommandManager.voiceError

    private val _lightingCondition = MutableStateFlow(LightingCondition.GOOD)
    val lightingCondition: StateFlow<LightingCondition> = _lightingCondition.asStateFlow()

    private val _liveGuidanceMessage = MutableStateFlow("وجّه الكاميرا نحو العينة المعدنية.")
    val liveGuidanceMessage: StateFlow<String> = _liveGuidanceMessage.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    private val _captureTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val captureTrigger: SharedFlow<Unit> = _captureTrigger.asSharedFlow()

    private var lastSpokenResultSpeech: String? = null

    init {
        viewModelScope.launch {
            settings.collect { current ->
                speechEngine.setSpeechRate(current.speechRate)
            }
        }
    }

    fun onFrameAnalyzed(condition: LightingCondition) {
        _lightingCondition.value = condition
        val currentSettings = settings.value
        if (!currentSettings.onboardingCompleted) return

        val state = _analysisState.value
        val isAnalyzing = state is AnalysisUiState.Analyzing || state is AnalysisUiState.AwaitingUploadConsent
        val message = guidancePolicy.evaluateAnnouncement(
            condition = condition,
            verbosity = currentSettings.announcementVerbosity,
            isAnalyzing = isAnalyzing,
            isReadingResult = isSpeaking.value
        )
        if (message != null) {
            _liveGuidanceMessage.value = message
            haptics.vibrateTick(currentSettings.vibrationEnabled)
            speechEngine.speak(message, currentSettings.speechRate)
        }
    }

    fun requestCaptureFromUiOrVoice() {
        if (_analysisState.value is AnalysisUiState.Analyzing) {
            speakText("جاري تحليل العينة السابقة، انتظر لحظة.")
            return
        }
        val currentSettings = settings.value
        haptics.vibrateCapture(currentSettings.vibrationEnabled)
        speechEngine.playCaptureEarcon()
        _captureTrigger.tryEmit(Unit)
    }

    fun onImageCaptured(jpegBytes: ByteArray) {
        val currentSettings = settings.value
        if (!currentSettings.uploadConsentGranted) {
            _analysisState.value = AnalysisUiState.AwaitingUploadConsent(jpegBytes)
            speakText(
                "تنبيه قبل الإرسال الأول: سيتم إرسال صورة العينة للتحليل السحابي وتُحذف الصورة فوراً بعد الرد ولا يتم تخزينها على الخادم. اضغط زر موافق للمتابعة أو إلغاء."
            )
            return
        }
        performAnalysis(jpegBytes)
    }

    fun confirmFirstUploadConsent() {
        val state = _analysisState.value
        if (state !is AnalysisUiState.AwaitingUploadConsent) return
        val bytes = state.pendingJpegBytes
        viewModelScope.launch {
            settingsRepository.setUploadConsentGranted(true)
            performAnalysis(bytes)
        }
    }

    fun cancelUploadConsent() {
        _analysisState.value = AnalysisUiState.Idle
        speakText("تم إلغاء الإرسال. يمكنك المحاولة في أي وقت.")
    }

    fun onCaptureFailed(message: String) {
        haptics.vibrateError(settings.value.vibrationEnabled)
        _analysisState.value = AnalysisUiState.Error(message)
        speakText(message)
    }

    private fun performAnalysis(jpegBytes: ByteArray) {
        viewModelScope.launch {
            val currentSettings = settings.value
            _analysisState.value = AnalysisUiState.Analyzing
            speakText("تم التقاط الصورة، جارٍ تحليل العينة الآن.")

            try {
                val location = locationProvider.getOptionalCoarseLocation()
                val result = metalAnalysisRepository.identifyMetal(
                    jpegBytes = jpegBytes,
                    location = location,
                    settings = currentSettings
                )
                lastSpokenResultSpeech = result.speech
                _analysisState.value = AnalysisUiState.Success(result)
                haptics.vibrateSuccess(currentSettings.vibrationEnabled)
                speechEngine.speak(result.speech, currentSettings.speechRate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: AnalysisFailure) {
                haptics.vibrateError(currentSettings.vibrationEnabled)
                _analysisState.value = AnalysisUiState.Error(e.spokenArabicMessage)
                speechEngine.speak(e.spokenArabicMessage, currentSettings.speechRate)
            } catch (e: Exception) {
                val fallback = "حدث خطأ غير متوقع أثناء تحليل العينة. يُرجى المحاولة مرة أخرى."
                haptics.vibrateError(currentSettings.vibrationEnabled)
                _analysisState.value = AnalysisUiState.Error(fallback)
                speechEngine.speak(fallback, currentSettings.speechRate)
            }
        }
    }

    fun replayLastSpeech() {
        val text = lastSpokenResultSpeech
        if (text.isNullOrBlank()) {
            speakText("لا توجد نتيجة تحليل حديثة لإعادة قراءتها.")
        } else {
            speakText(text)
        }
    }

    fun stopSpeech() {
        speechEngine.stop()
        voiceCommandManager.stopListening()
    }

    fun speakText(text: String) {
        speechEngine.speak(text, settings.value.speechRate)
    }

    fun speakOnboardingIntro() {
        speakText(
            "مرحباً بك في تطبيق بصيرة المعادن. يساعدك هذا التطبيق على التعرف التقديري على الحديد والنحاس والذهب بالصوت والاهتزاز عبر توجيه الكاميرا نحو العينة. النتائج تقديرية وليست يقيناً ولا تصلح للبيع أو الشراء. نحتاج إلى إذن الكاميرا لتصوير العينة، وإذن الميكروفون للأوامر الصوتية، وإذن الموقع اختيارياً لإرفاق المنطقة عند موافقتك."
        )
    }

    fun speakWhatDoYouDo() {
        speakText(
            "أنا تطبيق بصيرة المعادن، أرشدك صوتياً لضبط الإضاءة ثم ألتقط صورة للعينة المعدنية لأقدم لك تقديراً أولياً بين الحديد والنحاس والذهب مع اختبارات لمسية وصوتية مساعدة. تذكّر أن التحليل تقديري فقط."
        )
    }

    fun speakInstructions() {
        speakText(
            "لتشغيل التطبيق: وجّه الكاميرا نحو العينة واستمع لتوجيه الإضاءة. عندما تسمع أن الصورة مناسبة، اضغط النصف السفلي من الشاشة أو قل التقط. كما يمكنك قول: أعد القراءة، أو توقف، أو ما الذي تفعله، أو تكرار التعليمات."
        )
    }

    fun toggleVoiceCommandsListening() {
        val currentSettings = settings.value
        if (!currentSettings.voiceCommandsEnabled) {
            speakText("الأوامر الصوتية معطلة حالياً. يمكنك تفعيلها من شاشة الإعدادات.")
            return
        }
        if (isListeningVoiceCommand.value) {
            voiceCommandManager.stopListening()
            speakText("تم إيقاف الاستماع للأوامر الصوتية.")
            return
        }
        speechEngine.stop()
        haptics.vibrateTick(currentSettings.vibrationEnabled)
        voiceCommandManager.startListening(
            onCommand = { command ->
                when (command) {
                    VoiceCommand.CAPTURE -> requestCaptureFromUiOrVoice()
                    VoiceCommand.REPLAY -> replayLastSpeech()
                    VoiceCommand.WHAT_DO_YOU_DO -> speakWhatDoYouDo()
                    VoiceCommand.STOP -> stopSpeech()
                    VoiceCommand.REPEAT_INSTRUCTIONS -> speakInstructions()
                }
            },
            onUnrecognized = {
                speakText("الأمر غير واضح. قل: التقط، أو أعد القراءة، أو توقف، أو تكرار التعليمات.")
            }
        )
    }

    fun toggleTorch() {
        val next = !_torchEnabled.value
        _torchEnabled.value = next
        haptics.vibrateTick(settings.value.vibrationEnabled)
        speakText(if (next) "تم تشغيل الكشاف." else "تم إطفاء الكشاف.")
    }

    fun openTtsInstallSettings() {
        speechEngine.openTtsVoiceInstallIntent()
    }

    fun updateSpeechRate(rate: Float) {
        viewModelScope.launch {
            settingsRepository.setSpeechRate(rate)
            speechEngine.speak("هذه عينة لسرعة النطق الحالية.", rate)
        }
    }

    fun updateVerbosity(verbosity: AnnouncementVerbosity) {
        viewModelScope.launch {
            settingsRepository.setVerbosity(verbosity)
            val label = if (verbosity == AnnouncementVerbosity.FULL) "التوجيه الكامل" else "التوجيه المختصر"
            speakText("تم اختيار $label.")
        }
    }

    fun updateVibration(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setVibrationEnabled(enabled)
            if (enabled) haptics.vibrateTick(true)
            speakText(if (enabled) "تم تفعيل الاهتزاز." else "تم إيقاف الاهتزاز.")
        }
    }

    fun updateVoiceCommandsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setVoiceCommandsEnabled(enabled)
            if (!enabled) voiceCommandManager.stopListening()
            speakText(if (enabled) "تم تفعيل الأوامر الصوتية." else "تم تعطيل الأوامر الصوتية.")
        }
    }

    fun updateBackendMode(mode: AnalysisBackendMode) {
        viewModelScope.launch {
            settingsRepository.setBackendMode(mode)
            val msg = if (mode == AnalysisBackendMode.FIREBASE_AI) {
                "تم التبديل إلى محرك الذكاء السحابي المدمج."
            } else {
                "تم التبديل إلى الخادم الوسيط المخصص."
            }
            speakText(msg)
        }
    }

    fun updateProxyBaseUrl(url: String) {
        viewModelScope.launch {
            settingsRepository.setProxyBaseUrl(url)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsRepository.markOnboardingCompleted()
            guidancePolicy.resetCooldown()
            speakInstructions()
        }
    }

    fun reopenOnboarding() {
        viewModelScope.launch {
            settingsRepository.markOnboardingCompleted()
            speakOnboardingIntro()
        }
    }

    fun speakHistoryRecord(record: HistoryRecord) {
        lastSpokenResultSpeech = record.result.speech
        speakText(record.result.speech)
    }

    fun deleteHistoryRecord(id: Long) {
        viewModelScope.launch {
            historyRepository.deleteById(id)
            speakText("تم حذف النتيجة من السجل.")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clearAll()
            speakText("تم مسح جميع نتائج السجل.")
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechEngine.shutdown()
        voiceCommandManager.destroy()
    }
}
