package com.example

import com.example.game.PenFightGameViewModel
import com.example.game.ability.AbilityRegistry
import com.example.game.ability.GoldenSmashAbility
import com.example.shop.PenCatalog
import com.example.shop.ThemeCatalog
import com.example.ui.components.StationeryAssetLoader
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Phase 11 release-readiness & lifecycle regression tests covering:
 * - Activity recreation match preservation via sessionNonce gating in PenFightGameViewModel
 * - New match session reset when sessionNonce increments
 * - Manifest least-privilege permissions & release configuration safety
 * - ProGuard/R8 resource keep rules & .gitignore signing safety
 */
class Phase11ReleaseReadinessRegressionTest {

    private fun locateRepoFile(relativePath: String): File {
        val repoRoot = listOf(File("."), File(".."))
            .firstOrNull { File(it, "settings.gradle.kts").exists() }
            ?: error("Could not locate repo root from ${File(".").absolutePath}")
        val target = File(repoRoot, relativePath)
        require(target.exists()) { "Could not locate $relativePath under ${repoRoot.absolutePath}" }
        return target
    }

    @Test
    fun test01_initializeMatchForSessionPreservesInProgressMatchOnActivityRecreation() {
        val vm = PenFightGameViewModel()
        val config = MatchConfig(
            mode = GameMode.VS_CPU,
            player1Name = "Desk Champ",
            player2Name = "Desk Rival CPU",
            cpuDifficulty = CpuDifficulty.MEDIUM,
            equippedPenId = PenCatalog.GOLDEN_FOUNTAIN_ID
        )

        // First entry into Arena for sessionNonce = 1
        vm.initializeMatchForSession(config, sessionNonce = 1)
        val initialMatchId = vm.gameState.value.match.matchId
        assertTrue(vm.activateSpecialAbility())
        assertTrue(vm.gameState.value.abilities.player1.isArmed)
        vm.pauseGame()
        assertTrue(vm.gameState.value.isPaused)

        // Simulated Activity recreation re-invokes with the same sessionNonce = 1
        vm.initializeMatchForSession(config, sessionNonce = 1)
        assertEquals("Activity recreation must preserve live matchId", initialMatchId, vm.gameState.value.match.matchId)
        assertTrue("Activity recreation must preserve armed Golden Smash", vm.gameState.value.abilities.player1.isArmed)
        assertTrue("Activity recreation must preserve paused state", vm.gameState.value.isPaused)

        // Starting a new match / Play Again increments sessionNonce -> cleanly resets match
        vm.initializeMatchForSession(config, sessionNonce = 2)
        assertNotEquals("New sessionNonce must create a fresh matchId", initialMatchId, vm.gameState.value.match.matchId)
        assertFalse("New sessionNonce must start unpaused", vm.gameState.value.isPaused)
        assertFalse("New sessionNonce must reset armed Golden Smash", vm.gameState.value.abilities.player1.isArmed)
    }

    @Test
    fun test02_manifestContainsOnlyLeastPrivilegeVibratePermissionAndNoDebuggableFlag() {
        val manifestText = locateRepoFile("app/src/main/AndroidManifest.xml").readText()
        assertTrue(manifestText.contains("android.permission.VIBRATE"))
        assertFalse("Unexpected INTERNET permission", manifestText.contains("android.permission.INTERNET"))
        assertFalse("Unexpected READ_EXTERNAL_STORAGE", manifestText.contains("READ_EXTERNAL_STORAGE"))
        assertFalse("Unexpected READ_MEDIA_IMAGES", manifestText.contains("READ_MEDIA_IMAGES"))
        assertFalse("Hardcoded debuggable=true found", manifestText.contains("android:debuggable=\"true\""))
    }

    @Test
    fun test03_releaseBuildConfigPreservesIdentitySdkAndEnvBasedSigning() {
        val gradleText = locateRepoFile("app/build.gradle.kts").readText()
        assertTrue(gradleText.contains("namespace = \"com.example\""))
        assertTrue(gradleText.contains("applicationId = \"com.alhelal.penfight\""))
        assertTrue(gradleText.contains("minSdk = 24"))
        assertTrue(gradleText.contains("targetSdk = 36"))
        assertTrue(gradleText.contains("System.getenv(\"KEYSTORE_PATH\")"))
        assertTrue(gradleText.contains("System.getenv(\"STORE_PASSWORD\")"))
        assertTrue(gradleText.contains("System.getenv(\"KEY_PASSWORD\")"))
        assertTrue(gradleText.contains("keyAlias = \"upload\""))
    }

    @Test
    fun test04_proguardAndGitignoreProtectResourcesAndSigningSecrets() {
        val proguardText = locateRepoFile("app/proguard-rules.pro").readText()
        assertTrue(proguardText.contains("com.example.R\$drawable"))
        assertTrue(proguardText.contains("com.example.R\$raw"))

        val gitignoreText = locateRepoFile(".gitignore").readText()
        assertTrue(gitignoreText.contains("*.jks"))
        assertTrue(gitignoreText.contains("*.keystore"))
        assertTrue(gitignoreText.contains(".env"))
        assertTrue(gitignoreText.contains("*.apk"))
        assertTrue(gitignoreText.contains("*.aab"))
    }

    @Test
    fun test05_cacheCeilingAndFullCatalogParityRemainIntact() {
        assertEquals(4 * 1024 * 1024, StationeryAssetLoader.MAX_PEN_CACHE_BYTES)
        assertEquals(15, PenCatalog().items.size)
        assertEquals(12, ThemeCatalog().themes.size)
        assertEquals(GoldenSmashAbility, AbilityRegistry.abilityForPen(PenCatalog.GOLDEN_FOUNTAIN_ID))
    }
}
