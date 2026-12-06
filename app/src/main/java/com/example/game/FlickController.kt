package com.example.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Handles touch validation, slingshot drag clamping, power computation, and safe flick launch.
 */
object FlickController {
    const val TOUCH_GRAB_RADIUS = 96f
    const val MIN_DRAG_DISTANCE = 32f
    const val MAX_DRAG_DISTANCE = 250f
    const val MIN_LAUNCH_SPEED = 360f
    const val MAX_LAUNCH_SPEED = 1650f
    const val FLICK_SPIN_FACTOR = 210f
    const val MIN_LAUNCH_SPIN_DEG = 52f
    const val BASE_FLICK_SPIN_DEG = 90f
    const val MAX_LAUNCH_SPIN_DEG = 260f
    const val LAUNCH_SPIN_VARIATION_RATIO = 0.14f

    /**
     * Checks whether a touch point in logical coordinates lands on or near the active pen body.
     */
    fun isTouchOnPen(pen: PenState, touchX: Float, touchY: Float): Boolean {
        if (!pen.isActiveOnDesk || pen.isMoving) return false
        val rad = pen.angleDeg * (PI.toFloat() / 180f)
        val halfLen = pen.length * 0.5f
        val dxAxis = cos(rad) * halfLen
        val dyAxis = sin(rad) * halfLen

        val ax = pen.x - dxAxis
        val ay = pen.y - dyAxis
        val bx = pen.x + dxAxis
        val by = pen.y + dyAxis

        val distance = pointToSegmentDistance(touchX, touchY, ax, ay, bx, by)
        return distance <= TOUCH_GRAB_RADIUS
    }

    /**
     * Computes updated aiming state from a drag point relative to the active pen anchor.
     */
    fun computeAimState(pen: PenState, touchX: Float, touchY: Float): AimState {
        val rawDx = touchX - pen.x
        val rawDy = touchY - pen.y
        val rawDist = hypot(rawDx, rawDy)

        if (!rawDist.isFinite() || rawDist < 0.001f) {
            return AimState(
                isAiming = true,
                anchorX = pen.x,
                anchorY = pen.y,
                dragX = pen.x,
                dragY = pen.y,
                launchDirX = 0f,
                launchDirY = 0f,
                powerNormalized = 0f,
                isLaunchable = false
            )
        }

        val clampedDist = rawDist.coerceAtMost(MAX_DRAG_DISTANCE)
        val unitDragX = rawDx / rawDist
        val unitDragY = rawDy / rawDist

        val clampedDragX = pen.x + unitDragX * clampedDist
        val clampedDragY = pen.y + unitDragY * clampedDist

        // Opposite of backward drag = projected launch direction
        val launchDirX = -unitDragX
        val launchDirY = -unitDragY

        val isLaunchable = clampedDist >= MIN_DRAG_DISTANCE
        val powerNormalized = if (isLaunchable) {
            ((clampedDist - MIN_DRAG_DISTANCE) / (MAX_DRAG_DISTANCE - MIN_DRAG_DISTANCE))
                .coerceIn(0f, 1f)
        } else {
            0f
        }

        return AimState(
            isAiming = true,
            anchorX = pen.x,
            anchorY = pen.y,
            dragX = clampedDragX,
            dragY = clampedDragY,
            launchDirX = launchDirX,
            launchDirY = launchDirY,
            powerNormalized = powerNormalized,
            isLaunchable = isLaunchable
        )
    }

    /**
     * Computes a subtle, natural, physics-driven tabletop launch spin (degrees/second)
     * connected to the flick gesture direction with deterministic micro-variation so
     * consecutive flicks feel organic without uncontrolled spinning or flaky randomness.
     */
    fun computeLaunchSpin(pen: PenState, aim: AimState): Float {
        if (!aim.isAiming || !aim.isLaunchable) return 0f

        val rad = pen.angleDeg * (PI.toFloat() / 180f)
        val cross = cos(rad) * aim.launchDirY - sin(rad) * aim.launchDirX

        // Spin sign follows physical cross-product torque when angled, or flick release direction when straight
        val directionSign = when {
            kotlin.math.abs(cross) >= 0.08f -> if (cross >= 0f) 1f else -1f
            kotlin.math.abs(aim.launchDirX) >= 0.05f -> if (aim.launchDirX >= 0f) 1f else -1f
            else -> if (aim.launchDirY >= 0f) 1f else -1f
        }

        val powerCurve = 0.35f + 0.65f * aim.powerNormalized
        val crossComponent = cross * powerCurve * FLICK_SPIN_FACTOR

        // Blend in a subtle natural tabletop baseline spin for straight or near-straight flicks
        val straightnessBlend = 1f - (kotlin.math.abs(cross) / 0.45f).coerceIn(0f, 1f)
        val baselineComponent = directionSign *
            (MIN_LAUNCH_SPIN_DEG + aim.powerNormalized * BASE_FLICK_SPIN_DEG) *
            straightnessBlend

        // Deterministic subtle micro-variation (±14%) derived from launch state (never flips sign)
        val variationPhase = pen.x * 0.017f +
            pen.y * 0.013f +
            aim.launchDirX * 3.1f +
            aim.launchDirY * 2.7f +
            aim.powerNormalized * 5.3f
        val variationScale = 1f + sin(variationPhase) * LAUNCH_SPIN_VARIATION_RATIO

        val combined = (crossComponent + baselineComponent) * variationScale
        val minFloor = MIN_LAUNCH_SPIN_DEG * 0.75f
        val magnitude = kotlin.math.abs(combined)
            .coerceAtLeast(minFloor)
            .coerceAtMost(MAX_LAUNCH_SPIN_DEG)
        val finalSign = if (combined == 0f) directionSign else if (combined > 0f) 1f else -1f

        return (finalSign * magnitude)
            .coerceIn(-GamePhysics.MAX_ANGULAR_SPEED_DEG, GamePhysics.MAX_ANGULAR_SPEED_DEG)
    }

    /**
     * Converts a valid AimState into a launched PenState with clamped velocity and subtle natural spin.
     */
    fun applyLaunch(pen: PenState, aim: AimState): PenState? {
        if (!aim.isAiming || !aim.isLaunchable) return null
        val launchSpeed = (MIN_LAUNCH_SPEED + aim.powerNormalized * (MAX_LAUNCH_SPEED - MIN_LAUNCH_SPEED))
            .coerceIn(MIN_LAUNCH_SPEED, GamePhysics.MAX_LINEAR_SPEED)

        val vx = aim.launchDirX * launchSpeed
        val vy = aim.launchDirY * launchSpeed
        val spin = computeLaunchSpin(pen, aim)

        return pen.copy(
            vx = vx,
            vy = vy,
            angularVelocity = spin,
            isMoving = true
        )
    }

    private fun pointToSegmentDistance(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val abLenSq = abx * abx + aby * aby
        if (abLenSq <= 0.0001f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * abx + (py - ay) * aby) / abLenSq).coerceIn(0f, 1f)
        val closestX = ax + t * abx
        val closestY = ay + t * aby
        return hypot(px - closestX, py - closestY)
    }
}
