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
package com.common.lore.feature.settings.impl.developer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsPrimarySegmentedColors
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val EXTENSION_PICKER_MIME_TYPES = arrayOf(
    "application/x-xpinstall",
    "application/zip",
    "application/octet-stream",
    "*/*",
)

private fun isSupportedExtensionFile(context: Context, uri: Uri): Boolean {
    val displayName = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull() ?: uri.lastPathSegment.orEmpty()
    val lower = displayName.lowercase(Locale.ROOT)
    return lower.endsWith(".xpi") || lower.endsWith(".zip")
}

@Composable
internal fun DeveloperOptionsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onShowSnackbar: suspend (String, String?) -> Boolean = { _, _ -> false },
    viewModel: DeveloperOptionsViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val successMsg = stringResource(R.string.feature_settings_impl_install_extension_success)
    val invalidFileMsg = stringResource(R.string.feature_settings_impl_install_extension_invalid_file)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is DeveloperOptionsEvent.ShowExtensionInstallResult) {
                val message = if (event.success) {
                    successMsg
                } else {
                    context.getString(
                        R.string.feature_settings_impl_install_extension_error,
                        event.errorMessage.orEmpty().ifBlank { "Unknown error" },
                    )
                }
                onShowSnackbar(message, null)
            }
        }
    }

    val xpiPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val isSupported = withContext(Dispatchers.IO) {
                    isSupportedExtensionFile(context, uri)
                }
                if (isSupported) {
                    viewModel.onInstallExtensionFromUri(uri.toString())
                } else {
                    onShowSnackbar(invalidFileMsg, null)
                }
            }
        }
    }

    DeveloperOptionsScreen(
        slice = slice,
        onNavigateBack = onNavigateBack,
        onToggleDeveloperOptions = viewModel::onToggleDeveloperOptions,
        onPickExtensionPackage = {
            xpiPickerLauncher.launch(EXTENSION_PICKER_MIME_TYPES)
        },
        onSaveCustomCollection = viewModel::onSaveCustomAmoCollection,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DeveloperOptionsScreen(
    slice: DeveloperOptionsSlice,
    onNavigateBack: () -> Unit,
    onToggleDeveloperOptions: (Boolean) -> Unit,
    onPickExtensionPackage: () -> Unit,
    onSaveCustomCollection: (user: String, collection: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCollectionDialog by remember { mutableStateOf(false) }
    val isCustomAmoCollectionActive =
        slice.customAmoUser.isNotBlank() && slice.customAmoCollection.isNotBlank()

    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_advanced_title),
        subtitle = stringResource(R.string.feature_settings_impl_developer_options_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()

        if (showCollectionDialog) {
            CustomCollectionDialog(
                initialUser = slice.customAmoUser,
                initialCollection = slice.customAmoCollection,
                onSave = { user, collection ->
                    showCollectionDialog = false
                    onSaveCustomCollection(user, collection)
                },
                onReset = {
                    showCollectionDialog = false
                    onSaveCustomCollection("", "")
                },
                onDismiss = { showCollectionDialog = false },
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "developer-options-toggle") {
                SegmentedListItem(
                    onClick = { onToggleDeveloperOptions(!slice.developerOptionsEnabled) },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    colors = settingsPrimarySegmentedColors(),
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_developer_options_subtitle,
                            ),
                        )
                    },
                    trailingContent = {
                        SettingsSwitch(
                            checked = slice.developerOptionsEnabled,
                            onCheckedChange = onToggleDeveloperOptions,
                        )
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_developer_options))
                }
            }

            if (slice.developerOptionsEnabled) {
                item(key = "developer-extension-actions") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    ) {
                        SegmentedListItem(
                            onClick = onPickExtensionPackage,
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                            colors = itemColors,
                            contentPadding = SettingsSegmentedContentPadding,
                            leadingContent = {
                                Icon(
                                    painter = painterResource(LoreIcons.Puzzle),
                                    contentDescription = null,
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = stringResource(
                                        R.string.feature_settings_impl_install_extension_from_file_subtitle,
                                    ),
                                )
                            },
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.feature_settings_impl_install_extension_from_file,
                                ),
                            )
                        }

                        val collectionSubtitle = if (isCustomAmoCollectionActive) {
                            stringResource(
                                R.string.feature_settings_impl_custom_amo_collection_active,
                                slice.customAmoUser,
                                slice.customAmoCollection,
                            )
                        } else {
                            stringResource(
                                R.string.feature_settings_impl_custom_amo_collection_subtitle,
                            )
                        }

                        SegmentedListItem(
                            onClick = { showCollectionDialog = true },
                            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                            colors = itemColors,
                            contentPadding = SettingsSegmentedContentPadding,
                            leadingContent = {
                                Icon(
                                    painter = painterResource(LoreIcons.ServerFilled),
                                    contentDescription = null,
                                )
                            },
                            supportingContent = {
                                Text(text = collectionSubtitle)
                            },
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.feature_settings_impl_custom_amo_collection,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomCollectionDialog(
    initialUser: String,
    initialCollection: String,
    onSave: (String, String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var user by remember { mutableStateOf(initialUser) }
    var collection by remember { mutableStateOf(initialCollection) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.feature_settings_impl_custom_amo_collection))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    label = { Text(stringResource(R.string.feature_settings_impl_custom_amo_user_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = collection,
                    onValueChange = { collection = it },
                    label = { Text(stringResource(R.string.feature_settings_impl_custom_amo_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(user.trim(), collection.trim()) },
                enabled = user.isNotBlank() && collection.isNotBlank(),
            ) {
                Text(text = stringResource(R.string.feature_settings_impl_custom_amo_save))
            }
        },
        dismissButton = {
            if (initialUser.isNotBlank() || initialCollection.isNotBlank()) {
                TextButton(onClick = onReset) {
                    Text(text = stringResource(R.string.feature_settings_impl_custom_amo_clear))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.feature_settings_impl_cancel_action))
                }
            }
        },
    )
}

@ThemePreviews
@Composable
private fun DeveloperOptionsScreenPreview() {
    LoreTheme {
        LoreBackground {
            DeveloperOptionsScreen(
                slice = DeveloperOptionsSlice(
                    developerOptionsEnabled = true,
                    customAmoUser = "123456",
                    customAmoCollection = "my-mobile-addons",
                ),
                onNavigateBack = {},
                onToggleDeveloperOptions = {},
                onPickExtensionPackage = {},
                onSaveCustomCollection = { _, _ -> },
            )
        }
    }
}
