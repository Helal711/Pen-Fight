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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.settings.PlayerNameValidator
import com.example.shop.PenCatalog
import com.example.ui.components.CompactMenuTileButton
import com.example.ui.components.HeroDeskPensShowcase
import com.example.ui.components.ModeSelectionBottomSheet
import com.example.ui.components.PaperCard
import com.example.ui.components.PaperCardStyle
import com.example.ui.components.PenFightButton
import com.example.ui.components.PenFightButtonVariant
import com.example.ui.components.TopPlayerHudBar
import com.example.ui.layout.PortraitGameLayout
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.PenFightUiState

/**
 * Main Menu screen featuring top editable player profile & coin wallet,
 * PEN FIGHT branding with Bengali tagline, classroom desk two-pen showcase,
 * primary PLAY & SHOP buttons, compact secondary actions, Edit Player Name dialog,
 * and Mode Selection bottom sheet.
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
    equippedPenId: String = PenCatalog.CLASSIC_BALL_PEN_ID,
    onUpdatePlayerName: (String) -> Boolean = { false }
) {
    val colors = PenFightThemeDefaults.extendedColors
    var showEditNameDialog by remember { mutableStateOf(false) }

    PortraitGameLayout(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // A. Top Player Information (Editable Avatar + Name + Level left, Gold Coin Wallet right)
            val levelText = String.format(copy.levelBadgeFormat, uiState.currentLevel)
            TopPlayerHudBar(
                playerName = uiState.playerName,
                playerSubtitle = "$levelText • ${copy.tapToEditNameHint}",
                coinBalance = uiState.coinBalance,
                onEditPlayerName = { showEditNameDialog = true }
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

    // Editable Player Display Name Dialog (supports English & Bengali, max 16 chars)
    if (showEditNameDialog) {
        EditPlayerNameDialog(
            initialName = uiState.playerName,
            copy = copy,
            onDismiss = { showEditNameDialog = false },
            onSave = { candidate ->
                val saved = onUpdatePlayerName(candidate)
                if (saved) {
                    showEditNameDialog = false
                }
                saved
            }
        )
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

@Composable
private fun EditPlayerNameDialog(
    initialName: String,
    copy: PenFightCopy,
    onDismiss: () -> Unit,
    onSave: (String) -> Boolean
) {
    val colors = PenFightThemeDefaults.extendedColors
    var draftName by remember(initialName) { mutableStateOf(initialName.take(PlayerNameValidator.MAX_LENGTH)) }
    var showError by remember { mutableStateOf(false) }

    val attemptSave = {
        val valid = onSave(draftName)
        if (!valid) {
            showError = true
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        PaperCard(
            style = PaperCardStyle.BeigeElevated,
            title = copy.editPlayerNameTitle,
            subtitle = copy.editPlayerNameSubtitle,
            leadingIcon = Icons.Rounded.Edit,
            testTag = "edit_player_name_dialog"
        ) {
            OutlinedTextField(
                value = draftName,
                onValueChange = { updated ->
                    draftName = updated.take(PlayerNameValidator.MAX_LENGTH)
                    if (showError && draftName.trim().isNotEmpty()) {
                        showError = false
                    }
                },
                label = { Text(copy.editPlayerNameLabel) },
                placeholder = { Text(copy.editPlayerNamePlaceholder) },
                singleLine = true,
                isError = showError,
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (showError) copy.editPlayerNameEmptyError else "",
                            color = colors.validationError,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = "${draftName.length}/${PlayerNameValidator.MAX_LENGTH}",
                            color = colors.inkSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { attemptSave() }),
                shape = RoundedCornerShape(PenFightTokens.Radius.md),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.penBlue,
                    unfocusedBorderColor = colors.paperBorder,
                    errorBorderColor = colors.validationError,
                    focusedContainerColor = colors.paperCream,
                    unfocusedContainerColor = colors.paperBeige.copy(alpha = 0.65f),
                    errorContainerColor = colors.validationErrorSoft,
                    focusedLabelColor = colors.penBlue,
                    unfocusedLabelColor = colors.inkSecondary,
                    focusedTextColor = colors.inkPrimary,
                    unfocusedTextColor = colors.inkPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_name_input")
            )

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
            ) {
                PenFightButton(
                    text = copy.cancelButton,
                    onClick = onDismiss,
                    variant = PenFightButtonVariant.PaperSecondary,
                    fullWidth = false,
                    modifier = Modifier.weight(1f),
                    testTag = "edit_name_cancel_button"
                )
                PenFightButton(
                    text = copy.saveButton,
                    onClick = attemptSave,
                    variant = PenFightButtonVariant.PrimaryOrange,
                    fullWidth = false,
                    modifier = Modifier.weight(1f),
                    testTag = "edit_name_save_button"
                )
            }
        }
    }
}
