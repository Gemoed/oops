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
package com.common.lore.core.ui

import android.graphics.Matrix
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews

/**
 * Container shapes for the icon badge in [LoreEmptyStatePlaceholder].
 */
enum class LoreEmptyStateShape {
    /** Ten-petal scalloped badge suited for no-results / error-adjacent states. */
    Scalloped,

    /** Soft four-leaf clover badge suited for neutral empty prompts. */
    Clover,
}

@Immutable
private class EmptyStatePolygonShape(
    private val badgeShape: LoreEmptyStateShape,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val outerRadius = size.minDimension / 2f
        val (polygon, rotationDegrees) = when (badgeShape) {
            LoreEmptyStateShape.Scalloped -> RoundedPolygon.star(
                numVerticesPerRadius = 10,
                radius = outerRadius,
                innerRadius = outerRadius * 0.85f,
                rounding = CornerRounding(
                    radius = outerRadius * 0.16f,
                    smoothing = 0.25f,
                ),
                innerRounding = CornerRounding(
                    radius = outerRadius * 0.14f,
                    smoothing = 0.25f,
                ),
                centerX = centerX,
                centerY = centerY,
            ) to -90f

            LoreEmptyStateShape.Clover -> RoundedPolygon.star(
                numVerticesPerRadius = 4,
                radius = outerRadius,
                innerRadius = outerRadius * 0.72f,
                rounding = CornerRounding(
                    radius = outerRadius * 0.36f,
                    smoothing = 0.5f,
                ),
                innerRounding = CornerRounding(
                    radius = outerRadius * 0.20f,
                    smoothing = 0.4f,
                ),
                centerX = centerX,
                centerY = centerY,
            ) to 45f
        }
        val androidPath = polygon.toPath()
        val matrix = Matrix().apply {
            postRotate(rotationDegrees, centerX, centerY)
        }
        androidPath.transform(matrix)
        return Outline.Generic(androidPath.asComposePath())
    }
}

/**
 * Reusable centered empty/placeholder state featuring a polygonal icon container,
 * icon, title, and optional subtitle styled with Material 3 tokens.
 */
@Composable
fun LoreEmptyStatePlaceholder(
    @DrawableRes iconRes: Int,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    iconContentDescription: String? = null,
    badgeShape: LoreEmptyStateShape = LoreEmptyStateShape.Scalloped,
    badgeSize: Dp = 104.dp,
    iconSize: Dp = 44.dp,
    badgeColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitleStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val containerShape = remember(badgeShape) { EmptyStatePolygonShape(badgeShape) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.size(badgeSize),
            shape = containerShape,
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
private fun LoreEmptyStatePlaceholderNoResultsPreview() {
    LoreTheme {
        Surface {
            LoreEmptyStatePlaceholder(
                iconRes = LoreIcons.PageCrossFilled,
                title = "No results found",
                subtitle = "Try a different keyword or browse categories",
                badgeShape = LoreEmptyStateShape.Scalloped,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun LoreEmptyStatePlaceholderEmptyPromptPreview() {
    LoreTheme {
        Surface {
            LoreEmptyStatePlaceholder(
                iconRes = LoreIcons.SearchMenuFilled,
                title = "Search for a setting",
                subtitle = "Find settings by name, feature, or keyword",
                badgeShape = LoreEmptyStateShape.Clover,
            )
        }
    }
}
