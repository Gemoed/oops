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
package com.common.oops.feature.browser.impl.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.common.oops.core.model.browser.BrowserExternalUriEvent
import com.common.oops.core.model.data.OpenLinksInAppsMode
import com.common.oops.feature.browser.impl.ExternalAppLinkHandler
import com.common.oops.feature.browser.impl.R
import kotlinx.coroutines.flow.Flow

@Composable
internal fun BrowserExternalUriEffect(
    externalUriEvents: Flow<BrowserExternalUriEvent>,
    openLinksInAppsMode: () -> OpenLinksInAppsMode,
    onShowSnackbar: suspend (message: String, actionLabel: String?) -> Boolean,
) {
    val context = LocalContext.current
    val noExternalAppMessage = stringResource(R.string.feature_browser_impl_no_external_app)
    val openLinksDisabledMessage = stringResource(R.string.feature_browser_impl_open_links_disabled)
    val openActionLabel = stringResource(R.string.feature_browser_impl_open_action)
    val genericOpenInAppMessage = stringResource(R.string.feature_browser_impl_open_in_app_message_generic)

    LaunchedEffect(externalUriEvents) {
        externalUriEvents.collect { event ->
            val configuredMode = openLinksInAppsMode()
            val effectiveMode = if (
                configuredMode == OpenLinksInAppsMode.ALWAYS &&
                (event.isPrivate || !event.hasUserGesture)
            ) {
                OpenLinksInAppsMode.ASK_BEFORE_OPENING
            } else {
                configuredMode
            }
            when (effectiveMode) {
                OpenLinksInAppsMode.NEVER -> onShowSnackbar(openLinksDisabledMessage, null)

                OpenLinksInAppsMode.ALWAYS -> {
                    if (!ExternalAppLinkHandler.launchExternalApp(context, event.uri)) {
                        onShowSnackbar(noExternalAppMessage, null)
                    }
                }

                OpenLinksInAppsMode.ASK_BEFORE_OPENING -> {
                    val appLabel = ExternalAppLinkHandler.resolveTargetAppLabel(context, event.uri)
                    val message = if (appLabel != null) {
                        context.getString(R.string.feature_browser_impl_open_in_app_message, appLabel)
                    } else {
                        genericOpenInAppMessage
                    }
                    if (onShowSnackbar(message, openActionLabel)) {
                        if (!ExternalAppLinkHandler.launchExternalApp(context, event.uri)) {
                            onShowSnackbar(noExternalAppMessage, null)
                        }
                    }
                }
            }
        }
    }
}
