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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.feature.browser.impl.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

/**
 * Custom in-app Material 3 Expressive voice search panel displayed inside the search sheet.
 * Audio RMS ticks are observed exclusively during the draw phase (`Canvas` / `graphicsLayer`)
 * so high-frequency microphone metering never causes Phase-1 recompositions.
 */
@Composable
internal fun VoiceSearchOverlay(
    uiState: VoiceSearchUiState,
    rmsLevelFlow: StateFlow<Float>,
    onRetry: () -> Unit,
    onStopAndFinish: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            VoiceVisualizerOrb(
                status = uiState.status,
                rmsLevelFlow = rmsLevelFlow,
                onOrbClick = {
                    when (uiState.status) {
                        VoiceSearchStatus.LISTENING -> onStopAndFinish()

                        VoiceSearchStatus.ERROR_NO_MATCH,
                        VoiceSearchStatus.ERROR_NETWORK,
                        VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY,
                        -> onRetry()

                        else -> Unit
                    }
                },
            )

            Text(
                text = voiceHeadline(uiState.status),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            )

            val subtitleText = when {
                uiState.partialTranscript.isNotBlank() -> uiState.partialTranscript

                uiState.status == VoiceSearchStatus.LISTENING ->
                    stringResource(R.string.feature_browser_impl_voice_speak_prompt)

                uiState.status == VoiceSearchStatus.PERMISSION_DENIED_PERMANENT ||
                    uiState.status == VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY ->
                    stringResource(R.string.feature_browser_impl_voice_permission_denied)

                uiState.status == VoiceSearchStatus.ERROR_UNAVAILABLE ->
                    stringResource(R.string.feature_browser_impl_voice_unavailable)

                uiState.status == VoiceSearchStatus.ERROR_NO_MATCH ||
                    uiState.status == VoiceSearchStatus.ERROR_NETWORK ->
                    stringResource(R.string.feature_browser_impl_voice_no_match)

                else -> ""
            }

            if (subtitleText.isNotEmpty()) {
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (uiState.partialTranscript.isNotBlank()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (uiState.status == VoiceSearchStatus.LISTENING || uiState.status == VoiceSearchStatus.PROCESSING) {
                VoiceEqualizerBars(
                    rmsLevelFlow = rmsLevelFlow,
                    activeColor = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer,
                )
            } else {
                Spacer(modifier = Modifier.height(4.dp))
            }

            VoiceOverlayActions(
                status = uiState.status,
                onRetry = onRetry,
                onOpenSettings = onOpenSettings,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun VoiceVisualizerOrb(
    status: VoiceSearchStatus,
    rmsLevelFlow: StateFlow<Float>,
    onOrbClick: () -> Unit,
) {
    val rmsState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(rmsLevelFlow) {
        rmsLevelFlow.collect { rmsState.floatValue = it }
    }

    val isListening = status == VoiceSearchStatus.LISTENING
    val transition = rememberInfiniteTransition(label = "VoiceOrbPulse")
    val idleBreath = transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_100, easing = BrowserStandardEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "VoiceOrbBreath",
    )

    val auraColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    val outerAuraColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val isError = status == VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY ||
        status == VoiceSearchStatus.PERMISSION_DENIED_PERMANENT ||
        status == VoiceSearchStatus.ERROR_UNAVAILABLE ||
        status == VoiceSearchStatus.ERROR_NO_MATCH ||
        status == VoiceSearchStatus.ERROR_NETWORK

    Box(
        modifier = Modifier.size(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isListening) {
            Canvas(modifier = Modifier.size(120.dp)) {
                val rms = rmsState.floatValue
                val pulse = idleBreath.value
                val baseRadius = size.minDimension * 0.30f
                drawCircle(
                    color = outerAuraColor,
                    radius = baseRadius * (1.28f + rms * 0.52f) * pulse,
                )
                drawCircle(
                    color = auraColor,
                    radius = baseRadius * (1.10f + rms * 0.34f),
                )
            }
        }

        FilledTonalIconButton(
            onClick = onOrbClick,
            modifier = Modifier
                .size(72.dp)
                .graphicsLayer {
                    val scale = if (isListening) 1f + rmsState.floatValue * 0.14f else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(
                    if (isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ),
        ) {
            Icon(
                painter = painterResource(
                    if (isError) LoreIcons.MicrophoneOffFilled else LoreIcons.MicrophoneFilled,
                ),
                contentDescription = stringResource(R.string.feature_browser_impl_voice_search_cd),
                tint = if (isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

@Composable
private fun VoiceEqualizerBars(
    rmsLevelFlow: StateFlow<Float>,
    activeColor: Color,
    trackColor: Color,
) {
    val rmsState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(rmsLevelFlow) {
        rmsLevelFlow.collect { rmsState.floatValue = it }
    }

    val barWeights = remember { floatArrayOf(0.45f, 0.78f, 1.0f, 0.78f, 0.45f) }
    Canvas(
        modifier = Modifier
            .fillMaxWidth(0.5f)
            .height(28.dp),
    ) {
        val barCount = barWeights.size
        val barWidth = 6.dp.toPx()
        val gap = (size.width - barCount * barWidth) / (barCount - 1).coerceAtLeast(1)
        val rms = rmsState.floatValue.coerceIn(0.08f, 1f)
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (index in 0 until barCount) {
            val weight = barWeights[index]
            val barHeight = (size.height * (0.24f + rms * weight * 0.76f)).coerceIn(barWidth, size.height)
            val left = index * (barWidth + gap)
            val top = (size.height - barHeight) / 2f
            val color = if (abs(index - 2) <= 1 && rms > 0.3f) activeColor else trackColor.copy(alpha = 0.9f)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
private fun VoiceOverlayActions(
    status: VoiceSearchStatus,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onDismiss) {
            Text(text = stringResource(android.R.string.cancel))
        }

        when (status) {
            VoiceSearchStatus.PERMISSION_DENIED_PERMANENT -> {
                Button(onClick = onOpenSettings) {
                    Text(text = stringResource(R.string.feature_browser_impl_voice_open_settings))
                }
            }

            VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY,
            VoiceSearchStatus.ERROR_NO_MATCH,
            VoiceSearchStatus.ERROR_NETWORK,
            -> {
                OutlinedButton(onClick = onRetry) {
                    Text(text = stringResource(R.string.feature_browser_impl_voice_retry))
                }
            }

            else -> Unit
        }
    }
}

@Composable
private fun voiceHeadline(status: VoiceSearchStatus): String = when (status) {
    VoiceSearchStatus.LISTENING,
    VoiceSearchStatus.REQUESTING_PERMISSION,
    -> stringResource(R.string.feature_browser_impl_voice_listening)

    VoiceSearchStatus.PROCESSING -> stringResource(R.string.feature_browser_impl_voice_processing)

    VoiceSearchStatus.PERMISSION_DENIED_TEMPORARY,
    VoiceSearchStatus.PERMISSION_DENIED_PERMANENT,
    VoiceSearchStatus.ERROR_NO_MATCH,
    VoiceSearchStatus.ERROR_NETWORK,
    VoiceSearchStatus.ERROR_UNAVAILABLE,
    VoiceSearchStatus.IDLE,
    -> stringResource(R.string.feature_browser_impl_voice_search_cd)
}

@ThemePreviews
@Composable
private fun VoiceSearchOverlayListeningPreview() {
    val rms = remember { MutableStateFlow(0.65f) }
    LoreTheme {
        LoreBackground {
            VoiceSearchOverlay(
                uiState = VoiceSearchUiState(
                    status = VoiceSearchStatus.LISTENING,
                    partialTranscript = "firefox privacy features",
                ),
                rmsLevelFlow = rms,
                onRetry = {},
                onStopAndFinish = {},
                onOpenSettings = {},
                onDismiss = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun VoiceSearchOverlayNoMatchPreview() {
    val rms = remember { MutableStateFlow(0f) }
    LoreTheme {
        LoreBackground {
            VoiceSearchOverlay(
                uiState = VoiceSearchUiState(status = VoiceSearchStatus.ERROR_NO_MATCH),
                rmsLevelFlow = rms,
                onRetry = {},
                onStopAndFinish = {},
                onOpenSettings = {},
                onDismiss = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun VoiceSearchOverlayPermissionPermanentPreview() {
    val rms = remember { MutableStateFlow(0f) }
    LoreTheme {
        LoreBackground {
            VoiceSearchOverlay(
                uiState = VoiceSearchUiState(status = VoiceSearchStatus.PERMISSION_DENIED_PERMANENT),
                rmsLevelFlow = rms,
                onRetry = {},
                onStopAndFinish = {},
                onOpenSettings = {},
                onDismiss = {},
            )
        }
    }
}
