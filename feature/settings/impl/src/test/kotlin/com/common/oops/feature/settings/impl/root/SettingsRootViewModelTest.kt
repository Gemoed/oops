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
package com.common.oops.feature.settings.impl.root

import android.content.Intent
import com.common.oops.core.data.platform.DefaultBrowserStatusChecker
import com.common.oops.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsRootViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    @Test
    fun `uiState emits immediately on construction without blocking on default browser IPC`() = runTest {
        val pausedIoDispatcher = StandardTestDispatcher(testScheduler)
        var ipcCallCount = 0
        val countingChecker = object : DefaultBrowserStatusChecker {
            override fun isDefaultBrowser(): Boolean {
                ipcCallCount++
                return true
            }

            override fun supportsDynamicColor(): Boolean = true
            override fun createRequestDefaultBrowserIntent(allowRolePrompt: Boolean): Intent = Intent()
        }

        val viewModel = SettingsRootViewModel(
            defaultBrowserChecker = countingChecker,
            ioDispatcher = pausedIoDispatcher,
        )

        assertFalse(viewModel.uiState.value.isDefaultBrowser)
        assertTrue(viewModel.uiState.value.supportsDynamicColor)
        assertEquals(0, ipcCallCount)

        pausedIoDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isDefaultBrowser)
        assertEquals(1, ipcCallCount)
    }

    @Test
    fun `onRefreshDefaultBrowserStatus reflects updated role check`() = runTest {
        var isDefault = false
        val checker = object : DefaultBrowserStatusChecker {
            override fun isDefaultBrowser(): Boolean = isDefault
            override fun supportsDynamicColor(): Boolean = false
            override fun createRequestDefaultBrowserIntent(allowRolePrompt: Boolean): Intent = Intent()
        }
        val viewModel = SettingsRootViewModel(
            defaultBrowserChecker = checker,
            ioDispatcher = UnconfinedTestDispatcher(),
        )

        assertFalse(viewModel.uiState.value.isDefaultBrowser)
        isDefault = true
        viewModel.onRefreshDefaultBrowserStatus()
        assertTrue(viewModel.uiState.value.isDefaultBrowser)
    }
}
