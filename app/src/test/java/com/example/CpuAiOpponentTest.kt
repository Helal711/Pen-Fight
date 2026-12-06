package com.example

import com.example.game.CpuTurnController
import com.example.game.CpuTurnStage
import com.example.game.DeskBounds
import com.example.game.FlickController
import com.example.game.GamePhysics
import com.example.game.GameState
import com.example.game.MatchPhase
import com.example.game.PenFightGameViewModel
import com.example.game.PlayerSlot
import com.example.game.RoundController
import com.example.game.SmartCpuTurnController
import com.example.game.ai.CpuDecisionEngine
import com.example.game.ai.CpuShotDecision
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class CpuAiOpponentTest {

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

    private fun cpuTurnState(difficulty: CpuDifficulty): GameState {
        val base = RoundController.createInitialGameState(vsCpuConfig(difficulty))
        return base.copy(
            match = base.match.copy(
                currentTurn = PlayerSlot.PLAYER_2,
                turnChangeVersion = 2
            )
        )
    }

    private fun performGentlePlayer1FlickAndSettle(vm: PenFightGameViewModel) {
        val p1 = vm.gameState.value.pen1
        assertTrue(vm.onTouchStart(p1.x, p1.y))
        vm.onTouchDrag(p1.x - 55f, p1.y)
        vm.onTouchRelease()
        assertEquals(MatchPhase.SIMULATING, vm.gameState.value.match.phase)

        repeat(240) {
            if (vm.gameState.value.match.phase == MatchPhase.SIMULATING) {
                vm.onFrameTick(0.016f)
            }
        }
    }

    @Test
    fun `1 easy difficulty generates valid moderate shot with beginner-friendly variance`() {
        val engine = CpuDecisionEngine(random = Random(101))
        val state = cpuTurnState(CpuDifficulty.EASY)

        val decision = engine.decideShot(state, CpuDifficulty.EASY)
        assertTrue(decision.finalAim.isAiming)
        assertTrue(decision.finalAim.isLaunchable)
        assertTrue(decision.chosenPowerNormalized in 0.05f..1.0f)

        val launched = FlickController.applyLaunch(state.pen2, decision.finalAim)
        assertNotNull(launched)
        assertTrue(launched!!.isMoving)
    }

    @Test
    fun `2 medium difficulty adjusts power with distance and aims more accurately than easy`() {
        val nearState = cpuTurnState(CpuDifficulty.MEDIUM).let { s ->
            s.copy(pen1 = s.pen1.copy(x = DeskBounds.CENTER_X, y = s.pen2.y + 210f))
        }
        val farState = cpuTurnState(CpuDifficulty.MEDIUM).let { s ->
            s.copy(pen1 = s.pen1.copy(x = DeskBounds.CENTER_X, y = s.pen2.y + 820f))
        }

        val nearDecision = CpuDecisionEngine(random = Random(7)).decideShot(nearState, CpuDifficulty.MEDIUM)
        val farDecision = CpuDecisionEngine(random = Random(7)).decideShot(farState, CpuDifficulty.MEDIUM)

        assertTrue(
            "Medium CPU should scale launch power upward for farther opponent",
            farDecision.chosenPowerNormalized > nearDecision.chosenPowerNormalized
        )

        // Compare average angular error vs direct line over 30 deterministic samples
        val baseState = cpuTurnState(CpuDifficulty.MEDIUM)
        val directAngle = atan2(
            baseState.pen1.y - baseState.pen2.y,
            baseState.pen1.x - baseState.pen2.x
        ) * (180f / PI.toFloat())

        val easyEngine = CpuDecisionEngine(random = Random(2026))
        val mediumEngine = CpuDecisionEngine(random = Random(2026))
        var easyErrorSum = 0f
        var mediumErrorSum = 0f

        repeat(30) {
            easyErrorSum += angularDiffDeg(easyEngine.decideShot(baseState, CpuDifficulty.EASY).chosenAngleDeg, directAngle)
            mediumErrorSum += angularDiffDeg(mediumEngine.decideShot(baseState, CpuDifficulty.MEDIUM).chosenAngleDeg, directAngle)
        }

        assertTrue(
            "Medium CPU should have tighter average aim error than Easy CPU",
            mediumErrorSum < easyErrorSum
        )
    }

    @Test
    fun `3 hard difficulty evaluates candidates accurately and targets edge knockout opportunity`() {
        // Place Player 1 near the bottom edge so a downward strike can knock Player 1 off the desk
        val base = cpuTurnState(CpuDifficulty.HARD)
        val edgeState = base.copy(
            pen1 = base.pen1.copy(x = DeskBounds.CENTER_X + 20f, y = DeskBounds.BOTTOM - 70f),
            pen2 = base.pen2.copy(x = DeskBounds.CENTER_X, y = DeskBounds.CENTER_Y + 120f)
        )

        val directAngle = atan2(
            edgeState.pen1.y - edgeState.pen2.y,
            edgeState.pen1.x - edgeState.pen2.x
        ) * (180f / PI.toFloat())

        val decision = CpuDecisionEngine(random = Random(42)).decideShot(edgeState, CpuDifficulty.HARD)
        val angleDelta = angularDiffDeg(decision.chosenAngleDeg, directAngle)

        assertTrue("Hard CPU should aim closely toward edge-knockout target (delta=$angleDelta)", angleDelta <= 12f)
        assertTrue("Hard CPU should commit sufficient power for knockout", decision.chosenPowerNormalized >= 0.45f)
        assertTrue("Launch vector must push generally downward toward Player 1", decision.finalAim.launchDirY > 0.7f)
    }

    @Test
    fun `4 cpu never exceeds human launch power or drag limits across all difficulties`() {
        for (difficulty in CpuDifficulty.entries) {
            val engine = CpuDecisionEngine(random = Random(difficulty.ordinal + 99))
            val state = cpuTurnState(difficulty)
            repeat(25) {
                val decision = engine.decideShot(state, difficulty)
                val aim = decision.finalAim
                val dragDist = hypot(aim.dragX - state.pen2.x, aim.dragY - state.pen2.y)
                assertTrue(dragDist <= FlickController.MAX_DRAG_DISTANCE + 0.5f)
                assertTrue(aim.powerNormalized in 0f..1f)

                val launched = FlickController.applyLaunch(state.pen2, aim)!!
                val speed = hypot(launched.vx, launched.vy)
                assertTrue("Speed $speed must stay <= MAX_LAUNCH_SPEED", speed <= FlickController.MAX_LAUNCH_SPEED + 0.5f)
                assertTrue("Speed $speed must stay <= MAX_LINEAR_SPEED", speed <= GamePhysics.MAX_LINEAR_SPEED + 0.5f)
            }
        }
    }

    @Test
    fun `5 cpu produces finite normalized launch direction vector`() {
        val state = cpuTurnState(CpuDifficulty.MEDIUM)
        val decision = CpuDecisionEngine(random = Random(55)).decideShot(state, CpuDifficulty.MEDIUM)
        val aim = decision.finalAim

        assertTrue(aim.launchDirX.isFinite() && aim.launchDirY.isFinite())
        val unitLen = hypot(aim.launchDirX, aim.launchDirY)
        assertEquals(1f, unitLen, 0.01f)
        assertTrue("CPU pen at top should launch downward toward Player 1 at bottom", aim.launchDirY > 0.3f)
    }

    @Test
    fun `6 cpu turn executes automatically in vs cpu mode and blocks human touch`() = runTest {
        val controller = SmartCpuTurnController(random = Random(123))
        val vm = PenFightGameViewModel(
            cpuTurnController = controller,
            cpuScopeOverride = this
        )
        vm.initializeMatch(vsCpuConfig(CpuDifficulty.MEDIUM))

        // Human Player 1 takes a turn and settles -> switches to CPU Player 2
        performGentlePlayer1FlickAndSettle(vm)
        runCurrent()

        assertEquals(PlayerSlot.PLAYER_2, vm.gameState.value.match.currentTurn)
        assertTrue(vm.gameState.value.match.isCpuTurn)
        assertEquals(CpuTurnStage.THINKING, vm.gameState.value.cpuTurnStage)

        // Human touch must be rejected while it is CPU's turn
        val p2 = vm.gameState.value.pen2
        assertFalse("Human must not be able to grab CPU pen", vm.onTouchStart(p2.x, p2.y))
        val p1 = vm.gameState.value.pen1
        assertFalse("Human must not be able to grab own pen on CPU turn", vm.onTouchStart(p1.x, p1.y))

        // Advance past thinking delay into aiming stage
        advanceTimeBy(850L)
        runCurrent()
        assertEquals(CpuTurnStage.AIMING, vm.gameState.value.cpuTurnStage)
        assertTrue(vm.gameState.value.aim.isAiming)

        // Advance through aiming animation to automated launch
        advanceUntilIdle()
        assertEquals(MatchPhase.SIMULATING, vm.gameState.value.match.phase)
        assertEquals(CpuTurnStage.IDLE, vm.gameState.value.cpuTurnStage)
        assertTrue("CPU pen must be moving after automated launch", vm.gameState.value.pen2.isMoving)
    }

    @Test
    fun `7 cpu never executes duplicate shots during a single turn`() = runTest {
        var planCallCount = 0
        val baseController = SmartCpuTurnController(random = Random(77))
        val countingController = object : CpuTurnController {
            override fun planCpuTurn(state: GameState, difficulty: CpuDifficulty): CpuShotDecision {
                planCallCount++
                return baseController.planCpuTurn(state, difficulty)
            }
        }

        val vm = PenFightGameViewModel(
            cpuTurnController = countingController,
            cpuScopeOverride = this
        )
        vm.initializeMatch(vsCpuConfig(CpuDifficulty.HARD))
        performGentlePlayer1FlickAndSettle(vm)
        runCurrent()

        // Calling resumeGame redundantly while CPU is already thinking must not schedule a duplicate shot
        vm.resumeGame()
        advanceUntilIdle()

        assertEquals("CPU should plan and execute exactly once per turn", 1, planCallCount)
        assertEquals(MatchPhase.SIMULATING, vm.gameState.value.match.phase)
    }

    @Test
    fun `8 pausing cancels pending cpu shot and resuming completes it cleanly`() = runTest {
        val controller = SmartCpuTurnController(random = Random(303))
        val vm = PenFightGameViewModel(
            cpuTurnController = controller,
            cpuScopeOverride = this
        )
        vm.initializeMatch(vsCpuConfig(CpuDifficulty.MEDIUM))
        performGentlePlayer1FlickAndSettle(vm)
        runCurrent()
        assertEquals(CpuTurnStage.THINKING, vm.gameState.value.cpuTurnStage)

        // Pause midway through thinking
        advanceTimeBy(300L)
        vm.pauseGame()
        assertTrue(vm.gameState.value.isPaused)
        assertEquals(CpuTurnStage.IDLE, vm.gameState.value.cpuTurnStage)

        // Advance long past normal thinking + aiming time while paused -> CPU must NOT fire
        advanceTimeBy(5000L)
        runCurrent()
        assertEquals(MatchPhase.READY_FOR_FLICK, vm.gameState.value.match.phase)
        assertFalse(vm.gameState.value.pen2.isMoving)

        // Resuming cleanly re-triggers and finishes the CPU turn
        vm.resumeGame()
        advanceUntilIdle()
        assertEquals(MatchPhase.SIMULATING, vm.gameState.value.match.phase)
        assertTrue(vm.gameState.value.pen2.isMoving)
    }

    @Test
    fun `9 restarting cancels pending cpu shot and resets cleanly to player 1`() = runTest {
        val controller = SmartCpuTurnController(random = Random(404))
        val vm = PenFightGameViewModel(
            cpuTurnController = controller,
            cpuScopeOverride = this
        )
        vm.initializeMatch(vsCpuConfig(CpuDifficulty.EASY))
        performGentlePlayer1FlickAndSettle(vm)
        runCurrent()
        assertEquals(CpuTurnStage.THINKING, vm.gameState.value.cpuTurnStage)

        // Restart mid-thinking
        vm.restartMatch()
        advanceTimeBy(5000L)
        runCurrent()

        val state = vm.gameState.value
        assertEquals(PlayerSlot.PLAYER_1, state.match.currentTurn)
        assertEquals(MatchPhase.READY_FOR_FLICK, state.match.phase)
        assertEquals(CpuTurnStage.IDLE, state.cpuTurnStage)
        assertFalse(state.pen1.isMoving)
        assertFalse(state.pen2.isMoving)
    }

    @Test
    fun `10 no cpu automation runs in 2 player mode`() = runTest {
        var cpuInvoked = false
        val spyController = object : CpuTurnController {
            override fun planCpuTurn(state: GameState, difficulty: CpuDifficulty): CpuShotDecision {
                cpuInvoked = true
                return SmartCpuTurnController(random = Random(1)).planCpuTurn(state, difficulty)
            }
        }

        val vm = PenFightGameViewModel(
            cpuTurnController = spyController,
            cpuScopeOverride = this
        )
        vm.initializeMatch(twoPlayerConfig())

        // Player 1 flicks and settles -> switches to human Player 2
        performGentlePlayer1FlickAndSettle(vm)
        advanceTimeBy(5000L)
        runCurrent()

        val state = vm.gameState.value
        assertFalse("CPU controller must never run in 2 Player mode", cpuInvoked)
        assertEquals(PlayerSlot.PLAYER_2, state.match.currentTurn)
        assertFalse(state.match.isCpuTurn)
        assertEquals(MatchPhase.READY_FOR_FLICK, state.match.phase)

        // Human Player 2 can still grab and aim their own pen normally
        assertTrue(vm.onTouchStart(state.pen2.x, state.pen2.y))
        assertEquals(MatchPhase.AIMING, vm.gameState.value.match.phase)
    }

    private fun angularDiffDeg(a: Float, b: Float): Float {
        var diff = (a - b) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return abs(diff)
    }
}
