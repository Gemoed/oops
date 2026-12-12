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
package com.common.oops.core.model.data

data class ExtensionAction(
    val extensionId: String,
    val isPageAction: Boolean,
    val title: String? = null,
    val enabled: Boolean? = null,
    val iconBytes: ByteArray? = null,
    val badgeText: String? = null,
    val badgeTextColor: Int? = null,
    val badgeBackgroundColor: Int? = null,
) {
    /**
     * Merges tab-specific overrides on top of this global default action.
     */
    fun copyWithOverride(override: ExtensionAction): ExtensionAction = ExtensionAction(
        extensionId = extensionId,
        isPageAction = isPageAction,
        title = override.title ?: title,
        enabled = override.enabled ?: enabled,
        iconBytes = override.iconBytes ?: iconBytes,
        badgeText = override.badgeText ?: badgeText,
        badgeTextColor = override.badgeTextColor ?: badgeTextColor,
        badgeBackgroundColor = override.badgeBackgroundColor ?: badgeBackgroundColor,
    )

    /**
     * Enforces active-tab visibility rules:
     * - Extension must be enabled and non-built-in.
     * - Private tabs exclude extensions not allowed in private browsing.
     * - Browser actions are shown whenever the extension is enabled; page actions only when resolved [enabled] == true.
     */
    fun isVisibleForTab(
        extension: InstalledExtensionState,
        isPrivateTab: Boolean,
    ): Boolean {
        if (extension.isBuiltIn || !extension.enabled) return false
        if (isPrivateTab && !extension.allowedInPrivateBrowsing) return false
        return if (isPageAction) enabled == true else true
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ExtensionAction) return false
        return extensionId == other.extensionId &&
            isPageAction == other.isPageAction &&
            title == other.title &&
            enabled == other.enabled &&
            iconBytes.contentEqualsNullable(other.iconBytes) &&
            badgeText == other.badgeText &&
            badgeTextColor == other.badgeTextColor &&
            badgeBackgroundColor == other.badgeBackgroundColor
    }

    override fun hashCode(): Int {
        var result = extensionId.hashCode()
        result = 31 * result + isPageAction.hashCode()
        result = 31 * result + (title?.hashCode() ?: 0)
        result = 31 * result + (enabled?.hashCode() ?: 0)
        result = 31 * result + (iconBytes?.contentHashCode() ?: 0)
        result = 31 * result + (badgeText?.hashCode() ?: 0)
        result = 31 * result + (badgeTextColor ?: 0)
        result = 31 * result + (badgeBackgroundColor ?: 0)
        return result
    }
}
