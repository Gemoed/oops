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

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.browser.AddressBarSuggestion
import com.common.lore.feature.browser.impl.components.chrome.searchBarFallbackIcon
import com.common.lore.feature.browser.impl.components.chrome.searchBarFallbackTint

/**
 * Renders the leading icon for a recorded [AddressBarSuggestion.RecentSearch] using the
 * originating search engine's favicon/logo when recorded, or a neutral History clock when
 * pre-attribution rows lack engine metadata (matching Firefox's search-history behavior).
 */
@Composable
internal fun RecentSearchLeadingIcon(
    recent: AddressBarSuggestion.RecentSearch,
    iconSize: Dp = 24.dp,
) {
    val engineId = recent.searchEngineId
    val faviconUrl = recent.faviconUrl
    if (engineId == null && faviconUrl.isNullOrBlank()) {
        LeadingDrawableIcon(
            icon = LoreIcons.History,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            iconSize = iconSize,
        )
    } else {
        FaviconLeadingIcon(
            faviconUrl = faviconUrl,
            fallbackIcon = searchBarFallbackIcon(searchEngineId = engineId, isSearchQuery = true),
            fallbackTint = searchBarFallbackTint(searchEngineId = engineId),
            iconSize = iconSize,
        )
    }
}

@Composable
internal fun FaviconLeadingIcon(
    faviconUrl: String?,
    @DrawableRes fallbackIcon: Int,
    fallbackTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconSize: Dp = 24.dp,
) {
    if (faviconUrl.isNullOrBlank()) {
        LeadingDrawableIcon(icon = fallbackIcon, tint = fallbackTint, iconSize = iconSize)
        return
    }
    val context = LocalContext.current
    val request = remember(faviconUrl) {
        ImageRequest.Builder(context)
            .data(faviconUrl)
            .crossfade(true)
            .build()
    }
    var isLoaded by remember(faviconUrl) { mutableStateOf(false) }
    Box(
        modifier = Modifier.size(iconSize),
        contentAlignment = Alignment.Center,
    ) {
        if (!isLoaded) {
            LeadingDrawableIcon(icon = fallbackIcon, tint = fallbackTint, iconSize = iconSize)
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            onSuccess = { isLoaded = true },
            modifier = Modifier
                .size(iconSize)
                .clip(RoundedCornerShape(6.dp)),
        )
    }
}

@Composable
internal fun LeadingDrawableIcon(
    @DrawableRes icon: Int,
    tint: Color,
    iconSize: Dp = 24.dp,
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(iconSize),
    )
}

@ThemePreviews
@Composable
private fun FaviconLeadingIconPreview() {
    LoreTheme {
        FaviconLeadingIcon(
            faviconUrl = null,
            fallbackIcon = LoreIcons.History,
        )
    }
}
