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
package com.common.oops.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews

/**
 * Container shapes for the icon badge in [OopsEmptyStatePlaceholder], backed by Material 3
 * [MaterialShapes].
 */
enum class OopsEmptyStateShape {
    /** Scalloped burst badge suited for no-results / error-adjacent states. */
    Scalloped,

    /** Soft four-leaf clover badge suited for neutral empty prompts. */
    Clover,

    /** Soft rounded hexagon/gem badge suited for library and downloads empty states. */
    Hexagon,
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OopsEmptyStateShape.toContainerShape(): Shape = when (this) {
    OopsEmptyStateShape.Scalloped -> MaterialShapes.SoftBurst.toShape()
    OopsEmptyStateShape.Clover -> MaterialShapes.Clover4Leaf.toShape()
    OopsEmptyStateShape.Hexagon -> MaterialShapes.Gem.toShape()
}

/**
 * Reusable centered empty/placeholder state featuring a polygonal icon container,
 * icon, title, and optional subtitle styled with Material 3 tokens.
 */
@Composable
fun OopsEmptyStatePlaceholder(
    @DrawableRes iconRes: Int,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    iconContentDescription: String? = null,
    badgeShape: OopsEmptyStateShape = OopsEmptyStateShape.Scalloped,
    badgeSize: Dp = 104.dp,
    iconSize: Dp = 44.dp,
    badgeColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitleStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    OopsEmptyStatePlaceholder(
        iconRes = iconRes,
        title = title,
        badgeShape = badgeShape.toContainerShape(),
        modifier = modifier,
        subtitle = subtitle,
        iconContentDescription = iconContentDescription,
        badgeSize = badgeSize,
        iconSize = iconSize,
        badgeColor = badgeColor,
        iconTint = iconTint,
        titleStyle = titleStyle,
        titleColor = titleColor,
        subtitleStyle = subtitleStyle,
        subtitleColor = subtitleColor,
    )
}

/**
 * Reusable centered empty/placeholder state featuring a custom [Shape] icon container (such as a
 * [MaterialShapes] polygon converted via [toShape]), icon, title, and optional subtitle.
 */
@Composable
fun OopsEmptyStatePlaceholder(
    @DrawableRes iconRes: Int,
    title: String,
    badgeShape: Shape,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    iconContentDescription: String? = null,
    badgeSize: Dp = 104.dp,
    iconSize: Dp = 44.dp,
    badgeColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitleStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.size(badgeSize),
            shape = badgeShape,
            color = badgeColor,
            contentColor = iconTint,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = iconContentDescription,
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = title,
            style = titleStyle,
            color = titleColor,
            textAlign = TextAlign.Center,
        )

        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = subtitleStyle,
                color = subtitleColor,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun OopsEmptyStatePlaceholderNoResultsPreview() {
    OopsTheme {
        Surface {
            OopsEmptyStatePlaceholder(
                iconRes = OopsIcons.PageCrossFilled,
                title = "No results found",
                subtitle = "Try a different keyword or browse categories",
                badgeShape = OopsEmptyStateShape.Scalloped,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun OopsEmptyStatePlaceholderEmptyPromptPreview() {
    OopsTheme {
        Surface {
            OopsEmptyStatePlaceholder(
                iconRes = OopsIcons.SearchMenuFilled,
                title = "Search for a setting",
                subtitle = "Find settings by name, feature, or keyword",
                badgeShape = OopsEmptyStateShape.Clover,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun OopsEmptyStatePlaceholderHexagonPreview() {
    OopsTheme {
        Surface {
            OopsEmptyStatePlaceholder(
                iconRes = OopsIcons.Download,
                title = "You’ll find your downloads here",
                subtitle = "You can save images and files to view offline or share in other apps",
                badgeShape = OopsEmptyStateShape.Hexagon,
            )
        }
    }
}
