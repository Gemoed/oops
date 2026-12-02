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
package com.common.lore.feature.browser.impl.components.contextmenu

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.ContextElementType
import com.common.lore.core.model.browser.ContextMenuTarget
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.components.LoreBottomSheet

private data class ContextMenuActionItem(
    @DrawableRes val icon: Int,
    @StringRes val labelRes: Int,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WebContextMenuSheet(
    target: ContextMenuTarget,
    onDismiss: () -> Unit,
    onOpenInNewTab: (String) -> Unit,
    onOpenInPrivateTab: (String) -> Unit,
    onCopyLink: (String) -> Unit,
    onCopyCleanLink: (String) -> Unit,
    onShareLink: (String) -> Unit,
    onDownloadUrl: (String) -> Unit,
    onCopyImageLocation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val itemColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val actions = buildList {
        val linkUrl = target.linkUrl
        val srcUrl = target.srcUrl
        if (!linkUrl.isNullOrBlank()) {
            if (!target.isPrivate) {
                add(ContextMenuActionItem(LoreIcons.Plus, R.string.feature_browser_impl_context_open_new_tab) { onOpenInNewTab(linkUrl) })
            }
            add(ContextMenuActionItem(LoreIcons.Anonymous, R.string.feature_browser_impl_context_open_private_tab) { onOpenInPrivateTab(linkUrl) })
            add(ContextMenuActionItem(LoreIcons.ChainLink, R.string.feature_browser_impl_context_copy_link) { onCopyLink(linkUrl) })
            add(ContextMenuActionItem(LoreIcons.BroomSparkleFilled, R.string.feature_browser_impl_context_copy_clean_link) { onCopyCleanLink(linkUrl) })
            add(ContextMenuActionItem(LoreIcons.ShareAndroid, R.string.feature_browser_impl_context_share_link) { onShareLink(linkUrl) })
            add(ContextMenuActionItem(LoreIcons.DownloadFilled, R.string.feature_browser_impl_context_download_link) { onDownloadUrl(linkUrl) })
        }
        if (!srcUrl.isNullOrBlank()) {
            if (target.elementType == ContextElementType.IMAGE || target.elementType == ContextElementType.LINKED_IMAGE) {
                add(ContextMenuActionItem(LoreIcons.ImagesFilled, R.string.feature_browser_impl_context_open_image) { onOpenInNewTab(srcUrl) })
                add(ContextMenuActionItem(LoreIcons.DownloadFilled, R.string.feature_browser_impl_context_save_image) { onDownloadUrl(srcUrl) })
                add(ContextMenuActionItem(LoreIcons.Clipboard, R.string.feature_browser_impl_context_copy_image_location) { onCopyImageLocation(srcUrl) })
            } else if (linkUrl.isNullOrBlank()) {
                add(ContextMenuActionItem(LoreIcons.DownloadFilled, R.string.feature_browser_impl_context_download_link) { onDownloadUrl(srcUrl) })
                add(ContextMenuActionItem(LoreIcons.ChainLink, R.string.feature_browser_impl_context_copy_link) { onCopyLink(srcUrl) })
            }
        }
    }

    LoreBottomSheet(
        onDismiss = onDismiss,
        containerColor = if (target.isPrivate) {
            MaterialTheme.colorScheme.surfaceDim
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val headerTitle = target.titleOrAlt ?: target.linkText
            val headerUrl = target.linkUrl ?: target.srcUrl.orEmpty()
            Column(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (!headerTitle.isNullOrBlank()) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = headerUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                actions.forEachIndexed { index, action ->
                    SegmentedListItem(
                        onClick = action.onClick,
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = actions.size),
                        colors = itemColors,
                        leadingContent = {
                            Icon(
                                painter = painterResource(action.icon),
                                contentDescription = null,
                            )
                        },
                    ) {
                        Text(text = stringResource(action.labelRes))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp + navBarBottomPadding))
        }
    }
}

@ThemePreviews
@Composable
private fun WebContextMenuSheetLinkPreview() {
    LoreTheme {
        WebContextMenuSheet(
            target = ContextMenuTarget(
                requestId = "1",
                tabId = "tab-1",
                isPrivate = false,
                elementType = ContextElementType.LINK_ONLY,
                pageUrl = "https://example.org",
                linkUrl = "https://example.org/article?utm_source=feed&id=42",
                linkText = "Read the full article",
            ),
            onDismiss = {},
            onOpenInNewTab = {},
            onOpenInPrivateTab = {},
            onCopyLink = {},
            onCopyCleanLink = {},
            onShareLink = {},
            onDownloadUrl = {},
            onCopyImageLocation = {},
        )
    }
}

@ThemePreviews
@Composable
private fun WebContextMenuSheetLinkedImagePreview() {
    LoreTheme {
        WebContextMenuSheet(
            target = ContextMenuTarget(
                requestId = "2",
                tabId = "tab-1",
                isPrivate = true,
                elementType = ContextElementType.LINKED_IMAGE,
                pageUrl = "https://example.org",
                linkUrl = "https://example.org/gallery",
                srcUrl = "https://example.org/photo.jpg",
                titleOrAlt = "Landscape photo",
            ),
            onDismiss = {},
            onOpenInNewTab = {},
            onOpenInPrivateTab = {},
            onCopyLink = {},
            onCopyCleanLink = {},
            onShareLink = {},
            onDownloadUrl = {},
            onCopyImageLocation = {},
        )
    }
}
