package com.example.game.ai

import com.example.game.DeskBounds
import com.example.game.GameState
import com.example.game.PenState
import com.example.game.PlayerSlot
import com.example.game.RoundController
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Spatial & tactical desk snapshot computed for CPU shot evaluation.
 */
data class CpuTargetContext(
    val cpuPen: PenState,
    val opponentPen: PenState,
    val distanceToOpponent: Float,
    val baseAngleToOpponentDeg: Float,
    val cpuNearestEdgeMargin: Float,
    val opponentNearestEdgeMargin: Float,
    val opponentEdgePushDirX: Float,
    val opponentEdgePushDirY: Float,
    val cpuRoundsWon: Int,
    val opponentRoundsWon: Int,
    val remainingTurnsInRound: Int,
    val targetPoints: List<TargetPoint>
)

data class TargetPoint(
    val x: Float,
    val y: Float,
    val tacticalBias: Float
)

/**
 * Analyzes pen positions, distance, desk margins, round score, and remaining turn budget
 * to nominate meaningful target points on the opponent pen and desk.
 */
object CpuTargetSelector {

    fun analyze(state: GameState): CpuTargetContext {
        val cpuSlot = state.match.currentTurn
        val cpuPen = if (cpuSlot == PlayerSlot.PLAYER_1) state.pen1 else state.pen2
        val opponentPen = if (cpuSlot == PlayerSlot.PLAYER_1) state.pen2 else state.pen1

        val cpuPlayer = if (cpuSlot == PlayerSlot.PLAYER_1) state.match.player1 else state.match.player2
        val opponentPlayer = if (cpuSlot == PlayerSlot.PLAYER_1) state.match.player2 else state.match.player1

        val dx = opponentPen.x - cpuPen.x
        val dy = opponentPen.y - cpuPen.y
        val distance = hypot(dx, dy).coerceAtLeast(1f)
        val baseAngleDeg = atan2(dy, dx) * (180f / PI.toFloat())

        val cpuEdgeMargin = nearestEdgeMargin(cpuPen.x, cpuPen.y)
        val oppEdgeInfo = nearestEdgeVector(opponentPen.x, opponentPen.y)
        val remainingTurns = (RoundController.MAX_TURNS_PER_ROUND - state.match.turnsTakenInRound)
            .coerceAtLeast(1)

        val oppRad = opponentPen.angleDeg * (PI.toFloat() / 180f)
        val oppHalfLen = opponentPen.length * 0.5f
        val axisX = cos(oppRad)
        val axisY = sin(oppRad)

        // Nominate center + off-center body impact points on the opponent pen
        val targets = mutableListOf(
            TargetPoint(opponentPen.x, opponentPen.y, tacticalBias = 1.0f),
            TargetPoint(
                opponentPen.x + axisX * oppHalfLen * 0.55f,
                opponentPen.y + axisY * oppHalfLen * 0.55f,
                tacticalBias = 0.92f
            ),
            TargetPoint(
                opponentPen.x - axisX * oppHalfLen * 0.55f,
                opponentPen.y - axisY * oppHalfLen * 0.55f,
                tacticalBias = 0.92f
            )
        )

        // When opponent is close to a desk edge, also target an impact point offset opposite the edge
        // so the collision impulse drives the opponent pen straight off the desk.
        if (oppEdgeInfo.margin < 240f) {
            val offsetX = opponentPen.x - oppEdgeInfo.dirX * (opponentPen.radius * 0.8f)
            val offsetY = opponentPen.y - oppEdgeInfo.dirY * (opponentPen.radius * 0.8f)
            targets.add(TargetPoint(offsetX, offsetY, tacticalBias = 1.25f))
        }

        return CpuTargetContext(
            cpuPen = cpuPen,
            opponentPen = opponentPen,
            distanceToOpponent = distance,
            baseAngleToOpponentDeg = baseAngleDeg,
            cpuNearestEdgeMargin = cpuEdgeMargin,
            opponentNearestEdgeMargin = oppEdgeInfo.margin,
            opponentEdgePushDirX = oppEdgeInfo.dirX,
            opponentEdgePushDirY = oppEdgeInfo.dirY,
            cpuRoundsWon = cpuPlayer.roundsWon,
            opponentRoundsWon = opponentPlayer.roundsWon,
            remainingTurnsInRound = remainingTurns,
            targetPoints = targets
        )
    }

    fun nearestEdgeMargin(x: Float, y: Float): Float {
        val left = x - DeskBounds.LEFT
        val right = DeskBounds.RIGHT - x
        val top = y - DeskBounds.TOP
        val bottom = DeskBounds.BOTTOM - y
        return minOf(left, right, top, bottom)
    }

    private data class EdgeInfo(
        val margin: Float,
        val dirX: Float,
        val dirY: Float
    )

    private fun nearestEdgeVector(x: Float, y: Float): EdgeInfo {
        val left = x - DeskBounds.LEFT
        val right = DeskBounds.RIGHT - x
        val top = y - DeskBounds.TOP
        val bottom = DeskBounds.BOTTOM - y

        return when (minOf(left, right, top, bottom)) {
            left -> EdgeInfo(left, -1f, 0f)
            right -> EdgeInfo(right, 1f, 0f)
            top -> EdgeInfo(top, 0f, -1f)
            else -> EdgeInfo(bottom, 0f, 1f)
        }
    }
}
