/*
 * Copyright 2026 Lore Project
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
package com.common.lore.core.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DohUrlValidatorTest {

    @Test
    fun `accepts valid https doh urls and rfc 8484 templates`() {
        assertThat(DohUrlValidator.isValidHttpsDohUrl("https://dns.quad9.net/dns-query")).isTrue()
        assertThat(DohUrlValidator.isValidHttpsDohUrl("  HTTPS://dns.example.com/dns-query{?dns}  ")).isTrue()
        assertThat(DohUrlValidator.normalizeHttpsDohUrl("  HTTPS://dns.example.com/dns-query "))
            .isEqualTo("https://dns.example.com/dns-query")
    }

    @Test
    fun `rejects non-https, blank, userinfo, embedded whitespace, and malformed uris`() {
        assertThat(DohUrlValidator.isValidHttpsDohUrl("")).isFalse()
        assertThat(DohUrlValidator.isValidHttpsDohUrl("   ")).isFalse()
        assertThat(DohUrlValidator.isValidHttpsDohUrl("http://dns.example.com/dns-query")).isFalse()
        assertThat(DohUrlValidator.isValidHttpsDohUrl("https://dns.example.com/dns query")).isFalse()
        assertThat(DohUrlValidator.isValidHttpsDohUrl("https://user:pass@dns.example.com/dns-query")).isFalse()
        assertThat(DohUrlValidator.isValidHttpsDohUrl("https:///dns-query")).isFalse()
    }
}
