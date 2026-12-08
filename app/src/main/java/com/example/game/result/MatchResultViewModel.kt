package com.example.game.result

import androidx.lifecycle.ViewModel
import com.example.game.GameState
import com.example.game.MatchPhase
import com.example.game.PlayerSlot
import com.example.ui.viewmodel.GameMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class MatchResultDestination {
    NONE,
    VICTORY,
    DEFEAT
}

data class MatchResultUiState(
    val currentResult: MatchResult? = null,
    val pendingDestination: MatchResultDestination = MatchResultDestination.NONE
)

/**
 * Coordinates match result finalization, statistics aggregation, single-claim reward crediting,
 * and result screen navigation state (Victory vs Defeat).
 */
class MatchResultViewModel(
    private val rewardCalculator: RewardCalculator = RewardCalculator()
) : ViewModel() {

    private val _uiState = MutableStateFlow(MatchResultUiState())
    val uiState: StateFlow<MatchResultUiState> = _uiState.asStateFlow()

    /**
     * Finalizes a completed match once per unique matchId, claims coins via the wallet callback,
     * and sets the navigation target to VICTORY or DEFEAT.
     */
    fun finalizeCompletedMatch(
        gameState: GameState,
        claimWalletReward: (matchId: String, rewardCoins: Int, isMatchCompleted: Boolean) -> RewardClaimOutcome
    ): MatchResult? {
        val match = gameState.match
        val winnerSlot = match.matchWinner
        if (match.phase != MatchPhase.MATCH_OVER || winnerSlot == null) {
            return null
        }

        // Prevent duplicate finalization / re-claim if the same matchId is observed again
        val existing = _uiState.value.currentResult
        if (existing != null && existing.matchId == match.matchId) {
            return existing
        }

        val outcome = when {
            match.mode == GameMode.VS_CPU && winnerSlot == PlayerSlot.PLAYER_2 -> MatchOutcomeCategory.DEFEAT
            else -> MatchOutcomeCategory.VICTORY
        }

        val reward = rewardCalculator.calculate(
            mode = match.mode,
            cpuDifficulty = match.cpuDifficulty,
            winnerSlot = winnerSlot,
            humanRoundsWon = match.player1.roundsWon
        )

        val claimOutcome = claimWalletReward(match.matchId, reward.totalCoinsEarned, true)

        val winnerName = if (winnerSlot == PlayerSlot.PLAYER_1) match.player1.name else match.player2.name
        val loserName = if (winnerSlot == PlayerSlot.PLAYER_1) match.player2.name else match.player1.name

        val history = if (match.roundHistory.isNotEmpty()) {
            match.roundHistory
        } else {
            listOfNotNull(match.lastRoundResult)
        }

        val stats = MatchStatistics(
            totalRoundsPlayed = history.size.coerceAtLeast(match.player1.roundsWon + match.player2.roundsWon),
            player1RoundsWon = match.player1.roundsWon,
            player2RoundsWon = match.player2.roundsWon,
            totalFlicks = match.totalFlicks,
            roundHistory = history
        )

        val result = MatchResult(
            matchId = match.matchId,
            mode = match.mode,
            cpuDifficulty = match.cpuDifficulty,
            levelNumber = match.levelNumber,
            outcome = outcome,
            winnerSlot = winnerSlot,
            winnerName = winnerName,
            loserName = loserName,
            player1Name = match.player1.name,
            player2Name = match.player2.name,
            player1Score = match.player1.score,
            player2Score = match.player2.score,
            statistics = stats,
            reward = reward,
            previousCoinBalance = claimOutcome.previousBalance,
            updatedCoinBalance = claimOutcome.updatedBalance,
            rewardClaimed = claimOutcome.wasClaimedNow
        )

        val destination = if (outcome == MatchOutcomeCategory.VICTORY) {
            MatchResultDestination.VICTORY
        } else {
            MatchResultDestination.DEFEAT
        }

        _uiState.value = MatchResultUiState(
            currentResult = result,
            pendingDestination = destination
        )
        return result
    }

    fun consumePendingDestination() {
        _uiState.update { it.copy(pendingDestination = MatchResultDestination.NONE) }
    }

    fun clearResult() {
        _uiState.value = MatchResultUiState()
    }
}
