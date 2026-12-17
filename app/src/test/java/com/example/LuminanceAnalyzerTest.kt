package com.example

import com.example.camera.LuminanceCalculator
import com.example.domain.LightingCondition
import org.junit.Assert.assertEquals
import org.junit.Test

class LuminanceAnalyzerTest {

    @Test
    fun `computeAverageLuminance calculates unsigned byte average accurately`() {
        val bytes = byteArrayOf(0, 100.toByte(), 200.toByte(), 255.toByte())
        val avg = LuminanceCalculator.computeAverageLuminance(bytes)
        assertEquals(138.75, avg, 0.01)
    }

    @Test
    fun `classifyLuminance detects dark good and bright frames`() {
        assertEquals(LightingCondition.TOO_DARK, LuminanceCalculator.classifyLuminance(30.0))
        assertEquals(LightingCondition.GOOD, LuminanceCalculator.classifyLuminance(128.0))
        assertEquals(LightingCondition.TOO_BRIGHT, LuminanceCalculator.classifyLuminance(230.0))
    }
}
