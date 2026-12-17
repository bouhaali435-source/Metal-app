package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.screens.CameraIdentifyScreen
import com.example.ui.screens.FieldTestsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen

enum class BasiraDestination(
    val route: String,
    val labelResId: Int,
    val icon: ImageVector,
    val a11yDescription: String
) {
    CAMERA("camera", R.string.nav_camera, Icons.Filled.CameraAlt, "تبويب الكاميرا والتعرف على المعدن"),
    FIELD_TESTS("field_tests", R.string.nav_field_tests, Icons.Filled.Science, "تبويب الاختبارات الميدانية غير البصرية"),
    HISTORY("history", R.string.nav_history, Icons.Filled.History, "تبويب سجل التحليلات السابقة"),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, "تبويب الإعدادات وإمكانية الوصول")
}

@Composable
fun BasiraApp(
    viewModel: BasiraViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val ttsStatus by viewModel.ttsStatus.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isListeningVoiceCommand by viewModel.isListeningVoiceCommand.collectAsStateWithLifecycle()
    val voiceCommandError by viewModel.voiceCommandError.collectAsStateWithLifecycle()
    val lightingCondition by viewModel.lightingCondition.collectAsStateWithLifecycle()
    val liveGuidanceMessage by viewModel.liveGuidanceMessage.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val torchEnabled by viewModel.torchEnabled.collectAsStateWithLifecycle()

    var isCameraPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { resultMap ->
        isCameraPermissionGranted = resultMap[Manifest.permission.CAMERA] ?: (
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            )
        if (!settings.onboardingCompleted) {
            viewModel.completeOnboarding()
        }
    }

    val requestAllAppPermissions = {
        permissionsLauncher.launch(
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    if (!settings.onboardingCompleted) {
        OnboardingScreen(
            onSpeakIntro = viewModel::speakOnboardingIntro,
            onRequestPermissionsAndStart = requestAllAppPermissions,
            onContinueWithoutPermissions = viewModel::completeOnboarding
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: BasiraDestination.CAMERA.route

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                BasiraDestination.entries.forEach { destination ->
                    val label = stringResource(destination.labelResId)
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(destination.icon, contentDescription = null) },
                        label = { Text(label) },
                        modifier = Modifier
                            .testTag("nav_${destination.route}")
                            .semantics { contentDescription = destination.a11yDescription }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = BasiraDestination.CAMERA.route
            ) {
                composable(BasiraDestination.CAMERA.route) {
                    CameraIdentifyScreen(
                        isCameraPermissionGranted = isCameraPermissionGranted,
                        ttsStatus = ttsStatus,
                        lightingCondition = lightingCondition,
                        liveGuidanceMessage = liveGuidanceMessage,
                        analysisState = analysisState,
                        torchEnabled = torchEnabled,
                        isSpeaking = isSpeaking,
                        isListeningVoiceCommand = isListeningVoiceCommand,
                        voiceCommandError = voiceCommandError,
                        captureTrigger = viewModel.captureTrigger,
                        onRequestCameraPermission = requestAllAppPermissions,
                        onFrameAnalyzed = viewModel::onFrameAnalyzed,
                        onCaptureClicked = viewModel::requestCaptureFromUiOrVoice,
                        onImageCaptured = viewModel::onImageCaptured,
                        onCaptureFailed = viewModel::onCaptureFailed,
                        onConfirmUploadConsent = viewModel::confirmFirstUploadConsent,
                        onCancelUploadConsent = viewModel::cancelUploadConsent,
                        onToggleTorch = viewModel::toggleTorch,
                        onToggleVoiceCommand = viewModel::toggleVoiceCommandsListening,
                        onReplaySpeech = viewModel::replayLastSpeech,
                        onStopSpeech = viewModel::stopSpeech,
                        onSpeakInstructions = viewModel::speakInstructions,
                        onOpenTtsInstall = viewModel::openTtsInstallSettings
                    )
                }
                composable(BasiraDestination.FIELD_TESTS.route) {
                    FieldTestsScreen(
                        onSpeakText = viewModel::speakText,
                        onStopSpeech = viewModel::stopSpeech
                    )
                }
                composable(BasiraDestination.HISTORY.route) {
                    HistoryScreen(
                        records = history,
                        onSpeakRecord = viewModel::speakHistoryRecord,
                        onDeleteRecord = viewModel::deleteHistoryRecord,
                        onClearAll = viewModel::clearHistory
                    )
                }
                composable(BasiraDestination.SETTINGS.route) {
                    SettingsScreen(
                        settings = settings,
                        onSpeechRateChange = viewModel::updateSpeechRate,
                        onVerbosityChange = viewModel::updateVerbosity,
                        onVibrationToggle = viewModel::updateVibration,
                        onVoiceCommandsToggle = viewModel::updateVoiceCommandsEnabled,
                        onBackendModeChange = viewModel::updateBackendMode,
                        onProxyUrlSave = viewModel::updateProxyBaseUrl,
                        onOpenTtsSettings = viewModel::openTtsInstallSettings,
                        onReplayInstructions = viewModel::speakInstructions
                    )
                }
            }
        }
    }
}
