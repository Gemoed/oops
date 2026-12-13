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

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ArchiveTimeGroupTest {

    private fun fixedCalendar(): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(2026, Calendar.DECEMBER, 13, 15, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun midnightDaysAgo(daysAgo: Int): Long = fixedCalendar().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -daysAgo)
    }.timeInMillis

    @Test
    fun `classifies timestamps across day boundaries matching Firefox history groups`() {
        val todayMidnight = midnightDaysAgo(0)
        val yesterdayMidnight = midnightDaysAgo(1)
        val sevenDaysAgoMidnight = midnightDaysAgo(7)
        val thirtyDaysAgoMidnight = midnightDaysAgo(30)

        assertThat(ArchiveTimeGroup.timeGroupForTimestamp(todayMidnight, ::fixedCalendar))
            .isEqualTo(ArchiveTimeGroup.TODAY)
        assertThat(ArchiveTimeGroup.timeGroupForTimestamp(todayMidnight + 3_600_000L, ::fixedCalendar))
            .isEqualTo(ArchiveTimeGroup.TODAY)

        assertThat(ArchiveTimeGroup.timeGroupForTimestamp(todayMidnight - 1L, ::fixedCalendar))
            .isEqualTo(ArchiveTimeGroup.YESTERDAY)
        assertThat(ArchiveTimeGroup.timeGroupForTimestamp(yesterdayMidnight, ::fixedCalendar))
            .isEqualTo(ArchiveTimeGroup.YESTERDAY)

        assertThat(ArchiveTimeGroup.timeGroupForTimestamp(yesterdayMidnight - 1L, ::fixedCalendar))
            .isEqualTo(ArchiveTimeGroup.THIS_WEEK)
        assertThat(ArchiveTimeGroup.timeGroupForTimestamp(sevenDaysAgoMidnight, ::fixedCalendar))
            .isEqualTo(ArchiveTimeGroup.THIS_WEEK)

        assertThat(ArchiveTimeGroup.timeGroupForTimestamp(sevenDaysAgoMidnight - 1L, ::fixedCalendar))
            .isEqualTo(ArchiveTimeGroup.THIS_MONTH)
        assertThat(ArchiveTimeGroup.timeGroupForTimestamp(thirtyDaysAgoMidnight, ::fixedCalendar))
            .isEqualTo(ArchiveTimeGroup.THIS_MONTH)

        assertThat(ArchiveTimeGroup.timeGroupForTimestamp(thirtyDaysAgoMidnight - 1L, ::fixedCalendar))
            .isEqualTo(ArchiveTimeGroup.OLDER)
    }
}
