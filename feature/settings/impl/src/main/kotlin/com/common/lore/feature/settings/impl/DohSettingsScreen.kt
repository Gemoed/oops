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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.DohProtectionLevel
import com.common.lore.core.model.data.DohProviderId
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import java.net.URI

@Composable
internal fun DohSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    DohSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectProtectionLevel = viewModel::onSelectDohProtectionLevel,
        onSelectProvider = viewModel::onSelectDohProvider,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DohSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onSelectProtectionLevel: (DohProtectionLevel) -> Unit,
    onSelectProvider: (DohProviderId, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCustomDialog by remember { mutableStateOf(false) }

    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_doh),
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
                val levels = DohProtectionLevel.entries
                val providers = DohProviderId.entries

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "group-doh-level") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_doh_protection_section),
                        ) {
                            levels.forEachIndexed { index, level ->
                                val selected = uiState.userData.dohProtectionLevel == level
                                SegmentedListItem(
                                    selected = selected,
                                    onClick = { onSelectProtectionLevel(level) },
                                    shapes = ListItemDefaults.segmentedShapes(index = index, count = levels.size),
                                    colors = itemColors,

                                    contentPadding = SettingsSegmentedContentPadding,
                                    leadingContent = {
                                        RadioButton(selected = selected, onClick = null)
                                    },
                                    supportingContent = {
                                        Text(text = stringResource(level.descRes()))
                                    },
                                ) {
                                    Text(text = stringResource(level.labelRes()))
                                }
                            }
                        }
                    }

                    if (uiState.userData.dohProtectionLevel != DohProtectionLevel.OFF) {
                        item(key = "group-doh-provider") {
                            SettingsSectionGroup(
                                title = stringResource(R.string.feature_settings_impl_doh_provider_section),
                            ) {
                                providers.forEachIndexed { index, provider ->
                                    val selected = uiState.userData.dohProviderId == provider
                                    val subtitle = when (provider) {
                                        DohProviderId.CUSTOM ->
                                            uiState.userData.dohCustomProviderUrl
                                                .ifBlank { null }

                                        else -> provider.defaultUri
                                    }
                                    SegmentedListItem(
                                        selected = selected,
                                        onClick = {
                                            if (provider == DohProviderId.CUSTOM) {
                                                showCustomDialog = true
                                            } else {
                                                onSelectProvider(provider, "")
                                            }
                                        },
                                        shapes = ListItemDefaults.segmentedShapes(
                                            index = index,
                                            count = providers.size,
                                        ),
                                        colors = itemColors,

                                        contentPadding = SettingsSegmentedContentPadding,
                                        leadingContent = {
                                            RadioButton(selected = selected, onClick = null)
                                        },
                                        supportingContent = subtitle?.let { text ->
                                            { Text(text = text) }
                                        },
                                    ) {
                                        Text(text = stringResource(provider.labelRes()))
                                    }
                                }
                            }
                        }
                    }
                }

                if (showCustomDialog) {
                    CustomDohProviderDialog(
                        initialUrl = uiState.userData.dohCustomProviderUrl,
                        onDismiss = { showCustomDialog = false },
                        onConfirm = { validUrl ->
                            showCustomDialog = false
                            onSelectProvider(DohProviderId.CUSTOM, validUrl)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomDohProviderDialog(
    initialUrl: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var urlInput by remember { mutableStateOf(initialUrl) }
    var hasError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.feature_settings_impl_doh_custom_dialog_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        hasError = false
                    },
                    label = {
                        Text(text = stringResource(R.string.feature_settings_impl_doh_custom_url_label))
                    },
                    placeholder = {
                        Text(text = stringResource(R.string.feature_settings_impl_doh_custom_url_placeholder))
                    },
                    isError = hasError,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (hasError) {
                    Text(
                        text = stringResource(R.string.feature_settings_impl_doh_custom_url_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = urlInput.trim()
                    if (isValidHttpsDohUrl(trimmed)) {
                        onConfirm(trimmed)
                    } else {
                        hasError = true
                    }
                },
            ) {
                Text(text = stringResource(R.string.feature_settings_impl_doh_custom_url_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.feature_settings_impl_cancel_action))
            }
        },
    )
}

internal fun isValidHttpsDohUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (!trimmed.startsWith("https://", ignoreCase = true)) return false
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
    return !uri.host.isNullOrBlank()
}

@ThemePreviews
@Composable
private fun DohSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            DohSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                onNavigateBack = {},
                onSelectProtectionLevel = {},
                onSelectProvider = { _, _ -> },
            )
        }
    }
}
