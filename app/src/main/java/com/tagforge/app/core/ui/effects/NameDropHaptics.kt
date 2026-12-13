package com.tagforge.app.core.ui.effects

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Flagship-grade crescendo haptic patterns inspired by NameDrop's Taptic Engine swell.
 * Uses Android 11+ VibrationEffect.Composition primitives when supported by the device motor
 * (e.g., Galaxy S24 Ultra X-axis linear actuator), with smooth waveform fallbacks.
 */
object NameDropHaptics {

    fun playWaveArrival(context: Context, enabled: Boolean) {
        if (!enabled) return
        val vibrator = resolveVibrator(context) ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val primitives = intArrayOf(
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                    VibrationEffect.Composition.PRIMITIVE_THUD
                )
                val supported = vibrator.areAllPrimitivesSupported(*primitives)
                if (supported) {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.42f, 0)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.88f, 32)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 24)
                        .compose()
                    vibrator.vibrate(effect)
                    return
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator.hasAmplitudeControl()) {
                val effect = VibrationEffect.createWaveform(
                    longArrayOf(0, 18, 22, 28, 18, 46),
                    intArrayOf(0, 58, 0, 136, 0, 238),
                    -1
                )
                vibrator.vibrate(effect)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(55L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    fun playPeerContactPulse(context: Context, enabled: Boolean) {
        if (!enabled) return
        val vibrator = resolveVibrator(context) ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val primitives = intArrayOf(
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                    VibrationEffect.Composition.PRIMITIVE_TICK
                )
                if (vibrator.areAllPrimitivesSupported(*primitives)) {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.50f, 0)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.80f, 38)
                        .compose()
                    vibrator.vibrate(effect)
                    return
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(28L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
}
