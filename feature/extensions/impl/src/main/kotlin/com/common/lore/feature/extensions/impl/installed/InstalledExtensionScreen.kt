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
package com.common.lore.feature.extensions.impl.installed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.data.ExtensionDisabledReason
import com.common.lore.core.model.data.ExtensionIncognitoMode
import com.common.lore.feature.extensions.impl.R
import com.common.lore.feature.extensions.impl.components.DisabledReasonBanner
import com.common.lore.feature.extensions.impl.components.ExtensionsSegmentedContentPadding
import com.common.lore.feature.extensions.impl.components.ExtensionsSubPageScaffold
import com.common.lore.feature.extensions.impl.components.ExtensionsSwitch
import com.common.lore.feature.extensions.impl.components.PendingUpdateBanner
import com.common.lore.feature.extensions.impl.components.RemoveExtensionDialog
import com.common.lore.feature.extensions.impl.components.extensionsLazyListContentPadding
import com.common.lore.feature.extensions.impl.components.extensionsPrimarySegmentedColors
import com.common.lore.feature.extensions.impl.components.extensionsSegmentedColors

@Composable
internal fun InstalledExtensionRoute(
    extensionId: String,
    onNavigateBack: () -> Unit,
    onOpenOptions: (extensionId: String, title: String, optionsPageUrl: String, openInTab: Boolean) -> Unit,
    onOpenPermissions: (String) -> Unit,
    onOpenDetails: (String) -> Unit,
    onOpenUrlInNewTab: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InstalledExtensionViewModel = hiltViewModel(
        creationCallback = { factory: InstalledExtensionViewModel.Factory ->
            factory.create(extensionId)
        },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    InstalledExtensionScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onToggleEnabled = viewModel::onToggleEnabled,
        onTogglePrivateBrowsing = viewModel::onTogglePrivateBrowsing,
        onOpenOptions = onOpenOptions,
        onOpenPermissions = onOpenPermissions,
        onOpenDetails = onOpenDetails,
        onShowRemoveDialog = viewModel::onShowRemoveDialog,
        onDismissRemoveDialog = viewModel::onDismissRemoveDialog,
        onConfirmRemove = { viewModel.onConfirmRemove(onNavigateBack) },
        onReviewPendingUpdate = viewModel::onReviewPendingUpdate,
        onDismissPendingUpdate = viewModel::onDismissPendingUpdate,
        onOpenUrlInNewTab = onOpenUrlInNewTab,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun InstalledExtensionScreen(
    uiState: InstalledExtensionUiState,
    onNavigateBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onTogglePrivateBrowsing: (Boolean) -> Unit,
    onOpenOptions: (extensionId: String, title: String, optionsPageUrl: String, openInTab: Boolean) -> Unit,
    onOpenPermissions: (String) -> Unit,
    onOpenDetails: (String) -> Unit,
    onShowRemoveDialog: () -> Unit,
    onDismissRemoveDialog: () -> Unit,
    onConfirmRemove: () -> Unit,
    onReviewPendingUpdate: () -> Unit,
    onDismissPendingUpdate: () -> Unit,
    onOpenUrlInNewTab: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = when (uiState) {
        is InstalledExtensionUiState.Content -> uiState.extension.displayName()
        else -> stringResource(R.string.feature_extensions_impl_title)
    }

    ExtensionsSubPageScaffold(
        title = title,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        when (uiState) {
            InstalledExtensionUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            InstalledExtensionUiState.NotFound -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = stringResource(R.string.feature_extensions_impl_empty))
                }
            }

            is InstalledExtensionUiState.Content -> {
                val ext = uiState.extension
                val installed = ext.installedState
                val disabledReason = installed?.disabledReason
                val canToggleEnabled = disabledReason == null ||
                    disabledReason == ExtensionDisabledReason.USER_REQUESTED ||
                    disabledReason == ExtensionDisabledReason.SOFT_BLOCKED
                val isPrivateAllowedByExtension = ext.incognitoMode != ExtensionIncognitoMode.NOT_ALLOWED
                val optionsUrl = installed?.optionsPageUrl
                val itemColors = extensionsSegmentedColors()

                if (uiState.showRemoveDialog) {
                    RemoveExtensionDialog(
                        extensionName = ext.displayName(),
                        onConfirmRemove = onConfirmRemove,
                        onDismiss = onDismissRemoveDialog,
                    )
                }

                val activeNavItems = buildList {
                    if (ext.isEnabled && !optionsUrl.isNullOrBlank()) {
                        add("settings")
                    }
                    add("permissions")
                    add("details")
                    add("report")
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = extensionsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (disabledReason != null && disabledReason != ExtensionDisabledReason.USER_REQUESTED) {
                        item(key = "disabled-banner") {
                            DisabledReasonBanner(
                                extension = ext,
                                reason = disabledReason,
                                onOpenUrl = onOpenUrlInNewTab,
                            )
                        }
                    }

                    if (uiState.pendingUpdate?.needsAttention == true) {
                        item(key = "pending-update-banner") {
                            PendingUpdateBanner(
                                extensionName = ext.displayName(),
                                onReviewChanges = onReviewPendingUpdate,
                                onDismiss = onDismissPendingUpdate,
                            )
                        }
                    }

                    item(key = "master-enabled-toggle") {
                        SegmentedListItem(
                            onClick = { if (canToggleEnabled) onToggleEnabled(!ext.isEnabled) },
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = extensionsPrimarySegmentedColors(),
                            contentPadding = ExtensionsSegmentedContentPadding,
                            enabled = canToggleEnabled,
                            trailingContent = {
                                ExtensionsSwitch(
                                    checked = ext.isEnabled,
                                    onCheckedChange = onToggleEnabled,
                                    enabled = canToggleEnabled,
                                )
                            },
                        ) {
                            Text(text = stringResource(R.string.feature_extensions_impl_enabled_toggle))
                        }
                    }

                    if (ext.isEnabled) {
                        item(key = "private-browsing-toggle") {
                            SegmentedListItem(
                                onClick = {
                                    if (isPrivateAllowedByExtension) {
                                        onTogglePrivateBrowsing(!ext.isAllowedInPrivateBrowsing)
                                    }
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                colors = itemColors,
                                contentPadding = ExtensionsSegmentedContentPadding,
                                enabled = isPrivateAllowedByExtension,
                                supportingContent = if (!isPrivateAllowedByExtension) {
                                    {
                                        Text(
                                            text = stringResource(
                                                R.string.feature_extensions_impl_not_allowed_in_private,
                                            ),
                                        )
                                    }
                                } else {
                                    null
                                },
                                trailingContent = {
                                    ExtensionsSwitch(
                                        checked = ext.isAllowedInPrivateBrowsing && isPrivateAllowedByExtension,
                                        onCheckedChange = onTogglePrivateBrowsing,
                                        enabled = isPrivateAllowedByExtension,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_extensions_impl_run_in_private))
                            }
                        }
                    }

                    item(key = "navigation-rows") {
                        androidx.compose.foundation.layout.Column(
                            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        ) {
                            activeNavItems.forEachIndexed { idx, rowKey ->
                                val shapes = ListItemDefaults.segmentedShapes(
                                    index = idx,
                                    count = activeNavItems.size,
                                )
                                when (rowKey) {
                                    "settings" -> {
                                        SegmentedListItem(
                                            onClick = {
                                                if (!optionsUrl.isNullOrBlank()) {
                                                    onOpenOptions(
                                                        ext.id,
                                                        ext.displayName(),
                                                        optionsUrl,
                                                        installed.openOptionsPageInTab,
                                                    )
                                                }
                                            },
                                            shapes = shapes,
                                            colors = itemColors,
                                            contentPadding = ExtensionsSegmentedContentPadding,
                                            trailingContent = {
                                                Icon(
                                                    painter = painterResource(LoreIcons.ChevronRight),
                                                    contentDescription = null,
                                                )
                                            },
                                        ) {
                                            Text(text = stringResource(R.string.feature_extensions_impl_settings_row))
                                        }
                                    }

                                    "permissions" -> {
                                        SegmentedListItem(
                                            onClick = { onOpenPermissions(ext.id) },
                                            shapes = shapes,
                                            colors = itemColors,
                                            contentPadding = ExtensionsSegmentedContentPadding,
                                            trailingContent = {
                                                Icon(
                                                    painter = painterResource(LoreIcons.ChevronRight),
                                                    contentDescription = null,
                                                )
                                            },
                                        ) {
                                            Text(text = stringResource(R.string.feature_extensions_impl_permissions_row))
                                        }
                                    }

                                    "details" -> {
                                        SegmentedListItem(
                                            onClick = { onOpenDetails(ext.id) },
                                            shapes = shapes,
                                            colors = itemColors,
                                            contentPadding = ExtensionsSegmentedContentPadding,
                                            trailingContent = {
                                                Icon(
                                                    painter = painterResource(LoreIcons.ChevronRight),
                                                    contentDescription = null,
                                                )
                                            },
                                        ) {
                                            Text(text = stringResource(R.string.feature_extensions_impl_details_row))
                                        }
                                    }

                                    "report" -> {
                                        SegmentedListItem(
                                            onClick = {
                                                onOpenUrlInNewTab(
                                                    "https://addons.mozilla.org/android/feedback/addon/${ext.id}/",
                                                )
                                            },
                                            shapes = shapes,
                                            colors = itemColors,
                                            contentPadding = ExtensionsSegmentedContentPadding,
                                            trailingContent = {
                                                Icon(
                                                    painter = painterResource(LoreIcons.SquareArrowTopRight),
                                                    contentDescription = null,
                                                )
                                            },
                                        ) {
                                            Text(text = stringResource(R.string.feature_extensions_impl_report))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "remove-button") {
                        OutlinedButton(
                            onClick = onShowRemoveDialog,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Text(text = stringResource(R.string.feature_extensions_impl_remove))
                        }
                    }
                }
            }
        }
    }
}
