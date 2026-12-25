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
package com.common.oops.core.database.di

import com.common.oops.core.database.OopsDatabase
import com.common.oops.core.database.dao.BookmarkDao
import com.common.oops.core.database.dao.DownloadDao
import com.common.oops.core.database.dao.HistoryDao
import com.common.oops.core.database.dao.RecentSearchDao
import com.common.oops.core.database.dao.TabDao
import com.common.oops.core.database.dao.TelemetryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal object DaosModule {
    @Provides
    fun providesTabDao(
        database: OopsDatabase,
    ): TabDao = database.tabDao()

    @Provides
    fun providesHistoryDao(
        database: OopsDatabase,
    ): HistoryDao = database.historyDao()

    @Provides
    fun providesBookmarkDao(
        database: OopsDatabase,
    ): BookmarkDao = database.bookmarkDao()

    @Provides
    fun providesRecentSearchDao(
        database: OopsDatabase,
    ): RecentSearchDao = database.recentSearchDao()

    @Provides
    fun providesDownloadDao(
        database: OopsDatabase,
    ): DownloadDao = database.downloadDao()

    @Provides
    fun providesTelemetryDao(
        database: OopsDatabase,
    ): TelemetryDao = database.telemetryDao()
}
