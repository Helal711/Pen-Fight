package com.example.ui.layout

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.shop.DeskTheme
import com.example.shop.ThemeCatalog
import com.example.ui.components.rememberDeskThemeDrawableResId
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens

val LocalDeskTheme = staticCompositionLocalOf<DeskTheme> {
    ThemeCatalog().resolveOrDefault(ThemeCatalog.CLASSROOM_DESK_ID)
}

/**
 * Responsive portrait layout foundation honoring the 1080 x 1920 (9:16) reference aspect ratio.
 * Applies the currently equipped DeskTheme photographic surface & lighting across HomeScreen
 * and ArenaStageScreen without altering playable DeskBounds or physics dimensions.
 */
@Composable
fun PortraitGameLayout(
    modifier: Modifier = Modifier,
    applySafeDrawingInsets: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val deskTheme = LocalDeskTheme.current
    val deskTextureResId = rememberDeskThemeDrawableResId(theme = deskTheme)
    val palette = deskTheme.palette
    val outerDeep = Color(palette.outerWoodDeepHex)
    val outerMid = Color(palette.outerWoodMidHex)
    val overlayTop = Color(palette.surfaceOverlayTopHex)
    val overlayMid = Color(palette.surfaceOverlayMidHex)
    val overlayBottom = Color(palette.surfaceOverlayBottomHex)
    val borderAccent = Color(palette.borderAccentHex)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(outerDeep, outerMid, outerDeep)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val isWideViewport = maxWidth > maxHeight * 0.72f
        val targetWidth = if (isWideViewport) {
            minOf(maxHeight * PenFightTokens.REFERENCE_ASPECT_RATIO, PenFightTokens.Size.maxPortraitStageWidth)
        } else {
            maxWidth
        }

        val stageShape = if (isWideViewport) RoundedCornerShape(PenFightTokens.Radius.lg) else RoundedCornerShape(0.dp)

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(targetWidth)
                .widthIn(max = PenFightTokens.Size.maxPortraitStageWidth)
                .then(
                    if (isWideViewport) {
                        Modifier
                            .shadow(PenFightTokens.Elevation.stage, stageShape)
                            .clip(stageShape)
                            .border(2.dp, borderAccent, stageShape)
                    } else {
                        Modifier
                    }
                )
        ) {
            // Photographic desk surface texture matching the equipped theme
            Image(
                painter = painterResource(id = deskTextureResId),
                contentDescription = stringResource(id = R.string.cd_wood_desk_background),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Equipped desk theme color finish & ambient vignette for crisp UI contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                overlayTop,
                                overlayMid,
                                overlayBottom
                            )
                        )
                    )
            )

            // Safe-area content container (respects notches & gesture navigation bars)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (applySafeDrawingInsets) {
                            Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                        } else {
                            Modifier
                        }
                    ),
                content = content
            )
        }
    }
}

/**
 * Reusable 2D Canvas surface mapped to the 1080 x 1920 reference coordinate space.
 * Establishes the desk boundary, center divider, and optional coordinate grid for future gameplay phases.
 */
@Composable
fun DeskCanvasFoundation(
    showGridGuide: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors

    Canvas(modifier = modifier.fillMaxSize()) {
        val scaleX = size.width / PenFightTokens.REFERENCE_CANVAS_WIDTH
        val scaleY = size.height / PenFightTokens.REFERENCE_CANVAS_HEIGHT

        // Playable desk inset mapped from logical 1080 x 1920 coordinates
        val marginX = 64f * scaleX
        val marginTop = 210f * scaleY
        val marginBottom = 250f * scaleY
        val deskWidth = (size.width - marginX * 2f).coerceAtLeast(1f)
        val deskHeight = (size.height - marginTop - marginBottom).coerceAtLeast(1f)
        val cornerPx = 36f * minOf(scaleX, scaleY)

        // Subtle recessed desk frame shadow
        drawRoundRect(
            color = colors.deskWoodDeep.copy(alpha = 0.22f),
            topLeft = Offset(marginX, marginTop),
            size = Size(deskWidth, deskHeight),
            cornerRadius = CornerRadius(cornerPx, cornerPx)
        )

        // Playable school desk boundary border
        drawRoundRect(
            color = colors.arenaBoundaryStroke,
            topLeft = Offset(marginX, marginTop),
            size = Size(deskWidth, deskHeight),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = 3.dp.toPx())
        )

        // Classic classroom desk center chalk line
        val centerY = marginTop + deskHeight / 2f
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
        drawLine(
            color = colors.arenaBoundaryStroke.copy(alpha = 0.65f),
            start = Offset(marginX + 16.dp.toPx(), centerY),
            end = Offset(marginX + deskWidth - 16.dp.toPx(), centerY),
            strokeWidth = 2.dp.toPx(),
            pathEffect = dashEffect
        )

        // Center clash circle marker
        drawCircle(
            color = colors.arenaBoundaryStroke.copy(alpha = 0.5f),
            radius = 58f * minOf(scaleX, scaleY),
            center = Offset(size.width / 2f, centerY),
            style = Stroke(width = 2.dp.toPx())
        )

        // Optional 1080 x 1920 reference grid guide (6 columns x 10 rows inside desk bounds)
        if (showGridGuide) {
            val cols = 6
            val rows = 10
            val cellW = deskWidth / cols
            val cellH = deskHeight / rows

            for (c in 1 until cols) {
                val x = marginX + c * cellW
                drawLine(
                    color = colors.arenaGridStroke,
                    start = Offset(x, marginTop),
                    end = Offset(x, marginTop + deskHeight),
                    strokeWidth = 1.dp.toPx()
                )
            }
            for (r in 1 until rows) {
                val y = marginTop + r * cellH
                drawLine(
                    color = colors.arenaGridStroke,
                    start = Offset(marginX, y),
                    end = Offset(marginX + deskWidth, y),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}
