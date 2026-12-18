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

import com.common.oops.core.domain.CustomSearchValidationResult

/**
 * User-defined search engine persisted alongside the selected engine ID.
 *
 * [id] is a stable opaque identifier ("legacy-custom" for migrated single-engine data).
 */
data class CustomSearchEngine(
    val id: String,
    val name: String,
    val urlTemplate: String,
)

/**
 * Result of adding or updating a custom search engine through a repository.
 */
sealed interface CustomSearchEngineOperationResult {
    data class Success(val engine: CustomSearchEngine) : CustomSearchEngineOperationResult

    data class ValidationError(
        val nameBlank: Boolean,
        val urlError: CustomSearchValidationResult?,
    ) : CustomSearchEngineOperationResult

    data object NotFound : CustomSearchEngineOperationResult
}
