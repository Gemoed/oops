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
package com.common.lore.feature.browser.impl

import com.common.lore.core.browser.BrowserController
import com.common.lore.core.domain.ResolveNavigationInputUseCase
import com.common.lore.core.model.browser.BrowserError
import com.common.lore.core.model.browser.BrowserErrorType
import com.common.lore.core.model.browser.BrowserExternalUriEvent
import com.common.lore.core.model.browser.BrowserInteractionRequest
import com.common.lore.core.model.browser.BrowserSessionState
import com.common.lore.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BrowserViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var controller: FakeBrowserController
    private lateinit var viewModel: BrowserViewModel

    @Before
    fun setup() {
        controller = FakeBrowserController()
        viewModel = BrowserViewModel(
            controller = controller,
            resolveNavigationInput = ResolveNavigationInputUseCase(),
        )
    }

    @Test
    fun `initial state is empty start`() = runTest {
        val active = assertIs<BrowserUiState.Active>(viewModel.uiState.value)
        assertTrue(active.isEmptyStart)
        assertEquals("", active.addressBarInput)
        assertFalse(active.isAddressBarEditing)
    }

    @Test
    fun `submitting bare domain normalizes to https and loads url`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onAddressFocusChanged(true)
        viewModel.onAddressInputChanged("example.org")
        viewModel.onSubmitAddress()

        assertEquals(listOf("https://example.org"), controller.loadedUrls)
        val updated = assertIs<BrowserUiState.Active>(viewModel.uiState.value)
        assertFalse(updated.isAddressBarEditing)
        assertEquals("https://example.org", updated.addressBarInput)
    }

    @Test
    fun `submitting search query navigates to google search`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onSubmitAddress("kotlin coroutines")

        assertEquals(
            listOf("https://www.google.com/search?q=kotlin%20coroutines"),
            controller.loadedUrls,
        )
    }

    @Test
    fun `editing input is preserved while focused and syncs on blur`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        controller.state.value = BrowserSessionState(currentUrl = "https://lore.test")
        assertEquals(
            "https://lore.test",
            assertIs<BrowserUiState.Active>(viewModel.uiState.value).addressBarInput,
        )

        viewModel.onAddressFocusChanged(true)
        viewModel.onAddressInputChanged("draft")
        controller.state.value = BrowserSessionState(currentUrl = "https://changed.test")
        val whileEditing = assertIs<BrowserUiState.Active>(viewModel.uiState.value)
        assertEquals("draft", whileEditing.addressBarInput)

        viewModel.onAddressFocusChanged(false)
        val afterBlur = assertIs<BrowserUiState.Active>(viewModel.uiState.value)
        assertEquals("https://changed.test", afterBlur.addressBarInput)
    }

    @Test
    fun `reloadOrStop dispatches stop when loading and reload when idle`() {
        controller.state.value = BrowserSessionState(isLoading = true)
        viewModel.onReloadOrStop()
        assertEquals(1, controller.stopCount)
        assertEquals(0, controller.reloadCount)

        controller.state.value = BrowserSessionState(isLoading = false)
        viewModel.onReloadOrStop()
        assertEquals(1, controller.reloadCount)
    }

    @Test
    fun `retryLoad invokes controller reload and back forward delegate`() {
        controller.state.value = BrowserSessionState(
            error = BrowserError("https://example.org", BrowserErrorType.OFFLINE),
        )
        viewModel.onRetryLoad()
        viewModel.onGoBack()
        viewModel.onGoForward()

        assertEquals(1, controller.reloadCount)
        assertEquals(1, controller.goBackCount)
        assertEquals(1, controller.goForwardCount)
    }

    private class FakeBrowserController : BrowserController {
        val state = MutableStateFlow(BrowserSessionState())
        override val sessionState: StateFlow<BrowserSessionState> = state.asStateFlow()

        private val _interactionRequest = MutableStateFlow<BrowserInteractionRequest?>(null)
        override val interactionRequest: StateFlow<BrowserInteractionRequest?> = _interactionRequest.asStateFlow()

        private val _externalUriEvents = MutableSharedFlow<BrowserExternalUriEvent>()
        override val externalUriEvents: Flow<BrowserExternalUriEvent> = _externalUriEvents.asSharedFlow()

        private val _userMessages = MutableSharedFlow<String>()
        override val userMessages: Flow<String> = _userMessages.asSharedFlow()

        val loadedUrls = mutableListOf<String>()
        var reloadCount = 0
        var stopCount = 0
        var goBackCount = 0
        var goForwardCount = 0

        override fun loadUrl(url: String) {
            loadedUrls += url
            state.update { it.copy(currentUrl = url, error = null) }
        }

        override fun reload() {
            reloadCount++
        }

        override fun stopLoading() {
            stopCount++
        }

        override fun goBack() {
            goBackCount++
        }

        override fun goForward() {
            goForwardCount++
        }

        override fun exitFullscreen() = Unit
        override suspend fun processBackPressed(): Boolean = false
        override fun dismissScriptPrompt(requestId: String) = Unit
        override fun confirmScriptDialog(requestId: String, accepted: Boolean) = Unit
        override fun submitScriptPrompt(requestId: String, value: String?) = Unit
        override fun resolveFileUpload(requestId: String, uriStrings: List<String>) = Unit
        override fun resolveOsPermission(requestId: String, grants: Map<String, Boolean>) = Unit
        override fun resolveSitePermission(requestId: String, allow: Boolean) = Unit
        override fun resolveDownload(requestId: String, confirmed: Boolean) = Unit
    }
}
