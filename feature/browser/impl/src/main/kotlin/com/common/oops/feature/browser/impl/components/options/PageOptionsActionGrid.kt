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
package com.common.oops.feature.browser.impl.components.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ActiveTabNavigationState
import com.common.oops.core.ui.rememberOopsChromeHaptics
import com.common.oops.core.ui.search.browserSheetItemContainerColor
import com.common.oops.feature.browser.impl.R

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
    onOpenSiteSettings: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    blockedTrackerCount: Int? = null,
) {
    val chromeHaptics = rememberOopsChromeHaptics()
    val baseContainerColor = browserSheetItemContainerColor()
    val selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
    val tileColors = ListItemDefaults.segmentedColors(
        containerColor = baseContainerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        leadingContentColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = selectedContainerColor,
        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        disabledContainerColor = baseContainerColor.copy(alpha = 0.55f),
        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledLeadingContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    )
    val rowItemColors = ListItemDefaults.segmentedColors(
        containerColor = baseContainerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        leadingContentColor = MaterialTheme.colorScheme.onSurface,
        trailingContentColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = selectedContainerColor,
        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTrailingContentColor = MaterialTheme.colorScheme.primary,
        disabledContainerColor = baseContainerColor.copy(alpha = 0.55f),
        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
        disabledLeadingContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledTrailingContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            HorizontalSegmentedActionItem(
                icon = if (isCurrentPageBookmarked) OopsIcons.KeepFilled else OopsIcons.Keep,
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
                icon = OopsIcons.FeatureSearch,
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
                icon = OopsIcons.Share,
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
            SegmentedShortcutRow(
                icon = OopsIcons.Download,
                label = stringResource(R.string.feature_browser_impl_action_downloads),
                index = 0,
                count = 4,
                colors = rowItemColors,
                enabled = true,
                selected = false,
                onClick = onOpenDownloads,
            )
            SegmentedShortcutRow(
                icon = OopsIcons.ZoomOutMap,
                label = stringResource(R.string.feature_browser_impl_menu_zoom),
                index = 1,
                count = 4,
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
                    ZoomSplitButton(
                        zoomOutEnabled = hasActivePage && session.zoomLevel > 30,
                        zoomInEnabled = hasActivePage && session.zoomLevel < 300,
                        onZoomOut = onZoomOut,
                        onZoomIn = onZoomIn,
                    )
                },
                onClick = onResetZoom,
            )
            SegmentedShortcutRow(
                icon = OopsIcons.DesktopMac,
                label = stringResource(R.string.feature_browser_impl_menu_desktop_site),
                index = 2,
                count = 4,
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
                                    if (session.isDesktopMode) OopsIcons.Check else OopsIcons.Close,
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
                icon = OopsIcons.Tune,
                label = stringResource(R.string.feature_browser_impl_menu_site_settings),
                index = 3,
                count = 4,
                colors = rowItemColors,
                enabled = true,
                selected = false,
                onClick = onOpenSiteSettings,
            )
        }

        if (hasActivePage && blockedTrackerCount != null) {
            BlockedTrackerSummaryCard(
                blockedTrackerCount = blockedTrackerCount,
                colors = rowItemColors,
                onClick = onOpenSiteSettings,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BlockedTrackerSummaryCard(
    blockedTrackerCount: Int,
    colors: ListItemColors,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        colors = colors,
        leadingContent = {
            Icon(
                painter = painterResource(OopsIcons.Block),
                contentDescription = null,
            )
        },
        supportingContent = {
            Text(
                text = stringResource(R.string.feature_browser_impl_options_blocked_trackers_hint),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Text(
            text = stringResource(
                R.string.feature_browser_impl_options_blocked_trackers_count,
                blockedTrackerCount,
            ),
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@ThemePreviews
@Composable
private fun PageOptionsActionGridPreview() {
    OopsTheme {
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
            onOpenDownloads = {},
            blockedTrackerCount = 31,
        )
    }
}
