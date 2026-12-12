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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews
import com.common.oops.core.model.browser.ContextElementType
import com.common.oops.core.model.browser.ContextMenuTarget

@Composable
private fun WebContextMenuPreviewHost(
    target: ContextMenuTarget,
    canOpenInExternalApp: Boolean = false,
) {
    OopsTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            WebContextMenuGroups(
                headerText = target.resolvedDisplayLink(),
                isPrivate = target.isPrivate,
                actionGroups = groupContextMenuActions(
                    resolveWebContextMenuActions(
                        target = target,
                        canOpenInExternalApp = canOpenInExternalApp,
                    ),
                ),
                onAction = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun WebContextMenuLinkNormalPreview() {
    WebContextMenuPreviewHost(
        target = ContextMenuTarget(
            requestId = "preview-link-normal",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.LINK_ONLY,
            pageUrl = "https://example.org",
            linkUrl = "https://example.org/article?utm_source=feed&id=42",
            linkText = "Read the full article",
        ),
    )
}

@ThemePreviews
@Composable
private fun WebContextMenuLinkPrivatePreview() {
    WebContextMenuPreviewHost(
        target = ContextMenuTarget(
            requestId = "preview-link-private",
            tabId = "tab-1",
            isPrivate = true,
            elementType = ContextElementType.LINK_ONLY,
            pageUrl = "https://example.org",
            linkUrl = "https://example.org/article?utm_source=feed&id=42",
            linkText = "Read in private tab",
        ),
    )
}

@ThemePreviews
@Composable
private fun WebContextMenuLinkWebpageHtmlPreview() {
    WebContextMenuPreviewHost(
        target = ContextMenuTarget(
            requestId = "preview-link-html",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.LINK_ONLY,
            pageUrl = "https://example.org",
            linkUrl = "https://example.org/docs/guide.html",
            linkText = "Documentation guide",
        ),
    )
}

@ThemePreviews
@Composable
private fun WebContextMenuLinkExternalAppPreview() {
    WebContextMenuPreviewHost(
        target = ContextMenuTarget(
            requestId = "preview-link-external",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.LINK_ONLY,
            pageUrl = "https://example.org",
            linkUrl = "https://maps.example.org/place/42",
            linkText = "Open map location",
        ),
        canOpenInExternalApp = true,
    )
}

@ThemePreviews
@Composable
private fun WebContextMenuImagePreview() {
    WebContextMenuPreviewHost(
        target = ContextMenuTarget(
            requestId = "preview-image",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.IMAGE,
            pageUrl = "https://example.org",
            srcUrl = "https://example.org/assets/mountain.jpg",
            titleOrAlt = "Alpine sunrise",
        ),
    )
}

@ThemePreviews
@Composable
private fun WebContextMenuLinkedImagePreview() {
    WebContextMenuPreviewHost(
        target = ContextMenuTarget(
            requestId = "preview-linked-image",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.LINKED_IMAGE,
            pageUrl = "https://example.org",
            linkUrl = "https://example.org/gallery/42",
            srcUrl = "https://example.org/assets/photo.jpg",
            titleOrAlt = "Landscape photo",
        ),
    )
}

@ThemePreviews
@Composable
private fun WebContextMenuVideoPreview() {
    WebContextMenuPreviewHost(
        target = ContextMenuTarget(
            requestId = "preview-video",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.VIDEO,
            pageUrl = "https://example.org",
            srcUrl = "https://example.org/media/trailer.mp4",
            titleOrAlt = "Launch trailer",
        ),
    )
}

@ThemePreviews
@Composable
private fun WebContextMenuAudioPreview() {
    WebContextMenuPreviewHost(
        target = ContextMenuTarget(
            requestId = "preview-audio",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.AUDIO,
            pageUrl = "https://example.org",
            srcUrl = "https://example.org/media/episode-12.mp3",
            titleOrAlt = "Podcast Episode 12",
        ),
    )
}

@ThemePreviews
@Composable
private fun WebContextMenuEmailPreview() {
    WebContextMenuPreviewHost(
        target = ContextMenuTarget(
            requestId = "preview-email",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.EMAIL,
            pageUrl = "https://example.org",
            linkUrl = "mailto:hello@example.org",
        ),
    )
}

@ThemePreviews
@Composable
private fun WebContextMenuIntentExternalAppPreview() {
    WebContextMenuPreviewHost(
        target = ContextMenuTarget(
            requestId = "preview-intent",
            tabId = "tab-1",
            isPrivate = false,
            elementType = ContextElementType.LINK_ONLY,
            pageUrl = "https://example.org",
            linkUrl = "intent://open/item/42#Intent;scheme=example;end",
        ),
        canOpenInExternalApp = true,
    )
}
