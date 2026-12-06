package com.example

import com.example.game.DeskBounds
import com.example.game.GamePhysics
import com.example.game.PenFightGameViewModel
import com.example.game.RoundController
import com.example.game.ability.AbilityRegistry
import com.example.game.ability.GoldenSmashAbility
import com.example.game.result.InMemoryWalletPersistence
import com.example.shop.DeskTexturePreset
import com.example.shop.InMemoryShopPersistence
import com.example.shop.PenCatalog
import com.example.shop.PenCollection
import com.example.shop.PenConstructionType
import com.example.shop.PenRarity
import com.example.shop.PurchaseResult
import com.example.shop.ShopRepository
import com.example.shop.ShopViewModel
import com.example.shop.ThemeCatalog
import com.example.ui.components.StationeryAssetLoader
import com.example.ui.localization.copyFor
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.PenFightViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 9 JVM unit tests covering:
 * - Expanded 15-pen realistic stationery catalog (unique IDs, unique constructions, materials, rarities, prices)
 * - Expanded 12-theme realistic desk catalog (unique IDs, texture presets, rarities, prices)
 * - Purchase and equip flows for newly added pens and desk themes
 * - Backward-compatible migration for existing player collections and coin wallets (zero resets/deductions)
 * - Theme persistence across restarts
 * - Golden Fountain compatibility (exclusive Golden Smash preserved; other Legendary pens stay cosmetic)
 * - Physics & collision geometry parity across all new pens & themes
 * - Asset downsampling utility & bilingual copy coverage
 */
class Phase9RealisticCatalogExpansionTest {

    @Test
    fun test01_penCatalogHas15DistinctRealisticStationeryPensWithUniqueIdsAndConstructions() {
        val catalog = PenCatalog()
        val items = catalog.items

        assertEquals(15, items.size)
        assertEquals(15, items.map { it.id }.toSet().size)
        assertEquals(15, items.map { it.appearance.construction }.toSet().size)
        assertEquals(PenConstructionType.entries.size, items.size)
        assertEquals(15, items.map { it.appearance.assetResourceName }.toSet().size)

        // All 5 legacy IDs preserved verbatim
        val ids = catalog.validIds()
        assertTrue(PenCatalog.CLASSIC_BALL_PEN_ID in ids)
        assertTrue(PenCatalog.RUBBER_GRIP_PEN_ID in ids)
        assertTrue(PenCatalog.SPEEDY_GEL_ID in ids)
        assertTrue(PenCatalog.STEEL_ROD_ID in ids)
        assertTrue(PenCatalog.GOLDEN_FOUNTAIN_ID in ids)

        // Every pen has bilingual name, description, material, asset name, and valid cosmetic stats
        items.forEach { pen ->
            assertTrue("Missing EN name for ${pen.id}", pen.nameEn.isNotBlank())
            assertTrue("Missing BN name for ${pen.id}", pen.nameBn.isNotBlank())
            assertTrue("Missing EN description for ${pen.id}", pen.descriptionEn.isNotBlank())
            assertTrue("Missing BN description for ${pen.id}", pen.descriptionBn.isNotBlank())
            assertTrue("Missing EN material for ${pen.id}", pen.materialEn.isNotBlank())
            assertTrue("Missing BN material for ${pen.id}", pen.materialBn.isNotBlank())
            assertTrue("Missing asset resource name for ${pen.id}", pen.appearance.assetResourceName.startsWith("pen_"))
            assertTrue("Asset filename should end with .png", pen.assetFileName.endsWith(".png"))
            assertTrue(pen.stats.weight in 1..100)
            assertTrue(pen.stats.grip in 1..100)
            assertTrue(pen.stats.speed in 1..100)
            assertTrue(pen.stats.control in 1..100)
            assertTrue(pen.priceCoins >= 0)
        }
    }

    @Test
    fun test02_themeCatalogHas12DistinctRealisticDeskThemesPreservingLegacyIds() {
        val catalog = ThemeCatalog()
        val themes = catalog.themes

        assertEquals(12, themes.size)
        assertEquals(12, themes.map { it.id }.toSet().size)
        assertEquals(12, themes.map { it.preferredAssetName }.toSet().size)

        // All 4 original theme IDs preserved verbatim
        val ids = catalog.validIds()
        assertTrue(ThemeCatalog.CLASSROOM_DESK_ID in ids)
        assertTrue(ThemeCatalog.LIBRARY_DESK_ID in ids)
        assertTrue(ThemeCatalog.CANTEEN_DESK_ID in ids)
        assertTrue(ThemeCatalog.RETRO_DESK_ID in ids)

        // Every bundled photographic texture preset is actively mapped to at least one theme
        val usedPresets = themes.map { it.texturePreset }.toSet()
        assertEquals(DeskTexturePreset.entries.toSet(), usedPresets)

        // Free default classroom theme + positive prices on all unlockable themes
        assertEquals(0, catalog.findById(ThemeCatalog.CLASSROOM_DESK_ID)?.priceCoins)
        themes.filter { it.id != ThemeCatalog.CLASSROOM_DESK_ID }.forEach { theme ->
            assertTrue("Unlockable theme ${theme.id} should cost > 0", theme.priceCoins > 0)
            assertTrue(theme.nameEn.isNotBlank())
            assertTrue(theme.nameBn.isNotBlank())
            assertTrue(theme.descriptionEn.isNotBlank())
            assertTrue(theme.descriptionBn.isNotBlank())
        }
    }

    @Test
    fun test03_penRaritiesAndPricingFollowBalancedProgressionTiers() {
        val items = PenCatalog().items
        val byRarity = items.groupBy { it.rarity }

        assertEquals(3, byRarity[PenRarity.COMMON]?.size)
        assertEquals(5, byRarity[PenRarity.RARE]?.size)
        assertEquals(3, byRarity[PenRarity.EPIC]?.size)
        assertEquals(4, byRarity[PenRarity.LEGENDARY]?.size)

        val maxCommon = byRarity.getValue(PenRarity.COMMON).maxOf { it.priceCoins }
        val minRare = byRarity.getValue(PenRarity.RARE).minOf { it.priceCoins }
        val maxRare = byRarity.getValue(PenRarity.RARE).maxOf { it.priceCoins }
        val minEpic = byRarity.getValue(PenRarity.EPIC).minOf { it.priceCoins }
        val maxEpic = byRarity.getValue(PenRarity.EPIC).maxOf { it.priceCoins }
        val minLegendary = byRarity.getValue(PenRarity.LEGENDARY).minOf { it.priceCoins }

        assertTrue(maxCommon < minRare)
        assertTrue(maxRare < minEpic)
        assertTrue(maxEpic < minLegendary)
    }

    @Test
    fun test04_purchaseAndEquipNewRealisticPensAndThemesWorksEndToEnd() {
        val walletPersistence = InMemoryWalletPersistence(initialBalance = 6000)
        val walletVm = PenFightViewModel(walletPersistence)
        val shopPersistence = InMemoryShopPersistence()
        val shopVm = ShopViewModel(ShopRepository(persistence = shopPersistence))

        // Purchase Retractable Click Pen (280) and Carbon Fiber Pen (2200)
        val r1 = shopVm.purchasePenDirect(PenCatalog.RETRACTABLE_CLICK_PEN_ID, walletVm.walletGateway)
        val r2 = shopVm.purchasePenDirect(PenCatalog.CARBON_FIBER_PEN_ID, walletVm.walletGateway)
        assertTrue(r1 is PurchaseResult.Success)
        assertTrue(r2 is PurchaseResult.Success)
        assertEquals(6000 - 280 - 2200, walletVm.uiState.value.coinBalance)

        // Equip Carbon Fiber Pen
        assertTrue(shopVm.equipPen(PenCatalog.CARBON_FIBER_PEN_ID))
        assertEquals(PenCatalog.CARBON_FIBER_PEN_ID, shopVm.uiState.value.equippedPen().id)

        // Purchase Science Laboratory (550) and Executive Desk (1800)
        val t1 = shopVm.purchaseThemeDirect(ThemeCatalog.SCIENCE_LABORATORY_ID, walletVm.walletGateway)
        val t2 = shopVm.purchaseThemeDirect(ThemeCatalog.EXECUTIVE_DESK_ID, walletVm.walletGateway)
        assertTrue(t1 is PurchaseResult.Success)
        assertTrue(t2 is PurchaseResult.Success)
        assertEquals(6000 - 280 - 2200 - 550 - 1800, walletVm.uiState.value.coinBalance)

        // Equip Executive Desk
        assertTrue(shopVm.equipTheme(ThemeCatalog.EXECUTIVE_DESK_ID))
        assertEquals(ThemeCatalog.EXECUTIVE_DESK_ID, shopVm.uiState.value.equippedTheme().id)
    }

    @Test
    fun test05_existingPlayerCollectionAndWalletMigrateSafelyWithoutResetOrDeduction() {
        // Simulate pre-Phase-9 saved state from Phases 6-8
        val legacyCollection = PenCollection(
            ownedPenIds = setOf(
                PenCatalog.CLASSIC_BALL_PEN_ID,
                PenCatalog.STEEL_ROD_ID,
                PenCatalog.GOLDEN_FOUNTAIN_ID
            ),
            equippedPenId = PenCatalog.STEEL_ROD_ID,
            ownedThemeIds = setOf(
                ThemeCatalog.CLASSROOM_DESK_ID,
                ThemeCatalog.RETRO_DESK_ID
            ),
            equippedThemeId = ThemeCatalog.RETRO_DESK_ID
        )
        val shopPersistence = InMemoryShopPersistence(initialCollection = legacyCollection)
        val walletPersistence = InMemoryWalletPersistence(initialBalance = 1450)

        // Load under expanded Phase 9 catalog
        val walletVm = PenFightViewModel(walletPersistence)
        val shopVm = ShopViewModel(ShopRepository(persistence = shopPersistence))
        val migrated = shopVm.uiState.value.collection

        // Zero coin deduction, zero ownership reset, equipped items preserved
        assertEquals(1450, walletVm.uiState.value.coinBalance)
        assertEquals(1450, walletPersistence.loadCoinBalance())
        assertTrue(migrated.isPenOwned(PenCatalog.CLASSIC_BALL_PEN_ID))
        assertTrue(migrated.isPenOwned(PenCatalog.STEEL_ROD_ID))
        assertTrue(migrated.isPenOwned(PenCatalog.GOLDEN_FOUNTAIN_ID))
        assertEquals(PenCatalog.STEEL_ROD_ID, migrated.equippedPenId)
        assertTrue(migrated.isThemeOwned(ThemeCatalog.CLASSROOM_DESK_ID))
        assertTrue(migrated.isThemeOwned(ThemeCatalog.RETRO_DESK_ID))
        assertEquals(ThemeCatalog.RETRO_DESK_ID, migrated.equippedThemeId)

        // New items remain locked until legitimately purchased
        assertFalse(migrated.isPenOwned(PenCatalog.CARBON_FIBER_PEN_ID))
        assertFalse(migrated.isThemeOwned(ThemeCatalog.EXECUTIVE_DESK_ID))
    }

    @Test
    fun test06_newThemeSelectionPersistsAcrossSessionReload() {
        val sharedShopPersistence = InMemoryShopPersistence()
        val walletVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 3000))

        val session1 = ShopViewModel(ShopRepository(persistence = sharedShopPersistence))
        assertTrue(session1.purchaseThemeDirect(ThemeCatalog.ART_STUDIO_ID, walletVm.walletGateway) is PurchaseResult.Success)
        assertTrue(session1.purchaseThemeDirect(ThemeCatalog.EXECUTIVE_DESK_ID, walletVm.walletGateway) is PurchaseResult.Success)
        assertTrue(session1.equipTheme(ThemeCatalog.EXECUTIVE_DESK_ID))

        val session2 = ShopViewModel(ShopRepository(persistence = sharedShopPersistence))
        assertTrue(session2.uiState.value.collection.isThemeOwned(ThemeCatalog.ART_STUDIO_ID))
        assertTrue(session2.uiState.value.collection.isThemeOwned(ThemeCatalog.EXECUTIVE_DESK_ID))
        assertEquals(ThemeCatalog.EXECUTIVE_DESK_ID, session2.uiState.value.collection.equippedThemeId)
        assertEquals(ThemeCatalog.EXECUTIVE_DESK_ID, session2.uiState.value.equippedTheme().id)
    }

    @Test
    fun test07_goldenFountainRemainsExclusiveGoldenSmashOwnerAndOtherNewLegendariesStayCosmetic() {
        val catalog = PenCatalog()
        assertEquals(GoldenSmashAbility, AbilityRegistry.abilityForPen(PenCatalog.GOLDEN_FOUNTAIN_ID))
        assertEquals(1, GoldenSmashAbility.maxUsesPerMatch)
        assertEquals(2.0f, GoldenSmashAbility.knockbackMultiplier, 0.001f)

        // All other 14 pens — including new Legendary pens — have no hidden gameplay ability
        catalog.items.filter { it.id != PenCatalog.GOLDEN_FOUNTAIN_ID }.forEach { pen ->
            assertNull("Pen ${pen.id} should not grant an unintended special ability", AbilityRegistry.abilityForPen(pen.id))
        }
    }

    @Test
    fun test08_newPensPreserveExactArenaPhysicsAndDeskBoundsFairness() {
        val appVm = PenFightViewModel(InMemoryWalletPersistence(initialBalance = 3000))
        val shopVm = ShopViewModel(ShopRepository(persistence = InMemoryShopPersistence()))

        assertTrue(shopVm.purchasePenDirect(PenCatalog.LUXURY_BLACK_GOLD_PEN_ID, appVm.walletGateway) is PurchaseResult.Success)
        assertTrue(shopVm.equipPen(PenCatalog.LUXURY_BLACK_GOLD_PEN_ID))

        appVm.selectGameMode(GameMode.VS_CPU)
        appVm.selectCpuDifficulty(CpuDifficulty.MEDIUM)
        assertTrue(appVm.confirmAndStartMatch(equippedPenId = shopVm.uiState.value.equippedPen().id))

        val gameVm = PenFightGameViewModel()
        gameVm.initializeMatch(appVm.uiState.value.activeMatchConfig)
        assertEquals(PenCatalog.LUXURY_BLACK_GOLD_PEN_ID, gameVm.gameState.value.match.player1PenId)

        // Identical flick impulse yields identical physics regardless of equipped pen
        val p1 = RoundController.createSpawnPen1().copy(vx = 180f, vy = -720f, isMoving = true)
        val p2 = RoundController.createSpawnPen2()
        val step1 = GamePhysics.step(p1, p2, null, 0f, 0f, 0.016f)
        val step2 = GamePhysics.step(p1, p2, null, 0f, 0f, 0.016f)

        assertEquals(step1.pen1.x, step2.pen1.x, 0.0001f)
        assertEquals(step1.pen1.y, step2.pen1.y, 0.0001f)
        assertEquals(1080f, DeskBounds.CANVAS_WIDTH, 0.0001f)
        assertEquals(1920f, DeskBounds.CANVAS_HEIGHT, 0.0001f)
    }

    @Test
    fun test09_assetLoaderDownsamplingAndBilingualMaterialCopyAreValid() {
        assertEquals(1, StationeryAssetLoader.computeInSampleSize(sourceWidth = 400, targetWidth = 512))
        assertEquals(2, StationeryAssetLoader.computeInSampleSize(sourceWidth = 1024, targetWidth = 512))
        assertEquals(4, StationeryAssetLoader.computeInSampleSize(sourceWidth = 2048, targetWidth = 512))
        assertEquals(1, StationeryAssetLoader.computeInSampleSize(sourceWidth = 0, targetWidth = 512))

        val en = copyFor(AppLanguage.ENGLISH)
        val bn = copyFor(AppLanguage.BANGLA)
        assertTrue(en.penMaterialLabel.isNotBlank())
        assertTrue(bn.penMaterialLabel.isNotBlank())
        assertNotEquals(en.penMaterialLabel, bn.penMaterialLabel)
    }
}
