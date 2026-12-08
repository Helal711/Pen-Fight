package com.example.practice

import androidx.lifecycle.ViewModel
import com.example.game.AimState
import com.example.game.DeskBounds
import com.example.game.FlickController
import com.example.game.GamePhysics
import com.example.game.ImpactFeedback
import com.example.game.PenState
import com.example.game.PlayerSlot
import com.example.game.RoundController
import com.example.game.ability.ShotKnockbackModifier
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class PracticeFeedbackStage {
    READY_TO_DRAG,
    AIMING_PULL_MORE,
    AIMING_READY,
    LAUNCHED_MOVING,
    HIT_TARGET,
    TARGET_KNOCKED_OFF,
    SELF_FELL,
    SHOT_SETTLED
}

sealed interface PracticeAudioEvent {
    data object Flicked : PracticeAudioEvent
    data class Collided(val isStrong: Boolean = false) : PracticeAudioEvent
    data object DeskBoundary : PracticeAudioEvent
    data object FellOff : PracticeAudioEvent
}

/**
 * Isolated Practice Mode state built on the exact same FlickController & GamePhysics engine.
 * Guarantees zero coin rewards, zero match-stat mutations, zero leaderboard impact,
 * and zero special ability consumption.
 */
data class PracticeState(
    val playerPen: PenState = RoundController.createSpawnPen1(),
    val targetPen: PenState = createPracticeTargetPen(),
    val aim: AimState = AimState(),
    val impact: ImpactFeedback? = null,
    val screenShakeIntensity: Float = 0f,
    val slowMotionTimer: Float = 0f,
    val flickAttempts: Int = 0,
    val targetKnockouts: Int = 0,
    val feedbackStage: PracticeFeedbackStage = PracticeFeedbackStage.READY_TO_DRAG,
    val coinsAwarded: Int = 0,
    val specialAbilityConsumed: Boolean = false
) {
    val isSimulating: Boolean
        get() = playerPen.isMoving || targetPen.isMoving

    val needsAnimationLoop: Boolean
        get() = isSimulating || impact != null || screenShakeIntensity > 0.01f

    companion object {
        fun createPracticeTargetPen(): PenState = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.CENTER_X,
            y = 660f,
            angleDeg = 172f
        )
    }
}

class PracticeViewModel : ViewModel() {

    private val _state = MutableStateFlow(PracticeState())
    val state: StateFlow<PracticeState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<PracticeAudioEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<PracticeAudioEvent> = _events.asSharedFlow()

    private var hitTargetThisShot = false

    fun onTouchStart(logicalX: Float, logicalY: Float): Boolean {
        val current = _state.value
        if (current.isSimulating || current.playerPen.isOutOfBounds) return false
        if (!FlickController.isTouchOnPen(current.playerPen, logicalX, logicalY)) {
            return false
        }
        val initialAim = FlickController.computeAimState(current.playerPen, logicalX, logicalY)
        _state.update {
            it.copy(
                aim = initialAim,
                feedbackStage = if (initialAim.isLaunchable) {
                    PracticeFeedbackStage.AIMING_READY
                } else {
                    PracticeFeedbackStage.AIMING_PULL_MORE
                }
            )
        }
        return true
    }

    fun onTouchDrag(logicalX: Float, logicalY: Float) {
        val current = _state.value
        if (!current.aim.isAiming || current.isSimulating) return
        val updatedAim = FlickController.computeAimState(current.playerPen, logicalX, logicalY)
        _state.update {
            it.copy(
                aim = updatedAim,
                feedbackStage = if (updatedAim.isLaunchable) {
                    PracticeFeedbackStage.AIMING_READY
                } else {
                    PracticeFeedbackStage.AIMING_PULL_MORE
                }
            )
        }
    }

    fun onTouchRelease() {
        val current = _state.value
        if (!current.aim.isAiming) return

        val launched = FlickController.applyLaunch(current.playerPen, current.aim)
        if (launched == null) {
            _state.update {
                it.copy(
                    aim = AimState(),
                    feedbackStage = PracticeFeedbackStage.READY_TO_DRAG
                )
            }
            return
        }

        hitTargetThisShot = false
        _state.update {
            it.copy(
                playerPen = launched,
                aim = AimState(),
                flickAttempts = it.flickAttempts + 1,
                feedbackStage = PracticeFeedbackStage.LAUNCHED_MOVING,
                coinsAwarded = 0,
                specialAbilityConsumed = false
            )
        }
        _events.tryEmit(PracticeAudioEvent.Flicked)
    }

    fun onTouchCancel() {
        _state.update { current ->
            if (!current.aim.isAiming) current
            else current.copy(aim = AimState(), feedbackStage = PracticeFeedbackStage.READY_TO_DRAG)
        }
    }

    fun onFrameTick(dtSeconds: Float) {
        val current = _state.value
        if (!current.needsAnimationLoop) return

        val step = GamePhysics.step(
            pen1 = current.playerPen,
            pen2 = current.targetPen,
            currentImpact = current.impact,
            currentShake = current.screenShakeIntensity,
            currentSlowMoTimer = current.slowMotionTimer,
            rawDtSeconds = dtSeconds,
            knockbackModifier = ShotKnockbackModifier.NONE
        )

        if (step.hadCollision) {
            hitTargetThisShot = true
            _events.tryEmit(PracticeAudioEvent.Collided(isStrong = step.isStrongCollision))
        }
        if (step.hitDeskBoundary) {
            _events.tryEmit(PracticeAudioEvent.DeskBoundary)
        }
        if (step.pen1FellNow || step.pen2FellNow) {
            _events.tryEmit(PracticeAudioEvent.FellOff)
        }

        val wasMoving = current.isSimulating
        val settledNow = wasMoving && step.allSettled
        var nextKnockouts = current.targetKnockouts

        val nextStage = when {
            step.pen2FellNow -> {
                nextKnockouts += 1
                PracticeFeedbackStage.TARGET_KNOCKED_OFF
            }
            step.pen1FellNow -> PracticeFeedbackStage.SELF_FELL
            step.hadCollision -> PracticeFeedbackStage.HIT_TARGET
            settledNow -> when {
                step.pen2.isOutOfBounds -> PracticeFeedbackStage.TARGET_KNOCKED_OFF
                step.pen1.isOutOfBounds -> PracticeFeedbackStage.SELF_FELL
                hitTargetThisShot -> PracticeFeedbackStage.HIT_TARGET
                else -> PracticeFeedbackStage.SHOT_SETTLED
            }
            else -> current.feedbackStage
        }

        // Auto-respawn pens neatly once a fall completes so player can keep practicing effortlessly
        val resetPlayer = if (settledNow && step.pen1.isOutOfBounds) {
            RoundController.createSpawnPen1()
        } else {
            step.pen1
        }
        val resetTarget = if (settledNow && step.pen2.isOutOfBounds) {
            PracticeState.createPracticeTargetPen()
        } else {
            step.pen2
        }

        _state.value = current.copy(
            playerPen = resetPlayer,
            targetPen = resetTarget,
            impact = step.impact,
            screenShakeIntensity = step.screenShakeIntensity,
            slowMotionTimer = step.slowMotionTimer,
            targetKnockouts = nextKnockouts,
            feedbackStage = nextStage,
            coinsAwarded = 0,
            specialAbilityConsumed = false
        )
    }

    fun restartPractice() {
        hitTargetThisShot = false
        _state.value = PracticeState()
    }
}
