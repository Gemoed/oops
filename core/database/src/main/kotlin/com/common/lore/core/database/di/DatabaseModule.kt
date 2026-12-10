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
package com.common.lore.core.database.di

import android.content.Context
import androidx.room.Room
import com.common.lore.core.database.LoreDatabase
import com.common.lore.core.database.LoreDatabaseMigrations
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
    fun providesLoreDatabase(
        @ApplicationContext context: Context,
    ): LoreDatabase = Room.databaseBuilder(
        context,
        LoreDatabase::class.java,
        "lore-database",
    )
        .addMigrations(
            LoreDatabaseMigrations.MIGRATION_1_2,
            LoreDatabaseMigrations.MIGRATION_2_3,
            LoreDatabaseMigrations.MIGRATION_3_4,
            LoreDatabaseMigrations.MIGRATION_4_5,
            LoreDatabaseMigrations.MIGRATION_5_6,
            LoreDatabaseMigrations.MIGRATION_6_7,
        )
        .build()
}
