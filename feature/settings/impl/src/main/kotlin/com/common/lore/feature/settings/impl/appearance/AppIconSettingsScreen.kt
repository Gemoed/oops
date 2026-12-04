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
package com.common.lore.feature.settings.impl.appearance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.AppIconVariant
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.adaptiveIconPainterResource
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.labelRes
import com.common.lore.core.designsystem.R as DesignSystemR

@Composable
internal fun AppIconSettingsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppearanceSettingsViewModel = hiltViewModel(),
) {
    val slice by viewModel.uiState.collectAsStateWithLifecycle()

    AppIconSettingsScreen(
        selectedIcon = slice.appIcon,
        onNavigateBack = onNavigateBack,
        onSelectAppIcon = viewModel::onSelectAppIcon,
        modifier = modifier,
    )
}

@Composable
internal fun AppIconSettingsScreen(
    selectedIcon: AppIconVariant,
    onNavigateBack: () -> Unit,
    onSelectAppIcon: (AppIconVariant) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_app_icon),
        subtitle = stringResource(R.string.feature_settings_impl_app_icon_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val context = LocalContext.current
        val defaultIconPainter = adaptiveIconPainterResource(
            context = context,
            id = LoreIcons.LauncherPreview,
        )
        val variants = AppIconVariant.entries
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 96.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            items(
                items = variants,
                key = { it.name },
                contentType = { "app_icon_option" },
            ) { variant ->
                val selected = selectedIcon == variant
                AppIconGridOption(
                    variant = variant,
                    selected = selected,
                    defaultIconPainter = defaultIconPainter,
                    onClick = { onSelectAppIcon(variant) },
                )
            }
        }
    }
}

@Composable
private fun AppIconGridOption(
    variant: AppIconVariant,
    selected: Boolean,
    defaultIconPainter: Painter?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(variant.labelRes())
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = label }
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppIconPreviewTile(
            variant = variant,
            selected = selected,
            defaultIconPainter = defaultIconPainter,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )

        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        RadioButton(
            selected = selected,
            onClick = null,
        )
    }
}

@Composable
private fun AppIconPreviewTile(
    variant: AppIconVariant,
    selected: Boolean,
    defaultIconPainter: Painter?,
    modifier: Modifier = Modifier,
) {
    val containerColor = when (variant) {
        AppIconVariant.DEFAULT -> MaterialTheme.colorScheme.surfaceContainerLow
        AppIconVariant.LIGHT -> Color(0xFFFFF4F4)
        AppIconVariant.DARK -> Color(0xFF102C78)
        AppIconVariant.MONOCHROME -> Color(0xFF4A4A4A)
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.largeIncreased,
        color = containerColor,
        border = if (selected) {
            BorderStroke(
                width = 3.dp,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            null
        },
        tonalElevation = 1.dp,
    ) {
        if (variant == AppIconVariant.DEFAULT) {
            if (defaultIconPainter != null) {
                Image(
                    painter = defaultIconPainter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            val foregroundTint = when (variant) {
                AppIconVariant.LIGHT -> Color(0xFF1C58D6)
                AppIconVariant.DARK -> Color(0xFFFFD6E0)
                AppIconVariant.MONOCHROME -> Color.White
                AppIconVariant.DEFAULT -> Color.Unspecified
            }
            Icon(
                painter = painterResource(DesignSystemR.drawable.ic_launcher_monochrome_foreground),
                contentDescription = null,
                tint = foregroundTint,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
            )
        }
    }
}

@ThemePreviews
@Composable
private fun AppIconSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            AppIconSettingsScreen(
                selectedIcon = AppIconVariant.DEFAULT,
                onNavigateBack = {},
                onSelectAppIcon = {},
            )
        }
    }
}
