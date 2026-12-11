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
package com.common.lore.di

import android.graphics.Bitmap
import com.common.lore.browser.BrowserBrowsingDataCleanupPort
import com.common.lore.browser.BrowserOpenUrlPort
import com.common.lore.browser.BrowserTabControlPort
import com.common.lore.core.browser.BrowserThumbnailCache
import com.common.lore.core.domain.port.BrowsingDataCleanupPort
import com.common.lore.core.domain.port.OpenUrlPort
import com.common.lore.core.domain.port.TabControlPort
import com.common.lore.core.ui.TabThumbnailCache
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class BrowserDomainPortsModule {
    @Binds
    abstract fun bindBrowsingDataCleanupPort(impl: BrowserBrowsingDataCleanupPort): BrowsingDataCleanupPort

    @Binds
    abstract fun bindOpenUrlPort(impl: BrowserOpenUrlPort): OpenUrlPort

    @Binds
    abstract fun bindTabControlPort(impl: BrowserTabControlPort): TabControlPort

    companion object {
        @Provides
        @Singleton
        fun provideTabThumbnailCache(
            delegate: BrowserThumbnailCache,
        ): TabThumbnailCache = object : TabThumbnailCache {
            override fun get(tabId: String?): Bitmap? = delegate.get(tabId)

            override fun observeThumbnail(tabId: String): StateFlow<Bitmap?> = delegate.observeThumbnail(tabId)

            override fun putPreallocated(tabId: String, bitmap: Bitmap) = delegate.putPreallocated(tabId, bitmap)

            override fun removeAll(tabIds: Collection<String>) = delegate.removeAll(tabIds)

            override suspend fun prewarmFromDisk(tabId: String, thumbnailPath: String?) = delegate.prewarmFromDisk(tabId, thumbnailPath)
        }
    }
}
