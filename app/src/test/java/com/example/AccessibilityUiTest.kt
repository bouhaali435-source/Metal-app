package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.accessibility.TtsStatus
import com.example.data.HistoryRecord
import com.example.domain.AppSettings
import com.example.domain.LightingCondition
import com.example.domain.MetalAnalysisResult
import com.example.ui.AnalysisUiState
import com.example.ui.screens.CameraIdentifyContent
import com.example.ui.screens.FieldTestsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BasiraTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccessibilityUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun assertAllClickablesHaveContentDescription(root: SemanticsNode) {
        val queue = ArrayDeque<SemanticsNode>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val hasClick = node.config.contains(SemanticsActions.OnClick)
            if (hasClick) {
                val descriptions = node.config.getOrNull(SemanticsProperties.ContentDescription)
                val text = node.config.getOrNull(SemanticsProperties.Text)
                val hasValidLabel = !descriptions.isNullOrEmpty() && descriptions.any { it.isNotBlank() }
                assertTrue(
                    "Clickable node (text=$text) is missing contentDescription",
                    hasValidLabel
                )
            }
            queue.addAll(node.children)
        }
    }

    @Test
    fun `camera screen buttons have contentDescription and result has liveRegion`() {
        val sampleResult = MetalAnalysisResult(
            identifiedMetal = "gold",
            arabicName = "الذهب",
            confidence = "medium",
            confidencePercent = 68,
            visualEvidence = listOf("بريق أصفر متجانس"),
            alternativeCandidates = emptyList(),
            possibleFalseIndicators = emptyList(),
            suggestedFieldTest = "اختبر الثقل باليد.",
            captureGuidance = null,
            disclaimer = "تقديري فقط ولا يصلح للبيع أو الشراء.",
            speech = "العينة على الأرجح ذهب بنسبة ثقة 68 بالمئة. هذا التحليل تقديري.",
            userMessage = "تشير المؤشرات إلى الذهب."
        )

        composeRule.setContent {
            BasiraTheme {
                CameraIdentifyContent(
                    isCameraPermissionGranted = true,
                    ttsStatus = TtsStatus.MissingArabicVoice("تثبيت الصوت العربي"),
                    lightingCondition = LightingCondition.GOOD,
                    liveGuidanceMessage = "الصورة مناسبة",
                    analysisState = AnalysisUiState.Success(sampleResult),
                    torchEnabled = false,
                    isSpeaking = false,
                    isListeningVoiceCommand = false,
                    voiceCommandError = null,
                    cameraPreview = { Box(Modifier.fillMaxSize()) },
                    onRequestCameraPermission = {},
                    onCaptureClicked = {},
                    onConfirmUploadConsent = {},
                    onCancelUploadConsent = {},
                    onToggleTorch = {},
                    onToggleVoiceCommand = {},
                    onReplaySpeech = {},
                    onStopSpeech = {},
                    onSpeakInstructions = {},
                    onOpenTtsInstall = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("capture_button").assertHeightIsAtLeast(240.dp)
        val resultNode = composeRule.onNodeWithTag("analysis_result_card").fetchSemanticsNode()
        assertTrue(
            "analysis_result_card must expose liveRegion for TalkBack",
            resultNode.config.contains(SemanticsProperties.LiveRegion)
        )

        assertAllClickablesHaveContentDescription(composeRule.onRoot().fetchSemanticsNode())
    }

    @Test
    fun `onboarding screen exposes contentDescription on all buttons`() {
        composeRule.setContent {
            BasiraTheme {
                OnboardingScreen(
                    onSpeakIntro = {},
                    onRequestPermissionsAndStart = {},
                    onContinueWithoutPermissions = {}
                )
            }
        }
        composeRule.waitForIdle()
        assertAllClickablesHaveContentDescription(composeRule.onRoot().fetchSemanticsNode())
    }

    @Test
    fun `field tests screen exposes contentDescription on all buttons`() {
        composeRule.setContent {
            BasiraTheme {
                FieldTestsScreen(onSpeakText = {}, onStopSpeech = {})
            }
        }
        composeRule.waitForIdle()
        assertAllClickablesHaveContentDescription(composeRule.onRoot().fetchSemanticsNode())
    }

    @Test
    fun `history screen exposes contentDescription on all buttons`() {
        val sampleHistory = listOf(
            HistoryRecord(
                id = 1L,
                timestampMillis = 1_700_000_000_000L,
                result = MetalAnalysisResult(
                    identifiedMetal = "iron",
                    arabicName = "الحديد",
                    confidence = "high",
                    confidencePercent = 82,
                    visualEvidence = emptyList(),
                    alternativeCandidates = emptyList(),
                    possibleFalseIndicators = emptyList(),
                    suggestedFieldTest = "اختبار المغناطيس",
                    captureGuidance = null,
                    disclaimer = "تقديري فقط",
                    speech = "العينة حديد بنسبة 82 بالمئة. التحليل تقديري.",
                    userMessage = "مؤشرات حديد وصدأ."
                ),
                locationNote = null
            )
        )
        composeRule.setContent {
            BasiraTheme {
                HistoryScreen(
                    records = sampleHistory,
                    onSpeakRecord = {},
                    onDeleteRecord = {},
                    onClearAll = {}
                )
            }
        }
        composeRule.waitForIdle()
        assertAllClickablesHaveContentDescription(composeRule.onRoot().fetchSemanticsNode())
    }

    @Test
    fun `settings screen exposes contentDescription on all clickables`() {
        composeRule.setContent {
            BasiraTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    onSpeechRateChange = {},
                    onVerbosityChange = {},
                    onVibrationToggle = {},
                    onVoiceCommandsToggle = {},
                    onBackendModeChange = {},
                    onProxyUrlSave = {},
                    onOpenTtsSettings = {},
                    onReplayInstructions = {}
                )
            }
        }
        composeRule.waitForIdle()
        assertAllClickablesHaveContentDescription(composeRule.onRoot().fetchSemanticsNode())
    }
}
