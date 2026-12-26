package com.example.core.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

class RingHaptics(context: Context) {

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun tick(view: View?, enabled: Boolean) {
        if (!enabled) return
        val v = vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && v != null && v.hasVibrator()) {
            runCatching {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                return
            }
        }
        view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm(view: View?, enabled: Boolean) {
        if (!enabled) return
        val v = vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && v != null && v.hasVibrator()) {
            runCatching {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                return
            }
        }
        view?.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    fun complete(view: View?, enabled: Boolean) {
        if (!enabled) return
        val v = vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && v != null && v.hasVibrator()) {
            runCatching {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
                return
            }
        }
        view?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    fun cancel(view: View?, enabled: Boolean) {
        if (!enabled) return
        view?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}
