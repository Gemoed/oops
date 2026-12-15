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
package com.common.oops.feature.archive.impl.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.common.oops.core.common.url.OopsUrlUtils
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.TabSummary
import com.common.oops.core.ui.OopsMotion
import com.common.oops.feature.archive.impl.R

/**
 * Archived tab row rendered as a selectable segmented list item.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun ArchiveListItem(
    tab: TabSummary,
    index: Int,
    count: Int,
    isSelectedProvider: () -> Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSelected = isSelectedProvider()
    val domain = remember(tab.url) { OopsUrlUtils.extractDisplayHost(tab.url) }
    val title = tab.title.ifBlank {
        domain.ifBlank {
            stringResource(R.string.feature_archive_impl_untitled)
        }
    }
    val segmentedShapes = ListItemDefaults.segmentedShapes(
        index = index,
        count = count,
    )
    val itemShape = if (isSelected) segmentedShapes.selectedShape else segmentedShapes.shape
    val colorEffectsSpec = OopsMotion.standard.fastEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = colorEffectsSpec,
        label = "archive_item_container_color",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorEffectsSpec,
        label = "archive_item_content_color",
    )
    val supportingColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = colorEffectsSpec,
        label = "archive_item_supporting_color",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = itemShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = stringResource(R.string.feature_archive_impl_select_item_hint),
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ArchivedTabFavicon(
                faviconUrl = tab.faviconUrl,
                isSelected = isSelected,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (domain.isNotBlank()) {
                    Text(
                        text = domain,
                        style = MaterialTheme.typography.bodyMedium,
                        color = supportingColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArchivedTabFavicon(
    faviconUrl: String?,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    val effectsSpec = OopsMotion.standard.fastEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = effectsSpec,
        label = "archive_badge_container_color",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = effectsSpec,
        label = "archive_badge_content_color",
    )

    Surface(
        modifier = modifier.size(40.dp),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Crossfade(
            targetState = isSelected,
            animationSpec = OopsMotion.standard.fastEffectsSpec(),
            label = "archive_badge_icon_crossfade",
        ) { selected ->
            if (selected) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(OopsIcons.Check),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else if (!faviconUrl.isNullOrBlank()) {
                val basePainter = painterResource(OopsIcons.Globe)
                val tint = LocalContentColor.current
                val fallbackPainter = remember(basePainter, tint) {
                    TintedPainter(delegate = basePainter, tint = tint)
                }
                AsyncImage(
                    model = faviconUrl,
                    contentDescription = null,
                    placeholder = fallbackPainter,
                    error = fallbackPainter,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                )
            } else {
                ArchivedTabFallbackIcon()
            }
        }
    }
}

@Composable
private fun ArchivedTabFallbackIcon() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(OopsIcons.Globe),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
    }
}

private class TintedPainter(
    private val delegate: Painter,
    private val tint: Color,
) : Painter() {
    override val intrinsicSize: Size get() = delegate.intrinsicSize

    override fun DrawScope.onDraw() {
        with(delegate) {
            draw(size = size, colorFilter = ColorFilter.tint(tint))
        }
    }
}

@ThemePreviews
@Composable
private fun ArchiveListItemPreview() {
    OopsTheme {
        ArchiveListItem(
            tab = TabSummary(
                id = "1",
                url = "https://developer.android.com/jetpack/compose",
                title = "Jetpack Compose Documentation",
                createdAtEpochMs = 1L,
                lastAccessedAtEpochMs = 1L,
            ),
            index = 0,
            count = 1,
            isSelectedProvider = { false },
            onClick = {},
            onLongClick = {},
        )
    }
}

@ThemePreviews
@Composable
private fun ArchiveListItemSelectedPreview() {
    OopsTheme {
        ArchiveListItem(
            tab = TabSummary(
                id = "1",
                url = "https://developer.android.com/jetpack/compose",
                title = "Jetpack Compose Documentation",
                createdAtEpochMs = 1L,
                lastAccessedAtEpochMs = 1L,
            ),
            index = 0,
            count = 1,
            isSelectedProvider = { true },
            onClick = {},
            onLongClick = {},
        )
    }
}
