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

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.common.lore.core.designsystem.component.LoreAtmosphericBackdrop
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.data.BangCategory
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.feature.onboarding.impl.DemoBangSample
import com.common.lore.feature.onboarding.impl.OnboardingDemoCatalog
import com.common.lore.feature.onboarding.impl.R
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

internal val MockupPurple = Color(0xFF7C3AED)
internal val MockupInk = Color(0xFF1A153A)
internal val MockupMuted = Color(0xFF5A5572)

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

    Box(modifier = Modifier.fillMaxSize()) {
        LoreAtmosphericBackdrop(
            fluidController = null,
            isActive = false,
            modifier = Modifier.fillMaxSize(),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.feature_onboarding_impl_bangs_try_it),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier
                        .padding(bottom = 14.dp)
                        .graphicsLayer { translationY = pointerBob },
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 6.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "!",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(LoreIcons.MicrophoneFilled),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                                Icon(
                                    painter = painterResource(LoreIcons.Anonymous),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp)),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        OnboardingDemoCatalog.samples.forEachIndexed { index, sample ->
                            MiniLoreBangSuggestionItem(
                                sample = sample,
                                index = index,
                                count = OnboardingDemoCatalog.samples.size,
                                highlighted = index == 0,
                                onClick = { onSelectSample(sample) },
                            )
                        }
                    }
                }
            }

            MiniKeyboardStrip()
        }

        SmoothTryItCurveArrow(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 56.dp, end = 34.dp)
                .size(width = 112.dp, height = 98.dp)
                .graphicsLayer { translationY = pointerBob },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MiniLoreBangSuggestionItem(
    sample: DemoBangSample,
    index: Int,
    count: Int,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val isAi = sample.category == BangCategory.AI
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        leadingContent = {
            Icon(
                painter = painterResource(
                    if (isAi) LoreIcons.SearchIntelligence else LoreIcons.MagnifyingGlass,
                ),
                contentDescription = null,
                tint = if (isAi) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        },
        trailingContent = {
            Surface(
                shape = CircleShape,
                color = if (highlighted) {
                    MockupPurple
                } else if (isAi) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
            ) {
                Text(
                    text = "!${sample.trigger}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (highlighted) {
                        Color.White
                    } else if (isAi) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
        },
        supportingContent = {
            Text(
                text = stringResource(
                    if (isAi) {
                        R.string.feature_onboarding_impl_bangs_action_ask
                    } else {
                        R.string.feature_onboarding_impl_bangs_action_search
                    },
                    sample.siteName,
                ),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Text(
            text = sample.siteName,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiniKeyboardStrip() {
    val rows = listOf("Q W E R T Y U I O P", "A S D F G H J K L", "Z X C V B N M")
    Surface(
        color = Color(0xFFDDE0EA),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.split(' ').forEach { keyLabel ->
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color.White,
                        ) {
                            Text(
                                text = keyLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MockupInk,
                                modifier = Modifier.padding(horizontal = 5.5.dp, vertical = 3.dp),
                            )
                        }
                    }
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
