package com.example.game.result

import com.example.game.PlayerSlot
import com.example.game.RoundResult
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode

enum class MatchOutcomeCategory {
    VICTORY,
    DEFEAT
}

enum class RewardReason {
    CPU_VICTORY,
    CPU_DEFEAT_PARTICIPATION,
    TWO_PLAYER_NO_REWARD,
    NO_REWARD
}

data class MatchStatistics(
    val totalRoundsPlayed: Int,
    val player1RoundsWon: Int,
    val player2RoundsWon: Int,
    val totalFlicks: Int,
    val roundHistory: List<RoundResult>
)

data class RewardBreakdown(
    val baseVictoryReward: Int = 0,
    val roundWinBonus: Int = 0,
    val participationReward: Int = 0,
    val difficultyMultiplier: Float = 1f,
    val totalCoinsEarned: Int = 0,
    val reason: RewardReason = RewardReason.NO_REWARD
)

data class MatchResult(
    val matchId: String,
    val mode: GameMode,
    val cpuDifficulty: CpuDifficulty?,
    val levelNumber: Int = 1,
    val outcome: MatchOutcomeCategory,
    val winnerSlot: PlayerSlot,
    val winnerName: String,
    val loserName: String,
    val player1Name: String,
    val player2Name: String,
    val player1Score: Int,
    val player2Score: Int,
    val statistics: MatchStatistics,
    val reward: RewardBreakdown,
    val previousCoinBalance: Int,
    val updatedCoinBalance: Int,
    val rewardClaimed: Boolean
)
