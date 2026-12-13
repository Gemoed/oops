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
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.feature.downloads.impl.DownloadFilterCategory
import com.common.oops.feature.downloads.impl.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadsFilterChipsRow(
    selectedFilter: DownloadFilterCategory,
    onSelectFilter: (DownloadFilterCategory) -> Unit,
    modifier: Modifier = Modifier,
    availableFilters: List<DownloadFilterCategory> = DownloadFilterCategory.entries,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            availableFilters.forEach { category ->
                val isSelected = selectedFilter == category
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        val next = if (isSelected && category != DownloadFilterCategory.ALL) {
                            DownloadFilterCategory.ALL
                        } else {
                            category
                        }
                        onSelectFilter(next)
                    },
                    label = { Text(text = stringResource(category.labelRes())) },
                    shapes = FilterChipDefaults.shapes(),
                    leadingIcon = {
                        Icon(
                            painter = painterResource(
                                if (isSelected) OopsIcons.Check else category.iconRes(),
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    },
                )
            }
        }
    }
}

@DrawableRes
private fun DownloadFilterCategory.iconRes(): Int = when (this) {
    DownloadFilterCategory.ALL -> OopsIcons.Apps
    DownloadFilterCategory.DOCUMENTS -> OopsIcons.Description
    DownloadFilterCategory.IMAGES -> OopsIcons.Image
    DownloadFilterCategory.AUDIO -> OopsIcons.MusicNote
    DownloadFilterCategory.VIDEO -> OopsIcons.Movie
    DownloadFilterCategory.OTHER -> OopsIcons.Draft
}

@StringRes
private fun DownloadFilterCategory.labelRes(): Int = when (this) {
    DownloadFilterCategory.ALL -> R.string.feature_downloads_impl_filter_all
    DownloadFilterCategory.DOCUMENTS -> R.string.feature_downloads_impl_filter_documents
    DownloadFilterCategory.IMAGES -> R.string.feature_downloads_impl_filter_images
    DownloadFilterCategory.AUDIO -> R.string.feature_downloads_impl_filter_audio
    DownloadFilterCategory.VIDEO -> R.string.feature_downloads_impl_filter_video
    DownloadFilterCategory.OTHER -> R.string.feature_downloads_impl_filter_other
}

@ThemePreviews
@Composable
private fun DownloadsFilterChipsRowPreview() {
    OopsTheme {
        DownloadsFilterChipsRow(
            selectedFilter = DownloadFilterCategory.DOCUMENTS,
            onSelectFilter = {},
        )
    }
}
