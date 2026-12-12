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
package com.common.oops

import android.app.Application
import android.content.Intent
import android.net.Uri
import com.common.oops.core.browser.testing.FakeBrowserController
import com.common.oops.core.data.browser.TabSessionSynchronizer
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.core.model.browser.ActiveTabProgressState
import com.common.oops.core.model.browser.BrowserExternalUriEvent
import com.common.oops.core.model.browser.BrowserInteractionRequest
import com.common.oops.core.model.browser.BrowserTabsSnapshot
import com.common.oops.core.model.browser.PersistedTab
import com.common.oops.core.model.browser.VisitedPageEvent
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.core.model.data.TrackingProtectionLevel
import com.common.oops.core.model.data.UserData
import com.common.oops.feature.browser.api.PostSplashEntryMode
import com.common.oops.ui.resolveColdLaunchEntryMode
import com.common.oops.util.ExternalIntentHandler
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
        val controller = FakeBrowserController()

        val handled = ExternalIntentHandler.handleViewIntent(
            intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/article")),
            tabSessionSynchronizer = synchronizer,
            browserController = controller,
        )

        assertTrue(handled)
        events += controller.openedTabs.map {
            "openNewTab:${it.url}:select=${it.select}:private=${it.isPrivate}"
        }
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
        val controller = FakeBrowserController()

        val handled = ExternalIntentHandler.handleViewIntent(
            intent = Intent(Intent.ACTION_VIEW, Uri.parse("content://invalid/path")),
            tabSessionSynchronizer = synchronizer,
            browserController = controller,
        )

        assertFalse(handled)
        assertTrue(events.isEmpty())
        assertTrue(controller.openedTabs.isEmpty())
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
}
