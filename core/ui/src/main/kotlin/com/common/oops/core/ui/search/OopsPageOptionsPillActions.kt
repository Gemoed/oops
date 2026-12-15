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
package com.common.oops.core.ui.search

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal val PageActionsOuterPadding = 12.dp
internal val PageActionsInnerPadding = 4.dp
internal val PageActionsButtonSpacing = 8.dp

/**
 * Navigation, copy, and reload actions displayed by [OopsSearchInputPill] when resting inside
 * page options before the user taps the address text to edit.
 */
data class OopsPageOptionsPillActions(
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val canCopyAndReload: Boolean,
    val isLoading: Boolean,
    val onGoBack: () -> Unit,
    val onGoForward: () -> Unit,
    val onCopyLink: () -> Unit,
    val onReloadOrStop: () -> Unit,
    val onEnterEditMode: () -> Unit,
)

@Composable
internal fun CorePillPageActionRow(
    alphaProvider: () -> Float,
    contentPadding: PaddingValues,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .morphReveal(alphaProvider)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(PageActionsButtonSpacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CorePillActionIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(
            IconButtonDefaults.extraSmallContainerSize(
                IconButtonDefaults.IconButtonWidthOption.Uniform,
            ),
        ),
        shapes = IconButtonDefaults.shapes(
            shape = IconButtonDefaults.smallRoundShape,
            pressedShape = IconButtonDefaults.smallPressedShape,
        ),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(IconButtonDefaults.smallIconSize),
        )
    }
}

internal fun Modifier.morphReveal(alphaProvider: () -> Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val reveal = alphaProvider().coerceIn(0f, 1f)
    val width = (placeable.width * reveal).roundToInt()
    layout(width, placeable.height) {
        placeable.placeRelative(0, 0)
    }
}.graphicsLayer {
    val reveal = alphaProvider().coerceIn(0f, 1f)
    alpha = reveal
    val scale = 0.8f + 0.2f * reveal
    scaleX = scale
    scaleY = scale
}
