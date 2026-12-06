package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.shop.PendingPurchaseTarget
import com.example.shop.PurchaseSuccessEvent
import com.example.shop.ShopPurchaseError
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import com.example.ui.viewmodel.AppLanguage
import kotlinx.coroutines.delay

/**
 * Material 3 Purchase Confirmation Dialog showing item illustration, name, rarity,
 * price, current wallet balance, and remaining balance after purchase.
 */
@Composable
fun PurchaseConfirmationDialog(
    target: PendingPurchaseTarget,
    currentWalletBalance: Int,
    isPurchasing: Boolean,
    lastError: ShopPurchaseError?,
    language: AppLanguage,
    copy: PenFightCopy,
    onConfirmPurchase: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors
    val price = target.priceCoins.coerceAtLeast(0)
    val remainingBalance = currentWalletBalance - price
    val canAfford = remainingBalance >= 0

    val itemName = when (target) {
        is PendingPurchaseTarget.Pen -> if (language == AppLanguage.BANGLA) target.item.nameBn else target.item.nameEn
        is PendingPurchaseTarget.Theme -> if (language == AppLanguage.BANGLA) target.theme.nameBn else target.theme.nameEn
    }

    Dialog(
        onDismissRequest = { if (!isPurchasing) onCancel() },
        properties = DialogProperties(
            dismissOnBackPress = !isPurchasing,
            dismissOnClickOutside = !isPurchasing
        )
    ) {
        Surface(
            shape = RoundedCornerShape(PenFightTokens.Radius.lg),
            color = colors.paperCream,
            border = BorderStroke(2.dp, colors.paperBorder),
            shadowElevation = PenFightTokens.Elevation.stage,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("purchase_confirmation_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(PenFightTokens.Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
            ) {
                Text(
                    text = copy.shopPurchaseConfirmTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.inkPrimary,
                    textAlign = TextAlign.Center
                )

                // Item Illustration Showcase
                Surface(
                    shape = RoundedCornerShape(PenFightTokens.Radius.md),
                    color = colors.paperBeige,
                    border = BorderStroke(1.2.dp, colors.paperBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (target is PendingPurchaseTarget.Theme) 144.dp else 112.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(PenFightTokens.Spacing.sm),
                        contentAlignment = Alignment.Center
                    ) {
                        when (target) {
                            is PendingPurchaseTarget.Pen -> {
                                PenPreviewCanvas(
                                    appearance = target.item.appearance,
                                    angleDegrees = -10f,
                                    renderTier = PenAssetRenderTier.SHOP_CARD,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(86.dp)
                                )
                            }

                            is PendingPurchaseTarget.Theme -> {
                                DeskThemePreviewCanvas(
                                    theme = target.theme,
                                    modifier = Modifier
                                        .fillMaxWidth(0.86f)
                                        .height(126.dp)
                                )
                            }
                        }
                    }
                }

                // Item Name + Optional Rarity Badge
                Text(
                    text = itemName,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.inkPrimary,
                    textAlign = TextAlign.Center
                )

                when (target) {
                    is PendingPurchaseTarget.Pen -> {
                        val materialText = if (language == AppLanguage.BANGLA) {
                            target.item.materialBn
                        } else {
                            target.item.materialEn
                        }
                        RarityBadge(rarity = target.item.rarity, copy = copy)
                        Text(
                            text = materialText,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    is PendingPurchaseTarget.Theme -> {
                        RarityBadge(rarity = target.theme.rarity, copy = copy)
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Balance Breakdown Card
                Surface(
                    shape = RoundedCornerShape(PenFightTokens.Radius.md),
                    color = colors.paperBeige.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, colors.paperBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(PenFightTokens.Spacing.md),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BalanceLineItem(
                            label = copy.shopPurchasePriceLabel,
                            coins = price,
                            valueColor = colors.penOrangeDark,
                            testTag = "confirm_dialog_price"
                        )
                        BalanceLineItem(
                            label = copy.shopCurrentWalletLabel,
                            coins = currentWalletBalance,
                            valueColor = colors.inkPrimary,
                            testTag = "confirm_dialog_current_wallet"
                        )
                        HorizontalDivider(color = colors.paperBorder)
                        BalanceLineItem(
                            label = copy.shopRemainingBalanceLabel,
                            coins = remainingBalance.coerceAtLeast(0),
                            valueColor = if (canAfford) colors.shopOwnedGreen else colors.validationError,
                            emphasized = true,
                            testTag = "confirm_dialog_remaining_wallet"
                        )
                    }
                }

                if (!canAfford || lastError == ShopPurchaseError.INSUFFICIENT_COINS) {
                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.sm),
                        color = colors.validationErrorSoft,
                        border = BorderStroke(1.dp, colors.validationError.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = copy.shopPurchaseErrorInsufficient,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.validationError,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                } else if (lastError == ShopPurchaseError.ALREADY_OWNED) {
                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.sm),
                        color = colors.shopOwnedGreenSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = copy.shopPurchaseErrorAlreadyOwned,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.shopOwnedGreen,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Action Buttons
                PenFightButton(
                    text = copy.shopConfirmPurchaseButton,
                    onClick = onConfirmPurchase,
                    variant = PenFightButtonVariant.PrimaryOrange,
                    leadingIcon = Icons.Rounded.ShoppingBag,
                    enabled = canAfford && !isPurchasing,
                    testTag = "confirm_purchase_button"
                )

                PenFightButton(
                    text = copy.cancelButton,
                    onClick = onCancel,
                    variant = PenFightButtonVariant.PaperSecondary,
                    enabled = !isPurchasing,
                    testTag = "cancel_purchase_button"
                )
            }
        }
    }
}

@Composable
private fun BalanceLineItem(
    label: String,
    coins: Int,
    valueColor: androidx.compose.ui.graphics.Color,
    emphasized: Boolean = false,
    testTag: String
) {
    val colors = PenFightThemeDefaults.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasized) {
                MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = colors.inkSecondary
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            GoldCoinIcon(size = 18.dp)
            Text(
                text = coins.toString(),
                style = if (emphasized) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.titleSmall
                },
                color = valueColor
            )
        }
    }
}

/**
 * Celebratory animated feedback banner shown immediately after a successful virtual-coin unlock.
 */
@Composable
fun PurchaseSuccessBanner(
    event: PurchaseSuccessEvent?,
    language: AppLanguage,
    copy: PenFightCopy,
    reduceMotion: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val lockShake = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(0f) }
    var unlockedStage by remember(event?.nonce) { mutableStateOf(reduceMotion) }

    LaunchedEffect(event?.nonce, reduceMotion) {
        if (event != null) {
            if (reduceMotion) {
                unlockedStage = true
                lockShake.snapTo(0f)
                burstProgress.snapTo(1f)
            } else {
                unlockedStage = false
                lockShake.snapTo(0f)
                burstProgress.snapTo(0f)
                // Brief tactile lock shake before popping open
                lockShake.animateTo(-14f, tween(55))
                lockShake.animateTo(14f, tween(55))
                lockShake.animateTo(-8f, tween(50))
                lockShake.animateTo(0f, tween(45))
                unlockedStage = true
                burstProgress.animateTo(1f, tween(420))
            }
            delay(2300L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = event != null,
        enter = if (reduceMotion) {
            fadeIn(tween(90))
        } else {
            slideInVertically(
                initialOffsetY = { -it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) + scaleIn(initialScale = 0.92f) + fadeIn()
        },
        exit = fadeOut(tween(if (reduceMotion) 90 else 220)) + slideOutVertically(targetOffsetY = { -it / 2 }),
        modifier = modifier
    ) {
        if (event != null) {
            val localizedName = if (language == AppLanguage.BANGLA) event.itemNameBn else event.itemNameEn
            Surface(
                shape = RoundedCornerShape(PenFightTokens.Radius.md),
                color = colors.paperCream,
                border = BorderStroke(2.dp, colors.coinGold),
                shadowElevation = PenFightTokens.Elevation.stage,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("purchase_success_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!reduceMotion && unlockedStage && burstProgress.value < 0.98f) {
                            val p = burstProgress.value
                            Canvas(modifier = Modifier.size(44.dp)) {
                                val r = size.minDimension * (0.28f + p * 0.42f)
                                drawCircle(
                                    color = colors.coinGold.copy(alpha = (1f - p) * 0.85f),
                                    radius = r,
                                    style = Stroke(width = (3.dp.toPx()) * (1f - p * 0.5f))
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (unlockedStage) colors.shopOwnedGreenSoft else colors.coinGoldLight.copy(alpha = 0.5f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (unlockedStage) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = stringResource(id = R.string.cd_purchase_success),
                                tint = if (unlockedStage) colors.shopOwnedGreen else colors.coinGoldDark,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        rotationZ = lockShake.value
                                    }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = copy.shopPurchaseSuccessTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.shopOwnedGreen
                        )
                        Text(
                            text = copy.shopPurchaseSuccessBodyFormat.format(localizedName),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkPrimary
                        )
                    }
                }
            }
        }
    }
}
