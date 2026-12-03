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

import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.model.data.AutoplayPolicy
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.GlobalPermissionPolicy
import com.common.lore.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals

class WebsitesSettingsViewModelTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    @Test
    fun `autoplay and site permission policies persist`() = runTest {
        val repository = TestUserDataRepository()
        val viewModel = WebsitesSettingsViewModel(repository)

        viewModel.onSelectAutoplayPolicy(AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO)
        viewModel.onSelectSitePermissionPolicy(
            ConfigurableSitePermission.LOCATION,
            GlobalPermissionPolicy.BLOCKED,
        )
        viewModel.onSelectSitePermissionPolicy(
            ConfigurableSitePermission.LOCAL_NETWORK_DEVICES,
            GlobalPermissionPolicy.BLOCKED,
        )

        val updated = repository.userData.first()
        assertEquals(AutoplayPolicy.BLOCK_AUDIO_AND_VIDEO, updated.sitePermissions.autoplay)
        assertEquals(GlobalPermissionPolicy.BLOCKED, updated.sitePermissions.location)
        assertEquals(GlobalPermissionPolicy.BLOCKED, updated.sitePermissions.localNetworkDevices)
    }
}
