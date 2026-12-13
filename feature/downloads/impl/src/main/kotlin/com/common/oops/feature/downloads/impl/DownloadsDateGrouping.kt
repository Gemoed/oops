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
package com.common.oops.feature.downloads.impl

import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun effectiveDownloadTimestampMs(record: DownloadRecord): Long = when {
    record.status == DownloadStatus.COMPLETED && record.updatedAtEpochMs > 0L -> record.updatedAtEpochMs
    record.createdAtEpochMs > 0L -> record.createdAtEpochMs
    else -> record.updatedAtEpochMs
}

internal fun groupDownloadsByCompletionDate(
    downloads: List<DownloadRecord>,
    calendarProvider: () -> Calendar = { Calendar.getInstance() },
    locale: Locale = Locale.getDefault(),
): List<DownloadDateSection> {
    if (downloads.isEmpty()) return emptyList()

    val todayStartMs = startOfDayOffsetMs(calendarProvider, daysOffset = 0)
    val yesterdayStartMs = startOfDayOffsetMs(calendarProvider, daysOffset = -1)
    val currentYear = calendarProvider().get(Calendar.YEAR)

    val grouped = downloads.groupBy { record ->
        val ts = effectiveDownloadTimestampMs(record)
        startOfDayForTimestampMs(calendarProvider, ts)
    }

    return grouped.entries
        .sortedByDescending { it.key }
        .map { (dayStartMs, items) ->
            val bucket = when (dayStartMs) {
                todayStartMs -> DownloadDateBucket.Today

                yesterdayStartMs -> DownloadDateBucket.Yesterday

                else -> DownloadDateBucket.Date(
                    dayStartEpochMs = dayStartMs,
                    formattedLabel = formatCalendarDate(dayStartMs, currentYear, locale),
                )
            }
            val key = when (bucket) {
                DownloadDateBucket.Today -> "today"
                DownloadDateBucket.Yesterday -> "yesterday"
                is DownloadDateBucket.Date -> "date-$dayStartMs"
            }
            DownloadDateSection(
                key = key,
                bucket = bucket,
                records = sortDownloads(items),
            )
        }
}

internal fun formatDownloadTime(
    timestampMs: Long,
    locale: Locale = Locale.getDefault(),
): String? {
    if (timestampMs <= 0L) return null
    return SimpleDateFormat("h:mm a", locale).format(Date(timestampMs))
}

internal fun formatDownloadDateLabel(
    timestampMs: Long,
    calendarProvider: () -> Calendar = { Calendar.getInstance() },
    locale: Locale = Locale.getDefault(),
): String {
    val currentYear = calendarProvider().get(Calendar.YEAR)
    return formatCalendarDate(timestampMs, currentYear, locale)
}

internal fun isSameDayAsToday(
    timestampMs: Long,
    calendarProvider: () -> Calendar = { Calendar.getInstance() },
): Boolean {
    if (timestampMs <= 0L) return false
    return startOfDayForTimestampMs(calendarProvider, timestampMs) == startOfDayOffsetMs(calendarProvider, 0)
}

internal fun isYesterday(
    timestampMs: Long,
    calendarProvider: () -> Calendar = { Calendar.getInstance() },
): Boolean {
    if (timestampMs <= 0L) return false
    return startOfDayForTimestampMs(calendarProvider, timestampMs) == startOfDayOffsetMs(calendarProvider, -1)
}

private fun formatCalendarDate(
    timestampMs: Long,
    currentYear: Int,
    locale: Locale,
): String {
    val cal = Calendar.getInstance(locale).apply { timeInMillis = timestampMs }
    val pattern = if (cal.get(Calendar.YEAR) == currentYear) "MMM d" else "MMM d, yyyy"
    return SimpleDateFormat(pattern, locale).format(Date(timestampMs))
}

private fun startOfDayOffsetMs(
    calendarProvider: () -> Calendar,
    daysOffset: Int,
): Long = calendarProvider().apply {
    add(Calendar.DAY_OF_YEAR, daysOffset)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun startOfDayForTimestampMs(
    calendarProvider: () -> Calendar,
    timestampMs: Long,
): Long = calendarProvider().apply {
    timeInMillis = timestampMs
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis
