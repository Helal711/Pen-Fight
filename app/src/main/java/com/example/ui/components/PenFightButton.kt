package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.HapticCue
import com.example.audio.LocalHapticPlayer
import com.example.audio.LocalSoundPlayer
import com.example.audio.SoundEffect
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens

enum class PenFightButtonVariant {
    PrimaryBlue,
    PrimaryOrange,
    PaperSecondary,
    WoodGhost
}

/**
 * Reusable tactile rounded game button with soft shadow, bottom depth bevel,
 * spring press feedback, and guaranteed >= 48dp accessible touch target.
 */
@Composable
fun PenFightButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PenFightButtonVariant = PenFightButtonVariant.PrimaryBlue,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    fullWidth: Boolean = true,
    testTag: String? = null
) {
    val colors = PenFightThemeDefaults.extendedColors
    val soundPlayer = LocalSoundPlayer.current
    val hapticPlayer = LocalHapticPlayer.current
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pen_fight_button_scale"
    )
    val pressOffsetDp by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) 2.5f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pen_fight_button_offset_y"
    )

    val shape = RoundedCornerShape(PenFightTokens.Radius.md)

    val (topColor, bottomColor, lipColor, contentColor, borderColor) = when (variant) {
        PenFightButtonVariant.PrimaryBlue -> ButtonPalette(
            top = colors.penBlue,
            bottom = colors.penBlue,
            lip = colors.penBlueDark,
            content = MaterialTheme.colorScheme.onPrimary,
            border = Color.White.copy(alpha = 0.28f)
        )
        PenFightButtonVariant.PrimaryOrange -> ButtonPalette(
            top = colors.penOrange,
            bottom = colors.penOrange,
            lip = colors.penOrangeDark,
            content = MaterialTheme.colorScheme.onSecondary,
            border = Color.White.copy(alpha = 0.30f)
        )
        PenFightButtonVariant.PaperSecondary -> ButtonPalette(
            top = colors.paperCream,
            bottom = colors.paperBeige,
            lip = colors.paperBorder,
            content = colors.inkPrimary,
            border = colors.paperBorder
        )
        PenFightButtonVariant.WoodGhost -> ButtonPalette(
            top = colors.paperHudBackdrop,
            bottom = colors.paperBeige.copy(alpha = 0.92f),
            lip = colors.deskWoodShadow.copy(alpha = 0.55f),
            content = colors.inkPrimary,
            border = colors.paperBorder
        )
    }

    val effectiveAlpha = if (enabled) 1f else 0.5f
    val buttonModifier = modifier
        .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = pressOffsetDp * density
            alpha = effectiveAlpha
        }

    // Outer container renders the subtle 3D bottom lip & soft drop shadow
    Box(
        modifier = buttonModifier
            .shadow(
                elevation = if (isPressed) 2.dp else PenFightTokens.Elevation.button,
                shape = shape,
                ambientColor = colors.softDropShadow,
                spotColor = colors.softDropShadow
            )
            .clip(shape)
            .background(lipColor)
            .padding(bottom = if (isPressed) 1.dp else 4.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(BorderStroke(1.2.dp, borderColor), shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = contentColor.copy(alpha = 0.25f)),
                onClick = {
                    soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                    hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                    onClick()
                }
            )
            .heightIn(min = PenFightTokens.Size.secondaryButtonHeight)
            .padding(horizontal = PenFightTokens.Spacing.lg, vertical = PenFightTokens.Spacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(PenFightTokens.Spacing.xs))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Circular tactile paper icon button (48dp touch target) for top bars and compact HUD controls.
 */
@Composable
fun PenFightIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    testTag: String? = null
) {
    val colors = PenFightThemeDefaults.extendedColors
    val soundPlayer = LocalSoundPlayer.current
    val hapticPlayer = LocalHapticPlayer.current
    val containerColor = if (highlighted) colors.penOrange else colors.paperHudBackdrop
    val contentColor = if (highlighted) MaterialTheme.colorScheme.onSecondary else colors.inkPrimary
    val borderColor = if (highlighted) colors.penOrangeDark else colors.paperBorder

    Surface(
        onClick = {
            soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
            hapticPlayer.trigger(HapticCue.BUTTON_TAP)
            onClick()
        },
        modifier = modifier
            .size(PenFightTokens.Size.minTouchTarget)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = PenFightTokens.Elevation.button,
        border = BorderStroke(1.2.dp, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private data class ButtonPalette(
    val top: Color,
    val bottom: Color,
    val lip: Color,
    val content: Color,
    val border: Color
)
