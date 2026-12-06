package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.ability.AbilityRegistry
import com.example.shop.PenItem
import com.example.shop.ShopUiState
import com.example.ui.components.CoinWalletPill
import com.example.ui.components.GoldCoinIcon
import com.example.ui.components.PaperCard
import com.example.ui.components.PaperCardStyle
import com.example.ui.components.PenAssetRenderTier
import com.example.ui.components.PenFightButton
import com.example.ui.components.PenFightButtonVariant
import com.example.ui.components.PenFightIconButton
import com.example.ui.components.PenPreviewCanvas
import com.example.ui.components.PurchaseConfirmationDialog
import com.example.ui.components.PurchaseSuccessBanner
import com.example.ui.components.RarityBadge
import com.example.ui.components.RarityCardAmbientOverlay
import com.example.ui.components.rarityAccentColor
import com.example.ui.layout.PortraitGameLayout
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import com.example.ui.viewmodel.AppLanguage

/**
 * Dedicated Pen Details Screen showcasing a large Canvas preview, rarity, description,
 * configurable Weight/Grip/Speed/Control stats compared against the currently equipped pen,
 * and EQUIP / UNLOCK / EQUIPPED actions.
 */
@Composable
fun PenDetailsScreen(
    penId: String,
    shopState: ShopUiState,
    coinBalance: Int,
    language: AppLanguage,
    reduceMotion: Boolean,
    copy: PenFightCopy,
    onEquipPen: (String) -> Unit,
    onRequestBuyPen: (String) -> Unit,
    onConfirmPurchase: () -> Unit,
    onDismissPurchaseDialog: () -> Unit,
    onDismissSuccessBanner: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val pen: PenItem = shopState.findPen(penId) ?: shopState.equippedPen()
    val equippedPen: PenItem = shopState.equippedPen()

    val isOwned = shopState.collection.isPenOwned(pen.id)
    val isEquipped = shopState.collection.isPenEquipped(pen.id)
    val canAfford = coinBalance >= pen.priceCoins
    val missingCoins = (pen.priceCoins - coinBalance).coerceAtLeast(0)

    val penName = if (language == AppLanguage.BANGLA) pen.nameBn else pen.nameEn
    val penMaterial = if (language == AppLanguage.BANGLA) pen.materialBn else pen.materialEn
    val penDesc = if (language == AppLanguage.BANGLA) pen.descriptionBn else pen.descriptionEn
    val equippedPenName = if (language == AppLanguage.BANGLA) equippedPen.nameBn else equippedPen.nameEn
    val rarityAccent = rarityAccentColor(pen.rarity)
    val specialAbility = AbilityRegistry.abilityForPen(pen.id)

    PortraitGameLayout(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm)
            ) {
                // Top Bar: Back + Screen Title + Live Wallet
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
                            testTag = "pen_details_back_button"
                        )
                        Spacer(modifier = Modifier.width(PenFightTokens.Spacing.sm))
                        Surface(
                            shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                            color = colors.paperHudBackdrop,
                            border = BorderStroke(1.2.dp, colors.paperBorder),
                            shadowElevation = PenFightTokens.Elevation.button
                        ) {
                            Text(
                                text = copy.penDetailsTitle,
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

                    CoinWalletPill(
                        coinBalance = coinBalance,
                        testTag = "pen_details_wallet_badge"
                    )
                }

                Spacer(modifier = Modifier.height(PenFightTokens.Spacing.md))

                // Scrollable Showcase & Stats Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.md)
                ) {
                    // Large Hero Pen Preview Card
                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.lg),
                        color = colors.paperCream,
                        border = BorderStroke(2.dp, if (isEquipped) colors.penBlue else rarityAccent.copy(alpha = 0.5f)),
                        shadowElevation = PenFightTokens.Elevation.card,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pen_details_hero_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(PenFightTokens.Spacing.md),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RarityBadge(rarity = pen.rarity, copy = copy)
                                if (isEquipped) {
                                    Surface(
                                        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                                        color = colors.penBlueSoft
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = colors.penBlue,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = copy.shopEquippedBadge,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = colors.penBlueDark
                                            )
                                        }
                                    }
                                } else if (isOwned) {
                                    Surface(
                                        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                                        color = colors.shopOwnedGreenSoft
                                    ) {
                                        Text(
                                            text = copy.shopOwnedBadge,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.shopOwnedGreen,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                                        color = colors.paperBeige,
                                        border = BorderStroke(1.dp, colors.paperBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            GoldCoinIcon(size = 16.dp)
                                            Text(
                                                text = pen.priceCoins.toString(),
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (canAfford) colors.coinGoldText else colors.validationError
                                            )
                                        }
                                    }
                                }
                            }

                            // Large High-Resolution Product Showcase Stage
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(164.dp)
                                    .clip(RoundedCornerShape(PenFightTokens.Radius.md))
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                colors.paperCream,
                                                colors.paperBeige,
                                                colors.paperBeigeDeep.copy(alpha = 0.60f)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                PenPreviewCanvas(
                                    appearance = pen.appearance,
                                    angleDegrees = -10f,
                                    animateFloat = true,
                                    reduceMotion = reduceMotion,
                                    renderTier = PenAssetRenderTier.PEN_DETAILS,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(PenFightTokens.Spacing.sm)
                                )
                                RarityCardAmbientOverlay(
                                    rarity = pen.rarity,
                                    reduceMotion = reduceMotion
                                )
                            }

                            Text(
                                text = penName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.inkPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("pen_details_name")
                            )

                            Surface(
                                shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                                color = colors.paperBeige,
                                border = BorderStroke(1.dp, colors.paperBorder),
                                modifier = Modifier.testTag("pen_details_material")
                            ) {
                                Text(
                                    text = "${copy.penMaterialLabel}: $penMaterial",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.penBlueDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }

                            Text(
                                text = penDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkSecondary,
                                textAlign = TextAlign.Center
                            )

                            // Exclusive Special Ability Highlight (strictly Golden Fountain -> Golden Smash)
                            if (specialAbility != null) {
                                Surface(
                                    shape = RoundedCornerShape(PenFightTokens.Radius.md),
                                    color = colors.rarityLegendarySoft,
                                    border = BorderStroke(1.2.dp, colors.coinGold),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pen_details_ability_card")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = colors.rarityLegendary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = copy.abilityGoldenSmashTitle,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = colors.coinGoldText
                                            )
                                            Text(
                                                text = "${copy.abilityGoldenSmashDesc} • ${copy.abilityUsesLeftFormat.format(specialAbility.maxUsesPerMatch)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.inkSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Configurable Pen Stats + Live Comparison Card
                    PaperCard(
                        style = PaperCardStyle.NotebookLined,
                        title = copy.penStatsSectionTitle,
                        subtitle = if (isEquipped) {
                            copy.penStatsCurrentlyEquippedNote
                        } else {
                            "${copy.penStatsCompareLabel}: $equippedPenName"
                        },
                        leadingIcon = Icons.Rounded.Tune,
                        testTag = "pen_details_stats_card"
                    ) {
                        PenStatBarRow(
                            label = copy.statWeightLabel,
                            value = pen.stats.weight,
                            equippedValue = equippedPen.stats.weight,
                            showDelta = !isEquipped,
                            barColor = colors.penBlue,
                            reduceMotion = reduceMotion
                        )
                        PenStatBarRow(
                            label = copy.statGripLabel,
                            value = pen.stats.grip,
                            equippedValue = equippedPen.stats.grip,
                            showDelta = !isEquipped,
                            barColor = colors.shopOwnedGreen,
                            reduceMotion = reduceMotion
                        )
                        PenStatBarRow(
                            label = copy.statSpeedLabel,
                            value = pen.stats.speed,
                            equippedValue = equippedPen.stats.speed,
                            showDelta = !isEquipped,
                            barColor = colors.penOrange,
                            reduceMotion = reduceMotion
                        )
                        PenStatBarRow(
                            label = copy.statControlLabel,
                            value = pen.stats.control,
                            equippedValue = equippedPen.stats.control,
                            showDelta = !isEquipped,
                            barColor = colors.rarityEpic,
                            reduceMotion = reduceMotion
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = copy.penDetailsFairPlayNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(PenFightTokens.Spacing.sm))

                // Bottom Action Area (EQUIPPED / EQUIP / UNLOCK)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when {
                        isEquipped -> {
                            Surface(
                                shape = RoundedCornerShape(PenFightTokens.Radius.md),
                                color = colors.paperCream,
                                border = BorderStroke(2.dp, colors.penBlue),
                                shadowElevation = PenFightTokens.Elevation.button,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pen_details_equipped_badge")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp, horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = stringResource(id = R.string.cd_equipped_item),
                                        tint = colors.penBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = copy.shopEquippedBadge,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.penBlueDark
                                    )
                                }
                            }
                        }

                        isOwned -> {
                            PenFightButton(
                                text = copy.shopEquipButton,
                                onClick = { onEquipPen(pen.id) },
                                variant = PenFightButtonVariant.PrimaryBlue,
                                leadingIcon = Icons.Rounded.Create,
                                testTag = "pen_details_equip_button"
                            )
                        }

                        else -> {
                            if (!canAfford) {
                                Surface(
                                    shape = RoundedCornerShape(PenFightTokens.Radius.sm),
                                    color = colors.validationErrorSoft,
                                    border = BorderStroke(1.dp, colors.validationError.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = copy.shopNeedMoreCoinsFormat.format(missingCoins),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.validationError,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                            PenFightButton(
                                text = "${copy.shopUnlockButton} • ${pen.priceCoins}",
                                onClick = { onRequestBuyPen(pen.id) },
                                variant = PenFightButtonVariant.PrimaryOrange,
                                leadingIcon = Icons.Rounded.LockOpen,
                                enabled = canAfford,
                                testTag = "pen_details_unlock_button"
                            )
                        }
                    }
                }
            }

            // Celebratory Success Banner if user purchased directly from Pen Details
            PurchaseSuccessBanner(
                event = shopState.successEvent,
                language = language,
                copy = copy,
                reduceMotion = reduceMotion,
                onDismiss = onDismissSuccessBanner,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = PenFightTokens.Spacing.md, vertical = 68.dp)
            )
        }

        // Purchase Confirmation Dialog when unlocking from Pen Details
        shopState.pendingPurchase?.let { pending ->
            PurchaseConfirmationDialog(
                target = pending,
                currentWalletBalance = coinBalance,
                isPurchasing = shopState.isPurchasing,
                lastError = shopState.lastError,
                language = language,
                copy = copy,
                onConfirmPurchase = onConfirmPurchase,
                onCancel = onDismissPurchaseDialog
            )
        }
    }
}

@Composable
private fun PenStatBarRow(
    label: String,
    value: Int,
    equippedValue: Int,
    showDelta: Boolean,
    barColor: Color,
    reduceMotion: Boolean
) {
    val colors = PenFightThemeDefaults.extendedColors
    val clampedFraction = (value / 100f).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = clampedFraction,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 450),
        label = "pen_stat_bar_$label"
    )
    val delta = value - equippedValue

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.inkPrimary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "$value / 100",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.inkSecondary
                )
                if (showDelta && delta != 0) {
                    val deltaColor = if (delta > 0) colors.shopOwnedGreen else colors.validationError
                    val deltaBg = if (delta > 0) colors.shopOwnedGreenSoft else colors.validationErrorSoft
                    val deltaText = if (delta > 0) "+$delta" else "$delta"
                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                        color = deltaBg
                    ) {
                        Text(
                            text = deltaText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = deltaColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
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
                    .fillMaxWidth(animatedFraction)
                    .clip(RoundedCornerShape(PenFightTokens.Radius.pill))
                    .background(barColor)
            )
        }
    }
}
