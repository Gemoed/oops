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
package com.common.lore.feature.browser.impl.components.chrome

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.browser.impl.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NewTabSearchPillButton(
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isNoOpenTabsBackdrop: Boolean = false,
) {
    val description = stringResource(R.string.feature_browser_impl_new_tab_search_button)
    val pillContainerColor = when {
        isNoOpenTabsBackdrop -> Color.White.copy(alpha = 0.16f)
        isPrivate -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val pillContentColor = when {
        isNoOpenTabsBackdrop -> Color.White
        isPrivate -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    BottomBarPillButton(
        onClick = onClick,
        containerColor = pillContainerColor,
        contentColor = pillContentColor,
        contentDescription = description,
        modifier = modifier,
    ) {
        Icon(
            painter = painterResource(LoreIcons.Plus),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
        )
    }
}

@ThemePreviews
@Composable
private fun NewTabSearchPillButtonPreview() {
    LoreTheme {
        NewTabSearchPillButton(
            isPrivate = false,
            onClick = {},
        )
    }
}
