package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.audio.HapticCue
import com.example.audio.LocalHapticPlayer
import com.example.audio.LocalSoundPlayer
import com.example.audio.SoundEffect
import com.example.settings.AppSettings
import com.example.ui.components.PaperCard
import com.example.ui.components.PaperCardStyle
import com.example.ui.components.PenFightButton
import com.example.ui.components.PenFightButtonVariant
import com.example.ui.components.PenFightIconButton
import com.example.ui.layout.PortraitGameLayout
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import com.example.ui.viewmodel.AppLanguage
import kotlin.math.roundToInt

private enum class SettingsInfoDialogType {
    NONE,
    ABOUT,
    PRIVACY_PLACEHOLDER
}

@Composable
fun SettingsScreen(
    copy: PenFightCopy,
    settings: AppSettings,
    appVersionName: String,
    missingAudioAssetsCount: Int,
    onToggleMusic: (Boolean) -> Unit,
    onChangeMusicVolume: (Float) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onChangeSfxVolume: (Float) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleGrid: (Boolean) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val soundPlayer = LocalSoundPlayer.current
    val hapticPlayer = LocalHapticPlayer.current
    var activeDialog by remember { mutableStateOf(SettingsInfoDialogType.NONE) }

    PortraitGameLayout(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PenFightIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_navigate_back),
                    onClick = {
                        soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                        hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                        onNavigateBack()
                    },
                    testTag = "settings_back_button"
                )
                Spacer(modifier = Modifier.width(PenFightTokens.Spacing.sm))
                Surface(
                    shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                    color = colors.paperHudBackdrop,
                    border = BorderStroke(1.2.dp, colors.paperBorder),
                    shadowElevation = PenFightTokens.Elevation.button
                ) {
                    Text(
                        text = copy.settingsTitle,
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

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.md))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.md)
            ) {
                // 1. AUDIO: Music ON/OFF + Volume Slider, SFX ON/OFF + Volume Slider
                PaperCard(
                    style = PaperCardStyle.BeigeElevated,
                    title = copy.settingsAudioSectionTitle,
                    subtitle = copy.settingsAudioSectionSubtitle,
                    leadingIcon = Icons.Rounded.MusicNote,
                    testTag = "settings_audio_card"
                ) {
                    SettingsToggleRow(
                        label = copy.settingsMusicLabel,
                        checked = settings.audio.musicEnabled,
                        activeColor = colors.penBlue,
                        testTag = "settings_music_switch",
                        onCheckedChange = {
                            onToggleMusic(it)
                            hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                        }
                    )

                    SettingsVolumeSlider(
                        label = copy.settingsMusicVolumeLabel,
                        value = settings.audio.musicVolume,
                        enabled = settings.audio.musicEnabled,
                        activeColor = colors.penBlue,
                        testTag = "settings_music_volume_slider",
                        onValueChange = onChangeMusicVolume
                    )

                    HorizontalDivider(color = colors.paperBorder)

                    SettingsToggleRow(
                        label = copy.settingsSfxLabel,
                        checked = settings.audio.sfxEnabled,
                        activeColor = colors.penOrange,
                        testTag = "settings_sfx_switch",
                        onCheckedChange = {
                            onToggleSfx(it)
                            if (it) soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                            hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                        }
                    )

                    SettingsVolumeSlider(
                        label = copy.settingsSfxVolumeLabel,
                        value = settings.audio.sfxVolume,
                        enabled = settings.audio.sfxEnabled,
                        activeColor = colors.penOrange,
                        testTag = "settings_sfx_volume_slider",
                        onValueChange = onChangeSfxVolume
                    )

                    if (missingAudioAssetsCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(PenFightTokens.Radius.sm),
                            color = colors.paperCream,
                            border = BorderStroke(1.dp, colors.paperBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = copy.settingsAudioAssetsPendingNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // 2. FEEDBACK: Vibration ON/OFF
                PaperCard(
                    style = PaperCardStyle.BeigeElevated,
                    title = copy.settingsFeedbackSectionTitle,
                    subtitle = copy.settingsFeedbackSectionSubtitle,
                    leadingIcon = Icons.Rounded.Vibration,
                    testTag = "settings_vibration_card"
                ) {
                    SettingsToggleRow(
                        label = "${copy.settingsVibrationLabel}: ${if (settings.vibrationEnabled) copy.settingsVibrationOn else copy.settingsVibrationOff}",
                        checked = settings.vibrationEnabled,
                        activeColor = colors.penBlue,
                        testTag = "settings_vibration_switch",
                        onCheckedChange = { enabled ->
                            onToggleVibration(enabled)
                            soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                            if (enabled) hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                        }
                    )
                }

                // 3. LANGUAGE: Bangla / English
                PaperCard(
                    style = PaperCardStyle.BeigeElevated,
                    title = copy.settingsLanguageTitle,
                    subtitle = copy.settingsLanguageSubtitle,
                    leadingIcon = Icons.Rounded.Translate,
                    testTag = "settings_language_card"
                ) {
                    Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xxs))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
                    ) {
                        PenFightButton(
                            text = copy.englishOption,
                            onClick = {
                                soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                                hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                                onSelectLanguage(AppLanguage.ENGLISH)
                            },
                            variant = if (settings.language == AppLanguage.ENGLISH) {
                                PenFightButtonVariant.PrimaryBlue
                            } else {
                                PenFightButtonVariant.PaperSecondary
                            },
                            fullWidth = false,
                            modifier = Modifier.weight(1f),
                            testTag = "settings_lang_english_button"
                        )
                        PenFightButton(
                            text = copy.banglaOption,
                            onClick = {
                                soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                                hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                                onSelectLanguage(AppLanguage.BANGLA)
                            },
                            variant = if (settings.language == AppLanguage.BANGLA) {
                                PenFightButtonVariant.PrimaryOrange
                            } else {
                                PenFightButtonVariant.PaperSecondary
                            },
                            fullWidth = false,
                            modifier = Modifier.weight(1f),
                            testTag = "settings_lang_bangla_button"
                        )
                    }
                }

                // 4. ACCESSIBILITY: Reduce Motion + Arena Grid
                PaperCard(
                    style = PaperCardStyle.BeigeElevated,
                    title = copy.settingsReduceMotionTitle,
                    subtitle = copy.settingsReduceMotionSubtitle,
                    leadingIcon = Icons.Rounded.Animation,
                    testTag = "settings_reduce_motion_card"
                ) {
                    SettingsToggleRow(
                        label = if (settings.reduceMotion) copy.reduceMotionOn else copy.reduceMotionOff,
                        checked = settings.reduceMotion,
                        activeColor = colors.penBlue,
                        testTag = "settings_reduce_motion_switch",
                        onCheckedChange = {
                            soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                            hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                            onToggleReduceMotion(it)
                        }
                    )
                }

                PaperCard(
                    style = PaperCardStyle.BeigeElevated,
                    title = copy.settingsGridTitle,
                    subtitle = copy.settingsGridSubtitle,
                    leadingIcon = Icons.Rounded.GridOn,
                    testTag = "settings_grid_card"
                ) {
                    SettingsToggleRow(
                        label = if (settings.showCanvasGrid) copy.arenaGridOn else copy.arenaGridOff,
                        checked = settings.showCanvasGrid,
                        activeColor = colors.penOrange,
                        testTag = "settings_grid_switch",
                        onCheckedChange = {
                            soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                            hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                            onToggleGrid(it)
                        }
                    )
                }

                // 5. OTHER: About Pen Fight, Privacy Policy (Placeholder), App Version, Developer Credit
                PaperCard(
                    style = PaperCardStyle.BeigeElevated,
                    title = copy.settingsOtherSectionTitle,
                    leadingIcon = Icons.Rounded.Info,
                    testTag = "settings_other_card"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
                    ) {
                        PenFightButton(
                            text = copy.settingsAboutButton,
                            onClick = {
                                soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                                hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                                activeDialog = SettingsInfoDialogType.ABOUT
                            },
                            variant = PenFightButtonVariant.PaperSecondary,
                            leadingIcon = Icons.Rounded.Info,
                            fullWidth = false,
                            modifier = Modifier.weight(1f),
                            testTag = "settings_about_button"
                        )
                        PenFightButton(
                            text = copy.settingsPrivacyButton,
                            onClick = {
                                soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                                hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                                activeDialog = SettingsInfoDialogType.PRIVACY_PLACEHOLDER
                            },
                            variant = PenFightButtonVariant.PaperSecondary,
                            leadingIcon = Icons.Rounded.PrivacyTip,
                            fullWidth = false,
                            modifier = Modifier.weight(1f),
                            testTag = "settings_privacy_button"
                        )
                    }

                    HorizontalDivider(color = colors.paperBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = copy.settingsVersionLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary
                        )
                        Text(
                            text = "v$appVersionName",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.inkPrimary,
                            modifier = Modifier.testTag("settings_version_text")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = copy.settingsDeveloperCreditLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary
                        )
                        Text(
                            text = copy.settingsDeveloperCreditValue,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.penBlueDark,
                            modifier = Modifier.testTag("settings_developer_credit_text")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(PenFightTokens.Spacing.md))
            }
        }

        // About & Clearly Marked Privacy Policy Placeholder Dialogs
        if (activeDialog != SettingsInfoDialogType.NONE) {
            val isAbout = activeDialog == SettingsInfoDialogType.ABOUT
            Dialog(onDismissRequest = { activeDialog = SettingsInfoDialogType.NONE }) {
                PaperCard(
                    style = PaperCardStyle.NotebookLined,
                    title = if (isAbout) copy.settingsAboutButton else copy.settingsPrivacyPlaceholderTitle,
                    badgeText = if (isAbout) "v$appVersionName" else null,
                    badgeColor = colors.penBlue,
                    leadingIcon = if (isAbout) Icons.Rounded.Info else Icons.Rounded.PrivacyTip,
                    testTag = if (isAbout) "about_dialog" else "privacy_placeholder_dialog"
                ) {
                    Text(
                        text = if (isAbout) copy.settingsAboutBody else copy.settingsPrivacyPlaceholderBody,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.inkSecondary
                    )
                    if (isAbout) {
                        Text(
                            text = "${copy.settingsDeveloperCreditLabel}: ${copy.settingsDeveloperCreditValue}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.penBlueDark
                        )
                    }
                    Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xs))
                    PenFightButton(
                        text = copy.settingsCloseDialogButton,
                        onClick = { activeDialog = SettingsInfoDialogType.NONE },
                        variant = PenFightButtonVariant.PrimaryBlue,
                        testTag = "settings_info_dialog_close"
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = colors.inkPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = activeColor,
                uncheckedThumbColor = colors.inkSecondary,
                uncheckedTrackColor = colors.paperBeigeDeep
            )
        )
    }
}

@Composable
private fun SettingsVolumeSlider(
    label: String,
    value: Float,
    enabled: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    val colors = PenFightThemeDefaults.extendedColors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) colors.inkSecondary else colors.inkMuted
            )
            Text(
                text = "${(value.coerceIn(0f, 1f) * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (enabled) activeColor else colors.inkMuted
            )
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = activeColor,
                activeTrackColor = activeColor,
                inactiveTrackColor = colors.paperBeigeDeep
            )
        )
    }
}
