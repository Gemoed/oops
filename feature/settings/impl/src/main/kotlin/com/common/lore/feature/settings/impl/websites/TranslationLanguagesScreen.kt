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
package com.common.lore.feature.settings.impl.websites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.LanguageModelInfo
import com.common.lore.core.model.browser.LanguageModelStatus
import com.common.lore.core.model.browser.TranslationLanguage
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

@Composable
internal fun TranslationLanguagesRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onShowSnackbar: suspend (String, String?) -> Boolean = { _, _ -> false },
    viewModel: TranslationSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fallbackErrorMsg = stringResource(R.string.feature_settings_impl_translations_error)

    LifecycleResumeEffect(viewModel) {
        viewModel.refreshEngineState()
        onPauseOrDispose {}
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is TranslationSettingsEvent.ShowError) {
                val msg = event.message?.takeIf { it.isNotBlank() } ?: fallbackErrorMsg
                launch(start = CoroutineStart.UNDISPATCHED) {
                    onShowSnackbar(msg, null)
                }
            }
        }
    }

    TranslationLanguagesScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onManageLanguageModel = viewModel::onManageLanguageModel,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TranslationLanguagesScreen(
    uiState: TranslationSettingsUiState,
    onNavigateBack: () -> Unit,
    onManageLanguageModel: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_translations_languages_title),
        subtitle = stringResource(R.string.feature_settings_impl_translations_languages_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        if (uiState.isEngineLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@SettingsSubPageScaffold
        }

        if (!uiState.isSupported) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.feature_settings_impl_translations_unsupported),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@SettingsSubPageScaffold
        }

        val models = uiState.languageModels
        val itemColors = settingsSegmentedColors()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(
                items = models,
                key = { _, model -> model.language.code },
            ) { index, model ->
                val isBusy = model.language.code in uiState.busyLanguageCodes
                val isDownloaded = model.status == LanguageModelStatus.DOWNLOADED
                SegmentedListItem(
                    onClick = {
                        if (!isBusy) {
                            onManageLanguageModel(model.language.code, !isDownloaded)
                        }
                    },
                    shapes = ListItemDefaults.segmentedShapes(index = index, count = models.size),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    supportingContent = {
                        val sizeText = formatModelSize(model.sizeBytes ?: 0L)
                        val statusText = if (isDownloaded) {
                            stringResource(R.string.feature_settings_impl_translations_downloaded)
                        } else {
                            sizeText
                        }
                        if (statusText.isNotEmpty()) {
                            Text(text = if (isDownloaded && sizeText.isNotEmpty()) "$statusText • $sizeText" else statusText)
                        }
                    },
                    trailingContent = {
                        when {
                            isBusy -> CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )

                            isDownloaded -> IconButton(
                                onClick = { onManageLanguageModel(model.language.code, false) },
                            ) {
                                Icon(
                                    painter = painterResource(LoreIcons.TrashCan),
                                    contentDescription = stringResource(R.string.feature_settings_impl_translations_delete_action),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }

                            else -> IconButton(
                                onClick = { onManageLanguageModel(model.language.code, true) },
                            ) {
                                Icon(
                                    painter = painterResource(LoreIcons.DownloadFilled),
                                    contentDescription = stringResource(R.string.feature_settings_impl_translations_download_action),
                                )
                            }
                        }
                    },
                ) {
                    Text(text = model.language.localizedName)
                }
            }
        }
    }
}

private fun formatModelSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) "%.1f MB".format(mb) else "${(bytes / 1024L).coerceAtLeast(1)} KB"
}

@ThemePreviews
@Composable
private fun TranslationLanguagesScreenPreview() {
    LoreTheme {
        LoreBackground {
            TranslationLanguagesScreen(
                uiState = TranslationSettingsUiState(
                    isEngineLoading = false,
                    languageModels = listOf(
                        LanguageModelInfo(
                            language = TranslationLanguage("es", "Spanish"),
                            status = LanguageModelStatus.DOWNLOADED,
                            sizeBytes = 28_500_000L,
                        ),
                        LanguageModelInfo(
                            language = TranslationLanguage("fr", "French"),
                            status = LanguageModelStatus.NOT_DOWNLOADED,
                            sizeBytes = 31_200_000L,
                        ),
                    ),
                ),
                onNavigateBack = {},
                onManageLanguageModel = { _, _ -> },
            )
        }
    }
}
