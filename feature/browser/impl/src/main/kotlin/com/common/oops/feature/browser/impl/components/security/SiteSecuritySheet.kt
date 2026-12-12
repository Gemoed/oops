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
package com.common.oops.feature.browser.impl.components.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ConnectionSecurityState
import com.common.oops.core.model.browser.CookieBannerPageStatus
import com.common.oops.core.model.browser.SitePermissionEntry
import com.common.oops.core.model.browser.SitePermissionScope
import com.common.oops.core.model.browser.SitePermissionState
import com.common.oops.core.model.browser.SiteSecurityInfo
import com.common.oops.core.ui.search.browserSheetItemContainerColor
import com.common.oops.feature.browser.impl.R
import com.common.oops.feature.browser.impl.components.OopsBottomSheet

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SiteSecuritySheet(
    securityInfo: SiteSecurityInfo,
    permissions: List<SitePermissionEntry>,
    onDismiss: () -> Unit,
    onToggleTrackingProtection: (exempt: Boolean) -> Unit,
    onToggleCookieBannerException: (exempt: Boolean) -> Unit,
    onUpdatePermission: (SitePermissionScope, SitePermissionState) -> Unit,
    onClearSiteData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val itemColors = ListItemDefaults.segmentedColors(
        containerColor = browserSheetItemContainerColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val isWebSite = securityInfo.securityState != ConnectionSecurityState.INTERNAL &&
        securityInfo.origin.isNotBlank()

    OopsBottomSheet(
        onDismiss = onDismiss,
        fillMaxHeightFraction = null,
        containerColor = if (securityInfo.isPrivate) {
            MaterialTheme.colorScheme.surfaceDim
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SecurityHeaderCard(securityInfo = securityInfo, itemColors = itemColors)

            if (isWebSite) {
                val protectionsEnabled = !securityInfo.isTrackingProtectionException
                val cookieBannerEnabled = securityInfo.cookieBannerStatus != CookieBannerPageStatus.SITE_EXEMPTED

                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    SegmentedListItem(
                        onClick = { onToggleTrackingProtection(protectionsEnabled) },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                        colors = itemColors,
                        leadingContent = {
                            Icon(
                                painter = painterResource(OopsIcons.ShieldCheckFilled),
                                contentDescription = null,
                            )
                        },
                        supportingContent = {
                            val trackerCount = securityInfo.blockedTrackerCount
                            Text(
                                text = if (protectionsEnabled) {
                                    stringResource(R.string.feature_browser_impl_security_etp_on_count, trackerCount)
                                } else {
                                    stringResource(R.string.feature_browser_impl_security_etp_off)
                                },
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = protectionsEnabled,
                                onCheckedChange = { enabled -> onToggleTrackingProtection(!enabled) },
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_browser_impl_security_etp_title))
                    }

                    SegmentedListItem(
                        onClick = { onToggleCookieBannerException(cookieBannerEnabled) },
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                        colors = itemColors,
                        leadingContent = {
                            Icon(
                                painter = painterResource(OopsIcons.CookiesFilled),
                                contentDescription = null,
                            )
                        },
                        supportingContent = {
                            Text(text = stringResource(cookieBannerStatusRes(securityInfo.cookieBannerStatus)))
                        },
                        trailingContent = {
                            Switch(
                                checked = cookieBannerEnabled,
                                onCheckedChange = { enabled -> onToggleCookieBannerException(!enabled) },
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_browser_impl_security_cookie_banner_title))
                    }
                }

                if (permissions.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.feature_browser_impl_security_permissions_header),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                        permissions.forEachIndexed { index, entry ->
                            val nextState = when (entry.decision) {
                                SitePermissionState.ALLOW -> SitePermissionState.DENY
                                SitePermissionState.DENY -> SitePermissionState.DEFAULT
                                SitePermissionState.DEFAULT -> SitePermissionState.ALLOW
                            }
                            SegmentedListItem(
                                onClick = { onUpdatePermission(entry.scope, nextState) },
                                shapes = ListItemDefaults.segmentedShapes(index = index, count = permissions.size),
                                colors = itemColors,
                                leadingContent = {
                                    Icon(
                                        painter = painterResource(scopeIcon(entry.scope)),
                                        contentDescription = null,
                                    )
                                },
                                supportingContent = {
                                    Text(text = stringResource(decisionLabelRes(entry.decision)))
                                },
                            ) {
                                Text(text = stringResource(scopeLabelRes(entry.scope)))
                            }
                        }
                    }
                }

                if (securityInfo.baseDomain.isNotBlank()) {
                    SegmentedListItem(
                        onClick = { showClearConfirmDialog = true },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            leadingContentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        leadingContent = {
                            Icon(
                                painter = painterResource(OopsIcons.TrashCan),
                                contentDescription = null,
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_browser_impl_security_clear_site_data))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp + navBarBottomPadding))
        }
    }

    if (showClearConfirmDialog) {
        val domainLabel = securityInfo.baseDomain.ifBlank { securityInfo.host }
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = {
                Text(text = stringResource(R.string.feature_browser_impl_security_clear_dialog_title))
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.feature_browser_impl_security_clear_dialog_body,
                        domainLabel,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearSiteData()
                    },
                ) {
                    Text(text = stringResource(R.string.feature_browser_impl_security_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text(text = stringResource(R.string.feature_browser_impl_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SecurityHeaderCard(
    securityInfo: SiteSecurityInfo,
    itemColors: androidx.compose.material3.ListItemColors,
) {
    val iconRes = when (securityInfo.securityState) {
        ConnectionSecurityState.SECURE_VERIFIED,
        ConnectionSecurityState.SECURE_IDENTIFIED,
        -> OopsIcons.LockFilled

        ConnectionSecurityState.INSECURE,
        ConnectionSecurityState.WARNING_MIXED_OR_EXCEPTION,
        -> OopsIcons.Unlocked

        ConnectionSecurityState.INTERNAL -> OopsIcons.CircleInfoFilled
    }
    val statusText = when (securityInfo.securityState) {
        ConnectionSecurityState.SECURE_VERIFIED,
        ConnectionSecurityState.SECURE_IDENTIFIED,
        -> stringResource(R.string.feature_browser_impl_security_connection_secure)

        ConnectionSecurityState.INSECURE ->
            stringResource(R.string.feature_browser_impl_security_connection_insecure)

        ConnectionSecurityState.WARNING_MIXED_OR_EXCEPTION ->
            stringResource(R.string.feature_browser_impl_security_connection_warning)

        ConnectionSecurityState.INTERNAL ->
            stringResource(R.string.feature_browser_impl_security_connection_internal)
    }

    SegmentedListItem(
        onClick = {},
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        colors = itemColors,
        leadingContent = {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = statusText)
                securityInfo.certificateIssuer?.let { issuer ->
                    Text(
                        text = stringResource(R.string.feature_browser_impl_security_verified_by, issuer),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
    ) {
        Text(
            text = securityInfo.host.ifBlank { stringResource(R.string.feature_browser_impl_page_options_empty_url) },
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun cookieBannerStatusRes(status: CookieBannerPageStatus): Int = when (status) {
    CookieBannerPageStatus.NONE -> R.string.feature_browser_impl_security_cookie_banner_active
    CookieBannerPageStatus.DETECTED -> R.string.feature_browser_impl_security_cookie_banner_detected
    CookieBannerPageStatus.HANDLED -> R.string.feature_browser_impl_security_cookie_banner_handled
    CookieBannerPageStatus.SITE_EXEMPTED -> R.string.feature_browser_impl_security_cookie_banner_exempted
}

private fun decisionLabelRes(state: SitePermissionState): Int = when (state) {
    SitePermissionState.ALLOW -> R.string.feature_browser_impl_allow
    SitePermissionState.DENY -> R.string.feature_browser_impl_deny
    SitePermissionState.DEFAULT -> R.string.feature_browser_impl_security_permission_ask
}

private fun scopeIcon(scope: SitePermissionScope): Int = when (scope) {
    SitePermissionScope.LOCATION -> OopsIcons.LocationFilled

    SitePermissionScope.CAMERA -> OopsIcons.VideoFilled

    SitePermissionScope.MICROPHONE -> OopsIcons.MicrophoneFilled

    SitePermissionScope.NOTIFICATIONS -> OopsIcons.BellFilled

    SitePermissionScope.PERSISTENT_STORAGE -> OopsIcons.DatabaseFilled

    SitePermissionScope.DRM -> OopsIcons.PlayCircleFilled

    SitePermissionScope.AUTOPLAY_AUDIBLE,
    SitePermissionScope.AUTOPLAY_INAUDIBLE,
    -> OopsIcons.VolumeFullFilled

    SitePermissionScope.LOCAL_DEVICE_ACCESS,
    SitePermissionScope.LOCAL_NETWORK_ACCESS,
    -> OopsIcons.RouterFilled
}

private fun scopeLabelRes(scope: SitePermissionScope): Int = when (scope) {
    SitePermissionScope.LOCATION -> R.string.feature_browser_impl_permission_location

    SitePermissionScope.CAMERA -> R.string.feature_browser_impl_permission_camera

    SitePermissionScope.MICROPHONE -> R.string.feature_browser_impl_permission_microphone

    SitePermissionScope.NOTIFICATIONS -> R.string.feature_browser_impl_security_perm_notifications

    SitePermissionScope.PERSISTENT_STORAGE -> R.string.feature_browser_impl_security_perm_storage

    SitePermissionScope.DRM -> R.string.feature_browser_impl_security_perm_drm

    SitePermissionScope.AUTOPLAY_AUDIBLE,
    SitePermissionScope.AUTOPLAY_INAUDIBLE,
    -> R.string.feature_browser_impl_security_perm_autoplay

    SitePermissionScope.LOCAL_DEVICE_ACCESS -> R.string.feature_browser_impl_security_perm_local_device

    SitePermissionScope.LOCAL_NETWORK_ACCESS -> R.string.feature_browser_impl_security_perm_local_network
}

@ThemePreviews
@Composable
private fun SiteSecuritySheetPreview() {
    OopsTheme {
        SiteSecuritySheet(
            securityInfo = SiteSecurityInfo(
                origin = "https://kotlinlang.org",
                host = "kotlinlang.org",
                baseDomain = "kotlinlang.org",
                securityState = ConnectionSecurityState.SECURE_VERIFIED,
                certificateIssuer = "Let's Encrypt",
                blockedTrackerCount = 4,
                cookieBannerStatus = CookieBannerPageStatus.HANDLED,
            ),
            permissions = listOf(
                SitePermissionEntry(
                    scope = SitePermissionScope.LOCATION,
                    origin = "https://kotlinlang.org",
                    decision = SitePermissionState.ALLOW,
                    isPrivate = false,
                ),
            ),
            onDismiss = {},
            onToggleTrackingProtection = {},
            onToggleCookieBannerException = {},
            onUpdatePermission = { _, _ -> },
            onClearSiteData = {},
        )
    }
}
