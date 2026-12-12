/*
 * Copyright 2026 Oops Project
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
package com.common.oops.feature.browser.impl.components.chrome

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ActiveTabProgressState
import kotlinx.coroutines.flow.StateFlow
import com.common.oops.core.ui.search.SearchPillLoadingGlow as CoreSearchPillLoadingGlow
import com.common.oops.core.ui.search.SearchPillLoadingGlowEffect as CoreSearchPillLoadingGlowEffect

@Composable
internal fun SearchPillLoadingGlow(
    progressStateFlow: StateFlow<ActiveTabProgressState>?,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    CoreSearchPillLoadingGlow(
        progressStateFlow = progressStateFlow,
        isPrivate = isPrivate,
        modifier = modifier,
        enabled = enabled,
    )
}

@Composable
internal fun SearchPillLoadingGlowEffect(
    isLoading: Boolean,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
    initialAlpha: Float = 0f,
) {
    CoreSearchPillLoadingGlowEffect(
        isLoading = isLoading,
        isPrivate = isPrivate,
        modifier = modifier,
        initialAlpha = initialAlpha,
    )
}

@ThemePreviews
@Composable
private fun SearchPillLoadingGlowPreview() {
    OopsTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            SearchPillLoadingGlowEffect(
                isLoading = true,
                isPrivate = false,
                initialAlpha = 1f,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SearchPillLoadingGlowPrivatePreview() {
    OopsTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            SearchPillLoadingGlowEffect(
                isLoading = true,
                isPrivate = true,
                initialAlpha = 1f,
            )
        }
    }
}
