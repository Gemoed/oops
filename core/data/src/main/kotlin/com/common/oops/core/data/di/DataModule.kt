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
package com.common.oops.core.data.di

import com.common.oops.core.data.downloads.DownloadRepository
import com.common.oops.core.data.downloads.DownloadRepositoryImpl
import com.common.oops.core.data.downloads.DownloadTransferPort
import com.common.oops.core.data.platform.AndroidDefaultBrowserStatusChecker
import com.common.oops.core.data.platform.DefaultBrowserStatusChecker
import com.common.oops.core.data.repository.AndroidClipboardRepository
import com.common.oops.core.data.repository.BangRepository
import com.common.oops.core.data.repository.BookmarkRepository
import com.common.oops.core.data.repository.ClipboardRepository
import com.common.oops.core.data.repository.HistoryRepository
import com.common.oops.core.data.repository.NetworkSearchSuggestionsRepository
import com.common.oops.core.data.repository.OfflineFirstBangRepository
import com.common.oops.core.data.repository.OfflineFirstBookmarkRepository
import com.common.oops.core.data.repository.OfflineFirstHistoryRepository
import com.common.oops.core.data.repository.OfflineFirstRecentSearchRepository
import com.common.oops.core.data.repository.OfflineFirstTabRepository
import com.common.oops.core.data.repository.OfflineFirstUserDataRepository
import com.common.oops.core.data.repository.RecentSearchRepository
import com.common.oops.core.data.repository.SearchSuggestionsRepository
import com.common.oops.core.data.repository.TabRepository
import com.common.oops.core.data.repository.UserDataRepository
import com.common.oops.core.data.telemetry.TelemetryRepository
import com.common.oops.core.data.telemetry.TelemetryRepositoryImpl
import com.common.oops.core.data.update.AppUpdateDownloadManager
import com.common.oops.core.data.update.AppUpdateInstaller
import com.common.oops.core.data.update.AppUpdateRepository
import com.common.oops.core.data.update.AppUpdateRepositoryImpl
import com.common.oops.core.data.update.AppUpdateVerifier
import com.common.oops.core.data.update.UpdateDownloadPort
import com.common.oops.core.data.update.UpdateInstallPort
import com.common.oops.core.data.update.UpdateVerifierPort
import com.common.oops.core.data.util.ConnectivityManagerNetworkMonitor
import com.common.oops.core.data.util.NetworkMonitor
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
    internal abstract fun bindsSearchSuggestionsRepository(
        searchSuggestionsRepository: NetworkSearchSuggestionsRepository,
    ): SearchSuggestionsRepository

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

    @Binds
    internal abstract fun bindsTelemetryRepository(
        impl: TelemetryRepositoryImpl,
    ): TelemetryRepository

    @Binds
    internal abstract fun bindsAppUpdateRepository(
        impl: AppUpdateRepositoryImpl,
    ): AppUpdateRepository

    @Binds
    internal abstract fun bindsUpdateDownloadPort(
        impl: AppUpdateDownloadManager,
    ): UpdateDownloadPort

    @Binds
    internal abstract fun bindsUpdateInstallPort(
        impl: AppUpdateInstaller,
    ): UpdateInstallPort

    @Binds
    internal abstract fun bindsUpdateVerifierPort(
        impl: AppUpdateVerifier,
    ): UpdateVerifierPort
}
