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
package com.common.lore.core.data.di

import com.common.lore.core.data.browser.BrowserBrowsingDataCleanupPort
import com.common.lore.core.data.browser.BrowserTranslationsPort
import com.common.lore.core.data.browser.BrowsingDataCleanupPort
import com.common.lore.core.data.browser.DefaultTabSessionSynchronizer
import com.common.lore.core.data.browser.GeckoBrowserTranslationsPort
import com.common.lore.core.data.browser.TabSessionSynchronizer
import com.common.lore.core.data.downloads.DownloadRepository
import com.common.lore.core.data.downloads.DownloadRepositoryImpl
import com.common.lore.core.data.downloads.DownloadTransferPort
import com.common.lore.core.data.extensions.ExtensionUpdateScheduler
import com.common.lore.core.data.platform.AndroidDefaultBrowserStatusChecker
import com.common.lore.core.data.platform.DefaultBrowserStatusChecker
import com.common.lore.core.data.repository.AndroidClipboardRepository
import com.common.lore.core.data.repository.BangRepository
import com.common.lore.core.data.repository.BookmarkRepository
import com.common.lore.core.data.repository.ClipboardRepository
import com.common.lore.core.data.repository.DefaultExtensionRepository
import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.data.repository.NetworkSearchSuggestionsRepository
import com.common.lore.core.data.repository.OfflineFirstBangRepository
import com.common.lore.core.data.repository.OfflineFirstBookmarkRepository
import com.common.lore.core.data.repository.OfflineFirstHistoryRepository
import com.common.lore.core.data.repository.OfflineFirstRecentSearchRepository
import com.common.lore.core.data.repository.OfflineFirstTabRepository
import com.common.lore.core.data.repository.OfflineFirstUserDataRepository
import com.common.lore.core.data.repository.RecentSearchRepository
import com.common.lore.core.data.repository.SearchSuggestionsRepository
import com.common.lore.core.data.repository.TabRepository
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.data.util.ConnectivityManagerNetworkMonitor
import com.common.lore.core.data.util.NetworkMonitor
import dagger.Binds
import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds
    internal abstract fun bindsUserDataRepository(
        userDataRepository: OfflineFirstUserDataRepository,
    ): UserDataRepository

    @Binds
    internal abstract fun bindsNetworkMonitor(
        networkMonitor: ConnectivityManagerNetworkMonitor,
    ): NetworkMonitor

    @Binds
    internal abstract fun bindsTabRepository(
        tabRepository: OfflineFirstTabRepository,
    ): TabRepository

    @Binds
    internal abstract fun bindsHistoryRepository(
        historyRepository: OfflineFirstHistoryRepository,
    ): HistoryRepository

    @Binds
    internal abstract fun bindsRecentSearchRepository(
        recentSearchRepository: OfflineFirstRecentSearchRepository,
    ): RecentSearchRepository

    @Binds
    internal abstract fun bindsBookmarkRepository(
        bookmarkRepository: OfflineFirstBookmarkRepository,
    ): BookmarkRepository

    @Binds
    internal abstract fun bindsClipboardRepository(
        clipboardRepository: AndroidClipboardRepository,
    ): ClipboardRepository

    @Binds
    internal abstract fun bindsTabSessionSynchronizer(
        tabSessionSynchronizer: DefaultTabSessionSynchronizer,
    ): TabSessionSynchronizer

    @Binds
    internal abstract fun bindsSearchSuggestionsRepository(
        searchSuggestionsRepository: NetworkSearchSuggestionsRepository,
    ): SearchSuggestionsRepository

    @Binds
    internal abstract fun bindsBrowsingDataCleanupPort(
        browsingDataCleanupPort: BrowserBrowsingDataCleanupPort,
    ): BrowsingDataCleanupPort

    @Binds
    internal abstract fun bindsBrowserTranslationsPort(
        browserTranslationsPort: GeckoBrowserTranslationsPort,
    ): BrowserTranslationsPort

    @Binds
    internal abstract fun bindsExtensionRepository(
        extensionRepository: DefaultExtensionRepository,
    ): ExtensionRepository

    @BindsOptionalOf
    internal abstract fun optionalExtensionUpdateScheduler(): ExtensionUpdateScheduler

    @Binds
    internal abstract fun bindsDownloadRepository(
        downloadRepository: DownloadRepositoryImpl,
    ): DownloadRepository

    @BindsOptionalOf
    internal abstract fun optionalDownloadTransferPort(): DownloadTransferPort

    @Binds
    internal abstract fun bindsDefaultBrowserStatusChecker(
        impl: AndroidDefaultBrowserStatusChecker,
    ): DefaultBrowserStatusChecker

    @Binds
    internal abstract fun bindsBangRepository(
        impl: OfflineFirstBangRepository,
    ): BangRepository
}
