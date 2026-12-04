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
package com.common.lore.feature.settings.impl.websites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.allowIconRes
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import com.common.lore.feature.settings.impl.labelRes
import com.common.lore.feature.settings.impl.policyFor

@Composable
internal fun WebsitesSettingsRoute(
    onNavigateBack: () -> Unit,
    onOpenAutoplay: () -> Unit,
    onOpenPermission: (ConfigurableSitePermission) -> Unit,
    onOpenTranslationLanguages: () -> Unit,
    onOpenTranslationNeverSites: () -> Unit,
    modifier: Modifier = Modifier,
    websitesViewModel: WebsitesSettingsViewModel = hiltViewModel(),
    translationViewModel: TranslationSettingsViewModel = hiltViewModel(),
) {
    val slice by websitesViewModel.uiState.collectAsStateWithLifecycle()
    val translationUiState by translationViewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(translationViewModel) {
        translationViewModel.refreshEngineState()
        onPauseOrDispose {}
    }

    WebsitesSettingsScreen(
        slice = slice,
        isTranslationEngineLoading = translationUiState.isEngineLoading,
        isTranslationSupported = translationUiState.isSupported,
        offerTranslationPopupEnabled = translationUiState.offerPopupEnabled,
        onNavigateBack = onNavigateBack,
        onOpenAutoplay = onOpenAutoplay,
        onOpenPermission = onOpenPermission,
        onToggleOfferTranslation = translationViewModel::onToggleOfferPopup,
        onOpenTranslationLanguages = onOpenTranslationLanguages,
        onOpenTranslationNeverSites = onOpenTranslationNeverSites,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WebsitesSettingsScreen(
    slice: WebsitesSlice,
    isTranslationEngineLoading: Boolean,
    isTranslationSupported: Boolean,
    offerTranslationPopupEnabled: Boolean,
    onNavigateBack: () -> Unit,
    onOpenAutoplay: () -> Unit = {},
    onOpenPermission: (ConfigurableSitePermission) -> Unit = {},
    onToggleOfferTranslation: (Boolean) -> Unit = {},
    onOpenTranslationLanguages: () -> Unit = {},
    onOpenTranslationNeverSites: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_root_websites_title),
        subtitle = stringResource(R.string.feature_settings_impl_websites_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        val permissions = slice.sitePermissions
        val configurablePermissions = ConfigurableSitePermission.entries
        val translationsSupported = isTranslationEngineLoading || isTranslationSupported

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "segment-permissions", contentType = "permissions_section") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_websites_subsection_permissions),
                ) {
                    configurablePermissions.forEachIndexed { idx, permission ->
                        val policy = permissions.policyFor(permission)
                        SegmentedListItem(
                            onClick = { onOpenPermission(permission) },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = idx,
                                count = configurablePermissions.size,
                            ),
                            colors = itemColors,
                            contentPadding = SettingsSegmentedContentPadding,
                            leadingContent = {
                                SettingsIconBadge(iconRes = permission.allowIconRes())
                            },
                            supportingContent = {
                                Text(text = stringResource(policy.labelRes()))
                            },
                        ) {
                            Text(text = stringResource(permission.labelRes()))
                        }
                    }
                }
            }

            item(key = "segment-media", contentType = "media_section") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_websites_subsection_media),
                ) {
                    SegmentedListItem(
                        onClick = onOpenAutoplay,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        leadingContent = {
                            SettingsIconBadge(iconRes = LoreIcons.PlayCircleFilled)
                        },
                        supportingContent = {
                            Text(text = stringResource(permissions.autoplay.labelRes()))
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_site_autoplay))
                    }
                }
            }

            item(key = "segment-translation", contentType = "translation_section") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_websites_subsection_translation),
                ) {
                    SegmentedListItem(
                        onClick = {
                            if (translationsSupported) {
                                onToggleOfferTranslation(!offerTranslationPopupEnabled)
                            }
                        },
                        enabled = translationsSupported,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(
                                text = stringResource(
                                    R.string.feature_settings_impl_translations_offer_popup_subtitle,
                                ),
                            )
                        },
                        trailingContent = {
                            SettingsSwitch(
                                checked = offerTranslationPopupEnabled,
                                onCheckedChange = onToggleOfferTranslation,
                                enabled = translationsSupported,
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_translations_offer_popup))
                    }

                    SegmentedListItem(
                        onClick = onOpenTranslationLanguages,
                        enabled = translationsSupported,
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(
                                text = stringResource(
                                    R.string.feature_settings_impl_translations_languages_subtitle,
                                ),
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_translations_languages_title))
                    }

                    SegmentedListItem(
                        onClick = onOpenTranslationNeverSites,
                        enabled = translationsSupported,
                        shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        supportingContent = {
                            Text(
                                text = stringResource(
                                    R.string.feature_settings_impl_translations_never_sites_subtitle,
                                ),
                            )
                        },
                    ) {
                        Text(
                            text = stringResource(
                                R.string.feature_settings_impl_translations_never_sites_title,
                            ),
                        )
                    }

                    if (!isTranslationEngineLoading && !isTranslationSupported) {
                        Text(
                            text = stringResource(R.string.feature_settings_impl_translations_unsupported),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun WebsitesSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            WebsitesSettingsScreen(
                slice = WebsitesSlice(),
                isTranslationEngineLoading = false,
                isTranslationSupported = true,
                offerTranslationPopupEnabled = true,
                onNavigateBack = {},
            )
        }
    }
}
