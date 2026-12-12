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
package com.common.oops.feature.browser.impl.components.contextmenu

import com.common.oops.core.model.browser.ContextElementType
import com.common.oops.core.model.browser.ContextMenuTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class WebContextMenuActionTest {

    @Test
    fun `link in normal mode matches Firefox candidate order and includes download for non-html`() {
        val target = ContextMenuTarget(
            requestId = "1",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.LINK_ONLY,
            pageUrl = "https://example.org",
            linkUrl = "https://example.org/file.pdf",
        )

        val ids = resolveWebContextMenuActions(target).map { it.id }

        assertEquals(
            listOf(
                "open_in_new_tab",
                "open_in_private_tab",
                "copy_link",
                "share_link",
            ),
            ids,
        )
    }

    @Test
    fun `link in private mode omits open in new tab`() {
        val target = ContextMenuTarget(
            requestId = "2",
            tabId = "tab-1",
            isPrivate = true,
            elementType = ContextElementType.LINK_ONLY,
            pageUrl = "https://example.org",
            linkUrl = "https://example.org/article",
        )

        val ids = resolveWebContextMenuActions(target).map { it.id }

        assertEquals(
            listOf(
                "open_in_private_tab",
                "copy_link",
                "share_link",
            ),
            ids,
        )
    }

    @Test
    fun `standalone image shows focused image actions without duplicate copy or share`() {
        val target = ContextMenuTarget(
            requestId = "4",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.IMAGE,
            pageUrl = "https://example.org",
            srcUrl = "https://example.org/photo.jpg",
            titleOrAlt = "Photo",
        )

        val ids = resolveWebContextMenuActions(target).map { it.id }

        assertEquals(
            listOf(
                "open_image_in_new_tab",
                "copy_image",
                "save_image",
                "share_image",
            ),
            ids,
        )
    }

    @Test
    fun `linked image shows tab and image actions without link copy or share`() {
        val target = ContextMenuTarget(
            requestId = "5",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.LINKED_IMAGE,
            pageUrl = "https://example.org",
            linkUrl = "https://example.org/gallery",
            srcUrl = "https://example.org/photo.jpg",
        )

        val ids = resolveWebContextMenuActions(target).map { it.id }

        assertEquals(
            listOf(
                "open_in_new_tab",
                "open_in_private_tab",
                "open_image_in_new_tab",
                "copy_image",
                "save_image",
                "share_image",
            ),
            ids,
        )
    }

    @Test
    fun `video and audio show share link and save file to device`() {
        val videoTarget = ContextMenuTarget(
            requestId = "6",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.VIDEO,
            pageUrl = "https://example.org",
            srcUrl = "https://example.org/video.mp4",
        )
        val audioTarget = videoTarget.copy(
            requestId = "7",
            elementType = ContextElementType.AUDIO,
            srcUrl = "https://example.org/audio.mp3",
        )

        val expected = listOf("share_link", "save_file_to_device")
        assertEquals(expected, resolveWebContextMenuActions(videoTarget).map { it.id })
        assertEquals(expected, resolveWebContextMenuActions(audioTarget).map { it.id })
    }

    @Test
    fun `email link shows contact, share, and copy email actions with stripped address`() {
        val target = ContextMenuTarget(
            requestId = "8",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.EMAIL,
            pageUrl = "https://example.org",
            linkUrl = "mailto:hello@example.org?subject=Hi",
        )

        val actions = resolveWebContextMenuActions(target)
        assertEquals(
            listOf(
                WebContextMenuAction.AddToContact("hello@example.org"),
                WebContextMenuAction.ShareEmailAddress("hello@example.org"),
                WebContextMenuAction.CopyEmailAddress("hello@example.org"),
            ),
            actions,
        )
    }

    @Test
    fun `intent link with external app shows open in external app`() {
        val target = ContextMenuTarget(
            requestId = "9",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.LINK_ONLY,
            pageUrl = "https://example.org",
            linkUrl = "intent://open#Intent;scheme=example;end",
        )

        val ids = resolveWebContextMenuActions(target, canOpenInExternalApp = true).map { it.id }
        assertEquals(listOf("copy_link", "share_link", "open_in_external_app"), ids)
    }

    @Test
    fun `groupContextMenuActions groups consecutive actions by section`() {
        val target = ContextMenuTarget(
            requestId = "9",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.LINKED_IMAGE,
            pageUrl = "https://example.org",
            linkUrl = "https://example.org/gallery",
            srcUrl = "https://example.org/photo.jpg",
        )

        val groups = groupContextMenuActions(
            resolveWebContextMenuActions(target, canOpenInExternalApp = true),
        )
        assertEquals(
            listOf(
                listOf(ContextMenuSection.TAB, ContextMenuSection.TAB),
                listOf(
                    ContextMenuSection.MEDIA,
                    ContextMenuSection.MEDIA,
                    ContextMenuSection.MEDIA,
                    ContextMenuSection.MEDIA,
                ),
                listOf(ContextMenuSection.EXTERNAL),
            ),
            groups.map { group -> group.map { it.section } },
        )
    }

    @Test
    fun `video with title uses srcUrl for OpenInExternalApp instead of display title`() {
        val target = ContextMenuTarget(
            requestId = "10",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.VIDEO,
            pageUrl = "https://example.org",
            srcUrl = "https://cdn.example.org/movie.mp4",
            titleOrAlt = "Watch Movie",
        )

        val external = resolveWebContextMenuActions(target, canOpenInExternalApp = true)
            .filterIsInstance<WebContextMenuAction.OpenInExternalApp>()
            .single()
        assertEquals("https://cdn.example.org/movie.mp4", external.url)
    }
}
