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
package com.common.oops.core.browser.internal.delegates

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class ContextElementMapperTest {

    @Test
    fun `extractManifestIconUrl skips maskable-only icon when standard icon exists`() {
        val manifest = JSONObject().put(
            "icons",
            JSONArray()
                .put(JSONObject().put("src", "/maskable-192.png").put("purpose", "maskable"))
                .put(JSONObject().put("src", "/standard-192.png").put("purpose", "any")),
        )

        val resolved = ContextElementMapper.extractManifestIconUrl(
            manifest = manifest,
            baseUrl = "https://www.theverge.com/tech/article",
        )

        assertEquals("https://www.theverge.com/standard-192.png", resolved)
    }

    @Test
    fun `extractManifestIconUrl falls back to maskable icon when no standard icon is listed`() {
        val manifest = JSONObject().put(
            "icons",
            JSONArray()
                .put(JSONObject().put("src", "/maskable-only.png").put("purpose", "maskable")),
        )

        val resolved = ContextElementMapper.extractManifestIconUrl(
            manifest = manifest,
            baseUrl = "https://example.org/app",
        )

        assertEquals("https://example.org/maskable-only.png", resolved)
    }
}
