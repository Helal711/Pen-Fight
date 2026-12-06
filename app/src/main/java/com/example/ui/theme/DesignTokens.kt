package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Global design system tokens (spacing, radii, reference canvas dimensions, and elevation).
 * Mirrors CSS custom properties in a strongly typed Kotlin structure.
 */
object PenFightTokens {
    // Portrait reference canvas (1080 x 1920)
    const val REFERENCE_CANVAS_WIDTH = 1080f
    const val REFERENCE_CANVAS_HEIGHT = 1920f
    const val REFERENCE_ASPECT_RATIO = REFERENCE_CANVAS_WIDTH / REFERENCE_CANVAS_HEIGHT

    object Spacing {
        val xxs: Dp = 4.dp
        val xs: Dp = 8.dp
        val sm: Dp = 12.dp
        val md: Dp = 16.dp
        val lg: Dp = 24.dp
        val xl: Dp = 32.dp
    }

    object Radius {
        val sm: Dp = 12.dp
        val md: Dp = 18.dp
        val lg: Dp = 24.dp
        val pill: Dp = 999.dp
    }

    object Elevation {
        val badge: Dp = 2.dp
        val button: Dp = 5.dp
        val card: Dp = 8.dp
        val stage: Dp = 12.dp
    }

    object Size {
        val minTouchTarget: Dp = 48.dp
        val primaryButtonHeight: Dp = 56.dp
        val secondaryButtonHeight: Dp = 52.dp
        val maxPortraitStageWidth: Dp = 520.dp
    }
}

/**
 * Semantic theme tokens beyond standard Material 3 ColorScheme slots
 * for desk wood accents, notebook ruling lines, and tactile button bevels.
 */
@Immutable
data class PenFightExtendedColors(
    val deskWoodDeep: Color = DeskWoodDeep,
    val deskWoodShadow: Color = DeskWoodShadow,
    val deskWoodBase: Color = DeskWoodBase,
    val deskWoodWarm: Color = DeskWoodWarm,
    val deskWoodHighlight: Color = DeskWoodHighlight,
    val paperCream: Color = PaperCream,
    val paperBeige: Color = PaperBeige,
    val paperBeigeDeep: Color = PaperBeigeDeep,
    val paperBorder: Color = PaperBorder,
    val paperRuleLine: Color = PaperRuleLine,
    val paperMarginRed: Color = PaperMarginRed,
    val paperHudBackdrop: Color = PaperHudBackdrop,
    val penBlue: Color = PenBlue,
    val penBlueDark: Color = PenBlueDark,
    val penBlueSoft: Color = PenBlueSoft,
    val penOrange: Color = PenOrange,
    val penOrangeDark: Color = PenOrangeDark,
    val penOrangeSoft: Color = PenOrangeSoft,
    val inkPrimary: Color = InkPrimary,
    val inkSecondary: Color = InkSecondary,
    val inkMuted: Color = InkMuted,
    val woodOverlayTint: Color = WoodOverlayTint,
    val arenaBoundaryStroke: Color = ArenaBoundaryStroke,
    val arenaGridStroke: Color = ArenaGridStroke,
    val softDropShadow: Color = SoftDropShadow,
    val coinGoldLight: Color = CoinGoldLight,
    val coinGold: Color = CoinGold,
    val coinGoldDark: Color = CoinGoldDark,
    val coinGoldText: Color = CoinGoldText,
    val validationError: Color = ValidationError,
    val validationErrorSoft: Color = ValidationErrorSoft,
    val difficultyEasy: Color = DifficultyEasyGreen,
    val difficultyMedium: Color = DifficultyMediumOrange,
    val difficultyHard: Color = DifficultyHardRed,
    val rarityCommon: Color = RarityCommonGray,
    val rarityCommonSoft: Color = RarityCommonSoft,
    val rarityRare: Color = RarityRareBlue,
    val rarityRareSoft: Color = RarityRareSoft,
    val rarityEpic: Color = RarityEpicPurple,
    val rarityEpicSoft: Color = RarityEpicSoft,
    val rarityLegendary: Color = RarityLegendaryGold,
    val rarityLegendarySoft: Color = RarityLegendarySoft,
    val shopOwnedGreen: Color = ShopOwnedGreen,
    val shopOwnedGreenSoft: Color = ShopOwnedGreenSoft
)

val LocalPenFightColors = staticCompositionLocalOf { PenFightExtendedColors() }
