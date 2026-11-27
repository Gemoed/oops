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
package com.common.lore.feature.browser.impl.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.FindInPageState
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.browser.impl.R

/**
 * Compact Find-in-Page bar showing query input, `current/total` match counter, next/prev controls,
 * and close button.
 */
@Composable
internal fun FindInPageBar(
    state: FindInPageState,
    onQueryChanged: (String) -> Unit,
    onFindPrevious: () -> Unit,
    onFindNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.isActive) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChanged,
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                placeholder = {
                    Text(text = stringResource(R.string.feature_browser_impl_find_placeholder))
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onFindNext() }),
                textStyle = MaterialTheme.typography.bodyMedium,
            )

            Text(
                text = "${state.currentMatch}/${state.totalMatches}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            IconButton(
                onClick = onFindPrevious,
                enabled = state.totalMatches > 0,
            ) {
                Icon(
                    painter = painterResource(LoreIcons.ExpandLess),
                    contentDescription = stringResource(R.string.feature_browser_impl_find_previous),
                )
            }

            IconButton(
                onClick = onFindNext,
                enabled = state.totalMatches > 0,
            ) {
                Icon(
                    painter = painterResource(LoreIcons.ExpandMore),
                    contentDescription = stringResource(R.string.feature_browser_impl_find_next),
                )
            }

            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(LoreIcons.Close),
                    contentDescription = stringResource(R.string.feature_browser_impl_find_close),
                )
            }
        }
    }
}

internal class FindInPagePreviewParameterProvider : PreviewParameterProvider<FindInPageState> {
    override val values: Sequence<FindInPageState> =
        LorePreviewParameterData.sampleFindInPageStates.filter { it.isActive }.asSequence()
}

@ThemePreviews
@Composable
private fun FindInPageBarPreview(
    @PreviewParameter(FindInPagePreviewParameterProvider::class)
    state: FindInPageState,
) {
    LoreTheme {
        FindInPageBar(
            state = state,
            onQueryChanged = {},
            onFindPrevious = {},
            onFindNext = {},
            onClose = {},
        )
    }
}
