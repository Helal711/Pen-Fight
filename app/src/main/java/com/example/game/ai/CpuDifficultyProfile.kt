package com.example.game.ai

import com.example.ui.viewmodel.CpuDifficulty

/**
 * Configurable decision-quality parameters per CPU difficulty level.
 *
 * All difficulties share identical GamePhysics rules, DeskBounds, and FlickController limits;
 * difficulty strictly governs decision quality, candidate search breadth, and aiming precision.
 */
data class CpuDifficultyProfile(
    val difficulty: CpuDifficulty,
    val aimJitterMaxDegrees: Float,
    val powerJitterRange: Float,
    val minPower: Float,
    val maxPower: Float,
    val suboptimalShotChance: Float,
    val candidateAngleCount: Int,
    val candidatePowerSteps: Int,
    val knockoutWeight: Float,
    val edgeSafetyWeight: Float,
    val centerControlWeight: Float,
    val thinkingDelayMs: Long,
    val aimAnimationDurationMs: Long
) {
    companion object {
        fun forDifficulty(difficulty: CpuDifficulty): CpuDifficultyProfile = when (difficulty) {
            CpuDifficulty.EASY -> CpuDifficultyProfile(
                difficulty = CpuDifficulty.EASY,
                aimJitterMaxDegrees = 15.5f,
                powerJitterRange = 0.17f,
                minPower = 0.24f,
                maxPower = 0.70f,
                suboptimalShotChance = 0.28f,
                candidateAngleCount = 1,
                candidatePowerSteps = 1,
                knockoutWeight = 0.35f,
                edgeSafetyWeight = 0.30f,
                centerControlWeight = 0.15f,
                thinkingDelayMs = 700L,
                aimAnimationDurationMs = 500L
            )

            CpuDifficulty.MEDIUM -> CpuDifficultyProfile(
                difficulty = CpuDifficulty.MEDIUM,
                aimJitterMaxDegrees = 7.2f,
                powerJitterRange = 0.085f,
                minPower = 0.32f,
                maxPower = 0.86f,
                suboptimalShotChance = 0.08f,
                candidateAngleCount = 5,
                candidatePowerSteps = 2,
                knockoutWeight = 0.90f,
                edgeSafetyWeight = 0.75f,
                centerControlWeight = 0.40f,
                thinkingDelayMs = 800L,
                aimAnimationDurationMs = 540L
            )

            CpuDifficulty.HARD -> CpuDifficultyProfile(
                difficulty = CpuDifficulty.HARD,
                aimJitterMaxDegrees = 3.2f,
                powerJitterRange = 0.042f,
                minPower = 0.38f,
                maxPower = 0.93f,
                suboptimalShotChance = 0f,
                candidateAngleCount = 15,
                candidatePowerSteps = 4,
                knockoutWeight = 1.60f,
                edgeSafetyWeight = 1.25f,
                centerControlWeight = 0.65f,
                thinkingDelayMs = 920L,
                aimAnimationDurationMs = 600L
            )
        }

        /**
         * Applies subtle, fair skill progression for higher levels (Level 4+)
         * while preserving identical physics and FlickController speed caps.
         */
        fun forDifficultyAndLevel(
            difficulty: CpuDifficulty,
            levelNumber: Int
        ): CpuDifficultyProfile {
            val base = forDifficulty(difficulty)
            val extraLevels = (levelNumber - 3).coerceIn(0, 6)
            if (extraLevels == 0) return base
            return base.copy(
                aimJitterMaxDegrees = (base.aimJitterMaxDegrees - extraLevels * 0.25f).coerceAtLeast(1.6f),
                powerJitterRange = (base.powerJitterRange - extraLevels * 0.004f).coerceAtLeast(0.018f),
                knockoutWeight = base.knockoutWeight + extraLevels * 0.08f,
                edgeSafetyWeight = base.edgeSafetyWeight + extraLevels * 0.05f
            )
        }
    }
}
