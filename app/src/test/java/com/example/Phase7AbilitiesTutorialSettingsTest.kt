package com.example

import com.example.game.DeskBounds
import com.example.game.GamePhysics
import com.example.game.MatchPhase
import com.example.game.PenFightGameViewModel
import com.example.game.PenState
import com.example.game.PlayerSlot
import com.example.game.RoundController
import com.example.game.ability.AbilityManager
import com.example.game.ability.AbilityRegistry
import com.example.game.ability.GoldenSmashAbility
import com.example.game.ability.ShotKnockbackModifier
import com.example.game.ai.CpuDecisionEngine
import com.example.practice.PracticeViewModel
import com.example.settings.AppSettings
import com.example.settings.AudioSettings
import com.example.settings.InMemorySettingsPersistence
import com.example.settings.SettingsRepository
import com.example.shop.PenCatalog
import com.example.tutorial.TutorialCatalog
import com.example.tutorial.TutorialStepType
import com.example.tutorial.TutorialViewModel
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.MatchConfig
import com.example.ui.viewmodel.PenFightViewModel
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 7 JVM unit tests covering:
 *  - Special Pen Abilities (Golden Smash eligibility, activation, consumption, aim cancel,
 *    duplicate/phase guards, 2x knockback modifier, match reset, round persistence, CPU fairness)
 *  - Interactive Tutorial (4 steps, Next/Previous, Skip, persistence, first-run auto-show)
 *  - Settings Persistence (Audio toggles, volume sliders + clamping, language, vibration, reduce motion)
 *  - Practice Mode Safety (zero coins, zero match/wallet stats mutation, zero ability consumption)
 */
class Phase7AbilitiesTutorialSettingsTest {

    // =========================================================================
    // SPECIAL ABILITIES TESTS (1 - 9)
    // =========================================================================

    @Test
    fun test01_goldenSmashEligibilityRequiresGoldenFountain() {
        assertEquals(GoldenSmashAbility, AbilityRegistry.abilityForPen(PenCatalog.GOLDEN_FOUNTAIN_ID))
        assertNull(AbilityRegistry.abilityForPen(PenCatalog.CLASSIC_BALL_PEN_ID))
        assertNull(AbilityRegistry.abilityForPen(PenCatalog.RUBBER_GRIP_PEN_ID))
        assertNull(AbilityRegistry.abilityForPen(PenCatalog.SPEEDY_GEL_ID))
        assertNull(AbilityRegistry.abilityForPen(PenCatalog.STEEL_ROD_ID))

        val classicState = RoundController.createInitialGameState(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Rookie CPU",
                cpuDifficulty = CpuDifficulty.EASY,
                equippedPenId = PenCatalog.CLASSIC_BALL_PEN_ID
            )
        )
        assertFalse(classicState.abilities.player1.hasEligibleAbility)
        assertEquals(0, classicState.abilities.player1.remainingUses)
        assertFalse(AbilityManager.canActivate(classicState, PlayerSlot.PLAYER_1))

        val goldenState = RoundController.createInitialGameState(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Rookie CPU",
                cpuDifficulty = CpuDifficulty.EASY,
                equippedPenId = PenCatalog.GOLDEN_FOUNTAIN_ID
            )
        )
        assertTrue(goldenState.abilities.player1.hasEligibleAbility)
        assertEquals(1, goldenState.abilities.player1.remainingUses)
        assertTrue(AbilityManager.canActivate(goldenState, PlayerSlot.PLAYER_1))
    }

    @Test
    fun test02_goldenSmashActivationArmsBeforeFlick() {
        val vm = PenFightGameViewModel()
        vm.initializeMatch(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Rookie CPU",
                cpuDifficulty = CpuDifficulty.EASY,
                equippedPenId = PenCatalog.GOLDEN_FOUNTAIN_ID
            )
        )

        val activated = vm.activateSpecialAbility()
        assertTrue(activated)
        val p1Ability = vm.gameState.value.abilities.player1
        assertTrue(p1Ability.isArmed)
        assertFalse(p1Ability.isShotCharged)
        assertEquals(1, p1Ability.remainingUses)
        assertEquals(GoldenSmashAbility.knockbackMultiplier, p1Ability.activeKnockbackMultiplier, 0.001f)
    }

    @Test
    fun test03_goldenSmashConsumedOnlyOnValidFlickLaunch() {
        val vm = PenFightGameViewModel()
        vm.initializeMatch(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Rookie CPU",
                cpuDifficulty = CpuDifficulty.EASY,
                equippedPenId = PenCatalog.GOLDEN_FOUNTAIN_ID
            )
        )

        assertTrue(vm.activateSpecialAbility())
        val pen1 = vm.gameState.value.pen1

        // Perform valid backward slingshot drag & release
        assertTrue(vm.onTouchStart(pen1.x, pen1.y))
        vm.onTouchDrag(pen1.x, pen1.y + 180f)
        vm.onTouchRelease()

        val afterLaunch = vm.gameState.value
        assertEquals(MatchPhase.SIMULATING, afterLaunch.match.phase)
        assertEquals(0, afterLaunch.abilities.player1.remainingUses)
        assertFalse(afterLaunch.abilities.player1.isArmed)
        assertTrue(afterLaunch.abilities.player1.isShotCharged)
        assertTrue(afterLaunch.abilities.activeShotModifier().isBoosted)
    }

    @Test
    fun test04_cancelledAimDoesNotConsumeGoldenSmash() {
        val vm = PenFightGameViewModel()
        vm.initializeMatch(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Rookie CPU",
                cpuDifficulty = CpuDifficulty.EASY,
                equippedPenId = PenCatalog.GOLDEN_FOUNTAIN_ID
            )
        )

        assertTrue(vm.activateSpecialAbility())
        val pen1 = vm.gameState.value.pen1

        // 1) Release below launch threshold (too tiny drag)
        assertTrue(vm.onTouchStart(pen1.x, pen1.y))
        vm.onTouchDrag(pen1.x, pen1.y + 5f)
        vm.onTouchRelease()

        assertEquals(MatchPhase.READY_FOR_FLICK, vm.gameState.value.match.phase)
        assertEquals(1, vm.gameState.value.abilities.player1.remainingUses)
        assertTrue(vm.gameState.value.abilities.player1.isArmed)

        // 2) Explicit pointer cancel while aiming
        assertTrue(vm.onTouchStart(pen1.x, pen1.y))
        vm.onTouchDrag(pen1.x, pen1.y + 150f)
        vm.onTouchCancel()

        assertEquals(MatchPhase.READY_FOR_FLICK, vm.gameState.value.match.phase)
        assertEquals(1, vm.gameState.value.abilities.player1.remainingUses)
        assertTrue(vm.gameState.value.abilities.player1.isArmed)
    }

    @Test
    fun test05_doubleActivationAndInvalidStateGuardsPreventAbuse() {
        val vm = PenFightGameViewModel()
        vm.initializeMatch(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Rookie CPU",
                cpuDifficulty = CpuDifficulty.EASY,
                equippedPenId = PenCatalog.GOLDEN_FOUNTAIN_ID
            )
        )

        // Blocked while paused
        vm.pauseGame()
        assertFalse(vm.activateSpecialAbility())
        vm.resumeGame()

        // First valid activation succeeds; duplicate activation blocked
        assertTrue(vm.activateSpecialAbility())
        assertFalse(vm.activateSpecialAbility())

        // Execute valid flick -> remainingUses becomes 0
        val pen1 = vm.gameState.value.pen1
        assertTrue(vm.onTouchStart(pen1.x, pen1.y))
        vm.onTouchDrag(pen1.x, pen1.y + 160f)
        vm.onTouchRelease()

        // Blocked while moving
        assertFalse(vm.activateSpecialAbility())

        // Blocked on CPU turn
        val cpuTurnState = vm.gameState.value.copy(
            match = vm.gameState.value.match.copy(
                currentTurn = PlayerSlot.PLAYER_2,
                phase = MatchPhase.READY_FOR_FLICK
            ),
            pen1 = vm.gameState.value.pen1.copy(vx = 0f, vy = 0f, angularVelocity = 0f),
            pen2 = vm.gameState.value.pen2.copy(vx = 0f, vy = 0f, angularVelocity = 0f)
        )
        assertFalse(AbilityManager.canActivate(cpuTurnState, PlayerSlot.PLAYER_2, allowCpu = false))
    }

    @Test
    fun test06_goldenSmashAppliesTwoTimesKnockbackWithoutMutatingGlobalPhysics() {
        val attacker = PenState(
            owner = PlayerSlot.PLAYER_1,
            x = DeskBounds.CENTER_X,
            y = DeskBounds.CENTER_Y + 42f,
            vx = 0f,
            vy = -650f,
            angleDeg = 0f
        )
        val defender = PenState(
            owner = PlayerSlot.PLAYER_2,
            x = DeskBounds.CENTER_X,
            y = DeskBounds.CENTER_Y,
            vx = 0f,
            vy = 0f,
            angleDeg = 180f
        )

        val normalStep = GamePhysics.step(
            pen1 = attacker,
            pen2 = defender,
            rawDtSeconds = 0.016f,
            currentSlowMoTimer = 0f,
            currentShake = 0f,
            currentImpact = null,
            knockbackModifier = ShotKnockbackModifier.NONE
        )

        val smashStep = GamePhysics.step(
            pen1 = attacker,
            pen2 = defender,
            rawDtSeconds = 0.016f,
            currentSlowMoTimer = 0f,
            currentShake = 0f,
            currentImpact = null,
            knockbackModifier = ShotKnockbackModifier(
                attackerSlot = PlayerSlot.PLAYER_1,
                multiplier = GoldenSmashAbility.knockbackMultiplier
            )
        )

        assertTrue(normalStep.hadCollision)
        assertFalse(normalStep.knockbackBoostApplied)
        assertTrue(smashStep.hadCollision)
        assertTrue(smashStep.knockbackBoostApplied)
        assertNotNull(smashStep.impact)
        assertTrue(smashStep.impact!!.isSpecialSmash)

        val normalDefenderSpeed = hypot(normalStep.pen2.vx, normalStep.pen2.vy)
        val smashDefenderSpeed = hypot(smashStep.pen2.vx, smashStep.pen2.vy)
        assertTrue(
            "Expected ~2x knockback on opponent pen (normal=$normalDefenderSpeed, smash=$smashDefenderSpeed)",
            smashDefenderSpeed > normalDefenderSpeed * 1.80f && smashDefenderSpeed <= normalDefenderSpeed * 2.15f
        )

        // Verify unrelated subsequent collision after clearing modifier returns exact standard 1x physics
        val followUpNormal = GamePhysics.step(
            pen1 = attacker,
            pen2 = defender,
            rawDtSeconds = 0.016f,
            currentSlowMoTimer = 0f,
            currentShake = 0f,
            currentImpact = null,
            knockbackModifier = ShotKnockbackModifier.NONE
        )
        val followUpSpeed = hypot(followUpNormal.pen2.vx, followUpNormal.pen2.vy)
        assertEquals(normalDefenderSpeed, followUpSpeed, 0.01f)
    }

    @Test
    fun test07_goldenSmashResetsOnNewMatch() {
        val vm = PenFightGameViewModel()
        val config = MatchConfig(
            mode = GameMode.VS_CPU,
            player1Name = "Desk Champ",
            player2Name = "Rookie CPU",
            cpuDifficulty = CpuDifficulty.EASY,
            equippedPenId = PenCatalog.GOLDEN_FOUNTAIN_ID
        )
        vm.initializeMatch(config)

        assertTrue(vm.activateSpecialAbility())
        val pen1 = vm.gameState.value.pen1
        assertTrue(vm.onTouchStart(pen1.x, pen1.y))
        vm.onTouchDrag(pen1.x, pen1.y + 170f)
        vm.onTouchRelease()
        assertEquals(0, vm.gameState.value.abilities.player1.remainingUses)

        // Restart / start new match -> ability resets cleanly back to 1 use
        vm.restartMatch()
        assertEquals(1, vm.gameState.value.abilities.player1.remainingUses)
        assertFalse(vm.gameState.value.abilities.player1.isArmed)
        assertFalse(vm.gameState.value.abilities.player1.isShotCharged)
    }

    @Test
    fun test08_goldenSmashPersistsUsedStateAcrossRoundRestartsWithinSameMatch() {
        val initial = RoundController.createInitialGameState(
            MatchConfig(
                mode = GameMode.TWO_PLAYER,
                player1Name = "Arif",
                player2Name = "Nadia",
                equippedPenId = PenCatalog.GOLDEN_FOUNTAIN_ID,
                player2PenId = PenCatalog.CLASSIC_BALL_PEN_ID
            )
        )

        val armed = AbilityManager.activate(initial, PlayerSlot.PLAYER_1)
        val launchedAbilities = AbilityManager.onValidFlickLaunched(armed.abilities, PlayerSlot.PLAYER_1)
        val spentState = armed.copy(abilities = launchedAbilities)
        assertEquals(0, spentState.abilities.player1.remainingUses)

        // Simulate Player 1 winning Round 1, then advancing to Round 2 in the SAME match
        val round1Won = spentState.copy(
            pen2 = spentState.pen2.copy(isOutOfBounds = true, fallProgress = 1f)
        )
        val evaluatedMatch = RoundController.evaluateAfterSettled(
            match = round1Won.match,
            pen1 = round1Won.pen1,
            pen2 = round1Won.pen2
        )
        assertEquals(MatchPhase.ROUND_OVER, evaluatedMatch.phase)

        val round2State = RoundController.advanceToNextRound(round1Won.copy(match = evaluatedMatch))
        assertEquals(2, round2State.match.currentRound)
        assertEquals(0, round2State.abilities.player1.remainingUses)
        assertFalse(round2State.abilities.player1.isArmed)
        assertFalse(round2State.abilities.player1.isShotCharged)
        assertFalse(AbilityManager.canActivate(round2State, PlayerSlot.PLAYER_1))
    }

    @Test
    fun test09_cpuObeysIdenticalSpecialAbilityRulesWhenEquipped() {
        // CPU without Golden Fountain cannot activate
        val cpuClassic = RoundController.createInitialGameState(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Master CPU",
                cpuDifficulty = CpuDifficulty.HARD,
                equippedPenId = PenCatalog.CLASSIC_BALL_PEN_ID,
                player2PenId = PenCatalog.CLASSIC_BALL_PEN_ID
            )
        ).let { s -> s.copy(match = s.match.copy(currentTurn = PlayerSlot.PLAYER_2)) }

        val engine = CpuDecisionEngine(random = Random(42))
        val classicDecision = engine.decideShot(cpuClassic, CpuDifficulty.HARD)
        assertFalse(classicDecision.shouldActivateAbility)
        assertFalse(AbilityManager.canActivate(cpuClassic, PlayerSlot.PLAYER_2, allowCpu = true))

        // CPU with Golden Fountain gets exactly 1 use per match and cannot reuse once spent
        val cpuGolden = RoundController.createInitialGameState(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Master CPU",
                cpuDifficulty = CpuDifficulty.HARD,
                equippedPenId = PenCatalog.CLASSIC_BALL_PEN_ID,
                player2PenId = PenCatalog.GOLDEN_FOUNTAIN_ID
            )
        ).let { s -> s.copy(match = s.match.copy(currentTurn = PlayerSlot.PLAYER_2)) }

        assertTrue(AbilityManager.canActivate(cpuGolden, PlayerSlot.PLAYER_2, allowCpu = true))
        val armedCpu = AbilityManager.activate(cpuGolden, PlayerSlot.PLAYER_2, allowCpu = true)
        val launchedCpu = armedCpu.copy(
            abilities = AbilityManager.onValidFlickLaunched(armedCpu.abilities, PlayerSlot.PLAYER_2)
        )
        assertEquals(0, launchedCpu.abilities.player2.remainingUses)
        assertFalse(AbilityManager.canActivate(launchedCpu, PlayerSlot.PLAYER_2, allowCpu = true))
        val secondDecision = engine.decideShot(launchedCpu, CpuDifficulty.HARD)
        assertFalse(secondDecision.shouldActivateAbility)
    }

    // =========================================================================
    // TUTORIAL TESTS (10 - 14)
    // =========================================================================

    @Test
    fun test10_tutorialContainsFourStepsDragAimReleaseWin() {
        val pages = TutorialCatalog.pages
        assertEquals(4, pages.size)
        assertEquals(
            listOf(
                TutorialStepType.DRAG,
                TutorialStepType.AIM,
                TutorialStepType.RELEASE,
                TutorialStepType.WIN
            ),
            pages.map { it.type }
        )
        pages.forEach { page ->
            assertTrue(page.titleEn.isNotBlank())
            assertTrue(page.titleBn.isNotBlank())
            assertTrue(page.bodyEn.isNotBlank())
            assertTrue(page.bodyBn.isNotBlank())
        }
    }

    @Test
    fun test11_tutorialNextAndPreviousNavigationRespectBounds() {
        val repo = SettingsRepository(InMemorySettingsPersistence())
        val vm = TutorialViewModel(repo)

        assertEquals(0, vm.uiState.value.currentIndex)
        assertTrue(vm.uiState.value.isFirstStep)
        assertFalse(vm.previousStep()) // cannot go before 0

        assertTrue(vm.nextStep())
        assertEquals(1, vm.uiState.value.currentIndex)
        assertTrue(vm.nextStep())
        assertEquals(2, vm.uiState.value.currentIndex)
        assertTrue(vm.nextStep())
        assertEquals(3, vm.uiState.value.currentIndex)
        assertTrue(vm.uiState.value.isLastStep)
        assertFalse(vm.nextStep()) // cannot go past last

        assertTrue(vm.previousStep())
        assertEquals(2, vm.uiState.value.currentIndex)
    }

    @Test
    fun test12_tutorialSkipMarksCompleted() {
        val persistence = InMemorySettingsPersistence(AppSettings(tutorialCompleted = false))
        val repo = SettingsRepository(persistence)
        val vm = TutorialViewModel(repo)

        assertFalse(vm.uiState.value.isCompleted)
        vm.skipTutorial()

        assertTrue(vm.uiState.value.isCompleted)
        assertTrue(repo.getSettings().tutorialCompleted)
        assertTrue(persistence.loadSettings().tutorialCompleted)
    }

    @Test
    fun test13_tutorialCompletionPersistsAcrossRepositoryReload() {
        val persistence = InMemorySettingsPersistence(AppSettings(tutorialCompleted = false))
        val firstRepo = SettingsRepository(persistence)
        val firstVm = TutorialViewModel(firstRepo)

        firstVm.finishTutorial()

        val reloadedRepo = SettingsRepository(persistence)
        val reloadedVm = TutorialViewModel(reloadedRepo)
        assertTrue(reloadedRepo.getSettings().tutorialCompleted)
        assertTrue(reloadedVm.uiState.value.isCompleted)
    }

    @Test
    fun test14_firstRunAutoShowTriggersOnceAndSkipsSubsequentLaunches() {
        val persistence = InMemorySettingsPersistence(AppSettings(tutorialCompleted = false))
        val repo = SettingsRepository(persistence)
        val vm = TutorialViewModel(repo)

        // First launch: should auto-show tutorial
        assertTrue(vm.shouldAutoShowOnLaunch())

        // After completion: subsequent launches go straight to Main Menu
        vm.finishTutorial()
        val subsequentVm = TutorialViewModel(SettingsRepository(persistence))
        assertFalse(subsequentVm.shouldAutoShowOnLaunch())
    }

    // =========================================================================
    // SETTINGS PERSISTENCE TESTS (15 - 19)
    // =========================================================================

    @Test
    fun test15_audioTogglePersistenceSavesMusicAndSfxIndependently() {
        val persistence = InMemorySettingsPersistence()
        val vm = PenFightViewModel(initialSettingsPersistence = persistence)

        vm.setMusicEnabled(false)
        vm.setSfxEnabled(true)

        val reloaded = SettingsRepository(persistence).getSettings()
        assertFalse(reloaded.audio.musicEnabled)
        assertTrue(reloaded.audio.sfxEnabled)

        vm.setSfxEnabled(false)
        val reloaded2 = SettingsRepository(persistence).getSettings()
        assertFalse(reloaded2.audio.musicEnabled)
        assertFalse(reloaded2.audio.sfxEnabled)
    }

    @Test
    fun test16_volumeSliderPersistenceClampsAndReloads() {
        val persistence = InMemorySettingsPersistence()
        val vm = PenFightViewModel(initialSettingsPersistence = persistence)

        vm.setMusicVolume(0.35f)
        vm.setSfxVolume(1.4f) // clamped to 1.0f

        val reloaded = SettingsRepository(persistence).getSettings()
        assertEquals(0.35f, reloaded.audio.musicVolume, 0.001f)
        assertEquals(1.0f, reloaded.audio.sfxVolume, 0.001f)

        vm.setMusicVolume(-0.25f) // clamped to 0.0f
        assertEquals(0.0f, SettingsRepository(persistence).getSettings().audio.musicVolume, 0.001f)
    }

    @Test
    fun test17_languageSettingPersistsAndUpdatesImmediately() {
        val persistence = InMemorySettingsPersistence()
        val vm = PenFightViewModel(initialSettingsPersistence = persistence)

        assertEquals(AppLanguage.ENGLISH, vm.uiState.value.language)
        vm.setLanguage(AppLanguage.BANGLA)
        assertEquals(AppLanguage.BANGLA, vm.uiState.value.language)

        val reloaded = PenFightViewModel(initialSettingsPersistence = persistence)
        assertEquals(AppLanguage.BANGLA, reloaded.uiState.value.language)
    }

    @Test
    fun test18_vibrationTogglePersistsAcrossReload() {
        val persistence = InMemorySettingsPersistence(AppSettings(vibrationEnabled = true))
        val vm = PenFightViewModel(initialSettingsPersistence = persistence)

        vm.setVibrationEnabled(false)
        assertFalse(vm.uiState.value.vibrationEnabled)

        val reloaded = SettingsRepository(persistence).getSettings()
        assertFalse(reloaded.vibrationEnabled)
    }

    @Test
    fun test19_reduceMotionSettingPersistsAcrossReload() {
        val persistence = InMemorySettingsPersistence(AppSettings(reduceMotion = false))
        val vm = PenFightViewModel(initialSettingsPersistence = persistence)

        vm.setReduceMotion(true)
        assertTrue(vm.uiState.value.reduceMotion)

        val reloaded = SettingsRepository(persistence).getSettings()
        assertTrue(reloaded.reduceMotion)
    }

    // =========================================================================
    // PRACTICE MODE TESTS (20 - 22)
    // =========================================================================

    @Test
    fun test20_practiceModeDoesNotAwardCoins() {
        val practiceVm = PracticeViewModel()
        val pen = practiceVm.state.value.playerPen

        assertTrue(practiceVm.onTouchStart(pen.x, pen.y))
        practiceVm.onTouchDrag(pen.x, pen.y + 240f)
        practiceVm.onTouchRelease()

        repeat(240) {
            practiceVm.onFrameTick(0.016f)
        }

        assertEquals(0, practiceVm.state.value.coinsAwarded)
        assertTrue(practiceVm.state.value.flickAttempts >= 1)
    }

    @Test
    fun test21_practiceModeDoesNotModifyWalletOrMatchStats() {
        val appVm = PenFightViewModel()
        val initialCoins = appVm.uiState.value.coinBalance
        val initialMatchConfig = appVm.uiState.value.activeMatchConfig
        val initialSessionNonce = appVm.uiState.value.matchSessionNonce

        val practiceVm = PracticeViewModel()
        val pen = practiceVm.state.value.playerPen
        assertTrue(practiceVm.onTouchStart(pen.x, pen.y))
        practiceVm.onTouchDrag(pen.x, pen.y + 220f)
        practiceVm.onTouchRelease()
        repeat(180) {
            practiceVm.onFrameTick(0.016f)
        }
        practiceVm.restartPractice()

        assertEquals(initialCoins, appVm.uiState.value.coinBalance)
        assertEquals(initialMatchConfig, appVm.uiState.value.activeMatchConfig)
        assertEquals(initialSessionNonce, appVm.uiState.value.matchSessionNonce)
        assertEquals(0, practiceVm.state.value.coinsAwarded)
    }

    @Test
    fun test22_practiceModeDoesNotConsumeSpecialAbilities() {
        val matchVm = PenFightGameViewModel()
        matchVm.initializeMatch(
            MatchConfig(
                mode = GameMode.VS_CPU,
                player1Name = "Desk Champ",
                player2Name = "Rookie CPU",
                cpuDifficulty = CpuDifficulty.EASY,
                equippedPenId = PenCatalog.GOLDEN_FOUNTAIN_ID
            )
        )
        assertEquals(1, matchVm.gameState.value.abilities.player1.remainingUses)

        val practiceVm = PracticeViewModel()
        val pen = practiceVm.state.value.playerPen
        assertTrue(practiceVm.onTouchStart(pen.x, pen.y))
        practiceVm.onTouchDrag(pen.x, pen.y + 210f)
        practiceVm.onTouchRelease()
        repeat(150) {
            practiceVm.onFrameTick(0.016f)
        }

        assertFalse(practiceVm.state.value.specialAbilityConsumed)
        assertEquals(1, matchVm.gameState.value.abilities.player1.remainingUses)
    }
}
