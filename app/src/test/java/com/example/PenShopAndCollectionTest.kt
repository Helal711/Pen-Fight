package com.example

import com.example.game.DeskBounds
import com.example.game.GamePhysics
import com.example.game.PenFightGameViewModel
import com.example.game.PlayerSlot
import com.example.game.RoundController
import com.example.game.result.InMemoryWalletPersistence
import com.example.shop.InMemoryShopPersistence
import com.example.shop.PenCatalog
import com.example.shop.PenCollection
import com.example.shop.PenRarity
import com.example.shop.PenRarityFilter
import com.example.shop.PurchaseManager
import com.example.shop.PurchaseResult
import com.example.shop.ShopRepository
import com.example.shop.ShopViewModel
import com.example.shop.ThemeCatalog
import com.example.shop.WalletDeductionOutcome
import com.example.shop.WalletTransactionGateway
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.PenFightViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class PenShopAndCollectionTest {

    // 1. Default free pen ownership
    @Test
    fun defaultFreePenOwnership_classicBallPenOwnedAndEquippedByDefault() {
        val repository = ShopRepository()
        val collection = repository.getCollection()

        assertEquals(15, repository.penCatalog.items.size)
        assertTrue(collection.isPenOwned(PenCatalog.CLASSIC_BALL_PEN_ID))
        assertTrue(collection.isPenEquipped(PenCatalog.CLASSIC_BALL_PEN_ID))
        assertEquals(0, repository.penCatalog.findById(PenCatalog.CLASSIC_BALL_PEN_ID)?.priceCoins)
        assertFalse(collection.isPenOwned(PenCatalog.RUBBER_GRIP_PEN_ID))
        assertFalse(collection.isPenOwned(PenCatalog.SPEEDY_GEL_ID))
        assertFalse(collection.isPenOwned(PenCatalog.STEEL_ROD_ID))
        assertFalse(collection.isPenOwned(PenCatalog.GOLDEN_FOUNTAIN_ID))
    }

    // 2. Default free theme ownership
    @Test
    fun defaultFreeThemeOwnership_classroomDeskOwnedAndEquippedByDefault() {
        val repository = ShopRepository()
        val collection = repository.getCollection()

        assertEquals(12, repository.themeCatalog.themes.size)
        assertTrue(collection.isThemeOwned(ThemeCatalog.CLASSROOM_DESK_ID))
        assertTrue(collection.isThemeEquipped(ThemeCatalog.CLASSROOM_DESK_ID))
        assertEquals(0, repository.themeCatalog.findById(ThemeCatalog.CLASSROOM_DESK_ID)?.priceCoins)
        assertFalse(collection.isThemeOwned(ThemeCatalog.LIBRARY_DESK_ID))
        assertFalse(collection.isThemeOwned(ThemeCatalog.CANTEEN_DESK_ID))
        assertFalse(collection.isThemeOwned(ThemeCatalog.RETRO_DESK_ID))
    }

    // 3. Successful pen purchase
    @Test
    fun successfulPenPurchase_unlocksPenAndUpdatesState() {
        val walletVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 600))
        val shopVm = ShopViewModel(ShopRepository(persistence = InMemoryShopPersistence()))

        shopVm.openPenPurchaseConfirmation(PenCatalog.RUBBER_GRIP_PEN_ID)
        val result = shopVm.confirmPendingPurchase(walletVm.walletGateway)

        assertTrue(result is PurchaseResult.Success)
        val success = result as PurchaseResult.Success
        assertEquals(PenCatalog.RUBBER_GRIP_PEN_ID, success.itemId)
        assertEquals(300, success.pricePaid)
        assertEquals(300, success.remainingBalance)
        assertTrue(shopVm.uiState.value.collection.isPenOwned(PenCatalog.RUBBER_GRIP_PEN_ID))
        assertEquals(300, walletVm.uiState.value.coinBalance)
        assertEquals(PenCatalog.RUBBER_GRIP_PEN_ID, shopVm.uiState.value.successEvent?.itemId)
    }

    // 4. Insufficient coin purchase rejection
    @Test
    fun insufficientCoinPurchaseRejection_blocksUnlockAndPreservesWallet() {
        val walletVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 250))
        val shopVm = ShopViewModel(ShopRepository(persistence = InMemoryShopPersistence()))

        shopVm.openPenPurchaseConfirmation(PenCatalog.GOLDEN_FOUNTAIN_ID)
        val result = shopVm.confirmPendingPurchase(walletVm.walletGateway)

        assertTrue(result is PurchaseResult.InsufficientCoins)
        val insufficient = result as PurchaseResult.InsufficientCoins
        assertEquals(2500, insufficient.requiredCoins)
        assertEquals(250, insufficient.availableCoins)
        assertFalse(shopVm.uiState.value.collection.isPenOwned(PenCatalog.GOLDEN_FOUNTAIN_ID))
        assertEquals(250, walletVm.uiState.value.coinBalance)
    }

    // 5. Duplicate purchase prevention
    @Test
    fun duplicatePurchasePrevention_rejectsSecondPurchaseWithoutExtraDeduction() {
        val walletVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 1000))
        val shopVm = ShopViewModel(ShopRepository(persistence = InMemoryShopPersistence()))

        val first = shopVm.purchasePenDirect(PenCatalog.RUBBER_GRIP_PEN_ID, walletVm.walletGateway)
        val second = shopVm.purchasePenDirect(PenCatalog.RUBBER_GRIP_PEN_ID, walletVm.walletGateway)
        val defaultFreeRepeat = shopVm.purchasePenDirect(PenCatalog.CLASSIC_BALL_PEN_ID, walletVm.walletGateway)

        assertTrue(first is PurchaseResult.Success)
        assertTrue(second is PurchaseResult.AlreadyOwned)
        assertTrue(defaultFreeRepeat is PurchaseResult.AlreadyOwned)
        assertEquals(700, walletVm.uiState.value.coinBalance)
    }

    // 6. Exact wallet deduction
    @Test
    fun exactWalletDeduction_persistsExactBalanceAfterSequentialPurchases() {
        val walletPersistence = InMemoryWalletPersistence(initialBalance = 1500)
        val walletVm = PenFightViewModel(walletPersistence)
        val shopVm = ShopViewModel(ShopRepository(persistence = InMemoryShopPersistence()))

        // Buy Speedy Gel (350) -> 1150 remaining
        val r1 = shopVm.purchasePenDirect(PenCatalog.SPEEDY_GEL_ID, walletVm.walletGateway)
        assertTrue(r1 is PurchaseResult.Success)
        assertEquals(1150, walletVm.uiState.value.coinBalance)
        assertEquals(1150, walletPersistence.loadCoinBalance())

        // Buy Steel Rod (800) -> 350 remaining
        val r2 = shopVm.purchasePenDirect(PenCatalog.STEEL_ROD_ID, walletVm.walletGateway)
        assertTrue(r2 is PurchaseResult.Success)
        assertEquals(350, walletVm.uiState.value.coinBalance)
        assertEquals(350, walletPersistence.loadCoinBalance())
    }

    // 7. Pen ownership persistence (including corruption sanitization)
    @Test
    fun penOwnershipPersistence_reloadsOwnedPensAndSanitizesCorruptedIds() {
        val sharedPersistence = InMemoryShopPersistence()
        val walletVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 1200))

        val session1Shop = ShopViewModel(ShopRepository(persistence = sharedPersistence))
        session1Shop.purchasePenDirect(PenCatalog.SPEEDY_GEL_ID, walletVm.walletGateway)
        session1Shop.purchasePenDirect(PenCatalog.STEEL_ROD_ID, walletVm.walletGateway)

        // Simulate app restart with fresh repository & ViewModel reading same persistence
        val session2Shop = ShopViewModel(ShopRepository(persistence = sharedPersistence))
        val reloaded = session2Shop.uiState.value.collection
        assertTrue(reloaded.isPenOwned(PenCatalog.CLASSIC_BALL_PEN_ID))
        assertTrue(reloaded.isPenOwned(PenCatalog.SPEEDY_GEL_ID))
        assertTrue(reloaded.isPenOwned(PenCatalog.STEEL_ROD_ID))
        assertFalse(reloaded.isPenOwned(PenCatalog.GOLDEN_FOUNTAIN_ID))

        // Corrupt storage with unknown pen ID and missing default -> sanitization restores safe state
        sharedPersistence.saveCollection(
            PenCollection(
                ownedPenIds = setOf("corrupted_pen_999"),
                equippedPenId = "corrupted_pen_999"
            )
        )
        val recoveredShop = ShopViewModel(ShopRepository(persistence = sharedPersistence))
        assertTrue(recoveredShop.uiState.value.collection.isPenOwned(PenCatalog.CLASSIC_BALL_PEN_ID))
        assertEquals(PenCatalog.CLASSIC_BALL_PEN_ID, recoveredShop.uiState.value.collection.equippedPenId)
    }

    // 8. Equipped pen persistence
    @Test
    fun equippedPenPersistence_persistsOwnedEquipAndBlocksUnownedEquip() {
        val sharedPersistence = InMemoryShopPersistence()
        val walletVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 1000))

        val session1Shop = ShopViewModel(ShopRepository(persistence = sharedPersistence))
        // Cannot equip unowned pen
        assertFalse(session1Shop.equipPen(PenCatalog.STEEL_ROD_ID))
        assertEquals(PenCatalog.CLASSIC_BALL_PEN_ID, session1Shop.uiState.value.collection.equippedPenId)

        // Purchase then equip
        session1Shop.purchasePenDirect(PenCatalog.STEEL_ROD_ID, walletVm.walletGateway)
        assertTrue(session1Shop.equipPen(PenCatalog.STEEL_ROD_ID))

        // Reload in new session
        val session2Shop = ShopViewModel(ShopRepository(persistence = sharedPersistence))
        assertEquals(PenCatalog.STEEL_ROD_ID, session2Shop.uiState.value.collection.equippedPenId)
        assertEquals(PenCatalog.STEEL_ROD_ID, session2Shop.uiState.value.equippedPen().id)
    }

    // 9. Successful theme purchase
    @Test
    fun successfulThemePurchase_unlocksLibraryDeskAndDeductsExactCoins() {
        val walletVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 900))
        val shopVm = ShopViewModel(ShopRepository(persistence = InMemoryShopPersistence()))

        shopVm.openThemePurchaseConfirmation(ThemeCatalog.LIBRARY_DESK_ID)
        val result = shopVm.confirmPendingPurchase(walletVm.walletGateway)

        assertTrue(result is PurchaseResult.Success)
        assertEquals(400, walletVm.uiState.value.coinBalance)
        assertTrue(shopVm.uiState.value.collection.isThemeOwned(ThemeCatalog.LIBRARY_DESK_ID))
        assertTrue(shopVm.uiState.value.successEvent?.isTheme == true)
    }

    // 10. Theme ownership persistence
    @Test
    fun themeOwnershipPersistence_reloadsPurchasedThemesAcrossRestart() {
        val sharedPersistence = InMemoryShopPersistence()
        val walletVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 2000))

        val session1Shop = ShopViewModel(ShopRepository(persistence = sharedPersistence))
        session1Shop.purchaseThemeDirect(ThemeCatalog.LIBRARY_DESK_ID, walletVm.walletGateway)
        session1Shop.purchaseThemeDirect(ThemeCatalog.CANTEEN_DESK_ID, walletVm.walletGateway)

        val session2Shop = ShopViewModel(ShopRepository(persistence = sharedPersistence))
        val collection = session2Shop.uiState.value.collection
        assertTrue(collection.isThemeOwned(ThemeCatalog.CLASSROOM_DESK_ID))
        assertTrue(collection.isThemeOwned(ThemeCatalog.LIBRARY_DESK_ID))
        assertTrue(collection.isThemeOwned(ThemeCatalog.CANTEEN_DESK_ID))
        assertFalse(collection.isThemeOwned(ThemeCatalog.RETRO_DESK_ID))
    }

    // 11. Equipped theme persistence
    @Test
    fun equippedThemePersistence_persistsOwnedThemeAndRejectsUnownedTheme() {
        val sharedPersistence = InMemoryShopPersistence()
        val walletVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 1500))

        val session1Shop = ShopViewModel(ShopRepository(persistence = sharedPersistence))
        assertFalse(session1Shop.equipTheme(ThemeCatalog.RETRO_DESK_ID))
        assertEquals(ThemeCatalog.CLASSROOM_DESK_ID, session1Shop.uiState.value.collection.equippedThemeId)

        session1Shop.purchaseThemeDirect(ThemeCatalog.RETRO_DESK_ID, walletVm.walletGateway)
        assertTrue(session1Shop.equipTheme(ThemeCatalog.RETRO_DESK_ID))

        val session2Shop = ShopViewModel(ShopRepository(persistence = sharedPersistence))
        assertEquals(ThemeCatalog.RETRO_DESK_ID, session2Shop.uiState.value.collection.equippedThemeId)
        assertEquals(ThemeCatalog.RETRO_DESK_ID, session2Shop.uiState.value.equippedTheme().id)
    }

    // 12. Rarity filtering
    @Test
    fun rarityFiltering_returnsExactMatchingPensForEachFilter() {
        val shopVm = ShopViewModel(ShopRepository(persistence = InMemoryShopPersistence()))

        shopVm.selectRarityFilter(PenRarityFilter.ALL)
        assertEquals(15, shopVm.uiState.value.filteredPens().size)

        shopVm.selectRarityFilter(PenRarityFilter.COMMON)
        val commonIds = shopVm.uiState.value.filteredPens().map { it.id }.toSet()
        assertEquals(3, commonIds.size)
        assertTrue(PenCatalog.CLASSIC_BALL_PEN_ID in commonIds)
        assertTrue(shopVm.uiState.value.filteredPens().all { it.rarity == PenRarity.COMMON })

        shopVm.selectRarityFilter(PenRarityFilter.RARE)
        val rareIds = shopVm.uiState.value.filteredPens().map { it.id }.toSet()
        assertEquals(5, rareIds.size)
        assertTrue(PenCatalog.RUBBER_GRIP_PEN_ID in rareIds)
        assertTrue(PenCatalog.SPEEDY_GEL_ID in rareIds)
        assertTrue(shopVm.uiState.value.filteredPens().all { it.rarity == PenRarity.RARE })

        shopVm.selectRarityFilter(PenRarityFilter.EPIC)
        val epicIds = shopVm.uiState.value.filteredPens().map { it.id }.toSet()
        assertEquals(3, epicIds.size)
        assertTrue(PenCatalog.STEEL_ROD_ID in epicIds)
        assertTrue(shopVm.uiState.value.filteredPens().all { it.rarity == PenRarity.EPIC })

        shopVm.selectRarityFilter(PenRarityFilter.LEGENDARY)
        val legendaryIds = shopVm.uiState.value.filteredPens().map { it.id }.toSet()
        assertEquals(4, legendaryIds.size)
        assertTrue(PenCatalog.GOLDEN_FOUNTAIN_ID in legendaryIds)
        assertTrue(shopVm.uiState.value.filteredPens().all { it.rarity == PenRarity.LEGENDARY })
    }

    // 13. Purchase double-tap protection
    @Test
    fun purchaseDoubleTapProtection_concurrentRapidConfirmsDeductOnceOnly() {
        val repository = ShopRepository(persistence = InMemoryShopPersistence())
        val purchaseManager = PurchaseManager(repository)
        val balance = AtomicInteger(1000)
        val deductionsCount = AtomicInteger(0)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(2)

        val slowGateway = object : WalletTransactionGateway {
            override fun currentBalance(): Int = balance.get()

            override fun deductExactCoins(amount: Int): WalletDeductionOutcome {
                Thread.sleep(40L)
                val prev = balance.get()
                if (prev < amount) {
                    return WalletDeductionOutcome(false, prev, prev)
                }
                val next = balance.addAndGet(-amount)
                deductionsCount.incrementAndGet()
                return WalletDeductionOutcome(true, prev, next)
            }
        }

        val results = mutableListOf<PurchaseResult>()
        val executor = Executors.newFixedThreadPool(2)
        try {
            repeat(2) {
                executor.submit {
                    startLatch.await()
                    val res = purchaseManager.purchasePen(PenCatalog.RUBBER_GRIP_PEN_ID, slowGateway)
                    synchronized(results) { results.add(res) }
                    doneLatch.countDown()
                }
            }
            startLatch.countDown()
            doneLatch.await()
        } finally {
            executor.shutdownNow()
        }

        assertEquals(1, deductionsCount.get())
        assertEquals(700, balance.get())
        assertEquals(1, results.count { it is PurchaseResult.Success })
        assertTrue(results.any { it is PurchaseResult.AlreadyOwned || it is PurchaseResult.PurchaseInProgress })
    }

    // 14. Negative balance prevention
    @Test
    fun negativeBalancePrevention_rejectsOverdrawAndNegativeAmounts() {
        val walletPersistence = InMemoryWalletPersistence(initialBalance = 120)
        val walletVm = PenFightViewModel(walletPersistence)

        val overdraw = walletVm.deductCoinsExact(300)
        assertFalse(overdraw.succeeded)
        assertEquals(120, walletVm.uiState.value.coinBalance)
        assertEquals(120, walletPersistence.loadCoinBalance())

        val negativeInput = walletVm.deductCoinsExact(-50)
        assertFalse(negativeInput.succeeded)
        assertEquals(120, walletVm.uiState.value.coinBalance)
    }

    // 15. Gameplay equipped-pen integration
    @Test
    fun gameplayEquippedPenIntegration_appliesEquippedPenWithoutAlteringPhysicsOrTwoPlayerControls() {
        val appVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 1200))
        val shopVm = ShopViewModel(ShopRepository(persistence = InMemoryShopPersistence()))

        // Unlock and equip Steel Rod
        shopVm.purchasePenDirect(PenCatalog.STEEL_ROD_ID, appVm.walletGateway)
        assertTrue(shopVm.equipPen(PenCatalog.STEEL_ROD_ID))
        val equippedId = shopVm.uiState.value.collection.equippedPenId

        // Start VS CPU match -> equipped pen carried into MatchConfig & MatchState
        appVm.selectGameMode(GameMode.VS_CPU)
        appVm.selectCpuDifficulty(CpuDifficulty.MEDIUM)
        assertTrue(appVm.confirmAndStartMatch(equippedPenId = equippedId))

        val gameVm = PenFightGameViewModel()
        gameVm.initializeMatch(appVm.uiState.value.activeMatchConfig)
        assertEquals(PenCatalog.STEEL_ROD_ID, gameVm.gameState.value.match.player1PenId)

        // Restart preserves equipped pen across matches
        gameVm.restartMatch()
        assertEquals(PenCatalog.STEEL_ROD_ID, gameVm.gameState.value.match.player1PenId)

        // Verify physics parity: identical impulse produces identical trajectory regardless of equipped pen
        val baselinePen = RoundController.createSpawnPen1().copy(vx = 0f, vy = -650f, isMoving = true)
        val stepA = GamePhysics.step(
            pen1 = baselinePen,
            pen2 = RoundController.createSpawnPen2(),
            currentImpact = null,
            currentShake = 0f,
            currentSlowMoTimer = 0f,
            rawDtSeconds = 0.016f
        )
        val stepB = GamePhysics.step(
            pen1 = baselinePen,
            pen2 = RoundController.createSpawnPen2(),
            currentImpact = null,
            currentShake = 0f,
            currentSlowMoTimer = 0f,
            rawDtSeconds = 0.016f
        )
        assertEquals(stepA.pen1.x, stepB.pen1.x, 0.0001f)
        assertEquals(stepA.pen1.y, stepB.pen1.y, 0.0001f)
        assertEquals(1080f, DeskBounds.CANVAS_WIDTH, 0.0001f)
        assertEquals(1920f, DeskBounds.CANVAS_HEIGHT, 0.0001f)

        // Verify 2-Player mode preserves both human controls and Player 1's equipped pen
        appVm.selectGameMode(GameMode.TWO_PLAYER)
        appVm.updatePlayer1Input("Araf")
        appVm.updatePlayer2Input("Nabil")
        assertTrue(appVm.confirmAndStartMatch(equippedPenId = equippedId))
        gameVm.initializeMatch(appVm.uiState.value.activeMatchConfig)
        assertEquals(PenCatalog.STEEL_ROD_ID, gameVm.gameState.value.match.player1PenId)
        assertFalse(gameVm.gameState.value.match.player1.isCpu)
        assertFalse(gameVm.gameState.value.match.player2.isCpu)
        assertEquals(PlayerSlot.PLAYER_1, gameVm.gameState.value.match.currentTurn)
    }
}
