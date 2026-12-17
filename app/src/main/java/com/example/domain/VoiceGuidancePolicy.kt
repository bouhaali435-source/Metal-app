package com.example.domain

class VoiceGuidancePolicy(
    private val cooldownMillis: Long = DEFAULT_COOLDOWN_MS,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    private var lastAnnouncementTimeMs: Long = Long.MIN_VALUE / 2

    fun evaluateAnnouncement(
        condition: LightingCondition,
        verbosity: AnnouncementVerbosity,
        isAnalyzing: Boolean,
        isReadingResult: Boolean
    ): String? {
        if (isAnalyzing || isReadingResult) return null

        val now = clockMillis()
        if (now - lastAnnouncementTimeMs < cooldownMillis) {
            return null
        }

        lastAnnouncementTimeMs = now
        return when (verbosity) {
            AnnouncementVerbosity.FULL -> condition.arabicFullGuidance
            AnnouncementVerbosity.BRIEF -> condition.arabicBriefGuidance
        }
    }

    fun resetCooldown() {
        lastAnnouncementTimeMs = Long.MIN_VALUE / 2
    }

    companion object {
        const val DEFAULT_COOLDOWN_MS = 6_000L
    }
}
