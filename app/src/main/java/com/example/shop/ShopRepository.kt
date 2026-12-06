package com.example.shop

/**
 * Coordinates pen & theme catalogs with local ShopPersistence while guaranteeing sanitized state.
 */
class ShopRepository(
    val penCatalog: PenCatalog = PenCatalog(),
    val themeCatalog: ThemeCatalog = ThemeCatalog(),
    private var persistence: ShopPersistence = InMemoryShopPersistence()
) {
    private var cachedCollection: PenCollection = persistence.loadCollection().sanitized(penCatalog, themeCatalog)

    fun attachPersistence(newPersistence: ShopPersistence): PenCollection {
        persistence = newPersistence
        cachedCollection = persistence.loadCollection().sanitized(penCatalog, themeCatalog)
        persistence.saveCollection(cachedCollection)
        return cachedCollection
    }

    fun getCollection(): PenCollection = cachedCollection

    fun markPenOwned(penId: String): PenCollection {
        val updated = cachedCollection
            .copy(ownedPenIds = cachedCollection.ownedPenIds + penId)
            .sanitized(penCatalog, themeCatalog)
        cachedCollection = updated
        persistence.saveCollection(updated)
        return updated
    }

    fun equipPen(penId: String): PenCollection {
        if (!cachedCollection.isPenOwned(penId)) return cachedCollection
        val updated = cachedCollection
            .copy(equippedPenId = penId)
            .sanitized(penCatalog, themeCatalog)
        cachedCollection = updated
        persistence.saveCollection(updated)
        return updated
    }

    fun markThemeOwned(themeId: String): PenCollection {
        val updated = cachedCollection
            .copy(ownedThemeIds = cachedCollection.ownedThemeIds + themeId)
            .sanitized(penCatalog, themeCatalog)
        cachedCollection = updated
        persistence.saveCollection(updated)
        return updated
    }

    fun equipTheme(themeId: String): PenCollection {
        if (!cachedCollection.isThemeOwned(themeId)) return cachedCollection
        val updated = cachedCollection
            .copy(equippedThemeId = themeId)
            .sanitized(penCatalog, themeCatalog)
        cachedCollection = updated
        persistence.saveCollection(updated)
        return updated
    }
}

/**
 * Minimal contract connecting PurchaseManager to the single source-of-truth wallet in PenFightViewModel.
 */
interface WalletTransactionGateway {
    fun currentBalance(): Int
    fun deductExactCoins(amount: Int): WalletDeductionOutcome
}

data class WalletDeductionOutcome(
    val succeeded: Boolean,
    val previousBalance: Int,
    val remainingBalance: Int
)

sealed interface PurchaseResult {
    data class Success(
        val itemId: String,
        val pricePaid: Int,
        val previousBalance: Int,
        val remainingBalance: Int,
        val updatedCollection: PenCollection
    ) : PurchaseResult

    data class AlreadyOwned(val itemId: String) : PurchaseResult
    data class InsufficientCoins(val requiredCoins: Int, val availableCoins: Int) : PurchaseResult
    data class InvalidItem(val itemId: String) : PurchaseResult
    data object PurchaseInProgress : PurchaseResult
}

/**
 * Atomic, re-validated virtual-coin purchase manager preventing duplicate purchases,
 * negative balances, stale UI races, and double-tap deductions.
 */
class PurchaseManager(
    private val repository: ShopRepository
) {
    private val lock = Any()
    private var inFlight = false

    fun purchasePen(
        penId: String,
        wallet: WalletTransactionGateway
    ): PurchaseResult = synchronized(lock) {
        if (inFlight) return PurchaseResult.PurchaseInProgress
        inFlight = true
        try {
            val item = repository.penCatalog.findById(penId)
                ?: return PurchaseResult.InvalidItem(penId)

            val collection = repository.getCollection()
            if (collection.isPenOwned(penId)) {
                return PurchaseResult.AlreadyOwned(penId)
            }

            val price = item.priceCoins.coerceAtLeast(0)
            val available = wallet.currentBalance().coerceAtLeast(0)
            if (available < price) {
                return PurchaseResult.InsufficientCoins(requiredCoins = price, availableCoins = available)
            }

            val deduction = wallet.deductExactCoins(price)
            if (!deduction.succeeded) {
                return PurchaseResult.InsufficientCoins(requiredCoins = price, availableCoins = deduction.previousBalance)
            }

            val updatedCollection = repository.markPenOwned(penId)
            PurchaseResult.Success(
                itemId = penId,
                pricePaid = price,
                previousBalance = deduction.previousBalance,
                remainingBalance = deduction.remainingBalance,
                updatedCollection = updatedCollection
            )
        } finally {
            inFlight = false
        }
    }

    fun purchaseTheme(
        themeId: String,
        wallet: WalletTransactionGateway
    ): PurchaseResult = synchronized(lock) {
        if (inFlight) return PurchaseResult.PurchaseInProgress
        inFlight = true
        try {
            val theme = repository.themeCatalog.findById(themeId)
                ?: return PurchaseResult.InvalidItem(themeId)

            val collection = repository.getCollection()
            if (collection.isThemeOwned(themeId)) {
                return PurchaseResult.AlreadyOwned(themeId)
            }

            val price = theme.priceCoins.coerceAtLeast(0)
            val available = wallet.currentBalance().coerceAtLeast(0)
            if (available < price) {
                return PurchaseResult.InsufficientCoins(requiredCoins = price, availableCoins = available)
            }

            val deduction = wallet.deductExactCoins(price)
            if (!deduction.succeeded) {
                return PurchaseResult.InsufficientCoins(requiredCoins = price, availableCoins = deduction.previousBalance)
            }

            val updatedCollection = repository.markThemeOwned(themeId)
            PurchaseResult.Success(
                itemId = themeId,
                pricePaid = price,
                previousBalance = deduction.previousBalance,
                remainingBalance = deduction.remainingBalance,
                updatedCollection = updatedCollection
            )
        } finally {
            inFlight = false
        }
    }
}
