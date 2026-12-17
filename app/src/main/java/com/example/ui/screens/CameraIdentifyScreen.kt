package com.example.ui.screens

import android.util.Log
import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbIncandescent
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.accessibility.TtsStatus
import com.example.camera.ImageCompressor
import com.example.camera.MetalFrameLuminanceAnalyzer
import com.example.domain.LightingCondition
import com.example.domain.MetalAnalysisResult
import com.example.ui.AnalysisUiState
import kotlinx.coroutines.flow.SharedFlow
import java.util.concurrent.Executors

private const val TAG = "CameraIdentifyScreen"

@Composable
fun CameraIdentifyScreen(
    isCameraPermissionGranted: Boolean,
    ttsStatus: TtsStatus,
    lightingCondition: LightingCondition,
    liveGuidanceMessage: String,
    analysisState: AnalysisUiState,
    torchEnabled: Boolean,
    isSpeaking: Boolean,
    isListeningVoiceCommand: Boolean,
    voiceCommandError: String?,
    captureTrigger: SharedFlow<Unit>,
    onRequestCameraPermission: () -> Unit,
    onFrameAnalyzed: (LightingCondition) -> Unit,
    onCaptureClicked: () -> Unit,
    onImageCaptured: (ByteArray) -> Unit,
    onCaptureFailed: (String) -> Unit,
    onConfirmUploadConsent: () -> Unit,
    onCancelUploadConsent: () -> Unit,
    onToggleTorch: () -> Unit,
    onToggleVoiceCommand: () -> Unit,
    onReplaySpeech: () -> Unit,
    onStopSpeech: () -> Unit,
    onSpeakInstructions: () -> Unit,
    onOpenTtsInstall: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            analyzerExecutor.shutdown()
        }
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        boundCamera?.cameraControl?.enableTorch(torchEnabled)
    }

    LaunchedEffect(captureTrigger, imageCapture, isCameraPermissionGranted) {
        captureTrigger.collect {
            if (!isCameraPermissionGranted) {
                onCaptureFailed("يلزم منح إذن الكاميرا أولاً قبل التقاط الصورة.")
                return@collect
            }
            val capture = imageCapture
            if (capture == null) {
                onCaptureFailed("الكاميرا قيد التهيئة، انتظر ثانية ثم أعد المحاولة.")
                return@collect
            }
            capture.takePicture(
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val bytes = try {
                            ImageCompressor.imageProxyToJpeg85(image)
                        } finally {
                            image.close()
                        }
                        if (bytes != null && bytes.isNotEmpty()) {
                            onImageCaptured(bytes)
                        } else {
                            onCaptureFailed("تعذر معالجة الصورة الملتقطة. حاول مرة أخرى.")
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.e(TAG, "Image capture error", exception)
                        onCaptureFailed("تعذر التقاط الصورة. تأكد من ثبات الكاميرا وحاول مجدداً.")
                    }
                }
            )
        }
    }

    CameraIdentifyContent(
        isCameraPermissionGranted = isCameraPermissionGranted,
        ttsStatus = ttsStatus,
        lightingCondition = lightingCondition,
        liveGuidanceMessage = liveGuidanceMessage,
        analysisState = analysisState,
        torchEnabled = torchEnabled,
        isSpeaking = isSpeaking,
        isListeningVoiceCommand = isListeningVoiceCommand,
        voiceCommandError = voiceCommandError,
        cameraPreview = {
            CameraPreviewBox(
                onCameraReady = { camera, capture ->
                    boundCamera = camera
                    imageCapture = capture
                },
                onFrameAnalyzed = onFrameAnalyzed,
                analyzerExecutor = analyzerExecutor,
                lifecycleOwner = lifecycleOwner
            )
        },
        onRequestCameraPermission = onRequestCameraPermission,
        onCaptureClicked = onCaptureClicked,
        onConfirmUploadConsent = onConfirmUploadConsent,
        onCancelUploadConsent = onCancelUploadConsent,
        onToggleTorch = onToggleTorch,
        onToggleVoiceCommand = onToggleVoiceCommand,
        onReplaySpeech = onReplaySpeech,
        onStopSpeech = onStopSpeech,
        onSpeakInstructions = onSpeakInstructions,
        onOpenTtsInstall = onOpenTtsInstall
    )
}

@Composable
fun CameraIdentifyContent(
    isCameraPermissionGranted: Boolean,
    ttsStatus: TtsStatus,
    lightingCondition: LightingCondition,
    liveGuidanceMessage: String,
    analysisState: AnalysisUiState,
    torchEnabled: Boolean,
    isSpeaking: Boolean,
    isListeningVoiceCommand: Boolean,
    voiceCommandError: String?,
    cameraPreview: @Composable () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onCaptureClicked: () -> Unit,
    onConfirmUploadConsent: () -> Unit,
    onCancelUploadConsent: () -> Unit,
    onToggleTorch: () -> Unit,
    onToggleVoiceCommand: () -> Unit,
    onReplaySpeech: () -> Unit,
    onStopSpeech: () -> Unit,
    onSpeakInstructions: () -> Unit,
    onOpenTtsInstall: () -> Unit
) {
    if (analysisState is AnalysisUiState.AwaitingUploadConsent) {
        AlertDialog(
            onDismissRequest = onCancelUploadConsent,
            title = {
                Text("الموافقة على إرسال الصورة للتحليل", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Text(
                    "للتعرف التقديري على المعدن، سيتم إرسال صورة العينة (وموقعك التقريبي اختيارياً إذا سمحت بذلك) إلى خدمة الذكاء الاصطناعي، وتُحذف الصورة فوراً بعد الرد ولا يتم تخزينها على الخادم. هل توافق على الإرسال؟",
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmUploadConsent,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("consent_accept_button")
                        .semantics { contentDescription = "موافق على إرسال الصورة لتحليل المعدن" }
                ) {
                    Text("موافق، حلّل الصورة")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onCancelUploadConsent,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("consent_cancel_button")
                        .semantics { contentDescription = "إلغاء إرسال الصورة" }
                ) {
                    Text("إلغاء")
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val totalHeight = maxHeight
        val halfScreenCaptureHeight = (totalHeight * 0.50f).coerceAtLeast(240.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (ttsStatus is TtsStatus.MissingArabicVoice) {
                MissingArabicTtsBanner(
                    instructions = ttsStatus.instructions,
                    onOpenTtsInstall = onOpenTtsInstall
                )
            }

            LightingStatusCard(
                condition = lightingCondition,
                message = liveGuidanceMessage
            )

            // Quick Accessible Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onToggleTorch,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("torch_button")
                        .semantics {
                            contentDescription = if (torchEnabled) {
                                "إطفاء كشاف الكاميرا"
                            } else {
                                "تشغيل كشاف الكاميرا لتحسين الإضاءة"
                            }
                        }
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(if (torchEnabled) "إطفاء" else "كشاف")
                }

                FilledTonalButton(
                    onClick = onToggleVoiceCommand,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("voice_command_button")
                        .semantics {
                            contentDescription = if (isListeningVoiceCommand) {
                                "إيقاف الاستماع للأوامر الصوتية"
                            } else {
                                "تفعيل الاستماع لأمر صوتي مثل التقط أو أعد القراءة أو توقف"
                            }
                        }
                ) {
                    Icon(
                        imageVector = if (isListeningVoiceCommand) Icons.Filled.Mic else Icons.Filled.MicOff,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(if (isListeningVoiceCommand) "يستمع..." else "أمر صوتي")
                }

                FilledTonalButton(
                    onClick = onSpeakInstructions,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("instructions_button")
                        .semantics {
                            contentDescription = "سماع تعليمات الاستخدام والأوامر الصوتية"
                        }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("التعليمات")
                }
            }

            if (!voiceCommandError.isNullOrBlank()) {
                Text(
                    text = voiceCommandError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            // Camera Viewfinder Section
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (isCameraPermissionGranted) {
                    cameraPreview()
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "إذن الكاميرا مطلوب لتوجيه العينة وتحليلها",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = onRequestCameraPermission,
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("grant_camera_button")
                                .semantics { contentDescription = "منح إذن الكاميرا الآن" }
                        ) {
                            Text("منح إذن الكاميرا")
                        }
                    }
                }
            }

            // Large Half-Screen Capture Button
            Button(
                onClick = onCaptureClicked,
                enabled = analysisState !is AnalysisUiState.Analyzing,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(halfScreenCaptureHeight)
                    .testTag("capture_button")
                    .semantics {
                        contentDescription = if (analysisState is AnalysisUiState.Analyzing) {
                            "جارٍ تحليل العينة المعدنية، يرجى الانتظار"
                        } else {
                            "زر كبير لالتقاط صورة العينة وتحليل المعدن، أو قل التقط"
                        }
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (analysisState is AnalysisUiState.Analyzing) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "جارٍ تحليل العينة...",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "التقاط وتحليل العينة",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "اضغط هنا أو قل: التقط",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            // Audio Controls Bar (Replay & Stop)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReplaySpeech,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .testTag("replay_button")
                        .semantics { contentDescription = "إعادة قراءة آخر نتيجة تحليل صوتياً" }
                ) {
                    Icon(Icons.Filled.Replay, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("أعد القراءة")
                }

                OutlinedButton(
                    onClick = onStopSpeech,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .testTag("stop_speech_button")
                        .semantics {
                            contentDescription = if (isSpeaking) {
                                "إيقاف القراءة الصوتية الآن"
                            } else {
                                "إيقاف الصوت والاستماع"
                            }
                        }
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("إيقاف الصوت")
                }
            }

            // Live Region Result / Error Output Card
            when (analysisState) {
                is AnalysisUiState.Success -> {
                    AnalysisResultCard(
                        result = analysisState.result,
                        onSpeakResult = onReplaySpeech
                    )
                }
                is AnalysisUiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                liveRegion = LiveRegionMode.Assertive
                                contentDescription = "تنبيه خطأ: ${analysisState.message}"
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = analysisState.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun MissingArabicTtsBanner(
    instructions: String,
    onOpenTtsInstall: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Assertive }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "الصوت العربي غير مثبت على الجهاز",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                text = instructions,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Button(
                onClick = onOpenTtsInstall,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("install_tts_button")
                    .semantics { contentDescription = "فتح إعدادات تثبيت الصوت العربي على الجهاز" }
            ) {
                Text("تثبيت الصوت العربي الآن")
            }
        }
    }
}

@Composable
private fun LightingStatusCard(
    condition: LightingCondition,
    message: String
) {
    val icon = when (condition) {
        LightingCondition.TOO_DARK -> Icons.Filled.WbIncandescent
        LightingCondition.TOO_BRIGHT -> Icons.Filled.WbSunny
        LightingCondition.GOOD -> Icons.Filled.CheckCircle
    }
    val statusLabel = when (condition) {
        LightingCondition.TOO_DARK -> "حالة الإضاءة: ضعيفة"
        LightingCondition.TOO_BRIGHT -> "حالة الإضاءة: قوية جداً"
        LightingCondition.GOOD -> "حالة الإضاءة: مناسبة"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "$statusLabel. $message"
            }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column {
                Text(text = statusLabel, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AnalysisResultCard(
    result: MetalAnalysisResult,
    onSpeakResult: () -> Unit
) {
    var expanded by remember(result) { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analysis_result_card")
            .semantics {
                liveRegion = LiveRegionMode.Assertive
                contentDescription = "نتيجة التحليل التقديري: ${result.arabicName}، نسبة الثقة ${result.confidencePercent} بالمئة. ${result.speech}"
            }
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(
                            text = "التقدير: ${result.arabicName}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "مستوى الثقة: ${result.confidenceEnum().arabicLabel} (${result.confidencePercent} بالمئة)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            Text(text = result.userMessage, style = MaterialTheme.typography.bodyLarge)

            if (result.suggestedFieldTest.isNotBlank()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("الاختبار الميداني المقترح:", style = MaterialTheme.typography.titleMedium)
                        Text(result.suggestedFieldTest, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (!result.captureGuidance.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null)
                        Text(
                            text = "توجيه إعادة التصوير: ${result.captureGuidance}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSpeakResult,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("result_listen_button")
                        .semantics { contentDescription = "الاستماع إلى النتيجة الكاملة بالصوت" }
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text("استمع")
                }

                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("result_details_toggle")
                        .semantics {
                            contentDescription = if (expanded) "إخفاء التفاصيل الإضافية" else "عرض الأدلة والبدائل المحتملة"
                        }
                ) {
                    Text(if (expanded) "إخفاء التفاصيل" else "التفاصيل والأدلة")
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (result.visualEvidence.isNotEmpty()) {
                        Text("المؤشرات الملاحظة:", style = MaterialTheme.typography.titleMedium)
                        result.visualEvidence.forEach { evidence ->
                            Text("• $evidence", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (result.alternativeCandidates.isNotEmpty()) {
                        Text("احتمالات بديلة:", style = MaterialTheme.typography.titleMedium)
                        result.alternativeCandidates.forEach { alt ->
                            Text("• ${alt.metal}: ${alt.reason}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (result.possibleFalseIndicators.isNotEmpty()) {
                        Text("مؤشرات قد تكون مضللة:", style = MaterialTheme.typography.titleMedium)
                        result.possibleFalseIndicators.forEach { falseInd ->
                            Text("• $falseInd", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Text(
                text = result.disclaimer,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CameraPreviewBox(
    onCameraReady: (Camera, ImageCapture) -> Unit,
    onFrameAnalyzed: (LightingCondition) -> Unit,
    analyzerExecutor: java.util.concurrent.ExecutorService,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner
) {
    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "معاينة الكاميرا المباشرة لتصوير العينة المعدنية"
            },
        factory = { ctx ->
            PreviewView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = PreviewView.ScaleType.FILL_CENTER
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = surfaceProvider
                        }
                        val imageCapture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build()
                        val imageAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { analysis ->
                                analysis.setAnalyzer(
                                    analyzerExecutor,
                                    MetalFrameLuminanceAnalyzer { condition, _ ->
                                        onFrameAnalyzed(condition)
                                    }
                                )
                            }

                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageCapture,
                            imageAnalysis
                        )
                        onCameraReady(camera, imageCapture)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to bind CameraX use cases", e)
                    }
                }, ContextCompat.getMainExecutor(ctx))
            }
        }
    )
}
