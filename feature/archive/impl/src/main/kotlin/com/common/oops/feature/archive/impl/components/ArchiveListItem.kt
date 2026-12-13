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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import com.common.oops.feature.archive.impl.R

private val ArchivedSegmentedContentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)

/**
 * Archived tab row rendered as a segmented list item with swipe-to-delete and explicit delete action.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ArchiveListItem(
    tab: TabSummary,
    index: Int,
    count: Int,
    colors: ListItemColors,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val domain = remember(tab.url) { OopsUrlUtils.extractDisplayHost(tab.url) }
    val title = tab.title.ifBlank {
        domain.ifBlank {
            stringResource(R.string.feature_archive_impl_untitled)
        }
    }
    val shapes = ListItemDefaults.segmentedShapes(
        index = index,
        count = count,
    )
    val dismissState = rememberSwipeToDismissBoxState()
    val restColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val dismissColor = MaterialTheme.colorScheme.errorContainer

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        onDismiss = { onDelete() },
        modifier = modifier.fillMaxWidth(),
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shapes.shape)
                    .drawBehind {
                        if (dismissState.dismissDirection != SwipeToDismissBoxValue.Settled) {
                            drawRect(
                                lerp(
                                    restColor,
                                    dismissColor,
                                    dismissState.progress,
                                ),
                            )
                        }
                    }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    painter = painterResource(OopsIcons.TrashCan),
                    contentDescription = stringResource(R.string.feature_archive_impl_delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.graphicsLayer {
                        val active = dismissState.dismissDirection != SwipeToDismissBoxValue.Settled
                        val p = if (active) dismissState.progress.coerceIn(0f, 1f) else 0f
                        val scale = 0.8f + 0.2f * p
                        scaleX = scale
                        scaleY = scale
                        alpha = if (active) (0.4f + 0.6f * p).coerceIn(0f, 1f) else 0f
                    },
                )
            }
        },
    ) {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            colors = colors,
            contentPadding = ArchivedSegmentedContentPadding,
            leadingContent = {
                ArchivedTabFavicon(faviconUrl = tab.faviconUrl)
            },
            supportingContent = if (domain.isNotBlank()) {
                {
                    Text(
                        text = domain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                null
            },
            trailingContent = {
                IconButton(onClick = onDelete) {
                    Icon(
                        painter = painterResource(OopsIcons.TrashCan),
                        contentDescription = stringResource(R.string.feature_archive_impl_delete),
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
}

@Composable
private fun ArchivedTabFavicon(
    faviconUrl: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.size(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        if (!faviconUrl.isNullOrBlank()) {
            val basePainter = painterResource(OopsIcons.Window)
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

@Composable
private fun ArchivedTabFallbackIcon() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(OopsIcons.Window),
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
            colors = ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            onClick = {},
            onDelete = {},
        )
    }
}
