package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.HapticCue
import com.example.audio.LocalHapticPlayer
import com.example.audio.LocalSoundPlayer
import com.example.audio.SoundEffect
import com.example.shop.PenCatalog
import com.example.tutorial.TutorialStepType
import com.example.tutorial.TutorialUiState
import com.example.ui.components.PaperCard
import com.example.ui.components.PaperCardStyle
import com.example.ui.components.PenFightButton
import com.example.ui.components.PenFightButtonVariant
import com.example.ui.components.PenFightIconButton
import com.example.ui.components.drawCatalogPen
import com.example.ui.layout.PortraitGameLayout
import com.example.ui.localization.PenFightCopy
import com.example.ui.theme.PenFightThemeDefaults
import com.example.ui.theme.PenFightTokens
import com.example.ui.viewmodel.AppLanguage

/**
 * Interactive 4-step How to Play Tutorial (DRAG -> AIM -> RELEASE -> WIN)
 * with custom desk illustrations, bilingual English/Bangla explanations, step indicator,
 * Previous/Next/Skip/Finish controls, and an optional Practice Desk mode launcher.
 */
@Composable
fun RulesScreen(
    tutorialState: TutorialUiState,
    language: AppLanguage,
    reduceMotion: Boolean,
    isFirstRunFlow: Boolean,
    copy: PenFightCopy,
    onPreviousStep: () -> Unit,
    onNextStep: () -> Unit,
    onSkipTutorial: () -> Unit,
    onFinishTutorial: () -> Unit,
    onOpenPractice: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val soundPlayer = LocalSoundPlayer.current
    val hapticPlayer = LocalHapticPlayer.current

    BackHandler {
        if (!tutorialState.isFirstStep) {
            onPreviousStep()
        } else if (isFirstRunFlow) {
            onSkipTutorial()
        } else {
            onNavigateBack()
        }
    }

    PortraitGameLayout(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = PenFightTokens.Spacing.md, vertical = PenFightTokens.Spacing.sm)
        ) {
            // Top Bar: Back button (when manual), Title, and Skip action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (!isFirstRunFlow) {
                        PenFightIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_navigate_back),
                            onClick = {
                                soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                                hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                                onNavigateBack()
                            },
                            testTag = "rules_back_button"
                        )
                        Spacer(modifier = Modifier.width(PenFightTokens.Spacing.sm))
                    }
                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                        color = colors.paperHudBackdrop,
                        border = BorderStroke(1.2.dp, colors.paperBorder),
                        shadowElevation = PenFightTokens.Elevation.button
                    ) {
                        Text(
                            text = copy.rulesTitle,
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

                Spacer(modifier = Modifier.width(PenFightTokens.Spacing.xs))

                Surface(
                    shape = RoundedCornerShape(PenFightTokens.Radius.pill),
                    color = colors.paperHudBackdrop,
                    border = BorderStroke(1.dp, colors.paperBorder)
                ) {
                    TextButton(
                        onClick = {
                            soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                            hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                            onSkipTutorial()
                        },
                        modifier = Modifier.testTag("tutorial_skip_button")
                    ) {
                        Text(
                            text = copy.tutorialSkipButton,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.inkSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.sm))

            // Step Indicator Row
            TutorialStepIndicator(
                currentIndex = tutorialState.currentIndex,
                totalSteps = tutorialState.totalSteps,
                copy = copy,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.sm))

            // Smooth Animated Page Transition respecting Reduce Motion
            AnimatedContent(
                targetState = tutorialState.currentPage,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(140)) togetherWith fadeOut(tween(120))
                    } else if (targetState.stepNumber >= initialState.stepNumber) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                },
                label = "tutorial_step_transition",
                modifier = Modifier.weight(1f)
            ) { page ->
                val primaryTitle = if (language == AppLanguage.BANGLA) page.titleBn else page.titleEn
                val secondaryTitle = if (language == AppLanguage.BANGLA) page.titleEn else page.titleBn
                val subtitle = if (language == AppLanguage.BANGLA) page.subtitleBn else page.subtitleEn
                val primaryBody = if (language == AppLanguage.BANGLA) page.bodyBn else page.bodyEn
                val secondaryBody = if (language == AppLanguage.BANGLA) page.bodyEn else page.bodyBn

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.md)
                ) {
                    // Large Interactive-style Desk Illustration Card
                    Surface(
                        shape = RoundedCornerShape(PenFightTokens.Radius.lg),
                        color = colors.deskWoodShadow.copy(alpha = 0.85f),
                        border = BorderStroke(2.dp, colors.deskWoodHighlight.copy(alpha = 0.7f)),
                        shadowElevation = PenFightTokens.Elevation.card,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp)
                            .testTag("tutorial_illustration_step_${page.stepNumber}")
                    ) {
                        TutorialStepIllustration(
                            stepType = page.type,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Bilingual Notebook Explanation Card
                    PaperCard(
                        style = PaperCardStyle.NotebookLined,
                        title = "${page.stepNumber}. $primaryTitle",
                        subtitle = subtitle,
                        badgeText = secondaryTitle,
                        badgeColor = if (page.stepNumber % 2 == 1) colors.penBlue else colors.penOrange,
                        testTag = "tutorial_step_card_${page.stepNumber}"
                    ) {
                        Text(
                            text = primaryBody,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(PenFightTokens.Radius.sm),
                            color = colors.paperBeige.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, colors.paperBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = secondaryBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Optional Interactive Practice Mode Launch CTA
                    PenFightButton(
                        text = copy.tutorialPracticeButton,
                        onClick = {
                            soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                            hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                            onOpenPractice()
                        },
                        variant = PenFightButtonVariant.PaperSecondary,
                        leadingIcon = Icons.Rounded.FitnessCenter,
                        testTag = "tutorial_practice_button"
                    )
                }
            }

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.sm))

            // Bottom Navigation Row: Previous + Next / Finish
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PenFightTokens.Spacing.sm)
            ) {
                PenFightButton(
                    text = copy.tutorialPreviousButton,
                    onClick = {
                        soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                        hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                        onPreviousStep()
                    },
                    variant = PenFightButtonVariant.PaperSecondary,
                    leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                    enabled = !tutorialState.isFirstStep,
                    fullWidth = false,
                    modifier = Modifier.weight(1f),
                    testTag = "tutorial_previous_button"
                )

                if (tutorialState.isLastStep) {
                    PenFightButton(
                        text = copy.tutorialFinishButton,
                        onClick = {
                            soundPlayer.playSfx(SoundEffect.ROUND_VICTORY)
                            hapticPlayer.trigger(HapticCue.ROUND_RESULT)
                            onFinishTutorial()
                        },
                        variant = PenFightButtonVariant.PrimaryOrange,
                        leadingIcon = Icons.Rounded.Check,
                        fullWidth = false,
                        modifier = Modifier.weight(1.25f),
                        testTag = "tutorial_finish_button"
                    )
                } else {
                    PenFightButton(
                        text = copy.tutorialNextButton,
                        onClick = {
                            soundPlayer.playSfx(SoundEffect.BUTTON_TAP)
                            hapticPlayer.trigger(HapticCue.BUTTON_TAP)
                            onNextStep()
                        },
                        variant = PenFightButtonVariant.PrimaryBlue,
                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        fullWidth = false,
                        modifier = Modifier.weight(1.25f),
                        testTag = "tutorial_next_button"
                    )
                }
            }

            Spacer(modifier = Modifier.height(PenFightTokens.Spacing.xs))
        }
    }
}

@Composable
private fun TutorialStepIndicator(
    currentIndex: Int,
    totalSteps: Int,
    copy: PenFightCopy,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors

    Surface(
        shape = RoundedCornerShape(PenFightTokens.Radius.pill),
        color = colors.paperHudBackdrop,
        border = BorderStroke(1.dp, colors.paperBorder),
        modifier = modifier.testTag("tutorial_step_indicator")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(copy.tutorialStepCounterFormat, currentIndex + 1, totalSteps),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.inkPrimary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(totalSteps) { index ->
                    val isCurrent = index == currentIndex
                    val isPassed = index < currentIndex
                    Box(
                        modifier = Modifier
                            .height(10.dp)
                            .width(if (isCurrent) 28.dp else 10.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isCurrent -> colors.penOrange
                                    isPassed -> colors.penBlue
                                    else -> colors.paperBeigeDeep
                                }
                            )
                    )
                }
            }
        }
    }
}

/**
 * Handcrafted Compose Canvas illustrations for each of the 4 tutorial steps.
 */
@Composable
private fun TutorialStepIllustration(
    stepType: TutorialStepType,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = PenFightThemeDefaults.extendedColors
    val illustrationCd = stringResource(id = R.string.cd_tutorial_illustration)
    val blueAppearance = remember { PenCatalog.defaultItems().first().appearance }
    val orangeAppearance = remember {
        com.example.shop.PenAppearance(
            bodyColorHex = 0xFFFF8A1F,
            darkColorHex = 0xFFCC6406,
            highlightColorHex = 0xFFFFE7CE,
            trimColorHex = 0xFFFCF7EE
        )
    }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f) }

    val animProgress = if (reduceMotion) {
        0.65f
    } else {
        val transition = rememberInfiniteTransition(label = "tutorial_step_anim")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "tutorial_step_phase"
        )
        value
    }

    Canvas(
        modifier = modifier.semantics { contentDescription = illustrationCd }
    ) {
        val w = size.width
        val h = size.height
        val inset = 14.dp.toPx()

        // Mini wooden desk border & chalk line
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(colors.deskWoodBase, colors.deskWoodShadow)
            ),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
        )
        drawRoundRect(
            color = colors.arenaBoundaryStroke.copy(alpha = 0.6f),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )

        val penLen = (w * 0.34f).coerceIn(88.dp.toPx(), 140.dp.toPx())
        val penThick = 16.dp.toPx()

        when (stepType) {
            TutorialStepType.DRAG -> {
                val anchor = Offset(w * 0.48f, h * 0.44f)
                val dragPoint = Offset(
                    anchor.x - 16.dp.toPx() - animProgress * 56.dp.toPx(),
                    anchor.y + 18.dp.toPx() + animProgress * 36.dp.toPx()
                )
                // Slingshot pullback tether
                drawLine(
                    color = colors.paperCream.copy(alpha = 0.85f),
                    start = anchor,
                    end = dragPoint,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCatalogPen(
                    centerX = anchor.x,
                    centerY = anchor.y,
                    lengthPx = penLen,
                    thicknessPx = penThick,
                    angleDeg = -28f,
                    appearance = blueAppearance,
                    shadowColor = colors.deskWoodDeep
                )
                // Touch finger indicator ring
                drawCircle(
                    color = colors.penOrange.copy(alpha = 0.32f),
                    radius = 22.dp.toPx(),
                    center = dragPoint
                )
                drawCircle(
                    color = colors.paperCream,
                    radius = 11.dp.toPx(),
                    center = dragPoint,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }

            TutorialStepType.AIM -> {
                val anchor = Offset(w * 0.32f, h * 0.62f)
                val tip = Offset(
                    anchor.x + (w * 0.38f) * (0.55f + animProgress * 0.45f),
                    anchor.y - (h * 0.36f) * (0.55f + animProgress * 0.45f)
                )
                val dragPoint = Offset(anchor.x - 42.dp.toPx(), anchor.y + 24.dp.toPx())

                // Pullback tether + dashed aiming projection + arrowhead
                drawLine(
                    color = colors.paperCream.copy(alpha = 0.7f),
                    start = anchor,
                    end = dragPoint,
                    strokeWidth = 2.5.dp.toPx()
                )
                drawLine(
                    color = colors.penOrange,
                    start = anchor,
                    end = tip,
                    strokeWidth = 3.5.dp.toPx(),
                    pathEffect = dashEffect,
                    cap = StrokeCap.Round
                )
                val headPath = Path().apply {
                    moveTo(tip.x + 8.dp.toPx(), tip.y - 6.dp.toPx())
                    lineTo(tip.x - 10.dp.toPx(), tip.y - 8.dp.toPx())
                    lineTo(tip.x - 2.dp.toPx(), tip.y + 10.dp.toPx())
                    close()
                }
                drawPath(headPath, color = colors.penOrange)

                // Target opponent pen + player pen
                drawCatalogPen(
                    centerX = w * 0.74f,
                    centerY = h * 0.30f,
                    lengthPx = penLen * 0.9f,
                    thicknessPx = penThick,
                    angleDeg = 162f,
                    appearance = orangeAppearance,
                    shadowColor = colors.deskWoodDeep
                )
                drawCatalogPen(
                    centerX = anchor.x,
                    centerY = anchor.y,
                    lengthPx = penLen,
                    thicknessPx = penThick,
                    angleDeg = -28f,
                    appearance = blueAppearance,
                    shadowColor = colors.deskWoodDeep
                )

                // Mini power bar preview at bottom
                val barW = w * 0.56f
                val barH = 10.dp.toPx()
                val barX = (w - barW) / 2f
                val barY = h - 30.dp.toPx()
                drawRoundRect(
                    color = colors.paperBeigeDeep,
                    topLeft = Offset(barX, barY),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = colors.penOrange,
                    topLeft = Offset(barX, barY),
                    size = Size(barW * (0.35f + animProgress * 0.55f), barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }

            TutorialStepType.RELEASE -> {
                val penX = w * (0.28f + animProgress * 0.34f)
                val penY = h * (0.66f - animProgress * 0.24f)

                // Speed swoosh lines behind launched pen
                for (i in -1..1) {
                    val yOff = i * 11.dp.toPx()
                    drawLine(
                        color = colors.paperCream.copy(alpha = 0.65f),
                        start = Offset(penX - 74.dp.toPx(), penY + 26.dp.toPx() + yOff),
                        end = Offset(penX - 24.dp.toPx(), penY + 8.dp.toPx() + yOff),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                drawCatalogPen(
                    centerX = penX,
                    centerY = penY,
                    lengthPx = penLen,
                    thicknessPx = penThick,
                    angleDeg = -22f,
                    appearance = blueAppearance,
                    shadowColor = colors.deskWoodDeep
                )
            }

            TutorialStepType.WIN -> {
                // Highlight desk edge hazard strip on right side
                drawRoundRect(
                    color = colors.difficultyHard.copy(alpha = 0.35f),
                    topLeft = Offset(w - inset - 28.dp.toPx(), inset + 4.dp.toPx()),
                    size = Size(26.dp.toPx(), h - inset * 2f - 8.dp.toPx()),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )

                // Winning player pen safely inside desk
                drawCatalogPen(
                    centerX = w * 0.40f,
                    centerY = h * 0.54f,
                    lengthPx = penLen,
                    thicknessPx = penThick,
                    angleDeg = -10f,
                    appearance = blueAppearance,
                    shadowColor = colors.deskWoodDeep
                )

                // Impact spark burst
                val sparkCenter = Offset(w * 0.64f, h * 0.46f)
                drawCircle(
                    color = colors.coinGoldLight.copy(alpha = 0.7f),
                    radius = (18f + animProgress * 14f).dp.toPx(),
                    center = sparkCenter,
                    style = Stroke(width = 2.5.dp.toPx())
                )

                // Opponent pen tumbling off the desk edge
                val fallScale = 1f - animProgress * 0.28f
                drawCatalogPen(
                    centerX = w * (0.76f + animProgress * 0.14f),
                    centerY = h * (0.44f - animProgress * 0.08f),
                    lengthPx = penLen * 0.9f * fallScale,
                    thicknessPx = penThick * fallScale,
                    angleDeg = 152f + animProgress * 55f,
                    appearance = orangeAppearance,
                    shadowColor = colors.deskWoodDeep,
                    alpha = (1f - animProgress * 0.55f).coerceIn(0.35f, 1f)
                )
            }
        }
    }
}
