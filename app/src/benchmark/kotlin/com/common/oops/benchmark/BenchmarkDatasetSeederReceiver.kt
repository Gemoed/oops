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
package com.common.oops.benchmark

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.common.oops.core.data.downloads.DownloadRepository
import com.common.oops.core.data.repository.HistoryRepository
import com.common.oops.core.data.repository.TabRepository
import com.common.oops.core.model.browser.PersistedTab
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

/**
 * Strictly benchmark-only synthetic dataset seeder (`app/src/benchmark/` — never compiled into
 * `release` or `debug` APKs) implementing `contracts/benchmark-seeder-contract.md`.
 *
 * Populates deterministic `http://127.0.0.1:<port>/...` records strictly inside isolated
 * `com.common.oops` storage and writes `benchmark_seed_result.json` to app external media storage.
 */
class BenchmarkDatasetSeederReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    internal interface SeederEntryPoint {
        fun tabRepository(): TabRepository
        fun historyRepository(): HistoryRepository
        fun downloadRepository(): DownloadRepository
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SEED_STRESS_DATASET) return
        if (context.packageName != ALLOWED_TARGET_PACKAGE) {
            Log.e(TAG, "Refusing to seed outside $ALLOWED_TARGET_PACKAGE (got ${context.packageName})")
            return
        }

        val openTabs = intent.getIntExtra(EXTRA_OPEN_TABS, DEFAULT_OPEN_TABS).coerceAtLeast(1)
        val historyEntries = intent.getIntExtra(EXTRA_HISTORY_ENTRIES, DEFAULT_HISTORY_ENTRIES).coerceAtLeast(0)
        val archiveItems = intent.getIntExtra(EXTRA_ARCHIVE_ITEMS, DEFAULT_ARCHIVE_ITEMS).coerceAtLeast(0)
        val downloads = intent.getIntExtra(EXTRA_DOWNLOADS, DEFAULT_DOWNLOADS).coerceAtLeast(0)
        val port = intent.getIntExtra(EXTRA_PORT, DEFAULT_PORT).coerceIn(1, 65535)
        val seed = intent.getStringExtra(EXTRA_SEED)?.takeIf { it.isNotBlank() } ?: DEFAULT_SEED

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val entryPoint = EntryPointAccessors.fromApplication(appContext, SeederEntryPoint::class.java)
        seederScope.launch {
            try {
                val baseTimeMs = System.currentTimeMillis()
                val tabRepository = entryPoint.tabRepository()
                val historyRepository = entryPoint.historyRepository()
                val downloadRepository = entryPoint.downloadRepository()

                // Idempotent reset of prior synthetic state inside isolated benchmark app only.
                val existingTabs = tabRepository.loadSnapshot().mapTo(HashSet()) { it.id }
                if (existingTabs.isNotEmpty()) {
                    tabRepository.deleteTabs(existingTabs)
                }
                historyRepository.clearAll()
                downloadRepository.clearCompleted()

                val allTabs = buildList(openTabs + archiveItems) {
                    for (i in 0 until openTabs) {
                        val ts = baseTimeMs - (openTabs - 1 - i) * 1_000L
                        add(
                            PersistedTab(
                                id = "bench-tab-$i",
                                orderIndex = i,
                                url = "http://127.0.0.1:$port/page?seed=$seed&i=$i",
                                title = "Synthetic Tab $i",
                                createdAtEpochMs = ts,
                                lastAccessedAtEpochMs = ts,
                                isSelected = i == openTabs - 1,
                                isArchived = false,
                            ),
                        )
                    }
                    for (i in 0 until archiveItems) {
                        // Keep archived items between 2 and 25 days old so they stay archived without
                        // triggering the 30-day TabLifecycleRules expiration purge on cold start.
                        val daysAgo = 2L + (i % 24)
                        val ts = baseTimeMs - daysAgo * 86_400_000L - (i / 24) * 60_000L
                        add(
                            PersistedTab(
                                id = "bench-archive-$i",
                                orderIndex = openTabs + i,
                                url = "http://127.0.0.1:$port/archive?seed=$seed&i=$i",
                                title = "Archived Synthetic Page $i",
                                createdAtEpochMs = ts,
                                lastAccessedAtEpochMs = ts,
                                isSelected = false,
                                isArchived = true,
                            ),
                        )
                    }
                }
                tabRepository.saveSnapshot(allTabs)

                for (i in 0 until historyEntries) {
                    val dayBucket = i / 50
                    val ts = baseTimeMs - dayBucket * 86_400_000L - (i % 50) * 60_000L
                    historyRepository.recordVisit(
                        url = "http://127.0.0.1:$port/history?seed=$seed&i=$i",
                        title = "Synthetic History Entry $i",
                        visitedAtEpochMs = ts,
                    )
                }

                for (i in 0 until downloads) {
                    downloadRepository.recordDirectCompletion(
                        id = "bench-dl-$i",
                        fileName = "synthetic-file-$i.pdf",
                        url = "http://127.0.0.1:$port/download/$i.pdf",
                        mimeType = "application/pdf",
                        destinationUri = "content://com.common.oops.benchmark/synthetic/$i",
                        bytesDownloaded = 1_048_576L + (i * 1024L),
                        isPrivate = false,
                    )
                }

                val persistedTabs = tabRepository.loadSnapshot()
                val actualOpenTabs = persistedTabs.count { !it.isArchived }
                val actualArchived = persistedTabs.count { it.isArchived }
                val actualHistory = historyRepository.observeHistoryCount().first()
                val actualDownloads = downloadRepository.downloads.first().size

                val resultJson = JSONObject()
                    .put("seed", seed)
                    .put("package", appContext.packageName)
                    .put("port", port)
                    .put("tabs", actualOpenTabs)
                    .put("archive", actualArchived)
                    .put("history", actualHistory)
                    .put("downloads", actualDownloads)
                    .put("status", "ok")

                writeResultFile(appContext, resultJson.toString(2))
                Log.i(TAG, "Seeded benchmark dataset: $resultJson")
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to seed benchmark dataset", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun writeResultFile(context: Context, json: String) {
        val outputDir = context.externalMediaDirs.firstOrNull()
            ?: File("/storage/emulated/0/Android/media/${context.packageName}")
        outputDir.mkdirs()
        File(outputDir, RESULT_FILE_NAME).writeText(json, Charsets.UTF_8)
    }

    companion object {
        const val ACTION_SEED_STRESS_DATASET = "com.common.oops.benchmark.ACTION_SEED_STRESS_DATASET"
        private const val ALLOWED_TARGET_PACKAGE = "com.common.oops"
        private const val TAG = "OopsBenchmarkSeeder"
        private const val RESULT_FILE_NAME = "benchmark_seed_result.json"

        private const val EXTRA_OPEN_TABS = "open_tabs"
        private const val EXTRA_HISTORY_ENTRIES = "history_entries"
        private const val EXTRA_ARCHIVE_ITEMS = "archive_items"
        private const val EXTRA_DOWNLOADS = "downloads"
        private const val EXTRA_PORT = "port"
        private const val EXTRA_SEED = "seed"

        private const val DEFAULT_OPEN_TABS = 50
        private const val DEFAULT_HISTORY_ENTRIES = 1000
        private const val DEFAULT_ARCHIVE_ITEMS = 100
        private const val DEFAULT_DOWNLOADS = 50
        private const val DEFAULT_PORT = 8765
        private const val DEFAULT_SEED = "oops-stress-50-1000-100-50"

        private val seederScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
