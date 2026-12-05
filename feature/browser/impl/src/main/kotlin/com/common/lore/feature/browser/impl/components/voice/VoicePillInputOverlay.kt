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
package com.common.lore.feature.browser.impl.components.voice

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.ui.BrowserExitEasing
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.feature.browser.impl.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Inline voice overlay inside [SearchInputPill] that crossfades smoothly between the live
 * centered [VoiceSearchWaveform] during listening and shimmering processing text once speech ends.
 */
@Composable
internal fun VoicePillInputOverlay(
    visible: Boolean,
    voiceStatus: VoiceSearchStatus,
    rmsLevelFlow: StateFlow<Float>?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis = 180, delayMillis = 35, easing = BrowserStandardEasing)) +
            scaleIn(
                initialScale = 0.90f,
                animationSpec = tween(durationMillis = 200, easing = BrowserStandardEasing),
            ),
        exit = fadeOut(tween(durationMillis = 130, easing = BrowserExitEasing)) +
            scaleOut(
                targetScale = 0.92f,
                animationSpec = tween(durationMillis = 140, easing = BrowserExitEasing),
            ),
        modifier = modifier.padding(end = 56.dp),
    ) {
        val fallbackRms = remember { MutableStateFlow(0f) }
        val activeRmsFlow = rmsLevelFlow ?: fallbackRms
        val blockerInteraction = remember { MutableInteractionSource() }

        AnimatedContent(
            targetState = voiceStatus == VoiceSearchStatus.PROCESSING,
            transitionSpec = {
                if (targetState) {
                    (
                        fadeIn(tween(durationMillis = 180, delayMillis = 40, easing = BrowserStandardEasing)) +
                            slideInVertically(
                                animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
                            ) { it / 4 }
                        ).togetherWith(
                        fadeOut(tween(durationMillis = 120, easing = BrowserExitEasing)) +
                            scaleOut(
                                targetScale = 0.90f,
                                animationSpec = tween(durationMillis = 130, easing = BrowserExitEasing),
                            ),
                    )
                } else {
                    (
                        fadeIn(tween(durationMillis = 180, delayMillis = 35, easing = BrowserStandardEasing)) +
                            scaleIn(
                                initialScale = 0.90f,
                                animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
                            )
                        ).togetherWith(
                        fadeOut(tween(durationMillis = 120, easing = BrowserExitEasing)),
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = blockerInteraction,
                    indication = null,
                    onClick = {},
                ),
            label = "SearchInputPillVoiceContent",
        ) { isProcessing ->
            if (isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    VoiceProcessingShimmerText()
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 56.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    VoiceSearchWaveform(
                        rmsLevelFlow = activeRmsFlow,
                        isListening = voiceStatus == VoiceSearchStatus.LISTENING,
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceProcessingShimmerText(
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    val baseColor = MaterialTheme.colorScheme.onSurfaceVariant
    val highlightColor = MaterialTheme.colorScheme.onSurface
    val text = stringResource(R.string.feature_browser_impl_voice_processing)

    val textStyle = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "VoiceProcessingTextShimmer")
        val progress by transition.animateFloat(
            initialValue = -0.5f,
            targetValue = 1.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_300, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "VoiceProcessingTextShimmerProgress",
        )
        val brush = Brush.linearGradient(
            colors = listOf(baseColor, highlightColor, baseColor),
            start = Offset(progress * 260f - 90f, 0f),
            end = Offset(progress * 260f + 90f, 0f),
        )
        MaterialTheme.typography.bodyLarge.copy(brush = brush)
    } else {
        MaterialTheme.typography.bodyLarge.copy(color = baseColor)
    }

    Text(
        text = text,
        style = textStyle,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
