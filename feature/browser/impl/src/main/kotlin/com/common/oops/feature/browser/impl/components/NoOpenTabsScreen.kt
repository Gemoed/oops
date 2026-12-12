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
package com.common.oops.feature.browser.impl.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.ui.DevicePreviews
import com.common.oops.core.ui.OopsNoOpenTabsStage
import com.common.oops.feature.browser.impl.R
import com.common.oops.feature.browser.impl.components.chrome.PersistentBrowserBottomChrome

/**
 * Full-bleed dark atmospheric screen displayed whenever Oops has zero open tabs.
 *
 * Spans edge-to-edge behind status and navigation bars, forces light system-bar icons while
 * active, and hosts [OopsNoOpenTabsStage] centered above bottom chrome clearance.
 */
@Composable
internal fun NoOpenTabsScreen(
    animateLogoEntry: Boolean,
    modifier: Modifier = Modifier,
    onEmblemEntryConsumed: () -> Unit = {},
) {
    OopsNoOpenTabsStage(
        animateLogoEntry = animateLogoEntry,
        emblemContentDescription = stringResource(R.string.feature_browser_impl_oops_emblem_description),
        bottomChromeClearance = BrowserBottomBarHeight * 0.5f,
        onEmblemEntryConsumed = onEmblemEntryConsumed,
        modifier = modifier,
    )
}

@ThemePreviews
@Composable
private fun NoOpenTabsScreenPreview() {
    OopsTheme {
        NoOpenTabsScreen(animateLogoEntry = false)
    }
}

@ThemePreviews
@Composable
private fun NoOpenTabsScreenWithBottomChromePreview() {
    OopsTheme {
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
                onEditCurrentUrl = {},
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
    OopsTheme {
        NoOpenTabsScreen(animateLogoEntry = false)
    }
}
