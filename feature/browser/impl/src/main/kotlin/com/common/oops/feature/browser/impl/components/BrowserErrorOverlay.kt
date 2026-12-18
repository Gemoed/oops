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

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.BrowserError
import com.common.oops.core.model.browser.BrowserErrorType
import com.common.oops.feature.browser.impl.BrowserPreviewData
import com.common.oops.feature.browser.impl.R

internal data class BrowserErrorCopy(
    @StringRes val titleRes: Int,
    @StringRes val detailRes: Int,
)

/**
 * Exhaustive friendly localized copy mapping for all [BrowserErrorType] values per
 * `data-model.md` §4. Raw internal `ERROR_*` tokens are never surfaced.
 */
internal fun browserErrorCopy(type: BrowserErrorType): BrowserErrorCopy = when (type) {
    BrowserErrorType.OFFLINE -> BrowserErrorCopy(
        titleRes = R.string.feature_browser_impl_error_offline_title,
        detailRes = R.string.feature_browser_impl_error_offline_detail,
    )

    BrowserErrorType.UNKNOWN_HOST -> BrowserErrorCopy(
        titleRes = R.string.feature_browser_impl_error_unknown_host_title,
        detailRes = R.string.feature_browser_impl_error_unknown_host_detail,
    )

    BrowserErrorType.TIMEOUT -> BrowserErrorCopy(
        titleRes = R.string.feature_browser_impl_error_timeout_title,
        detailRes = R.string.feature_browser_impl_error_timeout_detail,
    )

    BrowserErrorType.CONNECTION_REFUSED -> BrowserErrorCopy(
        titleRes = R.string.feature_browser_impl_error_connection_refused_title,
        detailRes = R.string.feature_browser_impl_error_connection_refused_detail,
    )

    BrowserErrorType.SECURITY -> BrowserErrorCopy(
        titleRes = R.string.feature_browser_impl_error_security_title,
        detailRes = R.string.feature_browser_impl_error_security_detail,
    )

    BrowserErrorType.HTTPS_ONLY -> BrowserErrorCopy(
        titleRes = R.string.feature_browser_impl_https_only_error_title,
        detailRes = R.string.feature_browser_impl_https_only_error_detail,
    )

    BrowserErrorType.MALFORMED_URI -> BrowserErrorCopy(
        titleRes = R.string.feature_browser_impl_error_malformed_uri_title,
        detailRes = R.string.feature_browser_impl_error_malformed_uri_detail,
    )

    BrowserErrorType.UNSUPPORTED_PROTOCOL -> BrowserErrorCopy(
        titleRes = R.string.feature_browser_impl_error_unsupported_protocol_title,
        detailRes = R.string.feature_browser_impl_error_unsupported_protocol_detail,
    )

    BrowserErrorType.UNKNOWN -> BrowserErrorCopy(
        titleRes = R.string.feature_browser_impl_error_title,
        detailRes = R.string.feature_browser_impl_error_unknown_detail,
    )
}

/**
 * Recoverable error surface displayed over the viewport when a top-level load fails.
 */
@Composable
internal fun BrowserErrorOverlay(
    error: BrowserError,
    onRetry: () -> Unit,
    onContinueToHttpSite: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isHttpsOnly = error.type == BrowserErrorType.HTTPS_ONLY
    val copy = browserErrorCopy(error.type)
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(copy.titleRes),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            if (error.failingUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = error.failingUrl,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(copy.detailRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onRetry) {
                Text(text = stringResource(R.string.feature_browser_impl_retry))
            }
            if (isHttpsOnly) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onContinueToHttpSite) {
                    Text(text = stringResource(R.string.feature_browser_impl_continue_to_http))
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun BrowserErrorOverlayPreview() {
    OopsTheme {
        BrowserErrorOverlay(
            error = BrowserPreviewData.sampleError,
            onRetry = {},
        )
    }
}

@ThemePreviews
@Composable
private fun BrowserErrorOverlayHttpsOnlyPreview() {
    OopsTheme {
        BrowserErrorOverlay(
            error = BrowserError(
                failingUrl = "http://example.org",
                type = BrowserErrorType.HTTPS_ONLY,
            ),
            onRetry = {},
            onContinueToHttpSite = {},
        )
    }
}
