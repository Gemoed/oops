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
package com.common.lore

import android.app.Application
import android.content.Intent
import android.net.Uri
import com.common.lore.core.browser.BrowserController
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.data.browser.TabSessionSynchronizer
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ActiveTabProgressState
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserTabsSnapshot
import com.common.lore.core.model.browser.PersistedTab
import com.common.lore.core.model.browser.VisitedPageEvent
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.core.model.data.UserData
import com.common.lore.feature.browser.api.PostSplashEntryMode
import com.common.lore.ui.resolveColdLaunchEntryMode
import com.common.lore.util.ExternalIntentHandler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MainActivityIntentTest {

    @Test
    fun `handleViewIntent awaits restoration and opens external url in new active normal tab`() = runTest {
        val events = mutableListOf<String>()
        val synchronizer = object : TabSessionSynchronizer {
            override val isRestored: StateFlow<Boolean> = MutableStateFlow(false)
            override suspend fun ensureRestored() {
                events += "restored"
            }
            override fun startObserving() = Unit
            override fun onAppBackgrounded() = Unit
            override fun onTrimMemory(level: Int) = Unit
        }
        val controller = FakeIntentBrowserController(events)

        val handled = ExternalIntentHandler.handleViewIntent(
            intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/article")),
            tabSessionSynchronizer = synchronizer,
            browserController = controller,
        )

        assertTrue(handled)
        assertEquals(
            listOf("restored", "openNewTab:https://example.com/article:select=true:private=false"),
            events,
        )
    }

    @Test
    fun `handleViewIntent ignores invalid intent without restoring or opening tabs`() = runTest {
        val events = mutableListOf<String>()
        val synchronizer = object : TabSessionSynchronizer {
            override val isRestored: StateFlow<Boolean> = MutableStateFlow(false)
            override suspend fun ensureRestored() {
                events += "restored"
            }
            override fun startObserving() = Unit
            override fun onAppBackgrounded() = Unit
            override fun onTrimMemory(level: Int) = Unit
        }
        val controller = FakeIntentBrowserController(events)

        val handled = ExternalIntentHandler.handleViewIntent(
            intent = Intent(Intent.ACTION_VIEW, Uri.parse("content://invalid/path")),
            tabSessionSynchronizer = synchronizer,
            browserController = controller,
        )

        assertFalse(handled)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `resolveColdLaunchEntryMode honors autoOpenKeyboard, external ACTION_VIEW bypass, and single-shot guard`() {
        assertEquals(
            PostSplashEntryMode.AUTO_OPEN_SEARCH,
            resolveColdLaunchEntryMode(
                hasConsumedColdLaunch = false,
                hasExternalViewIntentOnLaunch = false,
                startupUserData = UserData(autoOpenKeyboardOnLaunch = true),
            ),
        )
        assertEquals(
            PostSplashEntryMode.DIRECT_LANDING,
            resolveColdLaunchEntryMode(
                hasConsumedColdLaunch = false,
                hasExternalViewIntentOnLaunch = true,
                startupUserData = UserData(autoOpenKeyboardOnLaunch = true),
            ),
        )
        assertEquals(
            PostSplashEntryMode.DIRECT_LANDING,
            resolveColdLaunchEntryMode(
                hasConsumedColdLaunch = false,
                hasExternalViewIntentOnLaunch = false,
                startupUserData = UserData(autoOpenKeyboardOnLaunch = false),
            ),
        )
        assertEquals(
            null,
            resolveColdLaunchEntryMode(
                hasConsumedColdLaunch = true,
                hasExternalViewIntentOnLaunch = false,
                startupUserData = UserData(autoOpenKeyboardOnLaunch = true),
            ),
        )
    }

    private class FakeIntentBrowserController(
        private val events: MutableList<String>,
    ) : BrowserController {
        override val activeProgressState: StateFlow<ActiveTabProgressState> =
            MutableStateFlow(ActiveTabProgressState())
        override val activeNavigationState: StateFlow<ActiveTabNavigationState> =
            MutableStateFlow(ActiveTabNavigationState())
        override val surfaceHost: BrowserSurfaceHost = object : BrowserSurfaceHost {
            override fun attachView(view: android.view.View, selectedTabId: String?) = Unit
        }
        override val tabsState: StateFlow<BrowserTabsSnapshot> = MutableStateFlow(BrowserTabsSnapshot())
        override val persistedSnapshot: Flow<List<PersistedTab>> = emptyFlow()
        override val visitedPages: Flow<VisitedPageEvent> = emptyFlow()
        override val interactionRequest: StateFlow<BrowserInteractionRequest?> = MutableStateFlow(null)
        override val externalUriEvents: Flow<BrowserExternalUriEvent> = emptyFlow()
        override val userMessages: Flow<String> = emptyFlow()

        override fun openNewTab(
            url: String?,
            parentTabId: String?,
            select: Boolean,
            isPrivate: Boolean,
        ): String {
            events += "openNewTab:$url:select=$select:private=$isPrivate"
            return "external-tab"
        }

        override fun loadUrl(url: String) = Unit
        override fun reload() = Unit
        override fun stopLoading() = Unit
        override fun goBack() = Unit
        override fun goForward() = Unit
        override fun exitFullscreen() = Unit
        override fun setDesktopMode(enabled: Boolean) = Unit
        override suspend fun processBackPressed(): Boolean = false
        override fun openUrlInActiveOrNewTab(url: String) = Unit
        override fun selectTab(tabId: String) = Unit
        override fun closeTab(tabId: String, selectParentIfExists: Boolean): Boolean = false
        override fun closeTabs(tabIds: Set<String>): Int = 0
        override fun undoCloseTabs(): Boolean = false
        override fun purgeExpiredTabs(tabIds: Set<String>) = Unit
        override fun setTrackingProtectionLevel(level: TrackingProtectionLevel) = Unit
        override fun setHttpsOnlyMode(mode: com.common.lore.core.model.data.HttpsOnlyMode) = Unit
        override fun setDohSettings(
            level: com.common.lore.core.model.data.DohProtectionLevel,
            providerUri: String,
        ) = Unit
        override fun setGlobalPrivacyControlEnabled(enabled: Boolean) = Unit
        override fun setSitePermissionSettings(
            settings: com.common.lore.core.model.data.SitePermissionSettings,
        ) = Unit
        override fun allowHttpsOnlyBypassAndReload() = Unit
        override suspend fun clearEngineData(categories: Set<BrowsingDataCategory>): Result<Unit> = Result.success(Unit)
        override fun startFindInPage() = Unit
        override fun findInPage(query: String) = Unit
        override fun findNextInPage(forward: Boolean) = Unit
        override fun clearFindInPage() = Unit
        override fun trimMemory(level: Int) = Unit
        override fun flushActiveSessionState() = Unit
        override fun captureActiveThumbnail() = Unit
        override fun restorePersistedSnapshot(tabs: List<PersistedTab>) = Unit
        override fun currentPersistedSnapshot(): List<PersistedTab> = emptyList()
        override fun dismissScriptPrompt(requestId: String) = Unit
        override fun confirmScriptDialog(requestId: String, accepted: Boolean) = Unit
        override fun submitScriptPrompt(requestId: String, value: String?) = Unit
        override fun resolveFileUpload(requestId: String, uriStrings: List<String>) = Unit
        override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) = Unit
        override fun resolveSitePermission(requestId: String, allow: Boolean) = Unit
        override fun resolveDownload(requestId: String, confirmed: Boolean) = Unit
    }
}
