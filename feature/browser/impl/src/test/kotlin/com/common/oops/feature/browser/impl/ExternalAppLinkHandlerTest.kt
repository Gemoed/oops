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
package com.common.oops.feature.browser.impl

import android.content.Intent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ExternalAppLinkHandlerTest {

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `buildSanitizedIntent enforces ACTION_VIEW BROWSABLE and strips extras, component, and grants`() {
        val raw = "intent://maps.example.com/place#Intent;" +
            "scheme=https;" +
            "action=android.intent.action.SENDTO;" +
            "component=com.evil/.SecretActivity;" +
            "S.extra_secret=leaked;" +
            "end"

        val intent = ExternalAppLinkHandler.buildSanitizedIntent(context, raw)
        assertNotNull(intent)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertTrue(intent.hasCategory(Intent.CATEGORY_BROWSABLE))
        assertNull(intent.component)
        assertNull(intent.selector)
        assertNull(intent.clipData)
        assertTrue(intent.extras == null || intent.extras!!.isEmpty)
        assertEquals(0, intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    @Test
    fun `buildSanitizedIntent rejects dangerous schemes and self-package targets`() {
        assertNull(ExternalAppLinkHandler.buildSanitizedIntent(context, "file:///etc/hosts"))
        assertNull(ExternalAppLinkHandler.buildSanitizedIntent(context, "content://com.common.oops/private"))
        assertNull(ExternalAppLinkHandler.buildSanitizedIntent(context, "javascript:alert(1)"))

        val selfIntent = "intent://example.com#Intent;scheme=https;package=${context.packageName};end"
        assertNull(ExternalAppLinkHandler.buildSanitizedIntent(context, selfIntent))
        assertFalse(ExternalAppLinkHandler.launchExternalApp(context, selfIntent))
    }

    @Test
    fun `resolveTargetAppLabel returns null for regular https links without non-browser apps`() = runTest {
        assertNull(ExternalAppLinkHandler.resolveTargetAppLabel(context, "https://github.com/gorhill/uBlock"))
    }
}
