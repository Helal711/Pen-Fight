package com.example.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.shop.DeskTheme
import com.example.shop.PenAppearance
import com.example.shop.PenConstructionType
import com.example.shop.PenRarity
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import kotlin.math.roundToInt

/**
 * Unified realistic stationery renderer for every catalog pen across ShopScreen,
 * PenDetailsScreen, PurchaseConfirmationDialog, and ArenaPlayfieldCanvas.
 *
 * When a transparent studio PNG/WebP render is supplied via [productBitmap], it draws that
 * product image aligned to the exact pen length/angle without altering collision geometry.
 * Otherwise, it renders a realistic physical stationery construction matching
 * [PenAppearance.construction] (natural plastic, clear acrylic, silicone grip, brushed metal,
 * woven carbon fiber, polished resin, and realistic clips/tips/nibs — zero cartoon glow).
 */
/**
 * Exact center-pivot bitmap layout bounds for spinning and static pens.
 * Rounds width and height to even pixels so [dstOffset] places the bitmap's exact geometric center
 * at (0, 0) under rotation with zero sub-pixel pivot drift and preserved original aspect ratio.
 */
data class CenteredBitmapBounds(
    val dstOffset: IntOffset,
    val dstSize: IntSize
)

object PenRenderGeometry {
    fun computeCenteredBitmapBounds(
        lengthPx: Float,
        bitmapWidthPx: Int,
        bitmapHeightPx: Int,
        horizontalFillRatio: Float = StationeryAssetLoader.NORMALIZED_PEN_HORIZONTAL_FILL
    ): CenteredBitmapBounds {
        val safeW = bitmapWidthPx.coerceAtLeast(1).toFloat()
        val safeH = bitmapHeightPx.coerceAtLeast(1).toFloat()
        val aspect = safeH / safeW
        val rawW = (lengthPx / horizontalFillRatio.coerceAtLeast(0.1f)).roundToInt().coerceAtLeast(2)
        val evenW = if (rawW % 2 == 0) rawW else rawW + 1
        val rawH = (evenW * aspect).roundToInt().coerceAtLeast(2)
        val evenH = if (rawH % 2 == 0) rawH else rawH + 1
        return CenteredBitmapBounds(
            dstOffset = IntOffset(-evenW / 2, -evenH / 2),
            dstSize = IntSize(evenW, evenH)
        )
    }
}

fun DrawScope.drawCatalogPen(
    centerX: Float,
    centerY: Float,
    lengthPx: Float,
    thicknessPx: Float,
    angleDeg: Float,
    appearance: PenAppearance,
    shadowColor: Color,
    alpha: Float = 1f,
    shadowOffsetPx: Float = thicknessPx * 0.30f,
    productBitmap: ImageBitmap? = null
) {
    if (productBitmap != null) {
        val halfLen = lengthPx * 0.5f
        val halfThick = thicknessPx * 0.5f

        // 1. Overhead-lit tabletop cast shadow translated in screen space so the light direction stays
        // steady on the desk while the pen rotates freely around its own exact center above it.
        withTransform({
            translate(left = centerX + shadowOffsetPx * 0.22f, top = centerY + shadowOffsetPx)
            rotate(degrees = angleDeg, pivot = Offset.Zero)
        }) {
            drawRoundRect(
                color = shadowColor.copy(alpha = 0.24f * alpha),
                topLeft = Offset(-halfLen * 0.94f, -halfThick * 0.58f),
                size = Size(lengthPx * 0.88f, thicknessPx * 0.72f),
                cornerRadius = CornerRadius(halfThick, halfThick)
            )
        }

        // 2. Rotate the actual pen bitmap around its exact geometric center (centerX, centerY)
        // preserving original proportions and aspect ratio without stretching or distortion.
        val bounds = PenRenderGeometry.computeCenteredBitmapBounds(
            lengthPx = lengthPx,
            bitmapWidthPx = productBitmap.width,
            bitmapHeightPx = productBitmap.height
        )
        withTransform({
            translate(left = centerX, top = centerY)
            rotate(degrees = angleDeg, pivot = Offset.Zero)
        }) {
            drawImage(
                image = productBitmap,
                dstOffset = bounds.dstOffset,
                dstSize = bounds.dstSize,
                alpha = alpha,
                filterQuality = FilterQuality.High
            )
        }
        return
    }

    val bodyColor = Color(appearance.bodyColorHex)
    val darkColor = Color(appearance.darkColorHex)
    val highlightColor = Color(appearance.highlightColorHex)
    val trimColor = Color(appearance.trimColorHex)
    val inkColor = Color(appearance.inkColorHex)
    val gripColor = Color(appearance.gripColorHex)
    val construction = appearance.construction

    val isTransparent = construction == PenConstructionType.TRANSPARENT_HEX_BALLPOINT ||
        construction == PenConstructionType.TRANSPARENT_DEMONSTRATOR_GEL
    val isSlim = construction == PenConstructionType.SLIM_RED_BALLPOINT ||
        construction == PenConstructionType.TRANSPARENT_HEX_BALLPOINT ||
        construction == PenConstructionType.STAINLESS_STEEL_TAPERED
    val effectiveThickness = if (isSlim) thicknessPx * 0.84f else thicknessPx * 0.96f

    val halfLen = lengthPx * 0.5f
    val halfThick = effectiveThickness * 0.5f
    val coneLen = when (construction) {
        PenConstructionType.VINTAGE_RESIN_FOUNTAIN,
        PenConstructionType.PREMIUM_GOLD_FOUNTAIN -> lengthPx * 0.21f
        PenConstructionType.SMOOTH_GEL,
        PenConstructionType.FINE_TIP_ROLLERBALL -> lengthPx * 0.22f
        else -> lengthPx * 0.185f
    }
    val bodyEnd = halfLen - coneLen
    val barrelLen = bodyEnd + halfLen
    val collarW = (effectiveThickness * 0.19f).coerceAtLeast(2f)
    val fineStroke = (effectiveThickness * 0.055f).coerceAtLeast(1f)

    // 1. Natural soft contact shadow directly beneath the pen in screen space (steady overhead light)
    withTransform({
        translate(left = centerX + shadowOffsetPx * 0.22f, top = centerY + shadowOffsetPx)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
    }) {
        drawRoundRect(
            color = shadowColor.copy(alpha = (if (isTransparent) 0.18f else 0.28f) * alpha),
            topLeft = Offset(-halfLen * 0.94f, -halfThick * 0.78f),
            size = Size(lengthPx * 0.90f, effectiveThickness * 0.88f),
            cornerRadius = CornerRadius(halfThick, halfThick)
        )
    }

    withTransform({
        translate(left = centerX, top = centerY)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
    }) {

        // 2. Tail end plug / knock-top click button / rounded finial
        drawTailHardware(
            construction = construction,
            halfLen = halfLen,
            halfThick = halfThick,
            effectiveThickness = effectiveThickness,
            bodyColor = bodyColor,
            darkColor = darkColor,
            trimColor = trimColor,
            alpha = alpha
        )

        // 3. Main barrel body (natural material finish per stationery archetype)
        if (isTransparent) {
            drawTransparentDemonstratorBarrel(
                construction = construction,
                halfLen = halfLen,
                bodyEnd = bodyEnd,
                halfThick = halfThick,
                effectiveThickness = effectiveThickness,
                barrelLen = barrelLen,
                bodyColor = bodyColor,
                darkColor = darkColor,
                highlightColor = highlightColor,
                trimColor = trimColor,
                inkColor = inkColor,
                fineStroke = fineStroke,
                alpha = alpha
            )
        } else {
            val barrelBrush = when {
                construction == PenConstructionType.STAINLESS_STEEL_TAPERED ||
                    construction == PenConstructionType.HEAVY_KNURLED_METAL ||
                    construction == PenConstructionType.PREMIUM_GOLD_FOUNTAIN -> {
                    // Anisotropic cylindrical brushed-metal gradient
                    Brush.verticalGradient(
                        0.00f to darkColor.copy(alpha = 0.88f * alpha),
                        0.22f to highlightColor.copy(alpha = 0.96f * alpha),
                        0.38f to bodyColor.copy(alpha = alpha),
                        0.58f to highlightColor.copy(alpha = 0.72f * alpha),
                        0.82f to darkColor.copy(alpha = 0.95f * alpha),
                        1.00f to darkColor.copy(alpha = alpha),
                        startY = -halfThick,
                        endY = halfThick
                    )
                }

                construction == PenConstructionType.EXECUTIVE_LACQUER_ROLLERBALL ||
                    construction == PenConstructionType.VINTAGE_RESIN_FOUNTAIN ||
                    construction == PenConstructionType.LUXURY_BLACK_GOLD -> {
                    // Deep piano-lacquer / polished resin cylindrical reflection
                    Brush.verticalGradient(
                        0.00f to darkColor.copy(alpha = alpha),
                        0.18f to bodyColor.copy(alpha = alpha),
                        0.30f to highlightColor.copy(alpha = 0.85f * alpha),
                        0.44f to bodyColor.copy(alpha = alpha),
                        0.84f to darkColor.copy(alpha = alpha),
                        1.00f to Color.Black.copy(alpha = 0.88f * alpha),
                        startY = -halfThick,
                        endY = halfThick
                    )
                }

                else -> {
                    // Natural matte/satin ABS or polypropylene stationery plastic
                    Brush.verticalGradient(
                        0.00f to darkColor.copy(alpha = 0.85f * alpha),
                        0.24f to highlightColor.copy(alpha = 0.75f * alpha),
                        0.48f to bodyColor.copy(alpha = alpha),
                        0.88f to darkColor.copy(alpha = 0.96f * alpha),
                        1.00f to darkColor.copy(alpha = alpha),
                        startY = -halfThick,
                        endY = halfThick
                    )
                }
            }

            val barrelCorner = CornerRadius(halfThick * 0.42f, halfThick * 0.42f)
            drawRoundRect(
                brush = barrelBrush,
                topLeft = Offset(-halfLen, -halfThick),
                size = Size(barrelLen, effectiveThickness),
                cornerRadius = barrelCorner
            )
            // Subtle crisp material edge outline for photographic clarity on bright or dark desks
            drawRoundRect(
                color = darkColor.copy(alpha = 0.45f * alpha),
                topLeft = Offset(-halfLen, -halfThick),
                size = Size(barrelLen, effectiveThickness),
                cornerRadius = barrelCorner,
                style = Stroke(width = fineStroke * 0.85f)
            )
        }

        // 4. Construction-specific surface engineering (grips, knurling, twill weave, ink windows, rings)
        drawConstructionDetails(
            construction = construction,
            halfLen = halfLen,
            bodyEnd = bodyEnd,
            barrelLen = barrelLen,
            halfThick = halfThick,
            effectiveThickness = effectiveThickness,
            bodyColor = bodyColor,
            darkColor = darkColor,
            highlightColor = highlightColor,
            trimColor = trimColor,
            gripColor = gripColor,
            inkColor = inkColor,
            collarW = collarW,
            fineStroke = fineStroke,
            alpha = alpha
        )

        // 5. Realistic slim overhead light reflection line along barrel top third
        val specularAlpha = when {
            isTransparent -> 0.55f
            appearance.isMetallic -> 0.46f
            else -> 0.28f
        }
        drawLine(
            color = Color.White.copy(alpha = specularAlpha * alpha),
            start = Offset(-halfLen + barrelLen * 0.08f, -halfThick * 0.46f),
            end = Offset(bodyEnd - barrelLen * 0.07f, -halfThick * 0.46f),
            strokeWidth = (effectiveThickness * 0.10f).coerceAtLeast(1.1f),
            cap = StrokeCap.Round
        )

        // 6. Realistic pocket clip attached to rear barrel/cap
        drawRealisticPocketClip(
            construction = construction,
            halfLen = halfLen,
            barrelLen = barrelLen,
            halfThick = halfThick,
            effectiveThickness = effectiveThickness,
            bodyColor = bodyColor,
            darkColor = darkColor,
            trimColor = trimColor,
            alpha = alpha
        )

        // 7. Front collar / grip section ring
        val collarColor = when (construction) {
            PenConstructionType.TRANSPARENT_HEX_BALLPOINT -> Color(0xFFCFA049)
            PenConstructionType.SLIM_RED_BALLPOINT -> Color(0xFFF1F5F9)
            else -> trimColor
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.85f * alpha),
                    collarColor.copy(alpha = alpha),
                    darkColor.copy(alpha = 0.65f * alpha)
                ),
                startY = -halfThick,
                endY = halfThick
            ),
            topLeft = Offset(bodyEnd - collarW * 0.85f, -halfThick),
            size = Size(collarW, effectiveThickness)
        )

        // 8. Front writing cone, needle tip, or classic fountain nib
        drawTipOrNib(
            construction = construction,
            bodyEnd = bodyEnd,
            halfLen = halfLen,
            coneLen = coneLen,
            halfThick = halfThick,
            effectiveThickness = effectiveThickness,
            darkColor = darkColor,
            trimColor = trimColor,
            inkColor = inkColor,
            fineStroke = fineStroke,
            alpha = alpha
        )
    }
}

private fun DrawScope.drawTailHardware(
    construction: PenConstructionType,
    halfLen: Float,
    halfThick: Float,
    effectiveThickness: Float,
    bodyColor: Color,
    darkColor: Color,
    trimColor: Color,
    alpha: Float
) {
    when (construction) {
        PenConstructionType.RETRACTABLE_CLICK,
        PenConstructionType.SOFT_GRIP_BALLPOINT,
        PenConstructionType.SMOOTH_GEL,
        PenConstructionType.TRANSPARENT_DEMONSTRATOR_GEL,
        PenConstructionType.HEAVY_KNURLED_METAL,
        PenConstructionType.STAINLESS_STEEL_TAPERED,
        PenConstructionType.CARBON_FIBER -> {
            // Spring-loaded cylindrical knock clicker protruding slightly from the tail
            val btnW = effectiveThickness * 0.56f
            val btnH = effectiveThickness * 0.54f
            val btnColor = if (construction == PenConstructionType.SMOOTH_GEL ||
                construction == PenConstructionType.SOFT_GRIP_BALLPOINT
            ) bodyColor else trimColor
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.78f * alpha),
                        btnColor.copy(alpha = alpha),
                        darkColor.copy(alpha = 0.85f * alpha)
                    ),
                    startY = -btnH * 0.5f,
                    endY = btnH * 0.5f
                ),
                topLeft = Offset(-halfLen - btnW * 0.72f, -btnH * 0.5f),
                size = Size(btnW, btnH),
                cornerRadius = CornerRadius(btnH * 0.28f, btnH * 0.28f)
            )
            // Tiny clicker flange ring
            drawRect(
                color = darkColor.copy(alpha = 0.65f * alpha),
                topLeft = Offset(-halfLen - effectiveThickness * 0.14f, -halfThick * 0.72f),
                size = Size(effectiveThickness * 0.14f, effectiveThickness * 0.72f)
            )
        }

        PenConstructionType.TRANSPARENT_HEX_BALLPOINT -> {
            // Iconic color-coded plastic end plug inserted into rear hex barrel
            val plugW = effectiveThickness * 0.44f
            drawRoundRect(
                color = darkColor.copy(alpha = alpha),
                topLeft = Offset(-halfLen - plugW * 0.45f, -halfThick * 0.82f),
                size = Size(plugW, effectiveThickness * 0.82f),
                cornerRadius = CornerRadius(halfThick * 0.35f, halfThick * 0.35f)
            )
        }

        PenConstructionType.VINTAGE_RESIN_FOUNTAIN,
        PenConstructionType.PREMIUM_GOLD_FOUNTAIN,
        PenConstructionType.LUXURY_BLACK_GOLD,
        PenConstructionType.EXECUTIVE_LACQUER_ROLLERBALL -> {
            // Rounded luxury barrel end finial with subtle metallic cap ring
            val finialW = effectiveThickness * 0.42f
            drawRoundRect(
                color = darkColor.copy(alpha = alpha),
                topLeft = Offset(-halfLen - finialW * 0.35f, -halfThick * 0.86f),
                size = Size(finialW, effectiveThickness * 0.86f),
                cornerRadius = CornerRadius(halfThick * 0.55f, halfThick * 0.55f)
            )
            drawRect(
                color = trimColor.copy(alpha = alpha),
                topLeft = Offset(-halfLen, -halfThick * 0.94f),
                size = Size(effectiveThickness * 0.15f, effectiveThickness * 0.94f)
            )
        }

        else -> {
            // Flush plastic end plug
            val plugW = effectiveThickness * 0.30f
            drawRoundRect(
                color = darkColor.copy(alpha = 0.92f * alpha),
                topLeft = Offset(-halfLen - plugW * 0.35f, -halfThick * 0.76f),
                size = Size(plugW, effectiveThickness * 0.76f),
                cornerRadius = CornerRadius(halfThick * 0.3f, halfThick * 0.3f)
            )
        }
    }
}

private fun DrawScope.drawTransparentDemonstratorBarrel(
    construction: PenConstructionType,
    halfLen: Float,
    bodyEnd: Float,
    halfThick: Float,
    effectiveThickness: Float,
    barrelLen: Float,
    bodyColor: Color,
    darkColor: Color,
    highlightColor: Color,
    trimColor: Color,
    inkColor: Color,
    fineStroke: Float,
    alpha: Float
) {
    val corner = CornerRadius(halfThick * 0.36f, halfThick * 0.36f)

    // Semi-transparent polycarbonate / polystyrene outer shell
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.00f to bodyColor.copy(alpha = 0.52f * alpha),
            0.22f to highlightColor.copy(alpha = 0.74f * alpha),
            0.50f to bodyColor.copy(alpha = 0.34f * alpha),
            0.84f to darkColor.copy(alpha = 0.24f * alpha),
            1.00f to bodyColor.copy(alpha = 0.48f * alpha),
            startY = -halfThick,
            endY = halfThick
        ),
        topLeft = Offset(-halfLen, -halfThick),
        size = Size(barrelLen, effectiveThickness),
        cornerRadius = corner
    )

    // Internal plastic refill tube
    val tubeH = effectiveThickness * (if (construction == PenConstructionType.TRANSPARENT_DEMONSTRATOR_GEL) 0.40f else 0.30f)
    val tubeStart = -halfLen + barrelLen * 0.08f
    val tubeLen = barrelLen * 0.86f
    drawRoundRect(
        color = Color(0xFFF1F5F9).copy(alpha = 0.78f * alpha),
        topLeft = Offset(tubeStart, -tubeH * 0.5f),
        size = Size(tubeLen, tubeH),
        cornerRadius = CornerRadius(tubeH * 0.5f, tubeH * 0.5f)
    )

    // Visible liquid/paste ink column filling ~72% of the refill cartridge
    val inkStart = tubeStart + tubeLen * 0.24f
    val inkLen = tubeLen * 0.72f
    drawRoundRect(
        color = inkColor.copy(alpha = 0.88f * alpha),
        topLeft = Offset(inkStart, -tubeH * 0.38f),
        size = Size(inkLen, tubeH * 0.76f),
        cornerRadius = CornerRadius(tubeH * 0.38f, tubeH * 0.38f)
    )
    // Clear silicone grease stopper behind the ink column
    drawRect(
        color = Color(0xFFE2E8F0).copy(alpha = 0.9f * alpha),
        topLeft = Offset(inkStart - tubeH * 0.65f, -tubeH * 0.38f),
        size = Size(tubeH * 0.65f, tubeH * 0.76f)
    )

    if (construction == PenConstructionType.TRANSPARENT_HEX_BALLPOINT) {
        // Subtle hexagonal acrylic facet lines
        drawLine(
            color = Color.White.copy(alpha = 0.42f * alpha),
            start = Offset(-halfLen + barrelLen * 0.04f, -halfThick * 0.55f),
            end = Offset(bodyEnd - barrelLen * 0.04f, -halfThick * 0.55f),
            strokeWidth = fineStroke * 0.75f
        )
        drawLine(
            color = darkColor.copy(alpha = 0.25f * alpha),
            start = Offset(-halfLen + barrelLen * 0.04f, halfThick * 0.52f),
            end = Offset(bodyEnd - barrelLen * 0.04f, halfThick * 0.52f),
            strokeWidth = fineStroke * 0.75f
        )
    } else {
        // Visible stainless coil spring inside the front nose of the demonstrator gel pen
        val springStart = bodyEnd - barrelLen * 0.20f
        val springEnd = bodyEnd - barrelLen * 0.04f
        val coils = 6
        val step = (springEnd - springStart) / coils
        for (i in 0 until coils) {
            val sx = springStart + i * step
            drawLine(
                color = trimColor.copy(alpha = 0.92f * alpha),
                start = Offset(sx, -halfThick * 0.45f),
                end = Offset(sx + step * 0.72f, halfThick * 0.45f),
                strokeWidth = fineStroke * 0.9f,
                cap = StrokeCap.Round
            )
        }
        // Translucent frosted silicone grip band
        val gripStart = bodyEnd - barrelLen * 0.34f
        val gripLen = barrelLen * 0.28f
        drawRoundRect(
            color = Color(0xFFE2E8F0).copy(alpha = 0.42f * alpha),
            topLeft = Offset(gripStart, -halfThick * 1.04f),
            size = Size(gripLen, effectiveThickness * 1.08f),
            cornerRadius = CornerRadius(halfThick * 0.24f, halfThick * 0.24f)
        )
    }

    // Crisp acrylic rim border
    drawRoundRect(
        color = darkColor.copy(alpha = 0.42f * alpha),
        topLeft = Offset(-halfLen, -halfThick),
        size = Size(barrelLen, effectiveThickness),
        cornerRadius = corner,
        style = Stroke(width = fineStroke)
    )
}

private fun DrawScope.drawConstructionDetails(
    construction: PenConstructionType,
    halfLen: Float,
    bodyEnd: Float,
    barrelLen: Float,
    halfThick: Float,
    effectiveThickness: Float,
    bodyColor: Color,
    darkColor: Color,
    highlightColor: Color,
    trimColor: Color,
    gripColor: Color,
    inkColor: Color,
    collarW: Float,
    fineStroke: Float,
    alpha: Float
) {
    when (construction) {
        PenConstructionType.BLUE_PLASTIC_BALLPOINT -> {
            // Molded barrel seam & subtle recessed grip flutes near tip
            val capJointX = -halfLen + barrelLen * 0.26f
            drawLine(
                color = darkColor.copy(alpha = 0.55f * alpha),
                start = Offset(capJointX, -halfThick),
                end = Offset(capJointX, halfThick),
                strokeWidth = fineStroke
            )
            val fluteStart = bodyEnd - barrelLen * 0.22f
            for (i in 0..3) {
                val fx = fluteStart + i * (barrelLen * 0.042f)
                drawLine(
                    color = darkColor.copy(alpha = 0.42f * alpha),
                    start = Offset(fx, -halfThick * 0.78f),
                    end = Offset(fx, halfThick * 0.78f),
                    strokeWidth = fineStroke * 0.85f
                )
            }
        }

        PenConstructionType.SLIM_RED_BALLPOINT -> {
            // Crisp white stationery band near grip & subtle embossed ridge
            val collarStart = bodyEnd - barrelLen * 0.22f
            drawRect(
                color = trimColor.copy(alpha = 0.94f * alpha),
                topLeft = Offset(collarStart, -halfThick),
                size = Size(barrelLen * 0.055f, effectiveThickness)
            )
            drawLine(
                color = darkColor.copy(alpha = 0.45f * alpha),
                start = Offset(-halfLen + barrelLen * 0.14f, 0f),
                end = Offset(collarStart - barrelLen * 0.06f, 0f),
                strokeWidth = fineStroke * 0.7f
            )
        }

        PenConstructionType.RETRACTABLE_CLICK -> {
            // Matte charcoal elastomer grip sleeve + metallic mid-barrel divider ring
            val midRingX = -halfLen + barrelLen * 0.50f
            drawRect(
                color = trimColor.copy(alpha = 0.92f * alpha),
                topLeft = Offset(midRingX, -halfThick),
                size = Size(collarW * 0.85f, effectiveThickness)
            )
            val gripStart = bodyEnd - barrelLen * 0.33f
            val gripW = barrelLen * 0.29f
            drawRoundRect(
                color = gripColor.copy(alpha = 0.94f * alpha),
                topLeft = Offset(gripStart, -halfThick * 1.03f),
                size = Size(gripW, effectiveThickness * 1.06f),
                cornerRadius = CornerRadius(halfThick * 0.18f, halfThick * 0.18f)
            )
            // Subtle horizontal finger grooves on the grip
            for (g in -1..1) {
                val gy = g * halfThick * 0.42f
                drawLine(
                    color = Color.White.copy(alpha = 0.16f * alpha),
                    start = Offset(gripStart + gripW * 0.12f, gy),
                    end = Offset(gripStart + gripW * 0.88f, gy),
                    strokeWidth = fineStroke * 0.8f,
                    cap = StrokeCap.Round
                )
            }
        }

        PenConstructionType.SOFT_GRIP_BALLPOINT -> {
            // Contoured dimpled black silicone grip sleeve
            val gripStart = bodyEnd - barrelLen * 0.36f
            val gripW = barrelLen * 0.31f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF333B48).copy(alpha = alpha),
                        gripColor.copy(alpha = alpha),
                        Color(0xFF11151C).copy(alpha = alpha)
                    ),
                    startY = -halfThick * 1.06f,
                    endY = halfThick * 1.06f
                ),
                topLeft = Offset(gripStart, -halfThick * 1.06f),
                size = Size(gripW, effectiveThickness * 1.12f),
                cornerRadius = CornerRadius(halfThick * 0.25f, halfThick * 0.25f)
            )
            val cols = 5
            val stepX = gripW / (cols + 1)
            for (c in 1..cols) {
                val cx = gripStart + c * stepX
                for (r in -1..1) {
                    val cy = r * halfThick * 0.46f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.18f * alpha),
                        radius = (effectiveThickness * 0.065f).coerceAtLeast(1f),
                        center = Offset(cx, cy)
                    )
                }
            }
        }

        PenConstructionType.SMOOTH_GEL -> {
            // Smoked translucent gel window + soft contoured teal elastomer sleeve
            val windowStart = -halfLen + barrelLen * 0.18f
            val windowW = barrelLen * 0.36f
            drawRoundRect(
                color = inkColor.copy(alpha = 0.38f * alpha),
                topLeft = Offset(windowStart, -halfThick * 0.32f),
                size = Size(windowW, effectiveThickness * 0.64f),
                cornerRadius = CornerRadius(halfThick * 0.25f, halfThick * 0.25f)
            )
            val gripStart = bodyEnd - barrelLen * 0.34f
            val gripW = barrelLen * 0.30f
            drawRoundRect(
                color = gripColor.copy(alpha = 0.90f * alpha),
                topLeft = Offset(gripStart, -halfThick * 1.04f),
                size = Size(gripW, effectiveThickness * 1.08f),
                cornerRadius = CornerRadius(halfThick * 0.22f, halfThick * 0.22f)
            )
            for (i in 1..4) {
                val rx = gripStart + i * (gripW / 5f)
                drawLine(
                    color = highlightColor.copy(alpha = 0.36f * alpha),
                    start = Offset(rx, -halfThick * 0.72f),
                    end = Offset(rx, halfThick * 0.72f),
                    strokeWidth = fineStroke * 0.85f
                )
            }
        }

        PenConstructionType.FINE_TIP_ROLLERBALL -> {
            // Liquid-ink level viewing slots along barrel + brushed metal cap seam
            val seamX = -halfLen + barrelLen * 0.34f
            drawRect(
                color = trimColor.copy(alpha = 0.92f * alpha),
                topLeft = Offset(seamX, -halfThick),
                size = Size(collarW * 0.75f, effectiveThickness)
            )
            val slotStart = seamX + barrelLen * 0.10f
            val slotW = barrelLen * 0.24f
            val slotH = effectiveThickness * 0.30f
            drawRoundRect(
                color = Color(0xFFE2E8F0).copy(alpha = 0.75f * alpha),
                topLeft = Offset(slotStart, -slotH * 0.5f),
                size = Size(slotW, slotH),
                cornerRadius = CornerRadius(slotH * 0.5f, slotH * 0.5f)
            )
            drawRoundRect(
                color = inkColor.copy(alpha = 0.90f * alpha),
                topLeft = Offset(slotStart + slotW * 0.25f, -slotH * 0.38f),
                size = Size(slotW * 0.72f, slotH * 0.76f),
                cornerRadius = CornerRadius(slotH * 0.38f, slotH * 0.38f)
            )
        }

        PenConstructionType.HEAVY_KNURLED_METAL -> {
            // Machined diamond cross-hatched knurling across the grip zone
            val gripStart = bodyEnd - barrelLen * 0.36f
            val gripW = barrelLen * 0.32f
            drawRect(
                color = gripColor.copy(alpha = 0.88f * alpha),
                topLeft = Offset(gripStart, -halfThick),
                size = Size(gripW, effectiveThickness)
            )
            val hatchCount = 7
            val step = gripW / hatchCount
            for (i in 0 until hatchCount) {
                val x0 = gripStart + i * step
                val x1 = x0 + step
                drawLine(
                    color = highlightColor.copy(alpha = 0.36f * alpha),
                    start = Offset(x0, -halfThick * 0.85f),
                    end = Offset(x1, halfThick * 0.85f),
                    strokeWidth = fineStroke * 0.7f
                )
                drawLine(
                    color = darkColor.copy(alpha = 0.65f * alpha),
                    start = Offset(x0, halfThick * 0.85f),
                    end = Offset(x1, -halfThick * 0.85f),
                    strokeWidth = fineStroke * 0.7f
                )
            }
            // Precision machined parting ring
            drawRect(
                color = darkColor.copy(alpha = 0.72f * alpha),
                topLeft = Offset(gripStart - collarW * 0.45f, -halfThick),
                size = Size(collarW * 0.45f, effectiveThickness)
            )
        }

        PenConstructionType.STAINLESS_STEEL_TAPERED -> {
            // Classic brushed-steel mid-barrel join line & micro brushing streaks
            val joinX = -halfLen + barrelLen * 0.54f
            drawLine(
                color = darkColor.copy(alpha = 0.75f * alpha),
                start = Offset(joinX, -halfThick),
                end = Offset(joinX, halfThick),
                strokeWidth = fineStroke * 1.1f
            )
            drawLine(
                color = Color.White.copy(alpha = 0.55f * alpha),
                start = Offset(joinX + fineStroke, -halfThick * 0.9f),
                end = Offset(joinX + fineStroke, halfThick * 0.9f),
                strokeWidth = fineStroke * 0.7f
            )
        }

        PenConstructionType.EXECUTIVE_LACQUER_ROLLERBALL -> {
            // Broad satin-chrome center band with twin hairline bevels
            val bandX = -halfLen + barrelLen * 0.44f
            val bandW = collarW * 1.9f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f * alpha),
                        trimColor.copy(alpha = alpha),
                        darkColor.copy(alpha = 0.6f * alpha)
                    ),
                    startY = -halfThick,
                    endY = halfThick
                ),
                topLeft = Offset(bandX, -halfThick),
                size = Size(bandW, effectiveThickness)
            )
            // Satin-black grip section
            val gripStart = bodyEnd - barrelLen * 0.22f
            drawRect(
                color = Color(0xFF14181F).copy(alpha = 0.94f * alpha),
                topLeft = Offset(gripStart, -halfThick * 0.92f),
                size = Size(barrelLen * 0.20f, effectiveThickness * 0.92f)
            )
        }

        PenConstructionType.VINTAGE_RESIN_FOUNTAIN -> {
            // Twin antique brass cap rings + black ebonite grip section
            val ringX = -halfLen + barrelLen * 0.36f
            drawRect(
                color = trimColor.copy(alpha = alpha),
                topLeft = Offset(ringX, -halfThick),
                size = Size(collarW * 1.25f, effectiveThickness)
            )
            drawRect(
                color = trimColor.copy(alpha = 0.90f * alpha),
                topLeft = Offset(ringX + collarW * 1.75f, -halfThick),
                size = Size(collarW * 0.48f, effectiveThickness)
            )
            val sectionStart = bodyEnd - barrelLen * 0.22f
            drawRect(
                color = Color(0xFF1C1817).copy(alpha = 0.96f * alpha),
                topLeft = Offset(sectionStart, -halfThick * 0.90f),
                size = Size(barrelLen * 0.21f, effectiveThickness * 0.90f)
            )
        }

        PenConstructionType.CARBON_FIBER -> {
            // Subtle realistic 3K diagonal carbon-fiber twill cells across barrel
            val weaveStart = -halfLen + barrelLen * 0.14f
            val weaveEnd = bodyEnd - barrelLen * 0.18f
            val cellW = (effectiveThickness * 0.34f).coerceAtLeast(3f)
            var x = weaveStart
            var col = 0
            while (x < weaveEnd - cellW) {
                val offsetRow = if (col % 2 == 0) -halfThick * 0.48f else -halfThick * 0.06f
                drawRect(
                    color = highlightColor.copy(alpha = 0.26f * alpha),
                    topLeft = Offset(x, offsetRow),
                    size = Size(cellW * 0.72f, effectiveThickness * 0.28f)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.34f * alpha),
                    topLeft = Offset(x + cellW * 0.35f, offsetRow + halfThick * 0.38f),
                    size = Size(cellW * 0.65f, effectiveThickness * 0.24f)
                )
                x += cellW
                col++
            }
            // Bead-blasted titanium center collar
            drawRect(
                color = trimColor.copy(alpha = 0.92f * alpha),
                topLeft = Offset(weaveEnd, -halfThick),
                size = Size(collarW * 1.2f, effectiveThickness)
            )
        }

        PenConstructionType.PREMIUM_GOLD_FOUNTAIN -> {
            // Subtle fluted vertical pinstripe engraving + brushed gold cap ring + obsidian grip
            val ringX = -halfLen + barrelLen * 0.36f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFF5CC).copy(alpha = alpha),
                        trimColor.copy(alpha = alpha),
                        darkColor.copy(alpha = alpha)
                    ),
                    startY = -halfThick,
                    endY = halfThick
                ),
                topLeft = Offset(ringX, -halfThick),
                size = Size(collarW * 1.55f, effectiveThickness)
            )
            // Fine guilloche lines along barrel
            for (g in -1..1) {
                val gy = g * halfThick * 0.36f
                drawLine(
                    color = darkColor.copy(alpha = 0.28f * alpha),
                    start = Offset(-halfLen + barrelLen * 0.08f, gy),
                    end = Offset(ringX - collarW * 0.5f, gy),
                    strokeWidth = fineStroke * 0.65f
                )
            }
            // Classic dark resin grip section framing the gold nib
            val sectionStart = bodyEnd - barrelLen * 0.20f
            drawRect(
                color = Color(0xFF1F1B18).copy(alpha = 0.96f * alpha),
                topLeft = Offset(sectionStart, -halfThick * 0.88f),
                size = Size(barrelLen * 0.19f, effectiveThickness * 0.88f)
            )
        }

        PenConstructionType.LUXURY_BLACK_GOLD -> {
            // Refined brushed-gold twin center bands & gold accent ring near grip
            val bandX = -halfLen + barrelLen * 0.42f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFF3C4).copy(alpha = alpha),
                        trimColor.copy(alpha = alpha),
                        Color(0xFF7A5618).copy(alpha = alpha)
                    ),
                    startY = -halfThick,
                    endY = halfThick
                ),
                topLeft = Offset(bandX, -halfThick),
                size = Size(collarW * 1.45f, effectiveThickness)
            )
            drawRect(
                color = trimColor.copy(alpha = 0.88f * alpha),
                topLeft = Offset(bandX + collarW * 2.0f, -halfThick),
                size = Size(collarW * 0.42f, effectiveThickness)
            )
            drawRect(
                color = trimColor.copy(alpha = 0.82f * alpha),
                topLeft = Offset(bodyEnd - barrelLen * 0.22f, -halfThick * 0.96f),
                size = Size(collarW * 0.45f, effectiveThickness * 0.96f)
            )
        }

        PenConstructionType.TRANSPARENT_HEX_BALLPOINT,
        PenConstructionType.TRANSPARENT_DEMONSTRATOR_GEL -> Unit
    }
}

private fun DrawScope.drawRealisticPocketClip(
    construction: PenConstructionType,
    halfLen: Float,
    barrelLen: Float,
    halfThick: Float,
    effectiveThickness: Float,
    bodyColor: Color,
    darkColor: Color,
    trimColor: Color,
    alpha: Float
) {
    val clipStartX = -halfLen + barrelLen * 0.04f
    val clipLen = barrelLen * 0.30f
    val clipH = (effectiveThickness * 0.20f).coerceAtLeast(2f)
    val clipY = -halfThick - clipH * 0.82f

    val clipBaseColor = when (construction) {
        PenConstructionType.BLUE_PLASTIC_BALLPOINT,
        PenConstructionType.SLIM_RED_BALLPOINT -> bodyColor
        PenConstructionType.TRANSPARENT_HEX_BALLPOINT -> darkColor
        PenConstructionType.TRANSPARENT_DEMONSTRATOR_GEL -> Color(0xFFCBD5E1)
        else -> trimColor
    }

    // Clip mounting stem connecting clip to rear barrel
    drawRect(
        color = darkColor.copy(alpha = 0.82f * alpha),
        topLeft = Offset(clipStartX, -halfThick - clipH * 0.2f),
        size = Size(effectiveThickness * 0.22f, clipH * 0.75f)
    )

    // Tapered metallic or molded plastic pocket clip arm
    val clipPath = Path().apply {
        moveTo(clipStartX, clipY)
        lineTo(clipStartX + clipLen, clipY + clipH * 0.22f)
        lineTo(clipStartX + clipLen * 0.94f, clipY + clipH)
        lineTo(clipStartX, clipY + clipH * 0.90f)
        close()
    }
    drawPath(
        path = clipPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.65f * alpha),
                clipBaseColor.copy(alpha = 0.96f * alpha),
                darkColor.copy(alpha = 0.72f * alpha)
            ),
            startY = clipY,
            endY = clipY + clipH
        )
    )
    // Classic rounded clip ball tip for executive/fountain models
    if (construction == PenConstructionType.VINTAGE_RESIN_FOUNTAIN ||
        construction == PenConstructionType.PREMIUM_GOLD_FOUNTAIN ||
        construction == PenConstructionType.LUXURY_BLACK_GOLD ||
        construction == PenConstructionType.EXECUTIVE_LACQUER_ROLLERBALL
    ) {
        drawCircle(
            color = trimColor.copy(alpha = alpha),
            radius = clipH * 0.56f,
            center = Offset(clipStartX + clipLen, clipY + clipH * 0.65f)
        )
    }
}

private fun DrawScope.drawTipOrNib(
    construction: PenConstructionType,
    bodyEnd: Float,
    halfLen: Float,
    coneLen: Float,
    halfThick: Float,
    effectiveThickness: Float,
    darkColor: Color,
    trimColor: Color,
    inkColor: Color,
    fineStroke: Float,
    alpha: Float
) {
    when (construction) {
        PenConstructionType.VINTAGE_RESIN_FOUNTAIN,
        PenConstructionType.PREMIUM_GOLD_FOUNTAIN -> {
            // Authentic tapered fountain pen nib with shoulders, breather hole & slit
            val nibPath = Path().apply {
                moveTo(bodyEnd, -halfThick * 0.62f)
                lineTo(bodyEnd + coneLen * 0.42f, -halfThick * 0.84f)
                lineTo(halfLen, 0f)
                lineTo(bodyEnd + coneLen * 0.42f, halfThick * 0.84f)
                lineTo(bodyEnd, halfThick * 0.62f)
                close()
            }
            val isGoldNib = construction == PenConstructionType.PREMIUM_GOLD_FOUNTAIN
            drawPath(
                path = nibPath,
                brush = Brush.verticalGradient(
                    colors = if (isGoldNib) {
                        listOf(
                            Color(0xFFFFF4C2).copy(alpha = alpha),
                            Color(0xFFD9A944).copy(alpha = alpha),
                            Color(0xFF8C6214).copy(alpha = alpha)
                        )
                    } else {
                        listOf(
                            Color(0xFFF8FAFC).copy(alpha = alpha),
                            Color(0xFFCBD5E1).copy(alpha = alpha),
                            Color(0xFF64748B).copy(alpha = alpha)
                        )
                    },
                    startY = -halfThick,
                    endY = halfThick
                )
            )
            // Two-tone brass border on vintage fountain nib
            if (!isGoldNib) {
                drawPath(
                    path = nibPath,
                    color = trimColor.copy(alpha = 0.82f * alpha),
                    style = Stroke(width = fineStroke * 0.9f)
                )
            }
            // Breather hole & precision capillary ink slit
            val holeX = bodyEnd + coneLen * 0.40f
            drawLine(
                color = Color(0xFF1F242D).copy(alpha = 0.82f * alpha),
                start = Offset(holeX, 0f),
                end = Offset(halfLen - fineStroke, 0f),
                strokeWidth = fineStroke * 0.85f
            )
            drawCircle(
                color = Color(0xFF1F242D).copy(alpha = 0.85f * alpha),
                radius = (effectiveThickness * 0.095f).coerceAtLeast(1.4f),
                center = Offset(holeX, 0f)
            )
        }

        PenConstructionType.SMOOTH_GEL,
        PenConstructionType.FINE_TIP_ROLLERBALL,
        PenConstructionType.TRANSPARENT_DEMONSTRATOR_GEL -> {
            // Stepped nose cone + precision 0.5mm fine stainless needle tip
            val coneEnd = bodyEnd + coneLen * 0.72f
            val conePath = Path().apply {
                moveTo(bodyEnd, -halfThick * 0.90f)
                lineTo(coneEnd, -halfThick * 0.24f)
                lineTo(coneEnd, halfThick * 0.24f)
                lineTo(bodyEnd, halfThick * 0.90f)
                close()
            }
            drawPath(
                path = conePath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFF8FAFC).copy(alpha = alpha),
                        Color(0xFFCBD5E1).copy(alpha = alpha),
                        Color(0xFF64748B).copy(alpha = alpha)
                    ),
                    startY = -halfThick,
                    endY = halfThick
                )
            )
            // Fine metallic needle pipe extending from cone
            val needleH = (effectiveThickness * 0.17f).coerceAtLeast(2f)
            drawRect(
                color = Color(0xFFCBD5E1).copy(alpha = alpha),
                topLeft = Offset(coneEnd, -needleH * 0.5f),
                size = Size(halfLen - coneEnd - needleH * 0.35f, needleH)
            )
            // Micro tungsten-carbide rollerball tip
            drawCircle(
                color = inkColor.copy(alpha = alpha),
                radius = (effectiveThickness * 0.08f).coerceAtLeast(1.3f),
                center = Offset(halfLen - fineStroke * 0.5f, 0f)
            )
        }

        else -> {
            // Classic tapered conical ballpoint/rollerball nose cone (brass or brushed steel)
            val isBrassCone = construction == PenConstructionType.TRANSPARENT_HEX_BALLPOINT ||
                construction == PenConstructionType.LUXURY_BLACK_GOLD
            val coneEnd = bodyEnd + coneLen * 0.86f
            val conePath = Path().apply {
                moveTo(bodyEnd, -halfThick * 0.90f)
                lineTo(coneEnd, -halfThick * 0.18f)
                lineTo(coneEnd, halfThick * 0.18f)
                lineTo(bodyEnd, halfThick * 0.90f)
                close()
            }
            drawPath(
                path = conePath,
                brush = Brush.verticalGradient(
                    colors = if (isBrassCone) {
                        listOf(
                            Color(0xFFFFF1C2).copy(alpha = alpha),
                            Color(0xFFD4A246).copy(alpha = alpha),
                            Color(0xFF7D5817).copy(alpha = alpha)
                        )
                    } else {
                        listOf(
                            Color(0xFFF8FAFC).copy(alpha = alpha),
                            Color(0xFFCBD5E1).copy(alpha = alpha),
                            Color(0xFF64748B).copy(alpha = alpha)
                        )
                    },
                    startY = -halfThick,
                    endY = halfThick
                )
            )
            // Protruding ballpoint refill metal socket & ball
            val tipSocketH = (effectiveThickness * 0.24f).coerceAtLeast(2.2f)
            drawRect(
                color = Color(0xFF94A3B8).copy(alpha = alpha),
                topLeft = Offset(coneEnd, -tipSocketH * 0.5f),
                size = Size((halfLen - coneEnd).coerceAtLeast(1f), tipSocketH)
            )
            drawCircle(
                color = darkColor.copy(alpha = alpha),
                radius = (effectiveThickness * 0.095f).coerceAtLeast(1.5f),
                center = Offset(halfLen, 0f)
            )
        }
    }
}

/**
 * Standalone preview for any catalog pen in Shop cards, Confirmation dialog, and Details screen.
 * Uses the exact same LRU-cached transparent product render loader & stationery fallback renderer
 * as ArenaPlayfieldCanvas so preview and gameplay match 1:1.
 */
@Composable
fun PenPreviewCanvas(
    appearance: PenAppearance,
    modifier: Modifier = Modifier,
    angleDegrees: Float = -10f,
    animateFloat: Boolean = false,
    reduceMotion: Boolean = false,
    renderTier: PenAssetRenderTier = PenAssetRenderTier.SHOP_CARD
) {
    val colors = PenFightThemeDefaults.extendedColors
    val penCd = stringResource(id = R.string.cd_pen_preview)
    val productBitmap = rememberPenProductBitmap(
        appearance = appearance,
        tier = renderTier
    )

    val floatOffsetDp = if (animateFloat && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "pen_showcase_float")
        val value by transition.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pen_showcase_float_y"
        )
        value
    } else {
        0f
    }

    Canvas(
        modifier = modifier.semantics { contentDescription = penCd }
    ) {
        val lengthPx = minOf(size.width * 0.86f, size.height * 3.1f)
        val thicknessPx = (lengthPx * 0.135f).coerceIn(9.dp.toPx(), 24.dp.toPx())
        val floatPx = floatOffsetDp.dp.toPx()

        drawCatalogPen(
            centerX = size.width * 0.5f,
            centerY = size.height * 0.5f + floatPx,
            lengthPx = lengthPx,
            thicknessPx = thicknessPx,
            angleDeg = angleDegrees,
            appearance = appearance,
            shadowColor = colors.deskWoodDeep,
            productBitmap = productBitmap
        )
    }
}

/**
 * Photographic visual preview thumbnail of a DeskTheme for the Shop THEMES tab and Confirmation dialog.
 * Frames each redesigned 9:16 room photograph with a slight top-bias so BOTH the surrounding
 * classroom/room landmarks (chalkboard, windows, bookshelves, lab counter, etc.) AND the central
 * gameplay table are clearly recognizable in every card.
 */
@Composable
fun DeskThemePreviewCanvas(
    theme: DeskTheme,
    modifier: Modifier = Modifier
) {
    val themeCd = stringResource(id = R.string.cd_theme_preview)
    val palette = theme.palette
    val deskResId = rememberDeskThemeDrawableResId(theme = theme)
    val previewShape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .clip(previewShape)
            .semantics { contentDescription = themeCd }
    ) {
        Image(
            painter = painterResource(id = deskResId),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = androidx.compose.ui.BiasAlignment(0f, -0.52f),
            modifier = Modifier.fillMaxSize()
        )

        // Subtle calibrated ambient vignette matching PortraitGameLayout
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(palette.surfaceOverlayTopHex),
                            Color(palette.surfaceOverlayMidHex),
                            Color(palette.surfaceOverlayBottomHex)
                        )
                    )
                )
        )

        // Crisp card frame & subtle central tabletop outline matching the Arena playfield
        Canvas(modifier = Modifier.fillMaxSize()) {
            val corner = 12.dp.toPx()
            val borderColor = Color(palette.borderAccentHex)
            val tableLeft = size.width * 0.16f
            val tableTop = size.height * 0.28f
            val tableWidth = size.width * 0.68f
            val tableHeight = size.height * 0.64f

            drawRoundRect(
                color = Color.White.copy(alpha = 0.42f),
                topLeft = Offset(tableLeft, tableTop),
                size = Size(tableWidth, tableHeight),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.1.dp.toPx())
            )
            drawLine(
                color = Color.White.copy(alpha = 0.36f),
                start = Offset(tableLeft + 5.dp.toPx(), tableTop + tableHeight * 0.5f),
                end = Offset(tableLeft + tableWidth - 5.dp.toPx(), tableTop + tableHeight * 0.5f),
                strokeWidth = 0.9.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
            )
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = 1.8.dp.toPx())
            )
        }
    }
}

@Composable
fun rarityAccentColor(rarity: PenRarity): Color {
    val colors = PenFightThemeDefaults.extendedColors
    return when (rarity) {
        PenRarity.COMMON -> colors.rarityCommon
        PenRarity.RARE -> colors.rarityRare
        PenRarity.EPIC -> colors.rarityEpic
        PenRarity.LEGENDARY -> colors.rarityLegendary
    }
}

@Composable
fun raritySoftColor(rarity: PenRarity): Color {
    val colors = PenFightThemeDefaults.extendedColors
    return when (rarity) {
        PenRarity.COMMON -> colors.rarityCommonSoft
        PenRarity.RARE -> colors.rarityRareSoft
        PenRarity.EPIC -> colors.rarityEpicSoft
        PenRarity.LEGENDARY -> colors.rarityLegendarySoft
    }
}

/**
 * Distinct rarity badge communicating rarity via icon + label + color (never color alone).
 */
@Composable
fun RarityBadge(
    rarity: PenRarity,
    copy: PenFightCopy,
    modifier: Modifier = Modifier
) {
    val accent = rarityAccentColor(rarity)
    val bg = raritySoftColor(rarity)
    val label = copy.rarityLabel(rarity)
    val rarityCdPrefix = stringResource(id = R.string.cd_rarity_badge)
    val rarityIcon = when (rarity) {
        PenRarity.COMMON -> Icons.Rounded.Circle
        PenRarity.RARE -> Icons.Rounded.Verified
        PenRarity.EPIC -> Icons.Rounded.Bolt
        PenRarity.LEGENDARY -> Icons.Rounded.AutoAwesome
    }

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "$rarityCdPrefix: $label"
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = rarityIcon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(if (rarity == PenRarity.COMMON) 8.dp else 12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

/**
 * Subtle studio sheen overlay for premium pen/theme cards:
 * - EPIC: understated purple border pulse.
 * - LEGENDARY: gentle brushed-gold specular light sweep (no fantasy glow).
 * Strictly disabled when [reduceMotion] is true.
 */
@Composable
fun RarityCardAmbientOverlay(
    rarity: PenRarity,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    if (reduceMotion) return
    if (rarity != PenRarity.EPIC && rarity != PenRarity.LEGENDARY) return

    val colors = PenFightThemeDefaults.extendedColors

    if (rarity == PenRarity.EPIC) {
        val transition = rememberInfiniteTransition(label = "epic_rarity_pulse")
        val pulseAlpha by transition.animateFloat(
            initialValue = 0.05f,
            targetValue = 0.16f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "epic_pulse_alpha"
        )
        Canvas(modifier = modifier.fillMaxSize()) {
            drawRoundRect(
                color = colors.rarityEpic.copy(alpha = pulseAlpha),
                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                style = Stroke(width = 2.dp.toPx())
            )
        }
    } else if (rarity == PenRarity.LEGENDARY) {
        val transition = rememberInfiniteTransition(label = "legendary_rarity_shine")
        val sweep by transition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "legendary_shine_sweep"
        )
        Canvas(modifier = modifier.fillMaxSize()) {
            val bandWidth = size.width * 0.28f
            val startX = sweep * size.width
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        colors.coinGoldLight.copy(alpha = 0.20f),
                        Color.White.copy(alpha = 0.26f),
                        colors.coinGold.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    start = Offset(startX - bandWidth, 0f),
                    end = Offset(startX + bandWidth, size.height)
                )
            )
        }
    }
}
