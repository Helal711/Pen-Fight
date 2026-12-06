package com.example.game.result

/**
 * Result of attempting to credit a completed match reward to the wallet.
 */
data class RewardClaimOutcome(
    val wasClaimedNow: Boolean,
    val coinsAdded: Int,
    val previousBalance: Int,
    val updatedBalance: Int
)

/**
 * Enforces single-claim integrity per unique matchId and guards against invalid,
 * restarted/unfinished, duplicate, or negative wallet updates.
 */
class RewardClaimManager(
    private val persistence: WalletPersistence = InMemoryWalletPersistence()
) {
    private val claimedMatchIds: MutableSet<String> = persistence.loadClaimedMatchIds().toMutableSet()

    fun loadInitialBalance(defaultBalance: Int = WalletPersistence.DEFAULT_INITIAL_COINS): Int {
        return persistence.loadCoinBalance(defaultBalance).coerceAtLeast(0)
    }

    fun isMatchClaimed(matchId: String): Boolean = matchId in claimedMatchIds

    fun tryClaim(
        matchId: String,
        rewardCoins: Int,
        currentBalance: Int,
        isMatchCompleted: Boolean
    ): RewardClaimOutcome {
        val safeBalance = currentBalance.coerceAtLeast(0)

        if (!isMatchCompleted || matchId.isBlank() || matchId in claimedMatchIds) {
            return RewardClaimOutcome(
                wasClaimedNow = false,
                coinsAdded = 0,
                previousBalance = safeBalance,
                updatedBalance = safeBalance
            )
        }

        val safeCoins = rewardCoins.coerceAtLeast(0)
        val updatedBalance = (safeBalance + safeCoins).coerceAtLeast(0)

        claimedMatchIds.add(matchId)
        persistence.saveClaimedMatchIds(claimedMatchIds)
        persistence.saveCoinBalance(updatedBalance)

        return RewardClaimOutcome(
            wasClaimedNow = true,
            coinsAdded = safeCoins,
            previousBalance = safeBalance,
            updatedBalance = updatedBalance
        )
    }
}
