package com.example.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.audio.HapticCue
import com.example.audio.HapticManager
import com.example.audio.LocalHapticPlayer
import com.example.audio.LocalSoundPlayer
import com.example.audio.SoundEffect
import com.example.audio.SoundManager
import com.example.game.result.MatchResultDestination
import com.example.game.result.MatchResultViewModel
import com.example.game.result.SharedPreferencesWalletPersistence
import com.example.leaderboard.LeaderboardViewModel
import com.example.leaderboard.SharedPreferencesLeaderboardPersistence
import com.example.settings.SharedPreferencesSettingsPersistence
import com.example.shop.PurchaseResult
import com.example.shop.SharedPreferencesShopPersistence
import com.example.shop.ShopViewModel
import com.example.tutorial.TutorialViewModel
import com.example.ui.layout.LocalDeskTheme
import com.example.ui.localization.copyFor
import com.example.ui.navigation.PenFightRoutes
import com.example.ui.screens.ArenaStageScreen
import com.example.ui.screens.DefeatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.PenDetailsScreen
import com.example.ui.screens.PracticeModeScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShopScreen
import com.example.ui.screens.VictoryScreen
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.MotionPolicy
import com.example.ui.theme.PenFightTheme
import com.example.ui.viewmodel.PenFightViewModel

/**
 * Main application component orchestrating theming, Reduce Motion policy, locally persisted
 * wallet/shop/settings/leaderboard state, audio & haptic managers, first-run interactive tutorial,
 * practice mode, equipped pen & theme integration, match result finalization, and screen navigation.
 */
@Composable
fun PenFightApp(
    viewModel: PenFightViewModel = viewModel(),
    matchResultViewModel: MatchResultViewModel = viewModel(),
    shopViewModel: ShopViewModel = viewModel(),
    leaderboardViewModel: LeaderboardViewModel = viewModel()
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current

    val soundManager = remember(appContext) { SoundManager(appContext) }
    val hapticManager = remember(appContext) { HapticManager(appContext) }
    val tutorialViewModel = remember(viewModel) { TutorialViewModel(viewModel.settingsRepository) }

    val appVersionName = remember(appContext) {
        runCatching {
            appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName ?: "1.0"
        }.getOrDefault("1.0")
    }
    val missingAudioAssetsCount = remember(soundManager) {
        soundManager.missingRawAssets().size
    }

    LaunchedEffect(appContext) {
        viewModel.attachPersistence(SharedPreferencesWalletPersistence(appContext))
        viewModel.attachSettingsPersistence(SharedPreferencesSettingsPersistence(appContext))
        shopViewModel.attachPersistence(SharedPreferencesShopPersistence(appContext))
        leaderboardViewModel.attachPersistence(
            persistence = SharedPreferencesLeaderboardPersistence(appContext),
            playerName = viewModel.uiState.value.playerName
        )
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val resultUiState by matchResultViewModel.uiState.collectAsStateWithLifecycle()
    val shopUiState by shopViewModel.uiState.collectAsStateWithLifecycle()
    val tutorialUiState by tutorialViewModel.uiState.collectAsStateWithLifecycle()
    val leaderboardUiState by leaderboardViewModel.uiState.collectAsStateWithLifecycle()
    val copy = copyFor(uiState.language)
    val navController = rememberNavController()

    // Keep SoundManager, HapticManager, TutorialViewModel, and Leaderboard player name synchronized
    LaunchedEffect(uiState.settings) {
        soundManager.applySettings(uiState.settings.audio)
        hapticManager.setEnabled(uiState.settings.vibrationEnabled)
        tutorialViewModel.syncCompletion(uiState.settings.tutorialCompleted)
        leaderboardViewModel.updatePlayerName(uiState.settings.playerName)
    }

    // Pause BGM cleanly when backgrounded and release audio resources on dispose
    DisposableEffect(lifecycleOwner, soundManager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> soundManager.onAppForegrounded()
                Lifecycle.Event.ON_STOP -> soundManager.onAppBackgrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            soundManager.release()
        }
    }

    // First-run tutorial auto-launch: First Launch -> Tutorial -> Main Menu; subsequent launches -> Main Menu
    var firstRunRedirectHandled by rememberSaveable { mutableStateOf(false) }
    var isFirstRunTutorialFlow by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.settingsLoadedFromDisk) {
        if (uiState.settingsLoadedFromDisk && !firstRunRedirectHandled) {
            firstRunRedirectHandled = true
            if (!uiState.tutorialCompleted) {
                tutorialViewModel.resetToFirstStep()
                isFirstRunTutorialFlow = true
                navController.navigate(PenFightRoutes.ROUTE_RULES) {
                    launchSingleTop = true
                }
            }
        }
    }

    val equippedDeskTheme = shopUiState.equippedTheme()
    val equippedPenId = shopUiState.collection.equippedPenId

    // Navigate cleanly to Victory or Defeat when a match is finalized
    LaunchedEffect(resultUiState.pendingDestination) {
        when (resultUiState.pendingDestination) {
            MatchResultDestination.VICTORY -> {
                matchResultViewModel.consumePendingDestination()
                if ((resultUiState.currentResult?.reward?.totalCoinsEarned ?: 0) > 0) {
                    soundManager.playSfx(SoundEffect.COIN_COLLECT)
                }
                navController.navigate(PenFightRoutes.ROUTE_VICTORY) {
                    popUpTo(PenFightRoutes.ROUTE_ARENA_STAGE) { inclusive = true }
                    launchSingleTop = true
                }
            }

            MatchResultDestination.DEFEAT -> {
                matchResultViewModel.consumePendingDestination()
                if ((resultUiState.currentResult?.reward?.totalCoinsEarned ?: 0) > 0) {
                    soundManager.playSfx(SoundEffect.COIN_COLLECT)
                }
                navController.navigate(PenFightRoutes.ROUTE_DEFEAT) {
                    popUpTo(PenFightRoutes.ROUTE_ARENA_STAGE) { inclusive = true }
                    launchSingleTop = true
                }
            }

            MatchResultDestination.NONE -> Unit
        }
    }

    val navigatePlayAgain: () -> Unit = {
        matchResultViewModel.clearResult()
        viewModel.preparePlayAgainSession(equippedPenId = equippedPenId)
        navController.navigate(PenFightRoutes.ROUTE_ARENA_STAGE) {
            popUpTo(PenFightRoutes.ROUTE_HOME) { inclusive = false }
            launchSingleTop = true
        }
    }

    var isAdvancingLevel by remember { mutableStateOf(false) }
    val navigateNextLevel: () -> Unit = {
        if (!isAdvancingLevel) {
            isAdvancingLevel = true
            matchResultViewModel.clearResult()
            viewModel.prepareNextLevelSession(equippedPenId = equippedPenId)
            navController.navigate(PenFightRoutes.ROUTE_ARENA_STAGE) {
                popUpTo(PenFightRoutes.ROUTE_HOME) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    val navigateToMainMenuFromResult: () -> Unit = {
        isAdvancingLevel = false
        matchResultViewModel.clearResult()
        navController.popBackStack(PenFightRoutes.ROUTE_HOME, inclusive = false)
    }

    val completeTutorialAndReturnHome: () -> Unit = {
        viewModel.markTutorialCompleted()
        isFirstRunTutorialFlow = false
        navController.popBackStack(PenFightRoutes.ROUTE_HOME, inclusive = false)
    }

    val transitionDurationMs = MotionPolicy.effectiveTransitionDurationMs(
        baseDurationMs = MotionPolicy.SCREEN_TRANSITION_DURATION_MS,
        reduceMotion = uiState.reduceMotion
    )

    PenFightTheme {
        CompositionLocalProvider(
            LocalDeskTheme provides equippedDeskTheme,
            LocalSoundPlayer provides soundManager,
            LocalHapticPlayer provides hapticManager,
            LocalReduceMotion provides uiState.reduceMotion
        ) {
            NavHost(
                navController = navController,
                startDestination = PenFightRoutes.ROUTE_HOME,
                enterTransition = {
                    if (uiState.reduceMotion) {
                        fadeIn(animationSpec = tween(transitionDurationMs))
                    } else {
                        slideInHorizontally(
                            initialOffsetX = { fullWidth -> fullWidth / 5 },
                            animationSpec = tween(transitionDurationMs)
                        ) + fadeIn(animationSpec = tween(transitionDurationMs))
                    }
                },
                exitTransition = {
                    if (uiState.reduceMotion) {
                        fadeOut(animationSpec = tween(transitionDurationMs))
                    } else {
                        slideOutHorizontally(
                            targetOffsetX = { fullWidth -> -fullWidth / 8 },
                            animationSpec = tween(transitionDurationMs)
                        ) + fadeOut(animationSpec = tween(transitionDurationMs))
                    }
                },
                popEnterTransition = {
                    if (uiState.reduceMotion) {
                        fadeIn(animationSpec = tween(transitionDurationMs))
                    } else {
                        slideInHorizontally(
                            initialOffsetX = { fullWidth -> -fullWidth / 8 },
                            animationSpec = tween(transitionDurationMs)
                        ) + fadeIn(animationSpec = tween(transitionDurationMs))
                    }
                },
                popExitTransition = {
                    if (uiState.reduceMotion) {
                        fadeOut(animationSpec = tween(transitionDurationMs))
                    } else {
                        slideOutHorizontally(
                            targetOffsetX = { fullWidth -> fullWidth / 5 },
                            animationSpec = tween(transitionDurationMs)
                        ) + fadeOut(animationSpec = tween(transitionDurationMs))
                    }
                }
            ) {
                composable(PenFightRoutes.ROUTE_HOME) {
                    HomeScreen(
                        uiState = uiState,
                        copy = copy,
                        equippedPenId = equippedPenId,
                        onUpdatePlayerName = { newName ->
                            val saved = viewModel.updatePlayerDisplayName(newName)
                            if (saved) {
                                leaderboardViewModel.updatePlayerName(viewModel.uiState.value.playerName)
                            }
                            saved
                        },
                        onOpenModeSheet = viewModel::openModeSheet,
                        onDismissModeSheet = viewModel::dismissModeSheet,
                        onSelectMode = viewModel::selectGameMode,
                        onSelectDifficulty = viewModel::selectCpuDifficulty,
                        onPlayer1Change = viewModel::updatePlayer1Input,
                        onPlayer2Change = viewModel::updatePlayer2Input,
                        onStartGame = {
                            if (viewModel.confirmAndStartMatch(equippedPenId = equippedPenId)) {
                                matchResultViewModel.clearResult()
                                navController.navigate(PenFightRoutes.ROUTE_ARENA_STAGE) {
                                    launchSingleTop = true
                                }
                            }
                        },
                        onOpenShop = {
                            navController.navigate(PenFightRoutes.ROUTE_SHOP) {
                                launchSingleTop = true
                            }
                        },
                        onOpenRules = {
                            tutorialViewModel.resetToFirstStep()
                            isFirstRunTutorialFlow = false
                            navController.navigate(PenFightRoutes.ROUTE_RULES) {
                                launchSingleTop = true
                            }
                        },
                        onOpenSettings = {
                            navController.navigate(PenFightRoutes.ROUTE_SETTINGS) {
                                launchSingleTop = true
                            }
                        },
                        onOpenLeaderboard = {
                            leaderboardViewModel.refreshState()
                            navController.navigate(PenFightRoutes.ROUTE_LEADERBOARD) {
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(PenFightRoutes.ROUTE_ARENA_STAGE) {
                    LaunchedEffect(uiState.matchSessionNonce) {
                        isAdvancingLevel = false
                    }
                    ArenaStageScreen(
                        copy = copy,
                        showCanvasGrid = uiState.showCanvasGrid,
                        coinBalance = uiState.coinBalance,
                        activeMatchConfig = uiState.activeMatchConfig,
                        matchSessionNonce = uiState.matchSessionNonce,
                        onMatchCompleted = { completedGameState ->
                            val finalized = matchResultViewModel.finalizeCompletedMatch(
                                gameState = completedGameState,
                                claimWalletReward = viewModel::claimMatchReward
                            )
                            if (finalized != null) {
                                viewModel.recordMatchPoints(finalized.matchId, finalized.player1Score)
                                leaderboardViewModel.recordCompletedMatch(finalized)
                            }
                        },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                composable(PenFightRoutes.ROUTE_VICTORY) {
                    val result = resultUiState.currentResult
                    if (result != null) {
                        VictoryScreen(
                            result = result,
                            copy = copy,
                            reduceMotion = uiState.reduceMotion,
                            onNextLevel = navigateNextLevel,
                            onOpenShop = {
                                navController.navigate(PenFightRoutes.ROUTE_SHOP) {
                                    launchSingleTop = true
                                }
                            },
                            onMainMenu = navigateToMainMenuFromResult
                        )
                    } else {
                        LaunchedEffect(Unit) {
                            navController.popBackStack(PenFightRoutes.ROUTE_HOME, inclusive = false)
                        }
                    }
                }

                composable(PenFightRoutes.ROUTE_DEFEAT) {
                    val result = resultUiState.currentResult
                    if (result != null) {
                        DefeatScreen(
                            result = result,
                            copy = copy,
                            reduceMotion = uiState.reduceMotion,
                            onTryAgain = navigatePlayAgain,
                            onOpenShop = {
                                navController.navigate(PenFightRoutes.ROUTE_SHOP) {
                                    launchSingleTop = true
                                }
                            },
                            onMainMenu = navigateToMainMenuFromResult
                        )
                    } else {
                        LaunchedEffect(Unit) {
                            navController.popBackStack(PenFightRoutes.ROUTE_HOME, inclusive = false)
                        }
                    }
                }

                composable(PenFightRoutes.ROUTE_SHOP) {
                    ShopScreen(
                        shopState = shopUiState,
                        coinBalance = uiState.coinBalance,
                        language = uiState.language,
                        reduceMotion = uiState.reduceMotion,
                        copy = copy,
                        onSelectTab = shopViewModel::selectTab,
                        onSelectRarityFilter = shopViewModel::selectRarityFilter,
                        onOpenPenDetails = { penId ->
                            navController.navigate(PenFightRoutes.penDetailsRoute(penId)) {
                                launchSingleTop = true
                            }
                        },
                        onRequestBuyPen = shopViewModel::openPenPurchaseConfirmation,
                        onRequestBuyTheme = shopViewModel::openThemePurchaseConfirmation,
                        onEquipTheme = { themeId -> shopViewModel.equipTheme(themeId) },
                        onConfirmPurchase = {
                            val outcome = shopViewModel.confirmPendingPurchase(viewModel.walletGateway)
                            if (outcome is PurchaseResult.Success) {
                                soundManager.playSfx(SoundEffect.PEN_UNLOCK)
                                hapticManager.trigger(HapticCue.PURCHASE_SUCCESS)
                            }
                        },
                        onDismissPurchaseDialog = shopViewModel::dismissPurchaseConfirmation,
                        onDismissSuccessBanner = shopViewModel::dismissSuccessBanner,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = PenFightRoutes.ROUTE_PEN_DETAILS,
                    arguments = listOf(
                        navArgument(PenFightRoutes.ARG_PEN_ID) { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val penId = backStackEntry.arguments?.getString(PenFightRoutes.ARG_PEN_ID)
                        ?: shopUiState.collection.equippedPenId
                    PenDetailsScreen(
                        penId = penId,
                        shopState = shopUiState,
                        coinBalance = uiState.coinBalance,
                        language = uiState.language,
                        reduceMotion = uiState.reduceMotion,
                        copy = copy,
                        onEquipPen = { id -> shopViewModel.equipPen(id) },
                        onRequestBuyPen = shopViewModel::openPenPurchaseConfirmation,
                        onConfirmPurchase = {
                            val outcome = shopViewModel.confirmPendingPurchase(viewModel.walletGateway)
                            if (outcome is PurchaseResult.Success) {
                                soundManager.playSfx(SoundEffect.PEN_UNLOCK)
                                hapticManager.trigger(HapticCue.PURCHASE_SUCCESS)
                            }
                        },
                        onDismissPurchaseDialog = shopViewModel::dismissPurchaseConfirmation,
                        onDismissSuccessBanner = shopViewModel::dismissSuccessBanner,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                composable(PenFightRoutes.ROUTE_RULES) {
                    RulesScreen(
                        tutorialState = tutorialUiState,
                        language = uiState.language,
                        reduceMotion = uiState.reduceMotion,
                        isFirstRunFlow = isFirstRunTutorialFlow,
                        copy = copy,
                        onPreviousStep = { tutorialViewModel.previousStep() },
                        onNextStep = { tutorialViewModel.nextStep() },
                        onSkipTutorial = {
                            tutorialViewModel.skipTutorial()
                            completeTutorialAndReturnHome()
                        },
                        onFinishTutorial = {
                            tutorialViewModel.finishTutorial()
                            completeTutorialAndReturnHome()
                        },
                        onOpenPractice = {
                            navController.navigate(PenFightRoutes.ROUTE_PRACTICE) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                composable(PenFightRoutes.ROUTE_PRACTICE) {
                    PracticeModeScreen(
                        equippedPenId = equippedPenId,
                        showCanvasGrid = uiState.showCanvasGrid,
                        copy = copy,
                        onExitPractice = { navController.popBackStack() }
                    )
                }

                composable(PenFightRoutes.ROUTE_SETTINGS) {
                    SettingsScreen(
                        copy = copy,
                        settings = uiState.settings,
                        appVersionName = appVersionName,
                        missingAudioAssetsCount = missingAudioAssetsCount,
                        onToggleMusic = viewModel::setMusicEnabled,
                        onChangeMusicVolume = viewModel::setMusicVolume,
                        onToggleSfx = viewModel::setSfxEnabled,
                        onChangeSfxVolume = viewModel::setSfxVolume,
                        onToggleVibration = viewModel::setVibrationEnabled,
                        onSelectLanguage = viewModel::setLanguage,
                        onToggleGrid = viewModel::setShowCanvasGrid,
                        onToggleReduceMotion = viewModel::setReduceMotion,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                composable(PenFightRoutes.ROUTE_LEADERBOARD) {
                    LeaderboardScreen(
                        leaderboardState = leaderboardUiState,
                        reduceMotion = uiState.reduceMotion,
                        copy = copy,
                        onSelectTab = leaderboardViewModel::selectTab,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
