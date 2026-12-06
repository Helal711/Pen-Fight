package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import com.example.ui.viewmodel.CpuDifficulty
import com.example.ui.viewmodel.GameMode
import com.example.ui.viewmodel.PenFightUiState

/**
 * Polished Material 3 Modal Bottom Sheet for choosing VS CPU or 2 PLAYER mode.
 *
 * - VS CPU: Easy, Medium, Hard difficulty selection with descriptions + automatic CPU opponent name.
 * - 2 PLAYER: Player 1 & Player 2 name inputs with inline non-empty validation preventing invalid start.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModeSelectionBottomSheet(
    uiState: PenFightUiState,
    copy: PenFightCopy,
    onDismiss: () -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectDifficulty: (CpuDifficulty) -> Unit,
    onPlayer1Change: (String) -> Unit,
    onPlayer2Change: (String) -> Unit,
    onStartGame: () -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.paperCream,
        contentColor = colors.inkPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .width(44.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(PenFightTokens.Radius.pill))
                    .background(colors.paperBorder)
            )
        },
        modifier = Modifier.testTag("mode_selection_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PenFightTokens.Spacing.lg)
                .padding(bottom = PenFightTokens.Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.md)
        ) {
            // Sheet Header with title and explicit close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = copy.modeSheetTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = copy.modeSheetSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(PenFightTokens.Spacing.xs))
                PenFightIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(id = R.string.cd_close_sheet),
                    onClick = onDismiss,
                    testTag = "mode_sheet_close_button"
                )
            }

            // Mode Switcher Cards: VS CPU & 2 PLAYER
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
            ) {
                ModeTabCard(
                    title = copy.modeVsCpu,
                    icon = Icons.Rounded.SmartToy,
                    selected = uiState.selectedMode == GameMode.VS_CPU,
                    accentColor = colors.penBlue,
                    onClick = { onSelectMode(GameMode.VS_CPU) },
                    testTag = "mode_tab_vs_cpu",
                    modifier = Modifier.weight(1f)
                )
                ModeTabCard(
                    title = copy.modeTwoPlayer,
                    icon = Icons.Rounded.Groups,
                    selected = uiState.selectedMode == GameMode.TWO_PLAYER,
                    accentColor = colors.penOrange,
                    onClick = { onSelectMode(GameMode.TWO_PLAYER) },
                    testTag = "mode_tab_two_player",
                    modifier = Modifier.weight(1f)
                )
            }

            // Mode-specific configuration content
            when (uiState.selectedMode) {
                GameMode.VS_CPU -> {
                    VsCpuSection(
                        uiState = uiState,
                        copy = copy,
                        onSelectDifficulty = onSelectDifficulty
                    )
                }

                GameMode.TWO_PLAYER -> {
                    TwoPlayerSection(
                        uiState = uiState,
                        copy = copy,
                        onPlayer1Change = onPlayer1Change,
                        onPlayer2Change = onPlayer2Change,
                        onSubmit = onStartGame
                    )
                }
            }

            // START GAME button
            PenFightButton(
                text = copy.startGameButton,
                onClick = onStartGame,
                variant = PenFightButtonVariant.PrimaryOrange,
                leadingIcon = Icons.Rounded.PlayArrow,
                testTag = "mode_sheet_start_game_button"
            )
        }
    }
}

@Composable
private fun ModeTabCard(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val shape = RoundedCornerShape(PenFightTokens.Radius.md)
    val bgColor = if (selected) accentColor.copy(alpha = 0.14f) else colors.paperBeige
    val borderColor = if (selected) accentColor else colors.paperBorder
    val borderWidth = if (selected) 2.dp else 1.2.dp

    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = if (selected) 4.dp else 1.dp,
        modifier = modifier
            .clip(shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else colors.inkSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) accentColor else colors.inkPrimary
            )
        }
    }
}

@Composable
private fun VsCpuSection(
    uiState: PenFightUiState,
    copy: PenFightCopy,
    onSelectDifficulty: (CpuDifficulty) -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors

    Column(verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)) {
        Text(
            text = copy.cpuDifficultyHeader,
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary
        )

        CpuDifficulty.entries.forEach { difficulty ->
            val selected = uiState.selectedDifficulty == difficulty
            val accent = when (difficulty) {
                CpuDifficulty.EASY -> colors.difficultyEasy
                CpuDifficulty.MEDIUM -> colors.difficultyMedium
                CpuDifficulty.HARD -> colors.difficultyHard
            }
            val shape = RoundedCornerShape(PenFightTokens.Radius.md)

            Surface(
                shape = shape,
                color = if (selected) accent.copy(alpha = 0.12f) else colors.paperBeige,
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accent else colors.paperBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .clickable(role = Role.RadioButton) { onSelectDifficulty(difficulty) }
                    .testTag("difficulty_option_${difficulty.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = copy.difficultyLabel(difficulty),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.inkPrimary
                            )
                        }
                        Text(
                            text = copy.difficultyDescription(difficulty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary
                        )
                    }

                    if (selected) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        // Automatic CPU Opponent Preview
        Surface(
            shape = RoundedCornerShape(PenFightTokens.Radius.md),
            color = colors.penBlueSoft,
            border = BorderStroke(1.2.dp, colors.penBlue.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cpu_opponent_preview")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = copy.cpuOpponentPreviewLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.penBlueDark
                )
                Text(
                    text = "${uiState.playerName}  vs  ${uiState.autoCpuName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
            }
        }
    }
}

@Composable
private fun TwoPlayerSection(
    uiState: PenFightUiState,
    copy: PenFightCopy,
    onPlayer1Change: (String) -> Unit,
    onPlayer2Change: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors
    val showP1Error = uiState.showTwoPlayerValidation && !uiState.isPlayer1InputValid
    val showP2Error = uiState.showTwoPlayerValidation && !uiState.isPlayer2InputValid

    Column(verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)) {
        // Player 1 Input
        OutlinedTextField(
            value = uiState.player1Input,
            onValueChange = onPlayer1Change,
            label = { Text(copy.player1FieldLabel) },
            placeholder = { Text(copy.player1FieldPlaceholder) },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(colors.penBlue)
                )
            },
            singleLine = true,
            isError = showP1Error,
            supportingText = if (showP1Error) {
                {
                    Text(
                        text = copy.player1NameError,
                        color = colors.validationError,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else null,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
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
                .testTag("two_player_p1_input")
        )

        // Player 2 Input
        OutlinedTextField(
            value = uiState.player2Input,
            onValueChange = onPlayer2Change,
            label = { Text(copy.player2FieldLabel) },
            placeholder = { Text(copy.player2FieldPlaceholder) },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(colors.penOrange)
                )
            },
            singleLine = true,
            isError = showP2Error,
            supportingText = if (showP2Error) {
                {
                    Text(
                        text = copy.player2NameError,
                        color = colors.validationError,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else null,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            shape = RoundedCornerShape(PenFightTokens.Radius.md),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.penOrange,
                unfocusedBorderColor = colors.paperBorder,
                errorBorderColor = colors.validationError,
                focusedContainerColor = colors.paperCream,
                unfocusedContainerColor = colors.paperBeige.copy(alpha = 0.65f),
                errorContainerColor = colors.validationErrorSoft,
                focusedLabelColor = colors.penOrangeDark,
                unfocusedLabelColor = colors.inkSecondary,
                focusedTextColor = colors.inkPrimary,
                unfocusedTextColor = colors.inkPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("two_player_p2_input")
        )

        if (!uiState.canStartSelectedMode) {
            Text(
                text = copy.twoPlayerHelperHint,
                style = MaterialTheme.typography.labelMedium,
                color = if (uiState.showTwoPlayerValidation) colors.validationError else colors.inkSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}
