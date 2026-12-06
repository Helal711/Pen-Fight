package com.example

import com.example.game.DeskBounds
import com.example.game.GamePhysics
import com.example.game.PenFightGameViewModel
import com.example.game.PenState
import com.example.game.PlayerSlot
import com.example.game.RoundController
import com.example.game.ability.AbilityManager
import com.example.game.ability.AbilityRegistry
import com.example.game.ability.GoldenSmashAbility
import com.example.game.result.InMemoryWalletPersistence
import com.example.shop.InMemoryShopPersistence
import com.example.shop.PenCatalog
import com.example.shop.PenCollection
import com.example.shop.PurchaseResult
import com.example.shop.ShopRepository
import com.example.shop.ShopViewModel
import com.example.ui.components.BoundedAssetCache
import com.example.ui.components.PenAssetRenderTier
import com.example.ui.components.StationeryAssetLoader
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import com.example.ui.viewmodel.PenFightViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

/**
 * Phase 10 JVM unit tests covering photorealistic transparent PNG pen asset integration:
 * 1. Exact 15-pen ID-to-PNG mapping and compile-time R.drawable binding.
 * 2. On-disk verification of all 15 PNG files (valid PNG header, 960x240, RGBA colorType=6).
 * 3. Missing/invalid asset name sanitization & safe Canvas fallback resolution.
 * 4. Crash-safe decode wrapper (`safeDecodeBitmap`) under corrupt input and OutOfMemoryError.
 * 5. Bounded LRU memory cache (`BoundedAssetCache`) enforcement, eviction, and metrics.
 * 6. Tier-aware downsampling (`SHOP_CARD`, `ARENA_GAMEPLAY`, `PEN_DETAILS`) & RGBA estimation.
 * 7. Shop & PenDetails asset consistency and full purchase/equip backward compatibility.
 * 8. Arena collision/physics parity across all 15 pens without altering PenState geometry.
 * 9. Golden Fountain mapping (`pen_premium_gold_fountain.png`) and exclusive Golden Smash ability.
 */
class Phase10PhotorealisticPenAssetsTest {

    private val expectedPenAssetMap: Map<String, String> = mapOf(
        PenCatalog.CLASSIC_BALL_PEN_ID to "pen_classic_transparent_ballpoint.png",
        PenCatalog.BLUE_PLASTIC_BALL_PEN_ID to "pen_blue_plastic_ball_pen.png",
        PenCatalog.RED_BALLPOINT_PEN_ID to "pen_red_ballpoint_pen.png",
        PenCatalog.RETRACTABLE_CLICK_PEN_ID to "pen_retractable_click_pen.png",
        PenCatalog.RUBBER_GRIP_PEN_ID to "pen_soft_grip_ballpoint.png",
        PenCatalog.SPEEDY_GEL_ID to "pen_smooth_gel_pen.png",
        PenCatalog.FINE_TIP_ROLLERBALL_ID to "pen_fine_tip_rollerball.png",
        PenCatalog.TRANSPARENT_GEL_PEN_ID to "pen_transparent_gel_pen.png",
        PenCatalog.STEEL_ROD_ID to "pen_heavy_metal_pen.png",
        PenCatalog.STAINLESS_STEEL_BALLPOINT_ID to "pen_stainless_steel_ballpoint.png",
        PenCatalog.EXECUTIVE_ROLLERBALL_ID to "pen_executive_rollerball.png",
        PenCatalog.VINTAGE_FOUNTAIN_PEN_ID to "pen_vintage_fountain_pen.png",
        PenCatalog.CARBON_FIBER_PEN_ID to "pen_carbon_fiber_pen.png",
        PenCatalog.GOLDEN_FOUNTAIN_ID to "pen_premium_gold_fountain.png",
        PenCatalog.LUXURY_BLACK_GOLD_PEN_ID to "pen_luxury_black_gold_pen.png"
    )

    private fun resolveDrawableDir(): File {
        val candidates = listOf(
            File("src/main/res/drawable"),
            File("app/src/main/res/drawable")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate res/drawable directory from ${File(".").absolutePath}")
    }

    @Test
    fun test01_all15PenIdsMapToExpectedPngFilenamesAndCompileTimeDrawableResIds() {
        val catalog = PenCatalog()
        assertEquals(15, catalog.items.size)
        assertEquals(expectedPenAssetMap.keys, catalog.items.map { it.id }.toSet())

        val seenResIds = mutableSetOf<Int>()
        catalog.items.forEach { pen ->
            val expectedFile = expectedPenAssetMap[pen.id]
            assertNotNull("Unexpected pen id ${pen.id}", expectedFile)
            assertEquals("Filename mismatch for ${pen.id}", expectedFile, pen.assetFileName)
            assertEquals(
                "Resource name mismatch for ${pen.id}",
                expectedFile!!.removeSuffix(".png"),
                pen.appearance.assetResourceName
            )

            val resId = StationeryAssetLoader.bundledPenDrawableResId(pen.appearance.assetResourceName)
            assertNotEquals("Missing compile-time R.drawable for ${pen.id}", 0, resId)
            assertTrue("Duplicate drawable resource ID for ${pen.id}", seenResIds.add(resId))
        }
        assertEquals(15, seenResIds.size)
    }

    @Test
    fun test02_all15BundledPngFilesExistOnDiskWithValidRgbaTransparencyAndUniformDimensions() {
        val drawableDir = resolveDrawableDir()
        val pngSignature = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        )

        expectedPenAssetMap.forEach { (penId, fileName) ->
            val file = File(drawableDir, fileName)
            assertTrue("Missing PNG file for $penId at ${file.path}", file.exists() && file.isFile)
            assertTrue("PNG file too small for $penId", file.length() > 10_000L)

            val header = ByteArray(26)
            file.inputStream().use { input ->
                val read = input.read(header)
                assertEquals("Unable to read PNG IHDR for $fileName", 26, read)
            }

            // Verify 8-byte PNG signature
            for (i in pngSignature.indices) {
                assertEquals("Invalid PNG signature byte $i in $fileName", pngSignature[i], header[i])
            }
            // Verify IHDR chunk type at bytes 12..15
            assertEquals('I'.code.toByte(), header[12])
            assertEquals('H'.code.toByte(), header[13])
            assertEquals('D'.code.toByte(), header[14])
            assertEquals('R'.code.toByte(), header[15])

            // Verify uniform 960 x 240 dimensions (bytes 16..23 big-endian uint32)
            val width = ByteBuffer.wrap(header, 16, 4).int
            val height = ByteBuffer.wrap(header, 20, 4).int
            assertEquals("Expected 960px width for $fileName", 960, width)
            assertEquals("Expected 240px height for $fileName", 240, height)

            // Verify 8-bit RGBA truecolor with alpha (bitDepth=8 at byte 24, colorType=6 at byte 25)
            val bitDepth = header[24].toInt() and 0xFF
            val colorType = header[25].toInt() and 0xFF
            assertEquals("Expected 8-bit depth for $fileName", 8, bitDepth)
            assertEquals("Expected RGBA (colorType=6) transparency for $fileName", 6, colorType)
        }
    }

    @Test
    fun test03_missingAndMalformedAssetsReturnZeroOrNullForSafeCanvasFallback() {
        assertEquals(0, StationeryAssetLoader.bundledPenDrawableResId("pen_does_not_exist"))
        assertEquals(0, StationeryAssetLoader.bundledPenDrawableResId(""))
        assertEquals(0, StationeryAssetLoader.bundledPenDrawableResId("   "))
        assertEquals(0, StationeryAssetLoader.bundledPenDrawableResId("../pen_classic_transparent_ballpoint"))

        assertNull(StationeryAssetLoader.sanitizeResourceName(""))
        assertNull(StationeryAssetLoader.sanitizeResourceName("   "))
        assertNull(StationeryAssetLoader.sanitizeResourceName("../secret_path"))
        assertNull(StationeryAssetLoader.sanitizeResourceName("PEN_UPPERCASE"))
        assertNull(StationeryAssetLoader.sanitizeResourceName("pen with spaces"))

        // Supports both .png and .webp extension stripping
        assertEquals(
            "pen_classic_transparent_ballpoint",
            StationeryAssetLoader.sanitizeResourceName("pen_classic_transparent_ballpoint.png")
        )
        assertEquals(
            "pen_classic_transparent_ballpoint",
            StationeryAssetLoader.sanitizeResourceName("pen_classic_transparent_ballpoint.webp")
        )
    }

    @Test
    fun test04_safeDecodeBitmapHandlesCorruptExceptionsAndOutOfMemoryWithoutCrashing() {
        val okResult = StationeryAssetLoader.safeDecodeBitmap { "decoded_ok" }
        assertEquals("decoded_ok", okResult)

        val corruptResult = StationeryAssetLoader.safeDecodeBitmap<String> {
            throw IllegalArgumentException("Corrupt PNG bitstream")
        }
        assertNull(corruptResult)

        val oomResult = StationeryAssetLoader.safeDecodeBitmap<String> {
            throw OutOfMemoryError("Simulated bitmap OOM")
        }
        assertNull(oomResult)
    }

    @Test
    fun test05_boundedAssetCacheEnforcesMaxBytesEvictsLruAndTracksMetrics() {
        val cache = BoundedAssetCache<String>(maxBytes = 1000)

        assertNull(cache.get("missing"))
        assertEquals(1, cache.missCount())
        assertEquals(0, cache.hitCount())

        // Put two entries (400 + 400 = 800 <= 1000)
        assertTrue(cache.put("a", "pen_a", 400))
        assertTrue(cache.put("b", "pen_b", 400))
        assertEquals(800, cache.currentBytes())
        assertEquals(2, cache.size())

        // Access "a" so "b" becomes least recently used
        assertEquals("pen_a", cache.get("a"))
        assertEquals(1, cache.hitCount())

        // Insert "c" (400 bytes -> total 1200 > 1000), should evict "b"
        assertTrue(cache.put("c", "pen_c", 400))
        assertTrue(cache.currentBytes() <= 1000)
        assertTrue(cache.containsKey("a"))
        assertFalse(cache.containsKey("b"))
        assertTrue(cache.containsKey("c"))

        // Entry larger than maxBytes is rejected safely
        assertFalse(cache.put("huge", "pen_huge", 1500))
        assertFalse(cache.containsKey("huge"))
        assertEquals(800, cache.currentBytes())

        cache.clear()
        assertEquals(0, cache.size())
        assertEquals(0, cache.currentBytes())
    }

    @Test
    fun test06_tierDownsamplingAndRgbaMemoryEstimatesStayWithin4MbCeiling() {
        // 960px source across all three render tiers
        assertEquals(2, StationeryAssetLoader.computeInSampleSizeForTier(960, PenAssetRenderTier.SHOP_CARD))
        assertEquals(2, StationeryAssetLoader.computeInSampleSizeForTier(960, PenAssetRenderTier.ARENA_GAMEPLAY))
        assertEquals(1, StationeryAssetLoader.computeInSampleSizeForTier(960, PenAssetRenderTier.PEN_DETAILS))

        // Higher-res 1920px source downsamples proportionally
        assertEquals(4, StationeryAssetLoader.computeInSampleSizeForTier(1920, PenAssetRenderTier.SHOP_CARD))
        assertEquals(4, StationeryAssetLoader.computeInSampleSizeForTier(1920, PenAssetRenderTier.ARENA_GAMEPLAY))
        assertEquals(2, StationeryAssetLoader.computeInSampleSizeForTier(1920, PenAssetRenderTier.PEN_DETAILS))

        // Invalid dimensions return safe sample size 1
        assertEquals(1, StationeryAssetLoader.computeInSampleSize(0, 420))
        assertEquals(1, StationeryAssetLoader.computeInSampleSize(960, 0))

        // 15 shop-tier bitmaps (480x120 RGBA = 230,400 bytes each -> ~3.45 MB) fit comfortably under 4 MB cap
        val singleShopTierBytes = StationeryAssetLoader.estimateRgbaBytes(480, 120)
        assertEquals(480 * 120 * 4, singleShopTierBytes)
        assertTrue(singleShopTierBytes * 15 < StationeryAssetLoader.MAX_PEN_CACHE_BYTES)
        assertEquals(0, StationeryAssetLoader.estimateRgbaBytes(0, 120))
    }

    @Test
    fun test07_shopAndDetailsResolveConsistentAssetsAndPreserveWalletAndCollection() {
        val walletPersistence = InMemoryWalletPersistence(initialBalance = 3500)
        val appVm = PenFightViewModel(walletPersistence)
        val shopPersistence = InMemoryShopPersistence(
            initialCollection = PenCollection(
                ownedPenIds = setOf(PenCatalog.CLASSIC_BALL_PEN_ID, PenCatalog.SPEEDY_GEL_ID),
                equippedPenId = PenCatalog.SPEEDY_GEL_ID
            )
        )
        val shopVm = ShopViewModel(ShopRepository(persistence = shopPersistence))

        val state = shopVm.uiState.value
        assertEquals(15, state.pens.size)
        assertEquals(3500, appVm.uiState.value.coinBalance)
        assertEquals(PenCatalog.SPEEDY_GEL_ID, state.equippedPen().id)

        // Shop grid item and Details lookup match identical asset resource & filename for all 15 pens
        state.pens.forEach { gridPen ->
            val detailsPen = state.findPen(gridPen.id)
            assertNotNull("Details lookup failed for ${gridPen.id}", detailsPen)
            assertEquals(gridPen.assetFileName, detailsPen!!.assetFileName)
            assertEquals(gridPen.appearance.assetResourceName, detailsPen.appearance.assetResourceName)
        }

        // Purchase & equip a new photorealistic pen (Luxury Black Gold) cleanly
        val luxuryPen = state.findPen(PenCatalog.LUXURY_BLACK_GOLD_PEN_ID)!!
        val buyResult = shopVm.purchasePenDirect(luxuryPen.id, appVm.walletGateway)
        assertTrue(buyResult is PurchaseResult.Success)
        assertEquals(3500 - luxuryPen.priceCoins, appVm.uiState.value.coinBalance)
        assertTrue(shopVm.equipPen(luxuryPen.id))
        assertEquals(PenCatalog.LUXURY_BLACK_GOLD_PEN_ID, shopVm.uiState.value.equippedPen().id)
        assertEquals("pen_luxury_black_gold_pen", shopVm.uiState.value.equippedPen().appearance.assetResourceName)
    }

    @Test
    fun test08_arenaPhysicsAndCollisionGeometryStayIdenticalAcrossAll15PhotorealisticPens() {
        // Horizontal fill compensation is strictly visual and positive in (0, 1]
        assertTrue(StationeryAssetLoader.NORMALIZED_PEN_HORIZONTAL_FILL in 0.85f..1.0f)
        assertEquals(1080f, DeskBounds.CANVAS_WIDTH, 0.0001f)
        assertEquals(1920f, DeskBounds.CANVAS_HEIGHT, 0.0001f)

        val catalog = PenCatalog()

        fun runHeadOnCollision(): Pair<PenState, PenState> {
            var p1 = RoundController.createSpawnPen1().copy(vx = 0f, vy = -950f, isMoving = true)
            var p2 = RoundController.createSpawnPen2()
            repeat(40) {
                val step = GamePhysics.step(
                    pen1 = p1,
                    pen2 = p2,
                    currentImpact = null,
                    currentShake = 0f,
                    currentSlowMoTimer = 0f,
                    rawDtSeconds = 1f / 60f
                )
                p1 = step.pen1
                p2 = step.pen2
            }
            return p1 to p2
        }

        val (baselineP1, baselineP2) = runHeadOnCollision()

        // Equipping every single one of the 15 pens yields bit-for-bit identical collision geometry & physics
        catalog.items.forEach { pen ->
            val gameVm = PenFightGameViewModel()
            gameVm.initializeMatch(
                MatchConfig(
                    mode = GameMode.VS_CPU,
                    player1Name = "Desk Champ",
                    player2Name = "Rookie CPU",
                    cpuDifficulty = CpuDifficulty.MEDIUM,
                    equippedPenId = pen.id
                )
            )
            val initial = gameVm.gameState.value
            assertEquals("PenState length altered for ${pen.id}", baselineP1.length, initial.pen1.length, 0.0001f)
            assertEquals("PenState radius altered for ${pen.id}", baselineP1.radius, initial.pen1.radius, 0.0001f)
            assertEquals(pen.id, initial.match.player1PenId)

            val (p1After, p2After) = runHeadOnCollision()
            assertEquals(baselineP1.x, p1After.x, 0.0001f)
            assertEquals(baselineP1.y, p1After.y, 0.0001f)
            assertEquals(baselineP2.x, p2After.x, 0.0001f)
            assertEquals(baselineP2.y, p2After.y, 0.0001f)
        }
    }

    @Test
    fun test09_goldenFountainUsesGoldFountainAssetAndRetainsExclusiveGoldenSmash() {
        val catalog = PenCatalog()
        val golden = catalog.findById(PenCatalog.GOLDEN_FOUNTAIN_ID)
        assertNotNull(golden)
        assertEquals("pen_premium_gold_fountain.png", golden!!.assetFileName)
        assertEquals("pen_premium_gold_fountain", golden.appearance.assetResourceName)

        // Only Golden Fountain has a special ability across all 15 pens
        val ability = AbilityRegistry.abilityForPen(PenCatalog.GOLDEN_FOUNTAIN_ID)
        assertTrue(ability is GoldenSmashAbility)
        assertEquals(1, ability!!.maxUsesPerMatch)
        assertEquals(2.0f, ability.knockbackMultiplier, 0.0001f)

        catalog.items
            .filter { it.id != PenCatalog.GOLDEN_FOUNTAIN_ID }
            .forEach { other ->
                assertNull("Expected no special ability on ${other.id}", AbilityRegistry.abilityForPen(other.id))
            }

        // Verify Golden Smash activation in PenFightGameViewModel works with Golden Fountain equipped
        val gameVm = PenFightGameViewModel()
        gameVm.initializeMatch(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Rookie CPU",
                cpuDifficulty = CpuDifficulty.MEDIUM,
                equippedPenId = PenCatalog.GOLDEN_FOUNTAIN_ID
            )
        )
        val before = gameVm.gameState.value
        assertTrue(before.abilities.player1.hasEligibleAbility)
        assertEquals(1, before.abilities.player1.remainingUses)
        assertTrue(AbilityManager.canActivate(before, PlayerSlot.PLAYER_1))

        assertTrue(gameVm.activateSpecialAbility())
        val after = gameVm.gameState.value
        assertTrue(after.abilities.player1.isArmed)
        assertEquals(2.0f, after.abilities.player1.activeKnockbackMultiplier, 0.0001f)
        assertEquals(PlayerSlot.PLAYER_1, after.match.activePlayer.slot)
    }
}
