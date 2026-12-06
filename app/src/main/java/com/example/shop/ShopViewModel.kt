package com.example.shop

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ShopTab {
    PENS,
    THEMES
}

sealed interface PendingPurchaseTarget {
    val itemId: String
    val priceCoins: Int

    data class Pen(val item: PenItem) : PendingPurchaseTarget {
        override val itemId: String = item.id
        override val priceCoins: Int = item.priceCoins
    }

    data class Theme(val theme: DeskTheme) : PendingPurchaseTarget {
        override val itemId: String = theme.id
        override val priceCoins: Int = theme.priceCoins
    }
}

data class PurchaseSuccessEvent(
    val itemId: String,
    val itemNameEn: String,
    val itemNameBn: String,
    val pricePaid: Int,
    val isTheme: Boolean,
    val nonce: Long
)

data class ShopUiState(
    val selectedTab: ShopTab = ShopTab.PENS,
    val selectedRarityFilter: PenRarityFilter = PenRarityFilter.ALL,
    val collection: PenCollection = PenCollection(),
    val pens: List<PenItem> = PenCatalog.defaultItems(),
    val themes: List<DeskTheme> = ThemeCatalog.defaultThemes(),
    val pendingPurchase: PendingPurchaseTarget? = null,
    val isPurchasing: Boolean = false,
    val lastError: ShopPurchaseError? = null,
    val successEvent: PurchaseSuccessEvent? = null
) {
    fun filteredPens(): List<PenItem> = pens.filter { selectedRarityFilter.matches(it.rarity) }

    fun findPen(penId: String): PenItem? = pens.firstOrNull { it.id == penId }

    fun equippedPen(): PenItem =
        pens.firstOrNull { it.id == collection.equippedPenId } ?: pens.first()

    fun equippedTheme(): DeskTheme =
        themes.firstOrNull { it.id == collection.equippedThemeId } ?: themes.first()
}

enum class ShopPurchaseError {
    INSUFFICIENT_COINS,
    ALREADY_OWNED,
    INVALID_ITEM
}

class ShopViewModel(
    private val repository: ShopRepository = ShopRepository()
) : ViewModel() {

    private val purchaseManager = PurchaseManager(repository)
    private val confirmLock = Any()
    private var persistenceAttached = false
    private var successNonceCounter = 0L

    private val _uiState = MutableStateFlow(
        ShopUiState(
            collection = repository.getCollection(),
            pens = repository.penCatalog.items,
            themes = repository.themeCatalog.themes
        )
    )
    val uiState: StateFlow<ShopUiState> = _uiState.asStateFlow()

    /**
     * Attaches Android SharedPreferences shop persistence once at startup so owned & equipped
     * pens and desk themes survive app restarts and navigation.
     */
    fun attachPersistence(persistence: ShopPersistence) {
        if (persistenceAttached) return
        persistenceAttached = true
        val loaded = repository.attachPersistence(persistence)
        _uiState.update { it.copy(collection = loaded) }
    }

    fun selectTab(tab: ShopTab) {
        _uiState.update { it.copy(selectedTab = tab, lastError = null) }
    }

    fun selectRarityFilter(filter: PenRarityFilter) {
        _uiState.update { it.copy(selectedRarityFilter = filter) }
    }

    fun openPenPurchaseConfirmation(penId: String) {
        val state = _uiState.value
        val pen = repository.penCatalog.findById(penId) ?: return
        if (state.collection.isPenOwned(penId)) return
        _uiState.update {
            it.copy(
                pendingPurchase = PendingPurchaseTarget.Pen(pen),
                lastError = null
            )
        }
    }

    fun openThemePurchaseConfirmation(themeId: String) {
        val state = _uiState.value
        val theme = repository.themeCatalog.findById(themeId) ?: return
        if (state.collection.isThemeOwned(themeId)) return
        _uiState.update {
            it.copy(
                pendingPurchase = PendingPurchaseTarget.Theme(theme),
                lastError = null
            )
        }
    }

    fun dismissPurchaseConfirmation() {
        if (_uiState.value.isPurchasing) return
        _uiState.update { it.copy(pendingPurchase = null, lastError = null) }
    }

    /**
     * Confirms the currently staged purchase target using the single source-of-truth wallet.
     * Double-tap and race-condition protected via synchronized lock + in-flight guard.
     */
    fun confirmPendingPurchase(wallet: WalletTransactionGateway): PurchaseResult {
        val target = synchronized(confirmLock) {
            val current = _uiState.value
            val pending = current.pendingPurchase
            if (current.isPurchasing) {
                return PurchaseResult.PurchaseInProgress
            }
            if (pending == null) {
                return PurchaseResult.InvalidItem("")
            }
            _uiState.update { it.copy(isPurchasing = true, lastError = null) }
            pending
        }

        val result = when (target) {
            is PendingPurchaseTarget.Pen -> purchaseManager.purchasePen(target.item.id, wallet)
            is PendingPurchaseTarget.Theme -> purchaseManager.purchaseTheme(target.theme.id, wallet)
        }

        when (result) {
            is PurchaseResult.Success -> {
                successNonceCounter += 1L
                val event = when (target) {
                    is PendingPurchaseTarget.Pen -> PurchaseSuccessEvent(
                        itemId = target.item.id,
                        itemNameEn = target.item.nameEn,
                        itemNameBn = target.item.nameBn,
                        pricePaid = result.pricePaid,
                        isTheme = false,
                        nonce = successNonceCounter
                    )
                    is PendingPurchaseTarget.Theme -> PurchaseSuccessEvent(
                        itemId = target.theme.id,
                        itemNameEn = target.theme.nameEn,
                        itemNameBn = target.theme.nameBn,
                        pricePaid = result.pricePaid,
                        isTheme = true,
                        nonce = successNonceCounter
                    )
                }
                _uiState.update {
                    it.copy(
                        collection = result.updatedCollection,
                        pendingPurchase = null,
                        isPurchasing = false,
                        lastError = null,
                        successEvent = event
                    )
                }
            }

            is PurchaseResult.InsufficientCoins -> {
                _uiState.update {
                    it.copy(
                        isPurchasing = false,
                        lastError = ShopPurchaseError.INSUFFICIENT_COINS
                    )
                }
            }

            is PurchaseResult.AlreadyOwned -> {
                _uiState.update {
                    it.copy(
                        collection = repository.getCollection(),
                        pendingPurchase = null,
                        isPurchasing = false,
                        lastError = ShopPurchaseError.ALREADY_OWNED
                    )
                }
            }

            is PurchaseResult.InvalidItem -> {
                _uiState.update {
                    it.copy(
                        pendingPurchase = null,
                        isPurchasing = false,
                        lastError = ShopPurchaseError.INVALID_ITEM
                    )
                }
            }

            PurchaseResult.PurchaseInProgress -> {
                _uiState.update { it.copy(isPurchasing = false) }
            }
        }

        return result
    }

    /**
     * Direct purchase helper (used by automated tests or quick confirmation paths).
     */
    fun purchasePenDirect(penId: String, wallet: WalletTransactionGateway): PurchaseResult {
        val result = purchaseManager.purchasePen(penId, wallet)
        if (result is PurchaseResult.Success) {
            _uiState.update { it.copy(collection = result.updatedCollection) }
        }
        return result
    }

    fun purchaseThemeDirect(themeId: String, wallet: WalletTransactionGateway): PurchaseResult {
        val result = purchaseManager.purchaseTheme(themeId, wallet)
        if (result is PurchaseResult.Success) {
            _uiState.update { it.copy(collection = result.updatedCollection) }
        }
        return result
    }

    fun equipPen(penId: String): Boolean {
        val current = _uiState.value.collection
        if (!current.isPenOwned(penId)) return false
        val updated = repository.equipPen(penId)
        _uiState.update { it.copy(collection = updated) }
        return updated.isPenEquipped(penId)
    }

    fun equipTheme(themeId: String): Boolean {
        val current = _uiState.value.collection
        if (!current.isThemeOwned(themeId)) return false
        val updated = repository.equipTheme(themeId)
        _uiState.update { it.copy(collection = updated) }
        return updated.isThemeEquipped(themeId)
    }

    fun dismissSuccessBanner() {
        _uiState.update { it.copy(successEvent = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(lastError = null) }
    }
}
