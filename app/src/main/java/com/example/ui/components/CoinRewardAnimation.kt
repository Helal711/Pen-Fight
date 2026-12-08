package com.example.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.PlayerSlot
import com.example.game.RoundOutcomeType
import com.example.game.RoundResult
import com.example.game.result.MatchResult
import com.example.game.result.RewardReason
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class ConfettiSpec(
    val xFraction: Float,
    val startYFraction: Float,
    val speedFactor: Float,
    val swayAmp: Float,
    val phaseOffset: Float,
    val widthDp: Float,
    val heightDp: Float,
    val colorIndex: Int
)

/**
 * Lightweight Compose Canvas confetti celebration layer for VictoryScreen.
 * Respects reduceMotion by rendering subtle static decorative sparkles instead of moving particles.
 */
@Composable
fun VictoryConfettiOverlay(
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val palette = remember(colors) {
        listOf(
            colors.coinGold,
            colors.coinGoldLight,
            colors.penOrange,
            colors.penBlue,
            colors.paperCream
        )
    }

    val particles = remember {
        List(34) { idx ->
            ConfettiSpec(
                xFraction = ((idx * 37 + 11) % 96 + 2) / 100f,
                startYFraction = ((idx * 53) % 100) / 100f,
                speedFactor = 0.72f + (idx % 5) * 0.14f,
                swayAmp = 10f + (idx % 4) * 5f,
                phaseOffset = idx * 0.55f,
                widthDp = 6f + (idx % 3) * 2.5f,
                heightDp = 10f + (idx % 4) * 2.5f,
                colorIndex = idx % 5
            )
        }
    }

    val progress = if (reduceMotion) {
        0.15f
    } else {
        val transition = rememberInfiniteTransition(label = "victory_confetti_loop")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "confetti_fall_progress"
        )
        value
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("victory_confetti_canvas")
    ) {
        val w = size.width
        val h = size.height
        val count = if (reduceMotion) 12 else particles.size
        for (i in 0 until count) {
            val p = particles[i]
            val yFrac = if (reduceMotion) {
                0.04f + (i % 4) * 0.06f
            } else {
                (p.startYFraction + progress * p.speedFactor) % 1.15f - 0.08f
            }
            val sway = if (reduceMotion) 0f else sin(progress * 2f * PI.toFloat() + p.phaseOffset) * p.swayAmp.dp.toPx()
            val x = (p.xFraction * w + sway).coerceIn(4f, w - 4f)
            val y = yFrac * h
            val rot = if (reduceMotion) p.phaseOffset * 25f else (progress * 360f * p.speedFactor + p.phaseOffset * 60f)
            val pieceW = p.widthDp.dp.toPx()
            val pieceH = p.heightDp.dp.toPx()
            val alpha = if (reduceMotion) 0.55f else 0.85f

            withTransform({
                translate(left = x, top = y)
                rotate(degrees = rot, pivot = Offset.Zero)
            }) {
                drawRoundRect(
                    color = palette[p.colorIndex].copy(alpha = alpha),
                    topLeft = Offset(-pieceW / 2f, -pieceH / 2f),
                    size = Size(pieceW, pieceH),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }
    }
}

/**
 * Animated winning pen illustration displayed on Victory and Defeat screens.
 */
@Composable
fun ResultPenIllustration(
    winnerSlot: PlayerSlot,
    isVictory: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val cdText = stringResource(
        id = if (isVictory) R.string.cd_victory_pen_illustration else R.string.cd_defeat_pen_illustration
    )

    val floatOffsetY: Float
    val tiltDeg: Float
    val auraPulse: Float

    if (reduceMotion) {
        floatOffsetY = 0f
        tiltDeg = if (isVictory) -12f else -6f
        auraPulse = 0.65f
    } else {
        val transition = rememberInfiniteTransition(label = "result_pen_anim")
        val animY by transition.animateFloat(
            initialValue = if (isVictory) -5f else -2f,
            targetValue = if (isVictory) 5f else 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isVictory) 1800 else 2600, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "result_pen_y"
        )
        val animTilt by transition.animateFloat(
            initialValue = if (isVictory) -15f else -8f,
            targetValue = if (isVictory) -7f else -3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isVictory) 2100 else 3000, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "result_pen_tilt"
        )
        val animPulse by transition.animateFloat(
            initialValue = 0.42f,
            targetValue = 0.88f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "result_aura_pulse"
        )
        floatOffsetY = animY
        tiltDeg = animTilt
        auraPulse = animPulse
    }

    val penBodyColor = if (winnerSlot == PlayerSlot.PLAYER_1) colors.penBlue else colors.penOrange
    val penDarkColor = if (winnerSlot == PlayerSlot.PLAYER_1) colors.penBlueDark else colors.penOrangeDark
    val penHighlight = if (winnerSlot == PlayerSlot.PLAYER_1) colors.penBlueSoft else colors.penOrangeSoft
    val haloColor = if (isVictory) colors.coinGoldLight else colors.paperBeigeDeep

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.lg),
        color = colors.deskWoodShadow.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 2.dp,
            color = if (isVictory) colors.coinGold.copy(alpha = 0.88f) else colors.paperBorder
        ),
        shadowElevation = PenFightTokens.Elevation.card,
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp)
            .testTag(if (isVictory) "victory_pen_illustration" else "defeat_pen_illustration")
            .semantics { contentDescription = cdText }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f

            // Golden victory starburst / warm aura behind pen
            val auraR = size.minDimension * 0.46f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        haloColor.copy(alpha = auraPulse * (if (isVictory) 0.55f else 0.30f)),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = auraR * 1.4f
                ),
                radius = auraR * 1.4f,
                center = Offset(cx, cy)
            )

            if (isVictory) {
                val rays = 10
                for (i in 0 until rays) {
                    val rad = (i * (360f / rays)) * (PI.toFloat() / 180f)
                    drawLine(
                        color = colors.coinGoldLight.copy(alpha = auraPulse * 0.5f),
                        start = Offset(cx + cos(rad) * auraR * 0.55f, cy + sin(rad) * auraR * 0.55f),
                        end = Offset(cx + cos(rad) * auraR * 1.05f, cy + sin(rad) * auraR * 1.05f),
                        strokeWidth = 2.2.dp.toPx()
                    )
                }
            }

            // Stylized glossy pen
            val penLen = (size.width * 0.58f).coerceIn(145.dp.toPx(), 210.dp.toPx())
            val penThick = 20.dp.toPx()
            val floatOffsetYPx = floatOffsetY.dp.toPx()
            withTransform({
                translate(left = cx, top = cy + floatOffsetYPx)
                rotate(degrees = tiltDeg, pivot = Offset.Zero)
            }) {
                val halfLen = penLen * 0.5f
                val halfThick = penThick * 0.5f
                val coneLen = penLen * 0.2f
                val bodyEnd = halfLen - coneLen

                // Soft shadow
                drawRoundRect(
                    color = colors.deskWoodDeep.copy(alpha = 0.36f),
                    topLeft = Offset(-halfLen + 4f, -halfThick + 8.dp.toPx()),
                    size = Size(penLen - coneLen * 0.5f, penThick),
                    cornerRadius = CornerRadius(halfThick, halfThick)
                )

                // Clicker
                drawRoundRect(
                    color = penDarkColor,
                    topLeft = Offset(-halfLen - 7.dp.toPx(), -halfThick * 0.5f),
                    size = Size(10.dp.toPx(), penThick * 0.5f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                // Barrel
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(penHighlight, penBodyColor, penDarkColor),
                        startY = -halfThick,
                        endY = halfThick
                    ),
                    topLeft = Offset(-halfLen, -halfThick),
                    size = Size(bodyEnd + halfLen, penThick),
                    cornerRadius = CornerRadius(halfThick * 0.55f, halfThick * 0.55f)
                )

                // Specular highlight
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(-halfLen + 20.dp.toPx(), -halfThick * 0.6f),
                    size = Size((bodyEnd + halfLen) * 0.62f, penThick * 0.22f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                // Pocket clip
                drawRoundRect(
                    color = colors.paperCream,
                    topLeft = Offset(-halfLen + 10.dp.toPx(), -halfThick - 3.dp.toPx()),
                    size = Size(penLen * 0.24f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )

                // Collar
                drawRect(
                    color = colors.paperCream,
                    topLeft = Offset(bodyEnd - 4.dp.toPx(), -halfThick),
                    size = Size(5.dp.toPx(), penThick)
                )

                // Cone tip
                val cone = Path().apply {
                    moveTo(bodyEnd, -halfThick * 0.9f)
                    lineTo(halfLen, 0f)
                    lineTo(bodyEnd, halfThick * 0.9f)
                    close()
                }
                drawPath(path = cone, color = colors.paperCream)
                drawCircle(color = penDarkColor, radius = 2.6.dp.toPx(), center = Offset(halfLen, 0f))
            }
        }
    }
}

/**
 * Animated coin flight effect moving earned gold coins upward toward the top-right wallet pill.
 */
@Composable
fun FlyingCoinsWalletOverlay(
    coinsEarned: Int,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    if (coinsEarned <= 0 || reduceMotion) return

    val colors = PenFightThemeDefaults.extendedColors
    val coinCd = stringResource(id = R.string.cd_coin_reward_animation)
    var started by remember { mutableStateOf(false) }

    LaunchedEffect(coinsEarned) {
        delay(220L)
        started = true
    }

    val flightProgress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
        label = "flying_coins_progress"
    )

    if (flightProgress >= 0.99f || flightProgress <= 0.001f) return

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("flying_coins_overlay")
            .semantics { contentDescription = coinCd }
    ) {
        val coinCount = coinsEarned.coerceIn(4, 8)
        val startX = size.width * 0.5f
        val startY = size.height * 0.68f
        val targetX = size.width - 64.dp.toPx()
        val targetY = 34.dp.toPx()

        for (i in 0 until coinCount) {
            val stagger = i * 0.07f
            val t = ((flightProgress - stagger) / (1f - stagger)).coerceIn(0f, 1f)
            if (t <= 0f || t >= 1f) continue

            // Curved quadratic arc toward the wallet pill
            val spreadX = ((i - coinCount / 2f) * 28.dp.toPx())
            val ctrlX = startX + spreadX
            val ctrlY = (startY + targetY) * 0.45f

            val inv = 1f - t
            val cx = inv * inv * startX + 2f * inv * t * ctrlX + t * t * targetX
            val cy = inv * inv * startY + 2f * inv * t * ctrlY + t * t * targetY

            val radius = (11.dp.toPx() * (1f - t * 0.25f)).coerceAtLeast(6.dp.toPx())
            val alpha = (1f - (t - 0.8f).coerceAtLeast(0f) * 5f).coerceIn(0f, 1f)

            drawCircle(
                brush = Brush.linearGradient(
                    listOf(
                        colors.coinGoldLight.copy(alpha = alpha),
                        colors.coinGold.copy(alpha = alpha),
                        colors.coinGoldDark.copy(alpha = alpha)
                    ),
                    start = Offset(cx - radius, cy - radius),
                    end = Offset(cx + radius, cy + radius)
                ),
                radius = radius,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = colors.coinGoldDark.copy(alpha = alpha * 0.6f),
                radius = radius * 0.72f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4.dp.toPx())
            )
        }
    }
}

/**
 * Animates the displayed wallet coin counter from previousBalance to updatedBalance.
 */
@Composable
fun rememberAnimatedWalletBalance(
    previousBalance: Int,
    updatedBalance: Int,
    reduceMotion: Boolean
): Int {
    var startCountUp by remember(previousBalance, updatedBalance) { mutableStateOf(reduceMotion) }

    LaunchedEffect(previousBalance, updatedBalance, reduceMotion) {
        if (reduceMotion) {
            startCountUp = true
        } else {
            delay(520L)
            startCountUp = true
        }
    }

    val animatedBalance by animateIntAsState(
        targetValue = if (startCountUp) updatedBalance else previousBalance,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else 850,
            easing = FastOutSlowInEasing
        ),
        label = "wallet_balance_count_up"
    )
    return animatedBalance
}

/**
 * Reusable Gold Coin Reward breakdown card showing base, bonus, multiplier, total earned,
 * and previous -> updated wallet balance.
 */
@Composable
fun CoinRewardBreakdownCard(
    result: MatchResult,
    animatedWalletBalance: Int,
    isVictoryScreen: Boolean,
    copy: PenFightCopy,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val reward = result.reward
    val earned = reward.totalCoinsEarned

    PaperCard(
        style = PaperCardStyle.BeigeElevated,
        title = if (isVictoryScreen) copy.coinRewardTitle else copy.participationRewardTitle,
        badgeText = if (earned > 0) "+$earned" else "0",
        badgeColor = if (earned > 0) colors.coinGoldDark else colors.inkSecondary,
        leadingIcon = Icons.Rounded.AutoAwesome,
        testTag = "coin_reward_card",
        modifier = modifier
    ) {
        if (reward.reason == RewardReason.TWO_PLAYER_NO_REWARD) {
            Text(
                text = copy.twoPlayerNoCoinNote,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (reward.baseVictoryReward > 0) {
                    RewardLineRow(
                        label = copy.baseVictoryRewardLabel,
                        value = "+${reward.baseVictoryReward}"
                    )
                }
                if (reward.roundWinBonus > 0) {
                    RewardLineRow(
                        label = copy.roundBonusRewardLabel,
                        value = "+${reward.roundWinBonus}"
                    )
                }
                if (reward.participationReward > 0) {
                    RewardLineRow(
                        label = copy.participationBonusLabel,
                        value = "+${reward.participationReward}"
                    )
                }
                if (result.cpuDifficulty != null) {
                    val multText = "×${reward.difficultyMultiplier}"
                    RewardLineRow(
                        label = "${copy.difficultyMultiplierLabel} (${copy.difficultyLabel(result.cpuDifficulty)})",
                        value = multText
                    )
                }

                HorizontalDivider(color = colors.paperBorder.copy(alpha = 0.7f))

                // Total coins earned highlight row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = copy.totalCoinsEarnedLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GoldCoinIcon(size = 22.dp)
                        Text(
                            text = "+$earned",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.coinGoldText,
                            modifier = Modifier.testTag("total_coins_earned_text")
                        )
                    }
                }
            }
        }

        // Previous -> Updated Wallet balance footer strip
        Surface(
            shape = RoundedCornerShape(PenFightTokens.Radius.sm),
            color = colors.paperCream,
            border = BorderStroke(1.dp, colors.paperBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wallet_balance_summary")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = copy.walletBalanceUpdateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${result.previousCoinBalance} →",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkMuted
                    )
                    GoldCoinIcon(size = 18.dp)
                    Text(
                        text = animatedWalletBalance.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.coinGoldText
                    )
                }
            }
        }
    }
}

@Composable
private fun RewardLineRow(
    label: String,
    value: String
) {
    val colors = PenFightThemeDefaults.extendedColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = colors.inkPrimary
        )
    }
}

/**
 * Compact round-by-round breakdown list rendered inside Victory and Defeat cards.
 */
@Composable
fun RoundHistorySection(
    history: List<RoundResult>,
    copy: PenFightCopy,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    if (history.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("round_history_section"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = copy.roundResultsHeader,
            style = MaterialTheme.typography.titleSmall,
            color = colors.inkPrimary
        )
        history.forEachIndexed { idx, round ->
            val accent = when (round.outcome) {
                RoundOutcomeType.PLAYER_1_WIN -> colors.penBlue
                RoundOutcomeType.PLAYER_2_WIN -> colors.penOrange
                RoundOutcomeType.DRAW -> colors.inkSecondary
            }
            val labelText = when (round.outcome) {
                RoundOutcomeType.DRAW -> copy.roundDrawShort
                else -> round.winnerName ?: copy.roundDrawShort
            }
            Surface(
                shape = RoundedCornerShape(PenFightTokens.Radius.sm),
                color = colors.paperBeige.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, colors.paperBorder.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (round.outcome == RoundOutcomeType.DRAW) {
                                    Icons.Rounded.Refresh
                                } else {
                                    Icons.Rounded.EmojiEvents
                                },
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        val roundTitle = if (round.isFinalRound) {
                            copy.finalRoundTitle
                        } else {
                            String.format(copy.roundLabelFormat, round.roundNumber)
                        }
                        Text(
                            text = roundTitle +
                                if (round.outcome == RoundOutcomeType.DRAW && idx < history.lastIndex) " • ${copy.roundDrawShort}" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                    }
                    Text(
                        text = if (round.pointsAwarded > 0) {
                            "$labelText (${String.format(copy.pointsAwardedFormat, round.pointsAwarded)})"
                        } else {
                            labelText
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
