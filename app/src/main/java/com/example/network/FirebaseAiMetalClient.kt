package com.example.network

import android.graphics.BitmapFactory
import android.util.Log
import com.example.domain.AnalysisFailure
import com.example.domain.GeoLocationInfo
import com.example.domain.MetalAnalysisResult
import com.example.domain.MetalResponseValidator
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FirebaseAiMetalClient"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

@Singleton
class FirebaseAiMetalClient @Inject constructor(
    private val validator: MetalResponseValidator
) {
    private val metalSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "identified_metal" to Schema.enumeration(
                    values = listOf("gold", "copper", "iron", "other", "unknown"),
                    description = "Detected metal identifier"
                ),
                "arabic_name" to Schema.enumeration(
                    values = listOf("الذهب", "النحاس", "الحديد", "أخرى", "غير محدد"),
                    description = "Arabic name matching identified_metal"
                ),
                "confidence" to Schema.enumeration(
                    values = listOf("high", "medium", "low"),
                    description = "Confidence level"
                ),
                "confidence_percent" to Schema.integer(description = "Integer from 0 to 100"),
                "visual_evidence" to Schema.array(
                    items = Schema.string(),
                    description = "Observable evidence linking color, luster, texture, and morphology"
                ),
                "alternative_candidates" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "metal" to Schema.string(),
                            "reason" to Schema.string()
                        )
                    ),
                    description = "Alternative possibilities such as pyrite, brass, bronze, or rust"
                ),
                "possible_false_indicators" to Schema.array(
                    items = Schema.string(),
                    description = "Possible misleading lighting or surface factors"
                ),
                "suggested_field_test" to Schema.string(
                    description = "Non-visual field test instructions (magnet, heft, texture, or gentle tap)"
                ),
                "capture_guidance" to Schema.string(
                    description = "Guidance to retake photo if unclear, or null when clear",
                    nullable = true
                ),
                "disclaimer" to Schema.string(
                    description = "Mandatory estimation and non-financial disclaimer in Arabic"
                ),
                "speech" to Schema.string(
                    description = "1 to 3 short Arabic sentences for TTS without symbols and using بالمئة instead of %"
                ),
                "user_message" to Schema.string(
                    description = "Concise Modern Standard Arabic summary"
                )
            )
        )
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = metalSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(MetalPromptSpec.SYSTEM_INSTRUCTION) }
        )

    private val primaryModel by lazy {
        buildModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyze(
        jpegBytes: ByteArray,
        location: GeoLocationInfo?
    ): MetalAnalysisResult = withContext(Dispatchers.IO) {
        val bitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
            ?: throw AnalysisFailure.InvalidImage("تعذر قراءة بيانات الصورة الملتقطة.")

        try {
            val promptContent = content {
                image(bitmap)
                text(MetalPromptSpec.buildUserPrompt(location))
            }

            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                throw AnalysisFailure.InvalidResponse
            }

            validator.parseAndValidate(rawJson).getOrElse { error ->
                Log.e(TAG, "Structured JSON validation failed", error)
                throw AnalysisFailure.InvalidResponse
            }
        } catch (e: AnalysisFailure) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase AI timed out after fallback", e)
            throw AnalysisFailure.ServerUnreachable
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI analysis failed", e)
            val msg = e.message.orEmpty()
            if ("app check" in msg.lowercase() || "403" in msg) {
                throw AnalysisFailure.GenericFailure(
                    "تعذر التحقق من أمان التطبيق (App Check). تأكد من اتصال الإنترنت وإعدادات Firebase ثم أعد المحاولة."
                )
            }
            throw AnalysisFailure.ServerUnreachable
        } finally {
            bitmap.recycle()
        }
    }
}
