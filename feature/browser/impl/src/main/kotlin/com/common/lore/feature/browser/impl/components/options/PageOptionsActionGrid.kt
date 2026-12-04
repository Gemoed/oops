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
package com.common.lore.feature.browser.impl.components.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.core.domain.extensions.PageOptionsExtensionsState
import com.common.lore.core.model.browser.ActiveTabNavigationState
import com.common.lore.core.model.browser.ConnectionSecurityState
import com.common.lore.core.model.browser.SiteSecurityInfo
import com.common.lore.core.model.data.Extension
import com.common.lore.core.ui.rememberLoreChromeHaptics
import com.common.lore.feature.browser.impl.R
import com.common.lore.feature.browser.impl.components.chrome.TranslucentSurfaceTokens
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PageOptionsActionGrid(
    session: ActiveTabNavigationState,
    hasActivePage: Boolean,
    isCurrentPageBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onFindInPage: () -> Unit,
    onShareLink: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onResetZoom: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    modifier: Modifier = Modifier,
    siteSecurityInfo: SiteSecurityInfo? = null,
    onOpenSiteSecurity: () -> Unit = {},
    onOpenTranslatePage: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    extensionsStateFlow: StateFlow<PageOptionsExtensionsState> = MutableStateFlow(PageOptionsExtensionsState()),
    onEnsureExtensionCatalogLoaded: () -> Unit = {},
    onTriggerExtensionAction: (extensionId: String, isPageAction: Boolean) -> Unit = { _, _ -> },
    onOpenInstalledExtension: (String) -> Unit = {},
    onOpenExtensionDetails: (String) -> Unit = {},
    onQuickInstallExtension: (Extension) -> Unit = {},
    onOpenManageExtensions: () -> Unit = {},
    onOpenDiscoverExtensions: (String) -> Unit = {},
) {
    val chromeHaptics = rememberLoreChromeHaptics()
    val rawContainerColor = if (session.isPrivate) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val itemAlpha = TranslucentSurfaceTokens.floatingSheetItemAlpha(
        isDarkSurface = rawContainerColor.luminance() < 0.5f,
    )
    val baseContainerColor = rawContainerColor.copy(alpha = itemAlpha)
    val selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = itemAlpha)
    val tileColors = ListItemDefaults.segmentedColors(
        containerColor = baseContainerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = selectedContainerColor,
        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        disabledContainerColor = rawContainerColor.copy(alpha = itemAlpha * 0.55f),
        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledLeadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
    )
    val rowItemColors = ListItemDefaults.segmentedColors(
        containerColor = baseContainerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = selectedContainerColor,
        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTrailingContentColor = MaterialTheme.colorScheme.primary,
        disabledContainerColor = rawContainerColor.copy(alpha = itemAlpha * 0.55f),
        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
        disabledLeadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
        disabledTrailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            HorizontalSegmentedActionItem(
                icon = if (isCurrentPageBookmarked) LoreIcons.PinFilled else LoreIcons.Pin,
                label = stringResource(
                    if (isCurrentPageBookmarked) {
                        R.string.feature_browser_impl_action_pinned
                    } else {
                        R.string.feature_browser_impl_action_pin
                    },
                ),
                index = 0,
                count = 3,
                enabled = hasActivePage,
                selected = isCurrentPageBookmarked,
                colors = tileColors,
                onClick = {
                    if (isCurrentPageBookmarked) {
                        chromeHaptics.performUnpinWebsite()
                    } else {
                        chromeHaptics.performPinWebsite()
                    }
                    onToggleBookmark()
                },
                modifier = Modifier.weight(1f),
            )
            HorizontalSegmentedActionItem(
                icon = LoreIcons.PageSearch,
                label = stringResource(R.string.feature_browser_impl_action_find),
                index = 1,
                count = 3,
                enabled = hasActivePage,
                selected = session.findInPage.isActive,
                colors = tileColors,
                onClick = onFindInPage,
                modifier = Modifier.weight(1f),
            )
            HorizontalSegmentedActionItem(
                icon = LoreIcons.ShareAndroid,
                label = stringResource(R.string.feature_browser_impl_action_share),
                index = 2,
                count = 3,
                enabled = hasActivePage,
                selected = false,
                colors = tileColors,
                onClick = onShareLink,
                modifier = Modifier.weight(1f),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            val securityIcon = when (siteSecurityInfo?.securityState) {
                ConnectionSecurityState.SECURE_VERIFIED,
                ConnectionSecurityState.SECURE_IDENTIFIED,
                -> LoreIcons.LockFilled

                ConnectionSecurityState.INSECURE,
                ConnectionSecurityState.WARNING_MIXED_OR_EXCEPTION,
                -> LoreIcons.Unlocked

                else -> if (session.isSecure) LoreIcons.LockFilled else LoreIcons.CircleInfoFilled
            }
            val securitySubtitleRes = when (siteSecurityInfo?.securityState) {
                ConnectionSecurityState.SECURE_VERIFIED,
                ConnectionSecurityState.SECURE_IDENTIFIED,
                -> R.string.feature_browser_impl_security_connection_secure

                ConnectionSecurityState.INSECURE -> R.string.feature_browser_impl_security_connection_insecure

                ConnectionSecurityState.WARNING_MIXED_OR_EXCEPTION -> R.string.feature_browser_impl_security_connection_warning

                ConnectionSecurityState.INTERNAL -> R.string.feature_browser_impl_security_connection_internal

                null -> if (session.isSecure) {
                    R.string.feature_browser_impl_security_connection_secure
                } else {
                    R.string.feature_browser_impl_security_connection_insecure
                }
            }
            SegmentedShortcutRow(
                icon = securityIcon,
                label = stringResource(R.string.feature_browser_impl_security_row_title),
                index = 0,
                count = 5,
                colors = rowItemColors,
                enabled = hasActivePage,
                selected = false,
                supportingContent = {
                    if (hasActivePage) {
                        Text(text = stringResource(securitySubtitleRes))
                    }
                },
                onClick = onOpenSiteSecurity,
            )
            SegmentedShortcutRow(
                icon = LoreIcons.ArrowsZoom,
                label = stringResource(R.string.feature_browser_impl_menu_zoom),
                index = 1,
                count = 5,
                colors = rowItemColors,
                enabled = hasActivePage,
                selected = session.zoomLevel != 100,
                supportingContent = {
                    Text(
                        text = stringResource(
                            R.string.feature_browser_impl_zoom_percent,
                            session.zoomLevel,
                        ),
                    )
                },
                trailingContent = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ZoomControlIconButton(
                            icon = LoreIcons.Minus,
                            contentDescription = stringResource(R.string.feature_browser_impl_zoom_out),
                            enabled = hasActivePage && session.zoomLevel > 30,
                            onClick = onZoomOut,
                        )
                        ZoomControlIconButton(
                            icon = LoreIcons.Plus,
                            contentDescription = stringResource(R.string.feature_browser_impl_zoom_in),
                            enabled = hasActivePage && session.zoomLevel < 300,
                            onClick = onZoomIn,
                        )
                    }
                },
                onClick = onResetZoom,
            )
            SegmentedShortcutRow(
                icon = LoreIcons.StudioDisplay,
                label = stringResource(R.string.feature_browser_impl_menu_desktop_site),
                index = 2,
                count = 5,
                colors = rowItemColors,
                enabled = hasActivePage,
                selected = session.isDesktopMode,
                trailingContent = {
                    Switch(
                        checked = session.isDesktopMode,
                        onCheckedChange = null,
                        enabled = hasActivePage,
                        thumbContent = {
                            Icon(
                                painter = painterResource(
                                    if (session.isDesktopMode) LoreIcons.Checkmark else LoreIcons.Cross,
                                ),
                                contentDescription = null,
                                tint = if (session.isDesktopMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    LocalContentColor.current
                                },
                                modifier = Modifier.size(SwitchDefaults.IconSize),
                            )
                        },
                    )
                },
                onClick = onToggleDesktopMode,
            )
            SegmentedShortcutRow(
                icon = LoreIcons.Translate,
                label = stringResource(R.string.feature_browser_impl_menu_translate),
                index = 3,
                count = 5,
                colors = rowItemColors,
                enabled = hasActivePage,
                selected = false,
                onClick = onOpenTranslatePage,
            )
            SegmentedShortcutRow(
                icon = LoreIcons.DownloadFilled,
                label = stringResource(R.string.feature_browser_impl_menu_downloads),
                index = 4,
                count = 5,
                colors = rowItemColors,
                enabled = true,
                selected = false,
                onClick = onOpenDownloads,
            )
        }
        PageOptionsExtensionsSection(
            extensionsStateFlow = extensionsStateFlow,
            rowItemColors = rowItemColors,
            onEnsureCatalogLoaded = onEnsureExtensionCatalogLoaded,
            onTriggerAction = onTriggerExtensionAction,
            onOpenInstalledExtension = onOpenInstalledExtension,
            onOpenExtensionDetails = onOpenExtensionDetails,
            onQuickInstallExtension = onQuickInstallExtension,
            onOpenManageExtensions = onOpenManageExtensions,
            onOpenDiscoverExtensions = onOpenDiscoverExtensions,
        )
    }
}

@ThemePreviews
@Composable
private fun PageOptionsActionGridPreview() {
    LoreTheme {
        PageOptionsActionGrid(
            session = ActiveTabNavigationState(
                url = "https://kotlinlang.org",
                title = "Kotlin",
            ),
            hasActivePage = true,
            isCurrentPageBookmarked = true,
            onToggleBookmark = {},
            onFindInPage = {},
            onShareLink = {},
            onZoomOut = {},
            onZoomIn = {},
            onResetZoom = {},
            onToggleDesktopMode = {},
        )
    }
}
