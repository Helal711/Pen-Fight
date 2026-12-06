package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.HapticCue
import com.example.audio.LocalHapticPlayer
import com.example.audio.LocalSoundPlayer
import com.example.audio.SoundEffect
import com.example.leaderboard.LeaderboardRowEntry
import com.example.leaderboard.LeaderboardTab
import com.example.leaderboard.LeaderboardUiState
import com.example.leaderboard.TwoPlayerLocalSummary
import com.example.ui.components.PaperCard
import com.example.ui.components.PaperCardStyle
import com.example.ui.components.PenFightIconButton
import com.example.ui.layout.PortraitGameLayout
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens

/**
 * Offline Local Leaderboard featuring Weekly & All-Time tabs, Gold/Silver/Bronze podium,
 * ranked player rows with highlighted current-player entry, separate local 2-Player desk summary,
 * and friendly empty state. Strictly local persistence with zero fake online players.
 */
@Composable
fun LeaderboardScreen(
    leaderboardState: LeaderboardUiState,
    reduceMotion: Boolean,
    copy: PenFightCopy,
    onSelectTab: (LeaderboardTab) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors

    PortraitGameLayout(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm)
        ) {
            // Top bar with Back Button, Title Pill, and Offline Local Tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    PenFightIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_navigate_back),
                        onClick = onNavigateBack,
                        testTag = "leaderboard_back_button"
                    )
                    Spacer(modifier = Modifier.width(PenFightTokens.Spacing.sm))
                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                        color = colors.paperHudBackdrop,
                        border = BorderStroke(1.2.dp, colors.paperBorder),
                        shadowElevation = PenFightTokens.Elevation.button
                    ) {
                        Text(
                            text = copy.leaderboardTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(
                                horizontal = PenFightTokens.Spacing.md,
                                vertical = PenFightTokens.Spacing.xs
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.width(PenFightTokens.Spacing.xs))

                Surface(
                    shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                    color = colors.paperCream,
                    border = BorderStroke(1.dp, colors.penBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("leaderboard_offline_badge")
                ) {
                    Text(
                        text = copy.leaderboardOfflineBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.penBlueDark,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.sm))

            // Weekly / All-Time Segmented Tab Switcher
            LeaderboardTabBar(
                selectedTab = leaderboardState.selectedTab,
                copy = copy,
                onSelectTab = onSelectTab
            )

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.sm))

            // Scrollable Tab Content with smooth Reduce-Motion-aware crossfade
            AnimatedContent(
                targetState = leaderboardState.selectedTab,
                transitionSpec = {
                    val duration = if (reduceMotion) 0 else 220
                    fadeIn(animationSpec = tween(duration)) togetherWith
                        fadeOut(animationSpec = tween(duration))
                },
                label = "leaderboard_tab_content",
                modifier = Modifier.weight(1f)
            ) { activeTab ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = PenFightTokens.Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.md)
                ) {
                    if (leaderboardState.isEmpty) {
                        LeaderboardEmptyStateCard(
                            isWeekly = activeTab == LeaderboardTab.WEEKLY,
                            copy = copy
                        )
                    } else {
                        // Current Player Local VS CPU Summary Card
                        if (leaderboardState.totalVsCpuMatchesInTab > 0) {
                            PlayerLocalSummaryStrip(
                                wins = leaderboardState.currentPlayerWins,
                                losses = leaderboardState.currentPlayerLosses,
                                copy = copy
                            )

                            // Gold / Silver / Bronze Top-3 Podium
                            LeaderboardPodiumSection(
                                podium = leaderboardState.podiumEntries,
                                copy = copy
                            )

                            // Ranked Local Player & CPU Rows
                            PaperCard(
                                style = PaperCardStyle.NotebookLined,
                                title = copy.leaderboardRankingsHeader,
                                leadingIcon = Icons.Rounded.Leaderboard,
                                testTag = "leaderboard_rankings_card"
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    leaderboardState.rankedRows.forEach { entry ->
                                        LeaderboardRankedRow(
                                            entry = entry,
                                            copy = copy
                                        )
                                    }
                                }
                            }
                        }

                        // Separate Local 2-Player Pass & Play Summary (never mixed with solo rankings)
                        if (leaderboardState.twoPlayerSummary.hasMatches) {
                            TwoPlayerLocalSummaryCard(
                                summary = leaderboardState.twoPlayerSummary,
                                copy = copy
                            )
                        }
                    }

                    // Clear Local Rankings Info Card
                    PaperCard(
                        style = PaperCardStyle.BeigeElevated,
                        title = copy.leaderboardTipTitle,
                        leadingIcon = Icons.Rounded.EmojiEvents,
                        testTag = "leaderboard_tip_card"
                    ) {
                        Text(
                            text = copy.leaderboardTipBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardTabBar(
    selectedTab: LeaderboardTab,
    copy: PenFightCopy,
    onSelectTab: (LeaderboardTab) -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors
    val soundPlayer = LocalSoundPlayer.current
    val hapticPlayer = LocalHapticPlayer.current

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.md),
        color = colors.paperHudBackdrop,
        border = BorderStroke(1.5.dp, colors.paperBorder),
        shadowElevation = PenFightTokens.Elevation.button,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LeaderboardTabButton(
                label = copy.leaderboardTabWeekly,
                icon = Icons.Rounded.CalendarMonth,
                selected = selectedTab == LeaderboardTab.WEEKLY,
                accent = colors.penBlue,
                onClick = {
                    soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                    hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                    onSelectTab(LeaderboardTab.WEEKLY)
                },
                testTag = "leaderboard_tab_weekly",
                modifier = Modifier.weight(1f)
            )
            LeaderboardTabButton(
                label = copy.leaderboardTabAllTime,
                icon = Icons.Rounded.EmojiEvents,
                selected = selectedTab == LeaderboardTab.ALL_TIME,
                accent = colors.penOrange,
                onClick = {
                    soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                    hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                    onSelectTab(LeaderboardTab.ALL_TIME)
                },
                testTag = "leaderboard_tab_all_time",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LeaderboardTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.sm),
        color = if (selected) accent else Color.Transparent,
        modifier = modifier
            .heightIn(min = PenFightTokens.Size.minTouchTarget)
            .clip(RoundedCornerShape(PenFightTokens.Radius.sm))
            .clickable(role = Role.Tab, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else colors.inkSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlayerLocalSummaryStrip(
    wins: Int,
    losses: Int,
    copy: PenFightCopy
) {
    val colors = PenFightThemeDefaults.extendedColors
    val total = wins + losses
    val winRate = if (total == 0) 0 else ((wins * 100f) / total).toInt()

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.md),
        color = colors.paperCream,
        border = BorderStroke(1.6.dp, colors.penBlue.copy(alpha = 0.55f)),
        shadowElevation = PenFightTokens.Elevation.card,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_player_summary")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = copy.leaderboardYourRecordTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.penBlueDark
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryStatCell(
                    label = copy.leaderboardWinsLabel,
                    value = wins.toString(),
                    accent = colors.shopOwnedGreen
                )
                SummaryStatCell(
                    label = copy.leaderboardLossesLabel,
                    value = losses.toString(),
                    accent = colors.penOrangeDark
                )
                SummaryStatCell(
                    label = copy.leaderboardWinRateLabel,
                    value = "$winRate%",
                    accent = colors.penBlue
                )
            }
        }
    }
}

@Composable
private fun SummaryStatCell(
    label: String,
    value: String,
    accent: Color
) {
    val colors = PenFightThemeDefaults.extendedColors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary
        )
    }
}

/**
 * Top-Three Gold (#1), Silver (#2), and Bronze (#3) podium showcase.
 */
@Composable
private fun LeaderboardPodiumSection(
    podium: List<LeaderboardRowEntry>,
    copy: PenFightCopy
) {
    if (podium.isEmpty()) return
    val colors = PenFightThemeDefaults.extendedColors
    val podiumCd = stringResource(id = R.string.cd_leaderboard_podium)

    val first = podium.getOrNull(0)
    val second = podium.getOrNull(1)
    val third = podium.getOrNull(2)

    val goldColor = Color(0xFFF2B705)
    val silverColor = Color(0xFF9EA7B3)
    val bronzeColor = Color(0xFFCD7F32)

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.lg),
        color = colors.paperHudBackdrop,
        border = BorderStroke(1.5.dp, colors.paperBorder),
        shadowElevation = PenFightTokens.Elevation.card,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_podium_section")
            .semantics { contentDescription = podiumCd }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            PodiumSlotColumn(
                entry = second,
                rankNumber = 2,
                medalColor = silverColor,
                pillarHeight = 68.dp,
                copy = copy,
                modifier = Modifier.weight(1f)
            )
            PodiumSlotColumn(
                entry = first,
                rankNumber = 1,
                medalColor = goldColor,
                pillarHeight = 90.dp,
                copy = copy,
                modifier = Modifier.weight(1.12f)
            )
            PodiumSlotColumn(
                entry = third,
                rankNumber = 3,
                medalColor = bronzeColor,
                pillarHeight = 56.dp,
                copy = copy,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PodiumSlotColumn(
    entry: LeaderboardRowEntry?,
    rankNumber: Int,
    medalColor: Color,
    pillarHeight: Dp,
    copy: PenFightCopy,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    Column(
        modifier = modifier.testTag("leaderboard_podium_rank_$rankNumber"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (entry != null) {
            Box(
                modifier = Modifier
                    .size(if (rankNumber == 1) 48.dp else 40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            if (entry.isCurrentPlayer) {
                                listOf(colors.penBlue, colors.penBlueDark)
                            } else {
                                listOf(colors.penOrange, colors.penOrangeDark)
                            }
                        )
                    )
                    .border(2.2.dp, medalColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.isLocalCpuRecord) Icons.Rounded.SmartToy else Icons.Rounded.Person,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (rankNumber == 1) 26.dp else 20.dp)
                )
            }
            Text(
                text = entry.displayName,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (entry.isCurrentPlayer) colors.penBlueDark else colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = String.format(copy.leaderboardWinsShortFormat, entry.wins),
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary,
                maxLines = 1
            )
        } else {
            Spacer(modifier = Modifier.height(66.dp))
        }

        // Metallic Gold / Silver / Bronze Pillar
        Surface(
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
            color = medalColor.copy(alpha = if (entry != null) 0.28f else 0.12f),
            border = BorderStroke(1.8.dp, medalColor.copy(alpha = if (entry != null) 0.9f else 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(pillarHeight)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = medalColor,
                    modifier = Modifier.size(if (rankNumber == 1) 24.dp else 18.dp)
                )
                Text(
                    text = "#$rankNumber",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.inkPrimary
                )
            }
        }
    }
}

@Composable
private fun LeaderboardRankedRow(
    entry: LeaderboardRowEntry,
    copy: PenFightCopy
) {
    val colors = PenFightThemeDefaults.extendedColors
    val rankAccent = when (entry.rank) {
        1 -> Color(0xFFD49B00)
        2 -> Color(0xFF7B8794)
        3 -> Color(0xFFB56924)
        else -> colors.inkSecondary
    }
    val rowBg = if (entry.isCurrentPlayer) colors.penBlueSoft else colors.paperBeige.copy(alpha = 0.7f)
    val rowBorder = if (entry.isCurrentPlayer) colors.penBlue else colors.paperBorder
    val rowTag = if (entry.isCurrentPlayer) {
        "leaderboard_current_player_row"
    } else {
        "leaderboard_row_${entry.rank}"
    }

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.md),
        color = rowBg,
        border = BorderStroke(if (entry.isCurrentPlayer) 2.dp else 1.dp, rowBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(rowTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Rank Number Badge
            Surface(
                shape = CircleShape,
                color = rankAccent.copy(alpha = 0.16f),
                border = BorderStroke(1.2.dp, rankAccent),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#${entry.rank}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = rankAccent
                    )
                }
            }

            // Avatar Placeholder
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (entry.isCurrentPlayer) colors.penBlue else colors.penOrange),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.isLocalCpuRecord) Icons.Rounded.SmartToy else Icons.Rounded.Person,
                    contentDescription = stringResource(id = R.string.cd_player_avatar),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Player Name + Role Pill
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                        color = if (entry.isCurrentPlayer) colors.penBlue else colors.paperCream,
                        border = BorderStroke(1.dp, if (entry.isCurrentPlayer) colors.penBlueDark else colors.paperBorder)
                    ) {
                        Text(
                            text = if (entry.isCurrentPlayer) copy.leaderboardYouTag else copy.leaderboardLocalCpuTag,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (entry.isCurrentPlayer) Color.White else colors.inkSecondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = String.format(copy.leaderboardRecordShortFormat, entry.wins, entry.losses),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }

            // Highlighted Win Count
            Surface(
                shape = RoundedCornerShape(PenFightTokens.Radius.sm),
                color = colors.paperCream,
                border = BorderStroke(1.dp, colors.paperBorder)
            ) {
                Text(
                    text = String.format(copy.leaderboardWinsShortFormat, entry.wins),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.penOrangeDark,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun TwoPlayerLocalSummaryCard(
    summary: TwoPlayerLocalSummary,
    copy: PenFightCopy
) {
    val colors = PenFightThemeDefaults.extendedColors

    PaperCard(
        style = PaperCardStyle.BeigeElevated,
        title = copy.leaderboardTwoPlayerTitle,
        subtitle = copy.leaderboardTwoPlayerSubtitle,
        badgeText = copy.leaderboardTwoPlayerBadge,
        badgeColor = colors.penOrangeDark,
        leadingIcon = Icons.Rounded.Groups,
        testTag = "leaderboard_two_player_card"
    ) {
        Text(
            text = String.format(copy.leaderboardTwoPlayerMatchesFormat, summary.totalMatches),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.penBlueDark
        )
        HorizontalDivider(color = colors.paperBorder)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            summary.standings.take(6).forEach { player ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = player.playerName,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = String.format(copy.leaderboardRecordShortFormat, player.wins, player.losses),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.inkSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderboardEmptyStateCard(
    isWeekly: Boolean,
    copy: PenFightCopy
) {
    val colors = PenFightThemeDefaults.extendedColors
    PaperCard(
        style = PaperCardStyle.NotebookLined,
        title = copy.leaderboardEmptyTitle,
        badgeText = copy.leaderboardEmptyBadge,
        badgeColor = colors.penOrange,
        leadingIcon = Icons.Rounded.Leaderboard,
        testTag = "leaderboard_empty_card"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = PenFightTokens.Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(colors.penOrangeSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = colors.penOrangeDark,
                    modifier = Modifier.size(36.dp)
                )
            }
            Text(
                text = if (isWeekly) copy.leaderboardWeeklyEmptyBody else copy.leaderboardEmptyBody,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
