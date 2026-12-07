/*
 * Copyright 2026 Lore Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.common.lore.feature.onboarding.impl.components.steps

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.common.lore.core.designsystem.component.LoreAtmosphericBackdrop
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.data.BangCategory
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.RoundedScrollingLazyColumn
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.core.ui.search.LeadingDrawableIcon
import com.common.lore.core.ui.search.LoreFloatingSheetTokens
import com.common.lore.core.ui.search.LoreSearchInputPill
import com.common.lore.core.ui.search.SearchSheetListItem
import com.common.lore.feature.onboarding.impl.DemoBangSample
import com.common.lore.feature.onboarding.impl.OnboardingDemoCatalog
import com.common.lore.feature.onboarding.impl.R
import com.common.lore.feature.onboarding.impl.components.OnboardingTokens
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun MiniLoreSearchSheetPreview(
    onSelectSample: (DemoBangSample) -> Unit,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    val pointerBob = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "TryItArrow")
        val offset by transition.animateFloat(
            initialValue = -2.5f,
            targetValue = 3.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "TryItArrowBob",
        )
        offset
    } else {
        0f
    }

    var pendingSample by remember { mutableStateOf<DemoBangSample?>(null) }
    val commitProgress = remember { Animatable(0f) }

    LaunchedEffect(pendingSample) {
        val target = pendingSample ?: return@LaunchedEffect
        if (animationsEnabled) {
            delay(280L)
            commitProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 210, easing = BrowserExitEasing),
            )
        }
        onSelectSample(target)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LoreAtmosphericBackdrop(
            fluidController = null,
            isActive = false,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - commitProgress.value }
                .background(LoreFloatingSheetTokens.ScrimColor),
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompactPreview = maxHeight < 480.dp
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = if (isCompactPreview) 36.dp else 48.dp)
                        .graphicsLayer { alpha = 1f - commitProgress.value },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Text(
                        text = stringResource(R.string.feature_onboarding_impl_bangs_try_it),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier
                            .padding(bottom = if (isCompactPreview) 24.dp else 30.dp)
                            .graphicsLayer { translationY = pointerBob },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = commitProgress.value
                            translationY = p * 260f
                            val scale = 1f - (p * 0.14f)
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - p
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        },
                ) {
                    RealDemoFloatingSearchSheet(
                        pendingSample = pendingSample,
                        onSelectSample = { sample ->
                            if (pendingSample == null) {
                                pendingSample = sample
                            }
                        },
                        onClearPending = { pendingSample = null },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OnboardingTokens.Step3SheetOuterMargin)
                            .padding(bottom = OnboardingTokens.Step3SheetOuterMargin),
                    )

                    if (pendingSample == null) {
                        SmoothTryItCurveArrow(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .fillMaxWidth(0.5f)
                                .offset(y = (-24).dp)
                                .height(94.dp)
                                .graphicsLayer { translationY = pointerBob },
                        )
                    }
                }

                // Non-functional Material 3 Portrait Keyboard exported from Figma
                val keyboardHeight = if (isCompactPreview) {
                    OnboardingTokens.Step3CompactKeyboardHeight
                } else {
                    OnboardingTokens.Step3KeyboardHeight
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(OnboardingTokens.Step3KeyboardBackground)
                        .navigationBarsPadding()
                        .height(keyboardHeight)
                        .graphicsLayer {
                            val p = commitProgress.value
                            translationY = p * 180f
                            alpha = 1f - p
                        },
                ) {
                    Image(
                        painter = painterResource(R.drawable.feature_onboarding_impl_keyboard_mockup),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RealDemoFloatingSearchSheet(
    pendingSample: DemoBangSample?,
    onSelectSample: (DemoBangSample) -> Unit,
    onClearPending: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textFieldState = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    var isPrivatePreview by remember { mutableStateOf(false) }

    LaunchedEffect(pendingSample) {
        if (pendingSample != null) {
            textFieldState.setTextAndPlaceCursorAtEnd(pendingSample.sampleQuery)
        } else {
            textFieldState.setTextAndPlaceCursorAtEnd("")
        }
    }

    val sheetContainerColor = if (isPrivatePreview) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    Surface(
        shape = RoundedCornerShape(OnboardingTokens.Step3SheetCornerRadius),
        color = sheetContainerColor,
        shadowElevation = 10.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OnboardingTokens.Step3SheetInnerPadding),
            verticalArrangement = Arrangement.spacedBy(OnboardingTokens.Step3SheetHeaderBodyGap),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    },
            ) {
                LoreSearchInputPill(
                    state = textFieldState,
                    isPrivate = isPrivatePreview,
                    canTogglePrivate = true,
                    focusRequester = focusRequester,
                    onClearQuery = onClearPending,
                    onTogglePrivateMode = { isPrivatePreview = !isPrivatePreview },
                    onSubmit = { pendingSample?.let(onSelectSample) },
                    readOnlyOverride = true,
                    voiceActionButton = {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(onClick = {}) {
                                Icon(
                                    painter = painterResource(LoreIcons.Microphone),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    activeBang = pendingSample?.toActiveSelection(),
                    onClearActiveBang = onClearPending,
                )
            }

            RoundedScrollingLazyColumn(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(
                    topStart = OnboardingTokens.Step3SheetListTopCorner,
                    topEnd = OnboardingTokens.Step3SheetListTopCorner,
                    bottomStart = OnboardingTokens.Step3SheetListBottomCorner,
                    bottomEnd = OnboardingTokens.Step3SheetListBottomCorner,
                ),
                contentPadding = PaddingValues(0.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                items(
                    count = OnboardingDemoCatalog.samples.size,
                    key = { index -> OnboardingDemoCatalog.samples[index].trigger },
                ) { index ->
                    val sample = OnboardingDemoCatalog.samples[index]
                    val isAi = sample.category == BangCategory.AI
                    SearchSheetListItem(
                        title = "!${sample.trigger} ${sample.sampleQuery}",
                        subtitle = null,
                        index = index,
                        count = OnboardingDemoCatalog.samples.size,
                        leadingContent = {
                            LeadingDrawableIcon(
                                icon = LoreIcons.SearchIntelligence,
                                tint = if (isAi) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        },
                        isPrivate = isPrivatePreview,
                        onClick = { onSelectSample(sample) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SmoothTryItCurveArrow(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val startX = 2.dp.toPx()
        val startY = 2.dp.toPx()
        val endX = (size.width - 48.dp.toPx()).coerceAtLeast(startX + 24.dp.toPx())
        val endY = size.height - 2.dp.toPx()

        val elbowY1 = size.height * 0.34f
        val elbowY2 = size.height * 0.44f
        val midX = (startX + endX) * 0.5f
        val midY = (elbowY1 + elbowY2) * 0.5f

        val c1Control1 = Offset(startX, elbowY1)
        val c1Control2 = Offset(lerp(startX, midX, 0.40f), elbowY1)
        val midPoint = Offset(midX, midY)
        val c2Control1 = Offset(lerp(midX, endX, 0.60f), elbowY2)
        val c2Control2 = Offset(endX, elbowY2)
        val start = Offset(startX, startY)
        val end = Offset(endX, endY)

        val curve = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(
                c1Control1.x,
                c1Control1.y,
                c1Control2.x,
                c1Control2.y,
                midPoint.x,
                midPoint.y,
            )
            cubicTo(
                c2Control1.x,
                c2Control1.y,
                c2Control2.x,
                c2Control2.y,
                end.x,
                end.y,
            )
        }
        drawPath(
            path = curve,
            brush = Brush.linearGradient(
                colors = listOf(
                    OnboardingTokens.TryItArrowStartColor,
                    OnboardingTokens.TryItArrowMidColor,
                    OnboardingTokens.TryItArrowEndColor,
                ),
                start = start,
                end = end,
            ),
            style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        val angle = (Math.PI / 2.0).toFloat()
        val headLen = 7.dp.toPx()
        val wingAngle = 0.60f
        val leftWing = Offset(
            end.x - headLen * cos(angle - wingAngle),
            end.y - headLen * sin(angle - wingAngle),
        )
        val rightWing = Offset(
            end.x - headLen * cos(angle + wingAngle),
            end.y - headLen * sin(angle + wingAngle),
        )
        val head = Path().apply {
            moveTo(leftWing.x, leftWing.y)
            lineTo(end.x, end.y)
            lineTo(rightWing.x, rightWing.y)
        }
        drawPath(
            path = head,
            color = OnboardingTokens.TryItArrowEndColor,
            style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
