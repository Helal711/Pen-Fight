package com.example.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.audio.HapticCue
import com.example.audio.LocalHapticPlayer
import com.example.audio.LocalSoundPlayer
import com.example.audio.SoundEffect
import com.example.shop.PenCatalog
import com.example.ui.layout.LocalDeskTheme
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens

/**
 * Top bar displaying Player Avatar + Name on the left and Gold Coin Wallet on the right.
 */
@Composable
fun TopPlayerHudBar(
    playerName: String,
    playerSubtitle: String,
    coinBalance: Int,
    modifier: Modifier = Modifier,
    onEditPlayerName: (() -> Unit)? = null
) {
    val colors = PenFightThemeDefaults.extendedColors
    val soundPlayer = LocalSoundPlayer.current
    val hapticPlayer = LocalHapticPlayer.current
    val editCd = stringResource(id = R.string.cd_edit_player_name)
    val pillShape = RoundedCornerShape(PenFightTokens.Radius.pill)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Player Avatar + Editable Name pill (accessible >= 48dp touch target)
        Surface(
            shape = pillShape,
            color = colors.paperHudBackdrop,
            border = BorderStroke(1.5.dp, colors.paperBorder),
            shadowElevation = PenFightTokens.Elevation.button,
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(min = PenFightTokens.Size.minTouchTarget)
                .clip(pillShape)
                .then(
                    if (onEditPlayerName != null) {
                        Modifier
                            .clickable(role = Role.Button) {
                                soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                                hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                                onEditPlayerName()
                            }
                            .semantics { contentDescription = "$editCd: $playerName" }
                            .testTag("edit_player_name_button")
                    } else {
                        Modifier.testTag("player_profile_badge")
                    }
                )
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 6.dp,
                    end = 12.dp,
                    top = 5.dp,
                    bottom = 5.dp
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(colors.penBlue, colors.penBlueDark)
                            )
                        )
                        .border(2.dp, colors.paperCream, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = stringResource(id = R.string.cd_player_avatar),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = playerName,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("home_player_name_text")
                    )
                    Text(
                        text = playerSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onEditPlayerName != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(colors.penBlueSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = colors.penBlueDark,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(PenFightTokens.Spacing.sm))

        // Gold Coin Wallet pill (top-right)
        CoinWalletPill(
            coinBalance = coinBalance,
            testTag = "coin_wallet_badge"
        )
    }
}

/**
 * Reusable Gold Coin Wallet display pill backed by application state.
 */
@Composable
fun CoinWalletPill(
    coinBalance: Int,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val colors = PenFightThemeDefaults.extendedColors
    val coinCd = stringResource(id = R.string.cd_gold_coin)

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
        color = colors.paperHudBackdrop,
        border = BorderStroke(1.5.dp, colors.coinGoldDark.copy(alpha = 0.65f)),
        shadowElevation = PenFightTokens.Elevation.button,
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .semantics(mergeDescendants = true) {
                contentDescription = "$coinCd: $coinBalance"
            }
    ) {
        Row(
            modifier = Modifier.padding(
                start = 8.dp,
                end = 14.dp,
                top = 6.dp,
                bottom = 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GoldCoinIcon(size = 28.dp)
            Text(
                text = coinBalance.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = colors.coinGoldText,
                maxLines = 1
            )
        }
    }
}

/**
 * Custom Canvas-drawn metallic gold coin icon with inner bevel and embossed gleam.
 */
@Composable
fun GoldCoinIcon(
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors

    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        // Outer metallic rim
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(colors.coinGoldLight, colors.coinGold, colors.coinGoldDark),
                start = Offset(0f, 0f),
                end = Offset(this.size.width, this.size.height)
            ),
            radius = radius,
            center = center
        )

        // Inner recessed ring
        drawCircle(
            color = colors.coinGoldDark.copy(alpha = 0.45f),
            radius = radius * 0.76f,
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Subtle top-left specular shine
        drawCircle(
            color = Color.White.copy(alpha = 0.42f),
            radius = radius * 0.28f,
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.26f)
        )

        // Small four-point star emblem in coin center
        val starR = radius * 0.36f
        val innerR = starR * 0.42f
        val starPath = Path().apply {
            moveTo(center.x, center.y - starR)
            lineTo(center.x + innerR, center.y - innerR)
            lineTo(center.x + starR, center.y)
            lineTo(center.x + innerR, center.y + innerR)
            lineTo(center.x, center.y + starR)
            lineTo(center.x - innerR, center.y + innerR)
            lineTo(center.x - starR, center.y)
            lineTo(center.x - innerR, center.y - innerR)
            close()
        }
        drawPath(path = starPath, color = colors.coinGoldLight)
    }
}

/**
 * Hero school classroom desk showcase displaying the active classroom theme's central
 * wooden tabletop with two photorealistic pens facing off on top of the desk.
 */
@Composable
fun HeroDeskPensShowcase(
    caption: String,
    modifier: Modifier = Modifier,
    equippedPenId: String = PenCatalog.CLASSIC_BALL_PEN_ID
) {
    val colors = PenFightThemeDefaults.extendedColors
    val heroCd = stringResource(id = R.string.cd_hero_desk_pens)
    val reduceMotion = LocalReduceMotion.current
    val activeDeskTheme = LocalDeskTheme.current
    val activeDeskResId = rememberDeskThemeDrawableResId(theme = activeDeskTheme)

    val penCatalog = remember { PenCatalog() }
    val playerPenAppearance = remember(equippedPenId) {
        penCatalog.resolveOrDefault(equippedPenId).appearance
    }
    val rivalPenAppearance = remember(equippedPenId) {
        val rivalId = if (equippedPenId == PenCatalog.RED_BALLPOINT_PEN_ID) {
            PenCatalog.BLUE_PLASTIC_BALL_PEN_ID
        } else {
            PenCatalog.RED_BALLPOINT_PEN_ID
        }
        penCatalog.resolveOrDefault(rivalId).appearance
    }
    val playerPenBitmap = rememberPenProductBitmap(
        appearance = playerPenAppearance,
        tier = PenAssetRenderTier.SHOP_CARD
    )
    val rivalPenBitmap = rememberPenProductBitmap(
        appearance = rivalPenAppearance,
        tier = PenAssetRenderTier.SHOP_CARD
    )

    val leftFloatY: Float
    val rightFloatY: Float
    val tiltDelta: Float
    val sparkAlpha: Float

    if (reduceMotion) {
        leftFloatY = 0f
        rightFloatY = 0f
        tiltDelta = 0f
        sparkAlpha = 0.65f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "hero_pens_idle")
        val animLeft by infiniteTransition.animateFloat(
            initialValue = -3.0f,
            targetValue = 3.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "left_pen_float"
        )
        val animRight by infiniteTransition.animateFloat(
            initialValue = 3.0f,
            targetValue = -3.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "right_pen_float"
        )
        val animTilt by infiniteTransition.animateFloat(
            initialValue = -1.4f,
            targetValue = 1.4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pen_tilt_sway"
        )
        val animSpark by infiniteTransition.animateFloat(
            initialValue = 0.42f,
            targetValue = 0.88f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "clash_spark_alpha"
        )
        leftFloatY = animLeft
        rightFloatY = animRight
        tiltDelta = animTilt
        sparkAlpha = animSpark
    }

    val shape = RoundedCornerShape(PenFightTokens.Radius.lg)

    Surface(
        shape = shape,
        color = Color(activeDeskTheme.palette.outerWoodDeepHex),
        border = BorderStroke(2.dp, Color(activeDeskTheme.palette.borderAccentHex)),
        shadowElevation = PenFightTokens.Elevation.card,
        modifier = modifier
            .fillMaxWidth()
            .testTag("hero_desk_showcase")
            .semantics { contentDescription = heroCd }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
        ) {
            // Active classroom & central table photograph inside the hero frame
            Image(
                painter = painterResource(id = activeDeskResId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, -0.35f),
                modifier = Modifier.matchParentSize()
            )

            // Subtle warm classroom lighting vignette for crisp pen & caption contrast
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(activeDeskTheme.palette.surfaceOverlayTopHex),
                                Color(activeDeskTheme.palette.surfaceOverlayMidHex),
                                Color(activeDeskTheme.palette.surfaceOverlayBottomHex)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val centerX = w / 2f
                        val centerY = h / 2f

                        // Central classroom table rim highlight matching the playable Arena feel
                        drawRoundRect(
                            color = colors.arenaBoundaryStroke.copy(alpha = 0.45f),
                            topLeft = Offset(6.dp.toPx(), 6.dp.toPx()),
                            size = Size(w - 12.dp.toPx(), h - 12.dp.toPx()),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                            style = Stroke(width = 1.6.dp.toPx())
                        )

                        // Chalk center divider line
                        drawLine(
                            color = colors.arenaBoundaryStroke.copy(alpha = 0.48f),
                            start = Offset(centerX, 14.dp.toPx()),
                            end = Offset(centerX, h - 14.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                        )

                        // Center clash circle
                        drawCircle(
                            color = colors.arenaBoundaryStroke.copy(alpha = 0.34f),
                            radius = 26.dp.toPx(),
                            center = Offset(centerX, centerY),
                            style = Stroke(width = 1.4.dp.toPx())
                        )

                        // Subtle daylight spark highlight at center
                        val sparkRadius = 14.dp.toPx()
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    colors.paperCream.copy(alpha = sparkAlpha * 0.48f),
                                    Color.Transparent
                                ),
                                center = Offset(centerX, centerY),
                                radius = sparkRadius * 2f
                            ),
                            radius = sparkRadius * 2f,
                            center = Offset(centerX, centerY)
                        )

                        val penLength = (w * 0.44f).coerceIn(112.dp.toPx(), 164.dp.toPx())
                        val penThickness = (penLength * 0.145f).coerceIn(15.dp.toPx(), 24.dp.toPx())

                        // Player's equipped photorealistic pen (left side pointing toward center-right)
                        drawCatalogPen(
                            centerX = w * 0.27f,
                            centerY = centerY + leftFloatY.dp.toPx(),
                            lengthPx = penLength,
                            thicknessPx = penThickness,
                            angleDeg = -13f + tiltDelta,
                            appearance = playerPenAppearance,
                            shadowColor = colors.deskWoodDeep,
                            shadowOffsetPx = 6.dp.toPx(),
                            productBitmap = playerPenBitmap
                        )

                        // Rival photorealistic pen (right side pointing toward center-left)
                        drawCatalogPen(
                            centerX = w * 0.73f,
                            centerY = centerY + rightFloatY.dp.toPx(),
                            lengthPx = penLength,
                            thicknessPx = penThickness,
                            angleDeg = 167f - tiltDelta,
                            appearance = rivalPenAppearance,
                            shadowColor = colors.deskWoodDeep,
                            shadowOffsetPx = 6.dp.toPx(),
                            productBitmap = rivalPenBitmap
                        )
                    }
                }

                // Crisp cream caption strip at bottom of classroom desk showcase
                Surface(
                    shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                    color = colors.paperHudBackdrop,
                    border = BorderStroke(1.dp, colors.paperBorder)
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawStylizedPen(
    pivot: Offset,
    length: Float,
    thickness: Float,
    angleDegrees: Float,
    bodyColor: Color,
    darkColor: Color,
    highlightColor: Color,
    metalColor: Color,
    shadowColor: Color
) {
    withTransform({
        translate(left = pivot.x, top = pivot.y)
        rotate(degrees = angleDegrees, pivot = Offset.Zero)
    }) {
        val halfLen = length / 2f
        val halfThick = thickness / 2f
        val coneLen = length * 0.2f
        val bodyEnd = halfLen - coneLen
        val capLen = length * 0.22f

        // Soft cast desk shadow
        drawRoundRect(
            color = shadowColor.copy(alpha = 0.36f),
            topLeft = Offset(-halfLen + 4f, -halfThick + 8.dp.toPx()),
            size = Size(length - coneLen * 0.5f, thickness),
            cornerRadius = CornerRadius(halfThick, halfThick)
        )

        // Pen clicker tail
        drawRoundRect(
            color = darkColor,
            topLeft = Offset(-halfLen - 6.dp.toPx(), -halfThick * 0.52f),
            size = Size(10.dp.toPx(), thickness * 0.52f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Main glossy pen barrel
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(highlightColor, bodyColor, darkColor),
                startY = -halfThick,
                endY = halfThick
            ),
            topLeft = Offset(-halfLen, -halfThick),
            size = Size(bodyEnd + halfLen, thickness),
            cornerRadius = CornerRadius(halfThick * 0.55f, halfThick * 0.55f)
        )

        // Darker cap accent near back
        drawRoundRect(
            color = darkColor.copy(alpha = 0.65f),
            topLeft = Offset(-halfLen, -halfThick),
            size = Size(capLen, thickness),
            cornerRadius = CornerRadius(halfThick * 0.55f, halfThick * 0.55f)
        )

        // Glossy top specular highlight stripe
        drawRoundRect(
            color = Color.White.copy(alpha = 0.42f),
            topLeft = Offset(-halfLen + capLen * 0.4f, -halfThick * 0.62f),
            size = Size((bodyEnd + halfLen) * 0.68f, thickness * 0.22f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Pocket clip
        drawRoundRect(
            color = metalColor.copy(alpha = 0.9f),
            topLeft = Offset(-halfLen + 8.dp.toPx(), -halfThick - 3.dp.toPx()),
            size = Size(length * 0.26f, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )

        // Metallic collar ring
        drawRect(
            color = metalColor,
            topLeft = Offset(bodyEnd - 4.dp.toPx(), -halfThick),
            size = Size(5.dp.toPx(), thickness)
        )

        // Tapered pen cone tip
        val conePath = Path().apply {
            moveTo(bodyEnd, -halfThick * 0.92f)
            lineTo(halfLen, 0f)
            lineTo(bodyEnd, halfThick * 0.92f)
            close()
        }
        drawPath(
            path = conePath,
            brush = Brush.verticalGradient(
                colors = listOf(metalColor, Color(0xFFD5DCE4)),
                startY = -halfThick,
                endY = halfThick
            )
        )

        // Ballpoint nib
        drawCircle(
            color = darkColor,
            radius = 2.6.dp.toPx(),
            center = Offset(halfLen, 0f)
        )
    }
}

/**
 * Compact square-ish paper action tile for secondary Main Menu buttons
 * (Settings, How to Play, Leaderboard) with >= 48dp accessible touch target.
 */
@Composable
fun CompactMenuTileButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color? = null,
    testTag: String? = null
) {
    val colors = PenFightThemeDefaults.extendedColors
    val soundPlayer = LocalSoundPlayer.current
    val hapticPlayer = LocalHapticPlayer.current
    val reduceMotion = LocalReduceMotion.current
    val shape = RoundedCornerShape(PenFightTokens.Radius.md)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tile_press_scale"
    )
    val offsetYDp by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 2f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tile_press_offset"
    )

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = offsetYDp * density
            }
            .shadow(
                elevation = if (isPressed) 2.dp else PenFightTokens.Elevation.button,
                shape = shape,
                ambientColor = colors.softDropShadow,
                spotColor = colors.softDropShadow
            )
            .clip(shape)
            .background(colors.paperBorder)
            .padding(bottom = if (isPressed) 1.dp else 3.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(colors.paperCream, colors.paperBeige)
                )
            )
            .border(BorderStroke(1.2.dp, colors.paperBorder), shape)
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = colors.penBlue.copy(alpha = 0.2f)),
                onClick = {
                    soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                    hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                    onClick()
                }
            )
            .heightIn(min = 68.dp)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint ?: colors.penBlue,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
