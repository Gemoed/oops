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

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.SearchEngineId
import com.common.lore.core.ui.DevicePreviews
import com.common.lore.core.ui.LorePreviewParameterData

internal class SettingsUiStatePreviewParameterProvider : PreviewParameterProvider<SettingsUiState> {
    override val values: Sequence<SettingsUiState> = sequenceOf(
        SettingsUiState.Loading,
        SettingsUiState.Success(
            userData = LorePreviewParameterData.sampleUserData,
            isDefaultBrowser = false,
            supportsDynamicColor = true,
        ),
        SettingsUiState.Success(
            userData = LorePreviewParameterData.sampleUserData.copy(
                searchEngineId = SearchEngineId.CUSTOM,
                customSearchEngineName = "Startpage",
                customSearchEngineUrl = "https://www.startpage.com/sp/search?q=%s",
                useDynamicColor = true,
            ),
            isDefaultBrowser = true,
            supportsDynamicColor = true,
        ),
    )
}

@ThemePreviews
@Composable
private fun SettingsScreenPreview(
    @PreviewParameter(SettingsUiStatePreviewParameterProvider::class)
    uiState: SettingsUiState,
) {
    LoreTheme {
        LoreBackground {
            SettingsScreen(
                uiState = uiState,
                onNavigateTo = {},
                onNavigateBack = {},
                onRequestDefaultBrowser = {},
            )
        }
    }
}

@DevicePreviews
@Composable
private fun SettingsScreenDevicePreview() {
    LoreTheme {
        LoreBackground {
            SettingsScreen(
                uiState = SettingsUiStatePreviewParameterProvider().values.drop(1).first(),
                onNavigateTo = {},
                onNavigateBack = {},
                onRequestDefaultBrowser = {},
            )
        }
    }
}
