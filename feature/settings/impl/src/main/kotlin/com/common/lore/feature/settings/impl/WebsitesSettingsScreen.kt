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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.model.data.ConfigurableSitePermission
import com.common.lore.core.ui.LorePreviewParameterData
import com.common.lore.feature.settings.impl.components.SettingsIconBadge
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.SettingsSwitch
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors

@Composable
internal fun WebsitesSettingsRoute(
    onNavigateBack: () -> Unit,
    onOpenAutoplay: () -> Unit,
    onOpenPermission: (ConfigurableSitePermission) -> Unit,
    onOpenTranslationLanguages: () -> Unit,
    onOpenTranslationNeverSites: () -> Unit,
    modifier: Modifier = Modifier,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    translationViewModel: TranslationSettingsViewModel = hiltViewModel(),
) {
    val uiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val translationUiState by translationViewModel.uiState.collectAsStateWithLifecycle()

    WebsitesSettingsScreen(
        uiState = uiState,
        translationUiState = translationUiState,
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
    uiState: SettingsUiState,
    translationUiState: TranslationSettingsUiState,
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
        subtitle = stringResource(R.string.feature_settings_impl_root_websites_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        when (uiState) {
            SettingsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is SettingsUiState.Success -> {
                val itemColors = settingsSegmentedColors()
                val permissions = uiState.userData.sitePermissions
                val configurablePermissions = ConfigurableSitePermission.entries

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = settingsLazyListContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    item(key = "segment-permissions") {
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

                    item(key = "segment-media") {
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

                    item(key = "segment-translation") {
                        SettingsSectionGroup(
                            title = stringResource(R.string.feature_settings_impl_websites_subsection_translation),
                        ) {
                            SegmentedListItem(
                                onClick = {
                                    onToggleOfferTranslation(!translationUiState.offerPopupEnabled)
                                },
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
                                        checked = translationUiState.offerPopupEnabled,
                                        onCheckedChange = onToggleOfferTranslation,
                                    )
                                },
                            ) {
                                Text(text = stringResource(R.string.feature_settings_impl_translations_offer_popup))
                            }

                            SegmentedListItem(
                                onClick = onOpenTranslationLanguages,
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
                        }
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
                uiState = SettingsUiState.Success(
                    userData = LorePreviewParameterData.sampleUserData,
                    isDefaultBrowser = false,
                    supportsDynamicColor = true,
                ),
                translationUiState = TranslationSettingsUiState(
                    isLoading = false,
                    isSupported = true,
                    offerPopupEnabled = true,
                ),
                onNavigateBack = {},
            )
        }
    }
}
