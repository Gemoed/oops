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
package com.common.oops.core.ui

import android.content.Context
import android.text.format.Formatter
import com.common.oops.core.model.browser.DownloadStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatDownloadSize(
    context: Context,
    status: DownloadStatus,
    bytesDownloaded: Long,
    totalBytes: Long?,
): String? {
    if (status == DownloadStatus.COMPLETED) {
        val total = totalBytes?.takeIf { it > 0L } ?: bytesDownloaded.takeIf { it > 0L }
        return total?.let { Formatter.formatShortFileSize(context, it) }
    }
    val downloadedStr = Formatter.formatShortFileSize(context, bytesDownloaded)
    return if (totalBytes != null && totalBytes > 0L) {
        "$downloadedStr / ${Formatter.formatShortFileSize(context, totalBytes)}"
    } else if (bytesDownloaded > 0L) {
        downloadedStr
    } else {
        null
    }
}

fun formatDownloadTime(
    timestampMs: Long,
    locale: Locale = Locale.getDefault(),
): String? {
    if (timestampMs <= 0L) return null
    return SimpleDateFormat("h:mm a", locale).format(Date(timestampMs))
}

fun formatDownloadDateLabel(
    timestampMs: Long,
    calendarProvider: () -> Calendar = { Calendar.getInstance() },
    locale: Locale = Locale.getDefault(),
): String {
    val currentYear = calendarProvider().get(Calendar.YEAR)
    val cal = Calendar.getInstance(locale).apply { timeInMillis = timestampMs }
    val pattern = if (cal.get(Calendar.YEAR) == currentYear) "MMM d" else "MMM d, yyyy"
    return SimpleDateFormat(pattern, locale).format(Date(timestampMs))
}
