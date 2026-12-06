package com.example.game

import com.example.game.ability.AbilityManager
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import java.util.UUID
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Manages initial pen placement, turn alternation, Best-of-3 round scoring, draw replay,
 * and match victory transitions.
 */
object RoundController {
    const val ROUNDS_TO_WIN_MATCH = 2
    const val MAX_TURNS_PER_ROUND = 12
    const val CENTER_TIE_TOLERANCE = 6f

    private const val PEN1_SPAWN_X = DeskBounds.CENTER_X
    private const val PEN1_SPAWN_Y = 1320f
    private const val PEN2_SPAWN_X = DeskBounds.CENTER_X
    private const val PEN2_SPAWN_Y = 600f

    fun createInitialGameState(
        config: MatchConfig,
        matchId: String = UUID.randomUUID().toString()
    ): GameState {
        val isCpuOpponent = config.mode == GameMode.VS_CPU
        val match = MatchState(
            matchId = matchId,
            mode = config.mode,
            cpuDifficulty = config.cpuDifficulty,
            player1 = PlayerState(
                slot = PlayerSlot.PLAYER_1,
                name = config.player1Name,
                isCpu = false,
                roundsWon = 0
            ),
            player2 = PlayerState(
                slot = PlayerSlot.PLAYER_2,
                name = config.player2Name,
                isCpu = isCpuOpponent,
                roundsWon = 0
            ),
            currentTurn = PlayerSlot.PLAYER_1,
            currentRound = 1,
            turnsTakenInRound = 0,
            totalFlicks = 0,
            phase = MatchPhase.READY_FOR_FLICK,
            lastRoundResult = null,
            roundHistory = emptyList(),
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
     */
    fun evaluateAfterSettled(
        match: MatchState,
        pen1: PenState,
        pen2: PenState
    ): MatchState {
        val p1Out = pen1.isOutOfBounds
        val p2Out = pen2.isOutOfBounds
        val flickingSlot = match.currentTurn

        return when {
            // Both pens left the desk -> Draw, replay same round
            p1Out && p2Out -> {
                val result = RoundResult(
                    roundNumber = match.currentRound,
                    outcome = RoundOutcomeType.DRAW,
                    winnerName = null,
                    reason = RoundEndReason.BOTH_FELL_DRAW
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

            // Both pens remain on desk
            else -> {
                val nextTurnCount = match.turnsTakenInRound + 1
                if (nextTurnCount >= MAX_TURNS_PER_ROUND) {
                    resolveBothOnDeskByCenterDistance(match, pen1, pen2)
                } else {
                    match.copy(
                        currentTurn = match.currentTurn.opponent(),
                        turnsTakenInRound = nextTurnCount,
                        phase = MatchPhase.READY_FOR_FLICK,
                        turnChangeVersion = match.turnChangeVersion + 1
                    )
                }
            }
        }
    }

    /**
     * Prepares the next round (or replays the current round after a draw) with fresh pen positions.
     */
    fun advanceToNextRound(currentState: GameState): GameState {
        val match = currentState.match
        if (match.phase != MatchPhase.ROUND_OVER) return currentState

        val wasDraw = match.lastRoundResult?.outcome == RoundOutcomeType.DRAW
        val nextRoundNumber = if (wasDraw) match.currentRound else match.currentRound + 1
        // Alternate opening player each round for fairness
        val openingTurn = if (nextRoundNumber % 2 == 1) PlayerSlot.PLAYER_1 else PlayerSlot.PLAYER_2

        return currentState.copy(
            match = match.copy(
                currentRound = nextRoundNumber,
                turnsTakenInRound = 0,
                currentTurn = openingTurn,
                phase = MatchPhase.READY_FOR_FLICK,
                lastRoundResult = null,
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

    private fun resolveBothOnDeskByCenterDistance(
        match: MatchState,
        pen1: PenState,
        pen2: PenState
    ): MatchState {
        val d1 = hypot(pen1.x - DeskBounds.CENTER_X, pen1.y - DeskBounds.CENTER_Y)
        val d2 = hypot(pen2.x - DeskBounds.CENTER_X, pen2.y - DeskBounds.CENTER_Y)

        return when {
            abs(d1 - d2) <= CENTER_TIE_TOLERANCE -> {
                val drawResult = RoundResult(
                    roundNumber = match.currentRound,
                    outcome = RoundOutcomeType.DRAW,
                    winnerName = null,
                    reason = RoundEndReason.TURN_LIMIT_CLOSER_TO_CENTER
                )
                match.copy(
                    phase = MatchPhase.ROUND_OVER,
                    lastRoundResult = drawResult,
                    roundHistory = match.roundHistory + drawResult
                )
            }
            d1 < d2 -> awardRoundWin(match, PlayerSlot.PLAYER_1, RoundEndReason.TURN_LIMIT_CLOSER_TO_CENTER)
            else -> awardRoundWin(match, PlayerSlot.PLAYER_2, RoundEndReason.TURN_LIMIT_CLOSER_TO_CENTER)
        }
    }

    private fun awardRoundWin(
        match: MatchState,
        winner: PlayerSlot,
        reason: RoundEndReason
    ): MatchState {
        val updatedP1 = if (winner == PlayerSlot.PLAYER_1) {
            match.player1.copy(roundsWon = match.player1.roundsWon + 1)
        } else {
            match.player1
        }
        val updatedP2 = if (winner == PlayerSlot.PLAYER_2) {
            match.player2.copy(roundsWon = match.player2.roundsWon + 1)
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
            reason = reason
        )

        val winnerReachedTarget = (winner == PlayerSlot.PLAYER_1 && updatedP1.roundsWon >= ROUNDS_TO_WIN_MATCH) ||
            (winner == PlayerSlot.PLAYER_2 && updatedP2.roundsWon >= ROUNDS_TO_WIN_MATCH)

        return match.copy(
            player1 = updatedP1,
            player2 = updatedP2,
            phase = if (winnerReachedTarget) MatchPhase.MATCH_OVER else MatchPhase.ROUND_OVER,
            lastRoundResult = result,
            roundHistory = match.roundHistory + result,
            matchWinner = if (winnerReachedTarget) winner else null
        )
    }
}
