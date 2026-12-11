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
package com.common.lore.core.browser.testing

import com.common.lore.core.browser.BrowserController
import com.common.lore.core.browser.BrowserInteractionController
import com.common.lore.core.browser.BrowserNavigationController
import com.common.lore.core.browser.BrowserPrivacyController
import com.common.lore.core.browser.BrowserSessionPersistenceBridge
import com.common.lore.core.browser.BrowserSurfaceHost
import com.common.lore.core.browser.BrowserTabController
import com.common.lore.core.browser.BrowserThumbnailCache
import com.common.lore.core.browser.FindInPageController
import com.common.lore.core.browser.SiteSecurityController
import com.common.lore.core.browser.di.BrowserModule
import dagger.Binds
import dagger.Module
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn

@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [BrowserModule::class],
)
internal abstract class TestBrowserModule {
    @Binds
    abstract fun bindBrowserController(impl: FakeBrowserController): BrowserController

    @Binds
    abstract fun bindBrowserSurfaceHost(impl: FakeBrowserSurfaceHost): BrowserSurfaceHost

    @Binds
    abstract fun bindBrowserNavigationController(impl: FakeBrowserController): BrowserNavigationController

    @Binds
    abstract fun bindBrowserTabController(impl: FakeBrowserController): BrowserTabController

    @Binds
    abstract fun bindBrowserPrivacyController(impl: FakeBrowserController): BrowserPrivacyController

    @Binds
    abstract fun bindSiteSecurityController(impl: FakeBrowserController): SiteSecurityController

    @Binds
    abstract fun bindFindInPageController(impl: FakeBrowserController): FindInPageController

    @Binds
    abstract fun bindBrowserInteractionController(impl: FakeBrowserController): BrowserInteractionController

    @Binds
    abstract fun bindBrowserSessionPersistenceBridge(impl: FakeBrowserController): BrowserSessionPersistenceBridge

    @Binds
    abstract fun bindBrowserThumbnailCache(impl: FakeTabThumbnailCache): BrowserThumbnailCache
}
