package com.example.game.ai

import com.example.game.AimState
import com.example.game.GameState
import com.example.ui.viewmodel.CpuDifficulty
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.random.Random

/**
 * Complete CPU turn shot decision ready for timed thinking + animated aiming + FlickController launch.
 */
data class CpuShotDecision(
    val finalAim: AimState,
    val thinkingDelayMs: Long,
    val aimAnimationDurationMs: Long,
    val chosenAngleDeg: Float,
    val chosenPowerNormalized: Float,
    val shouldActivateAbility: Boolean = false
)

/**
 * Generates fair, difficulty-differentiated pen-flick decisions for Easy, Medium, and Hard CPU.
 * Supports injectable Random for deterministic unit testing.
 */
class CpuDecisionEngine(
    private val random: Random = Random.Default,
    private val profileProvider: (CpuDifficulty) -> CpuDifficultyProfile = CpuDifficultyProfile::forDifficulty
) {

    fun decideShot(
        state: GameState,
        difficulty: CpuDifficulty
    ): CpuShotDecision {
        val baseProfile = profileProvider(difficulty)
        val extraLevels = (state.match.levelNumber - 3).coerceIn(0, 6)
        val profile = if (extraLevels > 0 && difficulty == CpuDifficulty.HARD) {
            baseProfile.copy(
                aimJitterMaxDegrees = (baseProfile.aimJitterMaxDegrees - extraLevels * 0.25f).coerceAtLeast(1.6f),
                powerJitterRange = (baseProfile.powerJitterRange - extraLevels * 0.004f).coerceAtLeast(0.018f),
                knockoutWeight = baseProfile.knockoutWeight + extraLevels * 0.08f,
                edgeSafetyWeight = baseProfile.edgeSafetyWeight + extraLevels * 0.05f
            )
        } else {
            baseProfile
        }
        val context = CpuTargetSelector.analyze(state)

        val (idealAngle, idealPower) = when (difficulty) {
            CpuDifficulty.EASY -> decideEasy(context, profile)
            CpuDifficulty.MEDIUM -> decideMedium(context, profile)
            CpuDifficulty.HARD -> decideHard(context, profile)
        }

        // Apply human-like aiming & power variance scaled to difficulty
        val jitterAngle = randomSigned() * profile.aimJitterMaxDegrees
        val jitterPower = randomSigned() * profile.powerJitterRange

        val finalAngle = idealAngle + jitterAngle
        val finalPower = (idealPower + jitterPower).coerceIn(0.10f, 1.0f)

        val finalAim = CpuShotPlanner.buildAimState(
            cpuPen = context.cpuPen,
            launchAngleDeg = finalAngle,
            powerNormalized = finalPower
        )

        // CPU obeys exact same Golden Fountain eligibility and 1-use-per-match rules
        val cpuAbility = state.abilities.player2
        val activateSpecial = cpuAbility.canActivate && finalPower >= 0.45f

        return CpuShotDecision(
            finalAim = finalAim,
            thinkingDelayMs = profile.thinkingDelayMs,
            aimAnimationDurationMs = profile.aimAnimationDurationMs,
            chosenAngleDeg = finalAngle,
            chosenPowerNormalized = finalAim.powerNormalized,
            shouldActivateAbility = activateSpecial
        )
    }

    private fun decideEasy(
        context: CpuTargetContext,
        profile: CpuDifficultyProfile
    ): Pair<Float, Float> {
        val baseAngle = context.baseAngleToOpponentDeg
        val basePower = CpuShotPlanner.basePowerForDistance(context.distanceToOpponent, profile)

        // Occasionally choose a noticeably wider or softer suboptimal shot so beginners can win
        return if (random.nextFloat() < profile.suboptimalShotChance) {
            val strayOffset = (if (random.nextBoolean()) 1f else -1f) * (12f + random.nextFloat() * 14f)
            val softerPower = (basePower * 0.72f).coerceIn(profile.minPower, profile.maxPower)
            (baseAngle + strayOffset) to softerPower
        } else {
            baseAngle to basePower
        }
    }

    private fun decideMedium(
        context: CpuTargetContext,
        profile: CpuDifficultyProfile
    ): Pair<Float, Float> {
        val basePower = CpuShotPlanner.basePowerForDistance(context.distanceToOpponent, profile)
        val candidates = mutableListOf<CpuShotPlanner.ScoredCandidate>()

        val angleOffsets = floatArrayOf(-12f, -6f, 0f, 6f, 12f)
        val powerFactors = floatArrayOf(0.86f, 1.06f)

        for (offset in angleOffsets) {
            val angle = context.baseAngleToOpponentDeg + offset
            for (factor in powerFactors) {
                val power = (basePower * factor).coerceIn(profile.minPower, profile.maxPower)
                candidates.add(CpuShotPlanner.evaluateCandidate(context, profile, angle, power))
            }
        }

        val sorted = candidates.sortedByDescending { it.score }
        val chosen = if (sorted.size > 1 && random.nextFloat() < profile.suboptimalShotChance) {
            sorted[1]
        } else {
            sorted.first()
        }
        return chosen.angleDeg to chosen.powerNormalized
    }

    private fun decideHard(
        context: CpuTargetContext,
        profile: CpuDifficultyProfile
    ): Pair<Float, Float> {
        val candidates = mutableListOf<CpuShotPlanner.ScoredCandidate>()

        // Evaluate candidate angles aimed at every tactical target point on the opponent pen
        val targetAngles = mutableListOf<Float>()
        for (target in context.targetPoints) {
            val angle = atan2(
                target.y - context.cpuPen.y,
                target.x - context.cpuPen.x
            ) * (180f / PI.toFloat())
            targetAngles.add(angle)
        }

        // Add fine angular sweep around the direct line to opponent to find edge-knockout angles
        val halfSpread = 21f
        val stepCount = profile.candidateAngleCount.coerceAtLeast(3)
        for (i in 0 until stepCount) {
            val t = i.toFloat() / (stepCount - 1).toFloat()
            val offset = -halfSpread + t * (halfSpread * 2f)
            targetAngles.add(context.baseAngleToOpponentDeg + offset)
        }

        val powerSteps = profile.candidatePowerSteps.coerceAtLeast(2)
        for (angle in targetAngles) {
            for (pIdx in 0 until powerSteps) {
                val pt = pIdx.toFloat() / (powerSteps - 1).toFloat()
                val power = profile.minPower + pt * (profile.maxPower - profile.minPower)
                candidates.add(CpuShotPlanner.evaluateCandidate(context, profile, angle, power))
            }
        }

        val best = candidates.maxByOrNull { it.score }
        return if (best != null) {
            best.angleDeg to best.powerNormalized
        } else {
            context.baseAngleToOpponentDeg to CpuShotPlanner.basePowerForDistance(context.distanceToOpponent, profile)
        }
    }

    private fun randomSigned(): Float = random.nextFloat() * 2f - 1f
}
