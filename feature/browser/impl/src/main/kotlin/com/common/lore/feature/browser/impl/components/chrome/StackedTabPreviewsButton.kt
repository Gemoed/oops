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
package com.common.lore.feature.browser.impl.components.chrome

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.common.lore.core.browser.TabPreviewBitmapCache
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.TabSummary
import com.common.lore.core.ui.BrowserStandardEasing
import com.common.lore.core.ui.LocalTranslucentBackdrop
import com.common.lore.core.ui.TranslucentBackdropBlur
import com.common.lore.core.ui.rememberTabThumbnail
import com.common.lore.feature.browser.impl.R
import java.io.File

private val MiniCardCornerRadius = 5.dp
private val MiniCardCutoutStrokeWidth = 2.dp
private val MiniCardShape = RoundedCornerShape(MiniCardCornerRadius)
private val MiniCardWidth = 19.dp
private val MiniCardHeight = 20.dp

/**
 * Medium round tonal button rendering two diagonally stacked miniature tab preview cards inside its
 * circular tonal container, with a crisp container-colored cutout separator and high-contrast card
 * outlines. During overview transitions, its stacked cards collapse into the center while revealing
 * the Settings icon at its core.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StackedTabPreviewsButton(
    tabPreviews: List<TabSummary>,
    totalCount: Int,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isSettingsMode: Boolean = false,
    cardsScaleProvider: () -> Float = { 1f },
    cardsAlphaProvider: () -> Float = { 1f },
    settingsAlphaProvider: () -> Float = { 0f },
) {
    val tabsDescription = stringResource(R.string.feature_browser_impl_tabs_button, totalCount)
    val settingsDescription = stringResource(R.string.feature_browser_impl_menu_settings)
    val description = if (isSettingsMode) settingsDescription else tabsDescription
    val cs = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (isPrivate) cs.surfaceContainerHigh else cs.secondaryContainer,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "StackedTabButtonContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isPrivate) cs.onSurface else cs.onSecondaryContainer,
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "StackedTabButtonContentColor",
    )
    val isDarkSurface = containerColor.luminance() < 0.5f
    val buttonBorderColor by animateColorAsState(
        targetValue = TranslucentSurfaceTokens.hairlineBorderColor(
            isDarkSurface = isDarkSurface,
            accentTint = if (isPrivate) cs.tertiary else null,
        ),
        animationSpec = tween(durationMillis = 180, easing = BrowserStandardEasing),
        label = "StackedTabButtonBorderColor",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val frostGrainBrush = rememberLucentFrostGrainBrush()
    val backdropState = LocalTranslucentBackdrop.current

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .size(
                IconButtonDefaults.mediumContainerSize(
                    widthOption = IconButtonDefaults.IconButtonWidthOption.Uniform,
                ),
            )
            .translucentPressScale(
                interactionSource = interactionSource,
                enabled = enabled,
            )
            .clip(IconButtonDefaults.mediumRoundShape)
            .translucentSurfaceOverlay(
                shape = IconButtonDefaults.mediumRoundShape,
                isDarkSurface = isDarkSurface,
                borderColor = buttonBorderColor,
                frostGrainBrush = frostGrainBrush,
            )
            .semantics {
                this.role = Role.Button
                this.contentDescription = description
            },
        shape = IconButtonDefaults.mediumRoundShape,
        color = Color.Transparent,
        contentColor = contentColor,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            TranslucentBackdropBlur(
                state = backdropState,
                blurRadius = TranslucentSurfaceTokens.BackdropBlurRadius,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        containerColor.copy(
                            alpha = TranslucentSurfaceTokens.floatingControlAlpha(
                                isDarkSurface = isDarkSurface,
                                hasLiveBlur = backdropState != null,
                            ),
                        ),
                    ),
            )
            val frontTab = tabPreviews.lastOrNull()
            val backTab = if (tabPreviews.size >= 2) {
                tabPreviews[tabPreviews.size - 2]
            } else {
                null
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = cardsScaleProvider()
                        scaleX = scale
                        scaleY = scale
                        alpha = cardsAlphaProvider()
                        transformOrigin = TransformOrigin.Center
                        compositingStrategy = CompositingStrategy.Offscreen
                    },
                contentAlignment = Alignment.Center,
            ) {
                MiniTabPreviewCard(
                    tab = backTab,
                    isFront = false,
                    isPrivate = isPrivate,
                    containerColor = containerColor,
                    contentColor = contentColor,
                    cardWidth = MiniCardWidth,
                    cardHeight = MiniCardHeight,
                    modifier = Modifier
                        .offset(x = (-3.5).dp, y = 3.dp)
                        .graphicsLayer {
                            rotationZ = -13f
                            scaleX = 0.94f
                            scaleY = 0.94f
                        },
                )
                MiniTabPreviewCard(
                    tab = frontTab,
                    isFront = true,
                    isPrivate = isPrivate,
                    containerColor = containerColor,
                    contentColor = contentColor,
                    cardWidth = MiniCardWidth,
                    cardHeight = MiniCardHeight,
                    modifier = Modifier
                        .offset(x = 3.5.dp, y = (-3).dp)
                        .graphicsLayer { rotationZ = 11f },
                )
            }

            Icon(
                painter = painterResource(LoreIcons.SettingsGearFilled),
                contentDescription = null,
                modifier = Modifier
                    .size(IconButtonDefaults.mediumIconSize)
                    .graphicsLayer {
                        val settingsAlpha = settingsAlphaProvider()
                        alpha = settingsAlpha
                        val scale = 0.65f + 0.35f * settingsAlpha
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin.Center
                    },
            )
        }
    }
}

@Composable
private fun MiniTabPreviewCard(
    tab: TabSummary?,
    isFront: Boolean,
    isPrivate: Boolean,
    containerColor: Color,
    contentColor: Color,
    cardWidth: Dp,
    cardHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDarkContainer = containerColor.luminance() < 0.5f
    val cardFill = when {
        isPrivate && isFront -> lerp(containerColor, cs.tertiary, 0.42f)
        isPrivate -> lerp(containerColor, cs.tertiary, 0.20f)
        isFront && isDarkContainer -> lerp(containerColor, contentColor, 0.46f)
        isFront -> cs.surfaceContainerLowest
        isDarkContainer -> lerp(containerColor, contentColor, 0.24f)
        else -> lerp(containerColor, contentColor, 0.22f)
    }
    val cardOutlineColor = when {
        isPrivate -> cs.tertiary.copy(alpha = if (isFront) 0.68f else 0.42f)
        isFront -> contentColor.copy(alpha = if (isDarkContainer) 0.56f else 0.44f)
        else -> contentColor.copy(alpha = if (isDarkContainer) 0.34f else 0.32f)
    }

    val outerModifier = if (isFront) {
        modifier
            .size(
                width = cardWidth + MiniCardCutoutStrokeWidth * 2,
                height = cardHeight + MiniCardCutoutStrokeWidth * 2,
            )
            .drawBehind {
                val cornerPx = (MiniCardCornerRadius + MiniCardCutoutStrokeWidth).toPx()
                drawRoundRect(
                    color = Color.Black,
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    blendMode = BlendMode.Clear,
                )
            }
            .padding(MiniCardCutoutStrokeWidth)
    } else {
        modifier.size(width = cardWidth, height = cardHeight)
    }

    Box(modifier = outerModifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(MiniCardShape)
                .background(cardFill)
                .border(1.dp, cardOutlineColor, MiniCardShape),
        ) {
            if (tab != null) {
                val thumbnailFlow = remember(tab.id) { TabPreviewBitmapCache.observeThumbnail(tab.id) }
                val cachedBitmap = rememberTabThumbnail(
                    tabId = tab.id,
                    thumbnailPath = tab.thumbnailPath,
                    thumbnailFlow = thumbnailFlow,
                    onWarmFromDisk = TabPreviewBitmapCache::prewarmFromDisk,
                )
                if (cachedBitmap != null) {
                    Image(
                        bitmap = cachedBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val thumbPath = tab.thumbnailPath
                    if (!thumbPath.isNullOrBlank()) {
                        val context = LocalContext.current
                        val request = remember(thumbPath) {
                            ImageRequest.Builder(context)
                                .data(File(thumbPath))
                                .build()
                        }
                        AsyncImage(
                            model = request,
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
}

@ThemePreviews
@Composable
private fun StackedTabPreviewsButtonEmptyPreview() {
    LoreTheme {
        StackedTabPreviewsButton(
            tabPreviews = emptyList(),
            totalCount = 0,
            isPrivate = false,
            onClick = {},
        )
    }
}

@ThemePreviews
@Composable
private fun StackedTabPreviewsButtonSingleTabPreview() {
    LoreTheme {
        StackedTabPreviewsButton(
            tabPreviews = listOf(
                TabSummary(
                    id = "1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                ),
            ),
            totalCount = 1,
            isPrivate = false,
            onClick = {},
        )
    }
}

@ThemePreviews
@Composable
private fun StackedTabPreviewsButtonPreview() {
    LoreTheme {
        StackedTabPreviewsButton(
            tabPreviews = listOf(
                TabSummary(
                    id = "1",
                    url = "https://kotlinlang.org",
                    title = "Kotlin",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                ),
                TabSummary(
                    id = "2",
                    url = "https://developer.android.com",
                    title = "Android",
                    createdAtEpochMs = 1_700_000_001_000L,
                    lastAccessedAtEpochMs = 1_700_000_001_000L,
                ),
            ),
            totalCount = 2,
            isPrivate = false,
            onClick = {},
        )
    }
}

@ThemePreviews
@Composable
private fun StackedTabPreviewsButtonPrivatePreview() {
    LoreTheme {
        StackedTabPreviewsButton(
            tabPreviews = listOf(
                TabSummary(
                    id = "p1",
                    url = "https://duckduckgo.com",
                    title = "DuckDuckGo",
                    createdAtEpochMs = 1_700_000_000_000L,
                    lastAccessedAtEpochMs = 1_700_000_000_000L,
                    isPrivate = true,
                ),
            ),
            totalCount = 1,
            isPrivate = true,
            onClick = {},
        )
    }
}
