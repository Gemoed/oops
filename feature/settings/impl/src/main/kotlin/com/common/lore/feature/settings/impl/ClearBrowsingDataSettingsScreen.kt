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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.BrowsingDataCategory
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.ClearBrowsingDataDialog
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

@Composable
internal fun ClearBrowsingDataSettingsRoute(
    onNavigateBack: () -> Unit,
    onShowSnackbar: suspend (message: String, actionLabel: String?) -> Boolean,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clearSuccessMessage = stringResource(R.string.feature_settings_impl_clear_success)
    val clearErrorMessage = stringResource(R.string.feature_settings_impl_clear_error)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ShowClearDataResult -> {
                    val msg = if (event.success) clearSuccessMessage else clearErrorMessage
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        onShowSnackbar(msg, null)
                    }
                }
            }
        }
    }

    ClearBrowsingDataSettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onOpenClearDataDialog = viewModel::onOpenClearDataDialog,
        onDismissClearDataDialog = viewModel::onDismissClearDataDialog,
        onConfirmClearData = viewModel::onConfirmClearData,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ClearBrowsingDataSettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onOpenClearDataDialog: () -> Unit,
    onDismissClearDataDialog: () -> Unit,
    onConfirmClearData: (Set<BrowsingDataCategory>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCategories by rememberSaveable {
        mutableStateOf(BrowsingDataCategory.entries.toSet())
    }

    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_clear_browsing_data),
        subtitle = stringResource(R.string.feature_settings_impl_clear_browsing_data_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        bottomBar = {
            if (uiState is SettingsUiState.Success) {
                BottomAppBar(
                    containerColor = Color.Unspecified,
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = onOpenClearDataDialog,
                        enabled = selectedCategories.isNotEmpty() && !uiState.isClearingData,
                        modifier = Modifier.padding(end = 16.dp),
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_delete_data_action))
                    }
                }
            }
        },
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
                val categories = BrowsingDataCategory.entries

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                ) {
                    item(key = "segment-categories") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            categories.forEachIndexed { index, category ->
                                val checked = category in selectedCategories
                                val toggleSelection = {
                                    selectedCategories = if (checked) {
                                        selectedCategories - category
                                    } else {
                                        selectedCategories + category
                                    }
                                }
                                val subtitle = category.subtitleText(
                                    openTabCount = uiState.openTabCount,
                                    historyCount = uiState.historyCount,
                                )
                                SegmentedListItem(
                                    onClick = toggleSelection,
                                    enabled = !uiState.isClearingData,
                                    shapes = ListItemDefaults.segmentedShapes(
                                        index = index,
                                        count = categories.size,
                                    ),
                                    colors = itemColors,
                                    contentPadding = SettingsSegmentedContentPadding,
                                    leadingContent = {
                                        Icon(
                                            painter = painterResource(category.iconRes()),
                                            contentDescription = null,
                                        )
                                    },
                                    supportingContent = subtitle?.let { text ->
                                        { Text(text = text) }
                                    },
                                    trailingContent = {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = null,
                                            enabled = !uiState.isClearingData,
                                        )
                                    },
                                ) {
                                    Text(text = stringResource(category.labelRes()))
                                }
                            }
                        }
                    }
                }

                if (uiState.isClearDataDialogOpen) {
                    ClearBrowsingDataDialog(
                        isClearing = uiState.isClearingData,
                        onConfirmClear = { onConfirmClearData(selectedCategories) },
                        onDismiss = onDismissClearDataDialog,
                    )
                }
            }
        }
    }
}

private fun BrowsingDataCategory.iconRes(): Int = when (this) {
    BrowsingDataCategory.OPEN_TABS -> LoreIcons.BrowserTabsFilled
    BrowsingDataCategory.HISTORY -> LoreIcons.HourglassFilled
    BrowsingDataCategory.COOKIES_AND_SITE_DATA -> LoreIcons.CookiesFilled
    BrowsingDataCategory.CACHE -> LoreIcons.ImagesFilled
    BrowsingDataCategory.SITE_PERMISSIONS -> LoreIcons.SettingsSliderHorFilled
}

@Composable
private fun BrowsingDataCategory.subtitleText(
    openTabCount: Int,
    historyCount: Int,
): String? = when (this) {
    BrowsingDataCategory.OPEN_TABS ->
        pluralStringResource(R.plurals.feature_settings_impl_clear_tabs_count, openTabCount, openTabCount)

    BrowsingDataCategory.HISTORY ->
        pluralStringResource(R.plurals.feature_settings_impl_clear_history_count, historyCount, historyCount)

    BrowsingDataCategory.COOKIES_AND_SITE_DATA ->
        stringResource(R.string.feature_settings_impl_clear_cookies_subtitle)

    BrowsingDataCategory.CACHE ->
        stringResource(R.string.feature_settings_impl_clear_cache_subtitle)

    BrowsingDataCategory.SITE_PERMISSIONS -> null
}

@ThemePreviews
@Composable
private fun ClearBrowsingDataSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            ClearBrowsingDataSettingsScreen(
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                    openTabCount = 4,
                    historyCount = 28,
                ),
                onNavigateBack = {},
                onOpenClearDataDialog = {},
                onDismissClearDataDialog = {},
                onConfirmClearData = {},
            )
        }
    }
}
