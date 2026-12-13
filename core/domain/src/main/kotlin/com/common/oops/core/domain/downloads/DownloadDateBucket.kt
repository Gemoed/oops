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
package com.common.oops.core.domain.downloads

import java.util.Calendar

/**
 * Pure chronological date bucket for grouping downloads.
 */
sealed interface DownloadDateBucket {
    data object Today : DownloadDateBucket
    data object Yesterday : DownloadDateBucket
    data class Date(val dayStartEpochMs: Long) : DownloadDateBucket

    /**
     * Classifies epoch timestamps into [DownloadDateBucket] using a single mutated [Calendar].
     */
    class Classifier(
        nowMs: Long = System.currentTimeMillis(),
        private val calendarProvider: () -> Calendar = { Calendar.getInstance() },
    ) {
        private val cal: Calendar = calendarProvider().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        private val todayStartMs: Long = cal.timeInMillis
        private val yesterdayStartMs: Long = cal.apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis

        fun dayStartFor(timestampMs: Long): Long {
            cal.timeInMillis = timestampMs
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        fun bucketForDayStart(dayStartMs: Long): DownloadDateBucket = when (dayStartMs) {
            todayStartMs -> Today
            yesterdayStartMs -> Yesterday
            else -> Date(dayStartEpochMs = dayStartMs)
        }

        fun bucketFor(timestampMs: Long): DownloadDateBucket = bucketForDayStart(dayStartFor(timestampMs))
    }
}
