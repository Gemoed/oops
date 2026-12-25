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
package com.common.oops.feature.settings.impl.about

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.designsystem.theme.OopsBackground
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.update.UpdateState
import com.common.oops.core.ui.ClipboardFeedbackPolicy
import com.common.oops.feature.settings.api.AppLinksConfig
import com.common.oops.feature.settings.impl.R
import com.common.oops.feature.settings.impl.components.SettingsIconBadge
import com.common.oops.feature.settings.impl.components.SettingsScrollableColumn
import com.common.oops.feature.settings.impl.components.SettingsSectionGroup
import com.common.oops.feature.settings.impl.components.SettingsSegmentedContentPadding
import com.common.oops.feature.settings.impl.components.SettingsSubPageScaffold
import com.common.oops.feature.settings.impl.components.SettingsTooltipIconButton
import com.common.oops.feature.settings.impl.components.settingsSegmentedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

internal fun createContactTeamEmailIntent(
    contactTeamEmail: String,
    subject: String,
    body: String,
): Intent = Intent(Intent.ACTION_SENDTO).apply {
    data = "mailto:$contactTeamEmail".toUri()
    putExtra(Intent.EXTRA_SUBJECT, subject)
    putExtra(Intent.EXTRA_TEXT, body)
}

/**
 * About & support route. Uses the validated [AppLinksConfig.termsPrivacyUrl] and
 * [AppLinksConfig.contactTeamEmail] injected from the app shell; no placeholder links or emails
 * are defined in this feature module.
 */
@Composable
internal fun AboutSettingsRoute(
    appLinksConfig: AppLinksConfig,
    onNavigateBack: () -> Unit,
    onOpenTermsAndPrivacy: (String) -> Unit,
    onOpenLicenses: () -> Unit,
    onShowSnackbar: suspend (String, String?) -> Boolean,
    modifier: Modifier = Modifier,
    launchEmailIntent: (Context, Intent) -> Unit = { context, intent ->
        context.startActivity(intent)
    },
    updateState: UpdateState = UpdateState.NotOffered,
    onUpdateRowClick: () -> Unit = {},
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
                launchEmailIntent(
                    context,
                    createContactTeamEmailIntent(
                        contactTeamEmail = appLinksConfig.contactTeamEmail,
                        subject = emailSubject,
                        body = emailBody,
                    ),
                )
            } catch (_: ActivityNotFoundException) {
                coroutineScope.launch {
                    onShowSnackbar(noEmailAppMessage, null)
                }
            } catch (_: SecurityException) {
                coroutineScope.launch {
                    onShowSnackbar(noEmailAppMessage, null)
                }
            }
        },
        onOpenTermsAndPrivacy = { onOpenTermsAndPrivacy(appLinksConfig.termsPrivacyUrl) },
        onOpenLicenses = onOpenLicenses,
        onCopyVersionInfo = {
            coroutineScope.launch {
                withContext(Dispatchers.IO) {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Oops version", versionLabel))
                }
                if (ClipboardFeedbackPolicy.shouldShowInAppConfirmation(Build.VERSION.SDK_INT)) {
                    onShowSnackbar(copiedMessage, null)
                }
            }
        },
        installedVersionName = versionInfo.versionName,
        updateState = updateState,
        onUpdateRowClick = onUpdateRowClick,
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
    installedVersionName: String = "",
    updateState: UpdateState = UpdateState.NotOffered,
    onUpdateRowClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    SettingsSubPageScaffold(
        title = stringResource(R.string.feature_settings_impl_help_and_settings),
        subtitle = stringResource(R.string.feature_settings_impl_about_page_subtitle),
        onNavigateBack = onNavigateBack,
        navigationIcon = {
            SettingsTooltipIconButton(
                iconRes = OopsIcons.ArrowBack,
                contentDescription = stringResource(R.string.feature_settings_impl_navigate_back),
                onClick = onNavigateBack,
            )
        },
        modifier = modifier,
    ) { padding ->
        val itemColors = settingsSegmentedColors()
        SettingsScrollableColumn(padding = padding) {
            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_about_support_section),
            ) {
                SegmentedListItem(
                    onClick = onContactTeam,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    leadingContent = {
                        SettingsIconBadge(iconRes = OopsIcons.BugReport)
                    },
                    supportingContent = {
                        Text(text = stringResource(R.string.feature_settings_impl_help_contact_team_subtitle))
                    },
                ) {
                    Text(text = stringResource(R.string.feature_settings_impl_help_contact_team))
                }
            }

            if (updateState !is UpdateState.NotOffered) {
                SettingsSectionGroup(
                    title = stringResource(R.string.feature_settings_impl_update_section_title),
                ) {
                    AppUpdateRow(
                        state = updateState,
                        installedVersionName = installedVersionName,
                        onClick = onUpdateRowClick,
                    )
                }
            }

            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_about_legal_section),
            ) {
                SegmentedListItem(
                    onClick = onOpenTermsAndPrivacy,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    leadingContent = {
                        SettingsIconBadge(iconRes = OopsIcons.Description)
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
                        SettingsIconBadge(iconRes = OopsIcons.Handshake)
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

            SettingsSectionGroup(
                title = stringResource(R.string.feature_settings_impl_about_app_info_section),
            ) {
                SegmentedListItem(
                    onClick = onCopyVersionInfo,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    colors = itemColors,
                    contentPadding = SettingsSegmentedContentPadding,
                    leadingContent = {
                        SettingsIconBadge(iconRes = OopsIcons.Info)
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

@ThemePreviews
@Composable
private fun AboutSettingsScreenPreview() {
    OopsTheme {
        OopsBackground {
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
