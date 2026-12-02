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
package com.common.lore.feature.browser.impl.components.options

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HorizontalSegmentedActionItem(
    @DrawableRes icon: Int,
    label: String,
    index: Int,
    count: Int,
    enabled: Boolean,
    selected: Boolean,
    colors: ListItemColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        selected = selected,
        onClick = onClick,
        shapes = horizontalSegmentedShapes(index = index, count = count),
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun horizontalSegmentedShapes(
    index: Int,
    count: Int,
): ListItemShapes {
    val defaultShapes = ListItemDefaults.shapes()
    val outerRadius = 18.dp
    val innerRadius = 6.dp
    val baseShape = when {
        count <= 1 -> RoundedCornerShape(outerRadius)

        index == 0 -> RoundedCornerShape(
            topStart = outerRadius,
            bottomStart = outerRadius,
            topEnd = innerRadius,
            bottomEnd = innerRadius,
        )

        index == count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            bottomStart = innerRadius,
            topEnd = outerRadius,
            bottomEnd = outerRadius,
        )

        else -> RoundedCornerShape(innerRadius)
    }
    val activeShape = RoundedCornerShape(14.dp)
    return defaultShapes.copy(
        shape = baseShape,
        selectedShape = activeShape,
        pressedShape = activeShape,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ZoomControlIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(
            shape = IconButtonDefaults.smallRoundShape,
            pressedShape = IconButtonDefaults.smallPressedShape,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(IconButtonDefaults.smallContainerSize()),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(IconButtonDefaults.smallIconSize),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SegmentedShortcutRow(
    @DrawableRes icon: Int,
    label: String,
    index: Int,
    count: Int,
    colors: ListItemColors,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
    supportingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val baseShapes = ListItemDefaults.segmentedShapes(index = index, count = count)
    val resolvedShapes = if (index == count - 1) {
        val bottomCorner = CornerSize(24.dp)
        val concentricBottomShape = (baseShapes.shape as? CornerBasedShape)?.copy(
            bottomStart = bottomCorner,
            bottomEnd = bottomCorner,
        ) ?: baseShapes.shape
        baseShapes.copy(shape = concentricBottomShape)
    } else {
        baseShapes
    }
    SegmentedListItem(
        selected = selected,
        onClick = onClick,
        shapes = resolvedShapes,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        colors = colors,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        leadingContent = {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
        supportingContent = supportingContent,
        trailingContent = trailingContent,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@ThemePreviews
@Composable
private fun HorizontalSegmentedActionItemPreview() {
    LoreTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            HorizontalSegmentedActionItem(
                icon = LoreIcons.Pin,
                label = "Bookmark",
                index = 0,
                count = 2,
                enabled = true,
                selected = false,
                colors = ListItemDefaults.segmentedColors(),
                onClick = {},
                modifier = Modifier.weight(1f),
            )
            HorizontalSegmentedActionItem(
                icon = LoreIcons.ShareAndroid,
                label = "Share",
                index = 1,
                count = 2,
                enabled = true,
                selected = false,
                colors = ListItemDefaults.segmentedColors(),
                onClick = {},
                modifier = Modifier.weight(1f),
            )
        }
    }
}
