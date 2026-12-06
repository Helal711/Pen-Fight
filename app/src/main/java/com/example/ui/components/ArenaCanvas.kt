package com.example.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.AimState
import com.example.game.ArenaViewportMapper
import com.example.game.DeskBounds
import com.example.game.GameState
import com.example.game.ImpactFeedback
import com.example.game.MatchPhase
import com.example.game.PenState
import com.example.game.PlayerSlot
import com.example.shop.PenAppearance
import com.example.shop.PenCatalog
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.MotionPolicy
import com.example.ui.theme.PenFightThemeDefaults
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Interactive 2D Pen Fight playfield rendered with Jetpack Compose Canvas.
 *
 * Maps 1080 x 1920 logical desk coordinates uniformly to screen space and handles
 * slingshot drag gestures via pointerInput.
 */
@Composable
fun ArenaPlayfieldCanvas(
    gameState: GameState,
    showGridGuide: Boolean,
    onTouchStart: (Float, Float) -> Boolean,
    onTouchDrag: (Float, Float) -> Unit,
    onTouchRelease: () -> Unit,
    onTouchCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val arenaCd = stringResource(id = R.string.cd_arena_playfield)
    val reduceMotion = LocalReduceMotion.current

    var viewportMapper by remember {
        mutableStateOf(ArenaViewportMapper(DeskBounds.CANVAS_WIDTH, DeskBounds.CANVAS_HEIGHT))
    }

    val latestMapper by rememberUpdatedState(viewportMapper)
    val latestTouchStart by rememberUpdatedState(onTouchStart)
    val latestTouchDrag by rememberUpdatedState(onTouchDrag)
    val latestTouchRelease by rememberUpdatedState(onTouchRelease)
    val latestTouchCancel by rememberUpdatedState(onTouchCancel)

    val activeHaloPulse = if (reduceMotion) {
        0.65f
    } else {
        val pulseTransition = rememberInfiniteTransition(label = "active_pen_halo")
        val animatedPulse by pulseTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "active_pen_halo_alpha"
        )
        animatedPulse
    }

    // Pre-allocated path effects & catalog lookup avoid allocations inside onDraw
    val centerLineDash = remember { PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f) }
    val aimLineDash = remember { PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f) }
    val hazardDash = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f) }
    val penCatalog = remember { PenCatalog() }
    val player1Appearance = remember(gameState.match.player1PenId) {
        penCatalog.resolveOrDefault(gameState.match.player1PenId).appearance
    }
    val player2Appearance = remember(gameState.match.player1PenId, gameState.match.player2PenId) {
        val customP2Id = gameState.match.player2PenId
        if (customP2Id != null) {
            penCatalog.resolveOrDefault(customP2Id).appearance
        } else {
            val defaultOpponentId = if (gameState.match.player1PenId == PenCatalog.RED_BALLPOINT_PEN_ID) {
                PenCatalog.BLUE_PLASTIC_BALL_PEN_ID
            } else {
                PenCatalog.RED_BALLPOINT_PEN_ID
            }
            penCatalog.resolveOrDefault(defaultOpponentId).appearance
        }
    }
    val player1Bitmap = rememberPenProductBitmap(
        appearance = player1Appearance,
        tier = PenAssetRenderTier.ARENA_GAMEPLAY
    )
    val player2Bitmap = rememberPenProductBitmap(
        appearance = player2Appearance,
        tier = PenAssetRenderTier.ARENA_GAMEPLAY
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("arena_playfield_canvas")
            .semantics { contentDescription = arenaCd }
            .onSizeChanged { intSize ->
                if (intSize.width > 0 && intSize.height > 0) {
                    viewportMapper = ArenaViewportMapper(
                        canvasWidthPx = intSize.width.toFloat(),
                        canvasHeightPx = intSize.height.toFloat()
                    )
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val mapper = latestMapper
                    val startLogicalX = mapper.toLogicalX(down.position.x)
                    val startLogicalY = mapper.toLogicalY(down.position.y)

                    if (!latestTouchStart(startLogicalX, startLogicalY)) {
                        return@awaitEachGesture
                    }
                    down.consume()

                    var activePointerId = down.id
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == activePointerId }
                                ?: event.changes.firstOrNull()
                                ?: break

                            activePointerId = change.id
                            if (!change.pressed) {
                                change.consume()
                                latestTouchRelease()
                                break
                            }

                            val currentMapper = latestMapper
                            val lx = currentMapper.toLogicalX(change.position.x)
                            val ly = currentMapper.toLogicalY(change.position.y)
                            change.consume()
                            latestTouchDrag(lx, ly)
                        }
                    } catch (_: Exception) {
                        latestTouchCancel()
                    }
                }
            }
    ) {
        val mapper = ArenaViewportMapper(size.width, size.height)

        // Controlled deterministic damped collision/fall shake (zero under Reduce Motion)
        val shakeLogical = MotionPolicy.effectiveScreenShakeLogicalPx(
            intensityNormalized = gameState.screenShakeIntensity,
            reduceMotion = reduceMotion
        )
        val shakeMag = mapper.toScreenLength(shakeLogical)
        val shakePhase = (gameState.impact?.ageSeconds ?: 0f) * 95f + gameState.slowMotionTimer * 40f
        val shakeX = if (shakeMag > 0.2f) sin(shakePhase) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.2f) cos(shakePhase * 1.3f) * shakeMag * 0.7f else 0f

        withTransform({
            translate(left = shakeX, top = shakeY)
        }) {
            val deskLeft = mapper.toScreenX(DeskBounds.LEFT)
            val deskTop = mapper.toScreenY(DeskBounds.TOP)
            val deskW = mapper.toScreenLength(DeskBounds.WIDTH)
            val deskH = mapper.toScreenLength(DeskBounds.HEIGHT)
            val cornerR = mapper.toScreenLength(32f)
            val hazardInset = mapper.toScreenLength(DeskBounds.HAZARD_STRIP_WIDTH)

            // 1. Realistic central classroom table drop shadow & beveled edge strictly aligned to DeskBounds
            val tableShadowDepth = mapper.toScreenLength(14f)
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.28f),
                topLeft = Offset(deskLeft + tableShadowDepth * 0.35f, deskTop + tableShadowDepth),
                size = Size(deskW, deskH),
                cornerRadius = CornerRadius(cornerR, cornerR)
            )

            // Subtle tactile tabletop glaze keeping the photographic table grain crisp & natural
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.06f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.09f)
                    ),
                    startY = deskTop,
                    endY = deskTop + deskH
                ),
                topLeft = Offset(deskLeft, deskTop),
                size = Size(deskW, deskH),
                cornerRadius = CornerRadius(cornerR, cornerR)
            )

            // 2. Desk edge hazard / fall-off danger zone indicator band around perimeter
            drawRoundRect(
                color = colors.difficultyHard.copy(alpha = 0.13f),
                topLeft = Offset(deskLeft + hazardInset * 0.5f, deskTop + hazardInset * 0.5f),
                size = Size(deskW - hazardInset, deskH - hazardInset),
                cornerRadius = CornerRadius((cornerR - hazardInset * 0.35f).coerceAtLeast(8f)),
                style = Stroke(width = hazardInset)
            )

            // Inner safe-desk dashed boundary line
            drawRoundRect(
                color = colors.penOrange.copy(alpha = 0.42f),
                topLeft = Offset(deskLeft + hazardInset, deskTop + hazardInset),
                size = Size(deskW - hazardInset * 2f, deskH - hazardInset * 2f),
                cornerRadius = CornerRadius((cornerR - hazardInset * 0.5f).coerceAtLeast(8f)),
                style = Stroke(width = 1.4.dp.toPx(), pathEffect = hazardDash)
            )

            // Outer realistic wooden table rim bevel & crisp playable drop-off border
            drawRoundRect(
                color = colors.deskWoodDeep.copy(alpha = 0.58f),
                topLeft = Offset(deskLeft - 2.dp.toPx(), deskTop - 2.dp.toPx()),
                size = Size(deskW + 4.dp.toPx(), deskH + 4.dp.toPx()),
                cornerRadius = CornerRadius(cornerR + 2.dp.toPx(), cornerR + 2.dp.toPx()),
                style = Stroke(width = 3.5.dp.toPx())
            )
            drawRoundRect(
                color = colors.arenaBoundaryStroke.copy(alpha = 0.88f),
                topLeft = Offset(deskLeft, deskTop),
                size = Size(deskW, deskH),
                cornerRadius = CornerRadius(cornerR, cornerR),
                style = Stroke(width = 2.4.dp.toPx())
            )
            // Top bevel daylight highlight along the tabletop lip
            drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(deskLeft + 2.dp.toPx(), deskTop + 2.dp.toPx()),
                size = Size(deskW - 4.dp.toPx(), deskH - 4.dp.toPx()),
                cornerRadius = CornerRadius((cornerR - 2.dp.toPx()).coerceAtLeast(6f)),
                style = Stroke(width = 1.dp.toPx())
            )

            // 3. Center classroom chalk divider & clash circle
            val centerX = mapper.toScreenX(DeskBounds.CENTER_X)
            val centerY = mapper.toScreenY(DeskBounds.CENTER_Y)
            drawLine(
                color = colors.arenaBoundaryStroke.copy(alpha = 0.55f),
                start = Offset(deskLeft + hazardInset, centerY),
                end = Offset(deskLeft + deskW - hazardInset, centerY),
                strokeWidth = 1.8.dp.toPx(),
                pathEffect = centerLineDash
            )
            drawCircle(
                color = colors.arenaBoundaryStroke.copy(alpha = 0.42f),
                radius = mapper.toScreenLength(68f),
                center = Offset(centerX, centerY),
                style = Stroke(width = 1.8.dp.toPx())
            )

            // Optional 1080 x 1920 reference grid
            if (showGridGuide) {
                val cols = 6
                val rows = 8
                val cellW = deskW / cols
                val cellH = deskH / rows
                for (c in 1 until cols) {
                    val x = deskLeft + c * cellW
                    drawLine(
                        color = colors.arenaGridStroke,
                        start = Offset(x, deskTop),
                        end = Offset(x, deskTop + deskH),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                for (r in 1 until rows) {
                    val y = deskTop + r * cellH
                    drawLine(
                        color = colors.arenaGridStroke,
                        start = Offset(deskLeft, y),
                        end = Offset(deskLeft + deskW, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            // 4. Active turn pulsing halo under the active player's stationary pen
            if (gameState.match.phase == MatchPhase.READY_FOR_FLICK && !gameState.isPaused) {
                val activePen = gameState.activePen
                if (activePen.isActiveOnDesk) {
                    val haloAccent = if (activePen.owner == PlayerSlot.PLAYER_1) {
                        Color(player1Appearance.bodyColorHex)
                    } else {
                        colors.penOrange
                    }
                    val cx = mapper.toScreenX(activePen.x)
                    val cy = mapper.toScreenY(activePen.y)
                    val haloRadius = mapper.toScreenLength(activePen.length * 0.56f)
                    drawCircle(
                        color = haloAccent.copy(alpha = activeHaloPulse * 0.24f),
                        radius = haloRadius,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = colors.paperCream.copy(alpha = activeHaloPulse * 0.8f),
                        radius = haloRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }
            }

            // 4b. Radiant Golden Smash aura around any armed or shot-charged pen
            val p1Ability = gameState.abilities.player1
            if ((p1Ability.isArmed || p1Ability.isShotCharged) && gameState.pen1.isActiveOnDesk) {
                drawGoldenSmashAura(
                    pen = gameState.pen1,
                    mapper = mapper,
                    pulse = activeHaloPulse,
                    goldColor = colors.coinGold,
                    goldLightColor = colors.coinGoldLight
                )
            }
            val p2Ability = gameState.abilities.player2
            if ((p2Ability.isArmed || p2Ability.isShotCharged) && gameState.pen2.isActiveOnDesk) {
                drawGoldenSmashAura(
                    pen = gameState.pen2,
                    mapper = mapper,
                    pulse = activeHaloPulse,
                    goldColor = colors.coinGold,
                    goldLightColor = colors.coinGoldLight
                )
            }

            // 5. Aiming slingshot tether, dashed aiming line & launch direction arrow
            if (gameState.aim.isAiming) {
                drawAimingOverlay(
                    aim = gameState.aim,
                    mapper = mapper,
                    aimLineDash = aimLineDash,
                    lowPowerColor = colors.difficultyEasy,
                    midPowerColor = colors.penOrange,
                    highPowerColor = colors.difficultyHard,
                    tetherColor = colors.paperCream
                )
            }

            // 5b. Lightweight wooden desk dust puffs trailing behind fast-flicked pens
            if (!reduceMotion) {
                drawPenFlickDustTrail(
                    pen = gameState.pen1,
                    mapper = mapper,
                    dustColor = colors.paperCream
                )
                drawPenFlickDustTrail(
                    pen = gameState.pen2,
                    mapper = mapper,
                    dustColor = colors.paperCream
                )
            }

            // 6. Render both opposing pens (Player 1 uses equipped catalog pen; falling pens draw behind)
            val drawPen1First = gameState.pen1.isOutOfBounds && !gameState.pen2.isOutOfBounds
            if (drawPen1First) {
                drawArenaCatalogPen(
                    pen = gameState.pen1,
                    mapper = mapper,
                    appearance = player1Appearance,
                    productBitmap = player1Bitmap,
                    shadowColor = colors.deskWoodDeep,
                    reduceMotion = reduceMotion
                )
                drawArenaCatalogPen(
                    pen = gameState.pen2,
                    mapper = mapper,
                    appearance = player2Appearance,
                    productBitmap = player2Bitmap,
                    shadowColor = colors.deskWoodDeep,
                    reduceMotion = reduceMotion
                )
            } else {
                drawArenaCatalogPen(
                    pen = gameState.pen2,
                    mapper = mapper,
                    appearance = player2Appearance,
                    productBitmap = player2Bitmap,
                    shadowColor = colors.deskWoodDeep,
                    reduceMotion = reduceMotion
                )
                drawArenaCatalogPen(
                    pen = gameState.pen1,
                    mapper = mapper,
                    appearance = player1Appearance,
                    productBitmap = player1Bitmap,
                    shadowColor = colors.deskWoodDeep,
                    reduceMotion = reduceMotion
                )
            }

            // 7. Collision impact spark burst
            gameState.impact?.let { feedback ->
                drawCollisionSpark(
                    feedback = feedback,
                    mapper = mapper,
                    coreColor = colors.paperCream,
                    ringColor = colors.coinGoldLight
                )
            }
        }
    }
}

private fun DrawScope.drawAimingOverlay(
    aim: AimState,
    mapper: ArenaViewportMapper,
    aimLineDash: PathEffect,
    lowPowerColor: Color,
    midPowerColor: Color,
    highPowerColor: Color,
    tetherColor: Color
) {
    val anchor = Offset(mapper.toScreenX(aim.anchorX), mapper.toScreenY(aim.anchorY))
    val dragPoint = Offset(mapper.toScreenX(aim.dragX), mapper.toScreenY(aim.dragY))

    val powerColor = if (aim.powerNormalized < 0.5f) {
        lerp(lowPowerColor, midPowerColor, aim.powerNormalized * 2f)
    } else {
        lerp(midPowerColor, highPowerColor, (aim.powerNormalized - 0.5f) * 2f)
    }

    // Slingshot pullback tether behind pen
    drawLine(
        color = tetherColor.copy(alpha = 0.72f),
        start = anchor,
        end = dragPoint,
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(
        color = powerColor.copy(alpha = 0.35f),
        radius = 16.dp.toPx(),
        center = dragPoint
    )
    drawCircle(
        color = tetherColor,
        radius = 8.dp.toPx(),
        center = dragPoint,
        style = Stroke(width = 2.5.dp.toPx())
    )

    // Dashed projected trajectory line & directional arrow head in launch direction
    if (aim.isLaunchable) {
        val projectionLogicalLen = 140f + aim.powerNormalized * 340f
        val tipX = aim.anchorX + aim.launchDirX * projectionLogicalLen
        val tipY = aim.anchorY + aim.launchDirY * projectionLogicalLen
        val tip = Offset(mapper.toScreenX(tipX), mapper.toScreenY(tipY))

        drawLine(
            color = powerColor,
            start = anchor,
            end = tip,
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = aimLineDash
        )

        // Arrow head pointing along launch vector
        val headSize = 16.dp.toPx()
        val perpX = -aim.launchDirY
        val perpY = aim.launchDirX

        val leftWing = Offset(
            x = tip.x - aim.launchDirX * headSize + perpX * headSize * 0.62f,
            y = tip.y - aim.launchDirY * headSize + perpY * headSize * 0.62f
        )
        val rightWing = Offset(
            x = tip.x - aim.launchDirX * headSize - perpX * headSize * 0.62f,
            y = tip.y - aim.launchDirY * headSize - perpY * headSize * 0.62f
        )

        val arrowPath = Path().apply {
            moveTo(tip.x + aim.launchDirX * 4.dp.toPx(), tip.y + aim.launchDirY * 4.dp.toPx())
            lineTo(leftWing.x, leftWing.y)
            lineTo(rightWing.x, rightWing.y)
            close()
        }
        drawPath(path = arrowPath, color = powerColor)
    }
}

private fun DrawScope.drawPenFlickDustTrail(
    pen: PenState,
    mapper: ArenaViewportMapper,
    dustColor: Color
) {
    if (pen.isOutOfBounds || !pen.isMoving) return
    val speed = hypot(pen.vx, pen.vy)
    if (speed < 360f) return

    val intensity = ((speed - 360f) / 950f).coerceIn(0f, 1f)
    val dirX = pen.vx / speed
    val dirY = pen.vy / speed
    val perpX = -dirY
    val perpY = dirX

    // 4 lightweight deterministic chalk-dust puffs behind the sliding pen
    for (i in 1..4) {
        val backOffset = i * (22f + intensity * 16f)
        val lateralSign = if (i % 2 == 0) 1f else -1f
        val lateralOffset = lateralSign * (6f + i * 3.5f)
        val px = mapper.toScreenX(pen.x - dirX * backOffset + perpX * lateralOffset)
        val py = mapper.toScreenY(pen.y - dirY * backOffset + perpY * lateralOffset)
        val radius = mapper.toScreenLength((11f - i * 1.8f) * (0.65f + intensity * 0.45f))
        val puffAlpha = ((0.38f - i * 0.075f) * intensity).coerceIn(0f, 0.4f)
        drawCircle(
            color = dustColor.copy(alpha = puffAlpha),
            radius = radius,
            center = Offset(px, py)
        )
    }
}

private fun DrawScope.drawArenaCatalogPen(
    pen: PenState,
    mapper: ArenaViewportMapper,
    appearance: PenAppearance,
    productBitmap: ImageBitmap?,
    shadowColor: Color,
    reduceMotion: Boolean
) {
    if (pen.isOutOfBounds && pen.fallProgress >= 1f) return

    val fallScale = if (pen.isOutOfBounds) (1f - pen.fallProgress * 0.48f).coerceAtLeast(0.45f) else 1f
    val alpha = if (pen.isOutOfBounds) (1f - pen.fallProgress).coerceIn(0f, 1f) else 1f
    val shadowOffsetPx = if (pen.isOutOfBounds) {
        (8f + pen.fallProgress * 22f).dp.toPx()
    } else {
        6.dp.toPx()
    }

    // Preserve exact photorealistic pen proportions during spinning and high-speed flicks
    // (no stretching, jumping, or altering tip-to-tail dimensions)
    val screenX = mapper.toScreenX(pen.x)
    val screenY = mapper.toScreenY(pen.y)
    val lengthPx = mapper.toScreenLength(pen.length) * fallScale
    val thicknessPx = mapper.toScreenLength(pen.radius * 1.85f) * fallScale

    drawCatalogPen(
        centerX = screenX,
        centerY = screenY,
        lengthPx = lengthPx,
        thicknessPx = thicknessPx,
        angleDeg = pen.angleDeg,
        appearance = appearance,
        shadowColor = shadowColor,
        alpha = alpha,
        shadowOffsetPx = shadowOffsetPx,
        productBitmap = productBitmap
    )
}

private fun DrawScope.drawGoldenSmashAura(
    pen: PenState,
    mapper: ArenaViewportMapper,
    pulse: Float,
    goldColor: Color,
    goldLightColor: Color
) {
    val cx = mapper.toScreenX(pen.x)
    val cy = mapper.toScreenY(pen.y)
    val outerRadius = mapper.toScreenLength(pen.length * (0.64f + pulse * 0.08f))
    val innerRadius = mapper.toScreenLength(pen.length * 0.44f)
    val ringStrokePx = 3.2.dp.toPx()

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                goldLightColor.copy(alpha = 0.44f * pulse + 0.14f),
                goldColor.copy(alpha = 0.24f * pulse),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = outerRadius
        ),
        radius = outerRadius,
        center = Offset(cx, cy)
    )

    drawCircle(
        color = goldColor.copy(alpha = 0.85f),
        radius = innerRadius,
        center = Offset(cx, cy),
        style = Stroke(width = ringStrokePx)
    )
}

private fun DrawScope.drawCollisionSpark(
    feedback: ImpactFeedback,
    mapper: ArenaViewportMapper,
    coreColor: Color,
    ringColor: Color
) {
    val progress = feedback.progress
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val cx = mapper.toScreenX(feedback.x)
    val cy = mapper.toScreenY(feedback.y)
    val isSmash = feedback.isSpecialSmash
    val maxRadius = mapper.toScreenLength(
        if (isSmash) 88f + feedback.intensity * 78f else 48f + feedback.intensity * 46f
    )
    val currentRadius = maxRadius * (0.28f + progress * 0.72f)

    if (isSmash) {
        // Golden Smash glowing shockwave core & double burst ring
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ringColor.copy(alpha = alpha * 0.65f),
                    Color(0xFFF2C94C).copy(alpha = alpha * 0.35f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = currentRadius * 1.15f
            ),
            radius = currentRadius * 1.15f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color(0xFFFFD54F).copy(alpha = alpha * 0.92f),
            radius = currentRadius * 0.72f,
            center = Offset(cx, cy),
            style = Stroke(width = (4.5f * alpha).dp.toPx())
        )
    }

    // Expanding shockwave ring
    drawCircle(
        color = (if (isSmash) Color(0xFFFFB300) else ringColor).copy(alpha = alpha * 0.88f),
        radius = currentRadius,
        center = Offset(cx, cy),
        style = Stroke(width = ((if (isSmash) 5.2f else 3.5f) * alpha).dp.toPx())
    )

    // Radial spark rays
    val rayCount = if (isSmash) 12 else 8
    val innerR = currentRadius * 0.38f
    val outerR = currentRadius * (if (isSmash) 1.32f else 1.15f)
    val rayStrokePx = (if (isSmash) 3.4f else 2.4f).dp.toPx()
    for (i in 0 until rayCount) {
        val angleRad = (i * (360f / rayCount) + 22.5f) * (PI.toFloat() / 180f)
        val dx = cos(angleRad)
        val dy = sin(angleRad)
        drawLine(
            color = (if (isSmash && i % 2 == 0) Color(0xFFFFD54F) else coreColor).copy(alpha = alpha),
            start = Offset(cx + dx * innerR, cy + dy * innerR),
            end = Offset(cx + dx * outerR, cy + dy * outerR),
            strokeWidth = rayStrokePx,
            cap = StrokeCap.Round
        )
    }
}
