package com.example.game.result

import com.example.game.PlayerSlot
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import kotlin.math.roundToInt

/**
 * Pure, deterministic coin reward calculator backed by configurable RewardConfig.
 */
class RewardCalculator(
    private val config: RewardConfig = RewardConfig()
) {

    fun calculate(
        mode: GameMode,
        cpuDifficulty: CpuDifficulty?,
        winnerSlot: PlayerSlot,
        humanRoundsWon: Int
    ): RewardBreakdown {
        val safeRoundsWon = humanRoundsWon.coerceAtLeast(0)

        if (mode == GameMode.TWO_PLAYER) {
            return if (config.enableTwoPlayerRewards) {
                val base = config.victoryBaseCoins.coerceAtLeast(0)
                val bonus = (safeRoundsWon * config.roundWinBonusCoins).coerceAtLeast(0)
                RewardBreakdown(
                    baseVictoryReward = base,
                    roundWinBonus = bonus,
                    participationReward = 0,
                    difficultyMultiplier = 1f,
                    totalCoinsEarned = capPerMatch(base + bonus),
                    reason = RewardReason.CPU_VICTORY
                )
            } else {
                RewardBreakdown(
                    difficultyMultiplier = 1f,
                    totalCoinsEarned = 0,
                    reason = RewardReason.TWO_PLAYER_NO_REWARD
                )
            }
        }

        // VS CPU mode
        val multiplier = config.multiplierFor(cpuDifficulty).coerceAtLeast(0f)

        return if (winnerSlot == PlayerSlot.PLAYER_1) {
            val baseVictory = (config.victoryBaseCoins * multiplier).roundToInt().coerceAtLeast(0)
            val roundBonus = (safeRoundsWon * config.roundWinBonusCoins * multiplier)
                .roundToInt()
                .coerceAtLeast(0)
            val total = capPerMatch(baseVictory + roundBonus)
            RewardBreakdown(
                baseVictoryReward = baseVictory,
                roundWinBonus = roundBonus,
                participationReward = 0,
                difficultyMultiplier = multiplier,
                totalCoinsEarned = total,
                reason = RewardReason.CPU_VICTORY
            )
        } else {
            if (config.enableDefeatParticipationReward) {
                val participation = capPerMatch(
                    (config.defeatParticipationCoins * multiplier).roundToInt()
                )
                RewardBreakdown(
                    baseVictoryReward = 0,
                    roundWinBonus = 0,
                    participationReward = participation,
                    difficultyMultiplier = multiplier,
                    totalCoinsEarned = participation,
                    reason = RewardReason.CPU_DEFEAT_PARTICIPATION
                )
            } else {
                RewardBreakdown(
                    difficultyMultiplier = multiplier,
                    totalCoinsEarned = 0,
                    reason = RewardReason.NO_REWARD
                )
            }
        }
    }

    private fun capPerMatch(rawCoins: Int): Int {
        val nonNegative = rawCoins.coerceAtLeast(0)
        val cap = config.maxCoinsPerMatch
        return if (cap > 0) nonNegative.coerceAtMost(cap) else nonNegative
    }
}
