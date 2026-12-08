package com.example.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.ability.AbilityManager
import com.example.game.ai.CpuShotPlanner
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface GameFeedbackEvent {
    data object AbilityActivated : GameFeedbackEvent
    data class PenFlicked(val isGoldenSmash: Boolean) : GameFeedbackEvent
    data class PenCollision(
        val isGoldenSmash: Boolean,
        val isStrongImpact: Boolean = false
    ) : GameFeedbackEvent
    data object DeskBoundaryHit : GameFeedbackEvent
    data object PenFellOffDesk : GameFeedbackEvent
    data class RoundCompleted(val isDraw: Boolean, val pointsAwarded: Int = 0) : GameFeedbackEvent
    data object FinalRoundUnlocked : GameFeedbackEvent
    data object MatchCompleted : GameFeedbackEvent
}

/**
 * Dedicated gameplay ViewModel orchestrating immutable GameState, touch-based flick controls,
 * automated CPU turns in VS CPU mode, frame-driven 2D physics updates, Best-of-3 rounds,
 * and pause/restart confirmations with safe coroutine cancellation.
 */
class PenFightGameViewModel(
    private val cpuTurnController: CpuTurnController = SmartCpuTurnController(),
    private val cpuScopeOverride: CoroutineScope? = null
) : ViewModel() {

    private var activeConfig: MatchConfig = defaultFallbackConfig()

    private val _gameState = MutableStateFlow(RoundController.createInitialGameState(activeConfig))
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    private val _feedbackEvents = MutableSharedFlow<GameFeedbackEvent>(extraBufferCapacity = 16)
    val feedbackEvents: SharedFlow<GameFeedbackEvent> = _feedbackEvents.asSharedFlow()

    private var cpuTurnJob: Job? = null
    private var cpuShotExecutedTurnVersion: Int = -1
    private var lastInitializedSessionNonce: Int? = null

    private val cpuScope: CoroutineScope
        get() = cpuScopeOverride ?: viewModelScope

    /**
     * Initializes the match once per distinct [sessionNonce] so Activity recreation
     * (e.g. configuration or orientation changes) preserves an in-progress match instead
     * of resetting scores and round progress back to Round 1.
     */
    fun initializeMatchForSession(config: MatchConfig?, sessionNonce: Int) {
        if (lastInitializedSessionNonce == sessionNonce) {
            return
        }
        lastInitializedSessionNonce = sessionNonce
        initializeMatch(config)
    }

    /**
     * Initializes or re-initializes the match whenever a new MatchConfig is selected from the menu.
     */
    fun initializeMatch(config: MatchConfig?) {
        cancelPendingCpuTurn()
        cpuShotExecutedTurnVersion = -1
        val resolved = config ?: defaultFallbackConfig()
        activeConfig = resolved
        _gameState.value = RoundController.createInitialGameState(resolved)
        scheduleCpuTurnIfNeeded()
    }

    /**
     * Touch down on the desk canvas in logical 1080 x 1920 coordinates.
     * Blocked during CPU turns, active movement, pause, or completed rounds/matches.
     */
    fun onTouchStart(logicalX: Float, logicalY: Float): Boolean {
        val current = _gameState.value
        if (current.isPaused || current.match.showFinalRoundAnnouncement) return false
        if (current.match.phase != MatchPhase.READY_FOR_FLICK) return false
        if (current.match.isCpuTurn || current.isCpuBusy) return false
        if (current.pen1.isMoving || current.pen2.isMoving) return false

        val activePen = current.activePen
        if (!FlickController.isTouchOnPen(activePen, logicalX, logicalY)) {
            return false
        }

        val initialAim = FlickController.computeAimState(activePen, logicalX, logicalY)
        _gameState.update {
            it.copy(
                match = it.match.copy(phase = MatchPhase.AIMING),
                aim = initialAim
            )
        }
        return true
    }

    /**
     * Drag movement while human player is aiming backward.
     */
    fun onTouchDrag(logicalX: Float, logicalY: Float) {
        val current = _gameState.value
        if (current.isPaused || current.match.isCpuTurn || current.isCpuBusy) return
        if (current.match.phase != MatchPhase.AIMING || !current.aim.isAiming) return

        val updatedAim = FlickController.computeAimState(current.activePen, logicalX, logicalY)
        _gameState.update { it.copy(aim = updatedAim) }
    }

    /**
     * Activates the active human player's eligible special pen ability before launching a flick.
     * Blocked during CPU turns, pause, movement, aiming, completed matches, or duplicate clicks.
     */
    fun activateSpecialAbility(): Boolean {
        val current = _gameState.value
        val activeSlot = current.match.currentTurn
        if (!AbilityManager.canActivate(current, activeSlot, allowCpu = false)) {
            return false
        }
        val updated = AbilityManager.activate(current, activeSlot, allowCpu = false)
        if (updated == current) return false
        _gameState.value = updated
        _feedbackEvents.tryEmit(GameFeedbackEvent.AbilityActivated)
        return true
    }

    /**
     * Finger release: launches active human pen if drag exceeds minimum threshold, otherwise safely cancels aim.
     * Cancelling an aim NEVER consumes an armed special ability.
     */
    fun onTouchRelease() {
        val current = _gameState.value
        if (current.isPaused || current.match.isCpuTurn || current.isCpuBusy) return
        if (current.match.phase != MatchPhase.AIMING) return

        val launchedPen = FlickController.applyLaunch(current.activePen, current.aim)
        if (launchedPen == null) {
            _gameState.update {
                it.copy(
                    match = it.match.copy(phase = MatchPhase.READY_FOR_FLICK),
                    aim = AimState(),
                    abilities = AbilityManager.onAimCancelled(it.abilities, it.match.currentTurn)
                )
            }
            return
        }

        commitLaunch(launchedPen)
    }

    /**
     * Cancels an active human aiming gesture (e.g., pointer cancel or lifecycle interruption).
     * Preserves any armed special ability without consuming it.
     */
    fun onTouchCancel() {
        val current = _gameState.value
        if (!current.match.isCpuTurn && current.match.phase == MatchPhase.AIMING) {
            _gameState.update {
                it.copy(
                    match = it.match.copy(phase = MatchPhase.READY_FOR_FLICK),
                    aim = AimState(),
                    abilities = AbilityManager.onAimCancelled(it.abilities, it.match.currentTurn)
                )
            }
        }
    }

    /**
     * Controlled per-frame physics update invoked from a single lifecycle-aware frame loop.
     */
    fun onFrameTick(dtSeconds: Float) {
        val current = _gameState.value
        if (current.isPaused || !current.needsAnimationLoop) return

        val activeModifier = current.abilities.activeShotModifier()
        val stepResult = GamePhysics.step(
            pen1 = current.pen1,
            pen2 = current.pen2,
            currentImpact = current.impact,
            currentShake = current.screenShakeIntensity,
            currentSlowMoTimer = current.slowMotionTimer,
            rawDtSeconds = dtSeconds,
            knockbackModifier = activeModifier
        )

        if (stepResult.hadCollision) {
            _feedbackEvents.tryEmit(
                GameFeedbackEvent.PenCollision(
                    isGoldenSmash = stepResult.knockbackBoostApplied,
                    isStrongImpact = stepResult.isStrongCollision
                )
            )
        }
        if (stepResult.hitDeskBoundary) {
            _feedbackEvents.tryEmit(GameFeedbackEvent.DeskBoundaryHit)
        }
        if (stepResult.pen1FellNow || stepResult.pen2FellNow) {
            _feedbackEvents.tryEmit(GameFeedbackEvent.PenFellOffDesk)
        }

        var nextAbilities = current.abilities
        if (stepResult.knockbackBoostApplied && activeModifier.attackerSlot != null) {
            nextAbilities = AbilityManager.onBoostedCollisionApplied(nextAbilities, activeModifier.attackerSlot)
        }

        val settledNow = current.match.phase == MatchPhase.SIMULATING && stepResult.allSettled
        val nextMatch = if (settledNow) {
            nextAbilities = AbilityManager.onTurnSettled(nextAbilities)
            RoundController.evaluateAfterSettled(
                match = current.match,
                pen1 = stepResult.pen1,
                pen2 = stepResult.pen2
            )
        } else {
            current.match
        }

        _gameState.value = current.copy(
            match = nextMatch,
            pen1 = stepResult.pen1,
            pen2 = stepResult.pen2,
            impact = stepResult.impact,
            screenShakeIntensity = stepResult.screenShakeIntensity,
            slowMotionTimer = stepResult.slowMotionTimer,
            abilities = nextAbilities
        )

        if (settledNow) {
            when (nextMatch.phase) {
                MatchPhase.ROUND_OVER -> {
                    cancelPendingCpuTurn()
                    val isDraw = nextMatch.lastRoundResult?.outcome == RoundOutcomeType.DRAW
                    val pts = nextMatch.lastRoundResult?.pointsAwarded ?: 0
                    _feedbackEvents.tryEmit(GameFeedbackEvent.RoundCompleted(isDraw = isDraw, pointsAwarded = pts))
                }
                MatchPhase.MATCH_OVER -> {
                    cancelPendingCpuTurn()
                    _feedbackEvents.tryEmit(GameFeedbackEvent.MatchCompleted)
                }
                else -> {
                    scheduleCpuTurnIfNeeded()
                }
            }
        }
    }

    fun advanceRound() {
        cancelPendingCpuTurn()
        var announcedFinalRound = false
        _gameState.update { current ->
            val updated = RoundController.advanceToNextRound(current)
            announcedFinalRound = updated.match.showFinalRoundAnnouncement
            updated
        }
        if (announcedFinalRound) {
            _feedbackEvents.tryEmit(GameFeedbackEvent.FinalRoundUnlocked)
        } else {
            scheduleCpuTurnIfNeeded()
        }
    }

    /**
     * Dismisses the Final Round (+25 pts) announcement banner and resumes play / CPU turn cleanly.
     */
    fun dismissFinalRoundAnnouncement() {
        val current = _gameState.value
        if (!current.match.showFinalRoundAnnouncement) return
        _gameState.update {
            it.copy(match = it.match.copy(showFinalRoundAnnouncement = false))
        }
        scheduleCpuTurnIfNeeded()
    }

    fun restartMatch() {
        cancelPendingCpuTurn()
        cpuShotExecutedTurnVersion = -1
        _gameState.value = RoundController.createInitialGameState(activeConfig)
        scheduleCpuTurnIfNeeded()
    }

    /**
     * Called when navigating away from the Arena screen back to the Main Menu.
     */
    fun onExitArena() {
        cancelPendingCpuTurn()
    }

    // Pause menu & confirmation state transitions

    fun pauseGame() {
        cancelPendingCpuTurn()
        _gameState.update { current ->
            val phaseAfterCancel = if (current.match.phase == MatchPhase.AIMING) {
                MatchPhase.READY_FOR_FLICK
            } else {
                current.match.phase
            }
            current.copy(
                match = current.match.copy(phase = phaseAfterCancel),
                aim = AimState(),
                isPaused = true,
                pauseConfirmation = PauseConfirmation.NONE,
                cpuTurnStage = CpuTurnStage.IDLE
            )
        }
    }

    fun resumeGame() {
        _gameState.update {
            it.copy(
                isPaused = false,
                pauseConfirmation = PauseConfirmation.NONE
            )
        }
        scheduleCpuTurnIfNeeded()
    }

    fun requestRestartConfirmation() {
        _gameState.update { it.copy(pauseConfirmation = PauseConfirmation.RESTART_MATCH) }
    }

    fun requestExitConfirmation() {
        _gameState.update { it.copy(pauseConfirmation = PauseConfirmation.EXIT_TO_MENU) }
    }

    fun cancelPauseConfirmation() {
        _gameState.update { it.copy(pauseConfirmation = PauseConfirmation.NONE) }
    }

    /**
     * Schedules an automated CPU turn strictly in VS_CPU mode when it is Player 2's turn.
     * Prevents duplicate shots in the same turn and cancels cleanly on pause/restart/exit/round end.
     */
    private fun scheduleCpuTurnIfNeeded() {
        val snapshot = _gameState.value
        if (snapshot.isPaused || snapshot.match.showFinalRoundAnnouncement) return
        if (snapshot.match.mode != GameMode.VS_CPU) return
        if (!snapshot.match.isCpuTurn) return
        if (snapshot.match.phase != MatchPhase.READY_FOR_FLICK) return
        if (snapshot.pen1.isMoving || snapshot.pen2.isMoving) return

        val expectedTurnVersion = snapshot.match.turnChangeVersion
        if (cpuShotExecutedTurnVersion == expectedTurnVersion) return
        if (cpuTurnJob?.isActive == true) return

        val difficulty = snapshot.match.cpuDifficulty ?: CpuDifficulty.MEDIUM

        cpuTurnJob = cpuScope.launch {
            try {
                // Step 1: Enter Thinking stage with natural delay
                _gameState.update { current ->
                    if (!canContinueCpuTurn(current, expectedTurnVersion, MatchPhase.READY_FOR_FLICK)) {
                        return@launch
                    }
                    current.copy(cpuTurnStage = CpuTurnStage.THINKING)
                }

                val decision = cpuTurnController.planCpuTurn(
                    state = _gameState.value,
                    difficulty = difficulty
                )

                if (decision.thinkingDelayMs > 0L) {
                    delay(decision.thinkingDelayMs)
                }

                // Step 2: Re-verify state and begin animated aiming preview
                val beforeAimState = _gameState.value
                if (!canContinueCpuTurn(beforeAimState, expectedTurnVersion, MatchPhase.READY_FOR_FLICK)) {
                    return@launch
                }

                // CPU obeys exact same ability rules when using Golden Fountain (1 use per match)
                if (decision.shouldActivateAbility &&
                    AbilityManager.canActivate(beforeAimState, PlayerSlot.PLAYER_2, allowCpu = true)
                ) {
                    _gameState.update { state ->
                        AbilityManager.activate(state, PlayerSlot.PLAYER_2, allowCpu = true)
                    }
                    _feedbackEvents.tryEmit(GameFeedbackEvent.AbilityActivated)
                }

                val cpuPen = _gameState.value.activePen
                val targetAngle = decision.chosenAngleDeg
                val targetPower = decision.chosenPowerNormalized

                _gameState.update {
                    it.copy(
                        match = it.match.copy(phase = MatchPhase.AIMING),
                        cpuTurnStage = CpuTurnStage.AIMING
                    )
                }

                val animSteps = CPU_AIM_ANIMATION_STEPS
                val stepDelayMs = if (decision.aimAnimationDurationMs > 0L) {
                    (decision.aimAnimationDurationMs / animSteps).coerceAtLeast(1L)
                } else {
                    0L
                }

                for (step in 1..animSteps) {
                    val currentDuringAim = _gameState.value
                    if (!canContinueCpuTurn(currentDuringAim, expectedTurnVersion, MatchPhase.AIMING)) {
                        return@launch
                    }
                    val rawProgress = step.toFloat() / animSteps.toFloat()
                    // Smooth cubic ease-out pullback animation
                    val easedProgress = 1f - (1f - rawProgress) * (1f - rawProgress) * (1f - rawProgress)
                    val interpolatedPower = (0.08f + easedProgress * (targetPower - 0.08f))
                        .coerceIn(0.08f, targetPower)

                    val stepAim = if (step == animSteps) {
                        decision.finalAim
                    } else {
                        CpuShotPlanner.buildAimState(
                            cpuPen = cpuPen,
                            launchAngleDeg = targetAngle,
                            powerNormalized = interpolatedPower
                        )
                    }
                    _gameState.update { it.copy(aim = stepAim) }

                    if (stepDelayMs > 0L) {
                        delay(stepDelayMs)
                    }
                }

                // Step 3: Final guard and launch through the exact same FlickController as human players
                val preLaunch = _gameState.value
                if (!canContinueCpuTurn(preLaunch, expectedTurnVersion, MatchPhase.AIMING)) {
                    return@launch
                }
                if (cpuShotExecutedTurnVersion == expectedTurnVersion) {
                    return@launch
                }

                val launchedPen = FlickController.applyLaunch(preLaunch.activePen, decision.finalAim)
                if (launchedPen != null) {
                    cpuShotExecutedTurnVersion = expectedTurnVersion
                    commitLaunch(launchedPen)
                } else {
                    _gameState.update {
                        it.copy(
                            match = it.match.copy(phase = MatchPhase.READY_FOR_FLICK),
                            aim = AimState(),
                            cpuTurnStage = CpuTurnStage.IDLE
                        )
                    }
                }
            } finally {
                if (_gameState.value.cpuTurnStage != CpuTurnStage.IDLE &&
                    _gameState.value.match.phase != MatchPhase.SIMULATING
                ) {
                    _gameState.update { it.copy(cpuTurnStage = CpuTurnStage.IDLE) }
                }
            }
        }
    }

    private fun commitLaunch(launchedPen: PenState) {
        var wasSpecialSmash = false
        _gameState.update { state ->
            val activeSlot = state.match.currentTurn
            wasSpecialSmash = state.abilities.forSlot(activeSlot).isArmed
            val updatedAbilities = AbilityManager.onValidFlickLaunched(state.abilities, activeSlot)
            val nextPen1 = if (activeSlot == PlayerSlot.PLAYER_1) launchedPen else state.pen1
            val nextPen2 = if (activeSlot == PlayerSlot.PLAYER_2) launchedPen else state.pen2
            state.copy(
                match = state.match.copy(
                    phase = MatchPhase.SIMULATING,
                    totalFlicks = state.match.totalFlicks + 1
                ),
                pen1 = nextPen1,
                pen2 = nextPen2,
                aim = AimState(),
                cpuTurnStage = CpuTurnStage.IDLE,
                abilities = updatedAbilities
            )
        }
        _feedbackEvents.tryEmit(GameFeedbackEvent.PenFlicked(isGoldenSmash = wasSpecialSmash))
    }

    private fun canContinueCpuTurn(
        state: GameState,
        expectedTurnVersion: Int,
        expectedPhase: MatchPhase
    ): Boolean {
        return !state.isPaused &&
            state.match.mode == GameMode.VS_CPU &&
            state.match.isCpuTurn &&
            state.match.phase == expectedPhase &&
            state.match.turnChangeVersion == expectedTurnVersion
    }

    private fun cancelPendingCpuTurn() {
        cpuTurnJob?.cancel()
        cpuTurnJob = null
        _gameState.update { current ->
            val resetAim = current.cpuTurnStage != CpuTurnStage.IDLE
            if (!resetAim) {
                current
            } else {
                val restoredPhase = if (current.match.phase == MatchPhase.AIMING) {
                    MatchPhase.READY_FOR_FLICK
                } else {
                    current.match.phase
                }
                current.copy(
                    match = current.match.copy(phase = restoredPhase),
                    aim = AimState(),
                    cpuTurnStage = CpuTurnStage.IDLE
                )
            }
        }
    }

    override fun onCleared() {
        cancelPendingCpuTurn()
        super.onCleared()
    }

    private fun defaultFallbackConfig(): MatchConfig = MatchConfig(
        mode = GameMode.TWO_PLAYER,
        player1Name = "Player 1",
        player2Name = "Player 2",
        cpuDifficulty = null
    )

    companion object {
        private const val CPU_AIM_ANIMATION_STEPS = 12
    }
}
