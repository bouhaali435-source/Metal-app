package com.example.domain

import com.google.gson.annotations.SerializedName

enum class IdentifiedMetal(val wireValue: String, val arabicName: String) {
    GOLD("gold", "الذهب"),
    COPPER("copper", "النحاس"),
    IRON("iron", "الحديد"),
    OTHER("other", "أخرى"),
    UNKNOWN("unknown", "غير محدد");

    companion object {
        fun fromWire(value: String?): IdentifiedMetal? =
            entries.firstOrNull { it.wireValue == value?.trim()?.lowercase() }
    }
}

enum class ConfidenceLevel(val wireValue: String, val arabicLabel: String) {
    HIGH("high", "مرتفعة"),
    MEDIUM("medium", "متوسطة"),
    LOW("low", "منخفضة");

    companion object {
        fun fromWire(value: String?): ConfidenceLevel? =
            entries.firstOrNull { it.wireValue == value?.trim()?.lowercase() }
    }
}

data class AlternativeCandidate(
    @SerializedName("metal") val metal: String,
    @SerializedName("reason") val reason: String
)

data class MetalAnalysisResult(
    @SerializedName("identified_metal") val identifiedMetal: String,
    @SerializedName("arabic_name") val arabicName: String,
    @SerializedName("confidence") val confidence: String,
    @SerializedName("confidence_percent") val confidencePercent: Int,
    @SerializedName("visual_evidence") val visualEvidence: List<String>,
    @SerializedName("alternative_candidates") val alternativeCandidates: List<AlternativeCandidate>,
    @SerializedName("possible_false_indicators") val possibleFalseIndicators: List<String>,
    @SerializedName("suggested_field_test") val suggestedFieldTest: String,
    @SerializedName("capture_guidance") val captureGuidance: String?,
    @SerializedName("disclaimer") val disclaimer: String,
    @SerializedName("speech") val speech: String,
    @SerializedName("user_message") val userMessage: String
) {
    fun metalEnum(): IdentifiedMetal = IdentifiedMetal.fromWire(identifiedMetal) ?: IdentifiedMetal.UNKNOWN
    fun confidenceEnum(): ConfidenceLevel = ConfidenceLevel.fromWire(confidence) ?: ConfidenceLevel.LOW
}

data class GeoLocationInfo(
    val latitude: Double,
    val longitude: Double
)

enum class LightingCondition(
    val arabicFullGuidance: String,
    val arabicBriefGuidance: String
) {
    TOO_DARK(
        arabicFullGuidance = "الإضاءة ضعيفة، يُرجى الانتقال إلى مكان أكثر إضاءة أو تشغيل الكشاف.",
        arabicBriefGuidance = "الإضاءة ضعيفة"
    ),
    TOO_BRIGHT(
        arabicFullGuidance = "الإضاءة قوية جداً، أمِل العينة قليلاً لتجنب اللمعان.",
        arabicBriefGuidance = "الإضاءة قوية جداً"
    ),
    GOOD(
        arabicFullGuidance = "الصورة مناسبة، يمكنك الضغط على زر الالتقاط أو قول التقط.",
        arabicBriefGuidance = "الصورة مناسبة"
    )
}

enum class AnnouncementVerbosity {
    FULL,
    BRIEF
}

enum class AnalysisBackendMode {
    FIREBASE_AI,
    NODE_PROXY
}

data class AppSettings(
    val speechRate: Float = 1.0f,
    val announcementVerbosity: AnnouncementVerbosity = AnnouncementVerbosity.FULL,
    val vibrationEnabled: Boolean = true,
    val voiceCommandsEnabled: Boolean = true,
    val backendMode: AnalysisBackendMode = AnalysisBackendMode.FIREBASE_AI,
    val proxyBaseUrl: String = "http://10.0.2.2:3000",
    val onboardingCompleted: Boolean = false,
    val uploadConsentGranted: Boolean = false
)

sealed class AnalysisFailure(val spokenArabicMessage: String) : Exception(spokenArabicMessage) {
    data object NoInternet : AnalysisFailure(
        "لا يوجد اتصال بالإنترنت. يُرجى التحقق من الشبكة ثم المحاولة مرة أخرى."
    )

    data object ServerUnreachable : AnalysisFailure(
        "الخادم لا يستجيب حالياً. تأكد من الاتصال أو من تشغيل الخادم الوسيط ثم أعد المحاولة."
    )

    data object InvalidResponse : AnalysisFailure(
        "تعذر التحقق من صيغة رد التحليل من الخادم. يُرجى المحاولة مرة أخرى."
    )

    data class InvalidImage(val reason: String? = null) : AnalysisFailure(
        reason?.takeIf { it.isNotBlank() }
            ?: "الصورة غير صالحة أو لا تُظهر عينة معدنية واضحة. يُرجى تعديل الإضاءة وإعادة التصوير."
    )

    data class GenericFailure(val detail: String) : AnalysisFailure(detail)
}
