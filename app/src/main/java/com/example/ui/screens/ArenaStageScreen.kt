package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.audio.HapticCue
import com.example.audio.LocalHapticPlayer
import com.example.audio.LocalSoundPlayer
import com.example.audio.SoundEffect
import com.example.game.CpuTurnStage
import com.example.game.GameFeedbackEvent
import com.example.game.GamePhysics
import com.example.game.GameState
import com.example.game.MatchPhase
import com.example.game.PauseConfirmation
import com.example.game.PenFightGameViewModel
import com.example.game.PlayerSlot
import com.example.ui.components.ArenaPlayfieldCanvas
import com.example.ui.components.ArenaTurnBanner
import com.example.ui.components.CoinWalletPill
import com.example.ui.components.FinalRoundAnnouncementOverlay
import com.example.ui.components.FlickPowerMeter
import com.example.ui.components.GoldenSmashAbilityButton
import com.example.ui.components.PauseMenuOverlay
import com.example.ui.components.PenFightIconButton
import com.example.ui.components.PlayerArenaCard
import com.example.ui.components.RoundResultOverlay
import com.example.ui.components.RoundTrackerPill
import com.example.ui.layout.PortraitGameLayout
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import com.example.ui.viewmodel.MatchConfig
import kotlinx.coroutines.delay

/**
 * Playable Pen Fight Arena featuring 2D arcade physics, slingshot touch flick controls,
 * automated CPU turns, Best-of-3 round tracking, and automatic Victory/Defeat transition.
 */
@Composable
fun ArenaStageScreen(
    copy: PenFightCopy,
    showCanvasGrid: Boolean,
    coinBalance: Int,
    activeMatchConfig: MatchConfig?,
    matchSessionNonce: Int,
    onMatchCompleted: (GameState) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    gameViewModel: PenFightGameViewModel = viewModel()
) {
    val colors = PenFightThemeDefaults.extendedColors
    val gameState by gameViewModel.gameState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val soundPlayer = LocalSoundPlayer.current
    val hapticPlayer = LocalHapticPlayer.current

    // Initialize or reset match cleanly only when a new matchSessionNonce starts (survives Activity recreation)
    LaunchedEffect(activeMatchConfig, matchSessionNonce) {
        gameViewModel.initializeMatchForSession(activeMatchConfig, matchSessionNonce)
    }

    // Ring classroom bell once per distinct matchId (never replays on rotation/recreation)
    var lastBellMatchId by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(gameState.match.matchId) {
        val currentMatchId = gameState.match.matchId
        if (currentMatchId.isNotEmpty() && lastBellMatchId != currentMatchId) {
            lastBellMatchId = currentMatchId
            soundPlayer.playSfx(SoundEffect.SCHOOL_BELL)
        }
    }

    // Route gameplay physics & round events to SoundManager and HapticManager
    LaunchedEffect(gameViewModel) {
        gameViewModel.feedbackEvents.collect { event ->
            when (event) {
                GameFeedbackEvent.AbilityActivated -> {
                    soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                    hapticPlayer.trigger(HapticCue.GOLDEN_SMASH)
                }
                is GameFeedbackEvent.PenFlicked -> {
                    soundPlayer.playSfx(SoundEffect.PEN_FLICK)
                    if (event.isGoldenSmash) {
                        hapticPlayer.trigger(HapticCue.GOLDEN_SMASH)
                    }
                }
                is GameFeedbackEvent.PenCollision -> {
                    soundPlayer.playSfx(
                        if (event.isGoldenSmash || event.isStrongImpact) {
                            SoundEffect.PEN_STRONG_COLLISION
                        } else {
                            SoundEffect.PEN_COLLISION
                        }
                    )
                    hapticPlayer.trigger(
                        if (event.isGoldenSmash) HapticCue.GOLDEN_SMASH else HapticCue.PEN_COLLISION
                    )
                }
                GameFeedbackEvent.DeskBoundaryHit -> {
                    soundPlayer.playSfx(SoundEffect.DESK_BOUNDARY)
                }
                GameFeedbackEvent.PenFellOffDesk -> {
                    soundPlayer.playSfx(SoundEffect.PEN_FALLING)
                    hapticPlayer.trigger(HapticCue.PEN_FALLING)
                }
                is GameFeedbackEvent.RoundCompleted -> {
                    if (!event.isDraw) {
                        soundPlayer.playSfx(SoundEffect.ROUND_VICTORY)
                    }
                    hapticPlayer.trigger(HapticCue.ROUND_RESULT)
                }
                GameFeedbackEvent.FinalRoundUnlocked -> {
                    soundPlayer.playSfx(SoundEffect.SCHOOL_BELL)
                    hapticPlayer.trigger(HapticCue.ROUND_RESULT)
                }
                GameFeedbackEvent.MatchCompleted -> {
                    soundPlayer.playSfx(SoundEffect.MATCH_VICTORY)
                    hapticPlayer.trigger(HapticCue.ROUND_RESULT)
                }
            }
        }
    }

    // Detect Best-of-3 Match Over, stop gameplay cleanly, and transition to Victory or Defeat screen
    LaunchedEffect(gameState.match.matchId, gameState.match.phase) {
        if (gameState.match.phase == MatchPhase.MATCH_OVER && gameState.match.matchWinner != null) {
            delay(500L)
            onMatchCompleted(gameViewModel.gameState.value)
        }
    }

    // Single lifecycle-aware VSYNC animation loop; stops cleanly when settled, paused, or backgrounded
    LaunchedEffect(gameState.needsAnimationLoop, lifecycleOwner) {
        if (!gameState.needsAnimationLoop) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastFrameNanos = withFrameNanos { it }
            while (true) {
                val nowNanos = withFrameNanos { it }
                val dtSeconds = ((nowNanos - lastFrameNanos) / 1_000_000_000f)
                    .coerceIn(0f, GamePhysics.MAX_DT_SECONDS)
                lastFrameNanos = nowNanos
                gameViewModel.onFrameTick(dtSeconds)
            }
        }
    }

    // Pause cleanly if the app goes to background during an active match (reads live ViewModel state)
    DisposableEffect(lifecycleOwner, gameViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                val liveState = gameViewModel.gameState.value
                if (liveState.match.isMatchActive) {
                    gameViewModel.onTouchCancel()
                    if (!liveState.isPaused) {
                        gameViewModel.pauseGame()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            gameViewModel.onExitArena()
        }
    }

    // Intercept system back button to open Pause Menu safely during an active match
    BackHandler {
        when {
            gameState.isPaused && gameState.pauseConfirmation != PauseConfirmation.NONE -> {
                gameViewModel.cancelPauseConfirmation()
            }
            gameState.isPaused -> {
                gameViewModel.resumeGame()
            }
            gameState.match.isMatchActive -> {
                gameViewModel.pauseGame()
            }
            else -> {
                onNavigateBack()
            }
        }
    }

    PortraitGameLayout(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Core playable wooden desk canvas with physics, aiming line, arrow, pens & sparks
            ArenaPlayfieldCanvas(
                gameState = gameState,
                showGridGuide = showCanvasGrid,
                onTouchStart = gameViewModel::onTouchStart,
                onTouchDrag = gameViewModel::onTouchDrag,
                onTouchRelease = gameViewModel::onTouchRelease,
                onTouchCancel = gameViewModel::onTouchCancel,
                modifier = Modifier.fillMaxSize()
            )

            // TOP HUD: Player 2 card, Round Tracker, Coin Wallet & Pause button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = PenFightTokens.Spacing.sm, vertical = PenFightTokens.Spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerArenaCard(
                        player = gameState.match.player2,
                        isActiveTurn = gameState.match.currentTurn == PlayerSlot.PLAYER_2,
                        accentColor = colors.penOrange,
                        copy = copy,
                        testTag = "arena_player2_card",
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CoinWalletPill(
                            coinBalance = coinBalance,
                            testTag = "arena_coin_wallet"
                        )
                        PenFightIconButton(
                            icon = Icons.Rounded.Pause,
                            contentDescription = stringResource(id = R.string.cd_pause_game),
                            onClick = gameViewModel::pauseGame,
                            testTag = "arena_pause_button"
                        )
                    }
                }

                // Centered Round Tracker & Turn Indicator Banner
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundTrackerPill(
                        roundNumber = gameState.match.currentRound,
                        levelNumber = gameState.match.levelNumber,
                        copy = copy
                    )
                    ArenaTurnBanner(
                        match = gameState.match,
                        cpuTurnStage = gameState.cpuTurnStage,
                        isSlowMotion = gameState.isSlowMotionActive,
                        copy = copy
                    )
                }
            }

            // BOTTOM HUD: Responsive Power Meter + Special Ability Button + Player 1 Info Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlickPowerMeter(
                    aim = gameState.aim,
                    isCpuAiming = gameState.cpuTurnStage == CpuTurnStage.AIMING,
                    copy = copy,
                    modifier = Modifier.fillMaxWidth()
                )

                GoldenSmashAbilityButton(
                    gameState = gameState,
                    copy = copy,
                    onActivate = { gameViewModel.activateSpecialAbility() },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerArenaCard(
                        player = gameState.match.player1,
                        isActiveTurn = gameState.match.currentTurn == PlayerSlot.PLAYER_1,
                        accentColor = colors.penBlue,
                        copy = copy,
                        testTag = "arena_player1_card"
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
            }

            // Prominent Final Round (+25 pts) announcement overlay before Round 4 begins
            FinalRoundAnnouncementOverlay(
                match = gameState.match,
                copy = copy,
                onStartFinalRound = gameViewModel::dismissFinalRoundAnnouncement
            )

            // Round Result overlay
            RoundResultOverlay(
                match = gameState.match,
                copy = copy,
                onNextRound = gameViewModel::advanceRound,
                onPlayAgain = gameViewModel::restartMatch,
                onReturnToMenu = {
                    gameViewModel.onExitArena()
                    onNavigateBack()
                }
            )

            // Working Pause Menu with confirmations before restart / exit
            PauseMenuOverlay(
                isPaused = gameState.isPaused,
                confirmation = gameState.pauseConfirmation,
                isMatchActive = gameState.match.isMatchActive,
                copy = copy,
                onResume = gameViewModel::resumeGame,
                onRequestRestart = gameViewModel::requestRestartConfirmation,
                onConfirmRestart = gameViewModel::restartMatch,
                onRequestExit = gameViewModel::requestExitConfirmation,
                onConfirmExit = {
                    gameViewModel.onExitArena()
                    gameViewModel.resumeGame()
                    onNavigateBack()
                },
                onCancelConfirmation = gameViewModel::cancelPauseConfirmation
            )
        }
    }
}
