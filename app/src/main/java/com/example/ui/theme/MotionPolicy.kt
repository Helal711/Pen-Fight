package com.example.ui.theme

import androidx.compose.runtime.compositionLocalOf

/**
 * CompositionLocal propagating the user's Reduce Motion preference across all screens,
 * buttons, cards, and Canvas visual effects without redundant prop drilling.
 */
val LocalReduceMotion = compositionLocalOf { false }

/**
 * Pure, testable motion policy helper governing consistent screen transitions,
 * ambient loops, and controlled screen shake under Reduce Motion.
 */
object MotionPolicy {
    const val SCREEN_TRANSITION_DURATION_MS: Int = 300
    const val REDUCED_FADE_DURATION_MS: Int = 90
    const val MAX_CONTROLLED_SHAKE_LOGICAL_PX: Float = 10f

    fun effectiveTransitionDurationMs(
        baseDurationMs: Int = SCREEN_TRANSITION_DURATION_MS,
        reduceMotion: Boolean
    ): Int = if (reduceMotion) REDUCED_FADE_DURATION_MS else baseDurationMs.coerceAtLeast(0)

    fun shouldRunAmbientAnimation(reduceMotion: Boolean): Boolean = !reduceMotion

    fun effectiveScreenShakeLogicalPx(
        intensityNormalized: Float,
        reduceMotion: Boolean
    ): Float {
        if (reduceMotion) return 0f
        return intensityNormalized.coerceIn(0f, 1f) * MAX_CONTROLLED_SHAKE_LOGICAL_PX
    }
}
