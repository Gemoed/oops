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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import com.common.lore.core.designsystem.component.LoreAtmosphericBackdrop
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.data.BangCategory
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.RoundedScrollingLazyColumn
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.core.ui.search.BangTriggerBadge
import com.common.lore.core.ui.search.LeadingDrawableIcon
import com.common.lore.core.ui.search.LoreFloatingSheetTokens
import com.common.lore.core.ui.search.LoreSearchInputPill
import com.common.lore.core.ui.search.SearchSheetListItem
import com.common.lore.feature.onboarding.impl.DemoBangSample
import com.common.lore.feature.onboarding.impl.OnboardingDemoCatalog
import com.common.lore.feature.onboarding.impl.R
import kotlinx.coroutines.delay
import kotlin.math.atan2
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

        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .graphicsLayer { alpha = 1f - commitProgress.value },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Text(
                    text = stringResource(R.string.feature_onboarding_impl_bangs_try_it),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier
                        .padding(bottom = 20.dp)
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
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 8.dp),
                )

                if (pendingSample == null) {
                    SmoothTryItCurveArrow(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(y = (-18).dp)
                            .padding(end = 28.dp)
                            .size(width = 104.dp, height = 106.dp)
                            .graphicsLayer { translationY = pointerBob },
                    )
                }
            }

            // Non-functional Material 3 Portrait Keyboard exported from Figma
            Image(
                painter = painterResource(R.drawable.feature_onboarding_impl_keyboard_mockup),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = commitProgress.value
                        translationY = p * 180f
                        alpha = 1f - p
                    },
            )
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
        shape = RoundedCornerShape(LoreFloatingSheetTokens.CornerRadius),
        color = sheetContainerColor,
        shadowElevation = 10.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LoreFloatingSheetTokens.InnerPadding),
            verticalArrangement = Arrangement.spacedBy(LoreFloatingSheetTokens.HeaderBodyGap),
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
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = 24.dp,
                    bottomEnd = 24.dp,
                ),
                contentPadding = PaddingValues(top = 2.dp, bottom = 0.dp),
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
                        trailingContent = {
                            BangTriggerBadge(trigger = sample.trigger)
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
        val start = Offset(size.width * 0.08f, size.height * 0.06f)
        val c1 = Offset(size.width * 0.04f, size.height * 0.62f)
        val c2 = Offset(size.width * 0.84f, size.height * 0.24f)
        val end = Offset(size.width * 0.86f, size.height * 0.90f)

        val curve = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
        }
        drawPath(
            path = curve,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF9E7BFF), Color(0xFFFF4D94)),
                start = start,
                end = end,
            ),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
        )

        val angle = atan2(end.y - c2.y, end.x - c2.x)
        val headLen = 10.dp.toPx()
        val wingAngle = 0.55f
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
            color = Color(0xFFFF4D94),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
