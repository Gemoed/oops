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
package com.common.oops.feature.settings.impl.components

import androidx.annotation.DrawableRes
import androidx.collection.LongObjectMap
import androidx.collection.MutableLongObjectMap
import androidx.collection.emptyLongObjectMap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.SettingsBadgeSeeds
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.dynamicColorScheme
import java.util.concurrent.atomic.AtomicReference

internal class SettingsBadgePalette(
    val containerColor: Color,
    val contentColor: Color,
)

private val LightBadgeCache =
    AtomicReference<LongObjectMap<SettingsBadgePalette>>(emptyLongObjectMap())
private val DarkBadgeCache =
    AtomicReference<LongObjectMap<SettingsBadgePalette>>(emptyLongObjectMap())
private val BadgeCacheLock = Any()

private fun computeBadgePalette(
    seedColor: Color,
    isDark: Boolean,
): SettingsBadgePalette {
    val scheme = dynamicColorScheme(
        seedColor = seedColor,
        isDark = isDark,
        style = PaletteStyle.Vibrant,
    )
    return SettingsBadgePalette(
        containerColor = scheme.primary,
        contentColor = scheme.onPrimary,
    )
}

internal fun resolveOrComputeBadgeColors(
    seedColor: Color,
    isDark: Boolean,
): SettingsBadgePalette {
    val cacheRef = if (isDark) DarkBadgeCache else LightBadgeCache
    val key = seedColor.value.toLong()
    cacheRef.get()[key]?.let { return it }

    return synchronized(BadgeCacheLock) {
        val current = cacheRef.get()
        current[key]?.let { return@synchronized it }
        val palette = computeBadgePalette(seedColor = seedColor, isDark = isDark)
        val updated = MutableLongObjectMap<SettingsBadgePalette>(current.size + 1).apply {
            putAll(current)
            put(key, palette)
        }
        cacheRef.set(updated)
        palette
    }
}

/**
 * Pre-computes MaterialKolor badge palettes for all top-level Settings icon seeds off the main
 * thread so the initial Settings frame composes without palette generation jank.
 */
fun prewarmSettingsBadgeColors() {
    val seeds = SettingsBadgeSeeds.all
    val lightMap = MutableLongObjectMap<SettingsBadgePalette>(seeds.size)
    val darkMap = MutableLongObjectMap<SettingsBadgePalette>(seeds.size)
    for (seed in seeds) {
        val key = seed.value.toLong()
        lightMap.put(key, computeBadgePalette(seedColor = seed, isDark = false))
        darkMap.put(key, computeBadgePalette(seedColor = seed, isDark = true))
    }
    synchronized(BadgeCacheLock) {
        val existingLight = LightBadgeCache.get()
        if (!existingLight.isEmpty()) {
            val mergedLight = MutableLongObjectMap<SettingsBadgePalette>(existingLight.size + seeds.size)
            mergedLight.putAll(existingLight)
            mergedLight.putAll(lightMap)
            LightBadgeCache.set(mergedLight)
        } else {
            LightBadgeCache.set(lightMap)
        }

        val existingDark = DarkBadgeCache.get()
        if (!existingDark.isEmpty()) {
            val mergedDark = MutableLongObjectMap<SettingsBadgePalette>(existingDark.size + seeds.size)
            mergedDark.putAll(existingDark)
            mergedDark.putAll(darkMap)
            DarkBadgeCache.set(mergedDark)
        } else {
            DarkBadgeCache.set(darkMap)
        }
    }
}

/**
 * Labeled group of segmented list items with [ListItemDefaults.SegmentedGap] spacing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsSectionGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            content = content,
        )
    }
}

/**
 * Uniformly tinted circular icon badge for top-level Settings items.
 */
@Composable
internal fun SettingsIconBadge(
    @DrawableRes iconRes: Int,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    seedColor: Color? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    tint: Color? = null,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val resolvedContainerColor: Color
    val resolvedContentColor: Color
    if (seedColor != null) {
        val palette = resolveOrComputeBadgeColors(seedColor = seedColor, isDark = isDark)
        resolvedContainerColor = palette.containerColor
        resolvedContentColor = palette.contentColor
    } else {
        resolvedContainerColor = containerColor
        resolvedContentColor = contentColor
    }

    Box(
        modifier = modifier
            .size(40.dp)
            .background(color = resolvedContainerColor, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint ?: resolvedContentColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsTooltipIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            TooltipAnchorPosition.Below,
        ),
        tooltip = {
            PlainTooltip(
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Assertive
                    paneTitle = contentDescription
                },
            ) {
                Text(text = contentDescription)
            }
        },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        IconButton(onClick = onClick) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
            )
        }
    }
}

/**
 * Shared scaffold for Settings screens and sub-pages using [LargeFlexibleTopAppBar].
 *
 * When [isRoot] is `true`, uses an empty navigation slot and a trailing dismiss action.
 * Sub-pages display a leading chevron-left navigation button and optional [subtitle].
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsSubPageScaffold(
    title: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isRoot: Boolean = false,
    navigationIcon: (@Composable () -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.exclude(WindowInsets.navigationBars),
        snackbarHost = snackbarHost,
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = title,
                        style = if (isRoot) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.titleLarge
                        },
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = subtitle?.let { sub ->
                    {
                        Text(
                            text = sub,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    if (navigationIcon != null) {
                        navigationIcon()
                    } else if (!isRoot) {
                        SettingsTooltipIconButton(
                            iconRes = OopsIcons.ArrowBack,
                            contentDescription = stringResource(R.string.feature_settings_impl_navigate_back),
                            onClick = onNavigateBack,
                        )
                    }
                },
                actions = {
                    if (isRoot) {
                        FilledTonalIconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.padding(start = 4.dp, end = 8.dp),
                        ) {
                            Icon(
                                painter = painterResource(OopsIcons.Close),
                                contentDescription = stringResource(R.string.feature_settings_impl_navigate_back),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        content = content,
    )
}

/**
 * Standard Material 3 Expressive colors for Settings [androidx.compose.material3.SegmentedListItem] rows.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun settingsSegmentedColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
    supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

/**
 * Primary-emphasized Material 3 Expressive colors for top-level toggle or hero
 * [androidx.compose.material3.SegmentedListItem] rows.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun settingsPrimarySegmentedColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    supportingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    leadingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    trailingContentColor = MaterialTheme.colorScheme.primary,
)

internal val SettingsSegmentedContentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)

/**
 * Standard content padding for scrollable Settings lists and grids, including navigation bar
 * bottom insets and extra scroll clearance so items can scroll past the navigation bar.
 */
@Composable
internal fun settingsLazyListContentPadding(): PaddingValues {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(
        start = 16.dp,
        top = 12.dp,
        end = 16.dp,
        bottom = 32.dp + navBarBottom,
    )
}

/**
 * Lightweight vertically scrolling column for compact static Settings sub-pages, sharing
 * [settingsLazyListContentPadding] and top-bar scaffold clearance without lazy virtualization overhead.
 */
@Composable
internal fun SettingsScrollableColumn(
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(settingsLazyListContentPadding()),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}
