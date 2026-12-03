/*
 * Copyright 2026 Lore Project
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
package com.common.lore.feature.settings.impl.privacy

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.TrackingProtectionLevel
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.labelRes

private data class BlockedContentItem(
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
)

@Composable
internal fun TrackingProtectionInfoSettingsRoute(
    level: TrackingProtectionLevel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TrackingProtectionInfoSettingsScreen(
        level = level,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TrackingProtectionInfoSettingsScreen(
    level: TrackingProtectionLevel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val subtitleRes = when (level) {
        TrackingProtectionLevel.STRICT -> R.string.feature_settings_impl_etp_strict_info_subtitle
        else -> R.string.feature_settings_impl_etp_standard_info_subtitle
    }
    val blockedItems = blockedContentFor(level)

    SettingsSubPageScaffold(
        title = stringResource(level.labelRes()),
        subtitle = stringResource(subtitleRes),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
        ) {
            item(key = "segment-blocked-content") {
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    blockedItems.forEachIndexed { index, item ->
                        val shape = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = blockedItems.size,
                        ).shape
                        ListItem(
                            supportingContent = {
                                Text(text = stringResource(item.descRes))
                            },
                            colors = ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape),
                        ) {
                            Text(text = stringResource(item.titleRes))
                        }
                    }
                }
            }
        }
    }
}

private fun blockedContentFor(level: TrackingProtectionLevel): List<BlockedContentItem> = when (level) {
    TrackingProtectionLevel.STRICT -> listOf(
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_social,
            descRes = R.string.feature_settings_impl_etp_block_social_desc,
        ),
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_cookies,
            descRes = R.string.feature_settings_impl_etp_block_cookies_strict_desc,
        ),
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_content,
            descRes = R.string.feature_settings_impl_etp_block_content_strict_desc,
        ),
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_cryptominers,
            descRes = R.string.feature_settings_impl_etp_block_cryptominers_desc,
        ),
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_fingerprinters,
            descRes = R.string.feature_settings_impl_etp_block_fingerprinters_desc,
        ),
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_redirects,
            descRes = R.string.feature_settings_impl_etp_block_redirects_desc,
        ),
    )

    TrackingProtectionLevel.STANDARD,
    TrackingProtectionLevel.OFF,
    -> listOf(
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_social,
            descRes = R.string.feature_settings_impl_etp_block_social_desc,
        ),
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_cookies,
            descRes = R.string.feature_settings_impl_etp_block_cookies_standard_desc,
        ),
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_content,
            descRes = R.string.feature_settings_impl_etp_block_content_standard_desc,
        ),
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_cryptominers,
            descRes = R.string.feature_settings_impl_etp_block_cryptominers_desc,
        ),
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_fingerprinters,
            descRes = R.string.feature_settings_impl_etp_block_fingerprinters_desc,
        ),
        BlockedContentItem(
            titleRes = R.string.feature_settings_impl_etp_block_redirects,
            descRes = R.string.feature_settings_impl_etp_block_redirects_desc,
        ),
    )
}

@ThemePreviews
@Composable
private fun TrackingProtectionInfoSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            TrackingProtectionInfoSettingsScreen(
                level = TrackingProtectionLevel.STANDARD,
                onNavigateBack = {},
            )
        }
    }
}
