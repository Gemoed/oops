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
package com.common.oops.feature.settings.impl.about

import com.common.oops.feature.settings.api.AppLinksConfig
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppLinksConfigValidationTest {

    private val validUrl = "https://oops.test/terms"
    private val validEmail = "feedback@oops.test"

    @Test
    fun `requireValid trims and accepts valid official values`() {
        val config = AppLinksConfig.requireValid(
            termsPrivacyUrl = "  $validUrl  ",
            contactTeamEmail = "  $validEmail  ",
        )

        assertEquals(validUrl, config.termsPrivacyUrl)
        assertEquals(validEmail, config.contactTeamEmail)
        assertTrue(AppLinksConfig.isValidTermsPrivacyUrl(validUrl))
        assertTrue(AppLinksConfig.isValidContactTeamEmail(validEmail))
    }

    @Test
    fun `terms URL rejects blank malformed non-https and placeholder hosts`() {
        val blankError = AppLinksConfig.termsPrivacyUrlError("   ")
        assertEquals(AppLinksConfig.ERROR_TERMS_PRIVACY_URL_REQUIRED, blankError)

        val invalidValues = listOf(
            "not a url",
            "/terms",
            "http://oops.example/terms",
            "https://",
            "https:///terms",
            "https://oops.test/terms with spaces",
        )
        invalidValues.forEach { value ->
            assertEquals(
                AppLinksConfig.ERROR_TERMS_PRIVACY_URL_INVALID,
                AppLinksConfig.termsPrivacyUrlError(value),
                "Expected invalid URL for '$value'",
            )
            assertFalse(AppLinksConfig.isValidTermsPrivacyUrl(value))
            assertFailsWith<IllegalArgumentException> {
                AppLinksConfig(termsPrivacyUrl = value, contactTeamEmail = validEmail)
            }
        }
    }

    @Test
    fun `terms URL rejects placeholder localhost and loopback hosts`() {
        val placeholderValues = listOf(
            "https://example.com",
            "https://www.example.com/terms",
            "https://sub.example.org/privacy",
            "https://example.net/terms",
            "https://localhost/terms",
            "https://app.localhost:8443/terms",
            "https://127.0.0.1/terms",
            "https://0.0.0.0/terms",
            "https://[::1]/terms",
        )
        placeholderValues.forEach { value ->
            assertEquals(
                AppLinksConfig.ERROR_TERMS_PRIVACY_URL_PLACEHOLDER,
                AppLinksConfig.termsPrivacyUrlError(value),
                "Expected placeholder rejection for '$value'",
            )
            assertFalse(AppLinksConfig.isValidTermsPrivacyUrl(value))
            assertFailsWith<IllegalArgumentException> {
                AppLinksConfig(termsPrivacyUrl = value, contactTeamEmail = validEmail)
            }
        }
    }

    @Test
    fun `contact email accepts valid values and rejects blank malformed and placeholders`() {
        assertNull(AppLinksConfig.contactTeamEmailError("team+feedback@oops.test"))

        assertEquals(
            AppLinksConfig.ERROR_CONTACT_TEAM_EMAIL_REQUIRED,
            AppLinksConfig.contactTeamEmailError("   "),
        )

        val invalidEmails = listOf(
            "not-an-email",
            "@oops.test",
            "team@",
            "team@oops",
            "team@@oops.test",
            "team..name@oops.test",
            ".team@oops.test",
            "team@oops..test",
            "team name@oops.test",
            "team@oops.test ",
        )
        invalidEmails.forEach { value ->
            assertEquals(
                AppLinksConfig.ERROR_CONTACT_TEAM_EMAIL_INVALID,
                AppLinksConfig.contactTeamEmailError(value),
                "Expected invalid email for '$value'",
            )
            assertFalse(AppLinksConfig.isValidContactTeamEmail(value))
            assertFailsWith<IllegalArgumentException> {
                AppLinksConfig(termsPrivacyUrl = validUrl, contactTeamEmail = value)
            }
        }

        val placeholderEmails = listOf(
            "contact@example.com",
            "team@sub.example.org",
            "feedback@example.net",
            "team@localhost",
            "team@127.0.0.1",
        )
        placeholderEmails.forEach { value ->
            assertEquals(
                AppLinksConfig.ERROR_CONTACT_TEAM_EMAIL_PLACEHOLDER,
                AppLinksConfig.contactTeamEmailError(value),
                "Expected placeholder rejection for '$value'",
            )
            assertFalse(AppLinksConfig.isValidContactTeamEmail(value))
            assertFailsWith<IllegalArgumentException> {
                AppLinksConfig(termsPrivacyUrl = validUrl, contactTeamEmail = value)
            }
        }
    }
}
