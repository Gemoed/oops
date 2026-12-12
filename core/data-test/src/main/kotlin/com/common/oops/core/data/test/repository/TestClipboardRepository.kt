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
package com.common.oops.core.data.test.repository

import com.common.oops.core.data.repository.ClipboardRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TestClipboardRepository @Inject constructor() : ClipboardRepository {
    var currentCopiedUrl: String? = null
    var lastCopiedText: String? = null

    override suspend fun getCopiedUrl(): String? = currentCopiedUrl

    override suspend fun copyText(label: String, text: String) {
        lastCopiedText = text
        currentCopiedUrl = text
    }
}
