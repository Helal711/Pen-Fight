package com.example.game.result

import com.example.ui.viewmodel.CpuDifficulty

/**
 * Centralized, configurable balancing parameters for Pen Fight match coin rewards.
 */
data class RewardConfig(
    val victoryBaseCoins: Int = 50,
    val roundWinBonusCoins: Int = 10,
    val defeatParticipationCoins: Int = 15,
    val enableDefeatParticipationReward: Boolean = true,
    val enableTwoPlayerRewards: Boolean = false,
    val easyMultiplier: Float = 0.5f,
    val mediumMultiplier: Float = 1.0f,
    val hardMultiplier: Float = 1.5f,
    val maxCoinsPerMatch: Int = 100
) {
    fun multiplierFor(difficulty: CpuDifficulty?): Float = when (difficulty) {
        CpuDifficulty.EASY -> easyMultiplier
        CpuDifficulty.MEDIUM -> mediumMultiplier
        CpuDifficulty.HARD -> hardMultiplier
        null -> 1.0f
    }
}
