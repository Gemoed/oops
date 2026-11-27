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
package com.common.lore.feature.tabs.impl.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.tabs.impl.R

/**
 * Browsing mode filter displayed inside the Tab Switcher sheet.
 */
enum class TabBrowsingMode {
    NORMAL,
    PRIVATE,
}

/**
 * Normal / Private mode segmented toggle for partitioning normal and ephemeral private tabs.
 */
@Composable
internal fun TabModeToggle(
    selectedMode: TabBrowsingMode,
    normalCount: Int,
    privateCount: Int,
    onSelectMode: (TabBrowsingMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = selectedMode == TabBrowsingMode.NORMAL,
            onClick = { onSelectMode(TabBrowsingMode.NORMAL) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            icon = {},
        ) {
            Icon(
                painter = painterResource(LoreIcons.Tab),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "${stringResource(R.string.feature_tabs_impl_mode_normal)} ($normalCount)")
        }
        SegmentedButton(
            selected = selectedMode == TabBrowsingMode.PRIVATE,
            onClick = { onSelectMode(TabBrowsingMode.PRIVATE) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            icon = {},
        ) {
            Icon(
                painter = painterResource(LoreIcons.VisibilityOff),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "${stringResource(R.string.feature_tabs_impl_mode_private)} ($privateCount)")
        }
    }
}

@ThemePreviews
@Composable
private fun TabModeToggleNormalPreview() {
    LoreTheme {
        TabModeToggle(
            selectedMode = TabBrowsingMode.NORMAL,
            normalCount = 4,
            privateCount = 1,
            onSelectMode = {},
        )
    }
}

@ThemePreviews
@Composable
private fun TabModeTogglePrivatePreview() {
    LoreTheme {
        TabModeToggle(
            selectedMode = TabBrowsingMode.PRIVATE,
            normalCount = 2,
            privateCount = 3,
            onSelectMode = {},
        )
    }
}
