package com.example

import com.example.accessibility.VoiceCommand
import com.example.accessibility.VoiceCommandParser
import com.example.domain.AnnouncementVerbosity
import com.example.domain.LightingCondition
import com.example.domain.VoiceGuidancePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceGuidancePolicyTest {

    @Test
    fun `voice guidance enforces 6 second cooldown and respects busy states`() {
        var nowMs = 10_000L
        val policy = VoiceGuidancePolicy(cooldownMillis = 6_000L) { nowMs }

        val first = policy.evaluateAnnouncement(
            condition = LightingCondition.TOO_DARK,
            verbosity = AnnouncementVerbosity.FULL,
            isAnalyzing = false,
            isReadingResult = false
        )
        assertEquals(LightingCondition.TOO_DARK.arabicFullGuidance, first)

        // 3 seconds later -> throttled
        nowMs += 3_000L
        assertNull(
            policy.evaluateAnnouncement(
                condition = LightingCondition.GOOD,
                verbosity = AnnouncementVerbosity.BRIEF,
                isAnalyzing = false,
                isReadingResult = false
            )
        )

        // 3.1 more seconds (total 6.1s) while reading result -> suppressed
        nowMs += 3_100L
        assertNull(
            policy.evaluateAnnouncement(
                condition = LightingCondition.GOOD,
                verbosity = AnnouncementVerbosity.BRIEF,
                isAnalyzing = false,
                isReadingResult = true
            )
        )

        // Free to announce now
        val second = policy.evaluateAnnouncement(
            condition = LightingCondition.GOOD,
            verbosity = AnnouncementVerbosity.BRIEF,
            isAnalyzing = false,
            isReadingResult = false
        )
        assertEquals(LightingCondition.GOOD.arabicBriefGuidance, second)
    }

    @Test
    fun `voice command parser matches all five Arabic commands`() {
        assertEquals(VoiceCommand.CAPTURE, VoiceCommandParser.parse("التقط"))
        assertEquals(VoiceCommand.REPLAY, VoiceCommandParser.parse("اعد القراءة"))
        assertEquals(VoiceCommand.WHAT_DO_YOU_DO, VoiceCommandParser.parse("ما الذي تفعله"))
        assertEquals(VoiceCommand.STOP, VoiceCommandParser.parse("توقف"))
        assertEquals(VoiceCommand.REPEAT_INSTRUCTIONS, VoiceCommandParser.parse("تكرار التعليمات"))
        assertNotNull(VoiceCommandParser.parse("أعد القراءة من فضلك"))
        assertNull(VoiceCommandParser.parse("كلمة عشوائية لا علاقة لها"))
    }
}
