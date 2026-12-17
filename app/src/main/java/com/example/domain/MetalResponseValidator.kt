package com.example.domain

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MetalResponseValidator @Inject constructor(
    private val gson: Gson
) {
    private data class RawCandidate(
        @SerializedName("metal") val metal: String?,
        @SerializedName("reason") val reason: String?
    )

    private data class RawResponse(
        @SerializedName("identified_metal") val identifiedMetal: String?,
        @SerializedName("arabic_name") val arabicName: String?,
        @SerializedName("confidence") val confidence: String?,
        @SerializedName("confidence_percent") val confidencePercent: Int?,
        @SerializedName("visual_evidence") val visualEvidence: List<String?>?,
        @SerializedName("alternative_candidates") val alternativeCandidates: List<RawCandidate?>?,
        @SerializedName("possible_false_indicators") val possibleFalseIndicators: List<String?>?,
        @SerializedName("suggested_field_test") val suggestedFieldTest: String?,
        @SerializedName("capture_guidance") val captureGuidance: String?,
        @SerializedName("disclaimer") val disclaimer: String?,
        @SerializedName("speech") val speech: String?,
        @SerializedName("user_message") val userMessage: String?
    )

    fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val lines = trimmed.lines()
        val dropFirst = if (lines.firstOrNull()?.trim()?.startsWith("```") == true) {
            lines.drop(1)
        } else {
            lines
        }
        val dropLast = if (dropFirst.lastOrNull()?.trim() == "```") {
            dropFirst.dropLast(1)
        } else {
            dropFirst
        }
        return dropLast.joinToString("\n").trim()
    }

    fun parseAndValidate(rawJson: String): Result<MetalAnalysisResult> {
        return try {
            val cleaned = stripMarkdownFences(rawJson)
            if (cleaned.isBlank()) {
                return Result.failure(IllegalArgumentException("Empty JSON response"))
            }

            val element = JsonParser.parseString(cleaned)
            if (!element.isJsonObject) {
                return Result.failure(IllegalArgumentException("Response root must be a JSON object"))
            }
            val obj = element.asJsonObject
            val requiredKeys = listOf(
                "identified_metal",
                "arabic_name",
                "confidence",
                "confidence_percent",
                "visual_evidence",
                "alternative_candidates",
                "possible_false_indicators",
                "suggested_field_test",
                "capture_guidance",
                "disclaimer",
                "speech",
                "user_message"
            )
            for (key in requiredKeys) {
                if (!obj.has(key)) {
                    return Result.failure(IllegalArgumentException("Missing required key: $key"))
                }
            }

            val raw = gson.fromJson(obj, RawResponse::class.java)
                ?: return Result.failure(IllegalArgumentException("Unable to deserialize response"))

            val metalEnum = IdentifiedMetal.fromWire(raw.identifiedMetal)
                ?: return Result.failure(IllegalArgumentException("Invalid identified_metal: ${raw.identifiedMetal}"))

            val arabicName = raw.arabicName?.trim().orEmpty()
            if (arabicName != metalEnum.arabicName) {
                return Result.failure(
                    IllegalArgumentException("arabic_name '$arabicName' does not match identified_metal '${metalEnum.wireValue}'")
                )
            }

            val confidenceEnum = ConfidenceLevel.fromWire(raw.confidence)
                ?: return Result.failure(IllegalArgumentException("Invalid confidence: ${raw.confidence}"))

            val confidencePercent = raw.confidencePercent
                ?: return Result.failure(IllegalArgumentException("Missing confidence_percent"))
            if (confidencePercent !in 0..100) {
                return Result.failure(IllegalArgumentException("confidence_percent out of range: $confidencePercent"))
            }

            val visualEvidence = raw.visualEvidence?.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
                ?: return Result.failure(IllegalArgumentException("visual_evidence must be an array"))

            val alternatives = raw.alternativeCandidates?.mapNotNull { candidate ->
                val m = candidate?.metal?.trim().orEmpty()
                val r = candidate?.reason?.trim().orEmpty()
                if (m.isNotEmpty() && r.isNotEmpty()) AlternativeCandidate(m, r) else null
            } ?: return Result.failure(IllegalArgumentException("alternative_candidates must be an array"))

            val falseIndicators = raw.possibleFalseIndicators?.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
                ?: return Result.failure(IllegalArgumentException("possible_false_indicators must be an array"))

            val suggestedFieldTest = raw.suggestedFieldTest?.trim()
                ?: return Result.failure(IllegalArgumentException("suggested_field_test missing"))

            val captureGuidance = raw.captureGuidance
                ?.trim()
                ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

            val rawDisclaimer = raw.disclaimer?.trim().orEmpty()
            val disclaimer = if (rawDisclaimer.isBlank()) {
                DEFAULT_DISCLAIMER
            } else {
                sanitizeNoPriceText(rawDisclaimer)
            }

            val rawSpeech = raw.speech?.trim().orEmpty()
            if (rawSpeech.isBlank()) {
                return Result.failure(IllegalArgumentException("speech cannot be blank"))
            }
            val cleanSpeech = sanitizeSpeechForTts(rawSpeech)

            val userMessage = raw.userMessage?.trim().orEmpty()
            if (userMessage.isBlank()) {
                return Result.failure(IllegalArgumentException("user_message cannot be blank"))
            }

            if (containsFinancialValuation(cleanSpeech) || containsFinancialValuation(userMessage)) {
                return Result.failure(IllegalArgumentException("Response violated no-pricing policy"))
            }

            Result.success(
                MetalAnalysisResult(
                    identifiedMetal = metalEnum.wireValue,
                    arabicName = metalEnum.arabicName,
                    confidence = confidenceEnum.wireValue,
                    confidencePercent = confidencePercent,
                    visualEvidence = visualEvidence,
                    alternativeCandidates = alternatives,
                    possibleFalseIndicators = falseIndicators,
                    suggestedFieldTest = sanitizeNoPriceText(suggestedFieldTest),
                    captureGuidance = captureGuidance?.let(::sanitizeNoPriceText),
                    disclaimer = disclaimer,
                    speech = cleanSpeech,
                    userMessage = sanitizeNoPriceText(userMessage)
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sanitizeSpeechForTts(text: String): String {
        val normalizedPercent = text.replace("%", " بالمئة")
        val cleanedSymbols = normalizedPercent
            .replace(Regex("[*_`#~|<>\\[\\]{}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleanedSymbols.contains("تقديري") || cleanedSymbols.contains("يقين")) {
            cleanedSymbols
        } else {
            "$cleanedSymbols. تنبيه: هذا التحليل تقديري وليس يقيناً ولا يصلح للبيع أو الشراء."
        }
    }

    private fun sanitizeNoPriceText(text: String): String =
        text.replace(Regex("[*_`#]"), "").replace(Regex("\\s+"), " ").trim()

    private fun containsFinancialValuation(text: String): Boolean {
        val forbidden = listOf("$", "€", "£", "دولار", "ريال", "درهم", "دينار", "يورو", "سعر الغرام", "سعر الجرام")
        return forbidden.any { token -> text.contains(token, ignoreCase = true) }
    }

    companion object {
        const val DEFAULT_DISCLAIMER =
            "هذا التحليل تقديري فقط وليس يقيناً، ولا يصلح للبيع أو الشراء أو التقييم المالي، ولا يغني عن الفحص المخبري المعتمد."
    }
}
