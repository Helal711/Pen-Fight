package com.example.game.ai

import com.example.game.AimState
import com.example.game.DeskBounds
import com.example.game.FlickController
import com.example.game.GamePhysics
import com.example.game.PenState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Translates candidate launch angles & normalized powers into standard human-equivalent
 * FlickController.computeAimState drag positions, and scores shots using fair desk geometry.
 */
object CpuShotPlanner {

    data class ScoredCandidate(
        val angleDeg: Float,
        val powerNormalized: Float,
        val score: Float
    )

    /**
     * Builds an AimState through the exact same FlickController drag pipeline used by human touch.
     */
    fun buildAimState(
        cpuPen: PenState,
        launchAngleDeg: Float,
        powerNormalized: Float
    ): AimState {
        val clampedPower = powerNormalized.coerceIn(0.05f, 1f)
        val dragDist = FlickController.MIN_DRAG_DISTANCE +
            clampedPower * (FlickController.MAX_DRAG_DISTANCE - FlickController.MIN_DRAG_DISTANCE)

        val rad = launchAngleDeg * (PI.toFloat() / 180f)
        // Backward drag is opposite the desired launch direction
        val dragX = cpuPen.x - cos(rad) * dragDist
        val dragY = cpuPen.y - sin(rad) * dragDist

        return FlickController.computeAimState(cpuPen, dragX, dragY)
    }

    /**
     * Suggests a distance-appropriate normalized launch power within the difficulty's configured range.
     */
    fun basePowerForDistance(
        distanceToOpponent: Float,
        profile: CpuDifficultyProfile
    ): Float {
        // Desk diagonal is roughly 1600 logical units; scale smoothly by pen separation
        val distanceRatio = (distanceToOpponent / 980f).coerceIn(0.18f, 1f)
        val scaled = profile.minPower + distanceRatio * (profile.maxPower - profile.minPower)
        return scaled.coerceIn(profile.minPower, profile.maxPower)
    }

    /**
     * Evaluates a candidate shot (launch angle & power) using analytical stopping distance,
     * opponent capsule collision projection, knockout edge alignment, and self-fall risk.
     */
    fun evaluateCandidate(
        context: CpuTargetContext,
        profile: CpuDifficultyProfile,
        angleDeg: Float,
        powerNormalized: Float
    ): ScoredCandidate {
        val clampedPower = powerNormalized.coerceIn(profile.minPower, profile.maxPower)
        val launchSpeed = FlickController.MIN_LAUNCH_SPEED +
            clampedPower * (FlickController.MAX_LAUNCH_SPEED - FlickController.MIN_LAUNCH_SPEED)

        val rad = angleDeg * (PI.toFloat() / 180f)
        val dirX = cos(rad)
        val dirY = sin(rad)

        // Approximate stopping travel distance under GamePhysics linear drag + Coulomb decel
        val estimatedTravel = estimateGlideDistance(launchSpeed)

        // 1. Check projected collision against opponent pen segment
        val collisionCheck = estimateOpponentCollision(
            cpuPen = context.cpuPen,
            opponentPen = context.opponentPen,
            dirX = dirX,
            dirY = dirY,
            maxTravel = estimatedTravel
        )

        var score = 0f

        if (collisionCheck.hitsOpponent) {
            val impactSpeed = (launchSpeed * (1f - collisionCheck.distanceToHit / (estimatedTravel + 1f)))
                .coerceAtLeast(120f)
            val knockbackTravel = estimateGlideDistance(impactSpeed * GamePhysics.RESTITUTION * 0.92f)

            // Predict opponent post-hit resting location
            val oppEndX = context.opponentPen.x + dirX * knockbackTravel
            val oppEndY = context.opponentPen.y + dirY * knockbackTravel
            val knocksOpponentOff = !DeskBounds.isInsideDesk(oppEndX, oppEndY)

            // Alignment with pushing opponent toward its nearest desk edge
            val edgeAlign = (dirX * context.opponentEdgePushDirX + dirY * context.opponentEdgePushDirY)
                .coerceIn(-1f, 1f)

            // Reward solid collision + strong bonus for knocking opponent off the desk
            score += 42f + (1f - collisionCheck.offCenterRatio) * 14f
            score += edgeAlign * 18f * profile.knockoutWeight

            if (knocksOpponentOff) {
                score += 68f * profile.knockoutWeight
            } else {
                val oppEndMargin = CpuTargetSelector.nearestEdgeMargin(oppEndX, oppEndY)
                val edgeProgress = (context.opponentNearestEdgeMargin - oppEndMargin).coerceAtLeast(0f)
                score += (edgeProgress / 160f) * 22f * profile.knockoutWeight
            }

            // Predict CPU pen residual follow-through after impact (reduced speed after momentum transfer)
            val residualTravel = estimatedTravel * 0.24f + collisionCheck.distanceToHit
            val cpuFollowX = context.cpuPen.x + dirX * residualTravel
            val cpuFollowY = context.cpuPen.y + dirY * residualTravel
            if (!DeskBounds.isInsideDesk(cpuFollowX, cpuFollowY)) {
                // Heavy penalty for committing a self-fall (especially when ahead or only opponent falls)
                score -= (if (knocksOpponentOff) 55f else 95f) * profile.edgeSafetyWeight
            } else {
                val cpuMargin = CpuTargetSelector.nearestEdgeMargin(cpuFollowX, cpuFollowY)
                if (cpuMargin < DeskBounds.HAZARD_STRIP_WIDTH * 1.4f) {
                    score -= 18f * profile.edgeSafetyWeight
                }
            }
        } else {
            // Non-hitting shot: check if CPU stays safely on desk and moves closer to center / opponent
            val cpuEndX = context.cpuPen.x + dirX * estimatedTravel
            val cpuEndY = context.cpuPen.y + dirY * estimatedTravel
            if (!DeskBounds.isInsideDesk(cpuEndX, cpuEndY)) {
                score -= 120f * profile.edgeSafetyWeight
            } else {
                val distToOppAfter = hypot(context.opponentPen.x - cpuEndX, context.opponentPen.y - cpuEndY)
                score -= (distToOppAfter / 45f)
            }
        }

        // Center-control & extended-rally knockout urgency (unlimited turns, never stalls)
        val endX = context.cpuPen.x + dirX * minOf(estimatedTravel, context.distanceToOpponent)
        val endY = context.cpuPen.y + dirY * minOf(estimatedTravel, context.distanceToOpponent)
        val centerDist = hypot(endX - DeskBounds.CENTER_X, endY - DeskBounds.CENTER_Y)
        val centerFactor = if (context.turnsTakenInRound >= 8) 0.95f else 0.7f
        score += ((550f - centerDist) / 220f) * 10f * profile.centerControlWeight * centerFactor

        // Boost decisive hits during Final Round (+25 pts) or extended rallies
        if (collisionCheck.hitsOpponent && (context.isFinalRound || context.turnsTakenInRound >= 10 || context.opponentRoundsWon >= 2)) {
            score += 10f * profile.knockoutWeight
        }

        return ScoredCandidate(
            angleDeg = angleDeg,
            powerNormalized = clampedPower,
            score = score
        )
    }

    private fun estimateGlideDistance(initialSpeed: Float): Float {
        // Closed-form approximation calibrated to GamePhysics LINEAR_DRAG (2.15) & COULOMB_DECEL (115)
        return (initialSpeed / (GamePhysics.LINEAR_DRAG + 0.32f)).coerceIn(40f, 860f)
    }

    private data class CollisionEstimate(
        val hitsOpponent: Boolean,
        val distanceToHit: Float,
        val offCenterRatio: Float
    )

    private fun estimateOpponentCollision(
        cpuPen: PenState,
        opponentPen: PenState,
        dirX: Float,
        dirY: Float,
        maxTravel: Float
    ): CollisionEstimate {
        val oppRad = opponentPen.angleDeg * (PI.toFloat() / 180f)
        val axisX = cos(oppRad)
        val axisY = sin(oppRad)
        val halfLen = opponentPen.length * 0.5f
        val hitRadius = cpuPen.radius + opponentPen.radius + 10f

        var bestHitDist = Float.MAX_VALUE
        var bestOffCenter = 1f

        val offsets = floatArrayOf(-0.8f, -0.4f, 0f, 0.4f, 0.8f)
        for (offset in offsets) {
            val tx = opponentPen.x + axisX * (halfLen * offset)
            val ty = opponentPen.y + axisY * (halfLen * offset)
            val relX = tx - cpuPen.x
            val relY = ty - cpuPen.y
            val proj = relX * dirX + relY * dirY
            if (proj <= 0f || proj > maxTravel + hitRadius) continue

            val perp = hypot(relX - dirX * proj, relY - dirY * proj)
            if (perp <= hitRadius && proj < bestHitDist) {
                bestHitDist = proj
                bestOffCenter = kotlin.math.abs(offset)
            }
        }

        return if (bestHitDist < Float.MAX_VALUE) {
            CollisionEstimate(
                hitsOpponent = true,
                distanceToHit = bestHitDist,
                offCenterRatio = bestOffCenter
            )
        } else {
            CollisionEstimate(
                hitsOpponent = false,
                distanceToHit = maxTravel,
                offCenterRatio = 1f
            )
        }
    }
}
