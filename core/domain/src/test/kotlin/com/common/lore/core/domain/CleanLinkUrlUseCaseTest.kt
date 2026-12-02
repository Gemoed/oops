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

class CleanLinkUrlUseCaseTest {

    private val useCase = CleanLinkUrlUseCase()

    @Test
    fun `strips global tracking params while preserving functional params and fragment`() {
        val raw = "https://example.com/search?q=kotlin%20multiplatform&utm_source=newsletter&fbclid=abc123&page=2#results"
        assertThat(useCase(raw))
            .isEqualTo("https://example.com/search?q=kotlin%20multiplatform&page=2#results")
    }

    @Test
    fun `removes query delimiter when all params are stripped`() {
        val raw = "https://example.com/article?utm_medium=social&gclid=XYZ#top"
        assertThat(useCase(raw)).isEqualTo("https://example.com/article#top")
    }

    @Test
    fun `applies site-specific StripOnShare rules without affecting unrelated domains`() {
        val spotify = "https://open.spotify.com/track/12345?si=secret123"
        assertThat(useCase(spotify)).isEqualTo("https://open.spotify.com/track/12345")

        val unrelatedSi = "https://other.example.com/watch?si=keep_me"
        assertThat(useCase(unrelatedSi)).isEqualTo(unrelatedSi)

        val instagram = "https://www.instagram.com/p/ABC/?igshid=MzRlODBiNWFlZA=="
        assertThat(useCase(instagram)).isEqualTo("https://www.instagram.com/p/ABC/")

        val amazon = "https://www.amazon.in/dp/B001?psc=1&ref_=nav&id=keep"
        assertThat(useCase(amazon)).isEqualTo("https://www.amazon.in/dp/B001?id=keep")
    }

    @Test
    fun `handles case-insensitive params, percent-encoded brackets, and nested URLs`() {
        val facebook = "https://www.facebook.com/post?__cft__%5B0%5D=tok&__tn__=R&story_fbid=42"
        assertThat(useCase(facebook)).isEqualTo("https://www.facebook.com/post?story_fbid=42")

        val redirect = "https://l.example.com/go?url=https%3A%2F%2Fnews.test%2Fitem%3Ffbclid%3D123%26id%3D9"
        assertThat(useCase(redirect))
            .isEqualTo("https://l.example.com/go?url=https%3A%2F%2Fnews.test%2Fitem%3Fid%3D9")
    }

    @Test
    fun `returns invalid or non-http urls unchanged`() {
        assertThat(useCase("not a url")).isEqualTo("not a url")
        assertThat(useCase("mailto:user@example.com?utm_source=x")).isEqualTo("mailto:user@example.com?utm_source=x")
        assertThat(useCase("about:config")).isEqualTo("about:config")
    }
}
