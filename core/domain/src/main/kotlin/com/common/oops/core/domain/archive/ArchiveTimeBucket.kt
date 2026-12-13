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
package com.common.oops.core.domain.archive

import java.util.Calendar

/**
 * Chronological bucket for grouping archived tabs, matching Firefox Android's `HistoryItemTimeGroup`.
 */
enum class ArchiveTimeBucket {
    TODAY,
    YESTERDAY,
    THIS_WEEK,
    THIS_MONTH,
    OLDER,
    ;

    /**
     * Classifies epoch timestamps into [ArchiveTimeBucket] using a single mutated [Calendar]
     * instance to compute midnight boundaries at 0, 1, 7, and 30 days ago.
     */
    class Classifier(
        nowMs: Long = System.currentTimeMillis(),
        calendarProvider: () -> Calendar = { Calendar.getInstance() },
    ) {
        private val todayStartMs: Long
        private val yesterdayStartMs: Long
        private val sevenDaysAgoStartMs: Long
        private val thirtyDaysAgoStartMs: Long

        init {
            val cal = calendarProvider().apply {
                timeInMillis = nowMs
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            todayStartMs = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, -1)
            yesterdayStartMs = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, -6)
            sevenDaysAgoStartMs = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, -23)
            thirtyDaysAgoStartMs = cal.timeInMillis
        }

        fun groupFor(timestampMs: Long): ArchiveTimeBucket = when {
            timestampMs >= todayStartMs -> TODAY
            timestampMs >= yesterdayStartMs -> YESTERDAY
            timestampMs >= sevenDaysAgoStartMs -> THIS_WEEK
            timestampMs >= thirtyDaysAgoStartMs -> THIS_MONTH
            else -> OLDER
        }
    }
}
