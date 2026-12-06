package com.example.game.result

import android.content.Context

/**
 * Lightweight local persistence contract for the coin wallet and claimed match IDs.
 * Keeps persistence decoupled from cloud services and trivial to test in JVM unit tests.
 */
interface WalletPersistence {
    fun loadCoinBalance(defaultBalance: Int = DEFAULT_INITIAL_COINS): Int
    fun saveCoinBalance(balance: Int)
    fun loadClaimedMatchIds(): Set<String>
    fun saveClaimedMatchIds(matchIds: Set<String>)

    companion object {
        const val DEFAULT_INITIAL_COINS = 250
    }
}

/**
 * In-memory implementation used in JVM unit tests and as a safe fallback.
 */
class InMemoryWalletPersistence(
    initialBalance: Int = WalletPersistence.DEFAULT_INITIAL_COINS
) : WalletPersistence {
    private var balance: Int = initialBalance.coerceAtLeast(0)
    private val claimedIds = linkedSetOf<String>()

    override fun loadCoinBalance(defaultBalance: Int): Int = balance

    override fun saveCoinBalance(balance: Int) {
        this.balance = balance.coerceAtLeast(0)
    }

    override fun loadClaimedMatchIds(): Set<String> = claimedIds.toSet()

    override fun saveClaimedMatchIds(matchIds: Set<String>) {
        claimedIds.clear()
        claimedIds.addAll(matchIds)
    }
}

/**
 * Lightweight SharedPreferences persistence for Android devices.
 */
class SharedPreferencesWalletPersistence(
    context: Context
) : WalletPersistence {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun loadCoinBalance(defaultBalance: Int): Int {
        return prefs.getInt(KEY_COIN_BALANCE, defaultBalance).coerceAtLeast(0)
    }

    override fun saveCoinBalance(balance: Int) {
        prefs.edit()
            .putInt(KEY_COIN_BALANCE, balance.coerceAtLeast(0))
            .apply()
    }

    override fun loadClaimedMatchIds(): Set<String> {
        return prefs.getStringSet(KEY_CLAIMED_MATCH_IDS, emptySet())
            ?.toSet()
            .orEmpty()
    }

    override fun saveClaimedMatchIds(matchIds: Set<String>) {
        // Retain the most recent IDs to prevent unbounded growth in SharedPreferences
        val bounded = if (matchIds.size > MAX_PERSISTED_IDS) {
            matchIds.toList().takeLast(MAX_PERSISTED_IDS).toSet()
        } else {
            matchIds.toSet()
        }
        prefs.edit()
            .putStringSet(KEY_CLAIMED_MATCH_IDS, bounded)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "pen_fight_wallet_prefs"
        private const val KEY_COIN_BALANCE = "coin_balance"
        private const val KEY_CLAIMED_MATCH_IDS = "claimed_match_ids"
        private const val MAX_PERSISTED_IDS = 200
    }
}
