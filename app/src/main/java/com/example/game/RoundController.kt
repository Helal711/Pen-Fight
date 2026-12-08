package com.example.game

import com.example.game.ability.AbilityManager
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import java.util.UUID

/**
 * Maps persistent gameplay level numbers (Level 1, Level 2, Level 3, Level 4+)
 * to meaningful CPU opponent difficulty tiers and localized titles.
 */
object LevelProgression {
    const val INITIAL_LEVEL = 1

    fun difficultyForLevel(levelNumber: Int): CpuDifficulty = when (levelNumber.coerceAtLeast(INITIAL_LEVEL)) {
        1 -> CpuDifficulty.EASY
        2 -> CpuDifficulty.MEDIUM
        else -> CpuDifficulty.HARD
    }

    fun cpuOpponentName(
        levelNumber: Int,
        difficulty: CpuDifficulty,
        language: AppLanguage
    ): String {
        val safeLevel = levelNumber.coerceAtLeast(INITIAL_LEVEL)
        return if (safeLevel >= 4 && difficulty == CpuDifficulty.HARD) {
            when (language) {
                AppLanguage.ENGLISH -> "Grandmaster CPU Lv.$safeLevel"
                AppLanguage.BANGLA -> "গ্র্যান্ডমাস্টার সিপিইউ লে.$safeLevel"
            }
        } else {
            difficulty.autoCpuName(language)
        }
    }
}

/**
 * Manages initial pen placement, unlimited-turn round progression until a pen falls off the desk,
 * 3 regular rounds (+10 points each) + Final Round (+25 points) scoring, draw replay,
 * idempotent score awarding, and match victory transitions.
 */
object RoundController {
    const val REGULAR_ROUNDS_COUNT = 3
    const val FINAL_ROUND_NUMBER = 4
    const val TOTAL_ROUNDS_PER_MATCH = 4
    const val REGULAR_ROUND_POINTS = 10
    const val FINAL_ROUND_POINTS = 25

    private const val PEN1_SPAWN_X = DeskBounds.CENTER_X
    private const val PEN1_SPAWN_Y = 1320f
    private const val PEN2_SPAWN_X = DeskBounds.CENTER_X
    private const val PEN2_SPAWN_Y = 600f

    fun pointsForRound(roundNumber: Int): Int {
        return if (roundNumber >= FINAL_ROUND_NUMBER) FINAL_ROUND_POINTS else REGULAR_ROUND_POINTS
    }

    fun createInitialGameState(
        config: MatchConfig,
        matchId: String = UUID.randomUUID().toString()
    ): GameState {
        val isCpuOpponent = config.mode == GameMode.VS_CPU
        val match = MatchState(
            matchId = matchId,
            mode = config.mode,
            cpuDifficulty = config.cpuDifficulty,
            levelNumber = config.levelNumber.coerceAtLeast(LevelProgression.INITIAL_LEVEL),
            player1 = PlayerState(
                slot = PlayerSlot.PLAYER_1,
                name = config.player1Name,
                isCpu = false,
                roundsWon = 0,
                score = 0
            ),
            player2 = PlayerState(
                slot = PlayerSlot.PLAYER_2,
                name = config.player2Name,
                isCpu = isCpuOpponent,
                roundsWon = 0,
                score = 0
            ),
            currentTurn = PlayerSlot.PLAYER_1,
            currentRound = 1,
            turnsTakenInRound = 0,
            totalFlicks = 0,
            phase = MatchPhase.READY_FOR_FLICK,
            lastRoundResult = null,
            roundHistory = emptyList(),
            scoredRoundNumbers = emptySet(),
            showFinalRoundAnnouncement = false,
            matchWinner = null,
            turnChangeVersion = 1,
            player1PenId = config.equippedPenId,
            player2PenId = config.player2PenId
        )
        return GameState(
            match = match,
            pen1 = createSpawnPen1(),
            pen2 = createSpawnPen2(),
            abilities = AbilityManager.createForMatch(
                player1PenId = config.equippedPenId,
                player2PenId = config.player2PenId
            )
        )
    }

    fun createSpawnPen1(): PenState = PenState(
        owner = PlayerSlot.PLAYER_1,
        x = PEN1_SPAWN_X,
        y = PEN1_SPAWN_Y,
        angleDeg = -8f
    )

    fun createSpawnPen2(): PenState = PenState(
        owner = PlayerSlot.PLAYER_2,
        x = PEN2_SPAWN_X,
        y = PEN2_SPAWN_Y,
        angleDeg = 172f
    )

    /**
     * Evaluates desk state once all pens have settled after a flick.
     *
     * Authoritative rule:
     * - A round NEVER ends early while both pens remain on the desk, regardless of turn count.
     * - A round ends ONLY when at least one pen actually falls off the desk:
     *   - Both fell simultaneously -> Draw (0 points), replay same round.
     *   - Only Player 2's pen fell -> Player 1 wins round (+10 pts regular, +25 pts Final Round).
     *   - Only Player 1's pen fell -> Player 2 wins round (+10 pts regular, +25 pts Final Round).
     */
    fun evaluateAfterSettled(
        match: MatchState,
        pen1: PenState,
        pen2: PenState
    ): MatchState {
        // Strict guard against duplicate evaluation/awarding after round or match is already resolved
        if (match.phase == MatchPhase.ROUND_OVER || match.phase == MatchPhase.MATCH_OVER) {
            return match
        }

        val p1Out = pen1.isOutOfBounds
        val p2Out = pen2.isOutOfBounds
        val flickingSlot = match.currentTurn

        return when {
            // Both pens left the desk simultaneously -> Draw, 0 points, replay same round
            p1Out && p2Out -> {
                val result = RoundResult(
                    roundNumber = match.currentRound,
                    outcome = RoundOutcomeType.DRAW,
                    winnerName = null,
                    reason = RoundEndReason.BOTH_FELL_DRAW,
                    pointsAwarded = 0,
                    isFinalRound = match.isFinalRound
                )
                match.copy(
                    phase = MatchPhase.ROUND_OVER,
                    lastRoundResult = result,
                    roundHistory = match.roundHistory + result
                )
            }

            // Pen 2 left the desk -> Player 1 wins the round
            p2Out -> {
                val reason = if (flickingSlot == PlayerSlot.PLAYER_1) {
                    RoundEndReason.OPPONENT_KNOCKED_OFF
                } else {
                    RoundEndReason.SELF_FALL
                }
                awardRoundWin(match, winner = PlayerSlot.PLAYER_1, reason = reason)
            }

            // Pen 1 left the desk -> Player 2 wins the round
            p1Out -> {
                val reason = if (flickingSlot == PlayerSlot.PLAYER_2) {
                    RoundEndReason.OPPONENT_KNOCKED_OFF
                } else {
                    RoundEndReason.SELF_FALL
                }
                awardRoundWin(match, winner = PlayerSlot.PLAYER_2, reason = reason)
            }

            // Both pens remain safely on the desk -> continue play with unlimited turns!
            else -> {
                match.copy(
                    currentTurn = match.currentTurn.opponent(),
                    turnsTakenInRound = match.turnsTakenInRound + 1,
                    phase = MatchPhase.READY_FOR_FLICK,
                    turnChangeVersion = match.turnChangeVersion + 1
                )
            }
        }
    }

    /**
     * Prepares the next round (or replays the current round after a draw) with fresh pen positions.
     * Unlocks and announces the Final Round (Round 4, +25 points) after completing Round 3.
     */
    fun advanceToNextRound(currentState: GameState): GameState {
        val match = currentState.match
        if (match.phase != MatchPhase.ROUND_OVER) return currentState

        val wasDraw = match.lastRoundResult?.outcome == RoundOutcomeType.DRAW
        val nextRoundNumber = if (wasDraw) match.currentRound else match.currentRound + 1
        // Alternate opening player each round for fairness
        val openingTurn = if (nextRoundNumber % 2 == 1) PlayerSlot.PLAYER_1 else PlayerSlot.PLAYER_2
        val announceFinalRound = !wasDraw && nextRoundNumber == FINAL_ROUND_NUMBER

        return currentState.copy(
            match = match.copy(
                currentRound = nextRoundNumber,
                turnsTakenInRound = 0,
                currentTurn = openingTurn,
                phase = MatchPhase.READY_FOR_FLICK,
                lastRoundResult = null,
                showFinalRoundAnnouncement = announceFinalRound,
                turnChangeVersion = match.turnChangeVersion + 1
            ),
            pen1 = createSpawnPen1(),
            pen2 = createSpawnPen2(),
            aim = AimState(),
            impact = null,
            screenShakeIntensity = 0f,
            slowMotionTimer = 0f,
            abilities = AbilityManager.onRoundRestarted(currentState.abilities)
        )
    }

    private fun awardRoundWin(
        match: MatchState,
        winner: PlayerSlot,
        reason: RoundEndReason
    ): MatchState {
        // Strictly award points at most once per completed round number
        if (match.currentRound in match.scoredRoundNumbers) {
            return match
        }

        val isFinalRound = match.currentRound >= FINAL_ROUND_NUMBER
        val pointsAwarded = pointsForRound(match.currentRound)

        val updatedP1 = if (winner == PlayerSlot.PLAYER_1) {
            match.player1.copy(
                roundsWon = match.player1.roundsWon + 1,
                score = match.player1.score + pointsAwarded
            )
        } else {
            match.player1
        }
        val updatedP2 = if (winner == PlayerSlot.PLAYER_2) {
            match.player2.copy(
                roundsWon = match.player2.roundsWon + 1,
                score = match.player2.score + pointsAwarded
            )
        } else {
            match.player2
        }

        val winnerName = if (winner == PlayerSlot.PLAYER_1) updatedP1.name else updatedP2.name
        val outcome = if (winner == PlayerSlot.PLAYER_1) {
            RoundOutcomeType.PLAYER_1_WIN
        } else {
            RoundOutcomeType.PLAYER_2_WIN
        }

        val result = RoundResult(
            roundNumber = match.currentRound,
            outcome = outcome,
            winnerName = winnerName,
            reason = reason,
            pointsAwarded = pointsAwarded,
            isFinalRound = isFinalRound
        )

        val updatedScoredRounds = match.scoredRoundNumbers + match.currentRound

        // After 3 regular rounds (+10 each) and the Final Round (+25), total score is always
        // strictly non-tied (sum = 55: 55-0, 45-10, 35-20, or 30-25).
        val matchCompleted = isFinalRound
        val finalWinner = if (matchCompleted) {
            if (updatedP1.score >= updatedP2.score) PlayerSlot.PLAYER_1 else PlayerSlot.PLAYER_2
        } else {
            null
        }

        return match.copy(
            player1 = updatedP1,
            player2 = updatedP2,
            phase = if (matchCompleted) MatchPhase.MATCH_OVER else MatchPhase.ROUND_OVER,
            lastRoundResult = result,
            roundHistory = match.roundHistory + result,
            scoredRoundNumbers = updatedScoredRounds,
            showFinalRoundAnnouncement = false,
            matchWinner = finalWinner
        )
    }
}
