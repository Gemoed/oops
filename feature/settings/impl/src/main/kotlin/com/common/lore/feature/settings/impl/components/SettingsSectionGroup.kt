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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.feature.settings.impl.R
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.rememberDynamicColorScheme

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
    val dynamicScheme = seedColor?.let { seed ->
        rememberDynamicColorScheme(
            seedColor = seed,
            isDark = isDark,
            style = PaletteStyle.Vibrant,
        )
    }
    val resolvedContainerColor = dynamicScheme?.primaryContainer ?: containerColor
    val resolvedContentColor = when {
        dynamicScheme != null -> if (isDark) dynamicScheme.onPrimary else dynamicScheme.onPrimaryContainer
        else -> contentColor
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
 * Shared scaffold for Settings screens and sub-pages.
 *
 * When [isRoot] is `true`, uses a collapsible [LargeTopAppBar] with an empty navigation slot
 * and a trailing close action. Sub-pages use a [CenterAlignedTopAppBar] with a chevron-left
 * navigation button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSubPageScaffold(
    title: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    isRoot: Boolean = false,
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = if (isRoot) {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    } else {
        TopAppBarDefaults.pinnedScrollBehavior()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = snackbarHost,
        topBar = {
            if (isRoot) {
                LargeTopAppBar(
                    title = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {},
                    actions = {
                        Box(modifier = Modifier.padding(start = 4.dp, end = 8.dp)) {
                            FilledTonalIconButton(onClick = onNavigateBack) {
                                Icon(
                                    painter = painterResource(LoreIcons.Dismiss),
                                    contentDescription = stringResource(R.string.feature_settings_impl_navigate_back),
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                    ),
                    scrollBehavior = scrollBehavior,
                )
            } else {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        Box(modifier = Modifier.padding(start = 8.dp, end = 4.dp)) {
                            FilledTonalIconButton(onClick = onNavigateBack) {
                                Icon(
                                    painter = painterResource(LoreIcons.ChevronLeft),
                                    contentDescription = stringResource(R.string.feature_settings_impl_navigate_back),
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                    ),
                    scrollBehavior = scrollBehavior,
                )
            }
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
    containerColor = MaterialTheme.colorScheme.surface,
)

internal val SettingsSegmentedContentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
