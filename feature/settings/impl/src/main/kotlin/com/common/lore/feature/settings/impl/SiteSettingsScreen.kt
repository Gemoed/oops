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
package com.common.lore.feature.settings.impl

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.AutoplayPolicy
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.model.data.GlobalPermissionPolicy
import com.common.lore.core.model.data.SitePermissionSettings
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun SiteSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SiteSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectAutoplayPolicy = viewModel::onSelectAutoplayPolicy,
        onSelectSitePermissionPolicy = viewModel::onSelectSitePermissionPolicy,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SiteSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectAutoplayPolicy: (AutoplayPolicy) -> Unit,
    onSelectSitePermissionPolicy: (ConfigurableSitePermission, GlobalPermissionPolicy) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingAutoplay by remember { mutableStateOf(false) }
    var editingPermission by remember { mutableStateOf<ConfigurableSitePermission?>(null) }

    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_site_settings),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        when (uiState) {
            SettingsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is SettingsUiState.Success -> {
                val itemColors = settingsSegmentedColors()
                val permissions = uiState.userData.sitePermissions
                val configurablePermissions = ConfigurableSitePermission.entries
                val totalCount = 1 + configurablePermissions.size

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    item(key = "segment-site-permissions") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            SegmentedListItem(
                                onClick = { editingAutoplay = true },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = totalCount),
                                colors = itemColors,
                                contentPadding = SettingsSegmentedContentPadding,
                                leadingContent = {
                                    SettingsIconBadge(iconRes = LoreIcons.PlayCircleFilled)
                                },
                                supportingContent = {
                                    Text(text = stringResource(permissions.autoplay.labelRes()))
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_site_autoplay))
                            }

                            configurablePermissions.forEachIndexed { idx, permission ->
                                val policy = permissions.policyFor(permission)
                                SegmentedListItem(
                                    onClick = { editingPermission = permission },
                                    shapes = ListItemDefaults.segmentedShapes(
                                        index = idx + 1,
                                        count = totalCount,
                                    ),
                                    colors = itemColors,
                                    contentPadding = SettingsSegmentedContentPadding,
                                    leadingContent = {
                                        SettingsIconBadge(iconRes = permission.iconRes())
                                    },
                                    supportingContent = {
                                        Text(text = stringResource(policy.labelRes()))
                                    },
                                ) {
                                    Text(text = stringResource(permission.labelRes()))
                                }
                            }
                        }
                    }
                }

                if (editingAutoplay) {
                    PolicySelectionDialog(
                        title = stringResource(R.string.feature_settings_impl_site_autoplay),
                        options = AutoplayPolicy.entries,
                        selectedOption = permissions.autoplay,
                        labelRes = { it.labelRes() },
                        onSelect = {
                            editingAutoplay = false
                            onSelectAutoplayPolicy(it)
                        },
                        onDismiss = { editingAutoplay = false },
                    )
                }

                editingPermission?.let { permission ->
                    PolicySelectionDialog(
                        title = stringResource(permission.labelRes()),
                        options = GlobalPermissionPolicy.entries,
                        selectedOption = permissions.policyFor(permission),
                        labelRes = { it.labelRes() },
                        onSelect = { policy ->
                            editingPermission = null
                            onSelectSitePermissionPolicy(permission, policy)
                        },
                        onDismiss = { editingPermission = null },
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> PolicySelectionDialog(
    title: String,
    options: List<T>,
    selectedOption: T,
    labelRes: (T) -> Int,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = option == selectedOption,
                            onClick = { onSelect(option) },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(labelRes(option)))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.feature_settings_impl_cancel_action))
            }
        },
    )
}

private fun SitePermissionSettings.policyFor(permission: ConfigurableSitePermission): GlobalPermissionPolicy = when (permission) {
    ConfigurableSitePermission.CAMERA -> camera
    ConfigurableSitePermission.LOCATION -> location
    ConfigurableSitePermission.MICROPHONE -> microphone
    ConfigurableSitePermission.NOTIFICATIONS -> notifications
    ConfigurableSitePermission.PERSISTENT_STORAGE -> persistentStorage
    ConfigurableSitePermission.DRM_CONTENT -> drmContent
}

private fun ConfigurableSitePermission.iconRes(): Int = when (this) {
    ConfigurableSitePermission.CAMERA -> LoreIcons.VideocamFilled
    ConfigurableSitePermission.LOCATION -> LoreIcons.LocationOnFilled
    ConfigurableSitePermission.MICROPHONE -> LoreIcons.MicFilled
    ConfigurableSitePermission.NOTIFICATIONS -> LoreIcons.NotificationsFilled
    ConfigurableSitePermission.PERSISTENT_STORAGE -> LoreIcons.DatabaseFilled
    ConfigurableSitePermission.DRM_CONTENT -> LoreIcons.VerifiedUserFilled
}

@ThemePreviews
@Composable
private fun SiteSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            SiteSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectAutoplayPolicy = {},
                onSelectSitePermissionPolicy = { _, _ -> },
            )
        }
    }
}
