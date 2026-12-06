package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CompactMenuTileButton
import com.example.ui.components.HeroDeskPensShowcase
import com.example.ui.components.ModeSelectionBottomSheet
import com.example.ui.components.PenFightButton
import com.example.ui.components.PenFightButtonVariant
import com.example.ui.components.TopPlayerHudBar
import com.example.ui.layout.PortraitGameLayout
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import com.example.shop.PenCatalog
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.PenFightUiState

/**
 * Main Menu screen featuring top player profile & coin wallet,
 * PEN FIGHT branding with Bengali tagline, classroom desk two-pen showcase,
 * primary PLAY & SHOP buttons, compact secondary actions, and Mode Selection bottom sheet.
 */
@Composable
fun HomeScreen(
    uiState: PenFightUiState,
    copy: PenFightCopy,
    onOpenModeSheet: () -> Unit,
    onDismissModeSheet: () -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectDifficulty: (CpuDifficulty) -> Unit,
    onPlayer1Change: (String) -> Unit,
    onPlayer2Change: (String) -> Unit,
    onStartGame: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    modifier: Modifier = Modifier,
    equippedPenId: String = PenCatalog.CLASSIC_BALL_PEN_ID
) {
    val colors = PenFightThemeDefaults.extendedColors

    PortraitGameLayout(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // A. Top Player Information (Avatar + Name left, Gold Coin Wallet right)
            TopPlayerHudBar(
                playerName = uiState.playerName,
                playerSubtitle = copy.playerLabel,
                coinBalance = uiState.coinBalance
            )

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.md))

            // B. Game Branding (Crossed Pens Emblem + Prominent PEN FIGHT Logo + Bengali Tagline)
            Surface(
                shape = RoundedCornerShape(PenFightTokens.Radius.lg),
                color = colors.paperHudBackdrop,
                border = BorderStroke(1.8.dp, colors.paperBorder),
                shadowElevation = PenFightTokens.Elevation.card,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.deskWoodShadow,
                        border = BorderStroke(2.dp, colors.paperCream),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_pen_fight_icon_1796269930432),
                            contentDescription = stringResource(id = R.string.cd_app_emblem),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(18.dp))
                        )
                    }

                    Spacer(modifier = Modifier.width(PenFightTokens.Spacing.md))

                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text(
                            text = copy.appTitle,
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = copy.bengaliTagline,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.penOrangeDark,
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.md))

            // C. Hero Section (Active classroom desk tabletop with two photorealistic pens)
            HeroDeskPensShowcase(
                caption = copy.heroStageCaption,
                equippedPenId = equippedPenId
            )

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.lg))

            // D. Main Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
            ) {
                // Large Orange PLAY button
                PenFightButton(
                    text = copy.playButton,
                    onClick = onOpenModeSheet,
                    variant = PenFightButtonVariant.PrimaryOrange,
                    leadingIcon = Icons.Rounded.PlayArrow,
                    testTag = "home_play_button",
                    modifier = Modifier.heightIn(min = 62.dp)
                )

                // Blue SHOP button
                PenFightButton(
                    text = copy.shopButton,
                    onClick = onOpenShop,
                    variant = PenFightButtonVariant.PrimaryBlue,
                    leadingIcon = Icons.Rounded.Storefront,
                    testTag = "home_shop_button"
                )

                Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xxs))

                // Smaller Settings, How to Play, and Leaderboard buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
                ) {
                    CompactMenuTileButton(
                        label = copy.settingsShortLabel,
                        icon = Icons.Rounded.Settings,
                        iconTint = colors.inkPrimary,
                        onClick = onOpenSettings,
                        testTag = "home_settings_button",
                        modifier = Modifier.weight(1f)
                    )
                    CompactMenuTileButton(
                        label = copy.howToPlayShortLabel,
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        iconTint = colors.penBlue,
                        onClick = onOpenRules,
                        testTag = "home_rules_button",
                        modifier = Modifier.weight(1f)
                    )
                    CompactMenuTileButton(
                        label = copy.leaderboardShortLabel,
                        icon = Icons.Rounded.Leaderboard,
                        iconTint = colors.penOrangeDark,
                        onClick = onOpenLeaderboard,
                        testTag = "home_leaderboard_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xs))
        }
    }

    // Mode Selection Modal Bottom Sheet
    if (uiState.isModeSheetOpen) {
        ModeSelectionBottomSheet(
            uiState = uiState,
            copy = copy,
            onDismiss = onDismissModeSheet,
            onSelectMode = onSelectMode,
            onSelectDifficulty = onSelectDifficulty,
            onPlayer1Change = onPlayer1Change,
            onPlayer2Change = onPlayer2Change,
            onStartGame = onStartGame
        )
    }
}
