package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.HapticCue
import com.example.audio.LocalHapticPlayer
import com.example.audio.LocalSoundPlayer
import com.example.audio.SoundEffect
import com.example.game.GamePhysics
import com.example.game.GameState
import com.example.game.MatchPhase
import com.example.game.MatchState
import com.example.game.PlayerSlot
import com.example.game.PlayerState
import com.example.practice.PracticeAudioEvent
import com.example.practice.PracticeFeedbackStage
import com.example.practice.PracticeViewModel
import com.example.ui.components.ArenaPlayfieldCanvas
import com.example.ui.components.FlickPowerMeter
import com.example.ui.components.PenFightButton
import com.example.ui.components.PenFightButtonVariant
import com.example.ui.layout.PortraitGameLayout
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens

/**
 * Interactive Practice Mode desk powered by the exact same FlickController and GamePhysics.
 * Does NOT award coins, modify match stats, affect leaderboards, or consume special abilities.
 */
@Composable
fun PracticeModeScreen(
    equippedPenId: String,
    showCanvasGrid: Boolean,
    copy: PenFightCopy,
    onExitPractice: () -> Unit,
    modifier: Modifier = Modifier,
    practiceViewModel: PracticeViewModel = viewModel()
) {
    val colors = PenFightThemeDefaults.extendedColors
    val practiceState by practiceViewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val soundPlayer = LocalSoundPlayer.current
    val hapticPlayer = LocalHapticPlayer.current

    BackHandler(onBack = onExitPractice)

    DisposableEffect(lifecycleOwner, practiceViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                practiceViewModel.onTouchCancel()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(practiceViewModel) {
        practiceViewModel.events.collect { event ->
            when (event) {
                PracticeAudioEvent.Flicked -> {
                    soundPlayer.playSfx(SoundEffect.PEN_FLICK)
                }
                is PracticeAudioEvent.Collided -> {
                    soundPlayer.playSfx(
                        if (event.isStrong) SoundEffect.PEN_STRONG_COLLISION else SoundEffect.PEN_COLLISION
                    )
                    hapticPlayer.trigger(HapticCue.PEN_COLLISION)
                }
                PracticeAudioEvent.DeskBoundary -> {
                    soundPlayer.playSfx(SoundEffect.DESK_BOUNDARY)
                }
                PracticeAudioEvent.FellOff -> {
                    soundPlayer.playSfx(SoundEffect.PEN_FALLING)
                    hapticPlayer.trigger(HapticCue.PEN_FALLING)
                }
            }
        }
    }

    LaunchedEffect(practiceState.needsAnimationLoop, lifecycleOwner) {
        if (!practiceState.needsAnimationLoop) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastFrameNanos = withFrameNanos { it }
            while (true) {
                val nowNanos = withFrameNanos { it }
                val dt = ((nowNanos - lastFrameNanos) / 1_000_000_000f)
                    .coerceIn(0f, GamePhysics.MAX_DT_SECONDS)
                lastFrameNanos = nowNanos
                practiceViewModel.onFrameTick(dt)
            }
        }
    }

    // Map isolated PracticeState to ArenaPlayfieldCanvas view model snapshot (abilities empty!)
    val canvasGameState = GameState(
        match = MatchState(
            player1 = PlayerState(PlayerSlot.PLAYER_1, copy.practiceModeTitle),
            player2 = PlayerState(PlayerSlot.PLAYER_2, copy.practiceTargetLabel),
            currentTurn = PlayerSlot.PLAYER_1,
            phase = when {
                practiceState.isSimulating -> MatchPhase.SIMULATING
                practiceState.aim.isAiming -> MatchPhase.AIMING
                else -> MatchPhase.READY_FOR_FLICK
            },
            player1PenId = equippedPenId
        ),
        pen1 = practiceState.playerPen,
        pen2 = practiceState.targetPen,
        aim = practiceState.aim,
        impact = practiceState.impact,
        screenShakeIntensity = practiceState.screenShakeIntensity,
        slowMotionTimer = practiceState.slowMotionTimer
    )

    val feedbackText = when (practiceState.feedbackStage) {
        PracticeFeedbackStage.READY_TO_DRAG -> copy.practiceHintDrag
        PracticeFeedbackStage.AIMING_PULL_MORE -> copy.dragMoreToAimHint
        PracticeFeedbackStage.AIMING_READY -> copy.practiceHintRelease
        PracticeFeedbackStage.LAUNCHED_MOVING -> copy.practiceHintMoving
        PracticeFeedbackStage.HIT_TARGET -> copy.practiceHintHit
        PracticeFeedbackStage.TARGET_KNOCKED_OFF -> copy.practiceHintKnockout
        PracticeFeedbackStage.SELF_FELL -> copy.practiceHintSelfFall
        PracticeFeedbackStage.SHOT_SETTLED -> copy.practiceHintTryAgain
    }

    PortraitGameLayout(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
            ArenaPlayfieldCanvas(
                gameState = canvasGameState,
                showGridGuide = showCanvasGrid,
                onTouchStart = practiceViewModel::onTouchStart,
                onTouchDrag = practiceViewModel::onTouchDrag,
                onTouchRelease = practiceViewModel::onTouchRelease,
                onTouchCancel = practiceViewModel::onTouchCancel,
                modifier = Modifier.fillMaxSize()
            )

            // Top HUD: Practice Mode Header + Live Instructional Feedback Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                    color = colors.paperHudBackdrop,
                    border = BorderStroke(1.5.dp, colors.penBlue),
                    shadowElevation = PenFightTokens.Elevation.button,
                    modifier = Modifier.testTag("practice_header_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = copy.practiceModeTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.penBlueDark
                        )
                        Surface(
                            shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                            color = colors.paperBeige
                        ) {
                            Text(
                                text = copy.practiceNoRewardsTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(PenFightTokens.Radius.md),
                    color = colors.paperHudBackdrop,
                    border = BorderStroke(1.2.dp, colors.paperBorder),
                    shadowElevation = PenFightTokens.Elevation.badge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("practice_feedback_banner")
                ) {
                    Text(
                        text = feedbackText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.inkPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Bottom HUD: Power Meter + Restart & Exit controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlickPowerMeter(
                    aim = practiceState.aim,
                    isCpuAiming = false,
                    copy = copy,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
                ) {
                    PenFightButton(
                        text = copy.practiceRestartButton,
                        onClick = {
                            soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                            hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                            practiceViewModel.restartPractice()
                        },
                        variant = PenFightButtonVariant.PrimaryBlue,
                        leadingIcon = Icons.Rounded.Refresh,
                        fullWidth = false,
                        modifier = Modifier.weight(1f),
                        testTag = "practice_restart_button"
                    )
                    PenFightButton(
                        text = copy.practiceExitButton,
                        onClick = {
                            soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                            hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                            onExitPractice()
                        },
                        variant = PenFightButtonVariant.PrimaryOrange,
                        leadingIcon = Icons.AutoMirrored.Rounded.ExitToApp,
                        fullWidth = false,
                        modifier = Modifier.weight(1f),
                        testTag = "practice_exit_button"
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}
