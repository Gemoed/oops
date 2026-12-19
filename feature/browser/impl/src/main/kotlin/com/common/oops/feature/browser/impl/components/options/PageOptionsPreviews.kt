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
package com.common.oops.feature.browser.impl.components.options

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.model.browser.ConnectionSecurityState
import com.common.oops.core.model.browser.CookieBannerPageStatus
import com.common.oops.core.model.browser.SiteSecurityInfo
import com.common.oops.core.ui.OopsPreviewParameterData
import com.common.oops.feature.browser.impl.SearchSheetState
import com.common.oops.feature.browser.impl.SearchSheetTarget
import com.common.oops.feature.browser.impl.components.PageOptionsBottomSheet
import com.common.oops.feature.browser.impl.components.security.SiteSettingsUiState
import kotlinx.coroutines.flow.MutableStateFlow

internal data class PageOptionsPreviewData(
    val session: ActiveTabNavigationState,
    val hasActivePage: Boolean,
    val isCurrentPageBookmarked: Boolean,
    val isLoading: Boolean = false,
    val editSheetState: SearchSheetState? = null,
    val siteSettingsState: SiteSettingsUiState? = null,
    val isSiteSettingsOpen: Boolean = false,
)

internal class PageOptionsPreviewParameterProvider : PreviewParameterProvider<PageOptionsPreviewData> {
    override val values: Sequence<PageOptionsPreviewData> = sequenceOf(
        PageOptionsPreviewData(
            session = ActiveTabNavigationState(
                url = "https://developer.android.com/jetpack/compose",
                title = "Jetpack Compose",
                canGoBack = true,
                canGoForward = false,
                isSecure = true,
                isDesktopMode = false,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = false,
            siteSettingsState = SiteSettingsUiState(
                pageTitle = "Jetpack Compose",
                pageUrl = "https://developer.android.com/jetpack/compose",
                faviconUrl = null,
                securityInfo = SiteSecurityInfo(
                    origin = "https://developer.android.com",
                    host = "developer.android.com",
                    baseDomain = "developer.android.com",
                    securityState = ConnectionSecurityState.SECURE_VERIFIED,
                    blockedTrackerCount = 31,
                    cookieBannerStatus = CookieBannerPageStatus.NONE,
                ),
                isBlockAdsEnabled = true,
                isGlobalAdBlockEnabled = true,
                isForceDarkThemeEnabled = false,
            ),
        ),
        PageOptionsPreviewData(
            session = ActiveTabNavigationState(
                url = "https://kotlinlang.org/docs/home.html",
                title = "Kotlin Docs",
                canGoBack = true,
                canGoForward = true,
                isSecure = true,
                isDesktopMode = true,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = true,
        ),
        PageOptionsPreviewData(
            session = ActiveTabNavigationState(
                url = "https://example.org",
                title = "Loading...",
                canGoBack = false,
                canGoForward = false,
                isSecure = true,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = false,
            isLoading = true,
        ),
        PageOptionsPreviewData(
            session = ActiveTabNavigationState(),
            hasActivePage = false,
            isCurrentPageBookmarked = false,
        ),
        PageOptionsPreviewData(
            session = ActiveTabNavigationState(
                url = "https://developer.android.com/jetpack/compose",
                title = "Jetpack Compose",
                canGoBack = true,
                canGoForward = false,
                isSecure = true,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = false,
            editSheetState = SearchSheetState(
                target = SearchSheetTarget.EDIT_CURRENT_TAB,
                query = "https://developer.android.com/jetpack/compose",
                isPrivate = false,
                canTogglePrivate = false,
                historyItems = OopsPreviewParameterData.sampleHistoryEntries,
                directNavigationUrl = "https://developer.android.com/jetpack/compose",
                searchEngineName = "Google",
            ),
        ),
        PageOptionsPreviewData(
            session = ActiveTabNavigationState(
                url = "https://duckduckgo.com",
                title = "DuckDuckGo",
                canGoBack = true,
                canGoForward = false,
                isSecure = true,
                isPrivate = true,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = false,
        ),
        PageOptionsPreviewData(
            session = ActiveTabNavigationState(
                url = "https://kotlinlang.org/docs/home.html",
                title = "Kotlin Docs",
                canGoBack = true,
                canGoForward = false,
                isSecure = true,
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = false,
            siteSettingsState = SiteSettingsUiState(
                pageTitle = "Kotlin Docs",
                pageUrl = "https://kotlinlang.org/docs/home.html",
                faviconUrl = null,
                securityInfo = SiteSecurityInfo(
                    origin = "https://kotlinlang.org",
                    host = "kotlinlang.org",
                    baseDomain = "kotlinlang.org",
                    securityState = ConnectionSecurityState.SECURE_VERIFIED,
                    certificateIssuer = "Let's Encrypt",
                    blockedTrackerCount = 4,
                    cookieBannerStatus = CookieBannerPageStatus.HANDLED,
                ),
                isBlockAdsEnabled = true,
                isGlobalAdBlockEnabled = true,
                isForceDarkThemeEnabled = false,
            ),
            isSiteSettingsOpen = true,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@ThemePreviews
@Composable
private fun PageOptionsBottomSheetPreview(
    @PreviewParameter(PageOptionsPreviewParameterProvider::class)
    data: PageOptionsPreviewData,
) {
    OopsTheme {
        val previewProgressState = remember(data.isLoading) {
            MutableStateFlow(ActiveTabProgressState(isLoading = data.isLoading))
        }
        PageOptionsBottomSheet(
            session = data.session,
            progressStateFlow = previewProgressState,
            hasActivePage = data.hasActivePage,
            isCurrentPageBookmarked = data.isCurrentPageBookmarked,
            onDismiss = {},
            onGoBack = {},
            onGoForward = {},
            onEditCurrentUrl = {},
            onCopyLink = {},
            onReloadOrStop = {},
            onToggleBookmark = {},
            onFindInPage = {},
            onShareLink = {},
            onToggleDesktopMode = {},
            onNewPrivateTab = {},
            onOpenHistory = {},
            onOpenBookmarks = {},
            onOpenDownloads = {},
            onOpenSettings = {},
            editSheetState = data.editSheetState,
            isSiteSettingsOpen = data.isSiteSettingsOpen,
            siteSettingsState = data.siteSettingsState,
        )
    }
}
