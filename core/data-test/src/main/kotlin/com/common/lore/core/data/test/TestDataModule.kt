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
package com.common.lore.core.data.test

import com.common.lore.core.data.browser.BrowserTranslationsPort
import com.common.lore.core.data.browser.BrowsingDataCleanupPort
import com.common.lore.core.data.browser.TabSessionSynchronizer
import com.common.lore.core.data.di.DataModule
import com.common.lore.core.data.downloads.DownloadRepository
import com.common.lore.core.data.platform.DefaultBrowserStatusChecker
import com.common.lore.core.data.repository.BangRepository
import com.common.lore.core.data.repository.BookmarkRepository
import com.common.lore.core.data.repository.ClipboardRepository
import com.common.lore.core.data.repository.ExtensionRepository
import com.common.lore.core.data.repository.HistoryRepository
import com.common.lore.core.data.repository.RecentSearchRepository
import com.common.lore.core.data.repository.SearchSuggestionsRepository
import com.common.lore.core.data.repository.TabRepository
import com.common.lore.core.data.repository.UserDataRepository
import com.common.lore.core.data.test.browser.TestBrowserTranslationsPort
import com.common.lore.core.data.test.browser.TestBrowsingDataCleanupPort
import com.common.lore.core.data.test.browser.TestTabSessionSynchronizer
import com.common.lore.core.data.test.platform.FakeDefaultBrowserStatusChecker
import com.common.lore.core.data.test.repository.FakeBangRepository
import com.common.lore.core.data.test.repository.FakeDownloadRepository
import com.common.lore.core.data.test.repository.FakeExtensionRepository
import com.common.lore.core.data.test.repository.TestBookmarkRepository
import com.common.lore.core.data.test.repository.TestClipboardRepository
import com.common.lore.core.data.test.repository.TestHistoryRepository
import com.common.lore.core.data.test.repository.TestRecentSearchRepository
import com.common.lore.core.data.test.repository.TestSearchSuggestionsRepository
import com.common.lore.core.data.test.repository.TestTabRepository
import com.common.lore.core.data.test.repository.TestUserDataRepository
import com.common.lore.core.data.test.util.TestNetworkMonitor
import com.common.lore.core.data.util.NetworkMonitor
import dagger.Binds
import dagger.Module
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn

@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [DataModule::class],
)
internal interface TestDataModule {
    @Binds
    fun bindsUserDataRepository(
        userDataRepository: TestUserDataRepository,
    ): UserDataRepository

    @Binds
    fun bindsNetworkMonitor(
        networkMonitor: TestNetworkMonitor,
    ): NetworkMonitor

    @Binds
    fun bindsTabRepository(
        tabRepository: TestTabRepository,
    ): TabRepository

    @Binds
    fun bindsHistoryRepository(
        historyRepository: TestHistoryRepository,
    ): HistoryRepository

    @Binds
    fun bindsRecentSearchRepository(
        recentSearchRepository: TestRecentSearchRepository,
    ): RecentSearchRepository

    @Binds
    fun bindsBookmarkRepository(
        bookmarkRepository: TestBookmarkRepository,
    ): BookmarkRepository

    @Binds
    fun bindsClipboardRepository(
        clipboardRepository: TestClipboardRepository,
    ): ClipboardRepository

    @Binds
    fun bindsTabSessionSynchronizer(
        tabSessionSynchronizer: TestTabSessionSynchronizer,
    ): TabSessionSynchronizer

    @Binds
    fun bindsSearchSuggestionsRepository(
        searchSuggestionsRepository: TestSearchSuggestionsRepository,
    ): SearchSuggestionsRepository

    @Binds
    fun bindsBrowsingDataCleanupPort(
        browsingDataCleanupPort: TestBrowsingDataCleanupPort,
    ): BrowsingDataCleanupPort

    @Binds
    fun bindsBrowserTranslationsPort(
        browserTranslationsPort: TestBrowserTranslationsPort,
    ): BrowserTranslationsPort

    @Binds
    fun bindsExtensionRepository(
        extensionRepository: FakeExtensionRepository,
    ): ExtensionRepository

    @Binds
    fun bindsDownloadRepository(
        downloadRepository: FakeDownloadRepository,
    ): DownloadRepository

    @Binds
    fun bindsDefaultBrowserStatusChecker(
        defaultBrowserStatusChecker: FakeDefaultBrowserStatusChecker,
    ): DefaultBrowserStatusChecker

    @Binds
    fun bindsBangRepository(
        bangRepository: FakeBangRepository,
    ): BangRepository
}
