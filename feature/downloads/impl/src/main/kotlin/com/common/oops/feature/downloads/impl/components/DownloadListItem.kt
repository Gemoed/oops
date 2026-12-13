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

import android.content.Context
import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.DownloadFailureReason
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.model.browser.DownloadStatus
import com.common.oops.feature.downloads.impl.DownloadFilterCategory
import com.common.oops.feature.downloads.impl.R
import com.common.oops.feature.downloads.impl.effectiveDownloadTimestampMs
import com.common.oops.feature.downloads.impl.filterCategory
import com.common.oops.feature.downloads.impl.formatDownloadTime

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun DownloadListItem(
    record: DownloadRecord,
    index: Int,
    count: Int,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit,
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onCancel: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val host = remember(record.url) { OopsUrlUtils.extractDisplayHost(record.url) }
    val timeLabel = remember(record.status, record.updatedAtEpochMs, record.createdAtEpochMs) {
        formatDownloadTime(effectiveDownloadTimestampMs(record))
    }
    val sizeText = remember(context, record.status, record.bytesDownloaded, record.totalBytes) {
        formatDownloadSize(context, record)
    }
    val statusText = if (record.status != DownloadStatus.COMPLETED) {
        stringResource(record.status.labelRes())
    } else {
        null
    }
    val subtitle = remember(statusText, sizeText, host, timeLabel) {
        listOfNotNull(
            statusText,
            sizeText,
            host.takeIf { it.isNotBlank() },
            timeLabel,
        ).joinToString(" · ")
    }

    val segmentedShapes = ListItemDefaults.segmentedShapes(index = index, count = count)
    val itemShape = if (isSelected) segmentedShapes.selectedShape else segmentedShapes.shape
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val supportingColor = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = itemShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = stringResource(R.string.feature_downloads_impl_select_item_hint),
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (!isSelected &&
                    (
                        record.status == DownloadStatus.DOWNLOADING ||
                            record.status == DownloadStatus.PAUSED ||
                            record.status == DownloadStatus.QUEUED
                        )
                ) {
                    val isActiveTransfer =
                        record.status == DownloadStatus.DOWNLOADING ||
                            record.status == DownloadStatus.QUEUED
                    FilledTonalIconToggleButton(
                        checked = isActiveTransfer,
                        onCheckedChange = { shouldResume ->
                            if (shouldResume) {
                                onResume()
                            } else {
                                onPause()
                            }
                        },
                        enabled = !isSelectionMode,
                        shapes = IconButtonDefaults.toggleableShapes(),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isActiveTransfer) OopsIcons.PauseFilled else OopsIcons.PlayArrowFilled,
                            ),
                            contentDescription = stringResource(
                                if (isActiveTransfer) {
                                    R.string.feature_downloads_impl_pause
                                } else {
                                    R.string.feature_downloads_impl_resume
                                },
                            ),
                        )
                    }
                } else {
                    DownloadFileIconBadge(
                        record = record,
                        isSelected = isSelected,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = record.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = supportingColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!isSelectionMode) {
                    DownloadItemTrailingActions(
                        status = record.status,
                        onCancel = onCancel,
                        onMenuClick = onMenuClick,
                    )
                }
            }

            if (record.status == DownloadStatus.DOWNLOADING ||
                record.status == DownloadStatus.PAUSED ||
                record.status == DownloadStatus.QUEUED
            ) {
                val isActiveTransfer =
                    record.status == DownloadStatus.DOWNLOADING ||
                        record.status == DownloadStatus.QUEUED
                val total = record.totalBytes
                val targetProgress = if (total != null && total > 0L) {
                    (record.bytesDownloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                } else {
                    Float.NaN
                }
                val animatedProgress by animateFloatAsState(
                    targetValue = if (targetProgress.isNaN()) 0f else targetProgress,
                    animationSpec = WavyProgressIndicatorDefaults.ProgressAnimationSpec,
                    label = "download_progress",
                )
                LinearWavyProgressIndicator(
                    progress = {
                        when {
                            !isActiveTransfer && targetProgress.isNaN() -> 0f
                            targetProgress.isNaN() -> Float.NaN
                            else -> animatedProgress
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    amplitude = if (isActiveTransfer) {
                        WavyProgressIndicatorDefaults.indicatorAmplitude
                    } else {
                        { 0f }
                    },
                    waveSpeed = if (isActiveTransfer) {
                        WavyProgressIndicatorDefaults.LinearDeterminateWavelength
                    } else {
                        0.dp
                    },
                    gapSize = 0.dp,
                    stopSize = 0.dp,
                )
            }
        }
    }
}

@Composable
private fun DownloadItemTrailingActions(
    status: DownloadStatus,
    onCancel: () -> Unit,
    onMenuClick: () -> Unit,
) {
    when (status) {
        DownloadStatus.DOWNLOADING,
        DownloadStatus.PAUSED,
        DownloadStatus.QUEUED,
        -> {
            IconButton(onClick = onCancel) {
                Icon(
                    painter = painterResource(OopsIcons.Close),
                    contentDescription = stringResource(R.string.feature_downloads_impl_cancel),
                )
            }
        }

        DownloadStatus.COMPLETED,
        DownloadStatus.FAILED,
        DownloadStatus.CANCELLED,
        -> {
            IconButton(onClick = onMenuClick) {
                Icon(
                    painter = painterResource(OopsIcons.MoreVert),
                    contentDescription = stringResource(R.string.feature_downloads_impl_more_options),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadFileIconBadge(
    record: DownloadRecord,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    badgeSize: Dp = 44.dp,
    iconSize: Dp = 20.dp,
) {
    val category = remember(record.mimeType, record.fileName) {
        record.filterCategory()
    }
    val categoryPolygon = downloadBadgePolygon(category = category)
    val morph = remember(categoryPolygon) {
        Morph(start = categoryPolygon, end = MaterialShapes.Circle)
    }
    val morphProgress by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "badge_shape_morph",
    )
    val shape = remember(morph) {
        MorphPolygonShape(morph = morph, progressProvider = { morphProgress })
    }
    val (targetContainerColor, targetContentColor) = downloadBadgeColors(
        category = category,
        isSelected = isSelected,
    )
    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "badge_container_color",
    )
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "badge_content_color",
    )
    val iconRes = if (isSelected) {
        OopsIcons.Check
    } else {
        remember(record.mimeType, record.fileName) {
            downloadFileTypeIcon(
                mimeType = record.mimeType,
                fileName = record.fileName,
            )
        }
    }

    Surface(
        modifier = modifier.size(badgeSize),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun downloadBadgePolygon(
    category: DownloadFilterCategory,
): RoundedPolygon = when (category) {
    DownloadFilterCategory.DOCUMENTS -> MaterialShapes.Cookie7Sided

    DownloadFilterCategory.IMAGES -> MaterialShapes.Clover4Leaf

    DownloadFilterCategory.AUDIO -> MaterialShapes.Cookie9Sided

    DownloadFilterCategory.VIDEO -> MaterialShapes.Gem

    DownloadFilterCategory.OTHER,
    DownloadFilterCategory.ALL,
    -> MaterialShapes.SoftBurst
}

private class MorphPolygonShape(
    private val morph: Morph,
    private val progressProvider: () -> Float,
) : Shape {
    private val matrix = Matrix()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = morph.toPath(progress = progressProvider()).asComposePath()
        matrix.reset()
        matrix.scale(size.width, size.height)
        path.transform(matrix)
        return Outline.Generic(path)
    }
}

@Composable
private fun downloadBadgeColors(
    category: DownloadFilterCategory,
    isSelected: Boolean,
): Pair<Color, Color> {
    if (isSelected) {
        return MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
    }
    return when (category) {
        DownloadFilterCategory.DOCUMENTS ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer

        DownloadFilterCategory.IMAGES ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer

        DownloadFilterCategory.AUDIO ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer

        DownloadFilterCategory.VIDEO ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer

        DownloadFilterCategory.OTHER,
        DownloadFilterCategory.ALL,
        ->
            MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

internal fun formatDownloadSize(
    context: Context,
    record: DownloadRecord,
): String? {
    if (record.status == DownloadStatus.COMPLETED) {
        val total = record.totalBytes?.takeIf { it > 0L } ?: record.bytesDownloaded.takeIf { it > 0L }
        return total?.let { Formatter.formatShortFileSize(context, it) }
    }
    val downloadedStr = Formatter.formatShortFileSize(context, record.bytesDownloaded)
    val total = record.totalBytes
    return if (total != null && total > 0L) {
        "$downloadedStr / ${Formatter.formatShortFileSize(context, total)}"
    } else if (record.bytesDownloaded > 0L) {
        downloadedStr
    } else {
        null
    }
}

/**
 * Maps a download's MIME type and file name to an outlined Material Symbols icon matching Firefox for Android.
 */
@DrawableRes
internal fun downloadFileTypeIcon(mimeType: String?, fileName: String?): Int {
    val contentTypeIcon = mimeType?.let { contentType ->
        when {
            contentType.contains("image/", ignoreCase = true) -> OopsIcons.Image

            contentType.contains("audio/", ignoreCase = true) -> OopsIcons.MusicNote

            contentType.contains("video/", ignoreCase = true) -> OopsIcons.Movie

            contentType.contains("application/", ignoreCase = true) -> {
                when {
                    contentType.contains("rar", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("zip", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("7z", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("tar", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("freearc", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("gzip", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("octet-stream", ignoreCase = true) -> null
                    contentType.contains("vnd.android.package-archive", ignoreCase = true) -> null
                    else -> OopsIcons.Description
                }
            }

            contentType.contains("text/", ignoreCase = true) -> OopsIcons.Description

            else -> null
        }
    }

    return contentTypeIcon ?: when {
        fileName?.endsWith("apk", ignoreCase = true) == true -> OopsIcons.Android
        fileName?.endsWith("zip", ignoreCase = true) == true -> OopsIcons.FolderZip
        fileName?.endsWith("pdf", ignoreCase = true) == true -> OopsIcons.Description
        else -> OopsIcons.Draft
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@ThemePreviews
@Composable
private fun DownloadListItemActiveStatesPreview() {
    OopsTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            DownloadListItem(
                record = DownloadRecord(
                    id = "1",
                    fileName = "ambient-focus-mix.mp3",
                    url = "https://soundcloud.com/ambient-focus-mix.mp3",
                    mimeType = "audio/mpeg",
                    bytesDownloaded = 450_000L,
                    totalBytes = 1_000_000L,
                    status = DownloadStatus.DOWNLOADING,
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
                index = 0,
                count = 3,
                isSelected = false,
                isSelectionMode = false,
                onClick = {},
                onLongClick = {},
                onMenuClick = {},
            )
            DownloadListItem(
                record = DownloadRecord(
                    id = "2",
                    fileName = "product-demo-1080p.mp4",
                    url = "https://cdn.example.org/product-demo-1080p.mp4",
                    mimeType = "video/mp4",
                    bytesDownloaded = 0L,
                    totalBytes = null,
                    status = DownloadStatus.QUEUED,
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
                index = 1,
                count = 3,
                isSelected = false,
                isSelectionMode = false,
                onClick = {},
                onLongClick = {},
                onMenuClick = {},
            )
            DownloadListItem(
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
                index = 2,
                count = 3,
                isSelected = false,
                isSelectionMode = false,
                onClick = {},
                onLongClick = {},
                onMenuClick = {},
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@ThemePreviews
@Composable
private fun DownloadListItemCompletedAndTerminalStatesPreview() {
    OopsTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            DownloadListItem(
                record = DownloadRecord(
                    id = "4",
                    fileName = "Q4-Product-Roadmap.pdf",
                    url = "https://arc.net/Q4-Product-Roadmap.pdf",
                    mimeType = "application/pdf",
                    destinationUri = "content://downloads/4",
                    bytesDownloaded = 2_400_000L,
                    totalBytes = 2_400_000L,
                    status = DownloadStatus.COMPLETED,
                    createdAtEpochMs = 1_700_000_000_000L,
                    updatedAtEpochMs = 1_700_000_000_000L,
                ),
                index = 0,
                count = 4,
                isSelected = false,
                isSelectionMode = false,
                onClick = {},
                onLongClick = {},
                onMenuClick = {},
            )
            DownloadListItem(
                record = DownloadRecord(
                    id = "5",
                    fileName = "IMG_8492_sunset.png",
                    url = "https://unsplash.com/IMG_8492_sunset.png",
                    mimeType = "image/png",
                    destinationUri = "content://downloads/5",
                    bytesDownloaded = 8_100_000L,
                    totalBytes = 8_100_000L,
                    status = DownloadStatus.COMPLETED,
                    createdAtEpochMs = 1_700_000_000_000L,
                    updatedAtEpochMs = 1_700_000_000_000L,
                ),
                index = 1,
                count = 4,
                isSelected = true,
                isSelectionMode = true,
                onClick = {},
                onLongClick = {},
                onMenuClick = {},
            )
            DownloadListItem(
                record = DownloadRecord(
                    id = "6",
                    fileName = "oops-browser-release.apk",
                    url = "https://github.com/oops-browser-release.apk",
                    mimeType = "application/vnd.android.package-archive",
                    bytesDownloaded = 12_000_000L,
                    totalBytes = 42_000_000L,
                    status = DownloadStatus.FAILED,
                    failureReason = DownloadFailureReason.NETWORK_ERROR,
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
                index = 2,
                count = 4,
                isSelected = false,
                isSelectionMode = false,
                onClick = {},
                onLongClick = {},
                onMenuClick = {},
            )
            DownloadListItem(
                record = DownloadRecord(
                    id = "7",
                    fileName = "wallpaper-4k.webp",
                    url = "https://unsplash.com/wallpaper-4k.webp",
                    mimeType = "image/webp",
                    bytesDownloaded = 1_200_000L,
                    totalBytes = 5_400_000L,
                    status = DownloadStatus.CANCELLED,
                    createdAtEpochMs = 1_700_000_000_000L,
                ),
                index = 3,
                count = 4,
                isSelected = false,
                isSelectionMode = false,
                onClick = {},
                onLongClick = {},
                onMenuClick = {},
            )
        }
    }
}
