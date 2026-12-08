package com.example.game

import com.example.game.ability.MatchAbilityState
import com.example.shop.PenCatalog
import com.example.ui.theme.PenFightTokens
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import java.util.UUID

/**
 * Playable wooden desk bounds in the 1080 x 1920 logical reference coordinate system.
 */
object DeskBounds {
    const val CANVAS_WIDTH = PenFightTokens.REFERENCE_CANVAS_WIDTH
    const val CANVAS_HEIGHT = PenFightTokens.REFERENCE_CANVAS_HEIGHT

    const val LEFT = 76f
    const val RIGHT = 1004f
    const val TOP = 320f
    const val BOTTOM = 1600f

    const val WIDTH = RIGHT - LEFT
    const val HEIGHT = BOTTOM - TOP
    const val CENTER_X = (LEFT + RIGHT) / 2f
    const val CENTER_Y = (TOP + BOTTOM) / 2f
    const val HAZARD_STRIP_WIDTH = 44f

    fun isInsideDesk(x: Float, y: Float): Boolean {
        return x in LEFT..RIGHT && y in TOP..BOTTOM
    }
}

/**
 * Maps between Compose Canvas pixels and the 1080 x 1920 logical reference coordinate space
 * with uniform scaling so physics circles, pen proportions, and touch drags remain distortion-free.
 */
data class ArenaViewportMapper(
    val canvasWidthPx: Float,
    val canvasHeightPx: Float
) {
    val scale: Float = minOf(
        (canvasWidthPx / DeskBounds.CANVAS_WIDTH).coerceAtLeast(0.001f),
        (canvasHeightPx / DeskBounds.CANVAS_HEIGHT).coerceAtLeast(0.001f)
    )
    val offsetX: Float = (canvasWidthPx - DeskBounds.CANVAS_WIDTH * scale) / 2f
    val offsetY: Float = (canvasHeightPx - DeskBounds.CANVAS_HEIGHT * scale) / 2f

    fun toScreenX(logicalX: Float): Float = offsetX + logicalX * scale
    fun toScreenY(logicalY: Float): Float = offsetY + logicalY * scale
    fun toScreenLength(logicalLength: Float): Float = logicalLength * scale

    fun toLogicalX(screenX: Float): Float = (screenX - offsetX) / scale
    fun toLogicalY(screenY: Float): Float = (screenY - offsetY) / scale
}

enum class PlayerSlot {
    PLAYER_1,
    PLAYER_2;

    fun opponent(): PlayerSlot = if (this == PLAYER_1) PLAYER_2 else PLAYER_1
}

/**
 * Physical and visual state of a single pen on the school desk.
 */
data class PenState(
    val owner: PlayerSlot,
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val angleDeg: Float = 0f,
    val angularVelocity: Float = 0f,
    val length: Float = DEFAULT_PEN_LENGTH,
    val radius: Float = DEFAULT_PEN_RADIUS,
    val isMoving: Boolean = false,
    val isOutOfBounds: Boolean = false,
    val fallProgress: Float = 0f
) {
    val isActiveOnDesk: Boolean
        get() = !isOutOfBounds

    val hasFinishedFalling: Boolean
        get() = !isOutOfBounds || fallProgress >= 1f

    companion object {
        const val DEFAULT_PEN_LENGTH = 240f
        const val DEFAULT_PEN_RADIUS = 22f
    }
}

data class PlayerState(
    val slot: PlayerSlot,
    val name: String,
    val isCpu: Boolean = false,
    val roundsWon: Int = 0,
    val score: Int = 0
)

enum class MatchPhase {
    READY_FOR_FLICK,
    AIMING,
    SIMULATING,
    ROUND_OVER,
    MATCH_OVER
}

/**
 * Live slingshot aiming feedback state while the active player drags backward.
 */
data class AimState(
    val isAiming: Boolean = false,
    val anchorX: Float = 0f,
    val anchorY: Float = 0f,
    val dragX: Float = 0f,
    val dragY: Float = 0f,
    val launchDirX: Float = 0f,
    val launchDirY: Float = 0f,
    val powerNormalized: Float = 0f,
    val isLaunchable: Boolean = false
)

/**
 * Short-lived collision spark burst rendered at the contact point.
 */
data class ImpactFeedback(
    val x: Float,
    val y: Float,
    val intensity: Float,
    val ageSeconds: Float = 0f,
    val isSpecialSmash: Boolean = false
) {
    val progress: Float
        get() = (ageSeconds / IMPACT_DURATION_SECONDS).coerceIn(0f, 1f)

    val isExpired: Boolean
        get() = ageSeconds >= IMPACT_DURATION_SECONDS

    companion object {
        const val IMPACT_DURATION_SECONDS = 0.28f
    }
}

enum class RoundOutcomeType {
    PLAYER_1_WIN,
    PLAYER_2_WIN,
    DRAW
}

enum class RoundEndReason {
    OPPONENT_KNOCKED_OFF,
    SELF_FALL,
    BOTH_FELL_DRAW
}

data class RoundResult(
    val roundNumber: Int,
    val outcome: RoundOutcomeType,
    val winnerName: String?,
    val reason: RoundEndReason,
    val pointsAwarded: Int = 0,
    val isFinalRound: Boolean = false
)

enum class PauseConfirmation {
    NONE,
    RESTART_MATCH,
    EXIT_TO_MENU
}

data class MatchState(
    val matchId: String = UUID.randomUUID().toString(),
    val mode: GameMode = GameMode.TWO_PLAYER,
    val cpuDifficulty: CpuDifficulty? = null,
    val levelNumber: Int = 1,
    val player1: PlayerState = PlayerState(PlayerSlot.PLAYER_1, "Player 1"),
    val player2: PlayerState = PlayerState(PlayerSlot.PLAYER_2, "Player 2"),
    val currentTurn: PlayerSlot = PlayerSlot.PLAYER_1,
    val currentRound: Int = 1,
    val turnsTakenInRound: Int = 0,
    val totalFlicks: Int = 0,
    val phase: MatchPhase = MatchPhase.READY_FOR_FLICK,
    val lastRoundResult: RoundResult? = null,
    val roundHistory: List<RoundResult> = emptyList(),
    val scoredRoundNumbers: Set<Int> = emptySet(),
    val showFinalRoundAnnouncement: Boolean = false,
    val matchWinner: PlayerSlot? = null,
    val turnChangeVersion: Int = 0,
    val player1PenId: String = PenCatalog.CLASSIC_BALL_PEN_ID,
    val player2PenId: String? = null
) {
    val activePlayer: PlayerState
        get() = if (currentTurn == PlayerSlot.PLAYER_1) player1 else player2

    val isCpuTurn: Boolean
        get() = activePlayer.isCpu

    val isMatchActive: Boolean
        get() = phase != MatchPhase.MATCH_OVER

    val isFinalRound: Boolean
        get() = currentRound >= RoundController.FINAL_ROUND_NUMBER

    val regularRoundsCompleted: Int
        get() = scoredRoundNumbers.count { it <= RoundController.REGULAR_ROUNDS_COUNT }
}

enum class CpuTurnStage {
    IDLE,
    THINKING,
    AIMING
}

/**
 * Complete immutable snapshot of the playable Pen Fight Arena.
 */
data class GameState(
    val match: MatchState,
    val pen1: PenState,
    val pen2: PenState,
    val aim: AimState = AimState(),
    val impact: ImpactFeedback? = null,
    val screenShakeIntensity: Float = 0f,
    val slowMotionTimer: Float = 0f,
    val isPaused: Boolean = false,
    val pauseConfirmation: PauseConfirmation = PauseConfirmation.NONE,
    val cpuTurnStage: CpuTurnStage = CpuTurnStage.IDLE,
    val abilities: MatchAbilityState = MatchAbilityState()
) {
    val activePen: PenState
        get() = if (match.currentTurn == PlayerSlot.PLAYER_1) pen1 else pen2

    val isSlowMotionActive: Boolean
        get() = slowMotionTimer > 0f

    val isCpuBusy: Boolean
        get() = cpuTurnStage != CpuTurnStage.IDLE

    val needsAnimationLoop: Boolean
        get() = !isPaused && (
            match.phase == MatchPhase.SIMULATING ||
                impact != null ||
                screenShakeIntensity > 0.01f
            )
}
