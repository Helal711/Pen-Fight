package com.example.game.ability

import com.example.game.GameState
import com.example.game.MatchPhase
import com.example.game.PlayerSlot
import com.example.shop.PenCatalog

/**
 * Extensible contract for collectible pen special abilities.
 * Future collectible pens can register new implementations in AbilityRegistry
 * without altering core GamePhysics constants.
 */
interface SpecialAbility {
    val id: String
    val associatedPenId: String
    val nameEn: String
    val nameBn: String
    val descriptionEn: String
    val descriptionBn: String
    val maxUsesPerMatch: Int
    val knockbackMultiplier: Float
}

/**
 * GOLDEN SMASH — Legendary Golden Fountain special ability.
 * Produces 2x knockback on the relevant opponent collision caused by the activated flick.
 */
object GoldenSmashAbility : SpecialAbility {
    override val id: String = "golden_smash"
    override val associatedPenId: String = PenCatalog.GOLDEN_FOUNTAIN_ID
    override val nameEn: String = "Golden Smash"
    override val nameBn: String = "গোল্ডেন স্ম্যাশ"
    override val descriptionEn: String = "Powerful special flick dealing 2× knockback on impact."
    override val descriptionBn: String = "শক্তিশালী বিশেষ ফ্লিক যা ধাক্কায় ২× নকব্যাক তৈরি করে।"
    override val maxUsesPerMatch: Int = 1
    override val knockbackMultiplier: Float = 2.0f
}

object AbilityRegistry {
    val allAbilities: List<SpecialAbility> = listOf(GoldenSmashAbility)

    fun abilityForPen(penId: String?): SpecialAbility? {
        if (penId == null) return null
        return allAbilities.firstOrNull { it.associatedPenId == penId }
    }

    fun findById(abilityId: String?): SpecialAbility? {
        if (abilityId == null) return null
        return allAbilities.firstOrNull { it.id == abilityId }
    }
}

/**
 * Scoped, one-collision physics modifier passed into GamePhysics.step.
 * Never mutates global physics constants and clears immediately after the relevant collision.
 */
data class ShotKnockbackModifier(
    val attackerSlot: PlayerSlot? = null,
    val multiplier: Float = 1.0f
) {
    val isBoosted: Boolean
        get() = attackerSlot != null && multiplier > 1.001f

    companion object {
        val NONE = ShotKnockbackModifier(attackerSlot = null, multiplier = 1.0f)
    }
}

/**
 * Immutable per-player special ability state tracked over a Best-of-3 match.
 */
data class PlayerAbilityState(
    val abilityId: String? = null,
    val maxUsesPerMatch: Int = 0,
    val remainingUses: Int = 0,
    val isArmed: Boolean = false,
    val isShotCharged: Boolean = false,
    val activeKnockbackMultiplier: Float = 1.0f
) {
    val hasEligibleAbility: Boolean
        get() = abilityId != null && maxUsesPerMatch > 0

    val canActivate: Boolean
        get() = hasEligibleAbility && remainingUses > 0 && !isArmed && !isShotCharged

    val ability: SpecialAbility?
        get() = AbilityRegistry.findById(abilityId)
}

/**
 * Per-match ability tracking for both players so TWO_PLAYER and VS_CPU obey identical rules.
 */
data class MatchAbilityState(
    val player1: PlayerAbilityState = PlayerAbilityState(),
    val player2: PlayerAbilityState = PlayerAbilityState()
) {
    fun forSlot(slot: PlayerSlot): PlayerAbilityState =
        if (slot == PlayerSlot.PLAYER_1) player1 else player2

    fun withSlot(slot: PlayerSlot, state: PlayerAbilityState): MatchAbilityState =
        if (slot == PlayerSlot.PLAYER_1) copy(player1 = state) else copy(player2 = state)

    fun activeShotModifier(): ShotKnockbackModifier = when {
        player1.isShotCharged && player1.activeKnockbackMultiplier > 1.001f ->
            ShotKnockbackModifier(PlayerSlot.PLAYER_1, player1.activeKnockbackMultiplier)
        player2.isShotCharged && player2.activeKnockbackMultiplier > 1.001f ->
            ShotKnockbackModifier(PlayerSlot.PLAYER_2, player2.activeKnockbackMultiplier)
        else -> ShotKnockbackModifier.NONE
    }

    val isAnyShotCharged: Boolean
        get() = player1.isShotCharged || player2.isShotCharged
}

/**
 * Pure, deterministic state machine governing ability eligibility, pre-flick activation,
 * consumption on valid launch, preservation on cancelled aim, single-collision boost clearance,
 * persistence across rounds, and reset on new matches.
 */
object AbilityManager {

    fun createForMatch(
        player1PenId: String,
        player2PenId: String? = null
    ): MatchAbilityState {
        return MatchAbilityState(
            player1 = createPlayerState(player1PenId),
            player2 = createPlayerState(player2PenId)
        )
    }

    private fun createPlayerState(penId: String?): PlayerAbilityState {
        val ability = AbilityRegistry.abilityForPen(penId) ?: return PlayerAbilityState()
        return PlayerAbilityState(
            abilityId = ability.id,
            maxUsesPerMatch = ability.maxUsesPerMatch,
            remainingUses = ability.maxUsesPerMatch,
            isArmed = false,
            isShotCharged = false,
            activeKnockbackMultiplier = 1.0f
        )
    }

    fun canActivate(
        state: GameState,
        slot: PlayerSlot,
        allowCpu: Boolean = false
    ): Boolean {
        if (state.isPaused) return false
        if (state.match.phase != MatchPhase.READY_FOR_FLICK) return false
        if (state.match.currentTurn != slot) return false
        if (state.pen1.isMoving || state.pen2.isMoving) return false
        if (!allowCpu && (state.match.isCpuTurn || state.isCpuBusy)) return false
        return state.abilities.forSlot(slot).canActivate
    }

    /**
     * Arms the active player's special ability before launching a flick.
     * Prevents duplicate activation and rejects invalid phases, pause, movement, or unauthorized turns.
     */
    fun activate(
        state: GameState,
        slot: PlayerSlot,
        allowCpu: Boolean = false
    ): GameState {
        if (!canActivate(state, slot, allowCpu = allowCpu)) return state
        val currentSlotState = state.abilities.forSlot(slot)
        val ability = currentSlotState.ability ?: return state

        val armed = currentSlotState.copy(
            isArmed = true,
            isShotCharged = false,
            activeKnockbackMultiplier = ability.knockbackMultiplier
        )
        return state.copy(abilities = state.abilities.withSlot(slot, armed))
    }

    /**
     * Consumes one match use ONLY when a valid flick is actually executed.
     * Moves the ability from Armed -> ShotCharged so the relevant collision receives the modifier.
     */
    fun onValidFlickLaunched(
        abilities: MatchAbilityState,
        slot: PlayerSlot
    ): MatchAbilityState {
        val current = abilities.forSlot(slot)
        if (!current.isArmed || current.remainingUses <= 0) {
            return abilities
        }
        val ability = current.ability
        val updated = current.copy(
            remainingUses = (current.remainingUses - 1).coerceAtLeast(0),
            isArmed = false,
            isShotCharged = true,
            activeKnockbackMultiplier = ability?.knockbackMultiplier ?: 1.0f
        )
        return abilities.withSlot(slot, updated)
    }

    /**
     * Aim cancellation (drag below threshold or pointer cancel) NEVER consumes ability uses.
     * Preserves remaining uses and armed readiness.
     */
    fun onAimCancelled(
        abilities: MatchAbilityState,
        @Suppress("UNUSED_PARAMETER") slot: PlayerSlot
    ): MatchAbilityState = abilities

    /**
     * Clears the shot charge immediately after the boosted collision occurs so unrelated
     * follow-up collisions within the same turn or match remain standard 1x.
     */
    fun onBoostedCollisionApplied(
        abilities: MatchAbilityState,
        attackerSlot: PlayerSlot
    ): MatchAbilityState {
        val current = abilities.forSlot(attackerSlot)
        if (!current.isShotCharged) return abilities
        return abilities.withSlot(
            attackerSlot,
            current.copy(
                isShotCharged = false,
                activeKnockbackMultiplier = 1.0f
            )
        )
    }

    /**
     * Clears any unspent in-flight shot charge once a flick settles (e.g. if the shot missed).
     */
    fun onTurnSettled(abilities: MatchAbilityState): MatchAbilityState {
        return abilities.copy(
            player1 = abilities.player1.copy(isShotCharged = false, activeKnockbackMultiplier = 1.0f),
            player2 = abilities.player2.copy(isShotCharged = false, activeKnockbackMultiplier = 1.0f)
        )
    }

    /**
     * Preserves remainingUses across rounds within the SAME match (does NOT reset availability),
     * while safely clearing any armed or in-flight state from the finished round.
     */
    fun onRoundRestarted(abilities: MatchAbilityState): MatchAbilityState {
        return abilities.copy(
            player1 = abilities.player1.copy(
                isArmed = false,
                isShotCharged = false,
                activeKnockbackMultiplier = 1.0f
            ),
            player2 = abilities.player2.copy(
                isArmed = false,
                isShotCharged = false,
                activeKnockbackMultiplier = 1.0f
            )
        )
    }
}
