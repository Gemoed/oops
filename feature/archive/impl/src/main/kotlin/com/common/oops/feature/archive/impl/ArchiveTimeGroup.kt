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
package com.common.oops.feature.archive.impl

import androidx.annotation.StringRes
import com.common.oops.core.model.browser.TabSummary
import java.util.Calendar

/**
 * Chronological bucket for grouping archived tabs, matching Firefox Android's `HistoryItemTimeGroup`.
 */
enum class ArchiveTimeGroup(
    @param:StringRes val labelRes: Int,
) {
    TODAY(R.string.feature_archive_impl_group_today),
    YESTERDAY(R.string.feature_archive_impl_group_yesterday),
    THIS_WEEK(R.string.feature_archive_impl_group_last_7_days),
    THIS_MONTH(R.string.feature_archive_impl_group_last_30_days),
    OLDER(R.string.feature_archive_impl_group_older),
    ;

    internal class Classifier(
        calendarProvider: () -> Calendar,
    ) {
        private val todayStartMs = startOfDaysAgo(calendarProvider, 0)
        private val yesterdayStartMs = startOfDaysAgo(calendarProvider, 1)
        private val sevenDaysAgoStartMs = startOfDaysAgo(calendarProvider, 7)
        private val thirtyDaysAgoStartMs = startOfDaysAgo(calendarProvider, 30)

        fun groupFor(timestampMs: Long): ArchiveTimeGroup = when {
            timestampMs >= todayStartMs -> TODAY
            timestampMs >= yesterdayStartMs -> YESTERDAY
            timestampMs >= sevenDaysAgoStartMs -> THIS_WEEK
            timestampMs >= thirtyDaysAgoStartMs -> THIS_MONTH
            else -> OLDER
        }
    }

    companion object {
        internal fun timeGroupForTimestamp(
            timestampMs: Long,
            calendarProvider: () -> Calendar = { Calendar.getInstance() },
        ): ArchiveTimeGroup = Classifier(calendarProvider).groupFor(timestampMs)

        private fun startOfDaysAgo(
            calendarProvider: () -> Calendar,
            daysAgo: Int,
        ): Long = calendarProvider().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }.timeInMillis
    }
}

/**
 * A chronological group of archived tabs under a single [ArchiveTimeGroup] header.
 */
data class ArchiveTimeGroupSection(
    val group: ArchiveTimeGroup,
    val tabs: List<TabSummary>,
)
