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
package com.common.oops.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.common.oops.core.database.dao.BookmarkDao
import com.common.oops.core.database.dao.DownloadDao
import com.common.oops.core.database.dao.HistoryDao
import com.common.oops.core.database.dao.RecentSearchDao
import com.common.oops.core.database.dao.TabDao
import com.common.oops.core.database.dao.TelemetryDao
import com.common.oops.core.database.model.BookmarkEntity
import com.common.oops.core.database.model.DownloadEntity
import com.common.oops.core.database.model.HistoryEntity
import com.common.oops.core.database.model.RecentSearchEntity
import com.common.oops.core.database.model.TabEntity
import com.common.oops.core.database.model.TelemetryPendingCounterEntity
import com.common.oops.core.database.model.TelemetryPendingEventEntity

@Database(
    entities = [
        TabEntity::class,
        HistoryEntity::class,
        BookmarkEntity::class,
        RecentSearchEntity::class,
        DownloadEntity::class,
        TelemetryPendingCounterEntity::class,
        TelemetryPendingEventEntity::class,
    ],
    version = 10,
    exportSchema = true,
)
internal abstract class OopsDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun recentSearchDao(): RecentSearchDao
    abstract fun downloadDao(): DownloadDao
    abstract fun telemetryDao(): TelemetryDao
}

internal object OopsDatabaseMigrations {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `history` (
                    `id` TEXT NOT NULL,
                    `url` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `visit_day` INTEGER NOT NULL,
                    `last_visited_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_history_url_visit_day` ON `history` (`url`, `visit_day`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_history_last_visited_epoch_ms` ON `history` (`last_visited_epoch_ms`)",
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `bookmarks` (
                    `id` TEXT NOT NULL,
                    `url` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_bookmarks_url` ON `bookmarks` (`url`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_bookmarks_created_at_epoch_ms` ON `bookmarks` (`created_at_epoch_ms`)",
            )
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `recent_searches` (
                    `query` TEXT NOT NULL,
                    `last_searched_at_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`query`)
                )
                """.trimIndent(),
            )
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `extension_update_attempts` (
                    `extension_id` TEXT NOT NULL,
                    `attempt_epoch_ms` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    `error_message` TEXT,
                    PRIMARY KEY(`extension_id`)
                )
                """.trimIndent(),
            )
        }
    }

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `downloads` (
                    `id` TEXT NOT NULL,
                    `file_name` TEXT NOT NULL,
                    `url` TEXT NOT NULL,
                    `mime_type` TEXT,
                    `destination_uri` TEXT,
                    `partial_file_path` TEXT,
                    `bytes_downloaded` INTEGER NOT NULL,
                    `total_bytes` INTEGER,
                    `etag` TEXT,
                    `supports_ranges` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    `failure_reason` TEXT,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_downloads_created_at_epoch_ms` ON `downloads` (`created_at_epoch_ms`)",
            )
        }
    }

    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `recent_searches` ADD COLUMN `search_engine_id` TEXT")
            db.execSQL("ALTER TABLE `recent_searches` ADD COLUMN `favicon_url` TEXT")
        }
    }

    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS `extension_update_attempts`")
        }
    }

    val MIGRATION_7_8: Migration = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `tabs` ADD COLUMN `is_archived` INTEGER NOT NULL DEFAULT 0")
        }
    }

    val MIGRATION_8_9: Migration = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tabs_order_index` ON `tabs` (`order_index`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tabs_is_archived` ON `tabs` (`is_archived`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_tabs_last_accessed_epoch_ms` ON `tabs` (`last_accessed_epoch_ms`)",
            )
        }
    }

    val MIGRATION_9_10: Migration = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `telemetry_pending_counters` (
                    `day_key` TEXT NOT NULL,
                    `action` TEXT NOT NULL,
                    `detail` TEXT NOT NULL,
                    `count` INTEGER NOT NULL,
                    PRIMARY KEY(`day_key`, `action`, `detail`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `telemetry_pending_events` (
                    `event_id` TEXT NOT NULL,
                    `event_name` TEXT NOT NULL,
                    `occurred_at_ms` INTEGER NOT NULL,
                    `attributes_json` TEXT NOT NULL,
                    PRIMARY KEY(`event_id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_telemetry_pending_events_occurred_at_ms` " +
                    "ON `telemetry_pending_events` (`occurred_at_ms`)",
            )
        }
    }
}
