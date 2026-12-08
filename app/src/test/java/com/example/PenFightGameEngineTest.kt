package com.example

import com.example.game.DeskBounds
import com.example.game.FlickController
import com.example.game.GamePhysics
import com.example.game.MatchPhase
import com.example.game.PauseConfirmation
import com.example.game.PenFightGameViewModel
import com.example.game.PenState
import com.example.game.PlayerSlot
import com.example.game.RoundController
import com.example.game.RoundOutcomeType
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class PenFightGameEngineTest {

    private fun twoPlayerConfig() = MatchConfig(
        mode = GameMode.TWO_PLAYER,
        player1Name = "Rafi",
        player2Name = "Tanvir",
        cpuDifficulty = null
    )

    @Test
    fun `invalid touch outside active pen is rejected and valid touch begins aiming`() {
        val vm = PenFightGameViewModel()
        vm.initializeMatch(twoPlayerConfig())

        val initial = vm.gameState.value
        assertEquals(PlayerSlot.PLAYER_1, initial.match.currentTurn)

        // Touching Player 2's pen on Player 1's turn must be rejected
        assertFalse(vm.onTouchStart(initial.pen2.x, initial.pen2.y))
        assertEquals(MatchPhase.READY_FOR_FLICK, vm.gameState.value.match.phase)

        // Touching empty corner of desk must be rejected
        assertFalse(vm.onTouchStart(DeskBounds.LEFT + 10f, DeskBounds.TOP + 10f))
        assertEquals(MatchPhase.READY_FOR_FLICK, vm.gameState.value.match.phase)

        // Touching Player 1's pen succeeds
        assertTrue(vm.onTouchStart(initial.pen1.x, initial.pen1.y))
        assertEquals(MatchPhase.AIMING, vm.gameState.value.match.phase)
    }

    @Test
    fun `drag clamps max distance, cancels tiny drags, and launches opposite to drag`() {
        val vm = PenFightGameViewModel()
        vm.initializeMatch(twoPlayerConfig())
        val p1 = vm.gameState.value.pen1

        // Tiny accidental drag below MIN_DRAG_DISTANCE must cancel without launching
        assertTrue(vm.onTouchStart(p1.x, p1.y))
        vm.onTouchDrag(p1.x, p1.y + 10f)
        assertFalse(vm.gameState.value.aim.isLaunchable)
        vm.onTouchRelease()
        assertEquals(MatchPhase.READY_FOR_FLICK, vm.gameState.value.match.phase)
        assertFalse(vm.gameState.value.pen1.isMoving)

        // Large downward drag clamps to MAX_DRAG_DISTANCE and launches upward (negative Y)
        assertTrue(vm.onTouchStart(p1.x, p1.y))
        vm.onTouchDrag(p1.x, p1.y + 600f)
        val aim = vm.gameState.value.aim
        assertTrue(aim.isLaunchable)
        assertEquals(1f, aim.powerNormalized, 0.001f)
        assertEquals(0f, aim.launchDirX, 0.001f)
        assertEquals(-1f, aim.launchDirY, 0.001f)
        assertEquals(FlickController.MAX_DRAG_DISTANCE, hypot(aim.dragX - p1.x, aim.dragY - p1.y), 0.5f)

        vm.onTouchRelease()
        val launchedState = vm.gameState.value
        assertEquals(MatchPhase.SIMULATING, launchedState.match.phase)
        assertTrue(launchedState.pen1.isMoving)
        assertTrue(launchedState.pen1.vy < -FlickController.MIN_LAUNCH_SPEED)
        assertTrue(hypot(launchedState.pen1.vx, launchedState.pen1.vy) <= GamePhysics.MAX_LINEAR_SPEED)

        // Touch input must be blocked while pens are moving
        assertFalse(vm.onTouchStart(launchedState.pen1.x, launchedState.pen1.y))
    }

    @Test
    fun `pen to pen collision imparts knockback, spin, and impact feedback`() {
        val pen1 = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = DeskBounds.CENTER_Y + 42f,
            vx = 0f,
            vy = -900f,
            angleDeg = 0f,
            isMoving = true
        )
        val pen2 = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.CENTER_X + 60f, // Off-center hit creates rotational torque
            y = DeskBounds.CENTER_Y,
            vx = 0f,
            vy = 0f,
            angleDeg = 0f,
            isMoving = false
        )

        val result = GamePhysics.step(
            pen1 = pen1,
            pen2 = pen2,
            currentImpact = null,
            currentShake = 0f,
            currentSlowMoTimer = 0f,
            rawDtSeconds = 0.016f
        )

        assertTrue("Pen 2 should receive upward knockback velocity", result.pen2.vy < -150f)
        assertTrue("Off-center collision should impart angular velocity", result.pen2.angularVelocity != 0f)
        assertNotNull("Collision should emit impact feedback", result.impact)
        assertTrue("Collision should trigger camera shake", result.screenShakeIntensity > 0f)
    }

    @Test
    fun `pen leaving desk marks out of bounds and triggers slow motion`() {
        val pen1 = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = DeskBounds.CENTER_Y,
            isMoving = false
        )
        val pen2NearTopEdge = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.CENTER_X,
            y = DeskBounds.TOP + 2f,
            vy = -600f,
            isMoving = true
        )

        val step = GamePhysics.step(
            pen1 = pen1,
            pen2 = pen2NearTopEdge,
            currentImpact = null,
            currentShake = 0f,
            currentSlowMoTimer = 0f,
            rawDtSeconds = 0.016f
        )

        assertTrue(step.pen2.isOutOfBounds)
        assertTrue("Slow motion should trigger on desk edge fall", step.slowMotionTimer > 0f)
    }

    @Test
    fun `gentle flick settles on desk and alternates turn to Player 2`() {
        val vm = PenFightGameViewModel()
        vm.initializeMatch(twoPlayerConfig())
        val p1 = vm.gameState.value.pen1

        // Gentle horizontal flick that stays well inside the desk
        assertTrue(vm.onTouchStart(p1.x, p1.y))
        vm.onTouchDrag(p1.x - 55f, p1.y)
        vm.onTouchRelease()
        assertEquals(MatchPhase.SIMULATING, vm.gameState.value.match.phase)

        repeat(240) {
            if (vm.gameState.value.match.phase == MatchPhase.SIMULATING) {
                vm.onFrameTick(0.016f)
            }
        }

        val afterTurn = vm.gameState.value
        assertEquals(MatchPhase.READY_FOR_FLICK, afterTurn.match.phase)
        assertEquals(PlayerSlot.PLAYER_2, afterTurn.match.currentTurn)
        assertFalse(afterTurn.pen1.isMoving)
        assertFalse(afterTurn.pen2.isMoving)
    }

    @Test
    fun `match awards +10 per regular round, unlocks Final Round for +25, and handles draw replay`() {
        var state = RoundController.createInitialGameState(twoPlayerConfig())

        // Round 1: Both pens fall off -> Draw (0 pts), round number stays 1
        val drawMatch = RoundController.evaluateAfterSettled(
            match = state.match,
            pen1 = state.pen1.copy(isOutOfBounds = true, fallProgress = 1f),
            pen2 = state.pen2.copy(isOutOfBounds = true, fallProgress = 1f)
        )
        assertEquals(MatchPhase.ROUND_OVER, drawMatch.phase)
        assertEquals(RoundOutcomeType.DRAW, drawMatch.lastRoundResult?.outcome)
        assertEquals(0, drawMatch.player1.roundsWon)
        assertEquals(0, drawMatch.player2.roundsWon)
        assertEquals(0, drawMatch.player1.score)
        assertEquals(0, drawMatch.player2.score)

        state = RoundController.advanceToNextRound(state.copy(match = drawMatch))
        assertEquals(1, state.match.currentRound)
        assertEquals(MatchPhase.READY_FOR_FLICK, state.match.phase)

        // Round 1 replay: Pen 2 falls off -> Player 1 gets +10 pts
        val r1Win = RoundController.evaluateAfterSettled(
            match = state.match,
            pen1 = state.pen1,
            pen2 = state.pen2.copy(isOutOfBounds = true, fallProgress = 1f)
        )
        assertEquals(MatchPhase.ROUND_OVER, r1Win.phase)
        assertEquals(1, r1Win.player1.roundsWon)
        assertEquals(10, r1Win.player1.score)
        assertEquals("Rafi", r1Win.lastRoundResult?.winnerName)

        state = RoundController.advanceToNextRound(state.copy(match = r1Win))
        assertEquals(2, state.match.currentRound)

        // Round 2: Pen 2 falls off -> Player 1 reaches 20 pts
        val r2Win = RoundController.evaluateAfterSettled(
            match = state.match,
            pen1 = state.pen1,
            pen2 = state.pen2.copy(isOutOfBounds = true, fallProgress = 1f)
        )
        assertEquals(MatchPhase.ROUND_OVER, r2Win.phase)
        assertEquals(20, r2Win.player1.score)

        state = RoundController.advanceToNextRound(state.copy(match = r2Win))
        assertEquals(3, state.match.currentRound)

        // Round 3: Pen 1 falls off -> Player 2 gets +10 pts; Final Round unlocks on advance!
        val r3Win = RoundController.evaluateAfterSettled(
            match = state.match,
            pen1 = state.pen1.copy(isOutOfBounds = true, fallProgress = 1f),
            pen2 = state.pen2
        )
        assertEquals(MatchPhase.ROUND_OVER, r3Win.phase)
        assertEquals(20, r3Win.player1.score)
        assertEquals(10, r3Win.player2.score)

        state = RoundController.advanceToNextRound(state.copy(match = r3Win))
        assertEquals(4, state.match.currentRound)
        assertTrue(state.match.isFinalRound)
        assertTrue(state.match.showFinalRoundAnnouncement)

        // Final Round (Round 4): Pen 2 falls off -> Player 1 gets +25 pts (45-10) and wins match!
        val matchWin = RoundController.evaluateAfterSettled(
            match = state.match.copy(showFinalRoundAnnouncement = false),
            pen1 = state.pen1,
            pen2 = state.pen2.copy(isOutOfBounds = true, fallProgress = 1f)
        )
        assertEquals(MatchPhase.MATCH_OVER, matchWin.phase)
        assertEquals(PlayerSlot.PLAYER_1, matchWin.matchWinner)
        assertEquals(45, matchWin.player1.score)
        assertEquals(10, matchWin.player2.score)
        assertEquals(3, matchWin.player1.roundsWon)
    }

    @Test
    fun `pause blocks input and restart resets match state cleanly`() {
        val vm = PenFightGameViewModel()
        vm.initializeMatch(twoPlayerConfig())
        val p1 = vm.gameState.value.pen1

        vm.pauseGame()
        assertTrue(vm.gameState.value.isPaused)
        assertFalse("Input must be blocked while paused", vm.onTouchStart(p1.x, p1.y))

        vm.requestRestartConfirmation()
        assertEquals(PauseConfirmation.RESTART_MATCH, vm.gameState.value.pauseConfirmation)

        vm.cancelPauseConfirmation()
        assertEquals(PauseConfirmation.NONE, vm.gameState.value.pauseConfirmation)

        vm.restartMatch()
        val restarted = vm.gameState.value
        assertFalse(restarted.isPaused)
        assertEquals(1, restarted.match.currentRound)
        assertEquals(0, restarted.match.player1.roundsWon)
        assertEquals(0, restarted.match.player2.roundsWon)
        assertEquals(MatchPhase.READY_FOR_FLICK, restarted.match.phase)
    }
}
