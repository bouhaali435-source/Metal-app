package com.example.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.domain.LightingCondition

object LuminanceCalculator {
    const val DARK_THRESHOLD = 55.0
    const val BRIGHT_THRESHOLD = 215.0

    fun computeAverageLuminance(lumaBytes: ByteArray): Double {
        if (lumaBytes.isEmpty()) return 0.0
        var sum = 0L
        for (byte in lumaBytes) {
            sum += (byte.toInt() and 0xFF)
        }
        return sum.toDouble() / lumaBytes.size
    }

    fun classifyLuminance(averageLuminance: Double): LightingCondition =
        when {
            averageLuminance < DARK_THRESHOLD -> LightingCondition.TOO_DARK
            averageLuminance > BRIGHT_THRESHOLD -> LightingCondition.TOO_BRIGHT
            else -> LightingCondition.GOOD
        }
}

class MetalFrameLuminanceAnalyzer(
    private val onLuminanceMeasured: (LightingCondition, Double) -> Unit
) : ImageAnalysis.Analyzer {

    private var lastSampledTimestampMs = 0L

    override fun analyze(image: ImageProxy) {
        try {
            val now = System.currentTimeMillis()
            if (now - lastSampledTimestampMs < 500L) {
                return
            }
            lastSampledTimestampMs = now

            val yPlane = image.planes.firstOrNull() ?: return
            val buffer = yPlane.buffer
            buffer.rewind()
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)

            val avg = LuminanceCalculator.computeAverageLuminance(bytes)
            val condition = LuminanceCalculator.classifyLuminance(avg)
            onLuminanceMeasured(condition, avg)
        } finally {
            image.close()
        }
    }
}
