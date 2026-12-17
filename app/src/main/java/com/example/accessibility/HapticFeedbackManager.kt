package com.example.accessibility

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HapticFeedbackManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun vibrateCapture(enabled: Boolean) {
        if (!enabled) return
        vibrateWaveform(longArrayOf(0L, 55L, 40L, 85L))
    }

    fun vibrateSuccess(enabled: Boolean) {
        if (!enabled) return
        vibrateWaveform(longArrayOf(0L, 40L, 50L, 40L, 50L, 95L))
    }

    fun vibrateError(enabled: Boolean) {
        if (!enabled) return
        vibrateWaveform(longArrayOf(0L, 180L, 80L, 180L))
    }

    fun vibrateTick(enabled: Boolean) {
        if (!enabled) return
        vibrateOneShot(30L)
    }

    private fun vibrateOneShot(durationMs: Long) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(durationMs)
        }
    }

    private fun vibrateWaveform(timings: LongArray) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(timings, -1))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(timings, -1)
        }
    }
}
