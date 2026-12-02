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
package com.common.lore.feature.extensions.impl.permissions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionPermission
import com.common.lore.core.ui.extensions.PermissionGroupFormatter
import com.common.lore.feature.extensions.impl.R
import com.common.lore.feature.extensions.impl.components.ExtensionsSectionGroup
import com.common.lore.feature.extensions.impl.components.ExtensionsSegmentedContentPadding
import com.common.lore.feature.extensions.impl.components.ExtensionsSubPageScaffold
import com.common.lore.feature.extensions.impl.components.ExtensionsSwitch
import com.common.lore.feature.extensions.impl.components.PendingUpdateBanner
import com.common.lore.feature.extensions.impl.components.extensionsLazyListContentPadding
import com.common.lore.feature.extensions.impl.components.extensionsPrimarySegmentedColors
import com.common.lore.feature.extensions.impl.components.extensionsSegmentedColors
import kotlinx.coroutines.launch

private const val PERMISSIONS_LEARN_MORE_URL =
    "https://support.mozilla.org/kb/permission-request-messages-firefox-extensions"

@Composable
internal fun ExtensionPermissionsRoute(
    extensionId: String,
    onNavigateBack: () -> Unit,
    onOpenUrlInNewTab: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExtensionPermissionsViewModel = hiltViewModel(
        creationCallback = { factory: ExtensionPermissionsViewModel.Factory ->
            factory.create(extensionId)
        },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val errorMessage = stringResource(R.string.feature_extensions_impl_permissions_error)

    val showError: () -> Unit = {
        scope.launch { snackbarHostState.showSnackbar(errorMessage) }
    }

    ExtensionPermissionsScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onToggleOptionalPermission = { name, granted ->
            viewModel.onToggleOptionalPermission(name, granted, showError)
        },
        onToggleOptionalOrigin = { origin, granted ->
            viewModel.onToggleOptionalOrigin(origin, granted, showError)
        },
        onToggleOptionalDataCollection = { key, granted ->
            viewModel.onToggleOptionalDataCollection(key, granted, showError)
        },
        onReviewPendingUpdate = viewModel::onReviewPendingUpdate,
        onDismissPendingUpdate = viewModel::onDismissPendingUpdate,
        onOpenUrlInNewTab = onOpenUrlInNewTab,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExtensionPermissionsScreen(
    uiState: ExtensionPermissionsUiState,
    onNavigateBack: () -> Unit,
    onToggleOptionalPermission: (String, Boolean) -> Unit,
    onToggleOptionalOrigin: (String, Boolean) -> Unit,
    onToggleOptionalDataCollection: (String, Boolean) -> Unit,
    onReviewPendingUpdate: () -> Unit,
    onDismissPendingUpdate: () -> Unit,
    onOpenUrlInNewTab: (String) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val subtitle = (uiState as? ExtensionPermissionsUiState.Content)?.extension?.displayName()

    ExtensionsSubPageScaffold(
        title = stringResource(R.string.feature_extensions_impl_permissions_title),
        subtitle = subtitle,
        onNavigateBack = onNavigateBack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier,
    ) { padding ->
        when (uiState) {
            ExtensionPermissionsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            ExtensionPermissionsUiState.NotFound -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = stringResource(R.string.feature_extensions_impl_empty))
                }
            }

            is ExtensionPermissionsUiState.Content -> {
                val context = LocalContext.current
                val ext = uiState.extension
                val itemColors = extensionsSegmentedColors()

                val requiredModel = remember(ext) {
                    val (apis, origins) = PermissionGroupFormatter.splitPermissionsAndOrigins(ext.permissions)
                    PermissionGroupFormatter.format(
                        context = context,
                        permissions = apis,
                        origins = origins,
                        dataCollectionPermissions = ext.requiredDataCollectionPermissions,
                    )
                }

                val optionalItems = remember(ext, context) {
                    buildOptionalDisplayItems(context, ext)
                }

                val hasAnyPermissions = requiredModel.combinedCapabilityPermissions.isNotEmpty() ||
                    requiredModel.dataCollectionLabels.isNotEmpty() ||
                    optionalItems.allSitesOrigin != null ||
                    optionalItems.apiSwitches.isNotEmpty() ||
                    optionalItems.originSwitches.isNotEmpty() ||
                    optionalItems.dataSwitches.isNotEmpty()

                val isAllSitesGranted = optionalItems.allSitesOrigin?.granted == true

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = extensionsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (uiState.pendingUpdate?.needsAttention == true) {
                        item(key = "pending-update-banner") {
                            PendingUpdateBanner(
                                extensionName = ext.displayName(),
                                onReviewChanges = onReviewPendingUpdate,
                                onDismiss = onDismissPendingUpdate,
                            )
                        }
                    }

                    if (!hasAnyPermissions) {
                        item(key = "empty-permissions") {
                            Text(
                                text = stringResource(R.string.feature_extensions_impl_permissions_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    } else {
                        if (requiredModel.combinedCapabilityPermissions.isNotEmpty()) {
                            item(key = "section-required") {
                                ExtensionsSectionGroup(
                                    title = stringResource(R.string.feature_extensions_impl_permissions_required),
                                ) {
                                    requiredModel.combinedCapabilityPermissions.forEachIndexed { idx, label ->
                                        SegmentedListItem(
                                            onClick = {},
                                            shapes = ListItemDefaults.segmentedShapes(
                                                index = idx,
                                                count = requiredModel.combinedCapabilityPermissions.size,
                                            ),
                                            colors = itemColors,
                                            contentPadding = ExtensionsSegmentedContentPadding,
                                        ) {
                                            Text(text = label)
                                        }
                                    }
                                }
                            }
                        }

                        if (optionalItems.allSitesOrigin != null ||
                            optionalItems.apiSwitches.isNotEmpty() ||
                            optionalItems.originSwitches.isNotEmpty()
                        ) {
                            item(key = "section-optional") {
                                ExtensionsSectionGroup(
                                    title = stringResource(R.string.feature_extensions_impl_permissions_optional),
                                ) {
                                    val combinedCount = (if (optionalItems.allSitesOrigin != null) 1 else 0) +
                                        optionalItems.apiSwitches.size +
                                        optionalItems.originSwitches.size
                                    var rowIndex = 0

                                    optionalItems.allSitesOrigin?.let { allSites ->
                                        SegmentedListItem(
                                            onClick = { onToggleOptionalOrigin(allSites.rawKey, !allSites.granted) },
                                            shapes = ListItemDefaults.segmentedShapes(
                                                index = rowIndex++,
                                                count = combinedCount,
                                            ),
                                            colors = extensionsPrimarySegmentedColors(),
                                            contentPadding = ExtensionsSegmentedContentPadding,
                                            trailingContent = {
                                                ExtensionsSwitch(
                                                    checked = allSites.granted,
                                                    onCheckedChange = { onToggleOptionalOrigin(allSites.rawKey, it) },
                                                )
                                            },
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    R.string.feature_extensions_impl_permissions_allow_all_sites,
                                                ),
                                            )
                                        }
                                    }

                                    optionalItems.apiSwitches.forEach { perm ->
                                        SegmentedListItem(
                                            onClick = { onToggleOptionalPermission(perm.rawKey, !perm.granted) },
                                            shapes = ListItemDefaults.segmentedShapes(
                                                index = rowIndex++,
                                                count = combinedCount,
                                            ),
                                            colors = itemColors,
                                            contentPadding = ExtensionsSegmentedContentPadding,
                                            trailingContent = {
                                                ExtensionsSwitch(
                                                    checked = perm.granted,
                                                    onCheckedChange = {
                                                        onToggleOptionalPermission(perm.rawKey, it)
                                                    },
                                                )
                                            },
                                        ) {
                                            Text(text = perm.label)
                                        }
                                    }

                                    optionalItems.originSwitches.forEach { origin ->
                                        val enabled = !isAllSitesGranted
                                        SegmentedListItem(
                                            onClick = {
                                                if (enabled) {
                                                    onToggleOptionalOrigin(origin.rawKey, !origin.granted)
                                                }
                                            },
                                            enabled = enabled,
                                            shapes = ListItemDefaults.segmentedShapes(
                                                index = rowIndex++,
                                                count = combinedCount,
                                            ),
                                            colors = itemColors,
                                            contentPadding = ExtensionsSegmentedContentPadding,
                                            trailingContent = {
                                                ExtensionsSwitch(
                                                    checked = origin.granted || isAllSitesGranted,
                                                    onCheckedChange = {
                                                        onToggleOptionalOrigin(origin.rawKey, it)
                                                    },
                                                    enabled = enabled,
                                                )
                                            },
                                        ) {
                                            Text(text = origin.label)
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "section-required-data") {
                            ExtensionsSectionGroup(
                                title = stringResource(R.string.feature_extensions_impl_permissions_required_data),
                            ) {
                                if (requiredModel.dataCollectionLabels.isEmpty()) {
                                    SegmentedListItem(
                                        onClick = {},
                                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                                        colors = itemColors,
                                        contentPadding = ExtensionsSegmentedContentPadding,
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.feature_extensions_impl_permissions_no_required_data,
                                            ),
                                        )
                                    }
                                } else {
                                    requiredModel.dataCollectionLabels.forEachIndexed { idx, label ->
                                        SegmentedListItem(
                                            onClick = {},
                                            shapes = ListItemDefaults.segmentedShapes(
                                                index = idx,
                                                count = requiredModel.dataCollectionLabels.size,
                                            ),
                                            colors = itemColors,
                                            contentPadding = ExtensionsSegmentedContentPadding,
                                        ) {
                                            Text(text = label)
                                        }
                                    }
                                }
                            }
                        }

                        if (optionalItems.dataSwitches.isNotEmpty()) {
                            item(key = "section-optional-data") {
                                ExtensionsSectionGroup(
                                    title = stringResource(R.string.feature_extensions_impl_permissions_optional_data),
                                ) {
                                    optionalItems.dataSwitches.forEachIndexed { idx, data ->
                                        SegmentedListItem(
                                            onClick = {
                                                onToggleOptionalDataCollection(data.rawKey, !data.granted)
                                            },
                                            shapes = ListItemDefaults.segmentedShapes(
                                                index = idx,
                                                count = optionalItems.dataSwitches.size,
                                            ),
                                            colors = itemColors,
                                            contentPadding = ExtensionsSegmentedContentPadding,
                                            trailingContent = {
                                                ExtensionsSwitch(
                                                    checked = data.granted,
                                                    onCheckedChange = {
                                                        onToggleOptionalDataCollection(data.rawKey, it)
                                                    },
                                                )
                                            },
                                        ) {
                                            Text(text = data.label)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "learn-more-link") {
                        Text(
                            text = stringResource(R.string.feature_extensions_impl_permissions_learn_more),
                            style = MaterialTheme.typography.labelLarge.copy(
                                textDecoration = TextDecoration.Underline,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { onOpenUrlInNewTab(PERMISSIONS_LEARN_MORE_URL) }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class OptionalPermissionSwitchItem(
    val rawKey: String,
    val label: String,
    val granted: Boolean,
)

private data class OptionalPermissionsDisplay(
    val allSitesOrigin: OptionalPermissionSwitchItem?,
    val apiSwitches: List<OptionalPermissionSwitchItem>,
    val originSwitches: List<OptionalPermissionSwitchItem>,
    val dataSwitches: List<OptionalPermissionSwitchItem>,
)

private fun buildOptionalDisplayItems(
    context: android.content.Context,
    ext: Extension,
): OptionalPermissionsDisplay {
    val allSitesEntry = ext.optionalOrigins.firstOrNull {
        PermissionGroupFormatter.isAllUrlsPattern(it.name)
    }?.let {
        OptionalPermissionSwitchItem(
            rawKey = it.name,
            label = "",
            granted = it.granted,
        )
    }

    val apiSwitches = ext.optionalPermissions.mapNotNull { perm: ExtensionPermission ->
        val label = PermissionGroupFormatter.formatApiPermission(context, perm.name) ?: return@mapNotNull null
        OptionalPermissionSwitchItem(perm.name, label, perm.granted)
    }

    val originSwitches = ext.optionalOrigins
        .filterNot { PermissionGroupFormatter.isAllUrlsPattern(it.name) }
        .mapNotNull { origin ->
            val label = PermissionGroupFormatter.formatOriginPattern(context, origin.name) ?: return@mapNotNull null
            OptionalPermissionSwitchItem(origin.name, label, origin.granted)
        }

    val dataSwitches = ext.optionalDataCollectionPermissions
        .filterNot { it.name.equals("none", ignoreCase = true) }
        .mapNotNull { data ->
            val label = PermissionGroupFormatter.formatDataCollectionPermission(context, data.name)
                ?: return@mapNotNull null
            OptionalPermissionSwitchItem(data.name, label, data.granted)
        }

    return OptionalPermissionsDisplay(
        allSitesOrigin = allSitesEntry,
        apiSwitches = apiSwitches,
        originSwitches = originSwitches,
        dataSwitches = dataSwitches,
    )
}
