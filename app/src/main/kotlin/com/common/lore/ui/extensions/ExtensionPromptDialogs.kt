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
package com.common.lore.ui.extensions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.common.lore.R
import com.common.lore.core.designsystem.icon.LoreIcons
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionIncognitoMode
import com.common.lore.core.model.data.ExtensionInstallError
import com.common.lore.core.model.data.ExtensionPromptRequest
import com.common.lore.core.ui.extensions.PermissionGroupFormatter
import kotlinx.coroutines.delay

private const val SAFETY_DELAY_MS = 1_000L
private const val COLLAPSED_SITE_LIMIT = 5
private const val PERMISSIONS_LEARN_MORE_URL =
    "https://support.mozilla.org/kb/permission-request-messages-firefox-extensions"

@Composable
internal fun ExtensionPromptDialogs(
    promptRequest: ExtensionPromptRequest?,
    onCancelDownload: () -> Unit,
    onResolveInstall: (
        instanceId: String,
        granted: Boolean,
        allowInPrivateBrowsing: Boolean,
        allowTechnicalAndInteractionData: Boolean,
    ) -> Unit,
    onResolveOptional: (instanceId: String, granted: Boolean) -> Unit,
    onResolveUpdate: (instanceId: String, granted: Boolean) -> Unit,
    onDismissPrompt: (instanceId: String?) -> Unit,
    onOpenInstalledSettings: (extensionId: String) -> Unit,
    onOpenUrlInNewTab: (String) -> Unit,
) {
    when (promptRequest) {
        null -> Unit

        is ExtensionPromptRequest.InstallationRequested -> {
            DownloadAddonDialog(
                name = promptRequest.name,
                iconUrl = promptRequest.iconUrl,
                onCancel = onCancelDownload,
            )
        }

        is ExtensionPromptRequest.RequiredPermissions -> {
            PermissionsSheetDialog(
                mode = PermissionPromptMode.INSTALL,
                instanceId = promptRequest.instanceId,
                extension = promptRequest.extension,
                permissions = promptRequest.permissions,
                origins = promptRequest.origins,
                dataCollectionPermissions = promptRequest.dataCollectionPermissions,
                onConfirm = { allowPrivate, allowTechData ->
                    onResolveInstall(promptRequest.instanceId, true, allowPrivate, allowTechData)
                },
                onDeny = {
                    onResolveInstall(promptRequest.instanceId, false, false, false)
                },
                onLearnMore = { onOpenUrlInNewTab(PERMISSIONS_LEARN_MORE_URL) },
            )
        }

        is ExtensionPromptRequest.OptionalPermissions -> {
            PermissionsSheetDialog(
                mode = PermissionPromptMode.OPTIONAL,
                instanceId = promptRequest.instanceId,
                extension = promptRequest.extension,
                permissions = promptRequest.permissions,
                origins = promptRequest.origins,
                dataCollectionPermissions = promptRequest.dataCollectionPermissions,
                onConfirm = { _, _ -> onResolveOptional(promptRequest.instanceId, true) },
                onDeny = { onResolveOptional(promptRequest.instanceId, false) },
                onLearnMore = { onOpenUrlInNewTab(PERMISSIONS_LEARN_MORE_URL) },
            )
        }

        is ExtensionPromptRequest.UpdatePermissions -> {
            PermissionsSheetDialog(
                mode = PermissionPromptMode.UPDATE,
                instanceId = promptRequest.instanceId,
                extension = promptRequest.extension,
                permissions = promptRequest.newPermissions,
                origins = promptRequest.newOrigins,
                dataCollectionPermissions = promptRequest.newDataCollectionPermissions,
                onConfirm = { _, _ -> onResolveUpdate(promptRequest.instanceId, true) },
                onDeny = { onDismissPrompt(promptRequest.instanceId) },
                onLearnMore = { onOpenUrlInNewTab(PERMISSIONS_LEARN_MORE_URL) },
            )
        }

        is ExtensionPromptRequest.PostInstallation -> {
            PostInstallDialog(
                extension = promptRequest.extension,
                onOpenSettings = {
                    onDismissPrompt(null)
                    onOpenInstalledSettings(promptRequest.extension.id)
                },
                onDismiss = { onDismissPrompt(null) },
            )
        }

        is ExtensionPromptRequest.InstallationFailed -> {
            if (promptRequest.error !is ExtensionInstallError.UserCancelled) {
                InstallFailedDialog(
                    request = promptRequest,
                    onOpenBlocklistDetails = { url ->
                        onDismissPrompt(null)
                        onOpenUrlInNewTab(url)
                    },
                    onDismiss = { onDismissPrompt(null) },
                )
            }
        }
    }
}

private enum class PermissionPromptMode {
    INSTALL,
    OPTIONAL,
    UPDATE,
}

@Composable
private fun DownloadAddonDialog(
    name: String?,
    iconUrl: String?,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        icon = {
            ExtensionDialogIcon(iconBytes = null, iconUrl = iconUrl)
        },
        title = {
            Text(
                text = if (!name.isNullOrBlank()) {
                    stringResource(R.string.app_ext_downloading_named_title, name)
                } else {
                    stringResource(R.string.app_ext_downloading_title)
                },
            )
        },
        text = {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(text = stringResource(R.string.app_ext_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PermissionsSheetDialog(
    mode: PermissionPromptMode,
    instanceId: String,
    extension: Extension,
    permissions: List<String>,
    origins: List<String>,
    dataCollectionPermissions: List<String>,
    onConfirm: (allowPrivate: Boolean, allowTechnicalAndInteractionData: Boolean) -> Unit,
    onDeny: () -> Unit,
    onLearnMore: () -> Unit,
) {
    val context = LocalContext.current
    val formatted = remember(instanceId, permissions, origins, dataCollectionPermissions) {
        PermissionGroupFormatter.format(
            context = context,
            permissions = permissions,
            origins = origins,
            dataCollectionPermissions = dataCollectionPermissions,
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTrigger by remember(instanceId) { mutableIntStateOf(0) }
    var safetyDelayPassed by remember(instanceId) { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, instanceId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                safetyDelayPassed = false
                resumeTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(instanceId, resumeTrigger) {
        safetyDelayPassed = false
        delay(SAFETY_DELAY_MS)
        safetyDelayPassed = true
    }

    var allowPrivate by remember(instanceId) { mutableStateOf(false) }
    val hasTechnicalDataOptOut = mode == PermissionPromptMode.INSTALL &&
        dataCollectionPermissions.any { it == "technicalAndInteraction" }
    var allowTechnicalData by remember(instanceId) { mutableStateOf(true) }
    var userScriptsAcknowledged by remember(instanceId) { mutableStateOf(false) }
    var sitesExpanded by remember(instanceId) { mutableStateOf(false) }

    val extensionName = extension.displayName()
    val hasOnlyDataCollection = mode == PermissionPromptMode.OPTIONAL &&
        formatted.permissions.isEmpty() &&
        formatted.allSitesLabel == null &&
        formatted.siteOrigins.isEmpty() &&
        formatted.dataCollectionLabels.isNotEmpty()

    val headerText = when (mode) {
        PermissionPromptMode.INSTALL -> stringResource(R.string.app_ext_perm_install_header, extensionName)

        PermissionPromptMode.OPTIONAL -> if (hasOnlyDataCollection) {
            stringResource(R.string.app_ext_perm_optional_data_header, extensionName)
        } else {
            stringResource(R.string.app_ext_perm_optional_header, extensionName)
        }

        PermissionPromptMode.UPDATE -> stringResource(R.string.app_ext_perm_update_header, extensionName)
    }

    val positiveLabel = when (mode) {
        PermissionPromptMode.INSTALL -> stringResource(R.string.app_ext_add)
        PermissionPromptMode.OPTIONAL -> stringResource(R.string.app_ext_allow)
        PermissionPromptMode.UPDATE -> stringResource(R.string.app_ext_update)
    }
    val negativeLabel = when (mode) {
        PermissionPromptMode.INSTALL, PermissionPromptMode.UPDATE -> stringResource(R.string.app_ext_cancel)
        PermissionPromptMode.OPTIONAL -> stringResource(R.string.app_ext_deny)
    }

    val canConfirm = safetyDelayPassed && (!formatted.hasUserScripts || userScriptsAcknowledged)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDeny,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExtensionDialogIcon(
                    iconBytes = extension.iconBytes ?: extension.installedState?.iconBytes,
                    iconUrl = extension.iconUrl.ifBlank { null },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!hasOnlyDataCollection && formatted.hasAnyPromptableItems) {
                        Text(
                            text = stringResource(R.string.app_ext_perm_install_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (formatted.allSitesLabel != null) {
                PermissionBulletItem(formatted.allSitesLabel!!)
            } else if (formatted.siteOrigins.isNotEmpty()) {
                val visibleSites = if (sitesExpanded) {
                    formatted.siteOrigins
                } else {
                    formatted.siteOrigins.take(COLLAPSED_SITE_LIMIT)
                }
                visibleSites.forEach { label ->
                    PermissionBulletItem(label)
                }
                if (formatted.siteOrigins.size > COLLAPSED_SITE_LIMIT) {
                    Text(
                        text = if (sitesExpanded) {
                            stringResource(R.string.app_ext_perm_show_fewer_sites)
                        } else {
                            stringResource(R.string.app_ext_perm_show_all_sites, formatted.siteOrigins.size)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { sitesExpanded = !sitesExpanded }
                            .padding(vertical = 4.dp),
                    )
                }
            }

            formatted.permissions.forEach { label ->
                PermissionBulletItem(label)
            }

            if (formatted.dataCollectionLabels.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = stringResource(R.string.app_ext_perm_data_collection_heading),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                formatted.dataCollectionLabels.forEach { label ->
                    PermissionBulletItem(label)
                }
            }

            AnimatedVisibility(visible = formatted.hasUserScripts) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_ext_perm_userscripts_warning),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { userScriptsAcknowledged = !userScriptsAcknowledged },
                        ) {
                            Checkbox(
                                checked = userScriptsAcknowledged,
                                onCheckedChange = { userScriptsAcknowledged = it },
                            )
                            Text(
                                text = stringResource(R.string.app_ext_perm_userscripts_checkbox),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            if (mode == PermissionPromptMode.INSTALL &&
                extension.incognitoMode != ExtensionIncognitoMode.NOT_ALLOWED
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { allowPrivate = !allowPrivate },
                ) {
                    Checkbox(
                        checked = allowPrivate,
                        onCheckedChange = { allowPrivate = it },
                    )
                    Text(
                        text = stringResource(R.string.app_ext_perm_allow_private),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (hasTechnicalDataOptOut) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { allowTechnicalData = !allowTechnicalData },
                ) {
                    Checkbox(
                        checked = allowTechnicalData,
                        onCheckedChange = { allowTechnicalData = it },
                    )
                    Text(
                        text = stringResource(R.string.app_ext_perm_share_technical_data),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Text(
                text = stringResource(R.string.app_ext_learn_more),
                style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onLearnMore)
                    .padding(vertical = 4.dp),
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDeny) {
                    Text(text = negativeLabel)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onConfirm(allowPrivate, allowTechnicalData) },
                    enabled = canConfirm,
                ) {
                    Text(text = positiveLabel)
                }
            }
        }
    }
}

@Composable
private fun PermissionBulletItem(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PostInstallDialog(
    extension: Extension,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            ExtensionDialogIcon(
                iconBytes = extension.iconBytes ?: extension.installedState?.iconBytes,
                iconUrl = extension.iconUrl.ifBlank { null },
            )
        },
        title = {
            Text(text = stringResource(R.string.app_ext_post_install_title, extension.displayName()))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = stringResource(R.string.app_ext_post_install_body))
                Text(
                    text = stringResource(R.string.app_ext_post_install_settings_link),
                    style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onOpenSettings),
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(text = stringResource(R.string.app_ext_ok))
            }
        },
    )
}

@Composable
private fun InstallFailedDialog(
    request: ExtensionPromptRequest.InstallationFailed,
    onOpenBlocklistDetails: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val fallbackName = stringResource(R.string.app_ext_install_failed_generic_name)
    val displayName = request.extensionName?.takeIf { it.isNotBlank() } ?: fallbackName

    val (message, blocklistUrl) = when (val err = request.error) {
        is ExtensionInstallError.Blocklisted -> {
            val url = buildAmoBlocklistUrl(err.extensionId, err.extensionVersion)
            stringResource(R.string.app_ext_install_failed_blocklisted, displayName) to url
        }

        is ExtensionInstallError.SoftBlocked -> {
            val url = buildAmoBlocklistUrl(err.extensionId, err.extensionVersion)
            stringResource(R.string.app_ext_install_failed_soft_blocked, displayName) to url
        }

        ExtensionInstallError.CorruptFile ->
            stringResource(R.string.app_ext_install_failed_corrupt) to null

        ExtensionInstallError.NetworkFailure ->
            stringResource(R.string.app_ext_install_failed_network) to null

        ExtensionInstallError.NotSigned ->
            stringResource(R.string.app_ext_install_failed_not_signed) to null

        is ExtensionInstallError.Incompatible ->
            stringResource(R.string.app_ext_install_failed_incompatible, displayName) to null

        is ExtensionInstallError.AdminInstallOnly ->
            stringResource(R.string.app_ext_install_failed_admin_only, displayName) to null

        is ExtensionInstallError.UnsupportedAddonType ->
            stringResource(R.string.app_ext_install_failed_unsupported_type, displayName) to null

        is ExtensionInstallError.Unknown ->
            stringResource(R.string.app_ext_install_failed_unknown, displayName) to null

        ExtensionInstallError.UserCancelled -> "" to null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                painter = painterResource(LoreIcons.ExclamationTriangleFilled),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(text = stringResource(R.string.app_ext_install_failed_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = message)
                if (blocklistUrl != null) {
                    Text(
                        text = stringResource(R.string.app_ext_learn_more_blocked),
                        style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onOpenBlocklistDetails(blocklistUrl) },
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(text = stringResource(R.string.app_ext_ok))
            }
        },
    )
}

@Composable
internal fun ExtensionDialogIcon(
    iconBytes: ByteArray?,
    iconUrl: String?,
    modifier: Modifier = Modifier,
) {
    val model: Any? = iconBytes ?: iconUrl
    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Icon(
            painter = painterResource(LoreIcons.PuzzleFilled),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = modifier.size(36.dp),
        )
    }
}

private fun buildAmoBlocklistUrl(extensionId: String?, version: String?): String? {
    val id = extensionId?.takeIf { it.isNotBlank() } ?: return null
    val ver = version?.takeIf { it.isNotBlank() }
    return if (ver != null) {
        "https://addons.mozilla.org/en-US/android/blocked-addon/$id/$ver/"
    } else {
        "https://addons.mozilla.org/en-US/android/blocked-addon/$id/"
    }
}
