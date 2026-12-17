package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingScreen(
    onSpeakIntro: () -> Unit,
    onRequestPermissionsAndStart: () -> Unit,
    onContinueWithoutPermissions: () -> Unit
) {
    LaunchedEffect(Unit) {
        onSpeakIntro()
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "مرحباً بك في بصيرة المعادن",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() }
            )

            Text(
                text = "مساعدك الصوتي للتعرّف التقديري على الحديد والنحاس والذهب عبر الكاميرا والاهتزاز، دون الحاجة إلى النظر إلى الشاشة.",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )

            OutlinedButton(
                onClick = onSpeakIntro,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("onboarding_listen_button")
                    .semantics {
                        contentDescription = "إعادة الاستماع إلى الشرح الصوتي للتطبيق والأذونات"
                    }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.size(10.dp))
                Text("استمع للشرح الصوتي مرة أخرى", style = MaterialTheme.typography.labelLarge)
            }

            PermissionReasonCard(
                icon = Icons.Filled.CameraAlt,
                title = "إذن الكاميرا (أساسي)",
                reason = "لتوجيه الكاميرا نحو العينة المعدنية، وقياس الإضاءة صوتياً كل 6 ثوانٍ، والتقاط صورة العينة للتحليل."
            )

            PermissionReasonCard(
                icon = Icons.Filled.Mic,
                title = "إذن الميكروفون (للأوامر الصوتية)",
                reason = "لتشغيل الأوامر الصوتية مثل: التقط، أعد القراءة، ما الذي تفعله، توقف، وتكرار التعليمات."
            )

            PermissionReasonCard(
                icon = Icons.Filled.LocationOn,
                title = "إذن الموقع التقريبي (اختياري)",
                reason = "لإرفاق المنطقة الجغرافية التقريبية عند التحليل إذا رغبت، ولا يُخزن الموقع على الخادم بعد انتهاء التحليل."
            )

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "تنبيه مهم: التحليل تقديري فقط وليس يقيناً، ولا يغني عن تحليل مخبري معتمد قبل أي قرار مالي أو بيع أو شراء.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Button(
                onClick = onRequestPermissionsAndStart,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .testTag("onboarding_grant_button")
                    .semantics {
                        contentDescription = "منح أذونات الكاميرا والميكروفون والموقع الاختياري والبدء في استخدام التطبيق"
                    }
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.size(10.dp))
                Text("منح الأذونات والبدء الآن", style = MaterialTheme.typography.titleMedium)
            }

            OutlinedButton(
                onClick = onContinueWithoutPermissions,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("onboarding_skip_button")
                    .semantics {
                        contentDescription = "المتابعة إلى الشاشة الرئيسية وطلب الأذونات لاحقاً"
                    }
            ) {
                Text("المتابعة إلى الشاشة الرئيسية", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun PermissionReasonCard(
    icon: ImageVector,
    title: String,
    reason: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "$title: $reason"
            }
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
