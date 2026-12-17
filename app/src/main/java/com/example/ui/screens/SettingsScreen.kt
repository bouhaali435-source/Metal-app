package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SettingsVoice
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.domain.AnalysisBackendMode
import com.example.domain.AnnouncementVerbosity
import com.example.domain.AppSettings

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSpeechRateChange: (Float) -> Unit,
    onVerbosityChange: (AnnouncementVerbosity) -> Unit,
    onVibrationToggle: (Boolean) -> Unit,
    onVoiceCommandsToggle: (Boolean) -> Unit,
    onBackendModeChange: (AnalysisBackendMode) -> Unit,
    onProxyUrlSave: (String) -> Unit,
    onOpenTtsSettings: () -> Unit,
    onReplayInstructions: () -> Unit
) {
    var proxyUrlDraft by remember(settings.proxyBaseUrl) { mutableStateOf(settings.proxyBaseUrl) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "الإعدادات وإمكانية الوصول",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() }
            )
        }

        // Mandatory Legal / Scientific Disclaimer Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "تنبيه هام: النتيجة تقديرية ولا تغني عن تحليل مخبري معتمد قبل أي قرار مالي."
                    }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "تنبيه مهم: النتيجة تقديرية فقط ولا تغني عن تحليل مخبري معتمد قبل أي قرار مالي أو بيع أو شراء.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Speech Rate
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("سرعة النطق العربي", style = MaterialTheme.typography.titleMedium)
                    }

                    val rates = listOf(
                        0.75f to "بطيئة",
                        1.0f to "عادية",
                        1.25f to "سريعة",
                        1.5f to "فائقة"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rates.forEach { (rate, label) ->
                            val selected = kotlin.math.abs(settings.speechRate - rate) < 0.05f
                            FilterChip(
                                selected = selected,
                                onClick = { onSpeechRateChange(rate) },
                                label = { Text(label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("speech_rate_$rate")
                                    .semantics {
                                        contentDescription = "تعيين سرعة النطق إلى $label"
                                    }
                            )
                        }
                    }
                }
            }
        }

        // Guidance Verbosity
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("مستوى الإعلان عن تنبيهات التصوير", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = settings.announcementVerbosity == AnnouncementVerbosity.FULL,
                            onClick = { onVerbosityChange(AnnouncementVerbosity.FULL) },
                            label = { Text("كامل") },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("verbosity_full")
                                .semantics { contentDescription = "اختيار الإعلان الصوتي الكامل للتنبيهات" }
                        )
                        FilterChip(
                            selected = settings.announcementVerbosity == AnnouncementVerbosity.BRIEF,
                            onClick = { onVerbosityChange(AnnouncementVerbosity.BRIEF) },
                            label = { Text("مختصر") },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("verbosity_brief")
                                .semantics { contentDescription = "اختيار الإعلان الصوتي المختصر للتنبيهات" }
                        )
                    }
                }
            }
        }

        // Toggles: Vibration & Voice Commands
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("الاهتزاز التفاعلي", style = MaterialTheme.typography.titleMedium)
                                Text("اهتزاز عند الالتقاط والنتائج والأخطاء", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Switch(
                            checked = settings.vibrationEnabled,
                            onCheckedChange = onVibrationToggle,
                            modifier = Modifier
                                .testTag("vibration_switch")
                                .semantics { contentDescription = "تفعيل أو إيقاف الاهتزاز التفاعلي" }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("الأوامر الصوتية بالعربية", style = MaterialTheme.typography.titleMedium)
                                Text("التقط، أعد القراءة، ما الذي تفعله، توقف", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Switch(
                            checked = settings.voiceCommandsEnabled,
                            onCheckedChange = onVoiceCommandsToggle,
                            modifier = Modifier
                                .testTag("voice_commands_switch")
                                .semantics { contentDescription = "تفعيل أو تعطيل الأوامر الصوتية بالعربية" }
                        )
                    }
                }
            }
        }

        // Backend Mode (Firebase AI vs Node.js Proxy)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("خادم تحليل العينات", style = MaterialTheme.typography.titleMedium)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = settings.backendMode == AnalysisBackendMode.FIREBASE_AI,
                            onClick = { onBackendModeChange(AnalysisBackendMode.FIREBASE_AI) },
                            label = { Text("السحابة المدمجة") },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("backend_firebase_chip")
                                .semantics { contentDescription = "استخدام خدمة Firebase AI المدمجة بدون مفتاح" }
                        )
                        FilterChip(
                            selected = settings.backendMode == AnalysisBackendMode.NODE_PROXY,
                            onClick = { onBackendModeChange(AnalysisBackendMode.NODE_PROXY) },
                            label = { Text("الخادم الوسيط") },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("backend_proxy_chip")
                                .semantics { contentDescription = "استخدام الخادم الوسيط Node.js المخصص" }
                        )
                    }

                    if (settings.backendMode == AnalysisBackendMode.NODE_PROXY) {
                        OutlinedTextField(
                            value = proxyUrlDraft,
                            onValueChange = { proxyUrlDraft = it },
                            label = { Text("عنوان الخادم الوسيط") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("proxy_url_input")
                                .semantics { contentDescription = "حقل إدخال رابط الخادم الوسيط Node.js" }
                        )
                        Button(
                            onClick = { onProxyUrlSave(proxyUrlDraft) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_proxy_url_button")
                                .semantics { contentDescription = "حفظ عنوان الخادم الوسيط" }
                        ) {
                            Text("حفظ عنوان الخادم")
                        }
                    }
                }
            }
        }

        // System TTS & Instructions Helpers
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenTtsSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("open_tts_settings_button")
                        .semantics { contentDescription = "فتح إعدادات الصوت العربي في نظام أندرويد" }
                ) {
                    Icon(Icons.Filled.SettingsVoice, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("إعدادات الصوت العربي في النظام")
                }

                OutlinedButton(
                    onClick = onReplayInstructions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("settings_replay_instructions_button")
                        .semantics { contentDescription = "الاستماع إلى تعليمات التطبيق الكاملة" }
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("الاستماع إلى تعليمات التطبيق")
                }
            }
        }
    }
}
