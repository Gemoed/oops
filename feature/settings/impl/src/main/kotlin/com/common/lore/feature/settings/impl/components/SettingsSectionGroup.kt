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
package com.common.lore.feature.settings.impl.components

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.SettingsBadgeSeeds
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.dynamicColorScheme
import java.util.concurrent.ConcurrentHashMap

private val SettingsBadgeColorCache = ConcurrentHashMap<Pair<ULong, Boolean>, Pair<Color, Color>>()

private fun resolveOrComputeBadgeColors(
    seedColor: Color,
    isDark: Boolean,
): Pair<Color, Color> {
    val cacheKey = seedColor.value to isDark
    return SettingsBadgeColorCache[cacheKey] ?: run {
        val scheme = dynamicColorScheme(
            seedColor = seedColor,
            isDark = isDark,
            style = PaletteStyle.Vibrant,
        )
        val pair = scheme.primaryContainer to if (isDark) scheme.onPrimary else scheme.onPrimaryContainer
        SettingsBadgeColorCache.putIfAbsent(cacheKey, pair) ?: pair
    }
}

/**
 * Pre-computes MaterialKolor badge palettes for all top-level Settings icon seeds off the main
 * thread so the initial Settings frame composes without palette generation jank.
 */
fun prewarmSettingsBadgeColors() {
    for (seed in SettingsBadgeSeeds.all) {
        resolveOrComputeBadgeColors(seedColor = seed, isDark = false)
        resolveOrComputeBadgeColors(seedColor = seed, isDark = true)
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
    val (resolvedContainerColor, resolvedContentColor) = if (seedColor != null) {
        resolveOrComputeBadgeColors(seedColor = seedColor, isDark = isDark)
    } else {
        containerColor to contentColor
    }

    Surface(
        modifier = modifier.size(40.dp),
        shape = CircleShape,
        color = resolvedContainerColor,
        contentColor = resolvedContentColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = tint ?: LocalContentColor.current,
                modifier = Modifier.size(20.dp),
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
                    if (!isRoot) {
                        Box(modifier = Modifier.padding(start = 8.dp, end = 4.dp)) {
                            FilledTonalIconButton(onClick = onNavigateBack) {
                                Icon(
                                    painter = painterResource(LoreIcons.ChevronLeft),
                                    contentDescription = stringResource(R.string.feature_settings_impl_navigate_back),
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (isRoot) {
                        Box(modifier = Modifier.padding(start = 4.dp, end = 8.dp)) {
                            FilledTonalIconButton(onClick = onNavigateBack) {
                                Icon(
                                    painter = painterResource(LoreIcons.Cross),
                                    contentDescription = stringResource(R.string.feature_settings_impl_navigate_back),
                                )
                            }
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
    containerColor = MaterialTheme.colorScheme.surfaceVariant,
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
