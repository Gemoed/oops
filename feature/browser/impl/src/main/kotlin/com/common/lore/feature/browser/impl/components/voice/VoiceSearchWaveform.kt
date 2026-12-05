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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

private const val WAVEFORM_BAR_COUNT = 12
private val WaveformBarWidth = 3.5.dp
private val WaveformBarGap = 5.5.dp
private val WaveformMaxHeight = 28.dp
private val WaveformWidth = WaveformBarWidth * WAVEFORM_BAR_COUNT + WaveformBarGap * (WAVEFORM_BAR_COUNT - 1)

private val WaveformBellEnvelope = FloatArray(WAVEFORM_BAR_COUNT) { index ->
    val center = (WAVEFORM_BAR_COUNT - 1) / 2f
    val normalizedDistance = (index - center) / center
    0.26f + 0.74f * (1f - normalizedDistance * normalizedDistance)
}

/**
 * Inline 12-bar audio waveform rendered inside the search input pill while voice recognition is
 * listening. Reads microphone RMS ticks strictly inside the frame loop and draws in [Canvas]
 * so high-frequency audio updates never trigger Phase-1 recompositions.
 */
@Composable
internal fun VoiceSearchWaveform(
    rmsLevelFlow: StateFlow<Float>,
    isListening: Boolean,
    modifier: Modifier = Modifier,
    idleDotColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
    activeBarColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val animationsEnabled = rememberAreAnimationsEnabled()
    val barLevels = remember { FloatArray(WAVEFORM_BAR_COUNT) }
    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(rmsLevelFlow, isListening, animationsEnabled) {
        if (!isListening) {
            if (!animationsEnabled) {
                barLevels.fill(0f)
                frameTick++
                return@LaunchedEffect
            }
            var lastFrameMs = -1L
            while (barLevels.any { it > 0.004f }) {
                withFrameMillis { frameMs ->
                    val dt = if (lastFrameMs < 0L) {
                        0.016f
                    } else {
                        ((frameMs - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
                    }
                    lastFrameMs = frameMs
                    val decay = 1f - exp(-dt * 16f)
                    for (i in 0 until WAVEFORM_BAR_COUNT) {
                        barLevels[i] = (barLevels[i] * (1f - decay)).let { if (it < 0.004f) 0f else it }
                    }
                    frameTick++
                }
            }
            barLevels.fill(0f)
            frameTick++
            return@LaunchedEffect
        }

        if (!animationsEnabled) {
            rmsLevelFlow.collect { raw ->
                val gated = ((raw - 0.04f) / 0.86f).coerceIn(0f, 1f)
                val boosted = sqrt(gated)
                for (i in 0 until WAVEFORM_BAR_COUNT) {
                    barLevels[i] = (boosted * WaveformBellEnvelope[i]).coerceIn(0f, 1f)
                }
                frameTick++
            }
            return@LaunchedEffect
        }

        var lastFrameMs = -1L
        var elapsedSec = 0f
        var smoothedRms = 0f
        while (true) {
            withFrameMillis { frameMs ->
                val dt = if (lastFrameMs < 0L) {
                    0.016f
                } else {
                    ((frameMs - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
                }
                lastFrameMs = frameMs
                elapsedSec += dt

                val rawRms = rmsLevelFlow.value.coerceIn(0f, 1f)
                val gatedRms = ((rawRms - 0.04f) / 0.86f).coerceIn(0f, 1f)
                val boostedRms = sqrt(gatedRms)
                val rmsRate = if (boostedRms > smoothedRms) 20f else 8.5f
                val rmsAlpha = 1f - exp(-dt * rmsRate)
                smoothedRms += (boostedRms - smoothedRms) * rmsAlpha

                for (i in 0 until WAVEFORM_BAR_COUNT) {
                    val target = if (smoothedRms < 0.02f) {
                        0f
                    } else {
                        val w1 = 0.5f + 0.5f * sin(elapsedSec * 8.4f + i * 0.72f)
                        val w2 = 0.5f + 0.5f * cos(elapsedSec * 5.6f - i * 1.15f)
                        val w3 = 0.5f + 0.5f * sin(elapsedSec * 12.8f + i * 1.85f)
                        val harmonic = 0.34f + 0.66f * (0.45f * w1 + 0.35f * w2 + 0.20f * w3)
                        (smoothedRms * WaveformBellEnvelope[i] * harmonic).coerceIn(0f, 1f)
                    }
                    val barRate = if (target > barLevels[i]) 24f else 12f
                    val barAlpha = 1f - exp(-dt * barRate)
                    val next = barLevels[i] + (target - barLevels[i]) * barAlpha
                    barLevels[i] = if (next < 0.003f && target == 0f) 0f else next.coerceIn(0f, 1f)
                }
                frameTick++
            }
        }
    }

    Canvas(
        modifier = modifier
            .width(WaveformWidth)
            .height(WaveformMaxHeight),
    ) {
        // Consume frameTick inside the draw scope only so animation frames skip Phase 1/2.
        @Suppress("UNUSED_VARIABLE")
        val currentTick = frameTick
        val barWidthPx = WaveformBarWidth.toPx()
        val gapPx = WaveformBarGap.toPx()
        val cornerRadius = CornerRadius(barWidthPx / 2f, barWidthPx / 2f)
        val maxHeightPx = size.height.coerceAtLeast(barWidthPx)

        for (index in 0 until WAVEFORM_BAR_COUNT) {
            val level = barLevels[index].coerceIn(0f, 1f)
            val barHeightPx = barWidthPx + (maxHeightPx - barWidthPx) * level
            val left = index * (barWidthPx + gapPx)
            val top = (size.height - barHeightPx) / 2f
            val color = lerp(idleDotColor, activeBarColor, level)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidthPx, barHeightPx),
                cornerRadius = cornerRadius,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun VoiceSearchWaveformQuietPreview() {
    val rms = remember { MutableStateFlow(0f) }
    LoreTheme {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            VoiceSearchWaveform(
                rmsLevelFlow = rms,
                isListening = true,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun VoiceSearchWaveformSpeakingPreview() {
    val rms = remember { MutableStateFlow(0.68f) }
    LoreTheme {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            VoiceSearchWaveform(
                rmsLevelFlow = rms,
                isListening = true,
            )
        }
    }
}
