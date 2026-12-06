package com.example

import com.example.game.DeskBounds
import com.example.game.FlickController
import com.example.game.GamePhysics
import com.example.game.PenState
import com.example.game.PlayerSlot
import com.example.game.ability.ShotKnockbackModifier
import com.example.game.ai.CpuShotPlanner
import com.example.shop.InMemoryShopPersistence
import com.example.shop.PenCatalog
import com.example.shop.ShopRepository
import com.example.shop.ThemeCatalog
import com.example.ui.components.StationeryAssetLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Phase 12 verification test suite covering:
 * - PART A: 12 distinct photorealistic classroom/room + central table theme assets,
 *   pricing/ID preservation, persistence, and zero impact on DeskBounds/physics.
 * - PART B: Natural, subtle, deterministic pen flick spin, directional sign consistency,
 *   angular damping & clean stop, independent two-pen rotation, CPU pipeline parity,
 *   and Golden Smash 2x linear knockback without angular velocity multiplication.
 * - PART C: Android applicationId migration to `com.alhelal.penfight` with `namespace = com.example`.
 */
class Phase12ClassroomSpinPackageTest {

    private fun locateRepoFile(relativePath: String): File {
        val repoRoot = listOf(File("."), File(".."))
            .firstOrNull { File(it, "settings.gradle.kts").exists() }
            ?: error("Could not locate repo root from ${File(".").absolutePath}")
        val target = File(repoRoot, relativePath)
        require(target.exists()) { "Could not locate $relativePath under ${repoRoot.absolutePath}" }
        return target
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
        return digest.joinToString("") { "%02x".format(it) }
    }

    @Test
    fun test01_all12ThemesResolveTo12DistinctCompileTimeAssetsAndUniqueFilesOnDisk() {
        val catalog = ThemeCatalog()
        assertEquals(12, catalog.themes.size)

        val expectedPrices = mapOf(
            ThemeCatalog.CLASSROOM_DESK_ID to 0,
            ThemeCatalog.OLD_WOODEN_DESK_ID to 200,
            ThemeCatalog.MODERN_CLASSROOM_ID to 250,
            ThemeCatalog.LIBRARY_DESK_ID to 500,
            ThemeCatalog.SCIENCE_LABORATORY_ID to 550,
            ThemeCatalog.ART_STUDIO_ID to 600,
            ThemeCatalog.EXAMINATION_HALL_ID to 650,
            ThemeCatalog.CANTEEN_DESK_ID to 700,
            ThemeCatalog.MODERN_OFFICE_DESK_ID to 950,
            ThemeCatalog.RETRO_DESK_ID to 1000,
            ThemeCatalog.RAINY_WINDOW_DESK_ID to 1100,
            ThemeCatalog.EXECUTIVE_DESK_ID to 1800
        )

        val resolvedResIds = mutableSetOf<Int>()
        val fileHashes = mutableSetOf<String>()

        for (theme in catalog.themes) {
            assertEquals("Unexpected price for ${theme.id}", expectedPrices[theme.id], theme.priceCoins)
            assertEquals("img_desk_${theme.id}", theme.preferredAssetName)

            val resId = StationeryAssetLoader.bundledThemeDrawableResId(theme.id)
            assertTrue("Missing compile-time drawable for ${theme.id}", resId != 0)
            resolvedResIds.add(resId)

            val assetFile = locateRepoFile("app/src/main/res/drawable/img_desk_${theme.id}.jpg")
            assertTrue("Asset file too small for ${theme.id}", assetFile.length() > 20_000L)
            fileHashes.add(sha256Hex(assetFile))
        }

        assertEquals("All 12 themes must map to 12 distinct drawable IDs", 12, resolvedResIds.size)
        assertEquals("All 12 theme images must be visually distinct files", 12, fileHashes.size)
        assertEquals(ThemeCatalog.CLASSROOM_DESK_ID, catalog.defaultThemeId)
        assertTrue(catalog.resolveOrDefault(ThemeCatalog.CLASSROOM_DESK_ID).isFree)
    }

    @Test
    fun test02_themeSelectionPersistsAndNeverAltersDeskBoundsOrPhysics() {
        val persistence = InMemoryShopPersistence()
        val themeCatalog = ThemeCatalog()
        val repo = ShopRepository(
            penCatalog = PenCatalog(),
            themeCatalog = themeCatalog,
            persistence = persistence
        )

        // Unlock & equip redesigned themes and confirm reload persistence
        for (themeId in themeCatalog.validIds()) {
            repo.markThemeOwned(themeId)
        }
        repo.equipTheme(ThemeCatalog.RAINY_WINDOW_DESK_ID)

        val reloaded = ShopRepository(
            penCatalog = PenCatalog(),
            themeCatalog = themeCatalog,
            persistence = persistence
        )
        assertEquals(ThemeCatalog.RAINY_WINDOW_DESK_ID, reloaded.getCollection().equippedThemeId)

        val updated = reloaded.equipTheme(ThemeCatalog.SCIENCE_LABORATORY_ID)
        assertEquals(ThemeCatalog.SCIENCE_LABORATORY_ID, updated.equippedThemeId)

        // DeskBounds authoritative geometry remains completely untouched
        assertEquals(76f, DeskBounds.LEFT, 0.001f)
        assertEquals(1004f, DeskBounds.RIGHT, 0.001f)
        assertEquals(320f, DeskBounds.TOP, 0.001f)
        assertEquals(1600f, DeskBounds.BOTTOM, 0.001f)
        assertEquals(928f, DeskBounds.WIDTH, 0.001f)
        assertEquals(1280f, DeskBounds.HEIGHT, 0.001f)
    }

    @Test
    fun test03_flickReleaseProducesSubtleBoundedSpinEvenForStraightFlicks() {
        val pen = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = 1280f,
            angleDeg = 0f
        )

        // 1. Straight horizontal flick along pen's own axis (cross == 0)
        val straightHorizontalAim = FlickController.computeAimState(pen, pen.x - 160f, pen.y)
        val launchedHorizontal = FlickController.applyLaunch(pen, straightHorizontalAim)
        assertNotNull(launchedHorizontal)
        assertTrue(
            "Straight horizontal flick must still produce subtle non-zero spin",
            abs(launchedHorizontal!!.angularVelocity) >= FlickController.MIN_LAUNCH_SPIN_DEG * 0.7f
        )
        assertTrue(
            "Launch spin must stay within subtle launch ceiling",
            abs(launchedHorizontal.angularVelocity) <= FlickController.MAX_LAUNCH_SPIN_DEG
        )

        // 2. Straight upward flick perpendicular to horizontal pen
        val upwardAim = FlickController.computeAimState(pen, pen.x, pen.y + 180f)
        val launchedUpward = FlickController.applyLaunch(pen, upwardAim)
        assertNotNull(launchedUpward)
        assertTrue(abs(launchedUpward!!.angularVelocity) >= FlickController.MIN_LAUNCH_SPIN_DEG * 0.7f)
        assertTrue(abs(launchedUpward.angularVelocity) <= FlickController.MAX_LAUNCH_SPIN_DEG)
        assertTrue(abs(launchedUpward.angularVelocity) <= GamePhysics.MAX_ANGULAR_SPEED_DEG)
    }

    @Test
    fun test04_flickDirectionDeterminesSpinSignAndProvidesDeterministicVariation() {
        val pen = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = 1200f,
            angleDeg = -90f // Pointing upward toward opponent
        )

        // Flick angled to the right vs angled to the left -> opposite spin directions
        val aimRight = FlickController.computeAimState(pen, pen.x - 95f, pen.y + 150f)
        val aimLeft = FlickController.computeAimState(pen, pen.x + 95f, pen.y + 150f)
        val spinRight = FlickController.computeLaunchSpin(pen, aimRight)
        val spinLeft = FlickController.computeLaunchSpin(pen, aimLeft)

        assertTrue("Opposite angled flicks must produce opposite spin signs", spinRight * spinLeft < 0f)

        // Determinism: identical inputs produce bit-exact same spin
        assertEquals(spinRight, FlickController.computeLaunchSpin(pen, aimRight), 0.0001f)

        // Natural variation across slightly shifted positions/powers (not mechanically identical)
        val shiftedPen = pen.copy(x = pen.x + 48f, y = pen.y - 36f)
        val aimShifted = FlickController.computeAimState(shiftedPen, shiftedPen.x - 95f, shiftedPen.y + 150f)
        val spinShifted = FlickController.computeLaunchSpin(shiftedPen, aimShifted)
        assertTrue("Shifted flick should preserve same spin direction", spinRight * spinShifted > 0f)
        assertNotEquals("Consecutive varied flicks should not be mechanically identical", spinRight, spinShifted, 0.01f)
    }

    @Test
    fun test05_angularDampingSlowsSpinAndStationaryPenStopsCleanly() {
        val startPen = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = 1350f,
            angleDeg = 0f
        )
        val opponent = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.LEFT + 140f,
            y = DeskBounds.TOP + 140f,
            angleDeg = 0f
        )

        val aim = FlickController.computeAimState(startPen, startPen.x - 30f, startPen.y + 140f)
        var pen1 = FlickController.applyLaunch(startPen, aim)!!
        var pen2 = opponent

        val initialAbsSpin = abs(pen1.angularVelocity)
        val initialAngle = pen1.angleDeg
        assertTrue(initialAbsSpin > 0f)

        // Advance 20 frames -> spin magnitude decays and angle visibly rotates
        for (i in 0 until 20) {
            val step = GamePhysics.step(
                pen1 = pen1,
                pen2 = pen2,
                currentImpact = null,
                currentShake = 0f,
                currentSlowMoTimer = 0f,
                rawDtSeconds = 1f / 60f
            )
            pen1 = step.pen1
            pen2 = step.pen2
        }
        assertTrue("Angle must rotate smoothly during flick glide", abs(pen1.angleDeg - initialAngle) > 5f)
        assertTrue("Angular damping must reduce |angularVelocity|", abs(pen1.angularVelocity) < initialAbsSpin)

        // Step until fully settled
        for (i in 0 until 240) {
            val step = GamePhysics.step(
                pen1 = pen1,
                pen2 = pen2,
                currentImpact = null,
                currentShake = 0f,
                currentSlowMoTimer = 0f,
                rawDtSeconds = 1f / 60f
            )
            pen1 = step.pen1
            pen2 = step.pen2
            if (!pen1.isMoving) break
        }
        assertFalse("Pen must come to rest cleanly", pen1.isMoving)
        assertEquals("Stationary pen must stop residual rotation cleanly", 0f, pen1.angularVelocity, 0.0001f)
    }

    @Test
    fun test06_bothPensRotateIndependentlyAndCpuUsesSameFlickSpinPipeline() {
        val cpuPen = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.CENTER_X,
            y = 560f,
            angleDeg = 180f
        )
        val humanPen = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = 1360f,
            angleDeg = 0f
        )

        // CPU launches through CpuShotPlanner.buildAimState -> FlickController.applyLaunch
        val cpuAim = CpuShotPlanner.buildAimState(cpuPen, launchAngleDeg = 95f, powerNormalized = 0.65f)
        val launchedCpu = FlickController.applyLaunch(cpuPen, cpuAim)!!
        assertTrue(
            abs(launchedCpu.angularVelocity) in (FlickController.MIN_LAUNCH_SPIN_DEG * 0.7f)..FlickController.MAX_LAUNCH_SPIN_DEG
        )

        // Step 15 frames before collision -> only CPU pen rotates; stationary human pen stays untouched
        var p1 = humanPen
        var p2 = launchedCpu
        for (i in 0 until 15) {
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
        assertNotEquals("Launched CPU pen must rotate independently", cpuPen.angleDeg, p2.angleDeg, 1f)
        assertEquals("Unlaunched human pen must keep its angle prior to collision", humanPen.angleDeg, p1.angleDeg, 0.001f)
        assertEquals(0f, p1.angularVelocity, 0.001f)
    }

    @Test
    fun test07_goldenSmashBoostsLinearKnockback2xWithoutMultiplyingAngularVelocity() {
        // Off-center collision setup where Player 1 strikes Player 2 near one end (generating torque)
        val attacker = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X + 75f,
            y = DeskBounds.CENTER_Y + 46f,
            vx = 0f,
            vy = -900f,
            angleDeg = -90f,
            angularVelocity = 110f,
            isMoving = true
        )
        val defender = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.CENTER_X,
            y = DeskBounds.CENTER_Y,
            vx = 0f,
            vy = 0f,
            angleDeg = 0f,
            angularVelocity = 0f,
            isMoving = false
        )

        val normalStep = GamePhysics.step(
            pen1 = attacker,
            pen2 = defender,
            currentImpact = null,
            currentShake = 0f,
            currentSlowMoTimer = 0f,
            rawDtSeconds = 1f / 60f,
            knockbackModifier = ShotKnockbackModifier.NONE
        )
        val smashStep = GamePhysics.step(
            pen1 = attacker,
            pen2 = defender,
            currentImpact = null,
            currentShake = 0f,
            currentSlowMoTimer = 0f,
            rawDtSeconds = 1f / 60f,
            knockbackModifier = ShotKnockbackModifier(
                attackerSlot = PlayerSlot.PLAYER_1,
                multiplier = 2.0f
            )
        )

        assertTrue("Normal shot must collide", normalStep.hadCollision)
        assertTrue("Golden Smash shot must collide", smashStep.hadCollision)
        assertTrue("Golden Smash boost must be applied", smashStep.knockbackBoostApplied)

        val normalSpeed = hypot(normalStep.pen2.vx, normalStep.pen2.vy)
        val smashSpeed = hypot(smashStep.pen2.vx, smashStep.pen2.vy)
        assertTrue("Normal collision must impart linear knockback", normalSpeed > 150f)

        val knockbackRatio = smashSpeed / normalSpeed
        assertTrue(
            "Golden Smash must produce ~2x linear knockback (actual ratio=$knockbackRatio)",
            knockbackRatio in 1.85f..2.15f
        )

        // Critical Phase 12 requirement: Golden Smash must NOT multiply angular velocity
        assertEquals(
            "Golden Smash must NOT multiply defender collision angularVelocity",
            normalStep.pen2.angularVelocity,
            smashStep.pen2.angularVelocity,
            0.5f
        )
        assertEquals(
            "Golden Smash must NOT multiply attacker collision angularVelocity",
            normalStep.pen1.angularVelocity,
            smashStep.pen1.angularVelocity,
            0.5f
        )
        assertTrue(abs(smashStep.pen2.angularVelocity) <= GamePhysics.MAX_ANGULAR_SPEED_DEG)
    }

    @Test
    fun test08_applicationIdMigratedToComAlhelalPenfightAndOldIdRemoved() {
        val gradleText = locateRepoFile("app/build.gradle.kts").readText()
        assertTrue(gradleText.contains("namespace = \"com.example\""))
        assertTrue(gradleText.contains("applicationId = \"com.alhelal.penfight\""))
        assertFalse(
            "Obsolete applicationId must not remain in app/build.gradle.kts",
            gradleText.contains("com.aistudio.penfight.kzmrvq")
        )
        assertTrue(gradleText.contains("versionCode = 1"))
        assertTrue(gradleText.contains("versionName = \"1.0\""))
        assertTrue(gradleText.contains("minSdk = 24"))
        assertTrue(gradleText.contains("targetSdk = 36"))
        assertTrue(gradleText.contains("System.getenv(\"KEYSTORE_PATH\")"))
        assertTrue(gradleText.contains("System.getenv(\"STORE_PASSWORD\")"))
        assertTrue(gradleText.contains("System.getenv(\"KEY_PASSWORD\")"))
        assertTrue(gradleText.contains("keyAlias = \"upload\""))
    }
}
