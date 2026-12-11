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
package com.common.lore.core.browser.di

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
import com.common.lore.core.browser.TabPreviewBitmapCache
import com.common.lore.core.browser.internal.controller.GeckoBrowserController
import com.common.lore.core.browser.internal.engine.AndroidLowMemoryStateProvider
import com.common.lore.core.browser.internal.engine.AndroidMainThreadDispatcher
import com.common.lore.core.browser.internal.engine.AndroidNetworkMeteredChecker
import com.common.lore.core.browser.internal.engine.EngineStorageGateway
import com.common.lore.core.browser.internal.engine.GeckoRuntimeManager
import com.common.lore.core.browser.internal.engine.GeckoStorageGateway
import com.common.lore.core.browser.internal.engine.LowMemoryStateProvider
import com.common.lore.core.browser.internal.engine.MainThreadDispatcher
import com.common.lore.core.browser.internal.engine.NetworkMeteredChecker
import com.common.lore.core.browser.internal.thumbnails.LruTabThumbnailCache
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import org.mozilla.geckoview.GeckoRuntime
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BrowserModule {

    @Binds
    @Singleton
    internal abstract fun bindBrowserController(
        impl: GeckoBrowserController,
    ): BrowserController

    @Binds
    @Singleton
    internal abstract fun bindBrowserNavigationController(
        impl: GeckoBrowserController,
    ): BrowserNavigationController

    @Binds
    @Singleton
    internal abstract fun bindBrowserTabController(
        impl: GeckoBrowserController,
    ): BrowserTabController

    @Binds
    @Singleton
    internal abstract fun bindBrowserPrivacyController(
        impl: GeckoBrowserController,
    ): BrowserPrivacyController

    @Binds
    @Singleton
    internal abstract fun bindSiteSecurityController(
        impl: GeckoBrowserController,
    ): SiteSecurityController

    @Binds
    @Singleton
    internal abstract fun bindFindInPageController(
        impl: GeckoBrowserController,
    ): FindInPageController

    @Binds
    @Singleton
    internal abstract fun bindBrowserInteractionController(
        impl: GeckoBrowserController,
    ): BrowserInteractionController

    @Binds
    @Singleton
    internal abstract fun bindBrowserSessionPersistenceBridge(
        impl: GeckoBrowserController,
    ): BrowserSessionPersistenceBridge

    @Binds
    @Singleton
    internal abstract fun bindMainThreadDispatcher(
        impl: AndroidMainThreadDispatcher,
    ): MainThreadDispatcher

    @Binds
    @Singleton
    internal abstract fun bindEngineStorageGateway(
        impl: GeckoStorageGateway,
    ): EngineStorageGateway

    @Binds
    @Singleton
    internal abstract fun bindNetworkMeteredChecker(
        impl: AndroidNetworkMeteredChecker,
    ): NetworkMeteredChecker

    @Binds
    @Singleton
    internal abstract fun bindLowMemoryStateProvider(
        impl: AndroidLowMemoryStateProvider,
    ): LowMemoryStateProvider

    @Binds
    @Singleton
    internal abstract fun bindBrowserThumbnailCache(
        impl: LruTabThumbnailCache,
    ): BrowserThumbnailCache

    companion object {
        @Provides
        @Singleton
        internal fun provideLruTabThumbnailCache(): LruTabThumbnailCache = TabPreviewBitmapCache.defaultInstance

        @Provides
        @Singleton
        internal fun provideBrowserSurfaceHost(
            controller: GeckoBrowserController,
        ): BrowserSurfaceHost = controller.surfaceHost

        @Provides
        @Singleton
        internal fun provideGeckoRuntime(
            runtimeManager: GeckoRuntimeManager,
        ): GeckoRuntime = runtimeManager.getOrCreateRuntimeSync()
    }
}
