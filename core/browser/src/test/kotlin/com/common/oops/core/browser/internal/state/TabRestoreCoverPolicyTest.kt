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
package com.common.oops.core.browser.internal.state

import com.common.oops.core.browser.internal.navigation.BarHiddenMode
import com.common.oops.core.model.browser.NavigationTrigger
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TabRestoreCoverPolicyTest {
    private fun activateTabRestore(publisher: ActiveTabProgressPublisher, hasCachedPreview: Boolean) = publisher.onNavigationActivated(
        tabId = "restored-tab",
        trigger = NavigationTrigger.TabRestore,
        hasLiveRenderedSurface = false,
        hasEngineProgress = false,
        barHiddenMode = BarHiddenMode.ScrollHidden,
        isPrivate = false,
        hasCachedPreview = hasCachedPreview,
        isSelectedTab = { true },
    )

    @Test
    fun `tab restore allows cold start cover only when cached preview exists`() {
        val withPreview = ActiveTabProgressPublisher().apply {
            onTabSelected("restored-tab", defaultHasPaintedFirstFrame = false)
        }
        val state = activateTabRestore(withPreview, hasCachedPreview = true)
        assertTrue(state.allowColdStartCover)
        assertTrue(state.hasCachedPreview)
        assertFalse(withPreview.activeProgressState.value.hasPaintedFirstFrame)

        val withoutPreview = ActiveTabProgressPublisher().apply {
            onTabSelected("restored-tab", defaultHasPaintedFirstFrame = false)
        }
        val noPreviewState = activateTabRestore(withoutPreview, hasCachedPreview = false)
        assertFalse(noPreviewState.allowColdStartCover)
    }

    @Test
    fun `tab restore cover clears cleanly on first contentful paint`() {
        val publisher = ActiveTabProgressPublisher()
        publisher.onTabSelected("restored-tab", defaultHasPaintedFirstFrame = false)
        assertTrue(activateTabRestore(publisher, hasCachedPreview = true).allowColdStartCover)

        publisher.onFirstFramePainted("restored-tab") { true }
        val state = publisher.activeProgressState.value
        assertFalse(state.feedback.allowColdStartCover)
        assertTrue(state.hasPaintedFirstFrame)
    }

    @Test
    fun `tab restore cover clears on page stop and load error`() {
        val stopPublisher = ActiveTabProgressPublisher()
        stopPublisher.onTabSelected("restored-tab", defaultHasPaintedFirstFrame = false)
        activateTabRestore(stopPublisher, hasCachedPreview = true)
        stopPublisher.onPageStop(
            tabId = "restored-tab",
            success = true,
            hasRealPage = true,
            progressStop = 100,
        ) { true }
        assertFalse(stopPublisher.activeProgressState.value.feedback.allowColdStartCover)

        val errorPublisher = ActiveTabProgressPublisher()
        errorPublisher.onTabSelected("restored-tab", defaultHasPaintedFirstFrame = false)
        activateTabRestore(errorPublisher, hasCachedPreview = true)
        errorPublisher.onLoadError(tabId = "restored-tab") { true }
        assertFalse(errorPublisher.activeProgressState.value.feedback.allowColdStartCover)
    }

    @Test
    fun `tab restore cover clears on cancel and superseding navigation`() {
        val cancelPublisher = ActiveTabProgressPublisher()
        cancelPublisher.onTabSelected("restored-tab", defaultHasPaintedFirstFrame = false)
        activateTabRestore(cancelPublisher, hasCachedPreview = true)
        cancelPublisher.clearColdStartCover("restored-tab") { true }
        assertFalse(cancelPublisher.activeProgressState.value.feedback.allowColdStartCover)

        val supersededPublisher = ActiveTabProgressPublisher()
        supersededPublisher.onTabSelected("restored-tab", defaultHasPaintedFirstFrame = false)
        activateTabRestore(supersededPublisher, hasCachedPreview = true)
        supersededPublisher.onNavigationActivated(
            tabId = "restored-tab",
            trigger = NavigationTrigger.LinkTap,
            hasLiveRenderedSurface = false,
            hasEngineProgress = false,
            barHiddenMode = BarHiddenMode.ScrollHidden,
            isPrivate = false,
            isSelectedTab = { true },
        )
        assertFalse(supersededPublisher.activeProgressState.value.feedback.allowColdStartCover)
    }
}
