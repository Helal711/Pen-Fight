package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

private val PenFightColorScheme = lightColorScheme(
    primary = PenBlue,
    onPrimary = InkOnAccent,
    primaryContainer = PenBlueSoft,
    onPrimaryContainer = PenBlueDark,
    secondary = PenOrange,
    onSecondary = InkOnAccent,
    secondaryContainer = PenOrangeSoft,
    onSecondaryContainer = PenOrangeDark,
    tertiary = DeskWoodBase,
    onTertiary = InkOnAccent,
    tertiaryContainer = PaperBeigeDeep,
    onTertiaryContainer = DeskWoodDeep,
    background = DeskWoodBase,
    onBackground = InkPrimary,
    surface = PaperCream,
    onSurface = InkPrimary,
    surfaceVariant = PaperBeige,
    onSurfaceVariant = InkSecondary,
    outline = PaperBorder,
    outlineVariant = PaperRuleLine
)

val PenFightShapes = Shapes(
    small = RoundedCornerShape(PenFightTokens.Radius.sm),
    medium = RoundedCornerShape(PenFightTokens.Radius.md),
    large = RoundedCornerShape(PenFightTokens.Radius.lg)
)

object PenFightThemeDefaults {
    val extendedColors: PenFightExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPenFightColors.current
}

@Composable
fun PenFightTheme(
    content: @Composable () -> Unit
) {
    val extendedColors = PenFightExtendedColors()
    CompositionLocalProvider(LocalPenFightColors provides extendedColors) {
        MaterialTheme(
            colorScheme = PenFightColorScheme,
            typography = PenFightTypography,
            shapes = PenFightShapes,
            content = content
        )
    }
}
