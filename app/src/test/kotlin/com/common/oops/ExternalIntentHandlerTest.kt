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
package com.common.oops

import android.app.Application
import android.content.Intent
import android.net.Uri
import com.common.oops.util.ExternalIntentHandler
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ExternalIntentHandlerTest {

    @Test
    fun `extractSanitizedWebUrl accepts http and https with host and normalizes scheme`() {
        val httpsIntent = Intent(Intent.ACTION_VIEW, Uri.parse("HTTPS://Example.COM/path?q=1"))
        assertEquals(
            "https://Example.COM/path?q=1",
            ExternalIntentHandler.extractSanitizedWebUrl(httpsIntent),
        )

        val httpIntent = Intent(Intent.ACTION_VIEW, Uri.parse("http://localhost:8080/test"))
        assertEquals(
            "http://localhost:8080/test",
            ExternalIntentHandler.extractSanitizedWebUrl(httpIntent),
        )
    }

    @Test
    fun `extractSanitizedWebUrl rejects non-view, empty, malformed, and unsafe schemes`() {
        assertNull(ExternalIntentHandler.extractSanitizedWebUrl(null))
        assertNull(ExternalIntentHandler.extractSanitizedWebUrl(Intent(Intent.ACTION_MAIN)))
        assertNull(ExternalIntentHandler.extractSanitizedWebUrl(Intent(Intent.ACTION_VIEW)))
        assertNull(
            ExternalIntentHandler.extractSanitizedWebUrl(
                Intent(Intent.ACTION_VIEW, Uri.parse("javascript:alert(1)")),
            ),
        )
        assertNull(
            ExternalIntentHandler.extractSanitizedWebUrl(
                Intent(Intent.ACTION_VIEW, Uri.parse("file:///etc/passwd")),
            ),
        )
        assertNull(
            ExternalIntentHandler.extractSanitizedWebUrl(
                Intent(Intent.ACTION_VIEW, Uri.parse("https:///no-host")),
            ),
        )
    }
}
