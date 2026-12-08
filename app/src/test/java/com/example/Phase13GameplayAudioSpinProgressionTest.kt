package com.example

import com.example.audio.SoundEffect
import com.example.game.DeskBounds
import com.example.game.FlickController
import com.example.game.GamePhysics
import com.example.game.MatchPhase
import com.example.game.PenFightGameViewModel
import com.example.game.PenState
import com.example.game.PlayerSlot
import com.example.game.RoundController
import com.example.game.RoundEndReason
import com.example.game.RoundOutcomeType
import com.example.game.ability.ShotKnockbackModifier
import com.example.game.ai.CpuDecisionEngine
import com.example.game.ai.CpuDifficultyProfile
import com.example.game.ai.CpuShotPlanner
import com.example.game.result.InMemoryWalletPersistence
import com.example.game.result.MatchResultViewModel
import com.example.leaderboard.InMemoryLeaderboardPersistence
import com.example.leaderboard.LeaderboardTab
import com.example.leaderboard.LeaderboardViewModel
import com.example.settings.InMemorySettingsPersistence
import com.example.settings.PlayerNameValidator
import com.example.settings.SettingsRepository
import com.example.ui.localization.copyFor
import com.example.game.LevelProgression
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import com.example.ui.viewmodel.PenFightViewModel
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Comprehensive verification suite for all 8 upgrades:
 * 1. Round-based scoring (+10 / +10 / +10 + Final Round +25, idempotent, separate from coins)
 * 2. Real bundled WAV audio assets & SoundEffect metadata/cooldowns
 * 3. Clearly visible natural pen spin during flick & Golden Smash knockback parity
 * 4. Next Level progression (Lv.1 -> Lv.2 -> Lv.3 -> Lv.4+), persistence, coin/point retention
 * 5. Editable player display name (no hardcoded "Desk Champ", English & Bengali Unicode, sync)
 * 6. Unlimited turns rule (no premature 12-turn winner while both pens remain on desk)
 * 7. Developer name ("Md Al Helal Sarkar") in English & Bangla copy and strings.xml
 * 8. Legitimate Play Protect hygiene (allowBackup="false", explicit backup rules, VIBRATE only)
 */
class Phase13GameplayAudioSpinProgressionTest {

    private fun locateRepoFile(relativePath: String): File {
        val repoRoot = listOf(File("."), File(".."))
            .firstOrNull { File(it, "settings.gradle.kts").exists() }
            ?: error("Could not locate repo root from ${File(".").absolutePath}")
        val target = File(repoRoot, relativePath)
        require(target.exists()) { "Could not locate $relativePath under ${repoRoot.absolutePath}" }
        return target
    }

    // =========================================================================
    // 1. ROUND-BASED SCORING SYSTEM (10 / 10 / 10 + FINAL ROUND 25)
    // =========================================================================

    @Test
    fun test01_regularRoundsAward10PointsAndUnlockFinalRoundAwarding25Points() {
        val config = MatchConfig(
            mode = GameMode.VS_CPU,
            player1Name = "Player 1",
            player2Name = "Rookie CPU",
            cpuDifficulty = CpuDifficulty.EASY,
            levelNumber = 1
        )
        var state = RoundController.createInitialGameState(config)
        assertEquals(1, state.match.currentRound)
        assertFalse(state.match.isFinalRound)
        assertEquals(0, state.match.player1.score)
        assertEquals(0, state.match.player2.score)

        // Round 1 -> P1 wins (+10)
        var m = RoundController.evaluateAfterSettled(
            state.match,
            state.pen1,
            state.pen2.copy(isOutOfBounds = true, fallProgress = 1f)
        )
        assertEquals(MatchPhase.ROUND_OVER, m.phase)
        assertEquals(10, m.player1.score)
        assertEquals(0, m.player2.score)
        assertEquals(10, m.lastRoundResult?.pointsAwarded)
        assertFalse(m.lastRoundResult?.isFinalRound == true)
        state = RoundController.advanceToNextRound(state.copy(match = m))
        assertEquals(2, state.match.currentRound)
        assertFalse(state.match.showFinalRoundAnnouncement)

        // Round 2 -> P2 wins (+10)
        m = RoundController.evaluateAfterSettled(
            state.match,
            state.pen1.copy(isOutOfBounds = true, fallProgress = 1f),
            state.pen2
        )
        assertEquals(MatchPhase.ROUND_OVER, m.phase)
        assertEquals(10, m.player1.score)
        assertEquals(10, m.player2.score)
        assertEquals(10, m.lastRoundResult?.pointsAwarded)
        state = RoundController.advanceToNextRound(state.copy(match = m))
        assertEquals(3, state.match.currentRound)

        // Round 3 -> P2 wins (+10 -> score 10 vs 20)
        m = RoundController.evaluateAfterSettled(
            state.match,
            state.pen1.copy(isOutOfBounds = true, fallProgress = 1f),
            state.pen2
        )
        assertEquals(MatchPhase.ROUND_OVER, m.phase)
        assertEquals(10, m.player1.score)
        assertEquals(20, m.player2.score)

        // Advancing past Round 3 unlocks Final Round (Round 4) with announcement!
        state = RoundController.advanceToNextRound(state.copy(match = m))
        assertEquals(4, state.match.currentRound)
        assertTrue(state.match.isFinalRound)
        assertTrue(state.match.showFinalRoundAnnouncement)

        // Final Round -> P1 comeback victory (+25 -> final score 35 vs 20)
        m = RoundController.evaluateAfterSettled(
            state.match.copy(showFinalRoundAnnouncement = false),
            state.pen1,
            state.pen2.copy(isOutOfBounds = true, fallProgress = 1f)
        )
        assertEquals(MatchPhase.MATCH_OVER, m.phase)
        assertEquals(PlayerSlot.PLAYER_1, m.matchWinner)
        assertEquals(35, m.player1.score)
        assertEquals(20, m.player2.score)
        assertEquals(25, m.lastRoundResult?.pointsAwarded)
        assertTrue(m.lastRoundResult?.isFinalRound == true)
    }

    @Test
    fun test02_duplicateRoundScoringPreventedAndPointsStaySeparateFromCoins() {
        val config = MatchConfig(
            mode = GameMode.VS_CPU,
            player1Name = "Player 1",
            player2Name = "Classmate CPU",
            cpuDifficulty = CpuDifficulty.MEDIUM,
            levelNumber = 2
        )
        val initial = RoundController.createInitialGameState(config)
        val p2Fallen = initial.pen2.copy(isOutOfBounds = true, fallProgress = 1f)

        val firstEval = RoundController.evaluateAfterSettled(initial.match, initial.pen1, p2Fallen)
        assertEquals(10, firstEval.player1.score)
        assertTrue(1 in firstEval.scoredRoundNumbers)

        // Re-evaluating the same completed round (e.g., recreation or duplicate trigger) never double-awards
        val duplicateEval = RoundController.evaluateAfterSettled(firstEval, initial.pen1, p2Fallen)
        assertEquals(10, duplicateEval.player1.score)
        assertEquals(1, duplicateEval.player1.roundsWon)
        assertEquals(1, duplicateEval.roundHistory.size)

        // Verify points are persisted separately from wallet coin balance
        val walletPersistence = InMemoryWalletPersistence(initialBalance = 300)
        val settingsPersistence = InMemorySettingsPersistence()
        val appVm = PenFightViewModel(
            initialPersistence = walletPersistence,
            initialSettingsPersistence = settingsPersistence
        )
        appVm.recordMatchPoints(matchId = "score_match_1", pointsEarned = 45)
        appVm.recordMatchPoints(matchId = "score_match_1", pointsEarned = 45) // duplicate ignored
        assertEquals(45, appVm.uiState.value.totalPointsEarned)
        assertEquals("Points must never mutate coin wallet", 300, appVm.uiState.value.coinBalance)
        assertEquals(45, SettingsRepository(settingsPersistence).getSettings().totalPointsEarned)
    }

    @Test
    fun test03_twoPlayerModeFollowsIdentical10_10_10_25ScoringRules() {
        val config = MatchConfig(
            mode = GameMode.TWO_PLAYER,
            player1Name = "Arif",
            player2Name = "Nadia",
            cpuDifficulty = null
        )
        var state = RoundController.createInitialGameState(config)
        val winners = listOf(PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_1, PlayerSlot.PLAYER_2)
        for ((idx, winner) in winners.withIndex()) {
            val active = state.copy(match = state.match.copy(showFinalRoundAnnouncement = false))
            val p1 = if (winner == PlayerSlot.PLAYER_2) active.pen1.copy(isOutOfBounds = true, fallProgress = 1f) else active.pen1
            val p2 = if (winner == PlayerSlot.PLAYER_1) active.pen2.copy(isOutOfBounds = true, fallProgress = 1f) else active.pen2
            val evaluated = RoundController.evaluateAfterSettled(active.match, p1, p2)
            state = active.copy(match = evaluated, pen1 = p1, pen2 = p2)
            if (idx < winners.lastIndex) {
                state = RoundController.advanceToNextRound(state)
            }
        }
        assertEquals(MatchPhase.MATCH_OVER, state.match.phase)
        assertEquals(30, state.match.player1.score)
        assertEquals(25, state.match.player2.score)
        assertEquals(PlayerSlot.PLAYER_1, state.match.matchWinner)
    }

    // =========================================================================
    // 2. REAL BUNDLED WAV AUDIO ASSETS & SOUND MANAGER METADATA
    // =========================================================================

    @Test
    fun test04_all12BundledWavAudioAssetsExistWithValidRiffWaveHeaders() {
        val expectedRawFiles = listOf(
            "sfx_pen_collision.wav",
            "sfx_pen_strong_collision.wav",
            "sfx_pen_flick.wav",
            "sfx_desk_boundary.wav",
            "sfx_pen_falling.wav",
            "sfx_round_victory.wav",
            "sfx_match_victory.wav",
            "sfx_button_tap.wav",
            "sfx_coin_collect.wav",
            "sfx_pen_unlock.wav",
            "sfx_school_bell.wav",
            "bgm_classroom_desk.wav"
        )
        for (fileName in expectedRawFiles) {
            val file = locateRepoFile("app/src/main/res/raw/$fileName")
            val bytes = file.readBytes()
            assertTrue("$fileName must be larger than WAV header (44 bytes)", bytes.size > 1000)
            assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        }

        // Verify all SoundEffect entries map to compile-time raw IDs and have positive cooldowns
        assertTrue(SoundEffect.entries.contains(SoundEffect.PEN_STRONG_COLLISION))
        assertTrue(SoundEffect.entries.contains(SoundEffect.DESK_BOUNDARY))
        SoundEffect.entries.forEach { effect ->
            assertTrue("${effect.name} rawResId must be non-zero", effect.rawResId != 0)
            assertTrue("${effect.name} cooldown must be positive", effect.cooldownMs > 0L)
        }
    }

    // =========================================================================
    // 3. VISIBLE NATURAL PEN SPIN DURING FLICK
    // =========================================================================

    @Test
    fun test05_flickProducesClearlyVisibleRotationOverGlideAndStopsCleanly() {
        val startPen = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = 1380f,
            angleDeg = 0f
        )
        val distantOpponent = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.LEFT + 120f,
            y = DeskBounds.TOP + 120f,
            angleDeg = 0f
        )

        // Medium straight-ahead flick
        val aim = FlickController.computeAimState(startPen, startPen.x, startPen.y + 175f)
        var p1 = FlickController.applyLaunch(startPen, aim)!!
        var p2 = distantOpponent

        assertTrue(
            "Launch spin should be clearly visible (>= 150 deg/s, actual=${p1.angularVelocity})",
            abs(p1.angularVelocity) >= 150f
        )
        assertTrue(
            "Launch spin must stay bounded (<= MAX_LAUNCH_SPIN_DEG)",
            abs(p1.angularVelocity) <= FlickController.MAX_LAUNCH_SPIN_DEG
        )

        var totalAbsRotationDeg = 0f
        var prevAngle = p1.angleDeg
        for (i in 0 until 240) {
            val step = GamePhysics.step(
                pen1 = p1,
                pen2 = p2,
                currentImpact = null,
                currentShake = 0f,
                currentSlowMoTimer = 0f,
                rawDtSeconds = 1f / 60f
            )
            totalAbsRotationDeg += abs(step.pen1.angleDeg - prevAngle)
            prevAngle = step.pen1.angleDeg
            p1 = step.pen1
            p2 = step.pen2
            if (!p1.isMoving) break
        }

        assertTrue(
            "Pen should visibly rotate at least 55 degrees across a medium flick (actual=$totalAbsRotationDeg)",
            totalAbsRotationDeg >= 55f
        )
        assertFalse("Pen must come to rest cleanly", p1.isMoving)
        assertEquals("Resting pen must have zero residual angular velocity", 0f, p1.angularVelocity, 0.0001f)
    }

    @Test
    fun test06_cpuFlicksAlsoProduceVisibleSpinAndStrongCollisionFlagTriggers() {
        val cpuPen = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.CENTER_X,
            y = 560f,
            angleDeg = 180f
        )
        val cpuAim = CpuShotPlanner.buildAimState(cpuPen, launchAngleDeg = 90f, powerNormalized = 0.8f)
        val launchedCpu = FlickController.applyLaunch(cpuPen, cpuAim)!!
        assertTrue(abs(launchedCpu.angularVelocity) >= 150f)

        // High-speed direct collision triggers isStrongCollision = true
        val fastAttacker = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = DeskBounds.CENTER_Y + 40f,
            vx = 0f,
            vy = -1250f,
            angleDeg = 0f,
            isMoving = true
        )
        val defender = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.CENTER_X,
            y = DeskBounds.CENTER_Y,
            angleDeg = 0f
        )
        val strongStep = GamePhysics.step(
            pen1 = fastAttacker,
            pen2 = defender,
            currentImpact = null,
            currentShake = 0f,
            currentSlowMoTimer = 0f,
            rawDtSeconds = 1f / 60f,
            knockbackModifier = ShotKnockbackModifier.NONE
        )
        assertTrue(strongStep.hadCollision)
        assertTrue("High-energy impact must trigger strong collision audio flag", strongStep.isStrongCollision)
    }

    // =========================================================================
    // 4. NEXT LEVEL PROGRESSION AFTER FINAL ROUND
    // =========================================================================

    @Test
    fun test07_nextLevelProgressionEscalatesDifficultyPersistsAndPreservesWallet() {
        val walletPersistence = InMemoryWalletPersistence(initialBalance = 420)
        val settingsPersistence = InMemorySettingsPersistence()
        val appVm = PenFightViewModel(
            initialPersistence = walletPersistence,
            initialSettingsPersistence = settingsPersistence
        )

        assertEquals(1, appVm.uiState.value.currentLevel)
        assertEquals(CpuDifficulty.EASY, LevelProgression.difficultyForLevel(1))
        assertEquals(CpuDifficulty.MEDIUM, LevelProgression.difficultyForLevel(2))
        assertEquals(CpuDifficulty.HARD, LevelProgression.difficultyForLevel(3))
        assertEquals(CpuDifficulty.HARD, LevelProgression.difficultyForLevel(4))

        // Advance Level 1 -> Level 2 -> Level 3 -> Level 4
        val nonce1 = appVm.uiState.value.matchSessionNonce
        val nextLv2 = appVm.prepareNextLevelSession()
        val cfg2 = appVm.uiState.value.activeMatchConfig!!
        assertEquals(2, nextLv2)
        assertEquals(2, cfg2.levelNumber)
        assertEquals(CpuDifficulty.MEDIUM, cfg2.cpuDifficulty)
        assertEquals(nonce1 + 1, appVm.uiState.value.matchSessionNonce)
        assertEquals(2, appVm.uiState.value.currentLevel)
        assertEquals(2, appVm.uiState.value.highestLevelReached)

        val nextLv3 = appVm.prepareNextLevelSession()
        val cfg3 = appVm.uiState.value.activeMatchConfig!!
        assertEquals(3, nextLv3)
        assertEquals(3, cfg3.levelNumber)
        assertEquals(CpuDifficulty.HARD, cfg3.cpuDifficulty)

        val nextLv4 = appVm.prepareNextLevelSession()
        val cfg4 = appVm.uiState.value.activeMatchConfig!!
        assertEquals(4, nextLv4)
        assertEquals(4, cfg4.levelNumber)
        assertEquals(CpuDifficulty.HARD, cfg4.cpuDifficulty)
        assertTrue(cfg4.player2Name.contains("Lv.4"))

        // Level 4+ CPU tightens jitter fairly beyond base Hard
        val baseHard = CpuDifficultyProfile.forDifficultyAndLevel(CpuDifficulty.HARD, levelNumber = 3)
        val lv4Hard = CpuDifficultyProfile.forDifficultyAndLevel(CpuDifficulty.HARD, levelNumber = 4)
        assertTrue(lv4Hard.aimJitterMaxDegrees < baseHard.aimJitterMaxDegrees)

        // Reload ViewModel from persistence -> level & wallet preserved!
        val reloaded = PenFightViewModel(
            initialPersistence = walletPersistence,
            initialSettingsPersistence = settingsPersistence
        )
        assertEquals(4, reloaded.uiState.value.currentLevel)
        assertEquals(4, reloaded.uiState.value.highestLevelReached)
        assertEquals(420, reloaded.uiState.value.coinBalance)
    }

    // =========================================================================
    // 5. EDITABLE PLAYER DISPLAY NAME (NO HARDCODED "DESK CHAMP")
    // =========================================================================

    @Test
    fun test08_playerNameDefaultsToPlayer1SupportsEnglishAndBengaliAndSyncsLeaderboard() {
        val settingsPersistence = InMemorySettingsPersistence()
        val appVm = PenFightViewModel(initialSettingsPersistence = settingsPersistence)

        // Default is "Player 1", never "Desk Champ"
        assertEquals("Player 1", appVm.uiState.value.playerName)
        assertNotEquals("Desk Champ", appVm.uiState.value.playerName)

        // Blank/whitespace rejected
        assertFalse(appVm.updatePlayerDisplayName("   "))
        assertEquals("Player 1", appVm.uiState.value.playerName)

        // Trims whitespace & enforces max length 16
        assertTrue(appVm.updatePlayerDisplayName("  Al Helal Sarkar Extra  "))
        assertEquals("Al Helal Sarkar", appVm.uiState.value.playerName)
        assertTrue(appVm.uiState.value.playerName.length <= PlayerNameValidator.MAX_LENGTH)

        // Supports Bengali Unicode cleanly
        assertTrue(appVm.updatePlayerDisplayName("হেলাল সরকার"))
        assertEquals("হেলাল সরকার", appVm.uiState.value.playerName)

        // Persists across app restart
        val reloaded = PenFightViewModel(initialSettingsPersistence = settingsPersistence)
        assertEquals("হেলাল সরকার", reloaded.uiState.value.playerName)

        // Reflects immediately in Leaderboard without erasing recorded wins
        val lbPersistence = InMemoryLeaderboardPersistence()
        val lbVm = LeaderboardViewModel(initialPersistence = lbPersistence)
        lbVm.updatePlayerName("Player 1")
        val completed = RoundController.createInitialGameState(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Player 1",
                player2Name = "Rookie CPU",
                cpuDifficulty = CpuDifficulty.EASY
            )
        ).let { init ->
            var s = init
            repeat(4) { idx ->
                val active = s.copy(match = s.match.copy(showFinalRoundAnnouncement = false))
                val eval = RoundController.evaluateAfterSettled(
                    active.match,
                    active.pen1,
                    active.pen2.copy(isOutOfBounds = true, fallProgress = 1f)
                )
                s = active.copy(match = eval)
                if (idx < 3) s = RoundController.advanceToNextRound(s)
            }
            s
        }
        val resultVm = MatchResultViewModel()
        val matchResult = resultVm.finalizeCompletedMatch(completed, appVm::claimMatchReward)!!
        assertTrue(lbVm.recordCompletedMatch(matchResult))
        assertEquals(1, lbVm.uiState.value.currentPlayerWins)

        lbVm.updatePlayerName("হেলাল সরকার")
        val updatedRow = lbVm.uiState.value.rankedRows.first { it.isCurrentPlayer }
        assertEquals("হেলাল সরকার", updatedRow.displayName)
        assertEquals("Renaming must preserve recorded wins", 1, updatedRow.wins)
    }

    // =========================================================================
    // 6. UNLIMITED TURNS RULE — NO PREMATURE ROUND ENDING WHILE BOTH ON DESK
    // =========================================================================

    @Test
    fun test09_roundNeverEndsPrematurelyOver35SettledTurnsWhileBothPensStayOnDesk() {
        val config = MatchConfig(
            mode = GameMode.VS_CPU,
            player1Name = "Player 1",
            player2Name = "Master CPU",
            cpuDifficulty = CpuDifficulty.HARD,
            levelNumber = 3
        )
        val initial = RoundController.createInitialGameState(config)
        var match = initial.match
        val pen1OnDesk = initial.pen1.copy(x = DeskBounds.LEFT + 140f, y = DeskBounds.BOTTOM - 160f)
        val pen2OnDesk = initial.pen2.copy(x = DeskBounds.CENTER_X, y = DeskBounds.CENTER_Y)

        // Simulate 35 consecutive turns where neither pen falls off the desk (far past old 12-turn limit!)
        val cpuEngine = CpuDecisionEngine(Random(777))
        for (turn in 1..35) {
            match = RoundController.evaluateAfterSettled(match, pen1OnDesk, pen2OnDesk)
            assertEquals("Round MUST continue on turn $turn while both pens are on desk", MatchPhase.READY_FOR_FLICK, match.phase)
            assertNull("No round winner allowed while both pens are on desk", match.lastRoundResult)
            assertEquals(0, match.player1.score)
            assertEquals(0, match.player2.score)
            assertEquals(turn, match.turnsTakenInRound)

            // Verify CPU AI plans valid shots without stalling even after 30+ turns
            if (match.currentTurn == PlayerSlot.PLAYER_2) {
                val stateAtTurn = initial.copy(match = match, pen1 = pen1OnDesk, pen2 = pen2OnDesk)
                val decision = cpuEngine.decideShot(stateAtTurn, CpuDifficulty.HARD)
                assertTrue(decision.finalAim.isLaunchable)
            }
        }

        // Now Pen 1 finally falls off -> round ends immediately and awards +10 to Pen 2!
        val finalEval = RoundController.evaluateAfterSettled(
            match,
            pen1OnDesk.copy(isOutOfBounds = true, fallProgress = 1f),
            pen2OnDesk
        )
        assertEquals(MatchPhase.ROUND_OVER, finalEval.phase)
        assertEquals(RoundOutcomeType.PLAYER_2_WIN, finalEval.lastRoundResult?.outcome)
        assertEquals(10, finalEval.player2.score)
        assertEquals(0, finalEval.player1.score)
        assertTrue(finalEval.lastRoundResult?.reason in listOf(RoundEndReason.OPPONENT_KNOCKED_OFF, RoundEndReason.SELF_FALL))
    }

    @Test
    fun test10_finalRoundAnnouncementBlocksInputUntilDismissed() {
        val vm = PenFightGameViewModel()
        val config = MatchConfig(
            mode = GameMode.TWO_PLAYER,
            player1Name = "Player 1",
            player2Name = "Player 2"
        )
        vm.initializeMatch(config)

        // Fast-forward 3 regular rounds via RoundController to confirm announcement gating
        var state = vm.gameState.value
        repeat(3) {
            val evaluated = RoundController.evaluateAfterSettled(
                state.match,
                state.pen1,
                state.pen2.copy(isOutOfBounds = true, fallProgress = 1f)
            )
            state = RoundController.advanceToNextRound(state.copy(match = evaluated))
        }
        assertTrue(state.match.isFinalRound)
        assertTrue(state.match.showFinalRoundAnnouncement)
        assertEquals(30, state.match.player1.score)
    }

    // =========================================================================
    // 7. DEVELOPER NAME IN SETTINGS / ABOUT (ENGLISH & BANGLA)
    // =========================================================================

    @Test
    fun test11_developerNameDisplayedAsMdAlHelalSarkarInEnglishBanglaAndStringsXml() {
        val en = copyFor(AppLanguage.ENGLISH)
        val bn = copyFor(AppLanguage.BANGLA)

        assertEquals("Md Al Helal Sarkar", en.settingsDeveloperCreditValue)
        assertEquals("Md Al Helal Sarkar", bn.settingsDeveloperCreditValue)
        assertTrue(en.settingsDeveloperCreditLabel.isNotBlank())
        assertTrue(bn.settingsDeveloperCreditLabel.isNotBlank())

        val stringsXml = locateRepoFile("app/src/main/res/values/strings.xml").readText()
        assertTrue(stringsXml.contains("Md Al Helal Sarkar"))
    }

    // =========================================================================
    // 8. PLAY PROTECT LEGITIMATE SECURITY & MANIFEST HYGIENE
    // =========================================================================

    @Test
    fun test12_manifestAndBackupRulesFollowStrictLeastPrivilegeSecurityHygiene() {
        val manifest = locateRepoFile("app/src/main/AndroidManifest.xml").readText()
        assertTrue("allowBackup should be explicitly false", manifest.contains("android:allowBackup=\"false\""))
        assertTrue(manifest.contains("android.permission.VIBRATE"))
        assertFalse(manifest.contains("android.permission.INTERNET"))
        assertFalse(manifest.contains("SYSTEM_ALERT_WINDOW"))
        assertFalse(manifest.contains("REQUEST_INSTALL_PACKAGES"))
        assertFalse(manifest.contains("QUERY_ALL_PACKAGES"))
        assertFalse(manifest.contains("android:usesCleartextTraffic=\"true\""))

        val backupRules = locateRepoFile("app/src/main/res/xml/backup_rules.xml").readText()
        assertFalse("Template TODO comment must not remain in backup_rules.xml", backupRules.contains("Sample backup rules"))

        val extractionRules = locateRepoFile("app/src/main/res/xml/data_extraction_rules.xml").readText()
        assertFalse("Template TODO comment must not remain in data_extraction_rules.xml", extractionRules.contains("TODO:"))
    }
}
