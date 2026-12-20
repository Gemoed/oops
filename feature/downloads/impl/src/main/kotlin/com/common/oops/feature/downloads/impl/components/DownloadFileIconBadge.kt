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
package com.common.oops.feature.downloads.impl.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.model.browser.DownloadRecord
import com.common.oops.core.ui.OopsMotion
import com.common.oops.feature.downloads.impl.DownloadFilterCategory
import com.common.oops.feature.downloads.impl.filterCategory

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadFileIconBadge(
    record: DownloadRecord,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    badgeSize: Dp = 44.dp,
    iconSize: Dp = 20.dp,
) {
    val category = remember(record.mimeType, record.fileName) {
        record.filterCategory()
    }
    val (unselectedContainer, unselectedContent) = downloadBadgeColors(
        category = category,
        isSelected = false,
    )
    val iconRes = if (isSelected) {
        OopsIcons.Check
    } else {
        remember(record.mimeType, record.fileName) {
            downloadFileTypeIcon(
                mimeType = record.mimeType,
                fileName = record.fileName,
            )
        }
    }

    if (!isSelected) {
        val staticShape = CachedDownloadStaticShapes.getOrPut(category) {
            MorphPolygonShape(
                morph = CachedDownloadBadgeMorphs.getOrPut(category) {
                    Morph(start = downloadBadgePolygon(category = category), end = MaterialShapes.Circle)
                },
                progressProvider = { 0f },
            )
        }
        Box(
            modifier = modifier
                .size(badgeSize)
                .background(color = unselectedContainer, shape = staticShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = unselectedContent,
                modifier = Modifier.size(iconSize),
            )
        }
        return
    }

    val morph = remember(category) {
        CachedDownloadBadgeMorphs.getOrPut(category) {
            Morph(start = downloadBadgePolygon(category = category), end = MaterialShapes.Circle)
        }
    }
    val standardMotionScheme = OopsMotion.standard
    val selectionProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = standardMotionScheme.fastSpatialSpec(),
        label = "badge_shape_morph",
    )
    val shape = remember(morph) {
        MorphPolygonShape(morph = morph, progressProvider = { selectionProgress })
    }
    val (selectedContainer, selectedContent) = downloadBadgeColors(
        category = category,
        isSelected = true,
    )
    val colorFraction = selectionProgress.coerceIn(0f, 1f)
    val containerColor = lerp(unselectedContainer, selectedContainer, colorFraction)
    val contentColor = lerp(unselectedContent, selectedContent, colorFraction)
    val resolvedShape: Shape = if (colorFraction >= 0.999f) CircleShape else shape

    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(resolvedShape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun downloadBadgePolygon(
    category: DownloadFilterCategory,
): RoundedPolygon = when (category) {
    DownloadFilterCategory.DOCUMENTS -> MaterialShapes.Cookie7Sided

    DownloadFilterCategory.IMAGES -> MaterialShapes.Clover4Leaf

    DownloadFilterCategory.AUDIO -> MaterialShapes.Cookie9Sided

    DownloadFilterCategory.VIDEO -> MaterialShapes.Gem

    DownloadFilterCategory.OTHER,
    DownloadFilterCategory.ALL,
    -> MaterialShapes.SoftBurst
}

private val CachedDownloadBadgeMorphs = java.util.EnumMap<DownloadFilterCategory, Morph>(
    DownloadFilterCategory::class.java,
)

private val CachedDownloadStaticShapes = java.util.EnumMap<DownloadFilterCategory, Shape>(
    DownloadFilterCategory::class.java,
)

private class MorphPolygonShape(
    private val morph: Morph,
    private val progressProvider: () -> Float,
) : Shape {
    private val matrix = Matrix()
    private val androidPath = android.graphics.Path()
    private val composePath = androidPath.asComposePath()
    private var cachedWidth = -1f
    private var cachedHeight = -1f
    private var cachedProgress = Float.NaN
    private var cachedOutline: Outline.Generic? = null

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val progress = progressProvider()
        val existing = cachedOutline
        if (existing != null &&
            cachedWidth == size.width &&
            cachedHeight == size.height &&
            cachedProgress == progress
        ) {
            return existing
        }
        androidPath.rewind()
        morph.toPath(progress = progress, path = androidPath)
        matrix.reset()
        matrix.scale(size.width, size.height)
        composePath.transform(matrix)
        cachedWidth = size.width
        cachedHeight = size.height
        cachedProgress = progress
        return Outline.Generic(composePath).also { cachedOutline = it }
    }
}

@Composable
private fun downloadBadgeColors(
    category: DownloadFilterCategory,
    isSelected: Boolean,
): Pair<Color, Color> {
    if (isSelected) {
        return MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
    }
    return when (category) {
        DownloadFilterCategory.DOCUMENTS ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer

        DownloadFilterCategory.IMAGES ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer

        DownloadFilterCategory.AUDIO ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer

        DownloadFilterCategory.VIDEO ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer

        DownloadFilterCategory.OTHER,
        DownloadFilterCategory.ALL,
        ->
            MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/**
 * Maps a download's MIME type and file name to an outlined Material Symbols icon matching Firefox for Android.
 */
@DrawableRes
internal fun downloadFileTypeIcon(mimeType: String?, fileName: String?): Int {
    val contentTypeIcon = mimeType?.let { contentType ->
        when {
            contentType.contains("image/", ignoreCase = true) -> OopsIcons.Image

            contentType.contains("audio/", ignoreCase = true) -> OopsIcons.MusicNote

            contentType.contains("video/", ignoreCase = true) -> OopsIcons.Movie

            contentType.contains("application/", ignoreCase = true) -> {
                when {
                    contentType.contains("rar", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("zip", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("7z", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("tar", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("freearc", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("gzip", ignoreCase = true) -> OopsIcons.FolderZip
                    contentType.contains("octet-stream", ignoreCase = true) -> null
                    contentType.contains("vnd.android.package-archive", ignoreCase = true) -> null
                    else -> OopsIcons.Description
                }
            }

            contentType.contains("text/", ignoreCase = true) -> OopsIcons.Description

            else -> null
        }
    }

    return contentTypeIcon ?: when {
        fileName?.endsWith("apk", ignoreCase = true) == true -> OopsIcons.Android
        fileName?.endsWith("zip", ignoreCase = true) == true -> OopsIcons.FolderZip
        fileName?.endsWith("pdf", ignoreCase = true) == true -> OopsIcons.Description
        else -> OopsIcons.Draft
    }
}
