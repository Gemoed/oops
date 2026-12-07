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
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.common.url.LoreUrlUtils
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.BrowserSurface
import com.common.lore.core.ui.collectSliceWithLifecycle
import com.common.lore.core.ui.rememberAreAnimationsEnabled
import com.common.lore.core.ui.search.BrowserLoadingBar
import com.common.lore.core.ui.search.FaviconLeadingIcon
import com.common.lore.core.ui.search.SearchPillLoadingGlow
import com.common.lore.feature.onboarding.impl.DemoBangSample
import com.common.lore.feature.onboarding.impl.R
import com.common.lore.feature.onboarding.impl.components.OnboardingTokens
import kotlinx.coroutines.flow.StateFlow

private const val DEMO_TAB_ID = "onboarding-demo-tab"

@Composable
internal fun MiniLoreResultPagePreview(
    sample: DemoBangSample,
    surfaceHost: BrowserSurfaceHost,
    navigationStateFlow: StateFlow<ActiveTabNavigationState>,
    progressStateFlow: StateFlow<ActiveTabProgressState>,
    onReset: () -> Unit,
    onReload: () -> Unit,
) {
    val currentUrl by navigationStateFlow.collectSliceWithLifecycle { it.url }
    val error by navigationStateFlow.collectSliceWithLifecycle { it.error }
    val isLoading by progressStateFlow.collectSliceWithLifecycle { it.isLoading }
    val progress by progressStateFlow.collectSliceWithLifecycle { it.progress }
    val hasPaintedFirstFrame by progressStateFlow.collectSliceWithLifecycle { it.hasPaintedFirstFrame }

    val fallbackHost = remember(sample.templateUrl) {
        LoreUrlUtils.extractHost(sample.templateUrl).orEmpty()
    }
    val displayHost = remember(currentUrl, fallbackHost) {
        LoreUrlUtils.extractHost(currentUrl)?.takeIf { it.isNotBlank() } ?: fallbackHost
    }
    val faviconUrl = remember(currentUrl, sample.templateUrl) {
        LoreUrlUtils.deriveDefaultFaviconUrl(currentUrl)
            ?: LoreUrlUtils.deriveFaviconUrlFromTemplate(sample.templateUrl)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        BrowserSurface(
            selectedTabId = DEMO_TAB_ID,
            hasPaintedFirstFrame = hasPaintedFirstFrame,
            createSurfaceView = surfaceHost::createView,
            applyFirstPaintCover = surfaceHost::applyFirstPaintCover,
            attachView = surfaceHost::attachView,
            releaseView = surfaceHost::releaseView,
            coverColor = MaterialTheme.colorScheme.surface,
            scrollOnlyMode = true,
            onUpdateScrollOnlyMode = surfaceHost::setScrollOnlyMode,
            modifier = Modifier.fillMaxSize(),
        )

        // Top-to-bottom gradient curtain while loading, sweeping downward to reveal the page
        // once the first frame paints (matching reference 00:13-00:15).
        val animationsEnabled = rememberAreAnimationsEnabled()
        val revealProgress = remember(sample) {
            Animatable(if (hasPaintedFirstFrame || error != null) 1f else 0f)
        }
        LaunchedEffect(hasPaintedFirstFrame, error, animationsEnabled) {
            val isReady = hasPaintedFirstFrame || error != null
            if (isReady) {
                if (animationsEnabled) {
                    revealProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 550, easing = BrowserStandardEasing),
                    )
                } else {
                    revealProgress.snapTo(1f)
                }
            } else {
                revealProgress.snapTo(0f)
            }
        }
        if (revealProgress.value < 0.999f) {
            val surfaceColor = MaterialTheme.colorScheme.surface
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = revealProgress.value
                        translationY = size.height * p
                        alpha = 1f - (p * 0.35f)
                    }
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.18f to surfaceColor.copy(alpha = 0.86f),
                            0.45f to OnboardingTokens.LoadingCurtainMidTop.copy(alpha = 0.92f),
                            0.82f to OnboardingTokens.LoadingCurtainMidBottom.copy(alpha = 0.96f),
                            1.0f to OnboardingTokens.LoadingCurtainEdge,
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp)
                .padding(bottom = OnboardingTokens.BottomBarOverlayClearance),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BrowserLoadingBar(
                isLoading = isLoading,
                progress = progress,
                isPrivate = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape),
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceBright,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SearchPillLoadingGlow(
                        progressStateFlow = progressStateFlow,
                        isPrivate = false,
                        modifier = Modifier.fillMaxSize(),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FaviconLeadingIcon(
                            faviconUrl = faviconUrl,
                            fallbackIcon = LoreIcons.Globe,
                            fallbackTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconSize = 18.dp,
                        )
                        Text(
                            text = displayHost,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onReset,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.feature_onboarding_impl_bangs_try_another),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = onReload,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                painter = painterResource(LoreIcons.ArrowRotateClockwise),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
