package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.example.R
import com.example.game.AimState
import com.example.game.CpuTurnStage
import com.example.game.GameState
import com.example.game.MatchPhase
import com.example.game.MatchState
import com.example.game.PauseConfirmation
import com.example.game.PlayerSlot
import com.example.game.PlayerState
import com.example.game.RoundController
import com.example.game.RoundOutcomeType
import com.example.game.ability.AbilityManager
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import com.example.ui.viewmodel.GameMode
import kotlin.math.roundToInt

/**
 * Compact Player Info Card displaying player name, pen accent color,
 * live round-scoring points badge (+10 / +25 pts), and active-turn highlight border.
 */
@Composable
fun PlayerArenaCard(
    player: PlayerState,
    isActiveTurn: Boolean,
    accentColor: Color,
    copy: PenFightCopy,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val borderColor = if (isActiveTurn) accentColor else colors.paperBorder
    val borderWidth = if (isActiveTurn) 2.2.dp else 1.2.dp
    val bgColor = if (isActiveTurn) colors.paperCream else colors.paperHudBackdrop

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.md),
        color = bgColor,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = if (isActiveTurn) PenFightTokens.Elevation.card else PenFightTokens.Elevation.badge,
        modifier = modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .border(
                        width = if (isActiveTurn) 2.dp else 1.dp,
                        color = colors.paperCream,
                        shape = CircleShape
                    )
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = player.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(RoundController.TOTAL_ROUNDS_PER_MATCH) { pipIndex ->
                        val won = pipIndex < player.roundsWon
                        val isFinalPip = pipIndex == RoundController.TOTAL_ROUNDS_PER_MATCH - 1
                        Box(
                            modifier = Modifier
                                .size(if (isFinalPip) 10.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        won && isFinalPip -> colors.coinGold
                                        won -> accentColor
                                        else -> colors.paperBeigeDeep
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (isFinalPip) colors.coinGoldDark else accentColor.copy(alpha = 0.65f),
                                    CircleShape
                                )
                        )
                    }
                }
            }
            // Prominent gameplay points score badge (strictly separate from coins)
            Surface(
                shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
            ) {
                Text(
                    text = String.format(copy.pointsShortFormat, player.score),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("${testTag}_score")
                )
            }
        }
    }
}

/**
 * Centered Round & Level Tracker pill showing Round 1/3..3/3 (+10 pts) or FINAL ROUND (+25 PTS).
 */
@Composable
fun RoundTrackerPill(
    roundNumber: Int,
    levelNumber: Int,
    copy: PenFightCopy,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val isFinalRound = roundNumber >= RoundController.FINAL_ROUND_NUMBER
    val borderColor = if (isFinalRound) colors.coinGoldDark else colors.paperBorder
    val bgColor = if (isFinalRound) colors.coinGoldLight.copy(alpha = 0.94f) else colors.paperHudBackdrop

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
        color = bgColor,
        border = BorderStroke(if (isFinalRound) 1.8.dp else 1.2.dp, borderColor),
        shadowElevation = PenFightTokens.Elevation.badge,
        modifier = modifier.testTag("arena_round_tracker")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isFinalRound) {
                    copy.finalRoundTitle
                } else {
                    String.format(copy.roundOfThreeFormat, roundNumber)
                },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isFinalRound) colors.inkPrimary else colors.inkPrimary,
                maxLines = 1
            )
            Text(
                text = if (isFinalRound) {
                    "${String.format(copy.levelBadgeFormat, levelNumber)} • ${copy.finalRoundBadge}"
                } else {
                    "${String.format(copy.levelBadgeFormat, levelNumber)} • ${copy.regularRoundPointsHint}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isFinalRound) colors.penOrangeDark else colors.inkSecondary,
                maxLines = 1
            )
        }
    }
}

/**
 * Prominent Final Round (+25 pts) announcement overlay shown before Round 4 begins.
 */
@Composable
fun FinalRoundAnnouncementOverlay(
    match: MatchState,
    copy: PenFightCopy,
    onStartFinalRound: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors

    AnimatedVisibility(
        visible = match.showFinalRoundAnnouncement,
        enter = fadeIn() + scaleIn(initialScale = 0.88f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.deskWoodDeep.copy(alpha = 0.64f))
                .padding(PenFightTokens.Spacing.lg),
            contentAlignment = Alignment.Center
        ) {
            PaperCard(
                style = PaperCardStyle.NotebookLined,
                title = copy.finalRoundTitle,
                badgeText = copy.finalRoundBadge,
                badgeColor = colors.penOrangeDark,
                leadingIcon = Icons.Rounded.EmojiEvents,
                testTag = "final_round_announcement_card"
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
                ) {
                    Text(
                        text = copy.finalRoundUnlockedSubtitle,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.inkPrimary,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.md),
                        color = colors.paperBeige,
                        border = BorderStroke(1.2.dp, colors.coinGoldDark.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = match.player1.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.penBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = String.format(copy.pointsShortFormat, match.player1.score),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.inkPrimary
                                )
                            }
                            Text(
                                text = "—",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.inkMuted
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = match.player2.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.penOrangeDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = String.format(copy.pointsShortFormat, match.player2.score),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.inkPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xs))

                    PenFightButton(
                        text = copy.startFinalRoundButton,
                        onClick = onStartFinalRound,
                        variant = PenFightButtonVariant.PrimaryOrange,
                        leadingIcon = Icons.Rounded.PlayArrow,
                        testTag = "start_final_round_button"
                    )
                }
            }
        }
    }
}

/**
 * Animated turn-change banner, CPU thinking/aiming indicator, & slow-motion knockout badge.
 */
@Composable
fun ArenaTurnBanner(
    match: MatchState,
    cpuTurnStage: CpuTurnStage,
    isSlowMotion: Boolean,
    copy: PenFightCopy,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val activeAccent = if (match.currentTurn == PlayerSlot.PLAYER_1) colors.penBlue else colors.penOrange

    AnimatedContent(
        targetState = Triple(match.turnChangeVersion, isSlowMotion, cpuTurnStage),
        transitionSpec = {
            (slideInVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { -it / 2 } + fadeIn())
                .togetherWith(slideOutVertically { it / 2 } + fadeOut())
        },
        label = "arena_turn_banner_anim",
        modifier = modifier.testTag("arena_turn_banner")
    ) { (_, slowMo, cpuStage) ->
        val pillAccent = if (slowMo) colors.difficultyHard else activeAccent
        val titleText = if (slowMo) {
            copy.knockOutSlowMoLabel
        } else {
            "${match.activePlayer.name}${copy.turnSuffix}"
        }
        val subtitleText = when {
            slowMo -> null
            cpuStage == CpuTurnStage.THINKING -> copy.cpuThinkingLabel
            cpuStage == CpuTurnStage.AIMING -> copy.cpuAimingLabel
            match.isCpuTurn && match.phase == MatchPhase.READY_FOR_FLICK -> copy.cpuThinkingLabel
            match.phase == MatchPhase.READY_FOR_FLICK -> copy.dragToFlickHint
            else -> null
        }

        Surface(
            shape = RoundedCornerShape(PenFightTokens.Radius.pill),
            color = colors.paperHudBackdrop,
            border = BorderStroke(1.8.dp, pillAccent),
            shadowElevation = PenFightTokens.Elevation.button
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!slowMo && match.isCpuTurn) {
                    Icon(
                        imageVector = Icons.Rounded.SmartToy,
                        contentDescription = null,
                        tint = pillAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall,
                        color = pillAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitleText != null) {
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cpuStage != CpuTurnStage.IDLE) colors.penOrangeDark else colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (cpuStage == CpuTurnStage.THINKING) {
                                Modifier.testTag("cpu_thinking_indicator")
                            } else {
                                Modifier
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Responsive aiming power meter responding smoothly to human drag or animated CPU preparation.
 */
@Composable
fun FlickPowerMeter(
    aim: AimState,
    isCpuAiming: Boolean,
    copy: PenFightCopy,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val animatedPower by animateFloatAsState(
        targetValue = if (aim.isAiming) aim.powerNormalized else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "flick_power_fill"
    )

    val meterColor = if (animatedPower < 0.5f) {
        lerp(colors.difficultyEasy, colors.penOrange, animatedPower * 2f)
    } else {
        lerp(colors.penOrange, colors.difficultyHard, (animatedPower - 0.5f) * 2f)
    }

    val statusText = when {
        isCpuAiming -> copy.cpuAimingLabel
        aim.isLaunchable -> copy.releaseToLaunchHint
        else -> copy.dragMoreToAimHint
    }

    AnimatedVisibility(
        visible = aim.isAiming,
        enter = fadeIn() + scaleIn(initialScale = 0.94f),
        exit = fadeOut() + scaleOut(targetScale = 0.94f),
        modifier = modifier.testTag("arena_power_meter")
    ) {
        Surface(
            shape = RoundedCornerShape(PenFightTokens.Radius.md),
            color = colors.paperHudBackdrop,
            border = BorderStroke(1.5.dp, meterColor),
            shadowElevation = PenFightTokens.Elevation.button
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "${copy.powerLabel} ${(animatedPower * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = meterColor
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(PenFightTokens.Radius.pill))
                        .background(colors.paperBeigeDeep)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedPower.coerceIn(0.03f, 1f))
                            .clip(RoundedCornerShape(PenFightTokens.Radius.pill))
                            .background(meterColor)
                    )
                }
            }
        }
    }
}

/**
 * Tactile Special Pen Ability activation control for Golden Smash (Golden Fountain).
 * Clearly shows owner (in TWO_PLAYER mode), remaining uses, armed state banner,
 * and enforces strict pre-flick eligibility rules via AbilityManager.
 */
@Composable
fun GoldenSmashAbilityButton(
    gameState: GameState,
    copy: PenFightCopy,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSlot = gameState.match.currentTurn
    val displaySlot = when {
        gameState.match.mode == GameMode.TWO_PLAYER &&
            gameState.abilities.forSlot(activeSlot).hasEligibleAbility -> activeSlot
        gameState.abilities.player1.hasEligibleAbility -> PlayerSlot.PLAYER_1
        gameState.abilities.player2.hasEligibleAbility &&
            gameState.match.mode == GameMode.TWO_PLAYER -> PlayerSlot.PLAYER_2
        else -> return
    }

    val abilityState = gameState.abilities.forSlot(displaySlot)
    if (!abilityState.hasEligibleAbility) return

    val colors = PenFightThemeDefaults.extendedColors
    val canActivateNow = AbilityManager.canActivate(
        state = gameState,
        slot = displaySlot,
        allowCpu = false
    )
    val isArmedOrCharged = abilityState.isArmed || abilityState.isShotCharged
    val isUsed = abilityState.remainingUses <= 0 && !isArmedOrCharged
    val ownerName = if (displaySlot == PlayerSlot.PLAYER_1) {
        gameState.match.player1.name
    } else {
        gameState.match.player2.name
    }
    val cdText = stringResource(id = R.string.cd_golden_smash_ability)

    val containerColor = when {
        isArmedOrCharged -> colors.coinGold
        canActivateNow -> colors.paperCream
        else -> colors.paperHudBackdrop.copy(alpha = 0.78f)
    }
    val borderColor = when {
        isArmedOrCharged -> colors.coinGoldDark
        canActivateNow -> colors.coinGold
        else -> colors.paperBorder
    }
    val badgeText = when {
        isArmedOrCharged -> copy.abilityReadyLabel
        isUsed -> copy.abilityUsedLabel
        else -> String.format(copy.abilityUsesLeftFormat, abilityState.remainingUses)
    }
    val badgeBg = when {
        isArmedOrCharged -> colors.inkPrimary
        isUsed -> colors.paperBeigeDeep
        else -> colors.coinGoldLight
    }
    val badgeFg = when {
        isArmedOrCharged -> colors.coinGoldLight
        isUsed -> colors.inkMuted
        else -> colors.inkPrimary
    }

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.md),
        color = containerColor,
        border = BorderStroke(if (isArmedOrCharged) 2.2.dp else 1.5.dp, borderColor),
        shadowElevation = if (canActivateNow || isArmedOrCharged) PenFightTokens.Elevation.button else 1.dp,
        modifier = modifier
            .testTag("arena_ability_button")
            .semantics { contentDescription = cdText }
            .heightIn(min = PenFightTokens.Size.minTouchTarget)
            .clip(RoundedCornerShape(PenFightTokens.Radius.md))
            .clickable(
                enabled = canActivateNow,
                role = Role.Button,
                onClick = onActivate
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = if (isArmedOrCharged) colors.inkPrimary else if (canActivateNow) colors.coinGoldDark else colors.inkMuted,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = if (gameState.match.mode == GameMode.TWO_PLAYER) {
                        "${copy.abilityGoldenSmashTitle} • $ownerName"
                    } else {
                        copy.abilityGoldenSmashTitle
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isUsed) colors.inkMuted else colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isArmedOrCharged) copy.abilityArmedBanner else copy.abilityGoldenSmashDesc,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isArmedOrCharged) colors.inkPrimary else colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                color = badgeBg
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Animated Round Result & Best-of-3 Match Victory overlay card.
 */
@Composable
fun RoundResultOverlay(
    match: MatchState,
    copy: PenFightCopy,
    onNextRound: () -> Unit,
    onPlayAgain: () -> Unit,
    onReturnToMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val visible = match.phase == MatchPhase.ROUND_OVER
    val result = match.lastRoundResult

    AnimatedVisibility(
        visible = visible && result != null,
        enter = fadeIn() + scaleIn(initialScale = 0.9f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier.fillMaxSize()
    ) {
        if (result != null) {
            val isMatchOver = match.phase == MatchPhase.MATCH_OVER
            val isDraw = result.outcome == RoundOutcomeType.DRAW
            val accentColor = when (result.outcome) {
                RoundOutcomeType.PLAYER_1_WIN -> colors.penBlue
                RoundOutcomeType.PLAYER_2_WIN -> colors.penOrange
                RoundOutcomeType.DRAW -> colors.inkSecondary
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.deskWoodDeep.copy(alpha = 0.56f))
                    .padding(PenFightTokens.Spacing.lg),
                contentAlignment = Alignment.Center
            ) {
                PaperCard(
                    style = PaperCardStyle.NotebookLined,
                    title = when {
                        isMatchOver -> copy.matchWinTitle
                        isDraw -> copy.roundDrawTitle
                        else -> copy.roundWinTitle
                    },
                    badgeText = String.format(copy.roundLabelFormat, result.roundNumber),
                    badgeColor = accentColor,
                    leadingIcon = if (isDraw) Icons.Rounded.Refresh else Icons.Rounded.EmojiEvents,
                    testTag = if (isMatchOver) "match_over_card" else "round_result_card"
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
                    ) {
                        if (!isDraw && result.winnerName != null) {
                            Text(
                                text = result.winnerName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = accentColor,
                                textAlign = TextAlign.Center
                            )
                            if (result.pointsAwarded > 0) {
                                Surface(
                                    shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                                    color = colors.coinGoldLight,
                                    border = BorderStroke(1.2.dp, colors.coinGoldDark)
                                ) {
                                    Text(
                                        text = String.format(copy.pointsAwardedFormat, result.pointsAwarded),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.inkPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = copy.roundReasonText(result.reason),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.inkSecondary,
                            textAlign = TextAlign.Center
                        )

                        // Scoreboard summary strip (cumulative gameplay points)
                        Surface(
                            shape = RoundedCornerShape(PenFightTokens.Radius.md),
                            color = colors.paperBeige,
                            border = BorderStroke(1.dp, colors.paperBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = match.player1.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.penBlue,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = String.format(copy.pointsShortFormat, match.player1.score),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = colors.inkPrimary
                                    )
                                }
                                Text(
                                    text = "—",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.inkMuted
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = match.player2.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.penOrangeDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = String.format(copy.pointsShortFormat, match.player2.score),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = colors.inkPrimary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xs))

                        val unlockingFinalRound = !isDraw && result.roundNumber == RoundController.REGULAR_ROUNDS_COUNT
                        if (isMatchOver) {
                            PenFightButton(
                                text = copy.playAgainButton,
                                onClick = onPlayAgain,
                                variant = PenFightButtonVariant.PrimaryOrange,
                                leadingIcon = Icons.Rounded.Refresh,
                                testTag = "match_play_again_button"
                            )
                            PenFightButton(
                                text = copy.mainMenuButton,
                                onClick = onReturnToMenu,
                                variant = PenFightButtonVariant.PaperSecondary,
                                leadingIcon = Icons.Rounded.Home,
                                testTag = "match_main_menu_button"
                            )
                        } else {
                            PenFightButton(
                                text = when {
                                    isDraw -> copy.replayRoundButton
                                    unlockingFinalRound -> copy.enterFinalRoundButton
                                    else -> copy.nextRoundButton
                                },
                                onClick = onNextRound,
                                variant = PenFightButtonVariant.PrimaryOrange,
                                leadingIcon = if (isDraw) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                                testTag = "round_continue_button"
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Working Pause Menu overlay with explicit confirmations before restarting or leaving an active match.
 */
@Composable
fun PauseMenuOverlay(
    isPaused: Boolean,
    confirmation: PauseConfirmation,
    isMatchActive: Boolean,
    copy: PenFightCopy,
    onResume: () -> Unit,
    onRequestRestart: () -> Unit,
    onConfirmRestart: () -> Unit,
    onRequestExit: () -> Unit,
    onConfirmExit: () -> Unit,
    onCancelConfirmation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors

    AnimatedVisibility(
        visible = isPaused,
        enter = fadeIn() + scaleIn(initialScale = 0.94f),
        exit = fadeOut() + scaleOut(targetScale = 0.94f),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.deskWoodDeep.copy(alpha = 0.62f))
                .padding(PenFightTokens.Spacing.lg),
            contentAlignment = Alignment.Center
        ) {
            when (confirmation) {
                PauseConfirmation.NONE -> {
                    PaperCard(
                        style = PaperCardStyle.BeigeElevated,
                        title = copy.pauseTitle,
                        subtitle = copy.pauseSubtitle,
                        leadingIcon = Icons.Rounded.Pause,
                        testTag = "pause_menu_dialog"
                    ) {
                        Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xs))
                        PenFightButton(
                            text = copy.resumeButton,
                            onClick = onResume,
                            variant = PenFightButtonVariant.PrimaryBlue,
                            leadingIcon = Icons.Rounded.PlayArrow,
                            testTag = "pause_resume_button"
                        )
                        PenFightButton(
                            text = copy.restartMatchButton,
                            onClick = {
                                if (isMatchActive) onRequestRestart() else onConfirmRestart()
                            },
                            variant = PenFightButtonVariant.PrimaryOrange,
                            leadingIcon = Icons.Rounded.Refresh,
                            testTag = "pause_restart_button"
                        )
                        PenFightButton(
                            text = copy.returnToMenuButton,
                            onClick = {
                                if (isMatchActive) onRequestExit() else onConfirmExit()
                            },
                            variant = PenFightButtonVariant.PaperSecondary,
                            leadingIcon = Icons.Rounded.Home,
                            testTag = "pause_main_menu_button"
                        )
                    }
                }

                PauseConfirmation.RESTART_MATCH -> {
                    PaperCard(
                        style = PaperCardStyle.BeigeElevated,
                        title = copy.confirmRestartTitle,
                        leadingIcon = Icons.Rounded.WarningAmber,
                        testTag = "pause_confirm_restart_dialog"
                    ) {
                        Text(
                            text = copy.confirmRestartBody,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xs))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
                        ) {
                            PenFightButton(
                                text = copy.cancelButton,
                                onClick = onCancelConfirmation,
                                variant = PenFightButtonVariant.PaperSecondary,
                                fullWidth = false,
                                modifier = Modifier.weight(1f),
                                testTag = "pause_cancel_confirm_button"
                            )
                            PenFightButton(
                                text = copy.confirmRestartAction,
                                onClick = onConfirmRestart,
                                variant = PenFightButtonVariant.PrimaryOrange,
                                fullWidth = false,
                                modifier = Modifier.weight(1f),
                                testTag = "pause_confirm_restart_button"
                            )
                        }
                    }
                }

                PauseConfirmation.EXIT_TO_MENU -> {
                    PaperCard(
                        style = PaperCardStyle.BeigeElevated,
                        title = copy.confirmExitTitle,
                        leadingIcon = Icons.Rounded.WarningAmber,
                        testTag = "pause_confirm_exit_dialog"
                    ) {
                        Text(
                            text = copy.confirmExitBody,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xs))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
                        ) {
                            PenFightButton(
                                text = copy.cancelButton,
                                onClick = onCancelConfirmation,
                                variant = PenFightButtonVariant.PaperSecondary,
                                fullWidth = false,
                                modifier = Modifier.weight(1f),
                                testTag = "pause_cancel_exit_button"
                            )
                            PenFightButton(
                                text = copy.confirmExitAction,
                                onClick = onConfirmExit,
                                variant = PenFightButtonVariant.PrimaryOrange,
                                fullWidth = false,
                                modifier = Modifier.weight(1f),
                                testTag = "pause_confirm_exit_button"
                            )
                        }
                    }
                }
            }
        }
    }
}
