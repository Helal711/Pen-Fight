package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.shop.DeskTheme
import com.example.shop.PenItem
import com.example.shop.PenRarityFilter
import com.example.shop.ShopTab
import com.example.shop.ShopUiState
import com.example.ui.components.CoinWalletPill
import com.example.ui.components.DeskThemePreviewCanvas
import com.example.ui.components.GoldCoinIcon
import com.example.ui.components.PenAssetRenderTier
import com.example.ui.components.PenFightIconButton
import com.example.ui.components.PenPreviewCanvas
import com.example.ui.components.PurchaseConfirmationDialog
import com.example.ui.components.PurchaseSuccessBanner
import com.example.ui.components.RarityBadge
import com.example.ui.components.RarityCardAmbientOverlay
import com.example.ui.layout.PortraitGameLayout
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import com.example.ui.viewmodel.AppLanguage

/**
 * Full Phase 6 In-Game Virtual Coin Shop with PENS & THEMES tabs, rarity filters,
 * responsive two-column grid, 4 distinct item states, purchase confirmation, and live wallet.
 */
@Composable
fun ShopScreen(
    shopState: ShopUiState,
    coinBalance: Int,
    language: AppLanguage,
    reduceMotion: Boolean,
    copy: PenFightCopy,
    onSelectTab: (ShopTab) -> Unit,
    onSelectRarityFilter: (PenRarityFilter) -> Unit,
    onOpenPenDetails: (String) -> Unit,
    onRequestBuyPen: (String) -> Unit,
    onRequestBuyTheme: (String) -> Unit,
    onEquipTheme: (String) -> Unit,
    onConfirmPurchase: () -> Unit,
    onDismissPurchaseDialog: () -> Unit,
    onDismissSuccessBanner: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors

    PortraitGameLayout(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm)
            ) {
                // Top Bar: Back Button + Shop Title + Live Persisted Coin Wallet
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
                            testTag = "shop_back_button"
                        )
                        Spacer(modifier = Modifier.width(PenFightTokens.Spacing.sm))
                        Surface(
                            shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                            color = colors.paperHudBackdrop,
                            border = BorderStroke(1.2.dp, colors.paperBorder),
                            shadowElevation = PenFightTokens.Elevation.button
                        ) {
                            Text(
                                text = copy.shopTitle,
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
                        testTag = "shop_coin_wallet_badge"
                    )
                }

                Spacer(modifier = Modifier.height(PenFightTokens.Spacing.sm))

                // Segmented PENS / THEMES Tab Switcher
                ShopTabBar(
                    selectedTab = shopState.selectedTab,
                    pensOwnedCount = shopState.collection.ownedPenIds.size,
                    pensTotalCount = shopState.pens.size,
                    themesOwnedCount = shopState.collection.ownedThemeIds.size,
                    themesTotalCount = shopState.themes.size,
                    copy = copy,
                    onSelectTab = onSelectTab
                )

                Spacer(modifier = Modifier.height(PenFightTokens.Spacing.sm))

                // Smooth Tab Content Transition respecting Reduce Motion
                AnimatedContent(
                    targetState = shopState.selectedTab,
                    transitionSpec = {
                        val duration = if (reduceMotion) 0 else 200
                        fadeIn(tween(duration)) togetherWith fadeOut(tween(duration))
                    },
                    label = "shop_tab_transition",
                    modifier = Modifier.weight(1f)
                ) { activeTab ->
                    when (activeTab) {
                        ShopTab.PENS -> {
                            PensTabContent(
                                shopState = shopState,
                                coinBalance = coinBalance,
                                language = language,
                                reduceMotion = reduceMotion,
                                copy = copy,
                                onSelectRarityFilter = onSelectRarityFilter,
                                onOpenPenDetails = onOpenPenDetails,
                                onRequestBuyPen = onRequestBuyPen
                            )
                        }

                        ShopTab.THEMES -> {
                            ThemesTabContent(
                                shopState = shopState,
                                coinBalance = coinBalance,
                                language = language,
                                copy = copy,
                                onRequestBuyTheme = onRequestBuyTheme,
                                onEquipTheme = onEquipTheme
                            )
                        }
                    }
                }
            }

            // Celebratory Purchase Success Floating Banner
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

        // Purchase Confirmation Material 3 Dialog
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
private fun ShopTabBar(
    selectedTab: ShopTab,
    pensOwnedCount: Int,
    pensTotalCount: Int,
    themesOwnedCount: Int,
    themesTotalCount: Int,
    copy: PenFightCopy,
    onSelectTab: (ShopTab) -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors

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
            ShopTabButton(
                label = "${copy.shopTabPens} ($pensOwnedCount/$pensTotalCount)",
                icon = Icons.Rounded.Create,
                selected = selectedTab == ShopTab.PENS,
                activeColor = colors.penBlue,
                onClick = { onSelectTab(ShopTab.PENS) },
                testTag = "shop_tab_pens",
                modifier = Modifier.weight(1f)
            )
            ShopTabButton(
                label = "${copy.shopTabThemes} ($themesOwnedCount/$themesTotalCount)",
                icon = Icons.Rounded.Palette,
                selected = selectedTab == ShopTab.THEMES,
                activeColor = colors.penOrange,
                onClick = { onSelectTab(ShopTab.THEMES) },
                testTag = "shop_tab_themes",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ShopTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val shape = RoundedCornerShape(PenFightTokens.Radius.sm)

    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) activeColor else Color.Transparent,
        contentColor = if (selected) Color.White else colors.inkSecondary,
        modifier = modifier
            .heightIn(min = PenFightTokens.Size.minTouchTarget)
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
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PensTabContent(
    shopState: ShopUiState,
    coinBalance: Int,
    language: AppLanguage,
    reduceMotion: Boolean,
    copy: PenFightCopy,
    onSelectRarityFilter: (PenRarityFilter) -> Unit,
    onOpenPenDetails: (String) -> Unit,
    onRequestBuyPen: (String) -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors
    val filteredPens = shopState.filteredPens()

    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontal Rarity Filter Bar (ALL, COMMON, RARE, EPIC, LEGENDARY)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PenRarityFilter.entries.forEach { filter ->
                val isSelected = shopState.selectedRarityFilter == filter
                val chipAccent = when (filter) {
                    PenRarityFilter.ALL -> colors.penBlue
                    PenRarityFilter.COMMON -> colors.rarityCommon
                    PenRarityFilter.RARE -> colors.rarityRare
                    PenRarityFilter.EPIC -> colors.rarityEpic
                    PenRarityFilter.LEGENDARY -> colors.rarityLegendary
                }
                Surface(
                    onClick = { onSelectRarityFilter(filter) },
                    shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                    color = if (isSelected) chipAccent else colors.paperHudBackdrop,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) Color.White.copy(alpha = 0.6f) else colors.paperBorder
                    ),
                    modifier = Modifier
                        .heightIn(min = PenFightTokens.Size.minTouchTarget)
                        .testTag("rarity_filter_${filter.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!isSelected && filter != PenRarityFilter.ALL) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(chipAccent)
                            )
                        }
                        Text(
                            text = copy.rarityFilterLabel(filter),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) Color.White else colors.inkPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(PenFightTokens.Spacing.sm))

        // Responsive Two-Column Pen Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .testTag("shop_pens_grid"),
            contentPadding = PaddingValues(bottom = PenFightTokens.Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
        ) {
            items(filteredPens, key = { it.id }) { pen ->
                val isOwned = shopState.collection.isPenOwned(pen.id)
                val isEquipped = shopState.collection.isPenEquipped(pen.id)
                val canAfford = coinBalance >= pen.priceCoins

                PenShopGridCard(
                    pen = pen,
                    isOwned = isOwned,
                    isEquipped = isEquipped,
                    canAfford = canAfford,
                    missingCoins = (pen.priceCoins - coinBalance).coerceAtLeast(0),
                    language = language,
                    reduceMotion = reduceMotion,
                    copy = copy,
                    onCardClick = { onOpenPenDetails(pen.id) },
                    onUnlockClick = { onRequestBuyPen(pen.id) }
                )
            }
        }
    }
}

@Composable
private fun PenShopGridCard(
    pen: PenItem,
    isOwned: Boolean,
    isEquipped: Boolean,
    canAfford: Boolean,
    missingCoins: Int,
    language: AppLanguage,
    reduceMotion: Boolean,
    copy: PenFightCopy,
    onCardClick: () -> Unit,
    onUnlockClick: () -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors
    val penName = if (language == AppLanguage.BANGLA) pen.nameBn else pen.nameEn
    val penMaterial = if (language == AppLanguage.BANGLA) pen.materialBn else pen.materialEn
    val penDesc = if (language == AppLanguage.BANGLA) pen.descriptionBn else pen.descriptionEn

    val borderColor = when {
        isEquipped -> colors.penBlue
        isOwned -> colors.shopOwnedGreen.copy(alpha = 0.65f)
        else -> colors.paperBorder
    }
    val borderWidth = if (isEquipped) 2.5.dp else 1.5.dp

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.md),
        color = colors.paperCream,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = PenFightTokens.Elevation.card,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shop_pen_card_${pen.id}")
            .clickable(role = Role.Button, onClick = onCardClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Row: Rarity Badge + Lock/Equipped Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RarityBadge(rarity = pen.rarity, copy = copy)
                when {
                    isEquipped -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(id = R.string.cd_equipped_item),
                            tint = colors.penBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    !isOwned -> {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(id = R.string.cd_locked_item),
                            tint = colors.inkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Neutral Studio Showcase Tray (high contrast for dark, metallic, transparent & gold pens)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .clip(RoundedCornerShape(PenFightTokens.Radius.sm))
                    .background(
                        if (isEquipped) colors.penBlueSoft.copy(alpha = 0.55f)
                        else colors.paperBeige.copy(alpha = 0.88f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                PenPreviewCanvas(
                    appearance = pen.appearance,
                    angleDegrees = -10f,
                    renderTier = PenAssetRenderTier.SHOP_CARD,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                RarityCardAmbientOverlay(
                    rarity = pen.rarity,
                    reduceMotion = reduceMotion
                )
            }

            // Pen Name + Material + Short Description
            Text(
                text = penName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = penMaterial,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.penBlueDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("shop_pen_material_${pen.id}")
            )

            Text(
                text = penDesc,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Status / Price Strip (4 distinct states)
            when {
                isEquipped -> {
                    StatusStripBadge(
                        text = copy.shopEquippedBadge,
                        backgroundColor = colors.penBlueSoft,
                        contentColor = colors.penBlueDark,
                        testTag = "shop_pen_status_${pen.id}"
                    )
                    CompactCardActionButton(
                        text = copy.shopViewDetailsButton,
                        containerColor = colors.penBlue,
                        contentColor = Color.White,
                        enabled = true,
                        onClick = onCardClick,
                        testTag = "shop_pen_details_${pen.id}"
                    )
                }

                isOwned -> {
                    StatusStripBadge(
                        text = copy.shopOwnedBadge,
                        backgroundColor = colors.shopOwnedGreenSoft,
                        contentColor = colors.shopOwnedGreen,
                        testTag = "shop_pen_status_${pen.id}"
                    )
                    CompactCardActionButton(
                        text = copy.shopViewDetailsButton,
                        containerColor = colors.penBlue,
                        contentColor = Color.White,
                        enabled = true,
                        onClick = onCardClick,
                        testTag = "shop_pen_details_${pen.id}"
                    )
                }

                canAfford -> {
                    PriceRowPill(
                        priceCoins = pen.priceCoins,
                        freeLabel = copy.shopFreeLabel,
                        accentColor = colors.coinGoldText,
                        testTag = "shop_pen_price_${pen.id}"
                    )
                    CompactCardActionButton(
                        text = copy.shopUnlockButton,
                        containerColor = colors.penOrange,
                        contentColor = Color.White,
                        enabled = true,
                        onClick = onUnlockClick,
                        testTag = "shop_pen_unlock_${pen.id}"
                    )
                }

                else -> {
                    PriceRowPill(
                        priceCoins = pen.priceCoins,
                        freeLabel = copy.shopFreeLabel,
                        accentColor = colors.validationError,
                        testTag = "shop_pen_price_${pen.id}"
                    )
                    Text(
                        text = copy.shopNeedMoreCoinsFormat.format(missingCoins),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.validationError,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("shop_pen_insufficient_${pen.id}")
                    )
                    CompactCardActionButton(
                        text = copy.shopUnlockButton,
                        containerColor = colors.paperBeigeDeep,
                        contentColor = colors.inkMuted,
                        enabled = false,
                        onClick = {},
                        testTag = "shop_pen_unlock_${pen.id}"
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemesTabContent(
    shopState: ShopUiState,
    coinBalance: Int,
    language: AppLanguage,
    copy: PenFightCopy,
    onRequestBuyTheme: (String) -> Unit,
    onEquipTheme: (String) -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(PenFightTokens.Radius.md),
            color = colors.paperHudBackdrop,
            border = BorderStroke(1.dp, colors.paperBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = copy.shopThemesSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(PenFightTokens.Spacing.sm))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .testTag("shop_themes_grid"),
            contentPadding = PaddingValues(bottom = PenFightTokens.Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
        ) {
            items(shopState.themes, key = { it.id }) { theme ->
                val isOwned = shopState.collection.isThemeOwned(theme.id)
                val isEquipped = shopState.collection.isThemeEquipped(theme.id)
                val canAfford = coinBalance >= theme.priceCoins

                ThemeShopGridCard(
                    theme = theme,
                    isOwned = isOwned,
                    isEquipped = isEquipped,
                    canAfford = canAfford,
                    missingCoins = (theme.priceCoins - coinBalance).coerceAtLeast(0),
                    language = language,
                    copy = copy,
                    onUnlockClick = { onRequestBuyTheme(theme.id) },
                    onEquipClick = { onEquipTheme(theme.id) }
                )
            }
        }
    }
}

@Composable
private fun ThemeShopGridCard(
    theme: DeskTheme,
    isOwned: Boolean,
    isEquipped: Boolean,
    canAfford: Boolean,
    missingCoins: Int,
    language: AppLanguage,
    copy: PenFightCopy,
    onUnlockClick: () -> Unit,
    onEquipClick: () -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors
    val themeName = if (language == AppLanguage.BANGLA) theme.nameBn else theme.nameEn
    val themeDesc = if (language == AppLanguage.BANGLA) theme.descriptionBn else theme.descriptionEn

    val borderColor = when {
        isEquipped -> colors.penOrange
        isOwned -> colors.shopOwnedGreen.copy(alpha = 0.65f)
        else -> colors.paperBorder
    }

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.md),
        color = colors.paperCream,
        border = BorderStroke(if (isEquipped) 2.5.dp else 1.5.dp, borderColor),
        shadowElevation = PenFightTokens.Elevation.card,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shop_theme_card_${theme.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Row: Theme Rarity Badge + Lock/Equipped Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RarityBadge(rarity = theme.rarity, copy = copy)
                when {
                    isEquipped -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(id = R.string.cd_equipped_item),
                            tint = colors.penOrange,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    !isOwned -> {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(id = R.string.cd_locked_item),
                            tint = colors.inkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Realistic Photographic Classroom & Central Table Theme Preview Thumbnail
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp)
            ) {
                DeskThemePreviewCanvas(
                    theme = theme,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Text(
                text = themeName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = themeDesc,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            when {
                isEquipped -> {
                    StatusStripBadge(
                        text = copy.shopEquippedBadge,
                        backgroundColor = colors.penOrangeSoft,
                        contentColor = colors.penOrangeDark,
                        testTag = "shop_theme_status_${theme.id}"
                    )
                }

                isOwned -> {
                    StatusStripBadge(
                        text = copy.shopOwnedBadge,
                        backgroundColor = colors.shopOwnedGreenSoft,
                        contentColor = colors.shopOwnedGreen,
                        testTag = "shop_theme_status_${theme.id}"
                    )
                    CompactCardActionButton(
                        text = copy.shopEquipButton,
                        containerColor = colors.penBlue,
                        contentColor = Color.White,
                        enabled = true,
                        onClick = onEquipClick,
                        testTag = "shop_theme_equip_${theme.id}"
                    )
                }

                canAfford -> {
                    PriceRowPill(
                        priceCoins = theme.priceCoins,
                        freeLabel = copy.shopFreeLabel,
                        accentColor = colors.coinGoldText,
                        testTag = "shop_theme_price_${theme.id}"
                    )
                    CompactCardActionButton(
                        text = copy.shopUnlockButton,
                        containerColor = colors.penOrange,
                        contentColor = Color.White,
                        enabled = true,
                        onClick = onUnlockClick,
                        testTag = "shop_theme_unlock_${theme.id}"
                    )
                }

                else -> {
                    PriceRowPill(
                        priceCoins = theme.priceCoins,
                        freeLabel = copy.shopFreeLabel,
                        accentColor = colors.validationError,
                        testTag = "shop_theme_price_${theme.id}"
                    )
                    Text(
                        text = copy.shopNeedMoreCoinsFormat.format(missingCoins),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.validationError,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("shop_theme_insufficient_${theme.id}")
                    )
                    CompactCardActionButton(
                        text = copy.shopUnlockButton,
                        containerColor = colors.paperBeigeDeep,
                        contentColor = colors.inkMuted,
                        enabled = false,
                        onClick = {},
                        testTag = "shop_theme_unlock_${theme.id}"
                    )
                }
            }
        }
    }
}

@Composable
private fun PriceRowPill(
    priceCoins: Int,
    freeLabel: String,
    accentColor: Color,
    testTag: String
) {
    val colors = PenFightThemeDefaults.extendedColors
    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
        color = colors.paperBeige,
        border = BorderStroke(1.dp, colors.paperBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (priceCoins <= 0) {
                Text(
                    text = freeLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.shopOwnedGreen
                )
            } else {
                GoldCoinIcon(size = 16.dp)
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = priceCoins.toString(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
            }
        }
    }
}

@Composable
private fun StatusStripBadge(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
        color = backgroundColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactCardActionButton(
    text: String,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(PenFightTokens.Radius.sm),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PenFightTokens.Size.minTouchTarget)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
