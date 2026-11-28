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
package com.common.lore.feature.browser.impl.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.common.lore.core.designsystem.component.LoreAtmosphericBackdrop
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.ui.DevicePreviews
import com.common.lore.feature.browser.impl.R

/**
 * Full-bleed dark atmospheric screen displayed whenever Lore has zero open tabs.
 *
 * Spans edge-to-edge behind status and navigation bars, forces light system-bar icons while
 * active, and hosts [InteractiveLoreEmblem] centered above bottom chrome clearance.
 */
@Composable
internal fun NoOpenTabsScreen(
    animateLogoEntry: Boolean,
    modifier: Modifier = Modifier,
    onEmblemEntryConsumed: () -> Unit = {},
) {
    val isInspectionMode = LocalInspectionMode.current
    if (!isInspectionMode) {
        AtmosphericSystemBarsEffect()
    }

    val emblemDescription = stringResource(R.string.feature_browser_impl_lore_emblem_description)

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        LoreAtmosphericBackdrop(modifier = Modifier.fillMaxSize())

        val density = LocalDensity.current
        val shorterDimension = minOf(maxWidth, maxHeight)
        val emblemSize = (shorterDimension * 0.36f).coerceIn(136.dp, 200.dp)
        val entranceOffsetPx = with(density) { (maxHeight * 0.35f).toPx() }
        val navBottomInsets = WindowInsets.navigationBars
            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)

        InteractiveLoreEmblem(
            emblemSize = emblemSize,
            animateLogoEntry = animateLogoEntry,
            entryOffsetPx = entranceOffsetPx,
            contentDescriptionText = emblemDescription,
            onEmblemEntryConsumed = onEmblemEntryConsumed,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(navBottomInsets)
                .padding(bottom = BrowserBottomBarHeight * 0.5f),
        )
    }
}

@Composable
private fun AtmosphericSystemBarsEffect() {
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(view) {
        val window = context.findActivityOrNull()?.window
        if (window == null) {
            onDispose {}
        } else {
            val insetsController = WindowCompat.getInsetsController(window, view)
            val originalLightStatusBars = insetsController.isAppearanceLightStatusBars
            val originalLightNavBars = insetsController.isAppearanceLightNavigationBars
            insetsController.isAppearanceLightStatusBars = false
            insetsController.isAppearanceLightNavigationBars = false

            onDispose {
                insetsController.isAppearanceLightStatusBars = originalLightStatusBars
                insetsController.isAppearanceLightNavigationBars = originalLightNavBars
            }
        }
    }
}

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}

@ThemePreviews
@Composable
private fun NoOpenTabsScreenPreview() {
    LoreTheme {
        NoOpenTabsScreen(animateLogoEntry = false)
    }
}

@ThemePreviews
@Composable
private fun NoOpenTabsScreenWithBottomChromePreview() {
    LoreTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            NoOpenTabsScreen(animateLogoEntry = false)
            PersistentBrowserBottomChrome(
                state = BrowserChromeVisibilityState(
                    isVisible = true,
                    hasOpenTabs = false,
                    isTabSwitcherOpen = false,
                    isPrivate = false,
                    activeTabCount = 0,
                ),
                onOpenTabs = {},
                onOpenNewTabSearch = {},
                onOpenPageOptions = {},
                onOpenSettings = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@DevicePreviews
@Composable
private fun NoOpenTabsScreenDevicePreview() {
    LoreTheme {
        NoOpenTabsScreen(animateLogoEntry = false)
    }
}
