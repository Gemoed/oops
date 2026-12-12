/*
 * Copyright 2026 Oops Project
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
package com.common.oops.feature.settings.impl.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.data.BrowsingDataCategory
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.ClearBrowsingDataDialog
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors
import com.common.oops.feature.settings.impl.labelRes
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

@Composable
internal fun ClearBrowsingDataSettingsRoute(
    onNavigateBack: () -> Unit,
    onShowSnackbar: suspend (message: String, actionLabel: String?) -> Boolean,
    modifier: Modifier = Modifier,
    viewModel: ClearBrowsingDataViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clearSuccessMessage = stringResource(R.string.feature_settings_impl_clear_success)
    val clearErrorMessage = stringResource(R.string.feature_settings_impl_clear_error)
    val currentOnShowSnackbar by rememberUpdatedState(onShowSnackbar)
    val currentClearSuccessMessage by rememberUpdatedState(clearSuccessMessage)
    val currentClearErrorMessage by rememberUpdatedState(clearErrorMessage)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ClearBrowsingDataEvent.ShowClearDataResult -> {
                    val msg = if (event.success) {
                        currentClearSuccessMessage
                    } else {
                        currentClearErrorMessage
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        currentOnShowSnackbar(msg, null)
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
    uiState: ClearBrowsingDataUiState,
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
            BottomAppBar(
                containerColor = Color.Unspecified,
            ) {
                val hasSelection by remember {
                    computedStateOf { selectedCategories.isNotEmpty() }
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = onOpenClearDataDialog,
                    enabled = hasSelection && !uiState.isClearingData,
                    modifier = Modifier.padding(end = 16.dp),
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_delete_data_action))
                }
            }
        },
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        val categories = BrowsingDataCategory.entries

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            itemsIndexed(
                items = categories,
                key = { _, category -> category.name },
                contentType = { _, _ -> "browsing_data_category" },
            ) { index, category ->
                val subtitle = category.subtitleText(
                    openTabCount = uiState.openTabCount,
                    historyCount = uiState.historyCount,
                )
                val isCheckedProvider = remember(category) {
                    { category in selectedCategories }
                }
                val onToggle = remember(category) {
                    {
                        selectedCategories = if (category in selectedCategories) {
                            selectedCategories - category
                        } else {
                            selectedCategories + category
                        }
                    }
                }
                ClearBrowsingDataRow(
                    category = category,
                    subtitle = subtitle,
                    isCheckedProvider = isCheckedProvider,
                    isClearingData = uiState.isClearingData,
                    shapes = ListItemDefaults.segmentedShapes(
                        index = index,
                        count = categories.size,
                    ),
                    itemColors = itemColors,
                    onToggle = onToggle,
                )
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ClearBrowsingDataRow(
    category: BrowsingDataCategory,
    subtitle: String?,
    isCheckedProvider: () -> Boolean,
    isClearingData: Boolean,
    shapes: ListItemShapes,
    itemColors: ListItemColors,
    onToggle: () -> Unit,
) {
    val checked by remember(isCheckedProvider) {
        computedStateOf(calculation = isCheckedProvider)
    }
    SegmentedListItem(
        onClick = onToggle,
        enabled = !isClearingData,
        shapes = shapes,
        colors = itemColors,
        contentPadding = SettingsSegmentedContentPadding,
        modifier = Modifier.semantics {
            role = Role.Checkbox
            toggleableState = ToggleableState(checked)
        },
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
                enabled = !isClearingData,
            )
        },
    ) {
        Text(text = stringResource(category.labelRes()))
    }
}

private fun BrowsingDataCategory.iconRes(): Int = when (this) {
    BrowsingDataCategory.OPEN_TABS -> OopsIcons.BrowserTabsFilled
    BrowsingDataCategory.HISTORY -> OopsIcons.HourglassFilled
    BrowsingDataCategory.COOKIES_AND_SITE_DATA -> OopsIcons.CookiesFilled
    BrowsingDataCategory.CACHE -> OopsIcons.ImagesFilled
    BrowsingDataCategory.SITE_PERMISSIONS -> OopsIcons.SettingsSliderHorFilled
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
    OopsTheme {
        OopsBackground {
            ClearBrowsingDataSettingsScreen(
                uiState = ClearBrowsingDataUiState(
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
