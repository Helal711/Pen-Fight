package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.result.MatchResult
import com.example.ui.components.CoinRewardBreakdownCard
import com.example.ui.components.CoinWalletPill
import com.example.ui.components.FlyingCoinsWalletOverlay
import com.example.ui.components.PaperCard
import com.example.ui.components.PaperCardStyle
import com.example.ui.components.PenFightButton
import com.example.ui.components.PenFightButtonVariant
import com.example.ui.components.ResultPenIllustration
import com.example.ui.components.RoundHistorySection
import com.example.ui.components.VictoryConfettiOverlay
import com.example.ui.components.rememberAnimatedWalletBalance
import com.example.ui.layout.PortraitGameLayout
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens

/**
 * Phase 5 Victory screen celebrating match victory with confetti, animated winning pen,
 * round-by-round breakdown, animated gold coin reward, and Play Again / Shop / Main Menu actions.
 */
@Composable
fun VictoryScreen(
    result: MatchResult,
    copy: PenFightCopy,
    reduceMotion: Boolean,
    onNextLevel: () -> Unit,
    onOpenShop: () -> Unit,
    onMainMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val animatedBalance = rememberAnimatedWalletBalance(
        previousBalance = result.previousCoinBalance,
        updatedBalance = result.updatedCoinBalance,
        reduceMotion = reduceMotion
    )

    var contentVisible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { contentVisible = true }

    BackHandler(onBack = onMainMenu)

    PortraitGameLayout(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Festive confetti celebration layer behind cards
            VictoryConfettiOverlay(reduceMotion = reduceMotion)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.md)
            ) {
                // Top wallet counter bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoinWalletPill(
                        coinBalance = animatedBalance,
                        testTag = "victory_coin_wallet_pill"
                    )
                }

                // Large VICTORY heading + Bengali victory text
                AnimatedVisibility(
                    visible = contentVisible,
                    enter = fadeIn() + scaleIn(
                        initialScale = 0.88f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
                ) {
                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.lg),
                        color = colors.paperHudBackdrop,
                        border = BorderStroke(2.2.dp, colors.coinGold),
                        shadowElevation = PenFightTokens.Elevation.card,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("victory_header_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = copy.victoryHeading,
                                style = MaterialTheme.typography.displaySmall,
                                color = colors.penOrangeDark,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = copy.victoryBengaliBanner,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.coinGoldText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Animated winning pen illustration
                ResultPenIllustration(
                    winnerSlot = result.winnerSlot,
                    isVictory = true,
                    reduceMotion = reduceMotion
                )

                // Notebook paper result card: winner, points score, level & round-by-round breakdown
                PaperCard(
                    style = PaperCardStyle.NotebookLined,
                    title = result.winnerName,
                    subtitle = "${copy.winnerLabel} • ${String.format(copy.levelBadgeFormat, result.levelNumber)}",
                    badgeText = "${result.player1Score} — ${result.player2Score}",
                    badgeColor = colors.penOrangeDark,
                    leadingIcon = Icons.Rounded.EmojiEvents,
                    testTag = "victory_result_card"
                ) {
                    // Match Scoreboard Row
                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.md),
                        color = colors.paperBeige,
                        border = BorderStroke(1.dp, colors.paperBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = result.player1Name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.penBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = result.player1Score.toString(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.inkPrimary
                                )
                            }
                            Text(
                                text = "—",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.inkMuted
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = result.player2Name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.penOrangeDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = result.player2Score.toString(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.inkPrimary
                                )
                            }
                        }
                    }

                    RoundHistorySection(
                        history = result.statistics.roundHistory,
                        copy = copy
                    )
                }

                // Gold coin reward breakdown card
                CoinRewardBreakdownCard(
                    result = result,
                    animatedWalletBalance = animatedBalance,
                    isVictoryScreen = true,
                    copy = copy
                )

                // Functional action buttons: NEXT LEVEL (primary), SHOP, MAIN MENU
                val nextLevelNumber = result.levelNumber + 1
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
                ) {
                    PenFightButton(
                        text = String.format(copy.nextLevelButtonFormat, nextLevelNumber),
                        onClick = onNextLevel,
                        variant = PenFightButtonVariant.PrimaryOrange,
                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        testTag = "victory_next_level_button"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
                    ) {
                        PenFightButton(
                            text = copy.shopRewardButton,
                            onClick = onOpenShop,
                            variant = PenFightButtonVariant.PrimaryBlue,
                            leadingIcon = Icons.Rounded.Storefront,
                            fullWidth = false,
                            modifier = Modifier.weight(1f),
                            testTag = "victory_shop_button"
                        )
                        PenFightButton(
                            text = copy.mainMenuButton,
                            onClick = onMainMenu,
                            variant = PenFightButtonVariant.PaperSecondary,
                            leadingIcon = Icons.Rounded.Home,
                            fullWidth = false,
                            modifier = Modifier.weight(1f),
                            testTag = "victory_main_menu_button"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xs))
            }

            // Flying gold coins arcing toward the top-right wallet pill
            FlyingCoinsWalletOverlay(
                coinsEarned = result.reward.totalCoinsEarned,
                reduceMotion = reduceMotion
            )
        }
    }
}
