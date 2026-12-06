package com.example.game

import com.example.game.ai.CpuDecisionEngine
import com.example.game.ai.CpuDifficultyProfile
import com.example.game.ai.CpuShotDecision
import com.example.ui.viewmodel.CpuDifficulty
import kotlin.random.Random

/**
 * Functional CPU turn controller contract for VS CPU mode.
 */
interface CpuTurnController {
    fun planCpuTurn(
        state: GameState,
        difficulty: CpuDifficulty
    ): CpuShotDecision
}

/**
 * Default intelligent CPU controller backed by CpuDecisionEngine.
 */
class SmartCpuTurnController(
    private val decisionEngine: CpuDecisionEngine = CpuDecisionEngine()
) : CpuTurnController {

    constructor(
        random: Random,
        profileProvider: (CpuDifficulty) -> CpuDifficultyProfile = CpuDifficultyProfile::forDifficulty
    ) : this(CpuDecisionEngine(random = random, profileProvider = profileProvider))

    override fun planCpuTurn(
        state: GameState,
        difficulty: CpuDifficulty
    ): CpuShotDecision {
        return decisionEngine.decideShot(state, difficulty)
    }
}
