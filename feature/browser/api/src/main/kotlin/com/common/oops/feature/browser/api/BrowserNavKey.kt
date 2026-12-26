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
package com.common.oops.feature.browser.api

import androidx.navigation3.runtime.NavKey
import com.common.oops.core.navigation.Navigator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.Serializable

/**
 * Default height in dp of the persistent bottom browser bar for snackbar inset clearance.
 */
const val BROWSER_BOTTOM_BAR_HEIGHT_DP = 64

/**
 * Navigation 3 destination key for the single-session browser screen.
 */
@Serializable
data object BrowserNavKey : NavKey

/**
 * Navigates to the single-session browser destination.
 */
fun Navigator.navigateToBrowser() = navigate(BrowserNavKey)

/**
 * Post-splash atmospheric entry transition mode selected on cold launch.
 */
enum class PostSplashEntryMode {
    NONE,
    AUTO_OPEN_SEARCH,
    DIRECT_LANDING,
}

/**
 * Narrow UI bridge contract allowing `:app` to observe persistent browser chrome visibility flags
 * and trigger one-shot cold-launch/external-intent search sheet actions without depending on
 * `:feature:browser:impl` ViewModels or UI state classes.
 */
interface BrowserChromeBridge {
    val isFullscreen: Flow<Boolean>
    val scrollToHideToolbarEnabled: Flow<Boolean>
    val isSearchSheetOpen: Flow<Boolean>
    val isPageOptionsOpen: Flow<Boolean>
        get() = flowOf(false)
    val isSearchCommitActive: Flow<Boolean>
    val hasOpenTabs: Flow<Boolean>
    val isPrivateSheetOpen: Flow<Boolean>
        get() = flowOf(false)
    val hasPrivateTabs: Flow<Boolean>
        get() = flowOf(false)
    val isActiveTabPrivate: Flow<Boolean>
        get() = flowOf(false)
    val hasOpenTabsNow: Boolean
    val hasRestoredPageNow: Boolean
        get() = false
    val isSearchCommitActiveNow: Boolean
    val isPrivateSheetOpenNow: Boolean
        get() = false
    val isActiveTabPrivateNow: Boolean
        get() = false
    val hasPrivateTabsNow: Boolean
        get() = false

    fun prepareColdLaunchSearchSheetIfNeeded(shouldAutoOpen: Boolean)

    fun dismissSearchSheet()
}
