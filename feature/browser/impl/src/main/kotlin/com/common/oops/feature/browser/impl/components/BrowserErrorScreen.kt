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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
 * Dedicated full-screen browsing error state featuring a drawn sad face, friendly title and
 * subtitle.
 */
@Composable
internal fun BrowserErrorScreen(
    error: BrowserError,
    modifier: Modifier = Modifier,
) {
    val copy = browserErrorCopy(error.type)
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 48.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BrowserErrorSadFace(
                modifier = Modifier.size(160.dp),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(48.dp))
            Text(
                text = stringResource(copy.titleRes),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(copy.detailRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BrowserErrorSadFace(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onBackground,
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val eyeWidth = width * 0.13f
        val eyeHeight = height * 0.36f
        val eyeTop = height * 0.08f
        val eyeOffset = width * 0.19f
        val eyeCenterX = width / 2f
        val eyeCornerRadius = CornerRadius(eyeWidth / 2f, eyeWidth / 2f)

        drawRoundRect(
            color = color,
            topLeft = Offset(eyeCenterX - eyeOffset - eyeWidth / 2f, eyeTop),
            size = Size(eyeWidth, eyeHeight),
            cornerRadius = eyeCornerRadius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(eyeCenterX + eyeOffset - eyeWidth / 2f, eyeTop),
            size = Size(eyeWidth, eyeHeight),
            cornerRadius = eyeCornerRadius,
        )

        val mouthPath = Path().apply {
            moveTo(width * 0.17f, height * 0.86f)
            cubicTo(
                width * 0.30f,
                height * 0.64f,
                width * 0.70f,
                height * 0.64f,
                width * 0.83f,
                height * 0.86f,
            )
        }
        drawPath(
            path = mouthPath,
            color = color,
            style = Stroke(
                width = eyeWidth * 0.95f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@ThemePreviews
@Composable
private fun BrowserErrorScreenPreview() {
    OopsTheme {
        BrowserErrorScreen(
            error = BrowserPreviewData.sampleError,
        )
    }
}

@ThemePreviews
@Composable
private fun BrowserErrorScreenUnknownHostPreview() {
    OopsTheme {
        BrowserErrorScreen(
            error = BrowserError(
                failingUrl = "https://nonexistent.invalid/",
                type = BrowserErrorType.UNKNOWN_HOST,
            ),
        )
    }
}

@ThemePreviews
@Composable
private fun BrowserErrorScreenHttpsOnlyPreview() {
    OopsTheme {
        BrowserErrorScreen(
            error = BrowserError(
                failingUrl = "http://example.org",
                type = BrowserErrorType.HTTPS_ONLY,
            ),
        )
    }
}
