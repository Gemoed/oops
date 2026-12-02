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
package com.common.lore.feature.extensions.impl.manager

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionDisabledReason
import com.common.lore.core.model.data.PendingExtensionUpdate
import com.common.lore.feature.extensions.impl.R
import com.common.lore.feature.extensions.impl.components.DisabledReasonBanner
import com.common.lore.feature.extensions.impl.components.ExtensionIcon
import com.common.lore.feature.extensions.impl.components.ExtensionsSectionGroup
import com.common.lore.feature.extensions.impl.components.ExtensionsSegmentedContentPadding
import com.common.lore.feature.extensions.impl.components.ExtensionsSubPageScaffold
import com.common.lore.feature.extensions.impl.components.PendingUpdateBanner
import com.common.lore.feature.extensions.impl.components.RemoveExtensionDialog
import com.common.lore.feature.extensions.impl.components.extensionsLazyListContentPadding
import com.common.lore.feature.extensions.impl.components.extensionsSegmentedColors

private const val AMO_ANDROID_STORE_URL = "https://addons.mozilla.org/android/"

@Composable
internal fun ExtensionsManagerRoute(
    onNavigateBack: () -> Unit,
    onOpenInstalledExtension: (String) -> Unit,
    onOpenExtensionDetails: (String) -> Unit,
    onOpenUrlInNewTab: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExtensionsManagerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ExtensionsManagerScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onOpenInstalledExtension = onOpenInstalledExtension,
        onOpenExtensionDetails = onOpenExtensionDetails,
        onInstallRecommended = viewModel::onInstallRecommended,
        onRequestRemove = viewModel::onRequestRemove,
        onConfirmRemove = viewModel::onConfirmRemove,
        onDismissRemove = viewModel::onDismissRemoveDialog,
        onReviewPendingUpdate = viewModel::onReviewPendingUpdate,
        onDismissPendingUpdate = viewModel::onDismissPendingUpdate,
        onRestartProcess = viewModel::onRestartExtensionsProcess,
        onFindMoreExtensions = { onOpenUrlInNewTab(AMO_ANDROID_STORE_URL) },
        onOpenUrlInNewTab = onOpenUrlInNewTab,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExtensionsManagerScreen(
    uiState: ExtensionsManagerUiState,
    onNavigateBack: () -> Unit,
    onOpenInstalledExtension: (String) -> Unit,
    onOpenExtensionDetails: (String) -> Unit,
    onInstallRecommended: (Extension) -> Unit,
    onRequestRemove: (Extension) -> Unit,
    onConfirmRemove: () -> Unit,
    onDismissRemove: () -> Unit,
    onReviewPendingUpdate: (String) -> Unit,
    onDismissPendingUpdate: (String) -> Unit,
    onRestartProcess: () -> Unit,
    onFindMoreExtensions: () -> Unit,
    onOpenUrlInNewTab: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ExtensionsSubPageScaffold(
        title = stringResource(R.string.feature_extensions_impl_title),
        subtitle = stringResource(R.string.feature_extensions_impl_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        when (uiState) {
            ExtensionsManagerUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is ExtensionsManagerUiState.Content -> {
                val overview = uiState.overview
                val itemColors = extensionsSegmentedColors()

                uiState.pendingRemovalExtension?.let { target ->
                    RemoveExtensionDialog(
                        extensionName = target.displayName(),
                        onConfirmRemove = onConfirmRemove,
                        onDismiss = onDismissRemove,
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = extensionsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (overview.processState.isProcessDisabled) {
                        item(key = "process-disabled-banner") {
                            ProcessDisabledBanner(onRestart = onRestartProcess)
                        }
                    }

                    if (uiState.isRefreshingCatalog && overview.recommended.isEmpty()) {
                        item(key = "catalog-loading") {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }

                    if (overview.enabled.isNotEmpty()) {
                        item(key = "section-enabled") {
                            ExtensionsSectionGroup(
                                title = stringResource(R.string.feature_extensions_impl_section_enabled),
                            ) {
                                overview.enabled.forEachIndexed { index, ext ->
                                    InstalledExtensionRow(
                                        extension = ext,
                                        pendingUpdate = overview.pendingUpdates[ext.id],
                                        index = index,
                                        count = overview.enabled.size,
                                        itemColors = itemColors,
                                        onClick = { onOpenInstalledExtension(ext.id) },
                                        onRemove = { onRequestRemove(ext) },
                                        onReviewUpdate = { onReviewPendingUpdate(ext.id) },
                                        onDismissUpdate = { onDismissPendingUpdate(ext.id) },
                                        onOpenUrl = onOpenUrlInNewTab,
                                    )
                                }
                            }
                        }
                    }

                    if (overview.disabled.isNotEmpty()) {
                        item(key = "section-disabled") {
                            ExtensionsSectionGroup(
                                title = stringResource(R.string.feature_extensions_impl_section_disabled),
                            ) {
                                overview.disabled.forEachIndexed { index, ext ->
                                    InstalledExtensionRow(
                                        extension = ext,
                                        pendingUpdate = overview.pendingUpdates[ext.id],
                                        index = index,
                                        count = overview.disabled.size,
                                        itemColors = itemColors,
                                        onClick = { onOpenInstalledExtension(ext.id) },
                                        onRemove = { onRequestRemove(ext) },
                                        onReviewUpdate = { onReviewPendingUpdate(ext.id) },
                                        onDismissUpdate = { onDismissPendingUpdate(ext.id) },
                                        onOpenUrl = onOpenUrlInNewTab,
                                    )
                                }
                            }
                        }
                    }

                    if (overview.recommended.isNotEmpty()) {
                        item(key = "section-recommended") {
                            ExtensionsSectionGroup(
                                title = stringResource(R.string.feature_extensions_impl_section_recommended),
                            ) {
                                overview.recommended.forEachIndexed { index, ext ->
                                    RecommendedExtensionRow(
                                        extension = ext,
                                        index = index,
                                        count = overview.recommended.size,
                                        itemColors = itemColors,
                                        onClick = { onOpenExtensionDetails(ext.id) },
                                        onInstall = { onInstallRecommended(ext) },
                                    )
                                }
                            }
                        }
                    }

                    item(key = "find-more-footer") {
                        SegmentedListItem(
                            onClick = onFindMoreExtensions,
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = itemColors,
                            contentPadding = ExtensionsSegmentedContentPadding,
                            leadingContent = {
                                Icon(
                                    painter = painterResource(LoreIcons.Puzzle),
                                    contentDescription = null,
                                )
                            },
                            trailingContent = {
                                Icon(
                                    painter = painterResource(LoreIcons.SquareArrowTopRight),
                                    contentDescription = null,
                                )
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.feature_extensions_impl_find_more),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProcessDisabledBanner(
    onRestart: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(LoreIcons.ExclamationTriangleFilled),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.feature_extensions_impl_process_disabled_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = stringResource(R.string.feature_extensions_impl_process_disabled_body),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = onRestart) {
                Text(text = stringResource(R.string.feature_extensions_impl_restart_extensions))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InstalledExtensionRow(
    extension: Extension,
    pendingUpdate: PendingExtensionUpdate?,
    index: Int,
    count: Int,
    itemColors: androidx.compose.material3.ListItemColors,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onReviewUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val summary = extension.displaySummary()
    val disabledReason = extension.installedState?.disabledReason
        ?.takeIf { it != ExtensionDisabledReason.USER_REQUESTED }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SegmentedListItem(
            onClick = onClick,
            shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
            colors = itemColors,
            contentPadding = ExtensionsSegmentedContentPadding,
            leadingContent = {
                ExtensionIcon(extension = extension)
            },
            supportingContent = if (summary.isNotBlank()) {
                {
                    Text(
                        text = summary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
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
                    if (extension.isAllowedInPrivateBrowsing) {
                        Icon(
                            painter = painterResource(LoreIcons.AnonymousFilled),
                            contentDescription = stringResource(R.string.feature_extensions_impl_private_browsing_badge),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onRemove) {
                        Icon(
                            painter = painterResource(LoreIcons.TrashCan),
                            contentDescription = stringResource(R.string.feature_extensions_impl_remove),
                        )
                    }
                }
            },
        ) {
            Text(
                text = extension.displayName(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium,
            )
        }

        if (disabledReason != null) {
            DisabledReasonBanner(
                extension = extension,
                reason = disabledReason,
                onOpenUrl = onOpenUrl,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (pendingUpdate?.needsAttention == true) {
            PendingUpdateBanner(
                extensionName = extension.displayName(),
                onReviewChanges = onReviewUpdate,
                onDismiss = onDismissUpdate,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecommendedExtensionRow(
    extension: Extension,
    index: Int,
    count: Int,
    itemColors: androidx.compose.material3.ListItemColors,
    onClick: () -> Unit,
    onInstall: () -> Unit,
) {
    val summary = extension.displaySummary()
    val rating = extension.rating
    val name = extension.displayName()

    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = itemColors,
        contentPadding = ExtensionsSegmentedContentPadding,
        leadingContent = {
            ExtensionIcon(extension = extension)
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (summary.isNotBlank()) {
                    Text(
                        text = summary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (rating != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(LoreIcons.StarFilled),
                            contentDescription = stringResource(
                                R.string.feature_extensions_impl_rating_cd,
                                rating.average,
                                rating.reviews,
                            ),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(
                                R.string.feature_extensions_impl_rating_reviews,
                                rating.average,
                                rating.reviews,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        trailingContent = {
            FilledTonalIconButton(onClick = onInstall) {
                Icon(
                    painter = painterResource(LoreIcons.Plus),
                    contentDescription = stringResource(R.string.feature_extensions_impl_install_action, name),
                )
            }
        },
    ) {
        Text(
            text = name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Medium,
        )
    }
}
