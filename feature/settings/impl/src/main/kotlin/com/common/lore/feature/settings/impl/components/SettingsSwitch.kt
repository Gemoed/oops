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
package com.common.lore.feature.settings.impl.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews

/**
 * Material 3 [Switch] displaying a checkmark thumb icon when checked and a cross thumb icon when unchecked.
 */
@Composable
internal fun SettingsSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = {
            Icon(
                painter = painterResource(
                    if (checked) LoreIcons.IconCheckmark1 else LoreIcons.IconCross,
                ),
                contentDescription = null,
                tint = if (checked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    LocalContentColor.current
                },
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        },
    )
}

@ThemePreviews
@Composable
private fun SettingsSwitchCheckedPreview() {
    LoreTheme {
        SettingsSwitch(checked = true, onCheckedChange = {})
    }
}

@ThemePreviews
@Composable
private fun SettingsSwitchUncheckedPreview() {
    LoreTheme {
        SettingsSwitch(checked = false, onCheckedChange = {})
    }
}
