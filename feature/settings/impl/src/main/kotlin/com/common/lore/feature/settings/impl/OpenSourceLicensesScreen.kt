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
package com.common.lore.feature.settings.impl

import androidx.annotation.RawRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.ui.compose.produceLibraries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
internal data class LicenseLibraryItem(
    val uniqueId: String,
    val name: String,
    val subtitle: String,
)

@Composable
private fun rememberProducedLibraries(
    @RawRes aboutLibrariesResId: Int,
): Libs? {
    val context = LocalContext.current
    if (aboutLibrariesResId == 0) return null
    val produced by produceLibraries {
        withContext(Dispatchers.IO) {
            context.resources
                .openRawResource(aboutLibrariesResId)
                .bufferedReader()
                .use { it.readText() }
        }
    }
    return produced
}

private fun Library.toLicenseLibraryItem(): LicenseLibraryItem {
    val licenseNames = licenses
        .map { it.name.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(", ")
    val version = artifactVersion.orEmpty().trim()
    val subtitle = listOf(licenseNames, version)
        .filter { it.isNotEmpty() }
        .joinToString(", ")
    return LicenseLibraryItem(
        uniqueId = uniqueId,
        name = name,
        subtitle = subtitle,
    )
}

private fun Library.resolveFullLicenseText(): String {
    val licenseTexts = licenses
        .mapNotNull { license ->
            license.licenseContent?.trim()?.takeIf { it.isNotEmpty() }
        }
        .distinct()
    if (licenseTexts.isNotEmpty()) {
        return licenseTexts.joinToString("\n\n---\n\n")
    }
    val fallbackParts = buildList {
        licenses.forEach { license ->
            if (license.name.isNotBlank()) add(license.name.trim())
            license.url?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        }
        website?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
    }.distinct()
    return fallbackParts.joinToString("\n")
}

@Composable
internal fun OpenSourceLicensesRoute(
    @RawRes aboutLibrariesResId: Int,
    onNavigateBack: () -> Unit,
    onOpenLibrary: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val libraries = rememberProducedLibraries(aboutLibrariesResId)
    val items = remember(libraries) {
        libraries?.libraries?.map { it.toLicenseLibraryItem() }
    }

    OpenSourceLicensesScreen(
        libraries = items,
        hasLibraryMetadata = aboutLibrariesResId != 0,
        onNavigateBack = onNavigateBack,
        onOpenLibrary = onOpenLibrary,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OpenSourceLicensesScreen(
    libraries: List<LicenseLibraryItem>?,
    hasLibraryMetadata: Boolean,
    onNavigateBack: () -> Unit,
    onOpenLibrary: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_help_open_source_licenses),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        when {
            !hasLibraryMetadata -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.feature_settings_impl_help_open_source_licenses_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            libraries == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            else -> {
                val itemColors = settingsSegmentedColors()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    itemsIndexed(
                        items = libraries,
                        key = { _, item -> item.uniqueId },
                    ) { index, item ->
                        SegmentedListItem(
                            onClick = { onOpenLibrary(item.uniqueId) },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = libraries.size,
                            ),
                            colors = itemColors,
                            contentPadding = SettingsSegmentedContentPadding,
                            supportingContent = item.subtitle.takeIf { it.isNotEmpty() }?.let { sub ->
                                { Text(text = sub) }
                            },
                        ) {
                            Text(text = item.name)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OpenSourceLicenseDetailRoute(
    @RawRes aboutLibrariesResId: Int,
    libraryUniqueId: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val libraries = rememberProducedLibraries(aboutLibrariesResId)
    val library = remember(libraries, libraryUniqueId) {
        libraries?.libraries?.firstOrNull { it.uniqueId == libraryUniqueId }
    }
    val licenseText = remember(library) {
        library?.resolveFullLicenseText().orEmpty()
    }

    OpenSourceLicenseDetailScreen(
        libraryName = library?.name,
        licenseText = licenseText,
        isLoading = aboutLibrariesResId != 0 && libraries == null,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@Composable
internal fun OpenSourceLicenseDetailScreen(
    libraryName: String?,
    licenseText: String,
    isLoading: Boolean,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = libraryName?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.feature_settings_impl_help_open_source_licenses),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val textToShow = licenseText.ifBlank {
                stringResource(R.string.feature_settings_impl_help_open_source_license_unavailable)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp,
                        top = 12.dp,
                        end = 16.dp,
                        bottom = 32.dp + navBarBottom,
                    ),
            ) {
                SelectionContainer {
                    Text(
                        text = textToShow,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun OpenSourceLicensesScreenPreview() {
    LoreTheme {
        LoreBackground {
            OpenSourceLicensesScreen(
                libraries = listOf(
                    LicenseLibraryItem(
                        uniqueId = "androidx.core:core-ktx",
                        name = "AndroidX Core KTX",
                        subtitle = "The Apache Software License, Version 2.0, 1.19.1",
                    ),
                    LicenseLibraryItem(
                        uniqueId = "org.jetbrains.kotlinx:kotlinx-coroutines-core",
                        name = "kotlinx.coroutines",
                        subtitle = "The Apache Software License, Version 2.0, 1.11.0",
                    ),
                    LicenseLibraryItem(
                        uniqueId = "com.mikepenz:aboutlibraries-compose-m3",
                        name = "AboutLibraries Compose M3",
                        subtitle = "The Apache Software License, Version 2.0, 15.3.0",
                    ),
                ),
                hasLibraryMetadata = true,
                onNavigateBack = {},
                onOpenLibrary = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun OpenSourceLicenseDetailScreenPreview() {
    LoreTheme {
        LoreBackground {
            OpenSourceLicenseDetailScreen(
                libraryName = "AndroidX Core KTX",
                licenseText = """
                    Apache License
                    Version 2.0, January 2004
                    http://www.apache.org/licenses/

                    TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION

                    1. Definitions.

                    "License" shall mean the terms and conditions for use, reproduction,
                    and distribution as defined by Sections 1 through 9 of this document.
                """.trimIndent(),
                isLoading = false,
                onNavigateBack = {},
            )
        }
    }
}
