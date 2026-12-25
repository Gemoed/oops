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

import android.content.Context
import androidx.room.Room
import com.common.oops.core.database.OopsDatabase
import com.common.oops.core.database.OopsDatabaseMigrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DatabaseModule {
    @Provides
    @Singleton
    fun providesOopsDatabase(
        @ApplicationContext context: Context,
    ): OopsDatabase = Room.databaseBuilder(
        context,
        OopsDatabase::class.java,
        "oops-database",
    )
        .addMigrations(
            OopsDatabaseMigrations.MIGRATION_1_2,
            OopsDatabaseMigrations.MIGRATION_2_3,
            OopsDatabaseMigrations.MIGRATION_3_4,
            OopsDatabaseMigrations.MIGRATION_4_5,
            OopsDatabaseMigrations.MIGRATION_5_6,
            OopsDatabaseMigrations.MIGRATION_6_7,
            OopsDatabaseMigrations.MIGRATION_7_8,
            OopsDatabaseMigrations.MIGRATION_8_9,
            OopsDatabaseMigrations.MIGRATION_9_10,
        )
        .build()
}
