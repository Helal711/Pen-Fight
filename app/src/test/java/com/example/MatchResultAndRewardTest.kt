package com.example

import com.example.game.GameState
import com.example.game.MatchPhase
import com.example.game.PenFightGameViewModel
import com.example.game.PlayerSlot
import com.example.game.RoundController
import com.example.game.result.InMemoryWalletPersistence
import com.example.game.result.MatchOutcomeCategory
import com.example.game.result.MatchResultDestination
import com.example.game.result.MatchResultViewModel
import com.example.game.result.RewardCalculator
import com.example.game.result.RewardClaimManager
import com.example.game.result.RewardConfig
import com.example.game.result.RewardReason
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import com.example.ui.viewmodel.PenFightViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchResultAndRewardTest {

    private fun vsCpuConfig(difficulty: CpuDifficulty = CpuDifficulty.MEDIUM) = MatchConfig(
        mode = GameMode.VS_CPU,
        player1Name = "Desk Champ",
        player2Name = difficulty.cpuNameEn,
        cpuDifficulty = difficulty
    )

    private fun twoPlayerConfig() = MatchConfig(
        mode = GameMode.TWO_PLAYER,
        player1Name = "Rafi",
        player2Name = "Tanvir",
        cpuDifficulty = null
    )

    private fun simulateCompletedMatch(
        config: MatchConfig,
        roundWinners: List<PlayerSlot>
    ): GameState {
        var state = RoundController.createInitialGameState(config)
        for ((index, winner) in roundWinners.withIndex()) {
            val activeState = if (state.match.showFinalRoundAnnouncement) {
                state.copy(match = state.match.copy(showFinalRoundAnnouncement = false))
            } else {
                state
            }
            val pen1 = if (winner == PlayerSlot.PLAYER_2) {
                activeState.pen1.copy(isOutOfBounds = true, fallProgress = 1f)
            } else {
                activeState.pen1
            }
            val pen2 = if (winner == PlayerSlot.PLAYER_1) {
                activeState.pen2.copy(isOutOfBounds = true, fallProgress = 1f)
            } else {
                activeState.pen2
            }
            val evaluated = RoundController.evaluateAfterSettled(activeState.match, pen1, pen2)
            state = activeState.copy(match = evaluated, pen1 = pen1, pen2 = pen2)
            if (index < roundWinners.lastIndex && state.match.phase == MatchPhase.ROUND_OVER) {
                state = RoundController.advanceToNextRound(state)
            }
        }
        return state
    }

    @Test
    fun `1 human victory detection in vs cpu mode produces VICTORY outcome`() {
        val completed = simulateCompletedMatch(
            vsCpuConfig(CpuDifficulty.MEDIUM),
            listOf(PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_1)
        )
        val appVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 250))
        val resultVm = MatchResultViewModel()

        val result = resultVm.finalizeCompletedMatch(completed, appVm::claimMatchReward)
        assertNotNull(result)
        assertEquals(MatchOutcomeCategory.VICTORY, result!!.outcome)
        assertEquals(PlayerSlot.PLAYER_1, result.winnerSlot)
        assertEquals("Desk Champ", result.winnerName)
        assertEquals(45, result.player1Score)
        assertEquals(10, result.player2Score)
    }

    @Test
    fun `2 cpu victory detection in vs cpu mode produces DEFEAT outcome`() {
        val completed = simulateCompletedMatch(
            vsCpuConfig(CpuDifficulty.HARD),
            listOf(PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_2)
        )
        val appVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 250))
        val resultVm = MatchResultViewModel()

        val result = resultVm.finalizeCompletedMatch(completed, appVm::claimMatchReward)
        assertNotNull(result)
        assertEquals(MatchOutcomeCategory.DEFEAT, result!!.outcome)
        assertEquals(PlayerSlot.PLAYER_2, result.winnerSlot)
        assertEquals(CpuDifficulty.HARD.cpuNameEn, result.winnerName)
        assertEquals(10, result.player1Score)
        assertEquals(45, result.player2Score)
    }

    @Test
    fun `3 completed 4-round match records 35-20 points and complete round history`() {
        val completed = simulateCompletedMatch(
            vsCpuConfig(CpuDifficulty.MEDIUM),
            listOf(PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_1)
        )
        val appVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 100))
        val resultVm = MatchResultViewModel()

        val result = resultVm.finalizeCompletedMatch(completed, appVm::claimMatchReward)!!
        assertEquals(35, result.player1Score)
        assertEquals(20, result.player2Score)
        assertEquals(4, result.statistics.totalRoundsPlayed)
        assertEquals(4, result.statistics.roundHistory.size)
        assertEquals(1, result.statistics.roundHistory[0].roundNumber)
        assertEquals(2, result.statistics.roundHistory[1].roundNumber)
        assertEquals(3, result.statistics.roundHistory[2].roundNumber)
        assertEquals(4, result.statistics.roundHistory[3].roundNumber)
        assertTrue(result.statistics.roundHistory[3].isFinalRound)
        assertEquals(25, result.statistics.roundHistory[3].pointsAwarded)
    }

    @Test
    fun `4 easy difficulty applies 0_5x reward multiplier`() {
        val calc = RewardCalculator(RewardConfig(victoryBaseCoins = 50, roundWinBonusCoins = 10))
        val reward = calc.calculate(
            mode = GameMode.VS_CPU,
            cpuDifficulty = CpuDifficulty.EASY,
            winnerSlot = PlayerSlot.PLAYER_1,
            humanRoundsWon = 2
        )
        // Base: 50 * 0.5 = 25, Round bonus: 2 * 10 * 0.5 = 10 -> Total = 35
        assertEquals(0.5f, reward.difficultyMultiplier, 0.001f)
        assertEquals(25, reward.baseVictoryReward)
        assertEquals(10, reward.roundWinBonus)
        assertEquals(35, reward.totalCoinsEarned)
    }

    @Test
    fun `5 medium difficulty applies 1_0x reward multiplier`() {
        val calc = RewardCalculator(RewardConfig(victoryBaseCoins = 50, roundWinBonusCoins = 10))
        val reward = calc.calculate(
            mode = GameMode.VS_CPU,
            cpuDifficulty = CpuDifficulty.MEDIUM,
            winnerSlot = PlayerSlot.PLAYER_1,
            humanRoundsWon = 2
        )
        // Base: 50 * 1.0 = 50, Round bonus: 2 * 10 * 1.0 = 20 -> Total = 70
        assertEquals(1.0f, reward.difficultyMultiplier, 0.001f)
        assertEquals(50, reward.baseVictoryReward)
        assertEquals(20, reward.roundWinBonus)
        assertEquals(70, reward.totalCoinsEarned)
    }

    @Test
    fun `6 hard difficulty applies 1_5x reward multiplier`() {
        val calc = RewardCalculator(RewardConfig(victoryBaseCoins = 50, roundWinBonusCoins = 10))
        val reward = calc.calculate(
            mode = GameMode.VS_CPU,
            cpuDifficulty = CpuDifficulty.HARD,
            winnerSlot = PlayerSlot.PLAYER_1,
            humanRoundsWon = 2
        )
        // Base: 50 * 1.5 = 75, Round bonus: 2 * 10 * 1.5 = 30 -> Raw 105, capped at maxCoinsPerMatch = 100
        assertEquals(1.5f, reward.difficultyMultiplier, 0.001f)
        assertEquals(75, reward.baseVictoryReward)
        assertEquals(30, reward.roundWinBonus)
        assertEquals(100, reward.totalCoinsEarned)
    }

    @Test
    fun `7 two player mode restricts competitive coin rewards by default`() {
        val calc = RewardCalculator(RewardConfig())
        val reward = calc.calculate(
            mode = GameMode.TWO_PLAYER,
            cpuDifficulty = null,
            winnerSlot = PlayerSlot.PLAYER_1,
            humanRoundsWon = 2
        )
        assertEquals(0, reward.totalCoinsEarned)
        assertEquals(RewardReason.TWO_PLAYER_NO_REWARD, reward.reason)

        // End-to-end verification in Two Player mode keeps wallet unchanged
        val completed = simulateCompletedMatch(
            twoPlayerConfig(),
            listOf(PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_2)
        )
        val appVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 250))
        val resultVm = MatchResultViewModel(calc)
        val result = resultVm.finalizeCompletedMatch(completed, appVm::claimMatchReward)!!
        assertEquals(MatchOutcomeCategory.VICTORY, result.outcome)
        assertEquals("Tanvir", result.winnerName)
        assertEquals(45, result.player2Score)
        assertEquals(0, result.reward.totalCoinsEarned)
        assertEquals(250, appVm.uiState.value.coinBalance)
    }

    @Test
    fun `8 defeat participation reward respects multiplier and configuration toggle`() {
        val enabledCalc = RewardCalculator(
            RewardConfig(defeatParticipationCoins = 20, enableDefeatParticipationReward = true)
        )
        val mediumDefeat = enabledCalc.calculate(
            mode = GameMode.VS_CPU,
            cpuDifficulty = CpuDifficulty.MEDIUM,
            winnerSlot = PlayerSlot.PLAYER_2,
            humanRoundsWon = 1
        )
        assertEquals(20, mediumDefeat.participationReward)
        assertEquals(20, mediumDefeat.totalCoinsEarned)
        assertEquals(RewardReason.CPU_DEFEAT_PARTICIPATION, mediumDefeat.reason)

        val disabledCalc = RewardCalculator(
            RewardConfig(defeatParticipationCoins = 20, enableDefeatParticipationReward = false)
        )
        val noRewardDefeat = disabledCalc.calculate(
            mode = GameMode.VS_CPU,
            cpuDifficulty = CpuDifficulty.MEDIUM,
            winnerSlot = PlayerSlot.PLAYER_2,
            humanRoundsWon = 1
        )
        assertEquals(0, noRewardDefeat.totalCoinsEarned)
        assertEquals(RewardReason.NO_REWARD, noRewardDefeat.reason)
    }

    @Test
    fun `9 duplicate reward prevention blocks claiming same match twice`() {
        val persistence = InMemoryWalletPersistence(initialBalance = 200)
        val appVm = PenFightViewModel(persistence)
        val resultVm = MatchResultViewModel()
        val completed = simulateCompletedMatch(
            vsCpuConfig(CpuDifficulty.MEDIUM),
            listOf(PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_1)
        )

        val first = resultVm.finalizeCompletedMatch(completed, appVm::claimMatchReward)!!
        assertTrue(first.rewardClaimed)
        assertEquals(270, appVm.uiState.value.coinBalance)

        // Calling finalize again (e.g. screen recreation) must NOT re-credit coins
        resultVm.finalizeCompletedMatch(completed, appVm::claimMatchReward)
        assertEquals(270, appVm.uiState.value.coinBalance)

        // Direct second claim attempt with same matchId must be rejected by RewardClaimManager
        val secondAttempt = appVm.claimMatchReward(
            matchId = completed.match.matchId,
            rewardCoins = 70,
            isMatchCompleted = true
        )
        assertFalse(secondAttempt.wasClaimedNow)
        assertEquals(0, secondAttempt.coinsAdded)
        assertEquals(270, appVm.uiState.value.coinBalance)
    }

    @Test
    fun `10 unfinished or restarted match cannot claim rewards`() {
        val appVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 250))
        val resultVm = MatchResultViewModel()
        val gameVm = PenFightGameViewModel()
        gameVm.initializeMatch(vsCpuConfig(CpuDifficulty.HARD))

        // Match is still READY_FOR_FLICK -> finalization must return null and claim nothing
        val unfinishedResult = resultVm.finalizeCompletedMatch(gameVm.gameState.value, appVm::claimMatchReward)
        assertNull(unfinishedResult)
        assertEquals(250, appVm.uiState.value.coinBalance)

        // Direct claim with isMatchCompleted = false must be rejected
        val claimAttempt = appVm.claimMatchReward(
            matchId = gameVm.gameState.value.match.matchId,
            rewardCoins = 100,
            isMatchCompleted = false
        )
        assertFalse(claimAttempt.wasClaimedNow)
        assertEquals(250, appVm.uiState.value.coinBalance)

        // Restarting mid-match also never grants coins
        gameVm.restartMatch()
        assertEquals(250, appVm.uiState.value.coinBalance)
    }

    @Test
    fun `11 wallet balance updates once, persists locally, and never becomes negative`() {
        val persistence = InMemoryWalletPersistence(initialBalance = 300)
        val manager = RewardClaimManager(persistence)

        val negativeAttempt = manager.tryClaim(
            matchId = "match-neg",
            rewardCoins = -50,
            currentBalance = 300,
            isMatchCompleted = true
        )
        assertTrue(negativeAttempt.wasClaimedNow)
        assertEquals(0, negativeAttempt.coinsAdded)
        assertEquals(300, negativeAttempt.updatedBalance)
        assertEquals(300, persistence.loadCoinBalance())

        val validAttempt = manager.tryClaim(
            matchId = "match-win-1",
            rewardCoins = 70,
            currentBalance = 300,
            isMatchCompleted = true
        )
        assertTrue(validAttempt.wasClaimedNow)
        assertEquals(300, validAttempt.previousBalance)
        assertEquals(370, validAttempt.updatedBalance)
        assertEquals(370, persistence.loadCoinBalance())
        assertTrue("match-win-1" in persistence.loadClaimedMatchIds())
    }

    @Test
    fun `12 play again resets match scores, pens, and turns while preserving mode and difficulty`() {
        val config = vsCpuConfig(CpuDifficulty.HARD)
        val gameVm = PenFightGameViewModel()
        gameVm.initializeMatch(config)

        // Simulate a flick to dirty state
        val p1 = gameVm.gameState.value.pen1
        assertTrue(gameVm.onTouchStart(p1.x, p1.y))
        gameVm.onTouchDrag(p1.x, p1.y + 80f)
        gameVm.onTouchRelease()
        assertEquals(1, gameVm.gameState.value.match.totalFlicks)

        // Play Again re-initializes with same MatchConfig
        val appVm = PenFightViewModel()
        appVm.selectGameMode(GameMode.VS_CPU)
        appVm.selectCpuDifficulty(CpuDifficulty.HARD)
        assertTrue(appVm.confirmAndStartMatch())
        val firstNonce = appVm.uiState.value.matchSessionNonce
        appVm.preparePlayAgainSession()
        assertEquals(firstNonce + 1, appVm.uiState.value.matchSessionNonce)

        gameVm.initializeMatch(appVm.uiState.value.activeMatchConfig)
        val reset = gameVm.gameState.value
        assertEquals(GameMode.VS_CPU, reset.match.mode)
        assertEquals(CpuDifficulty.HARD, reset.match.cpuDifficulty)
        assertEquals(1, reset.match.currentRound)
        assertEquals(0, reset.match.player1.roundsWon)
        assertEquals(0, reset.match.player2.roundsWon)
        assertEquals(0, reset.match.turnsTakenInRound)
        assertEquals(0, reset.match.totalFlicks)
        assertTrue(reset.match.roundHistory.isEmpty())
        assertEquals(MatchPhase.READY_FOR_FLICK, reset.match.phase)
        assertEquals(RoundController.createSpawnPen1(), reset.pen1)
        assertEquals(RoundController.createSpawnPen2(), reset.pen2)
    }

    @Test
    fun `13 match identifier regenerates on restart and play again`() {
        val gameVm = PenFightGameViewModel()
        val config = vsCpuConfig(CpuDifficulty.MEDIUM)
        gameVm.initializeMatch(config)
        val firstMatchId = gameVm.gameState.value.match.matchId

        gameVm.restartMatch()
        val restartedMatchId = gameVm.gameState.value.match.matchId

        gameVm.initializeMatch(config)
        val playAgainMatchId = gameVm.gameState.value.match.matchId

        assertTrue(firstMatchId.isNotBlank())
        assertNotEquals(firstMatchId, restartedMatchId)
        assertNotEquals(restartedMatchId, playAgainMatchId)
        assertNotEquals(firstMatchId, playAgainMatchId)
    }

    @Test
    fun `14 result navigation state routes to VICTORY or DEFEAT and clears cleanly`() {
        val appVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 250))
        val resultVm = MatchResultViewModel()

        // Human Victory -> VICTORY destination
        val winState = simulateCompletedMatch(
            vsCpuConfig(CpuDifficulty.EASY),
            listOf(PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_1)
        )
        resultVm.finalizeCompletedMatch(winState, appVm::claimMatchReward)
        assertEquals(MatchResultDestination.VICTORY, resultVm.uiState.value.pendingDestination)
        resultVm.consumePendingDestination()
        assertEquals(MatchResultDestination.NONE, resultVm.uiState.value.pendingDestination)
        assertNotNull(resultVm.uiState.value.currentResult)

        resultVm.clearResult()
        assertNull(resultVm.uiState.value.currentResult)

        // CPU Victory -> DEFEAT destination
        val lossState = simulateCompletedMatch(
            vsCpuConfig(CpuDifficulty.EASY),
            listOf(PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_2, PlayerSlot.PLAYER_2)
        )
        resultVm.finalizeCompletedMatch(lossState, appVm::claimMatchReward)
        assertEquals(MatchResultDestination.DEFEAT, resultVm.uiState.value.pendingDestination)
    }
}
