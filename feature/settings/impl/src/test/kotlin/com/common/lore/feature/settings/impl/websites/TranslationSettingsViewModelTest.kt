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
package com.common.lore.feature.settings.impl.websites

import app.cash.turbine.test
import com.common.lore.core.data.browser.BrowserTranslationsPort
import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.model.browser.LanguageModelInfo
import com.common.lore.core.model.browser.LanguageModelStatus
import com.common.lore.core.model.browser.LanguagePolicy
import com.common.lore.core.model.browser.TranslationLanguage
import com.common.lore.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TranslationSettingsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    @Test
    fun `unsupported engine skips model queries and reports unsupported state`() = runTest {
        val repository = TestUserDataRepository()
        val port = FakeTranslationsPort(supported = false)
        val viewModel = TranslationSettingsViewModel(repository, port)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isEngineLoading)
        assertFalse(state.isSupported)
        assertEquals(0, port.modelQueryCount)
        assertEquals(0, port.sitesQueryCount)
        assertEquals(0, port.policiesQueryCount)
    }

    @Test
    fun `supported engine loads models, sites, policies concurrently and emits errors on failure`() = runTest {
        val repository = TestUserDataRepository()
        val port = FakeTranslationsPort(
            supported = true,
            manageResult = Result.failure(IllegalStateException("Network error")),
        )
        val viewModel = TranslationSettingsViewModel(repository, port)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isEngineLoading)
        assertTrue(state.isSupported)
        assertEquals(1, state.languageModels.size)
        assertEquals(listOf("https://example.org"), state.neverTranslateSites)

        viewModel.events.test {
            viewModel.onManageLanguageModel("es", download = true)
            val event = assertIs<TranslationSettingsEvent.ShowError>(awaitItem())
            assertEquals("Network error", event.message)
        }
    }

    private class FakeTranslationsPort(
        private val supported: Boolean,
        private val manageResult: Result<Unit> = Result.success(Unit),
    ) : BrowserTranslationsPort {
        var modelQueryCount = 0
        var sitesQueryCount = 0
        var policiesQueryCount = 0

        override suspend fun isSupported(): Boolean = supported

        override suspend fun getSupportedLanguages(): Pair<List<TranslationLanguage>, List<TranslationLanguage>> = emptyList<TranslationLanguage>() to emptyList()

        override suspend fun getLanguageModelStates(): List<LanguageModelInfo> {
            modelQueryCount++
            delay(10)
            return listOf(
                LanguageModelInfo(
                    language = TranslationLanguage("es", "Spanish"),
                    status = LanguageModelStatus.DOWNLOADED,
                    sizeBytes = 1024L,
                ),
            )
        }

        override suspend fun manageLanguageModel(languageCode: String, download: Boolean): Result<Unit> = manageResult

        override suspend fun getLanguagePolicies(): Map<String, LanguagePolicy> {
            policiesQueryCount++
            delay(10)
            return emptyMap()
        }

        override suspend fun setLanguagePolicy(languageCode: String, policy: LanguagePolicy): Result<Unit> = Result.success(Unit)

        override suspend fun getNeverTranslateSites(): List<String> {
            sitesQueryCount++
            delay(10)
            return listOf("https://example.org")
        }

        override suspend fun setNeverTranslateSite(origin: String, neverTranslate: Boolean): Result<Unit> = Result.success(Unit)
    }
}
