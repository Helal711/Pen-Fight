package com.example.game

import com.example.game.ability.ShotKnockbackModifier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Lightweight, deterministic 2D arcade physics engine for stylized school-desk Pen Fight.
 *
 * Uses multi-disc capsule collision along each pen's rotated body, bounded linear/angular
 * damping, sub-stepping to avoid tunneling, and desk-edge fall detection with brief slow-motion.
 */
object GamePhysics {
    const val MAX_DT_SECONDS = 0.033f
    const val PHYSICS_SUBSTEPS = 2

    const val MAX_LINEAR_SPEED = 1850f
    const val MAX_ANGULAR_SPEED_DEG = 1280f
    const val LINEAR_DRAG = 2.15f
    const val COULOMB_DECEL = 115f
    const val ANGULAR_DRAG = 0.82f
    const val ANGULAR_COULOMB_GLIDE = 6f
    const val ANGULAR_COULOMB_SETTLE = 320f
    const val ANGULAR_SETTLE_SPEED_BAND = 160f

    const val STOP_SPEED_THRESHOLD = 18f
    const val STOP_ANGULAR_THRESHOLD = 10f
    const val RESTITUTION = 0.86f
    const val COLLISION_TORQUE_FACTOR = 0.36f
    const val STRONG_COLLISION_INTENSITY_THRESHOLD = 0.62f

    const val SLOW_MOTION_DURATION = 0.52f
    const val SLOW_MOTION_TIME_SCALE = 0.34f
    const val FALL_ANIMATION_SPEED = 1.65f
    const val SHAKE_DECAY_RATE = 4.2f

    // 5 disc offsets along the pen length (-1..+1 fraction of half-length)
    private val CAPSULE_OFFSETS = floatArrayOf(-0.84f, -0.42f, 0f, 0.42f, 0.84f)

    data class PhysicsStepResult(
        val pen1: PenState,
        val pen2: PenState,
        val impact: ImpactFeedback?,
        val screenShakeIntensity: Float,
        val slowMotionTimer: Float,
        val allSettled: Boolean,
        val hadCollision: Boolean = false,
        val isStrongCollision: Boolean = false,
        val knockbackBoostApplied: Boolean = false,
        val hitDeskBoundary: Boolean = false,
        val pen1FellNow: Boolean = false,
        val pen2FellNow: Boolean = false
    )

    fun step(
        pen1: PenState,
        pen2: PenState,
        currentImpact: ImpactFeedback?,
        currentShake: Float,
        currentSlowMoTimer: Float,
        rawDtSeconds: Float,
        knockbackModifier: ShotKnockbackModifier = ShotKnockbackModifier.NONE
    ): PhysicsStepResult {
        val clampedDt = rawDtSeconds.coerceIn(0f, MAX_DT_SECONDS)
        if (clampedDt <= 0f) {
            return PhysicsStepResult(
                pen1 = pen1,
                pen2 = pen2,
                impact = currentImpact,
                screenShakeIntensity = currentShake,
                slowMotionTimer = currentSlowMoTimer,
                allSettled = isSettled(pen1, pen2)
            )
        }

        // Advance visual feedback timers in real time
        var nextSlowMo = (currentSlowMoTimer - clampedDt).coerceAtLeast(0f)
        var nextShake = (currentShake - clampedDt * SHAKE_DECAY_RATE).coerceAtLeast(0f)
        var nextImpact = currentImpact?.let { feedback ->
            val aged = feedback.copy(ageSeconds = feedback.ageSeconds + clampedDt)
            if (aged.isExpired) null else aged
        }

        val timeScale = if (currentSlowMoTimer > 0f) SLOW_MOTION_TIME_SCALE else 1f
        val simDt = clampedDt * timeScale
        val subDt = simDt / PHYSICS_SUBSTEPS

        // Mutable working scalars avoid per-substep object allocation
        var p1x = sanitize(pen1.x, DeskBounds.CENTER_X)
        var p1y = sanitize(pen1.y, DeskBounds.CENTER_Y + 250f)
        var p1vx = sanitize(pen1.vx, 0f)
        var p1vy = sanitize(pen1.vy, 0f)
        var p1Angle = normalizeAngle(sanitize(pen1.angleDeg, 0f))
        var p1AngVel = sanitize(pen1.angularVelocity, 0f)
        var p1Out = pen1.isOutOfBounds
        var p1Fall = pen1.fallProgress

        var p2x = sanitize(pen2.x, DeskBounds.CENTER_X)
        var p2y = sanitize(pen2.y, DeskBounds.CENTER_Y - 250f)
        var p2vx = sanitize(pen2.vx, 0f)
        var p2vy = sanitize(pen2.vy, 0f)
        var p2Angle = normalizeAngle(sanitize(pen2.angleDeg, 180f))
        var p2AngVel = sanitize(pen2.angularVelocity, 0f)
        var p2Out = pen2.isOutOfBounds
        var p2Fall = pen2.fallProgress

        val p1HalfLen = pen1.length * 0.5f
        val p2HalfLen = pen2.length * 0.5f
        val minDist = pen1.radius + pen2.radius

        val p1WasInHazardZone = !p1Out && isInDeskHazardRim(p1x, p1y)
        val p2WasInHazardZone = !p2Out && isInDeskHazardRim(p2x, p2y)

        var hadCollision = false
        var isStrongCollision = false
        var knockbackBoostApplied = false
        var hitDeskBoundary = false
        var pen1FellNow = false
        var pen2FellNow = false
        var p1BoostedCap = MAX_LINEAR_SPEED
        var p2BoostedCap = MAX_LINEAR_SPEED

        for (stepIdx in 0 until PHYSICS_SUBSTEPS) {
            // 1. Integrate Pen 1
            if (!p1Out) {
                p1x += p1vx * subDt
                p1y += p1vy * subDt
                p1Angle = normalizeAngle(p1Angle + p1AngVel * subDt)

                val dragFactor = exp(-LINEAR_DRAG * subDt)
                p1vx *= dragFactor
                p1vy *= dragFactor

                val speed1 = hypot(p1vx, p1vy)
                val postSpeed1 = if (speed1 > 0.001f) {
                    val reducedSpeed = (speed1 - COULOMB_DECEL * subDt).coerceAtLeast(0f)
                    val ratio = reducedSpeed / speed1
                    p1vx *= ratio
                    p1vy *= ratio
                    reducedSpeed
                } else {
                    0f
                }
                p1AngVel = dampAngularVelocity(p1AngVel, postSpeed1, subDt)
            } else if (p1Fall < 1f) {
                p1x += p1vx * 0.45f * subDt
                p1y += p1vy * 0.45f * subDt
                p1Angle = normalizeAngle(p1Angle + (p1AngVel + 160f) * subDt)
                p1Fall = (p1Fall + FALL_ANIMATION_SPEED * clampedDt / PHYSICS_SUBSTEPS).coerceAtMost(1f)
            }

            // 2. Integrate Pen 2
            if (!p2Out) {
                p2x += p2vx * subDt
                p2y += p2vy * subDt
                p2Angle = normalizeAngle(p2Angle + p2AngVel * subDt)

                val dragFactor = exp(-LINEAR_DRAG * subDt)
                p2vx *= dragFactor
                p2vy *= dragFactor

                val speed2 = hypot(p2vx, p2vy)
                val postSpeed2 = if (speed2 > 0.001f) {
                    val reducedSpeed = (speed2 - COULOMB_DECEL * subDt).coerceAtLeast(0f)
                    val ratio = reducedSpeed / speed2
                    p2vx *= ratio
                    p2vy *= ratio
                    reducedSpeed
                } else {
                    0f
                }
                p2AngVel = dampAngularVelocity(p2AngVel, postSpeed2, subDt)
            } else if (p2Fall < 1f) {
                p2x += p2vx * 0.45f * subDt
                p2y += p2vy * 0.45f * subDt
                p2Angle = normalizeAngle(p2Angle + (p2AngVel - 160f) * subDt)
                p2Fall = (p2Fall + FALL_ANIMATION_SPEED * clampedDt / PHYSICS_SUBSTEPS).coerceAtMost(1f)
            }

            // 3. Pen-to-Pen Capsule Collision (only when both are still on the desk)
            if (!p1Out && !p2Out) {
                val rad1 = p1Angle * (PI.toFloat() / 180f)
                val cos1 = cos(rad1)
                val sin1 = sin(rad1)

                val rad2 = p2Angle * (PI.toFloat() / 180f)
                val cos2 = cos(rad2)
                val sin2 = sin(rad2)

                var deepestPenetration = 0f
                var bestNx = 0f
                var bestNy = 0f
                var contactX = 0f
                var contactY = 0f

                for (i in CAPSULE_OFFSETS.indices) {
                    val d1x = p1x + cos1 * (p1HalfLen * CAPSULE_OFFSETS[i])
                    val d1y = p1y + sin1 * (p1HalfLen * CAPSULE_OFFSETS[i])
                    for (j in CAPSULE_OFFSETS.indices) {
                        val d2x = p2x + cos2 * (p2HalfLen * CAPSULE_OFFSETS[j])
                        val d2y = p2y + sin2 * (p2HalfLen * CAPSULE_OFFSETS[j])

                        val dx = d2x - d1x
                        val dy = d2y - d1y
                        val distSq = dx * dx + dy * dy
                        if (distSq < minDist * minDist) {
                            val dist = kotlin.math.sqrt(distSq)
                            val penDepth = minDist - dist
                            if (penDepth > deepestPenetration) {
                                deepestPenetration = penDepth
                                if (dist > 0.001f) {
                                    bestNx = dx / dist
                                    bestNy = dy / dist
                                } else {
                                    bestNx = 0f
                                    bestNy = -1f
                                }
                                contactX = (d1x + d2x) * 0.5f
                                contactY = (d1y + d2y) * 0.5f
                            }
                        }
                    }
                }

                if (deepestPenetration > 0f) {
                    // Positional correction to prevent sticking
                    val correction = deepestPenetration * 0.52f
                    p1x -= bestNx * correction
                    p1y -= bestNy * correction
                    p2x += bestNx * correction
                    p2y += bestNy * correction

                    // Relative velocity along normal
                    val rvx = p2vx - p1vx
                    val rvy = p2vy - p1vy
                    val velAlongNormal = rvx * bestNx + rvy * bestNy

                    if (velAlongNormal < 0f) {
                        hadCollision = true
                        val impulse = -(1f + RESTITUTION) * velAlongNormal * 0.5f
                        val ix = impulse * bestNx
                        val iy = impulse * bestNy

                        val applyBoostNow = knockbackModifier.isBoosted && !knockbackBoostApplied
                        val p1ImpulseScale = if (applyBoostNow && knockbackModifier.attackerSlot == PlayerSlot.PLAYER_2) {
                            knockbackModifier.multiplier
                        } else {
                            1.0f
                        }
                        val p2ImpulseScale = if (applyBoostNow && knockbackModifier.attackerSlot == PlayerSlot.PLAYER_1) {
                            knockbackModifier.multiplier
                        } else {
                            1.0f
                        }

                        if (applyBoostNow) {
                            knockbackBoostApplied = true
                            if (p1ImpulseScale > 1f) p1BoostedCap = MAX_LINEAR_SPEED * p1ImpulseScale
                            if (p2ImpulseScale > 1f) p2BoostedCap = MAX_LINEAR_SPEED * p2ImpulseScale
                        }

                        val p1Ix = ix * p1ImpulseScale
                        val p1Iy = iy * p1ImpulseScale
                        val p2Ix = ix * p2ImpulseScale
                        val p2Iy = iy * p2ImpulseScale

                        p1vx -= p1Ix
                        p1vy -= p1Iy
                        p2vx += p2Ix
                        p2vy += p2Iy

                        // Arcade rotational spin from off-center hit lever arms.
                        // Uses unboosted base impulse (ix, iy) so Golden Smash multiplies linear
                        // knockback 2x without multiplying angular velocity or causing excessive spin.
                        val r1x = contactX - p1x
                        val r1y = contactY - p1y
                        val torque1 = r1x * (-iy) - r1y * (-ix)

                        val r2x = contactX - p2x
                        val r2y = contactY - p2y
                        val torque2 = r2x * iy - r2y * ix

                        p1AngVel = (p1AngVel + (torque1 / p1HalfLen) * COLLISION_TORQUE_FACTOR)
                            .coerceIn(-MAX_ANGULAR_SPEED_DEG, MAX_ANGULAR_SPEED_DEG)
                        p2AngVel = (p2AngVel + (torque2 / p2HalfLen) * COLLISION_TORQUE_FACTOR)
                            .coerceIn(-MAX_ANGULAR_SPEED_DEG, MAX_ANGULAR_SPEED_DEG)

                        val baseIntensity = (abs(velAlongNormal) / 1100f).coerceIn(0.25f, 1f)
                        val impactIntensity = if (applyBoostNow) 1f else baseIntensity
                        if (applyBoostNow || impactIntensity >= STRONG_COLLISION_INTENSITY_THRESHOLD) {
                            isStrongCollision = true
                        }
                        nextImpact = ImpactFeedback(
                            x = contactX,
                            y = contactY,
                            intensity = impactIntensity,
                            ageSeconds = 0f,
                            isSpecialSmash = applyBoostNow
                        )
                        nextShake = maxOf(nextShake, impactIntensity)
                    }
                }
            }

            // 4. Desk Boundary Detection (triggers brief slow-motion when a pen leaves the desk)
            if (!p1Out && !DeskBounds.isInsideDesk(p1x, p1y)) {
                p1Out = true
                p1Fall = 0.02f
                pen1FellNow = true
                nextSlowMo = maxOf(nextSlowMo, SLOW_MOTION_DURATION)
                nextShake = maxOf(nextShake, 0.55f)
            }
            if (!p2Out && !DeskBounds.isInsideDesk(p2x, p2y)) {
                p2Out = true
                p2Fall = 0.02f
                pen2FellNow = true
                nextSlowMo = maxOf(nextSlowMo, SLOW_MOTION_DURATION)
                nextShake = maxOf(nextShake, 0.55f)
            }

            // Clamp velocities to prevent numerical instability
            val clampedV1 = clampSpeed(p1vx, p1vy, p1BoostedCap)
            p1vx = clampedV1.first
            p1vy = clampedV1.second
            p1AngVel = p1AngVel.coerceIn(-MAX_ANGULAR_SPEED_DEG, MAX_ANGULAR_SPEED_DEG)

            val clampedV2 = clampSpeed(p2vx, p2vy, p2BoostedCap)
            p2vx = clampedV2.first
            p2vy = clampedV2.second
            p2AngVel = p2AngVel.coerceIn(-MAX_ANGULAR_SPEED_DEG, MAX_ANGULAR_SPEED_DEG)
        }

        // Settle check for stationary pens on the desk
        val p1Moving = if (p1Out) {
            p1Fall < 1f
        } else {
            val s1 = hypot(p1vx, p1vy)
            if (s1 < STOP_SPEED_THRESHOLD && abs(p1AngVel) < STOP_ANGULAR_THRESHOLD) {
                p1vx = 0f
                p1vy = 0f
                p1AngVel = 0f
                false
            } else {
                true
            }
        }

        val p2Moving = if (p2Out) {
            p2Fall < 1f
        } else {
            val s2 = hypot(p2vx, p2vy)
            if (s2 < STOP_SPEED_THRESHOLD && abs(p2AngVel) < STOP_ANGULAR_THRESHOLD) {
                p2vx = 0f
                p2vy = 0f
                p2AngVel = 0f
                false
            } else {
                true
            }
        }

        val updatedPen1 = pen1.copy(
            x = p1x.coerceIn(-400f, DeskBounds.CANVAS_WIDTH + 400f),
            y = p1y.coerceIn(-400f, DeskBounds.CANVAS_HEIGHT + 400f),
            vx = p1vx,
            vy = p1vy,
            angleDeg = p1Angle,
            angularVelocity = p1AngVel,
            isMoving = p1Moving,
            isOutOfBounds = p1Out,
            fallProgress = p1Fall
        )

        val updatedPen2 = pen2.copy(
            x = p2x.coerceIn(-400f, DeskBounds.CANVAS_WIDTH + 400f),
            y = p2y.coerceIn(-400f, DeskBounds.CANVAS_HEIGHT + 400f),
            vx = p2vx,
            vy = p2vy,
            angleDeg = p2Angle,
            angularVelocity = p2AngVel,
            isMoving = p2Moving,
            isOutOfBounds = p2Out,
            fallProgress = p2Fall
        )

        // Detect light wooden desk rim contact when a moving pen enters the hazard edge strip
        if (!p1Out && !p1WasInHazardZone && isInDeskHazardRim(p1x, p1y) && hypot(p1vx, p1vy) >= 95f) {
            hitDeskBoundary = true
        }
        if (!p2Out && !p2WasInHazardZone && isInDeskHazardRim(p2x, p2y) && hypot(p2vx, p2vy) >= 95f) {
            hitDeskBoundary = true
        }

        return PhysicsStepResult(
            pen1 = updatedPen1,
            pen2 = updatedPen2,
            impact = nextImpact,
            screenShakeIntensity = nextShake,
            slowMotionTimer = nextSlowMo,
            allSettled = isSettled(updatedPen1, updatedPen2),
            hadCollision = hadCollision,
            isStrongCollision = isStrongCollision,
            knockbackBoostApplied = knockbackBoostApplied,
            hitDeskBoundary = hitDeskBoundary,
            pen1FellNow = pen1FellNow,
            pen2FellNow = pen2FellNow
        )
    }

    private fun isInDeskHazardRim(x: Float, y: Float): Boolean {
        if (!DeskBounds.isInsideDesk(x, y)) return false
        val margin = minOf(
            x - DeskBounds.LEFT,
            DeskBounds.RIGHT - x,
            y - DeskBounds.TOP,
            DeskBounds.BOTTOM - y
        )
        return margin <= DeskBounds.HAZARD_STRIP_WIDTH
    }

    fun isSettled(pen1: PenState, pen2: PenState): Boolean {
        return !pen1.isMoving && !pen2.isMoving && pen1.hasFinishedFalling && pen2.hasFinishedFalling
    }

    private fun clampSpeed(vx: Float, vy: Float, maxSpeed: Float): Pair<Float, Float> {
        val speed = hypot(vx, vy)
        return if (speed > maxSpeed && speed > 0f) {
            val factor = maxSpeed / speed
            (vx * factor) to (vy * factor)
        } else {
            vx to vy
        }
    }

    private fun dampAngularVelocity(
        angularVelocity: Float,
        linearSpeed: Float,
        subDt: Float
    ): Float {
        if (abs(angularVelocity) <= 0.0001f) return 0f
        var damped = angularVelocity * exp(-ANGULAR_DRAG * subDt)
        // Smooth quadratic transition from low gliding rotational friction to resting tabletop contact
        // friction as the pen slows down, preventing abrupt freezes or endless asymptotic spin tails.
        val settleBlend = (1f - (linearSpeed / ANGULAR_SETTLE_SPEED_BAND)).coerceIn(0f, 1f)
        val coulombDecel = ANGULAR_COULOMB_GLIDE +
            (ANGULAR_COULOMB_SETTLE - ANGULAR_COULOMB_GLIDE) * settleBlend * settleBlend
        val absW = abs(damped)
        val reduced = (absW - coulombDecel * subDt).coerceAtLeast(0f)
        damped = if (damped >= 0f) reduced else -reduced
        return damped
    }

    private fun normalizeAngle(angle: Float): Float {
        var normalized = angle % 360f
        if (normalized > 180f) normalized -= 360f
        if (normalized < -180f) normalized += 360f
        return normalized
    }

    private fun sanitize(value: Float, fallback: Float): Float {
        return if (value.isFinite()) value else fallback
    }
}
