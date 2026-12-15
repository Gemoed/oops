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

import com.common.oops.core.model.browser.SiteSecurityInfo

/**
 * Typed content mode rendered inside [com.common.oops.feature.browser.impl.components.PageOptionsBottomSheet].
 */
internal enum class PageOptionsSheetContentMode {
    Options,
    SearchEdit,
    SiteSettings,
}

/**
 * Combined reactive UI state for the in-place Site Settings view.
 */
internal data class SiteSettingsUiState(
    val pageTitle: String,
    val pageUrl: String,
    val faviconUrl: String?,
    val securityInfo: SiteSecurityInfo,
    val isBlockAdsEnabled: Boolean,
    val isGlobalAdBlockEnabled: Boolean,
    val isForceDarkThemeEnabled: Boolean,
)
