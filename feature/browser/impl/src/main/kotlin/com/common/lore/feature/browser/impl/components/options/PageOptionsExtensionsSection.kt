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
package com.common.lore.feature.browser.impl.components.options

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.domain.extensions.PageOptionsExtensionActionItem
import com.common.lore.core.domain.extensions.PageOptionsExtensionsState
import com.common.lore.core.model.data.Extension
import com.common.lore.feature.browser.impl.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private const val AMO_DISCOVER_URL = "https://addons.mozilla.org/android/"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PageOptionsExtensionsSection(
    extensionsStateFlow: StateFlow<PageOptionsExtensionsState>,
    rowItemColors: ListItemColors,
    onEnsureCatalogLoaded: () -> Unit,
    onTriggerAction: (extensionId: String, isPageAction: Boolean) -> Unit,
    onOpenInstalledExtension: (String) -> Unit,
    onOpenExtensionDetails: (String) -> Unit,
    onQuickInstallExtension: (Extension) -> Unit,
    onOpenManageExtensions: () -> Unit,
    onOpenDiscoverExtensions: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by extensionsStateFlow.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onEnsureCatalogLoaded()
    }

    val subtitle = when {
        state.isProcessDisabled ->
            stringResource(R.string.feature_browser_impl_extensions_temporarily_disabled)

        state.pendingUpdateExtensionNames.isNotEmpty() ->
            stringResource(
                R.string.feature_browser_impl_extensions_review_update,
                state.pendingUpdateExtensionNames.joinToString(", "),
            )

        state.activeActions.isNotEmpty() ->
            state.activeActions.joinToString(", ") { it.actionTitle }

        !state.hasInstalledExtensions && state.recommendedExtensions.isNotEmpty() ->
            stringResource(R.string.feature_browser_impl_extensions_try_recommended)

        else ->
            stringResource(R.string.feature_browser_impl_extensions_none_enabled)
    }

    val isExpandable = state.activeActions.isNotEmpty() ||
        (!state.hasInstalledExtensions && state.recommendedExtensions.isNotEmpty()) ||
        state.hasInstalledExtensions

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        SegmentedListItem(
            onClick = {
                if (isExpandable) {
                    expanded = !expanded
                } else {
                    onOpenManageExtensions()
                }
            },
            shapes = ListItemDefaults.segmentedShapes(
                index = 0,
                count = if (expanded) 2 else 1,
            ),
            colors = rowItemColors,
            leadingContent = {
                Icon(
                    painter = painterResource(
                        if (state.isProcessDisabled) LoreIcons.ExclamationTriangleFilled else LoreIcons.Puzzle,
                    ),
                    contentDescription = null,
                    tint = if (state.isProcessDisabled) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            },
            supportingContent = {
                Text(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.pendingUpdateExtensionNames.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary),
                        )
                    }
                    if (state.activeActions.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = state.activeActions.size.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Icon(
                        painter = painterResource(
                            if (expanded) LoreIcons.ChevronUp else LoreIcons.ChevronDown,
                        ),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            },
        ) {
            Text(text = stringResource(R.string.feature_browser_impl_menu_extensions))
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                if (state.activeActions.isNotEmpty()) {
                    val total = state.activeActions.size + 1
                    state.activeActions.forEachIndexed { idx, action ->
                        ExtensionActionMenuRow(
                            item = action,
                            index = idx,
                            count = total,
                            rowItemColors = rowItemColors,
                            onTrigger = { onTriggerAction(action.extensionId, action.isPageAction) },
                            onOpenSettings = { onOpenInstalledExtension(action.extensionId) },
                        )
                    }
                    ExtensionFooterMenuRow(
                        label = stringResource(R.string.feature_browser_impl_extensions_manage),
                        index = total - 1,
                        count = total,
                        rowItemColors = rowItemColors,
                        onClick = onOpenManageExtensions,
                    )
                } else if (!state.hasInstalledExtensions && state.recommendedExtensions.isNotEmpty()) {
                    val total = state.recommendedExtensions.size + 1
                    state.recommendedExtensions.forEachIndexed { idx, rec ->
                        RecommendedMenuRow(
                            extension = rec,
                            index = idx,
                            count = total,
                            rowItemColors = rowItemColors,
                            onOpenDetails = { onOpenExtensionDetails(rec.id) },
                            onQuickInstall = { onQuickInstallExtension(rec) },
                        )
                    }
                    ExtensionFooterMenuRow(
                        label = stringResource(R.string.feature_browser_impl_extensions_discover_more),
                        index = total - 1,
                        count = total,
                        rowItemColors = rowItemColors,
                        onClick = { onOpenDiscoverExtensions(AMO_DISCOVER_URL) },
                    )
                } else {
                    ExtensionFooterMenuRow(
                        label = stringResource(R.string.feature_browser_impl_extensions_manage),
                        index = 0,
                        count = 1,
                        rowItemColors = rowItemColors,
                        onClick = onOpenManageExtensions,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExtensionActionMenuRow(
    item: PageOptionsExtensionActionItem,
    index: Int,
    count: Int,
    rowItemColors: ListItemColors,
    onTrigger: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    SegmentedListItem(
        onClick = onTrigger,
        enabled = item.enabled,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = rowItemColors,
        leadingContent = {
            if (item.iconBytes != null) {
                AsyncImage(
                    model = item.iconBytes,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
            } else {
                Icon(
                    painter = painterResource(LoreIcons.PuzzleFilled),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
        supportingContent = if (item.hasPendingUpdateAttention) {
            {
                Text(
                    text = stringResource(R.string.feature_browser_impl_extensions_review_settings),
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        } else {
            null
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item.badgeText?.takeIf { it.isNotBlank() }?.let { badge ->
                    val bgColor = item.badgeBackgroundColor?.let { Color(it) }
                        ?: MaterialTheme.colorScheme.primaryContainer
                    val fgColor = item.badgeTextColor?.let { Color(it) }
                        ?: MaterialTheme.colorScheme.onPrimaryContainer
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = bgColor,
                        contentColor = fgColor,
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        painter = painterResource(LoreIcons.SettingsGearFilled),
                        contentDescription = stringResource(
                            R.string.feature_browser_impl_extensions_settings_cd,
                            item.extensionName,
                        ),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
    ) {
        Text(
            text = item.actionTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecommendedMenuRow(
    extension: Extension,
    index: Int,
    count: Int,
    rowItemColors: ListItemColors,
    onOpenDetails: () -> Unit,
    onQuickInstall: () -> Unit,
) {
    val name = extension.displayName()
    val summary = extension.displaySummary()
    val iconModel: Any? = extension.iconBytes ?: extension.iconUrl.takeIf { it.isNotBlank() }

    SegmentedListItem(
        onClick = onOpenDetails,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = rowItemColors,
        leadingContent = {
            if (iconModel != null) {
                AsyncImage(
                    model = iconModel,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
            } else {
                Icon(
                    painter = painterResource(LoreIcons.Puzzle),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
        supportingContent = if (summary.isNotBlank()) {
            {
                Text(
                    text = summary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            null
        },
        trailingContent = {
            FilledTonalIconButton(
                onClick = onQuickInstall,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    painter = painterResource(LoreIcons.Plus),
                    contentDescription = stringResource(
                        R.string.feature_browser_impl_extensions_install_cd,
                        name,
                    ),
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    ) {
        Text(
            text = name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExtensionFooterMenuRow(
    label: String,
    index: Int,
    count: Int,
    rowItemColors: ListItemColors,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = rowItemColors,
        trailingContent = {
            Icon(
                painter = painterResource(LoreIcons.ChevronRight),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        },
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.Medium,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@ThemePreviews
@Composable
private fun PageOptionsExtensionsSectionPreview() {
    val flow = remember {
        MutableStateFlow(
            PageOptionsExtensionsState(
                hasInstalledExtensions = true,
                activeActions = listOf(
                    PageOptionsExtensionActionItem(
                        extensionId = "uBlock0@raymondhill.net",
                        extensionName = "uBlock Origin",
                        actionTitle = "uBlock Origin",
                        isPageAction = false,
                        enabled = true,
                        iconBytes = null,
                        badgeText = "12",
                        badgeTextColor = null,
                        badgeBackgroundColor = null,
                        hasPendingUpdateAttention = false,
                    ),
                ),
            ),
        )
    }
    LoreTheme {
        PageOptionsExtensionsSection(
            extensionsStateFlow = flow,
            rowItemColors = ListItemDefaults.segmentedColors(),
            onEnsureCatalogLoaded = {},
            onTriggerAction = { _, _ -> },
            onOpenInstalledExtension = {},
            onOpenExtensionDetails = {},
            onQuickInstallExtension = {},
            onOpenManageExtensions = {},
            onOpenDiscoverExtensions = {},
        )
    }
}
