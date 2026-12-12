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
package com.common.oops.feature.downloads.impl.components

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import com.common.oops.feature.downloads.impl.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadListItem(
    record: DownloadRecord,
    index: Int,
    count: Int,
    onOpen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val host = remember(record.url) { OopsUrlUtils.extractDisplayHost(record.url) }
    val sizeText = remember(record.bytesDownloaded, record.totalBytes) {
        val downloadedStr = Formatter.formatShortFileSize(context, record.bytesDownloaded)
        val total = record.totalBytes
        if (total != null && total > 0L) {
            "$downloadedStr / ${Formatter.formatShortFileSize(context, total)}"
        } else if (record.bytesDownloaded > 0L) {
            downloadedStr
        } else {
            null
        }
    }
    val statusText = stringResource(record.status.labelRes())

    SegmentedListItem(
        onClick = {
            if (record.status == DownloadStatus.COMPLETED) onOpen()
        },
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        leadingContent = {
            Icon(
                painter = painterResource(
                    if (record.isPrivate) OopsIcons.AnonymousFilled else OopsIcons.DownloadFilled,
                ),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val subtitle = listOfNotNull(
                    statusText,
                    sizeText,
                    host.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                Text(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (record.status == DownloadStatus.DOWNLOADING || record.status == DownloadStatus.QUEUED) {
                    val total = record.totalBytes
                    if (total != null && total > 0L) {
                        LinearProgressIndicator(
                            progress = { (record.bytesDownloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                when (record.status) {
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.QUEUED,
                    -> {
                        IconButton(onClick = onPause) {
                            Icon(
                                painter = painterResource(OopsIcons.PauseFilled),
                                contentDescription = stringResource(R.string.feature_downloads_impl_pause),
                            )
                        }
                        IconButton(onClick = onCancel) {
                            Icon(
                                painter = painterResource(OopsIcons.Cross),
                                contentDescription = stringResource(R.string.feature_downloads_impl_cancel),
                            )
                        }
                    }

                    DownloadStatus.PAUSED -> {
                        IconButton(onClick = onResume) {
                            Icon(
                                painter = painterResource(OopsIcons.PlayFilled),
                                contentDescription = stringResource(R.string.feature_downloads_impl_resume),
                            )
                        }
                        IconButton(onClick = onCancel) {
                            Icon(
                                painter = painterResource(OopsIcons.Cross),
                                contentDescription = stringResource(R.string.feature_downloads_impl_cancel),
                            )
                        }
                    }

                    DownloadStatus.FAILED,
                    DownloadStatus.CANCELLED,
                    -> {
                        IconButton(onClick = onRetry) {
                            Icon(
                                painter = painterResource(OopsIcons.ArrowRotateClockwise),
                                contentDescription = stringResource(R.string.feature_downloads_impl_retry),
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                painter = painterResource(OopsIcons.TrashCan),
                                contentDescription = stringResource(R.string.feature_downloads_impl_delete),
                            )
                        }
                    }

                    DownloadStatus.COMPLETED -> {
                        IconButton(onClick = onShare) {
                            Icon(
                                painter = painterResource(OopsIcons.ShareAndroid),
                                contentDescription = stringResource(R.string.feature_downloads_impl_share),
                            )
                        }
                        IconButton(onClick = onCopyLink) {
                            Icon(
                                painter = painterResource(OopsIcons.LinkFilled),
                                contentDescription = stringResource(R.string.feature_downloads_impl_copy_link),
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                painter = painterResource(OopsIcons.TrashCan),
                                contentDescription = stringResource(R.string.feature_downloads_impl_delete),
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier,
    ) {
        Text(
            text = record.fileName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun DownloadStatus.labelRes(): Int = when (this) {
    DownloadStatus.QUEUED -> R.string.feature_downloads_impl_status_queued
    DownloadStatus.DOWNLOADING -> R.string.feature_downloads_impl_status_downloading
    DownloadStatus.PAUSED -> R.string.feature_downloads_impl_status_paused
    DownloadStatus.COMPLETED -> R.string.feature_downloads_impl_status_completed
    DownloadStatus.FAILED -> R.string.feature_downloads_impl_status_failed
    DownloadStatus.CANCELLED -> R.string.feature_downloads_impl_status_cancelled
}

@ThemePreviews
@Composable
private fun DownloadListItemPreview() {
    OopsTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            DownloadListItem(
                record = DownloadRecord(
                    id = "1",
                    fileName = "release-notes.pdf",
                    url = "https://example.org/release-notes.pdf",
                    bytesDownloaded = 450_000L,
                    totalBytes = 1_000_000L,
                    status = DownloadStatus.DOWNLOADING,
                ),
                index = 0,
                count = 2,
                onOpen = {},
                onPause = {},
                onResume = {},
                onCancel = {},
                onRetry = {},
                onShare = {},
                onCopyLink = {},
                onDelete = {},
            )
            DownloadListItem(
                record = DownloadRecord(
                    id = "2",
                    fileName = "ubuntu.iso",
                    url = "https://releases.ubuntu.com/ubuntu.iso",
                    destinationUri = "content://downloads/2",
                    bytesDownloaded = 2_000_000L,
                    totalBytes = 2_000_000L,
                    status = DownloadStatus.COMPLETED,
                ),
                index = 1,
                count = 2,
                onOpen = {},
                onPause = {},
                onResume = {},
                onCancel = {},
                onRetry = {},
                onShare = {},
                onCopyLink = {},
                onDelete = {},
            )
        }
    }
}
