package com.example.audio

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf

enum class HapticCue {
    BUTTON_TAP,
    PEN_COLLISION,
    GOLDEN_SMASH,
    PEN_FALLING,
    ROUND_RESULT,
    PURCHASE_SUCCESS
}

interface GameHapticPlayer {
    fun trigger(cue: HapticCue)
    fun setEnabled(enabled: Boolean)
}

object NoOpHapticPlayer : GameHapticPlayer {
    override fun trigger(cue: HapticCue) = Unit
    override fun setEnabled(enabled: Boolean) = Unit
}

val LocalHapticPlayer = staticCompositionLocalOf<GameHapticPlayer> { NoOpHapticPlayer }

/**
 * Safe Android haptic manager respecting the user's Vibration toggle, rate-limiting
 * consecutive pulses to prevent excessive vibration, and handling hardware without a vibrator gracefully.
 */
class HapticManager(
    context: Context,
    initialEnabled: Boolean = true
) : GameHapticPlayer {

    private val vibrator: Vibrator? = resolveVibrator(context.applicationContext)

    @Volatile
    private var enabled: Boolean = initialEnabled

    @Volatile
    private var lastTriggerMs: Long = 0L

    override fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    override fun trigger(cue: HapticCue) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!runCatching { v.hasVibrator() }.getOrDefault(false)) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastTriggerMs < MIN_VIBRATION_INTERVAL_MS && cue != HapticCue.GOLDEN_SMASH) {
            return
        }
        lastTriggerMs = now

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = when (cue) {
                    HapticCue.BUTTON_TAP ->
                        VibrationEffect.createOneShot(14L, 90)
                    HapticCue.PEN_COLLISION ->
                        VibrationEffect.createOneShot(26L, 150)
                    HapticCue.GOLDEN_SMASH ->
                        VibrationEffect.createWaveform(longArrayOf(0L, 42L, 35L, 28L), intArrayOf(0, 235, 0, 175), -1)
                    HapticCue.PEN_FALLING ->
                        VibrationEffect.createOneShot(32L, 130)
                    HapticCue.ROUND_RESULT ->
                        VibrationEffect.createWaveform(longArrayOf(0L, 22L, 45L, 34L), intArrayOf(0, 140, 0, 190), -1)
                    HapticCue.PURCHASE_SUCCESS ->
                        VibrationEffect.createWaveform(longArrayOf(0L, 18L, 40L, 30L), intArrayOf(0, 130, 0, 210), -1)
                }
                v.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val durationMs = when (cue) {
                    HapticCue.BUTTON_TAP -> 14L
                    HapticCue.PEN_COLLISION -> 24L
                    HapticCue.GOLDEN_SMASH -> 50L
                    HapticCue.PEN_FALLING -> 30L
                    HapticCue.ROUND_RESULT -> 35L
                    HapticCue.PURCHASE_SUCCESS -> 35L
                }
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    companion object {
        private const val MIN_VIBRATION_INTERVAL_MS = 65L
    }
}
