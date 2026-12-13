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
package com.common.oops.feature.archive.impl

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews

@ThemePreviews
@Composable
private fun ArchiveScreenPreview(
    @PreviewParameter(ArchiveUiStatePreviewParameterProvider::class)
    uiState: ArchiveUiState,
) {
    OopsTheme {
        Surface {
            ArchiveScreen(
                uiState = uiState,
                onNavigateBack = {},
                onSearchQueryChanged = {},
                onClearSearch = {},
                onRestoreArchivedTab = {},
                onDeleteArchivedTab = {},
                onClearArchive = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun ArchiveScreenDevicePreview() {
    OopsTheme {
        Surface {
            ArchiveScreen(
                uiState = ArchiveUiStatePreviewParameterProvider().values.first(),
                onNavigateBack = {},
                onSearchQueryChanged = {},
                onClearSearch = {},
                onRestoreArchivedTab = {},
                onDeleteArchivedTab = {},
                onClearArchive = {},
            )
        }
    }
}
