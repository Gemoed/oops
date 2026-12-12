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
package com.common.oops.feature.settings.impl.tabslinks

import com.common.oops.core.data.test.repository.TestUserDataRepository
import com.common.oops.core.model.data.AutoArchiveDuration
import com.common.oops.core.model.data.OpenLinksInAppsMode
import com.common.oops.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals

class TabsAndLinksViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    @Test
    fun `auto archive duration and open links in apps mode persist`() = runTest {
        val repository = TestUserDataRepository()
        val viewModel = TabsAndLinksViewModel(repository)

        viewModel.onSelectAutoArchiveDuration(AutoArchiveDuration.DAYS_7)
        viewModel.onSelectOpenLinksInAppsMode(OpenLinksInAppsMode.ALWAYS)

        val updated = repository.userData.first()
        assertEquals(AutoArchiveDuration.DAYS_7, updated.autoArchiveDuration)
        assertEquals(OpenLinksInAppsMode.ALWAYS, updated.openLinksInAppsMode)
    }
}
