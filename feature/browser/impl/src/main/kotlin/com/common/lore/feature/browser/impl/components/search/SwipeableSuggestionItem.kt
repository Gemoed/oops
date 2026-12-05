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
package com.common.lore.feature.browser.impl.components.search

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SwipeableSearchSheetListItem(
    title: String,
    subtitle: String?,
    index: Int,
    count: Int,
    leadingContent: @Composable () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    isPrivate: Boolean = false,
) {
    val dismissState = rememberSwipeToDismissBoxState()

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.fillMaxWidth(),
        onDismiss = { direction ->
            if (direction != SwipeToDismissBoxValue.Settled) {
                onDelete()
            }
        },
        backgroundContent = {},
    ) {
        SearchSheetListItem(
            title = title,
            subtitle = subtitle,
            index = index,
            count = count,
            leadingContent = leadingContent,
            onClick = onClick,
            isPrivate = isPrivate,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchSheetListItem(
    title: String,
    subtitle: String?,
    index: Int,
    count: Int,
    leadingContent: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrivate: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    SearchSheetListItem(
        title = AnnotatedString(title),
        subtitle = subtitle,
        index = index,
        count = count,
        leadingContent = leadingContent,
        onClick = onClick,
        modifier = modifier,
        isPrivate = isPrivate,
        trailingContent = trailingContent,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchSheetListItem(
    title: AnnotatedString,
    subtitle: String?,
    index: Int,
    count: Int,
    leadingContent: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrivate: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val containerColor = if (isPrivate) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    SegmentedListItem(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.segmentedColors(
            containerColor = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        supportingContent = subtitle?.let { text ->
            {
                Text(
                    text = text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@ThemePreviews
@Composable
private fun SwipeableSuggestionItemPreview() {
    LoreTheme {
        SwipeableSearchSheetListItem(
            title = "Jetpack Compose",
            subtitle = "https://developer.android.com/compose",
            index = 0,
            count = 1,
            leadingContent = {
                LeadingDrawableIcon(
                    icon = LoreIcons.History,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            onClick = {},
            onDelete = {},
        )
    }
}
