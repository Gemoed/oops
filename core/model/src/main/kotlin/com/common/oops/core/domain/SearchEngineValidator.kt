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
package com.common.oops.core.domain

import java.net.URI

/**
 * Validation outcome for a user-supplied custom search engine URL template.
 */
sealed interface CustomSearchValidationResult {
    data class Valid(val normalizedTemplate: String) : CustomSearchValidationResult
    data object BlankOrMalformed : CustomSearchValidationResult
    data object InvalidScheme : CustomSearchValidationResult
    data object MissingPlaceholder : CustomSearchValidationResult
}

/**
 * Validates custom `%s` search URL templates.
 *
 * Shared from `:core:model` so datastore/data/domain/feature layers apply identical validation.
 */
object SearchEngineValidator {
    const val QUERY_PLACEHOLDER = "%s"

    fun validateCustomTemplate(rawTemplate: String): CustomSearchValidationResult {
        val trimmed = rawTemplate.trim()
        if (trimmed.isEmpty()) {
            return CustomSearchValidationResult.BlankOrMalformed
        }
        val schemeSplit = trimmed.indexOf("://")
        if (schemeSplit <= 0) {
            return CustomSearchValidationResult.InvalidScheme
        }
        val scheme = trimmed.substring(0, schemeSplit).lowercase()
        if (scheme != "http" && scheme != "https") {
            return CustomSearchValidationResult.InvalidScheme
        }
        if (!trimmed.contains(QUERY_PLACEHOLDER)) {
            return CustomSearchValidationResult.MissingPlaceholder
        }
        val probe = trimmed.replace(QUERY_PLACEHOLDER, "test")
        val uri = runCatching { URI(probe) }.getOrNull()
            ?: return CustomSearchValidationResult.BlankOrMalformed
        if (uri.host.isNullOrBlank()) {
            return CustomSearchValidationResult.BlankOrMalformed
        }
        val normalized = scheme + trimmed.substring(schemeSplit)
        return CustomSearchValidationResult.Valid(normalized)
    }
}
