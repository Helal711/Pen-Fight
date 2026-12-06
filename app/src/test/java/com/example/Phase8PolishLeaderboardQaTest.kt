package com.example

import com.example.game.DeskBounds
import com.example.game.PenState
import com.example.game.PlayerSlot
import com.example.game.RoundController
import com.example.game.ability.AbilityRegistry
import com.example.game.ability.GoldenSmashAbility
import com.example.game.ai.CpuDecisionEngine
import com.example.game.ai.CpuDifficultyProfile
import com.example.game.result.MatchOutcomeCategory
import com.example.game.result.MatchResult
import com.example.game.result.MatchStatistics
import com.example.game.result.RewardBreakdown
import com.example.game.result.RewardCalculator
import com.example.game.result.RewardConfig
import com.example.game.result.RewardReason
import com.example.leaderboard.InMemoryLeaderboardPersistence
import com.example.leaderboard.LeaderboardRepository
import com.example.leaderboard.LeaderboardTab
import com.example.leaderboard.LeaderboardViewModel
import com.example.leaderboard.RecordedMatchEntry
import com.example.practice.PracticeViewModel
import com.example.settings.AppSettings
import com.example.settings.InMemorySettingsPersistence
import com.example.settings.SettingsRepository
import com.example.shop.PenCatalog
import com.example.shop.PenRarity
import com.example.ui.localization.copyFor
import com.example.ui.theme.MotionPolicy
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import com.example.ui.viewmodel.PenFightViewModel
import kotlin.math.cos
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 8 JVM QA & regression test suite covering:
 * - Local Offline Leaderboard (ranking order, podium, Weekly vs All-Time, persistence,
 *   duplicate matchId protection, VS CPU vs 2-Player separation, empty states)
 * - Economy & Reward Balance (100-coin per-match ceiling, tier progression, shop pricing)
 * - Hard CPU Fairness & Difficulty Hierarchy Regression
 * - Motion Policy & Reduce Motion Compliance
 * - Practice Mode Isolation (wallet & leaderboard untouched)
 * - Bilingual Localization (English & Bangla) Sanity
 */
class Phase8PolishLeaderboardQaTest {

    private val baseNowMillis: Long = 1_750_000_000_000L
    private val oneDayMillis: Long = 24L * 60L * 60L * 1000L

    private fun sampleMatchResult(
        matchId: String,
        mode: GameMode = GameMode.VS_CPU,
        cpuDifficulty: CpuDifficulty? = CpuDifficulty.MEDIUM,
        winnerSlot: PlayerSlot = PlayerSlot.PLAYER_1,
        player1Name: String = "Desk Champ",
        player2Name: String = "Classmate CPU",
        p1Score: Int = if (winnerSlot == PlayerSlot.PLAYER_1) 2 else 1,
        p2Score: Int = if (winnerSlot == PlayerSlot.PLAYER_2) 2 else 1
    ): MatchResult = MatchResult(
        matchId = matchId,
        mode = mode,
        cpuDifficulty = cpuDifficulty,
        outcome = if (winnerSlot == PlayerSlot.PLAYER_1) {
            MatchOutcomeCategory.VICTORY
        } else {
            MatchOutcomeCategory.DEFEAT
        },
        winnerSlot = winnerSlot,
        winnerName = if (winnerSlot == PlayerSlot.PLAYER_1) player1Name else player2Name,
        loserName = if (winnerSlot == PlayerSlot.PLAYER_1) player2Name else player1Name,
        player1Name = player1Name,
        player2Name = player2Name,
        player1Score = p1Score,
        player2Score = p2Score,
        statistics = MatchStatistics(
            totalRoundsPlayed = p1Score + p2Score,
            player1RoundsWon = p1Score,
            player2RoundsWon = p2Score,
            totalFlicks = 8,
            roundHistory = emptyList()
        ),
        reward = RewardBreakdown(totalCoinsEarned = 70, reason = RewardReason.CPU_VICTORY),
        previousCoinBalance = 500,
        updatedCoinBalance = 570,
        rewardClaimed = true
    )

    // =========================================================================
    // 1. LOCAL LEADERBOARD TESTS (1 - 7)
    // =========================================================================

    @Test
    fun test01_emptyLeaderboardHasNoFakeOnlinePlayers() {
        val repo = LeaderboardRepository(
            persistence = InMemoryLeaderboardPersistence(),
            clockMillis = { baseNowMillis }
        )

        val weekly = repo.buildUiState(LeaderboardTab.WEEKLY)
        val allTime = repo.buildUiState(LeaderboardTab.ALL_TIME)

        assertTrue(weekly.isEmpty)
        assertTrue(weekly.rankedRows.isEmpty())
        assertTrue(weekly.podiumEntries.isEmpty())
        assertFalse(weekly.twoPlayerSummary.hasMatches)
        assertEquals(0, weekly.currentPlayerWins)
        assertEquals(0, weekly.currentPlayerLosses)

        assertTrue(allTime.isEmpty)
        assertTrue(allTime.rankedRows.isEmpty())
    }

    @Test
    fun test02_leaderboardRankingOrderAndPodiumHighlightCurrentPlayer() {
        val repo = LeaderboardRepository(
            persistence = InMemoryLeaderboardPersistence(),
            clockMillis = { baseNowMillis }
        )

        // Human wins 3 vs Easy, loses 2 vs Hard, wins 1 vs Medium -> Human: 4W-2L
        // Hard CPU: 2W-0L (rank 2), Easy CPU: 0W-3L (rank 3), Medium CPU: 0W-1L (rank 4)
        repo.recordMatchResult(sampleMatchResult("m1", cpuDifficulty = CpuDifficulty.EASY, winnerSlot = PlayerSlot.PLAYER_1, player2Name = "Rookie CPU"))
        repo.recordMatchResult(sampleMatchResult("m2", cpuDifficulty = CpuDifficulty.EASY, winnerSlot = PlayerSlot.PLAYER_1, player2Name = "Rookie CPU"))
        repo.recordMatchResult(sampleMatchResult("m3", cpuDifficulty = CpuDifficulty.EASY, winnerSlot = PlayerSlot.PLAYER_1, player2Name = "Rookie CPU"))
        repo.recordMatchResult(sampleMatchResult("m4", cpuDifficulty = CpuDifficulty.HARD, winnerSlot = PlayerSlot.PLAYER_2, player2Name = "Master CPU"))
        repo.recordMatchResult(sampleMatchResult("m5", cpuDifficulty = CpuDifficulty.HARD, winnerSlot = PlayerSlot.PLAYER_2, player2Name = "Master CPU"))
        repo.recordMatchResult(sampleMatchResult("m6", cpuDifficulty = CpuDifficulty.MEDIUM, winnerSlot = PlayerSlot.PLAYER_1, player2Name = "Classmate CPU"))

        val state = repo.buildUiState(LeaderboardTab.ALL_TIME)
        assertEquals(4, state.rankedRows.size)
        assertEquals(3, state.podiumEntries.size)

        // Rank 1: Current Player (4W-2L)
        val rank1 = state.rankedRows[0]
        assertEquals(1, rank1.rank)
        assertTrue(rank1.isCurrentPlayer)
        assertFalse(rank1.isLocalCpuRecord)
        assertEquals(4, rank1.wins)
        assertEquals(2, rank1.losses)

        // Rank 2: Master CPU (2W-0L)
        val rank2 = state.rankedRows[1]
        assertEquals(2, rank2.rank)
        assertTrue(rank2.isLocalCpuRecord)
        assertEquals("Master CPU", rank2.displayName)
        assertEquals(2, rank2.wins)
        assertEquals(0, rank2.losses)

        // Rank 3: Rookie CPU (0W-3L, more matches than Medium's 0W-1L)
        val rank3 = state.rankedRows[2]
        assertEquals(3, rank3.rank)
        assertEquals("Rookie CPU", rank3.displayName)
        assertEquals(0, rank3.wins)
        assertEquals(3, rank3.losses)

        // Rank 4: Classmate CPU (0W-1L)
        val rank4 = state.rankedRows[3]
        assertEquals(4, rank4.rank)
        assertEquals("Classmate CPU", rank4.displayName)
    }

    @Test
    fun test03_weeklyRollingSevenDayWindowVsAllTimeStatistics() {
        val repo = LeaderboardRepository(
            persistence = InMemoryLeaderboardPersistence(),
            clockMillis = { baseNowMillis }
        )

        // Old match: 10 days ago (outside 7-day rolling window)
        repo.recordMatchResult(
            result = sampleMatchResult("old_1", cpuDifficulty = CpuDifficulty.EASY, winnerSlot = PlayerSlot.PLAYER_1),
            timestampMillis = baseNowMillis - 10L * oneDayMillis
        )
        // Old match: 8 days ago (outside 7-day rolling window)
        repo.recordMatchResult(
            result = sampleMatchResult("old_2", cpuDifficulty = CpuDifficulty.HARD, winnerSlot = PlayerSlot.PLAYER_2, player2Name = "Master CPU"),
            timestampMillis = baseNowMillis - 8L * oneDayMillis
        )
        // Recent match: 2 days ago (inside Weekly window)
        repo.recordMatchResult(
            result = sampleMatchResult("recent_1", cpuDifficulty = CpuDifficulty.MEDIUM, winnerSlot = PlayerSlot.PLAYER_1),
            timestampMillis = baseNowMillis - 2L * oneDayMillis
        )

        val weekly = repo.buildUiState(LeaderboardTab.WEEKLY, nowMillis = baseNowMillis)
        assertEquals(1, weekly.totalVsCpuMatchesInTab)
        assertEquals(1, weekly.currentPlayerWins)
        assertEquals(0, weekly.currentPlayerLosses)
        // All-time summary counters remain available alongside weekly tab
        assertEquals(2, weekly.currentPlayerAllTimeWins)
        assertEquals(1, weekly.currentPlayerAllTimeLosses)

        val allTime = repo.buildUiState(LeaderboardTab.ALL_TIME, nowMillis = baseNowMillis)
        assertEquals(3, allTime.totalVsCpuMatchesInTab)
        assertEquals(2, allTime.currentPlayerWins)
        assertEquals(1, allTime.currentPlayerLosses)
    }

    @Test
    fun test04_weeklyEmptyStateWhenOnlyOlderMatchesExist() {
        val repo = LeaderboardRepository(
            persistence = InMemoryLeaderboardPersistence(),
            clockMillis = { baseNowMillis }
        )

        repo.recordMatchResult(
            result = sampleMatchResult("ancient_1", winnerSlot = PlayerSlot.PLAYER_1),
            timestampMillis = baseNowMillis - 14L * oneDayMillis
        )

        val weekly = repo.buildUiState(LeaderboardTab.WEEKLY, nowMillis = baseNowMillis)
        val allTime = repo.buildUiState(LeaderboardTab.ALL_TIME, nowMillis = baseNowMillis)

        assertTrue(weekly.isEmpty)
        assertTrue(weekly.rankedRows.isEmpty())
        assertFalse(allTime.isEmpty)
        assertEquals(1, allTime.currentPlayerWins)
    }

    @Test
    fun test05_duplicateMatchIdIsIgnoredByRepositoryAndViewModel() {
        val persistence = InMemoryLeaderboardPersistence()
        val vm = LeaderboardViewModel(
            initialPersistence = persistence,
            clockMillis = { baseNowMillis }
        )
        val match = sampleMatchResult("match_unique_42", winnerSlot = PlayerSlot.PLAYER_1)

        assertTrue(vm.recordCompletedMatch(match, timestampMillis = baseNowMillis))
        assertFalse(vm.recordCompletedMatch(match, timestampMillis = baseNowMillis + 5000L))
        assertFalse(vm.recordCompletedMatch(match.copy(player1Score = 2, player2Score = 0), timestampMillis = baseNowMillis))

        assertEquals(1, persistence.loadRecords().size)
        assertEquals(1, vm.uiState.value.currentPlayerWins)
        assertEquals(1, vm.uiState.value.totalVsCpuMatchesInTab)
    }

    @Test
    fun test06_matchRecordsPersistAcrossRepositoryReload() {
        val sharedPersistence = InMemoryLeaderboardPersistence()
        val firstRepo = LeaderboardRepository(
            persistence = sharedPersistence,
            clockMillis = { baseNowMillis }
        )
        firstRepo.recordMatchResult(sampleMatchResult("persist_1", winnerSlot = PlayerSlot.PLAYER_1))
        firstRepo.recordMatchResult(sampleMatchResult("persist_2", winnerSlot = PlayerSlot.PLAYER_2))

        // Simulate app restart with fresh repository & ViewModel backed by same persistence
        val reloadedVm = LeaderboardViewModel(clockMillis = { baseNowMillis })
        reloadedVm.attachPersistence(sharedPersistence, playerName = "Desk Champ")
        reloadedVm.selectTab(LeaderboardTab.ALL_TIME)

        assertEquals(2, reloadedVm.uiState.value.totalVsCpuMatchesInTab)
        assertEquals(1, reloadedVm.uiState.value.currentPlayerWins)
        assertEquals(1, reloadedVm.uiState.value.currentPlayerLosses)
    }

    @Test
    fun test07_twoPlayerMatchesTrackedSeparatelyWithoutPollutingVsCpuRankings() {
        val repo = LeaderboardRepository(
            persistence = InMemoryLeaderboardPersistence(),
            clockMillis = { baseNowMillis }
        )

        repo.recordMatchResult(
            sampleMatchResult(
                matchId = "2p_1",
                mode = GameMode.TWO_PLAYER,
                cpuDifficulty = null,
                winnerSlot = PlayerSlot.PLAYER_1,
                player1Name = "Arif",
                player2Name = "Nadia"
            )
        )
        repo.recordMatchResult(
            sampleMatchResult(
                matchId = "2p_2",
                mode = GameMode.TWO_PLAYER,
                cpuDifficulty = null,
                winnerSlot = PlayerSlot.PLAYER_1,
                player1Name = "Arif",
                player2Name = "Nadia"
            )
        )
        repo.recordMatchResult(
            sampleMatchResult(
                matchId = "2p_3",
                mode = GameMode.TWO_PLAYER,
                cpuDifficulty = null,
                winnerSlot = PlayerSlot.PLAYER_2,
                player1Name = "Arif",
                player2Name = "Nadia"
            )
        )

        val state = repo.buildUiState(LeaderboardTab.ALL_TIME)
        // VS CPU rankings remain empty — 2-player matches never fake CPU/online leaderboard rows
        assertTrue(state.rankedRows.isEmpty())
        assertEquals(0, state.totalVsCpuMatchesInTab)
        assertFalse(state.isEmpty)

        // Separate 2-Player summary accurately tracks local pass-and-play standings
        assertTrue(state.twoPlayerSummary.hasMatches)
        assertEquals(3, state.twoPlayerSummary.totalMatches)
        assertEquals(2, state.twoPlayerSummary.standings.size)
        assertEquals("Arif", state.twoPlayerSummary.standings[0].playerName)
        assertEquals(2, state.twoPlayerSummary.standings[0].wins)
        assertEquals(1, state.twoPlayerSummary.standings[0].losses)
        assertEquals("Nadia", state.twoPlayerSummary.standings[1].playerName)
        assertEquals(1, state.twoPlayerSummary.standings[1].wins)
        assertEquals(2, state.twoPlayerSummary.standings[1].losses)
    }

    // =========================================================================
    // 2. ECONOMY & REWARD BALANCE TESTS (8 - 9)
    // =========================================================================

    @Test
    fun test08_rewardCalculatorEnforces100CoinMaxCeilingAndTierProgression() {
        val calculator = RewardCalculator(RewardConfig())

        val easyWin = calculator.calculate(GameMode.VS_CPU, CpuDifficulty.EASY, PlayerSlot.PLAYER_1, humanRoundsWon = 2)
        val mediumWin = calculator.calculate(GameMode.VS_CPU, CpuDifficulty.MEDIUM, PlayerSlot.PLAYER_1, humanRoundsWon = 2)
        val hardWin = calculator.calculate(GameMode.VS_CPU, CpuDifficulty.HARD, PlayerSlot.PLAYER_1, humanRoundsWon = 2)
        val twoPlayer = calculator.calculate(GameMode.TWO_PLAYER, null, PlayerSlot.PLAYER_1, humanRoundsWon = 2)

        assertEquals(35, easyWin.totalCoinsEarned)
        assertEquals(70, mediumWin.totalCoinsEarned)
        // Raw Hard win = 75 + 30 = 105 -> capped cleanly at 100 coins per match
        assertEquals(100, hardWin.totalCoinsEarned)
        assertTrue(hardWin.totalCoinsEarned in 80..100)
        assertEquals(0, twoPlayer.totalCoinsEarned)
        assertTrue(easyWin.totalCoinsEarned < mediumWin.totalCoinsEarned)
        assertTrue(mediumWin.totalCoinsEarned < hardWin.totalCoinsEarned)

        // Verify custom cap configuration also works deterministically
        val customCapCalc = RewardCalculator(RewardConfig(maxCoinsPerMatch = 85))
        val cappedHard = customCapCalc.calculate(GameMode.VS_CPU, CpuDifficulty.HARD, PlayerSlot.PLAYER_1, humanRoundsWon = 2)
        assertEquals(85, cappedHard.totalCoinsEarned)
    }

    @Test
    fun test09_shopPricingMatchesRarityProgressionTiers() {
        val pens = PenCatalog.defaultItems()
        val common = pens.filter { it.rarity == PenRarity.COMMON }
        val rare = pens.filter { it.rarity == PenRarity.RARE }
        val epic = pens.filter { it.rarity == PenRarity.EPIC }
        val legendary = pens.filter { it.rarity == PenRarity.LEGENDARY }

        assertTrue(common.isNotEmpty() && common.any { it.priceCoins == 0 } && common.all { it.priceCoins in 0..150 })
        assertTrue(rare.isNotEmpty() && rare.all { it.priceCoins in 250..500 })
        assertTrue(epic.isNotEmpty() && epic.all { it.priceCoins in 750..1200 })
        assertTrue(legendary.isNotEmpty() && legendary.all { it.priceCoins in 1800..2600 })
        assertTrue(common.maxOf { it.priceCoins } < rare.minOf { it.priceCoins })
        assertTrue(rare.maxOf { it.priceCoins } < epic.minOf { it.priceCoins })
        assertTrue(epic.maxOf { it.priceCoins } < legendary.minOf { it.priceCoins })
    }

    // =========================================================================
    // 3. CPU BALANCING & SPECIAL ABILITY REGRESSION TESTS (10 - 11)
    // =========================================================================

    @Test
    fun test10_hardCpuFairnessTuningMaintainsClearDifficultyHierarchyAndAccuracy() {
        val easy = CpuDifficultyProfile.forDifficulty(CpuDifficulty.EASY)
        val medium = CpuDifficultyProfile.forDifficulty(CpuDifficulty.MEDIUM)
        val hard = CpuDifficultyProfile.forDifficulty(CpuDifficulty.HARD)

        // Aim jitter strictly tightens with difficulty, with fair Hard ceiling
        assertTrue(easy.aimJitterMaxDegrees > medium.aimJitterMaxDegrees)
        assertTrue(medium.aimJitterMaxDegrees > hard.aimJitterMaxDegrees)
        assertEquals(3.2f, hard.aimJitterMaxDegrees, 0.01f)
        assertEquals(0.042f, hard.powerJitterRange, 0.001f)
        assertEquals(0.93f, hard.maxPower, 0.001f)

        // Hard CPU still launches purposeful knockout shots toward edge-exposed opponent
        val baseState = RoundController.createInitialGameState(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Master CPU",
                cpuDifficulty = CpuDifficulty.HARD
            )
        )
        val exposedState = baseState.copy(
            match = baseState.match.copy(currentTurn = PlayerSlot.PLAYER_2),
            pen1 = PenState(owner = PlayerSlot.PLAYER_1, x = DeskBounds.RIGHT - 70f, y = DeskBounds.CENTER_Y, angleDeg = 0f),
            pen2 = PenState(owner = PlayerSlot.PLAYER_2, x = DeskBounds.CENTER_X, y = DeskBounds.CENTER_Y, angleDeg = 180f)
        )
        val decision = CpuDecisionEngine(Random(99)).decideShot(exposedState, CpuDifficulty.HARD)
        val launchDirX = cos(Math.toRadians(decision.chosenAngleDeg.toDouble())).toFloat()
        assertTrue("Hard CPU should aim rightward toward edge-exposed player", launchDirX > 0.6f)
        assertTrue("Hard CPU should stay within fair power cap", decision.chosenPowerNormalized <= hard.maxPower + 0.05f)
    }

    @Test
    fun test11_goldenSmashSpecialAbilityRegressionStaysBalanced() {
        assertEquals(GoldenSmashAbility, AbilityRegistry.abilityForPen(PenCatalog.GOLDEN_FOUNTAIN_ID))
        assertEquals(1, GoldenSmashAbility.maxUsesPerMatch)
        assertEquals(2.0f, GoldenSmashAbility.knockbackMultiplier, 0.001f)
    }

    // =========================================================================
    // 4. REDUCE MOTION, PRACTICE ISOLATION & LOCALIZATION TESTS (12 - 14)
    // =========================================================================

    @Test
    fun test12_motionPolicyAndSettingsRespectReduceMotion() {
        // Normal motion
        assertEquals(300, MotionPolicy.effectiveTransitionDurationMs(reduceMotion = false))
        assertTrue(MotionPolicy.shouldRunAmbientAnimation(reduceMotion = false))
        assertEquals(10f, MotionPolicy.effectiveScreenShakeLogicalPx(1.0f, reduceMotion = false), 0.001f)
        assertEquals(5f, MotionPolicy.effectiveScreenShakeLogicalPx(0.5f, reduceMotion = false), 0.001f)

        // Reduce Motion enabled -> fast fade only, zero ambient loops, zero screen shake
        assertEquals(90, MotionPolicy.effectiveTransitionDurationMs(reduceMotion = true))
        assertFalse(MotionPolicy.shouldRunAmbientAnimation(reduceMotion = true))
        assertEquals(0f, MotionPolicy.effectiveScreenShakeLogicalPx(1.0f, reduceMotion = true), 0.001f)

        // Verify persistence round-trip
        val persistence = InMemorySettingsPersistence(AppSettings(reduceMotion = false))
        val vm = PenFightViewModel(initialSettingsPersistence = persistence)
        vm.setReduceMotion(true)
        assertTrue(SettingsRepository(persistence).getSettings().reduceMotion)
    }

    @Test
    fun test13_practiceModeLeavesWalletAndLeaderboardUntouched() {
        val leaderboardPersistence = InMemoryLeaderboardPersistence()
        val leaderboardVm = LeaderboardViewModel(
            initialPersistence = leaderboardPersistence,
            clockMillis = { baseNowMillis }
        )
        val appVm = PenFightViewModel()
        val initialCoins = appVm.uiState.value.coinBalance

        val practiceVm = PracticeViewModel()
        val pen = practiceVm.state.value.playerPen
        assertTrue(practiceVm.onTouchStart(pen.x, pen.y))
        practiceVm.onTouchDrag(pen.x, pen.y + 230f)
        practiceVm.onTouchRelease()
        repeat(200) {
            practiceVm.onFrameTick(0.016f)
        }

        assertEquals(0, practiceVm.state.value.coinsAwarded)
        assertEquals(initialCoins, appVm.uiState.value.coinBalance)
        assertTrue(leaderboardVm.uiState.value.isEmpty)
        assertTrue(leaderboardPersistence.loadRecords().isEmpty())
    }

    @Test
    fun test14_englishAndBanglaLocalizationCoversPhase8LeaderboardAndCoreCopy() {
        val en = copyFor(AppLanguage.ENGLISH)
        val bn = copyFor(AppLanguage.BANGLA)

        val pairs = listOf(
            en.leaderboardTabWeekly to bn.leaderboardTabWeekly,
            en.leaderboardTabAllTime to bn.leaderboardTabAllTime,
            en.leaderboardOfflineBadge to bn.leaderboardOfflineBadge,
            en.leaderboardRankingsHeader to bn.leaderboardRankingsHeader,
            en.leaderboardTwoPlayerTitle to bn.leaderboardTwoPlayerTitle,
            en.leaderboardEmptyTitle to bn.leaderboardEmptyTitle,
            en.leaderboardWeeklyEmptyBody to bn.leaderboardWeeklyEmptyBody,
            en.leaderboardYourRecordTitle to bn.leaderboardYourRecordTitle,
            en.leaderboardTipTitle to bn.leaderboardTipTitle,
            en.winnerLabel to bn.winnerLabel,
            en.coinRewardTitle to bn.coinRewardTitle,
            en.tryAgainButton to bn.tryAgainButton,
            en.shopButton to bn.shopButton,
            en.settingsReduceMotionTitle to bn.settingsReduceMotionTitle
        )

        pairs.forEach { (english, bangla) ->
            assertTrue("English copy must not be blank", english.isNotBlank())
            assertTrue("Bangla copy must not be blank", bangla.isNotBlank())
            assertNotEquals("Bangla translation should differ from English: $english", english, bangla)
        }

        // Bilingual celebratory headings and Bangla banners are always populated
        assertTrue(en.victoryBengaliBanner.isNotBlank())
        assertTrue(bn.victoryBengaliBanner.isNotBlank())
        assertTrue(en.defeatBengaliBanner.isNotBlank())
        assertTrue(bn.defeatBengaliBanner.isNotBlank())
    }

    // =========================================================================
    // 5. LEADERBOARD LIFETIME INTEGRITY REGRESSION TESTS (15 - 18)
    // =========================================================================

    @Test
    fun test15_lifetimeAllTimeStatsNeverDecreaseAfter500MatchHistoryCapAndReload() {
        val persistence = InMemoryLeaderboardPersistence(maxStoredRecords = 500)
        val repo = LeaderboardRepository(
            persistence = persistence,
            clockMillis = { baseNowMillis },
            maxHistorySize = 500
        )

        // Record 525 total matches:
        // - 310 VS CPU wins (200 Easy, 110 Medium)
        // - 195 VS CPU losses (Hard)
        // - 20 TWO_PLAYER matches (12 Arif wins, 8 Nadia wins)
        for (i in 1..200) {
            assertTrue(
                repo.recordMatchResult(
                    sampleMatchResult(
                        matchId = "cap_easy_$i",
                        cpuDifficulty = CpuDifficulty.EASY,
                        winnerSlot = PlayerSlot.PLAYER_1,
                        player2Name = "Rookie CPU"
                    ),
                    timestampMillis = baseNowMillis - (600L - i) * 60_000L
                )
            )
        }
        for (i in 1..110) {
            assertTrue(
                repo.recordMatchResult(
                    sampleMatchResult(
                        matchId = "cap_med_$i",
                        cpuDifficulty = CpuDifficulty.MEDIUM,
                        winnerSlot = PlayerSlot.PLAYER_1,
                        player2Name = "Classmate CPU"
                    ),
                    timestampMillis = baseNowMillis - (400L - i) * 60_000L
                )
            )
        }
        for (i in 1..195) {
            assertTrue(
                repo.recordMatchResult(
                    sampleMatchResult(
                        matchId = "cap_hard_$i",
                        cpuDifficulty = CpuDifficulty.HARD,
                        winnerSlot = PlayerSlot.PLAYER_2,
                        player2Name = "Master CPU"
                    ),
                    timestampMillis = baseNowMillis - (250L - i) * 60_000L
                )
            )
        }
        for (i in 1..20) {
            val winner = if (i <= 12) PlayerSlot.PLAYER_1 else PlayerSlot.PLAYER_2
            assertTrue(
                repo.recordMatchResult(
                    sampleMatchResult(
                        matchId = "cap_2p_$i",
                        mode = GameMode.TWO_PLAYER,
                        cpuDifficulty = null,
                        winnerSlot = winner,
                        player1Name = "Arif",
                        player2Name = "Nadia"
                    ),
                    timestampMillis = baseNowMillis - (30L - i) * 60_000L
                )
            )
        }

        // Recent rolling history is capped at 500 entries (oldest 25 Easy wins pruned)
        assertEquals(500, repo.getAllRecords().size)
        assertEquals(500, persistence.loadRecords().size)

        // Simulate full app restart with fresh repository backed by same persistence
        val reloadedRepo = LeaderboardRepository(
            persistence = persistence,
            clockMillis = { baseNowMillis },
            maxHistorySize = 500
        )
        val allTime = reloadedRepo.buildUiState(LeaderboardTab.ALL_TIME, nowMillis = baseNowMillis)

        // Lifetime All-Time totals NEVER decreased despite 25 pruned history records
        assertEquals(310, allTime.currentPlayerWins)
        assertEquals(195, allTime.currentPlayerLosses)
        assertEquals(505, allTime.totalVsCpuMatchesInTab)
        assertEquals(310, allTime.currentPlayerAllTimeWins)
        assertEquals(195, allTime.currentPlayerAllTimeLosses)

        val rookieRow = allTime.rankedRows.first { it.displayName == "Rookie CPU" }
        assertEquals(0, rookieRow.wins)
        assertEquals(200, rookieRow.losses)

        assertEquals(20, allTime.twoPlayerSummary.totalMatches)
        assertEquals("Arif", allTime.twoPlayerSummary.standings[0].playerName)
        assertEquals(12, allTime.twoPlayerSummary.standings[0].wins)
        assertEquals(8, allTime.twoPlayerSummary.standings[0].losses)
    }

    @Test
    fun test16_duplicateMatchIdCannotInflateStatsEvenAfterPruningOutOfHistory() {
        val persistence = InMemoryLeaderboardPersistence(maxStoredRecords = 5)
        val repo = LeaderboardRepository(
            persistence = persistence,
            clockMillis = { baseNowMillis },
            maxHistorySize = 5
        )

        for (i in 1..10) {
            assertTrue(
                repo.recordMatchResult(
                    sampleMatchResult(matchId = "pruned_id_$i", winnerSlot = PlayerSlot.PLAYER_1),
                    timestampMillis = baseNowMillis - (12L - i) * 60_000L
                )
            )
        }

        // pruned_id_1 is no longer in the 5-entry recent history
        assertEquals(5, repo.getAllRecords().size)
        assertFalse(repo.getAllRecords().any { it.matchId == "pruned_id_1" })

        // Re-submitting pruned_id_1 MUST be rejected and NOT inflate lifetime totals
        assertFalse(
            repo.recordMatchResult(
                sampleMatchResult(matchId = "pruned_id_1", winnerSlot = PlayerSlot.PLAYER_1),
                timestampMillis = baseNowMillis
            )
        )

        val reloaded = LeaderboardRepository(
            persistence = persistence,
            clockMillis = { baseNowMillis },
            maxHistorySize = 5
        )
        assertFalse(
            reloaded.recordMatchResult(
                sampleMatchResult(matchId = "pruned_id_1", winnerSlot = PlayerSlot.PLAYER_1),
                timestampMillis = baseNowMillis
            )
        )

        val allTime = reloaded.buildUiState(LeaderboardTab.ALL_TIME, nowMillis = baseNowMillis)
        assertEquals(10, allTime.currentPlayerWins)
        assertEquals(0, allTime.currentPlayerLosses)
    }

    @Test
    fun test17_legacyPreAggregateDataAutoMigratesWithoutLosingStats() {
        // Simulate an install upgrading from Phase 8: records exist, lifetimeStats == null
        val legacyRecords = listOf(
            RecordedMatchEntry(
                matchId = "legacy_1",
                timestampMillis = baseNowMillis - 20L * oneDayMillis,
                mode = GameMode.VS_CPU,
                cpuDifficulty = CpuDifficulty.MEDIUM,
                player1Name = "Desk Champ",
                player2Name = "Classmate CPU",
                winnerSlot = PlayerSlot.PLAYER_1,
                player1Score = 2,
                player2Score = 0
            ),
            RecordedMatchEntry(
                matchId = "legacy_2",
                timestampMillis = baseNowMillis - 15L * oneDayMillis,
                mode = GameMode.VS_CPU,
                cpuDifficulty = CpuDifficulty.HARD,
                player1Name = "Desk Champ",
                player2Name = "Master CPU",
                winnerSlot = PlayerSlot.PLAYER_2,
                player1Score = 1,
                player2Score = 2
            ),
            RecordedMatchEntry(
                matchId = "legacy_2p",
                timestampMillis = baseNowMillis - 12L * oneDayMillis,
                mode = GameMode.TWO_PLAYER,
                cpuDifficulty = null,
                player1Name = "Sadia",
                player2Name = "Rafi",
                winnerSlot = PlayerSlot.PLAYER_1,
                player1Score = 2,
                player2Score = 1
            )
        )
        val persistence = InMemoryLeaderboardPersistence(
            initialRecords = legacyRecords,
            initialLifetimeStats = null
        )

        val repo = LeaderboardRepository(
            persistence = persistence,
            clockMillis = { baseNowMillis }
        )

        // Legacy data migrated automatically & persisted
        assertTrue(persistence.loadLifetimeStats() != null)
        // Duplicate of legacy match ID rejected
        assertFalse(repo.recordMatchResult(sampleMatchResult("legacy_1", winnerSlot = PlayerSlot.PLAYER_1)))
        // New match accumulates cleanly on top of migrated totals
        assertTrue(
            repo.recordMatchResult(
                sampleMatchResult("post_migration_1", winnerSlot = PlayerSlot.PLAYER_1),
                timestampMillis = baseNowMillis - oneDayMillis
            )
        )

        val allTime = repo.buildUiState(LeaderboardTab.ALL_TIME, nowMillis = baseNowMillis)
        assertEquals(2, allTime.currentPlayerWins)
        assertEquals(1, allTime.currentPlayerLosses)
        assertEquals(1, allTime.twoPlayerSummary.totalMatches)
        assertEquals("Sadia", allTime.twoPlayerSummary.standings.first().playerName)
    }

    @Test
    fun test18_weeklyTabUsesRollingSevenDayFilterWhilePreservingLifetimeTotals() {
        val persistence = InMemoryLeaderboardPersistence(maxStoredRecords = 5)
        val repo = LeaderboardRepository(
            persistence = persistence,
            clockMillis = { baseNowMillis },
            maxHistorySize = 5
        )

        // 4 pruned old matches (20 days ago)
        for (i in 1..4) {
            repo.recordMatchResult(
                sampleMatchResult("pruned_old_$i", winnerSlot = PlayerSlot.PLAYER_1),
                timestampMillis = baseNowMillis - 20L * oneDayMillis
            )
        }
        // 3 retained old matches (10 days ago — inside 5-match cap, outside 7-day Weekly window)
        for (i in 1..3) {
            repo.recordMatchResult(
                sampleMatchResult("retained_old_$i", winnerSlot = PlayerSlot.PLAYER_2),
                timestampMillis = baseNowMillis - 10L * oneDayMillis
            )
        }
        // 2 recent matches (1 day ago — inside 7-day Weekly window)
        repo.recordMatchResult(
            sampleMatchResult("recent_win_1", winnerSlot = PlayerSlot.PLAYER_1),
            timestampMillis = baseNowMillis - 1L * oneDayMillis
        )
        repo.recordMatchResult(
            sampleMatchResult("recent_loss_1", winnerSlot = PlayerSlot.PLAYER_2),
            timestampMillis = baseNowMillis - 1L * oneDayMillis
        )

        val weekly = repo.buildUiState(LeaderboardTab.WEEKLY, nowMillis = baseNowMillis)
        assertEquals(1, weekly.currentPlayerWins)
        assertEquals(1, weekly.currentPlayerLosses)
        assertEquals(2, weekly.totalVsCpuMatchesInTab)
        // All-Time summary still reflects all 9 lifetime matches (5W - 4L)
        assertEquals(5, weekly.currentPlayerAllTimeWins)
        assertEquals(4, weekly.currentPlayerAllTimeLosses)

        val allTime = repo.buildUiState(LeaderboardTab.ALL_TIME, nowMillis = baseNowMillis)
        assertEquals(5, allTime.currentPlayerWins)
        assertEquals(4, allTime.currentPlayerLosses)
        assertEquals(9, allTime.totalVsCpuMatchesInTab)
    }
}
