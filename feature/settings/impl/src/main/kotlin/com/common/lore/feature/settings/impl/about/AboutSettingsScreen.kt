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
package com.common.lore.feature.settings.impl.about

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.designsystem.theme.LoreBackground
import com.common.lore.core.designsystem.theme.LoreTheme
import com.common.lore.core.designsystem.theme.ThemePreviews
import com.common.lore.feature.settings.impl.R
import com.common.lore.feature.settings.impl.components.SettingsSectionGroup
import com.common.lore.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.lore.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.lore.feature.settings.impl.components.settingsLazyListContentPadding
import com.common.lore.feature.settings.impl.components.settingsSegmentedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CONTACT_TEAM_EMAIL = "contact@example.com"
private const val TERMS_AND_PRIVACY_URL = "https://example.com"

private data class AppVersionInfo(
    val versionName: String,
    val versionCode: Long,
)

private fun resolveAppVersionInfo(context: Context): AppVersionInfo = runCatching {
    val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(0),
        )
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    AppVersionInfo(
        versionName = packageInfo.versionName.orEmpty().ifBlank { "0.1.0" },
        versionCode = PackageInfoCompat.getLongVersionCode(packageInfo),
    )
}.getOrDefault(AppVersionInfo(versionName = "0.1.0", versionCode = 1L))

private fun createContactTeamEmailIntent(
    subject: String,
    body: String,
): Intent = Intent(Intent.ACTION_SENDTO).apply {
    data = "mailto:$CONTACT_TEAM_EMAIL".toUri()
    putExtra(Intent.EXTRA_SUBJECT, subject)
    putExtra(Intent.EXTRA_TEXT, body)
}

@Composable
internal fun AboutSettingsRoute(
    onNavigateBack: () -> Unit,
    onOpenTermsAndPrivacy: (String) -> Unit,
    onOpenLicenses: () -> Unit,
    onShowSnackbar: suspend (String, String?) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val versionInfo by produceState(initialValue = AppVersionInfo("0.1.0", 1L), context) {
        value = withContext(Dispatchers.IO) { resolveAppVersionInfo(context) }
    }
    val versionLabel = stringResource(
        R.string.feature_settings_impl_help_app_info_version,
        versionInfo.versionName,
        versionInfo.versionCode,
    )
    val emailSubject = stringResource(
        R.string.feature_settings_impl_help_contact_email_subject,
        versionLabel,
    )
    val emailBody = stringResource(
        R.string.feature_settings_impl_help_contact_email_body,
        versionLabel,
        "${Build.MANUFACTURER} ${Build.MODEL}",
        Build.VERSION.RELEASE.orEmpty(),
    )
    val noEmailAppMessage = stringResource(R.string.feature_settings_impl_help_contact_no_email_app)
    val copiedMessage = stringResource(R.string.feature_settings_impl_about_app_info_copied)

    AboutSettingsScreen(
        versionLabel = versionLabel,
        onNavigateBack = onNavigateBack,
        onContactTeam = {
            try {
                context.startActivity(
                    createContactTeamEmailIntent(
                        subject = emailSubject,
                        body = emailBody,
                    ),
                )
            } catch (_: ActivityNotFoundException) {
                coroutineScope.launch {
                    onShowSnackbar(noEmailAppMessage, null)
                }
            }
        },
        onOpenTermsAndPrivacy = { onOpenTermsAndPrivacy(TERMS_AND_PRIVACY_URL) },
        onOpenLicenses = onOpenLicenses,
        onCopyVersionInfo = {
            coroutineScope.launch {
                withContext(Dispatchers.IO) {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Lore version", versionLabel))
                }
                onShowSnackbar(copiedMessage, null)
            }
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AboutSettingsScreen(
    versionLabel: String,
    onNavigateBack: () -> Unit,
    onContactTeam: () -> Unit,
    onOpenTermsAndPrivacy: () -> Unit,
    onOpenLicenses: () -> Unit,
    onCopyVersionInfo: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_help_and_settings),
        subtitle = stringResource(R.string.feature_settings_impl_about_page_subtitle),
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = settingsLazyListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "segment-support") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_about_support_section),
                ) {
                    SegmentedListItem(
                        onClick = onContactTeam,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        leadingContent = {
                            Icon(
                                painter = painterResource(LoreIcons.BugFilled),
                                contentDescription = null,
                            )
                        },
                        supportingContent = {
                            Text(text = stringResource(R.string.feature_settings_impl_help_contact_team_subtitle))
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_help_contact_team))
                    }
                }
            }

            item(key = "segment-legal-licenses") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_about_legal_section),
                ) {
                    SegmentedListItem(
                        onClick = onOpenTermsAndPrivacy,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        leadingContent = {
                            Icon(
                                painter = painterResource(LoreIcons.FileTextFilled),
                                contentDescription = null,
                            )
                        },
                        supportingContent = {
                            Text(text = stringResource(R.string.feature_settings_impl_help_terms_privacy_subtitle))
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_help_terms_privacy))
                    }

                    SegmentedListItem(
                        onClick = onOpenLicenses,
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        leadingContent = {
                            Icon(
                                painter = painterResource(LoreIcons.HandshakeFilled),
                                contentDescription = null,
                            )
                        },
                        supportingContent = {
                            Text(
                                text = stringResource(
                                    R.string.feature_settings_impl_help_open_source_licenses_subtitle,
                                ),
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_help_open_source_licenses))
                    }
                }
            }

            item(key = "segment-app-info") {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_about_app_info_section),
                ) {
                    SegmentedListItem(
                        onClick = onCopyVersionInfo,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        colors = itemColors,
                        contentPadding = SettingsSegmentedContentPadding,
                        leadingContent = {
                            Icon(
                                painter = painterResource(LoreIcons.CircleInfoFilled),
                                contentDescription = null,
                            )
                        },
                        supportingContent = {
                            Text(text = versionLabel)
                        },
                    ) {
                        Text(text = stringResource(R.string.feature_settings_impl_help_app_info))
                    }
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun AboutSettingsScreenPreview() {
    LoreTheme {
        LoreBackground {
            AboutSettingsScreen(
                versionLabel = "1.2.11 (96)",
                onNavigateBack = {},
                onContactTeam = {},
                onOpenTermsAndPrivacy = {},
                onOpenLicenses = {},
            )
        }
    }
}
