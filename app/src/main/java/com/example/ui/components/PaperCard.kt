package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens

enum class PaperCardStyle {
    NotebookLined,
    BeigeElevated,
    TranslucentHud
}

/**
 * Reusable beige and notebook-paper inspired card component with soft shadows,
 * optional notebook ruling lines, and consistent Material 3 spacing.
 */
@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    style: PaperCardStyle = PaperCardStyle.NotebookLined,
    title: String? = null,
    subtitle: String? = null,
    badgeText: String? = null,
    badgeColor: Color? = null,
    leadingIcon: ImageVector? = null,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val colors = PenFightThemeDefaults.extendedColors
    val shape = RoundedCornerShape(PenFightTokens.Radius.lg)

    val containerColor = when (style) {
        PaperCardStyle.NotebookLined -> colors.paperCream
        PaperCardStyle.BeigeElevated -> colors.paperBeige
        PaperCardStyle.TranslucentHud -> colors.paperHudBackdrop
    }

    val ruleColor = colors.paperRuleLine
    val marginColor = colors.paperMarginRed

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = shape,
        color = containerColor,
        shadowElevation = when (style) {
            PaperCardStyle.TranslucentHud -> PenFightTokens.Elevation.badge
            else -> PenFightTokens.Elevation.card
        },
        border = BorderStroke(1.5.dp, colors.paperBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (style == PaperCardStyle.NotebookLined) {
                        Modifier.drawBehind {
                            val lineSpacingPx = 28.dp.toPx()
                            var y = lineSpacingPx
                            while (y < size.height) {
                                drawLine(
                                    color = ruleColor.copy(alpha = 0.55f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx()
                                )
                                y += lineSpacingPx
                            }
                            val marginX = 28.dp.toPx()
                            drawLine(
                                color = marginColor.copy(alpha = 0.55f),
                                start = Offset(marginX, 0f),
                                end = Offset(marginX, size.height),
                                strokeWidth = 1.5.dp.toPx()
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(
                    start = if (style == PaperCardStyle.NotebookLined) 36.dp else PenFightTokens.Spacing.md,
                    end = PenFightTokens.Spacing.md,
                    top = PenFightTokens.Spacing.md,
                    bottom = PenFightTokens.Spacing.md
                ),
            verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
        ) {
            if (title != null || badgeText != null || leadingIcon != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (leadingIcon != null) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.penBlueSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = leadingIcon,
                                    contentDescription = null,
                                    tint = colors.penBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(PenFightTokens.Spacing.sm))
                        }
                        Column {
                            if (title != null) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.inkPrimary
                                )
                            }
                            if (subtitle != null) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkSecondary
                                )
                            }
                        }
                    }
                    if (badgeText != null) {
                        Spacer(modifier = Modifier.width(PenFightTokens.Spacing.xs))
                        PaperBadge(
                            text = badgeText,
                            accentColor = badgeColor ?: colors.penOrange
                        )
                    }
                }
            }
            content()
        }
    }
}

/**
 * Compact rounded pill badge used on paper cards and headers.
 */
@Composable
fun PaperBadge(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(PenFightTokens.Radius.pill))
            .background(accentColor.copy(alpha = 0.16f))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor
        )
    }
}
