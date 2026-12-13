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

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import com.common.oops.feature.downloads.impl.R
import com.common.oops.feature.downloads.impl.effectiveDownloadTimestampMs
import com.common.oops.feature.downloads.impl.formatDownloadDateLabel
import com.common.oops.feature.downloads.impl.formatDownloadTime
import com.common.oops.feature.downloads.impl.isSameDayAsToday
import com.common.oops.feature.downloads.impl.isYesterday

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadDetailsBottomSheet(
    record: DownloadRecord,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onCopyLink: () -> Unit,
    onRename: () -> Unit,
    onOpenSourcePage: () -> Unit,
    onShowFileLocation: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        DownloadDetailsBottomSheetContent(
            record = record,
            onOpen = onOpen,
            onShare = onShare,
            onDelete = onDelete,
            onCopyLink = onCopyLink,
            onRename = onRename,
            onOpenSourcePage = onOpenSourcePage,
            onShowFileLocation = onShowFileLocation,
            onPause = onPause,
            onResume = onResume,
            onCancel = onCancel,
            onRetry = onRetry,
            modifier = Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadDetailsBottomSheetContent(
    record: DownloadRecord,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onCopyLink: () -> Unit,
    onRename: () -> Unit,
    onOpenSourcePage: () -> Unit,
    onShowFileLocation: () -> Unit,
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onCancel: () -> Unit = {},
    onRetry: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val hasFileUri = record.status == DownloadStatus.COMPLETED && !record.destinationUri.isNullOrBlank()
    val timestampMs = remember(record.status, record.updatedAtEpochMs, record.createdAtEpochMs) {
        effectiveDownloadTimestampMs(record)
    }
    val todayLabel = stringResource(R.string.feature_downloads_impl_group_today)
    val yesterdayLabel = stringResource(R.string.feature_downloads_impl_group_yesterday)
    val dateLabel = remember(timestampMs, todayLabel, yesterdayLabel) {
        formatSheetDateTime(
            timestampMs = timestampMs,
            todayLabel = todayLabel,
            yesterdayLabel = yesterdayLabel,
        )
    }
    val sizeText = remember(context, record.status, record.bytesDownloaded, record.totalBytes) {
        formatDownloadSize(context, record)
    }
    val metadataLine = listOfNotNull(sizeText, dateLabel).joinToString(" · ")

    val itemColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        leadingContentColor = MaterialTheme.colorScheme.onSurface,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledLeadingContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Segment 1: File info card (title, date, URL)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DownloadFileIconBadge(
                        record = record,
                        badgeSize = 44.dp,
                        iconSize = 20.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = record.fileName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (metadataLine.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = metadataLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (record.status != DownloadStatus.COMPLETED) {
                    TransferStatusControlsRow(
                        status = record.status,
                        onPause = onPause,
                        onResume = onResume,
                        onCancel = onCancel,
                        onRetry = onRetry,
                    )
                }
            }
        }

        // Segment 2: Horizontal segmented actions (Open, Share, Delete)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            HorizontalDownloadSheetAction(
                iconRes = OopsIcons.OpenInNew,
                label = stringResource(R.string.feature_downloads_impl_open),
                index = 0,
                count = 3,
                enabled = hasFileUri,
                colors = itemColors,
                onClick = onOpen,
                modifier = Modifier.weight(1f),
            )
            HorizontalDownloadSheetAction(
                iconRes = OopsIcons.Share,
                label = stringResource(R.string.feature_downloads_impl_share),
                index = 1,
                count = 3,
                enabled = hasFileUri,
                colors = itemColors,
                onClick = onShare,
                modifier = Modifier.weight(1f),
            )
            HorizontalDownloadSheetAction(
                iconRes = OopsIcons.Delete,
                label = stringResource(R.string.feature_downloads_impl_delete),
                index = 2,
                count = 3,
                enabled = true,
                colors = itemColors,
                onClick = onDelete,
                modifier = Modifier.weight(1f),
            )
        }

        // Segment 3: Vertical segmented items (Copy link, Rename file, Open source page, Show file location)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            VerticalDownloadSheetItem(
                iconRes = OopsIcons.Link,
                label = stringResource(R.string.feature_downloads_impl_copy_download_link),
                index = 0,
                count = 4,
                colors = itemColors,
                onClick = onCopyLink,
            )
            VerticalDownloadSheetItem(
                iconRes = OopsIcons.Edit,
                label = stringResource(R.string.feature_downloads_impl_rename_file),
                index = 1,
                count = 4,
                colors = itemColors,
                onClick = onRename,
            )
            VerticalDownloadSheetItem(
                iconRes = OopsIcons.Public,
                label = stringResource(R.string.feature_downloads_impl_open_source_page),
                index = 2,
                count = 4,
                colors = itemColors,
                onClick = onOpenSourcePage,
            )
            VerticalDownloadSheetItem(
                iconRes = OopsIcons.FolderOpen,
                label = stringResource(R.string.feature_downloads_impl_show_file_location),
                index = 3,
                count = 4,
                colors = itemColors,
                onClick = onShowFileLocation,
            )
        }
    }
}

@Composable
private fun TransferStatusControlsRow(
    status: DownloadStatus,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (status) {
            DownloadStatus.DOWNLOADING,
            DownloadStatus.QUEUED,
            -> {
                FilledTonalButton(onClick = onPause, modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.feature_downloads_impl_pause))
                }
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.feature_downloads_impl_cancel))
                }
            }

            DownloadStatus.PAUSED -> {
                FilledTonalButton(onClick = onResume, modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.feature_downloads_impl_resume))
                }
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.feature_downloads_impl_cancel))
                }
            }

            DownloadStatus.FAILED,
            DownloadStatus.CANCELLED,
            -> {
                FilledTonalButton(onClick = onRetry, modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.feature_downloads_impl_retry))
                }
            }

            DownloadStatus.COMPLETED -> Unit
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HorizontalDownloadSheetAction(
    @DrawableRes iconRes: Int,
    label: String,
    index: Int,
    count: Int,
    enabled: Boolean,
    colors: ListItemColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        selected = false,
        onClick = onClick,
        shapes = horizontalActionShapes(index = index, count = count),
        enabled = enabled,
        colors = colors,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VerticalDownloadSheetItem(
    @DrawableRes iconRes: Int,
    label: String,
    index: Int,
    count: Int,
    colors: ListItemColors,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        selected = false,
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = colors,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        leadingContent = {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun horizontalActionShapes(
    index: Int,
    count: Int,
): ListItemShapes {
    val defaultShapes = ListItemDefaults.shapes()
    val outerRadius = 18.dp
    val innerRadius = 6.dp
    val baseShape = when {
        count <= 1 -> RoundedCornerShape(outerRadius)

        index == 0 -> RoundedCornerShape(
            topStart = outerRadius,
            bottomStart = outerRadius,
            topEnd = innerRadius,
            bottomEnd = innerRadius,
        )

        index == count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            bottomStart = innerRadius,
            topEnd = outerRadius,
            bottomEnd = outerRadius,
        )

        else -> RoundedCornerShape(innerRadius)
    }
    val activeShape = RoundedCornerShape(14.dp)
    return defaultShapes.copy(
        shape = baseShape,
        selectedShape = activeShape,
        pressedShape = activeShape,
    )
}

private fun formatSheetDateTime(
    timestampMs: Long,
    todayLabel: String,
    yesterdayLabel: String,
): String? {
    if (timestampMs <= 0L) return null
    val dayPart = when {
        isSameDayAsToday(timestampMs) -> todayLabel
        isYesterday(timestampMs) -> yesterdayLabel
        else -> formatDownloadDateLabel(timestampMs)
    }
    val timePart = formatDownloadTime(timestampMs)
    return listOfNotNull(dayPart, timePart).joinToString(", ")
}

@ThemePreviews
@Composable
private fun DownloadDetailsBottomSheetContentPreview() {
    OopsTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            DownloadDetailsBottomSheetContent(
                record = DownloadRecord(
                    id = "1",
                    fileName = "Q4-Product-Roadmap.pdf",
                    url = "https://arc.net/files/Q4-Product-Roadmap.pdf",
                    mimeType = "application/pdf",
                    destinationUri = "content://downloads/1",
                    bytesDownloaded = 2_400_000L,
                    totalBytes = 2_400_000L,
                    status = DownloadStatus.COMPLETED,
                    createdAtEpochMs = 1_700_000_000_000L,
                    updatedAtEpochMs = 1_700_000_000_000L,
                ),
                onOpen = {},
                onShare = {},
                onDelete = {},
                onCopyLink = {},
                onRename = {},
                onOpenSourcePage = {},
                onShowFileLocation = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@ThemePreviews
@Composable
private fun DownloadDetailsBottomSheetDownloadingPreview() {
    OopsTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            DownloadDetailsBottomSheetContent(
                record = DownloadRecord(
                    id = "2",
                    fileName = "ambient-focus-mix.mp3",
                    url = "https://soundcloud.com/ambient-focus-mix.mp3",
                    mimeType = "audio/mpeg",
                    bytesDownloaded = 450_000L,
                    totalBytes = 1_000_000L,
                    status = DownloadStatus.DOWNLOADING,
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
                onOpen = {},
                onShare = {},
                onDelete = {},
                onCopyLink = {},
                onRename = {},
                onOpenSourcePage = {},
                onShowFileLocation = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@ThemePreviews
@Composable
private fun DownloadDetailsBottomSheetPausedPreview() {
    OopsTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            DownloadDetailsBottomSheetContent(
                record = DownloadRecord(
                    id = "3",
                    fileName = "design-tokens-2026.zip",
                    url = "https://cdn.example.org/design-tokens-2026.zip",
                    mimeType = "application/zip",
                    bytesDownloaded = 48_200_000L,
                    totalBytes = 120_000_000L,
                    status = DownloadStatus.PAUSED,
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
                onOpen = {},
                onShare = {},
                onDelete = {},
                onCopyLink = {},
                onRename = {},
                onOpenSourcePage = {},
                onShowFileLocation = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@ThemePreviews
@Composable
private fun DownloadDetailsBottomSheetFailedPreview() {
    OopsTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            DownloadDetailsBottomSheetContent(
                record = DownloadRecord(
                    id = "4",
                    fileName = "oops-browser-release.apk",
                    url = "https://github.com/oops-browser-release.apk",
                    mimeType = "application/vnd.android.package-archive",
                    bytesDownloaded = 12_000_000L,
                    totalBytes = 42_000_000L,
                    status = DownloadStatus.FAILED,
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
                onOpen = {},
                onShare = {},
                onDelete = {},
                onCopyLink = {},
                onRename = {},
                onOpenSourcePage = {},
                onShowFileLocation = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}
