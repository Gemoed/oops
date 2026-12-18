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
package com.common.oops.feature.settings.api

import java.net.URI
import java.util.Locale

/**
 * Validated legal and contact destinations supplied by the app shell from build-time config.
 *
 * Canonical fields:
 * - [termsPrivacyUrl]: absolute `https` official URL; rejects blank, malformed, placeholder
 *   (`example.com`/`example.org`/`example.net`), `localhost`, and loopback hosts.
 * - [contactTeamEmail]: syntactically valid non-placeholder contact email; rejects blank,
 *   malformed, and example domains.
 */
data class AppLinksConfig(
    val termsPrivacyUrl: String,
    val contactTeamEmail: String,
) {
    init {
        val urlError = termsPrivacyUrlError(termsPrivacyUrl)
        require(urlError == null) { urlError.orEmpty() }
        val emailError = contactTeamEmailError(contactTeamEmail)
        require(emailError == null) { emailError.orEmpty() }
    }

    companion object {
        const val ERROR_TERMS_PRIVACY_URL_REQUIRED = "Terms & privacy URL must not be blank."
        const val ERROR_TERMS_PRIVACY_URL_INVALID =
            "Terms & privacy URL must be an absolute https URL with a host."
        const val ERROR_TERMS_PRIVACY_URL_PLACEHOLDER =
            "Terms & privacy URL must not use a placeholder or loopback host."
        const val ERROR_CONTACT_TEAM_EMAIL_REQUIRED = "Contact team email must not be blank."
        const val ERROR_CONTACT_TEAM_EMAIL_INVALID =
            "Contact team email must be a syntactically valid email address."
        const val ERROR_CONTACT_TEAM_EMAIL_PLACEHOLDER =
            "Contact team email must not use a placeholder domain."

        private val EMAIL_REGEX = Regex(
            "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@" +
                "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?" +
                "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$",
        )

        /**
         * Returns a validated config with surrounding whitespace trimmed from both values.
         * Throws [IllegalArgumentException] when either value is missing, malformed, or a
         * placeholder.
         */
        fun requireValid(
            termsPrivacyUrl: String,
            contactTeamEmail: String,
        ): AppLinksConfig = AppLinksConfig(
            termsPrivacyUrl = termsPrivacyUrl.trim(),
            contactTeamEmail = contactTeamEmail.trim(),
        )

        fun isValidTermsPrivacyUrl(value: String): Boolean = termsPrivacyUrlError(value) == null

        fun isValidContactTeamEmail(value: String): Boolean = contactTeamEmailError(value) == null

        fun termsPrivacyUrlError(value: String): String? {
            if (value.isBlank()) return ERROR_TERMS_PRIVACY_URL_REQUIRED
            val uri = runCatching { URI(value) }.getOrNull()
                ?: return ERROR_TERMS_PRIVACY_URL_INVALID
            if (!uri.isAbsolute || !uri.scheme.equals("https", ignoreCase = true)) {
                return ERROR_TERMS_PRIVACY_URL_INVALID
            }
            val host = uri.host
                ?.trim()
                ?.trimStart('[')
                ?.trimEnd(']')
                ?.trimEnd('.')
                ?.lowercase(Locale.ROOT)
            if (host.isNullOrBlank()) return ERROR_TERMS_PRIVACY_URL_INVALID
            if (isPlaceholderOrLoopbackHost(host)) return ERROR_TERMS_PRIVACY_URL_PLACEHOLDER
            return null
        }

        fun contactTeamEmailError(value: String): String? {
            if (value.isBlank()) return ERROR_CONTACT_TEAM_EMAIL_REQUIRED
            val domain = value.substringAfter('@', missingDelimiterValue = "")
                .trimEnd('.')
                .lowercase(Locale.ROOT)
            if (domain.isNotEmpty() && isPlaceholderOrLoopbackHost(domain)) {
                return ERROR_CONTACT_TEAM_EMAIL_PLACEHOLDER
            }
            if (!EMAIL_REGEX.matches(value)) return ERROR_CONTACT_TEAM_EMAIL_INVALID
            val localPart = value.substringBefore('@')
            if (localPart.startsWith(".") || localPart.endsWith(".") || localPart.contains("..")) {
                return ERROR_CONTACT_TEAM_EMAIL_INVALID
            }
            return null
        }

        private fun isPlaceholderOrLoopbackHost(host: String): Boolean {
            if (host == "localhost" || host.endsWith(".localhost")) return true
            if (host == "example.com" || host.endsWith(".example.com")) return true
            if (host == "example.org" || host.endsWith(".example.org")) return true
            if (host == "example.net" || host.endsWith(".example.net")) return true
            if (host == "0.0.0.0" || host.startsWith("127.")) return true
            if (host == "::1" || host == "0:0:0:0:0:0:0:1") return true
            return false
        }
    }
}
