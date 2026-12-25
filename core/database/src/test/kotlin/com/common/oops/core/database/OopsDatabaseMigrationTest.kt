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

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.common.oops.core.database.model.DownloadEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class OopsDatabaseMigrationTest {

    @Test
    fun `migrate 1 to 2 preserves existing tabs and validates history and bookmarks schema`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-1-to-2-test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `tabs` (`id` TEXT NOT NULL, `order_index` INTEGER NOT NULL, `url` TEXT NOT NULL, `title` TEXT NOT NULL, `created_at_epoch_ms` INTEGER NOT NULL, `last_accessed_epoch_ms` INTEGER NOT NULL, `parent_tab_id` TEXT, `favicon_url` TEXT, `thumbnail_path` TEXT, `serialized_session_state` TEXT, `is_selected` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                            )
                        }

                        override fun onUpgrade(
                            db: SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                )
                .build(),
        )
        helper.writableDatabase.use { db ->
            db.execSQL(
                """
                INSERT INTO `tabs` (
                    `id`, `order_index`, `url`, `title`,
                    `created_at_epoch_ms`, `last_accessed_epoch_ms`,
                    `parent_tab_id`, `favicon_url`, `thumbnail_path`,
                    `serialized_session_state`, `is_selected`
                ) VALUES (
                    'tab-1', 0, 'https://example.org', 'Example',
                    1000, 2000, NULL, NULL, NULL, NULL, 1
                )
                """.trimIndent(),
            )
        }
        helper.close()

        val migratedDb = Room.databaseBuilder(context, OopsDatabase::class.java, dbName)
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
            .allowMainThreadQueries()
            .build()

        try {
            val preservedTabs = migratedDb.tabDao().getAllTabsOnce()
            assertEquals(1, preservedTabs.size)
            assertEquals("tab-1", preservedTabs.single().id)
            assertEquals("https://example.org", preservedTabs.single().url)
            assertTrue(preservedTabs.single().isSelected)
            assertEquals(false, preservedTabs.single().isArchived)

            val indexNames = buildSet {
                migratedDb.openHelper.writableDatabase.query("PRAGMA index_list(`tabs`)").use { cursor ->
                    val nameIndex = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0) {
                            add(cursor.getString(nameIndex))
                        }
                    }
                }
            }
            assertTrue("index_tabs_order_index" in indexNames)
            assertTrue("index_tabs_is_archived" in indexNames)
            assertTrue("index_tabs_last_accessed_epoch_ms" in indexNames)

            migratedDb.historyDao().upsertDailyVisit(
                id = "hist-1",
                url = "https://example.org",
                title = "Example",
                visitDayEpochDay = 20_000L,
                visitedAtEpochMs = 3_000L,
            )
            assertEquals(1, migratedDb.historyDao().observeHistory("").first().size)

            assertTrue(
                migratedDb.bookmarkDao().toggleBookmark(
                    id = "bm-1",
                    url = "https://example.org",
                    title = "Example",
                    createdAtEpochMs = 4_000L,
                ),
            )
            assertEquals(1, migratedDb.bookmarkDao().observeBookmarks().first().size)

            migratedDb.recentSearchDao().upsertAndTrim(
                query = "kotlin",
                timestampMs = 5_000L,
                searchEngineId = "GOOGLE",
                faviconUrl = "https://www.google.com/favicon.ico",
            )
            val recentSearches = migratedDb.recentSearchDao().observeRecentSearches(10).first()
            assertEquals(1, recentSearches.size)
            assertEquals("GOOGLE", recentSearches.single().searchEngineId)
            assertEquals("https://www.google.com/favicon.ico", recentSearches.single().faviconUrl)

            migratedDb.downloadDao().upsert(
                DownloadEntity(
                    id = "dl-1",
                    fileName = "sample.pdf",
                    url = "https://example.org/sample.pdf",
                    mimeType = "application/pdf",
                    destinationUri = null,
                    partialFilePath = null,
                    bytesDownloaded = 0L,
                    totalBytes = 1024L,
                    eTag = null,
                    supportsRanges = true,
                    status = "QUEUED",
                    failureReason = null,
                    createdAtEpochMs = 7_000L,
                    updatedAtEpochMs = 7_000L,
                ),
            )
            assertEquals(
                "QUEUED",
                migratedDb.downloadDao().getById("dl-1")?.status,
            )
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `migrate 9 to 10 creates telemetry tables and preserves existing downloads`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-9-to-10-test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(9) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            createV9Schema(db)
                            db.execSQL(
                                """
                                INSERT INTO downloads (
                                    id, file_name, url, mime_type, destination_uri, partial_file_path,
                                    bytes_downloaded, total_bytes, etag, supports_ranges, status,
                                    failure_reason, created_at_epoch_ms, updated_at_epoch_ms
                                ) VALUES (
                                    'dl-old', 'old.pdf', 'https://example.org/old.pdf', 'application/pdf',
                                    NULL, NULL, 10, 10, NULL, 0, 'COMPLETED', NULL, 100, 100
                                )
                                """.trimIndent(),
                            )
                        }

                        override fun onUpgrade(
                            db: SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                )
                .build(),
        )
        helper.writableDatabase.use { db ->
            assertEquals(
                1,
                db.query("SELECT COUNT(*) FROM downloads").use { c ->
                    c.moveToFirst()
                    c.getInt(0)
                },
            )
        }
        helper.close()

        val migratedDb = Room.databaseBuilder(context, OopsDatabase::class.java, dbName)
            .addMigrations(OopsDatabaseMigrations.MIGRATION_9_10)
            .allowMainThreadQueries()
            .build()
        try {
            val download = migratedDb.downloadDao().getById("dl-old")
            assertEquals("old.pdf", download?.fileName)
            assertEquals("COMPLETED", download?.status)

            val telemetryDao = migratedDb.telemetryDao()
            telemetryDao.incrementCounter("2026-12-26", "searches", "")
            assertEquals(1, telemetryDao.getCounter("2026-12-26", "searches", "")?.count)
            telemetryDao.insertEvent(
                com.common.oops.core.database.model.TelemetryPendingEventEntity(
                    eventId = "event-1",
                    eventName = "app_launched",
                    occurredAtMs = 123L,
                    attributesJson = """{"previous_session":"clean"}""",
                ),
            )
            assertEquals("app_launched", telemetryDao.snapshotEvents().single().eventName)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    private fun createV9Schema(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `tabs` (`id` TEXT NOT NULL, `order_index` INTEGER NOT NULL, " +
                "`url` TEXT NOT NULL, `title` TEXT NOT NULL, `created_at_epoch_ms` INTEGER NOT NULL, " +
                "`last_accessed_epoch_ms` INTEGER NOT NULL, `parent_tab_id` TEXT, `favicon_url` TEXT, " +
                "`thumbnail_path` TEXT, `serialized_session_state` TEXT, `is_selected` INTEGER NOT NULL, " +
                "`is_archived` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_tabs_order_index` ON `tabs` (`order_index`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_tabs_is_archived` ON `tabs` (`is_archived`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_tabs_last_accessed_epoch_ms` ON `tabs` (`last_accessed_epoch_ms`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `history` (`id` TEXT NOT NULL, `url` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, `visit_day` INTEGER NOT NULL, `last_visited_epoch_ms` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_history_url_visit_day` ON `history` (`url`, `visit_day`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_history_last_visited_epoch_ms` ON `history` (`last_visited_epoch_ms`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `bookmarks` (`id` TEXT NOT NULL, `url` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, `created_at_epoch_ms` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_bookmarks_url` ON `bookmarks` (`url`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_bookmarks_created_at_epoch_ms` ON `bookmarks` (`created_at_epoch_ms`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recent_searches` (`query` TEXT NOT NULL, " +
                "`last_searched_at_ms` INTEGER NOT NULL, `search_engine_id` TEXT, `favicon_url` TEXT, " +
                "PRIMARY KEY(`query`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `downloads` (`id` TEXT NOT NULL, `file_name` TEXT NOT NULL, " +
                "`url` TEXT NOT NULL, `mime_type` TEXT, `destination_uri` TEXT, `partial_file_path` TEXT, " +
                "`bytes_downloaded` INTEGER NOT NULL, `total_bytes` INTEGER, `etag` TEXT, " +
                "`supports_ranges` INTEGER NOT NULL, `status` TEXT NOT NULL, `failure_reason` TEXT, " +
                "`created_at_epoch_ms` INTEGER NOT NULL, `updated_at_epoch_ms` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_downloads_created_at_epoch_ms` ON `downloads` (`created_at_epoch_ms`)",
        )
    }
}
