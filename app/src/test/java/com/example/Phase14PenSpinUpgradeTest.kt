package com.example

import com.example.game.DeskBounds
import com.example.game.FlickController
import com.example.game.GamePhysics
import com.example.game.PenState
import com.example.game.PlayerSlot
import com.example.game.ability.ShotKnockbackModifier
import com.example.game.ai.CpuShotPlanner
import com.example.ui.components.PenRenderGeometry
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Automated verification suite for the upgraded Pen Spin physics and center-pivot rendering geometry:
 * 1. Increased launch angular velocity across weak, medium, strong, straight, and angled flicks
 * 2. Multiple full 360-degree rotations during typical flicks across the desk
 * 3. Smooth monotonic angular deceleration without abrupt jumps or premature freezes
 * 4. Frame-rate independence across 30fps, 60fps, and 120fps
 * 5. Exact center-pivot bitmap bounds preserving aspect ratio with zero sub-pixel drift
 * 6. Rotation stopping threshold behavior
 * 7. Consistent spin pipeline across Player 1, Player 2, and CPU shots
 * 8. Preserved Golden Smash 2x linear knockback without spin multiplication & unchanged collision geometry
 */
class Phase14PenSpinUpgradeTest {

    private fun shortestAngleDeltaDeg(prevDeg: Float, nextDeg: Float): Float {
        var delta = (nextDeg - prevDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return delta
    }

    private data class SpinSimulationSummary(
        val initialAngularVelocity: Float,
        val totalUnwrappedRotationDeg: Float,
        val maxSingleFrameDeltaDeg: Float,
        val hadUnexpectedSpinIncrease: Boolean,
        val stillSpinningWhileGliding: Boolean,
        val settledCleanly: Boolean,
        val finalAngularVelocity: Float,
        val framesToSettle: Int
    )

    private fun simulateFreeFlick(
        startPen: PenState,
        dragX: Float,
        dragY: Float,
        dtSeconds: Float = 1f / 60f,
        maxSeconds: Float = 4.0f
    ): SpinSimulationSummary {
        val aim = FlickController.computeAimState(startPen, dragX, dragY)
        val launched = FlickController.applyLaunch(startPen, aim)!!
        return simulateLaunchedPen(launched, dtSeconds, maxSeconds)
    }

    private fun simulateLaunchedPen(
        launched: PenState,
        dtSeconds: Float = 1f / 60f,
        maxSeconds: Float = 4.0f
    ): SpinSimulationSummary {
        val outOfWayOpponent = PenState(
            owner = launched.owner.opponent(),
            x = DeskBounds.LEFT + 110f,
            y = DeskBounds.TOP + 110f,
            angleDeg = 0f
        )
        var active = launched
        var other = outOfWayOpponent
        val initialAngVel = launched.angularVelocity
        var prevAngle = launched.angleDeg
        var prevAbsVel = abs(launched.angularVelocity)
        var totalRotation = 0f
        var maxFrameDelta = 0f
        var hadUnexpectedIncrease = false
        var spinningWhileGliding = true
        val maxFrames = (maxSeconds / dtSeconds).toInt()
        var frames = 0

        for (i in 0 until maxFrames) {
            val step = if (launched.owner == PlayerSlot.PLAYER_1) {
                GamePhysics.step(active, other, null, 0f, 0f, dtSeconds)
            } else {
                GamePhysics.step(other, active, null, 0f, 0f, dtSeconds)
            }
            val nextActive = if (launched.owner == PlayerSlot.PLAYER_1) step.pen1 else step.pen2
            val nextOther = if (launched.owner == PlayerSlot.PLAYER_1) step.pen2 else step.pen1
            frames++

            val frameDelta = abs(shortestAngleDeltaDeg(prevAngle, nextActive.angleDeg))
            totalRotation += frameDelta
            if (frameDelta > maxFrameDelta) maxFrameDelta = frameDelta

            val curAbsVel = abs(nextActive.angularVelocity)
            if (curAbsVel > prevAbsVel + 0.05f) {
                hadUnexpectedIncrease = true
            }

            // While linear speed is still noticeably gliding (>= 80), pen must still be rotating
            val linSpeed = hypot(nextActive.vx, nextActive.vy)
            if (linSpeed >= 80f && curAbsVel < GamePhysics.STOP_ANGULAR_THRESHOLD) {
                spinningWhileGliding = false
            }

            prevAngle = nextActive.angleDeg
            prevAbsVel = curAbsVel
            active = nextActive
            other = nextOther

            if (!active.isMoving) break
        }

        return SpinSimulationSummary(
            initialAngularVelocity = initialAngVel,
            totalUnwrappedRotationDeg = totalRotation,
            maxSingleFrameDeltaDeg = maxFrameDelta,
            hadUnexpectedSpinIncrease = hadUnexpectedIncrease,
            stillSpinningWhileGliding = spinningWhileGliding,
            settledCleanly = !active.isMoving && active.angularVelocity == 0f,
            finalAngularVelocity = active.angularVelocity,
            framesToSettle = frames
        )
    }

    @Test
    fun test01_increasedLaunchAngularVelocityScalesSmoothlyAcrossFlickStrengthsAndAngles() {
        val pen = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = 1360f,
            angleDeg = 0f
        )

        val lightStraight = FlickController.applyLaunch(
            pen,
            FlickController.computeAimState(pen, pen.x - 50f, pen.y)
        )!!
        val mediumStraight = FlickController.applyLaunch(
            pen,
            FlickController.computeAimState(pen, pen.x - 145f, pen.y)
        )!!
        val strongStraight = FlickController.applyLaunch(
            pen,
            FlickController.computeAimState(pen, pen.x - 245f, pen.y)
        )!!
        val strongAngled = FlickController.applyLaunch(
            pen,
            FlickController.computeAimState(pen, pen.x - 30f, pen.y + 245f)
        )!!

        assertTrue("Light flick spin >= 400 deg/s", abs(lightStraight.angularVelocity) >= FlickController.MIN_LAUNCH_SPIN_DEG)
        assertTrue("Medium flick spin >= 550 deg/s", abs(mediumStraight.angularVelocity) >= 550f)
        assertTrue("Strong straight spin > medium spin", abs(strongStraight.angularVelocity) > abs(mediumStraight.angularVelocity))
        assertTrue("Strong angled spin >= strong straight spin", abs(strongAngled.angularVelocity) >= abs(strongStraight.angularVelocity))
        assertTrue("Spin bounded by MAX_LAUNCH_SPIN_DEG", abs(strongAngled.angularVelocity) <= FlickController.MAX_LAUNCH_SPIN_DEG)
        assertTrue("Spin bounded by GamePhysics.MAX_ANGULAR_SPEED_DEG", abs(strongAngled.angularVelocity) <= GamePhysics.MAX_ANGULAR_SPEED_DEG)
    }

    @Test
    fun test02_typicalFlickProducesMultipleFullRotationsAcrossDesk() {
        val pen = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = 1480f,
            angleDeg = 0f
        )

        // Typical energetic upward flick (angled perpendicular to horizontal pen)
        val typicalUpward = simulateFreeFlick(pen, pen.x - 25f, pen.y + 195f)
        assertTrue(
            "Typical flick must produce multiple full rotations (>= 720 deg / 2.0 rev, actual=${typicalUpward.totalUnwrappedRotationDeg} deg)",
            typicalUpward.totalUnwrappedRotationDeg >= 720f
        )
        assertTrue("Pen must settle cleanly to zero velocity", typicalUpward.settledCleanly)

        // Typical medium straight flick along pen axis also rotates > 1.5 full turns
        val penVertical = pen.copy(x = DeskBounds.CENTER_X, y = 1480f, angleDeg = -90f)
        val typicalStraight = simulateFreeFlick(penVertical, penVertical.x, penVertical.y + 180f)
        assertTrue(
            "Straight flick must also produce strong visible rotation (>= 580 deg, actual=${typicalStraight.totalUnwrappedRotationDeg} deg)",
            typicalStraight.totalUnwrappedRotationDeg >= 580f
        )
        assertTrue(typicalStraight.settledCleanly)
    }

    @Test
    fun test03_angularDecelerationIsSmoothMonotonicWithoutJumpsOrPrematureFreeze() {
        val pen = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = 1450f,
            angleDeg = -15f
        )
        val summary = simulateFreeFlick(pen, pen.x - 40f, pen.y + 210f, dtSeconds = 1f / 60f)

        assertFalse("Angular velocity must monotonically decelerate without spikes", summary.hadUnexpectedSpinIncrease)
        assertTrue("Pen must continue rotating while linearly moving across desk", summary.stillSpinningWhileGliding)
        assertTrue(
            "Single-frame rotation at 60fps must stay smooth without sudden jumps (max=${summary.maxSingleFrameDeltaDeg})",
            summary.maxSingleFrameDeltaDeg <= 18f
        )
        assertTrue("Pen settles naturally within 2.5 seconds", summary.framesToSettle <= 150)
        assertEquals(0f, summary.finalAngularVelocity, 0.0001f)
    }

    @Test
    fun test04_spinRotationIsFrameRateIndependentAcross30_60_120Fps() {
        val pen = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = 1480f,
            angleDeg = 0f
        )

        val sim30 = simulateFreeFlick(pen, pen.x - 30f, pen.y + 190f, dtSeconds = 1f / 30f)
        val sim60 = simulateFreeFlick(pen, pen.x - 30f, pen.y + 190f, dtSeconds = 1f / 60f)
        val sim120 = simulateFreeFlick(pen, pen.x - 30f, pen.y + 190f, dtSeconds = 1f / 120f)

        val diff30vs60 = abs(sim30.totalUnwrappedRotationDeg - sim60.totalUnwrappedRotationDeg) / sim60.totalUnwrappedRotationDeg
        val diff120vs60 = abs(sim120.totalUnwrappedRotationDeg - sim60.totalUnwrappedRotationDeg) / sim60.totalUnwrappedRotationDeg

        assertTrue("30fps vs 60fps total rotation must match within 2% (actual=${diff30vs60 * 100f}%)", diff30vs60 < 0.02f)
        assertTrue("120fps vs 60fps total rotation must match within 2% (actual=${diff120vs60 * 100f}%)", diff120vs60 < 0.02f)
    }

    @Test
    fun test05_penBitmapBoundsRotateAroundExactGeometricCenterWithoutDistortion() {
        val testCases = listOf(
            Triple(240f, 1024, 192),
            Triple(187.3f, 800, 160),
            Triple(311.7f, 1200, 210),
            Triple(150f, 512, 128)
        )

        for ((lengthPx, bmpW, bmpH) in testCases) {
            val bounds = PenRenderGeometry.computeCenteredBitmapBounds(
                lengthPx = lengthPx,
                bitmapWidthPx = bmpW,
                bitmapHeightPx = bmpH
            )
            // Exact geometric center at (0, 0) -> zero pivot offset wobble
            assertEquals("Horizontal pivot must be centered exactly at 0", 0, bounds.dstOffset.x * 2 + bounds.dstSize.width)
            assertEquals("Vertical pivot must be centered exactly at 0", 0, bounds.dstOffset.y * 2 + bounds.dstSize.height)
            assertEquals("Width must be even for exact pixel centering", 0, bounds.dstSize.width % 2)
            assertEquals("Height must be even for exact pixel centering", 0, bounds.dstSize.height % 2)

            // Preserve original bitmap aspect ratio without stretching
            val expectedAspect = bmpH.toFloat() / bmpW.toFloat()
            val actualAspect = bounds.dstSize.height.toFloat() / bounds.dstSize.width.toFloat()
            assertEquals(
                "Original bitmap aspect ratio must be preserved",
                expectedAspect,
                actualAspect,
                0.025f
            )
        }
    }

    @Test
    fun test06_rotationStoppingThresholdKeepsPenActiveUntilThresholdThenStopsCleanly() {
        assertTrue(GamePhysics.STOP_ANGULAR_THRESHOLD in 8f..12f)
        assertTrue(GamePhysics.ANGULAR_DRAG in 0.8f..1.2f)

        val stillSpinning = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = DeskBounds.CENTER_Y,
            vx = 0f,
            vy = 0f,
            angularVelocity = GamePhysics.STOP_ANGULAR_THRESHOLD + 25f,
            isMoving = true
        )
        val idleOpponent = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.LEFT + 140f,
            y = DeskBounds.TOP + 140f
        )

        val midStep = GamePhysics.step(stillSpinning, idleOpponent, null, 0f, 0f, 1f / 60f)
        assertTrue("Pen spinning above STOP_ANGULAR_THRESHOLD must remain moving", midStep.pen1.isMoving)
        assertTrue("Spin should decay smoothly rather than freeze instantly", abs(midStep.pen1.angularVelocity) > 0f)

        val belowThreshold = stillSpinning.copy(angularVelocity = GamePhysics.STOP_ANGULAR_THRESHOLD * 0.5f)
        val stopStep = GamePhysics.step(belowThreshold, idleOpponent, null, 0f, 0f, 1f / 60f)
        assertFalse("Pen below both linear and angular thresholds must stop cleanly", stopStep.pen1.isMoving)
        assertEquals(0f, stopStep.pen1.angularVelocity, 0.0001f)
    }

    @Test
    fun test07_player1Player2AndCpuShareIdenticalMultiRotationSpinPipeline() {
        val p1 = PenState(owner = PlayerSlot.PLAYER_1, x = DeskBounds.CENTER_X, y = 1440f, angleDeg = 0f)
        val p2 = PenState(owner = PlayerSlot.PLAYER_2, x = DeskBounds.CENTER_X, y = 480f, angleDeg = 180f)

        // Human Player 1 flick upward
        val p1Aim = FlickController.computeAimState(p1, p1.x - 20f, p1.y + 200f)
        val p1Launched = FlickController.applyLaunch(p1, p1Aim)
        assertNotNull(p1Launched)

        // Human Player 2 flick downward with symmetric drag
        val p2Aim = FlickController.computeAimState(p2, p2.x + 20f, p2.y - 200f)
        val p2Launched = FlickController.applyLaunch(p2, p2Aim)
        assertNotNull(p2Launched)

        // CPU shot via CpuShotPlanner.buildAimState (exact same FlickController pipeline)
        val cpuAim = CpuShotPlanner.buildAimState(p2, launchAngleDeg = 85f, powerNormalized = 0.80f)
        val cpuLaunched = FlickController.applyLaunch(p2, cpuAim)
        assertNotNull(cpuLaunched)

        val simP1 = simulateLaunchedPen(p1Launched!!)
        val simP2 = simulateLaunchedPen(p2Launched!!)
        val simCpu = simulateLaunchedPen(cpuLaunched!!)

        assertTrue("P1 flick produces multiple rotations (${simP1.totalUnwrappedRotationDeg})", simP1.totalUnwrappedRotationDeg >= 720f)
        assertTrue("P2 flick produces multiple rotations (${simP2.totalUnwrappedRotationDeg})", simP2.totalUnwrappedRotationDeg >= 720f)
        assertTrue("CPU flick produces multiple rotations (${simCpu.totalUnwrappedRotationDeg})", simCpu.totalUnwrappedRotationDeg >= 720f)
        assertTrue(simP1.settledCleanly && simP2.settledCleanly && simCpu.settledCleanly)
    }

    @Test
    fun test08_collisionGeometryAndGoldenSmashNonMultipliedTorqueRemainIntact() {
        // Collision & DeskBounds geometry strictly unchanged
        assertEquals(240f, PenState.DEFAULT_PEN_LENGTH, 0.001f)
        assertEquals(22f, PenState.DEFAULT_PEN_RADIUS, 0.001f)
        assertEquals(76f, DeskBounds.LEFT, 0.001f)
        assertEquals(1004f, DeskBounds.RIGHT, 0.001f)
        assertEquals(320f, DeskBounds.TOP, 0.001f)
        assertEquals(1600f, DeskBounds.BOTTOM, 0.001f)

        // Golden Smash preserves 2x linear knockback WITHOUT multiplying collision angular torque
        val attacker = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X + 70f,
            y = DeskBounds.CENTER_Y + 44f,
            vx = 0f,
            vy = -900f,
            angleDeg = -90f,
            angularVelocity = 620f,
            isMoving = true
        )
        val defender = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.CENTER_X,
            y = DeskBounds.CENTER_Y,
            angleDeg = 0f
        )

        val normal = GamePhysics.step(attacker, defender, null, 0f, 0f, 1f / 60f, ShotKnockbackModifier.NONE)
        val smash = GamePhysics.step(
            attacker,
            defender,
            null,
            0f,
            0f,
            1f / 60f,
            ShotKnockbackModifier(attackerSlot = PlayerSlot.PLAYER_1, multiplier = 2.0f)
        )

        assertTrue(normal.hadCollision && smash.hadCollision && smash.knockbackBoostApplied)
        val normalSpeed = hypot(normal.pen2.vx, normal.pen2.vy)
        val smashSpeed = hypot(smash.pen2.vx, smash.pen2.vy)
        assertTrue("Golden Smash linear knockback remains ~2x", (smashSpeed / normalSpeed) in 1.85f..2.15f)
        assertEquals("Golden Smash must not multiply defender spin", normal.pen2.angularVelocity, smash.pen2.angularVelocity, 0.5f)
        assertEquals("Golden Smash must not multiply attacker spin", normal.pen1.angularVelocity, smash.pen1.angularVelocity, 0.5f)
    }
}
