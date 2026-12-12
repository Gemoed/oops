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

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.common.oops.core.designsystem.icon.OopsIcons
import com.common.oops.core.model.browser.ContextElementType
import com.common.oops.core.model.browser.ContextMenuTarget
import com.common.oops.feature.browser.impl.R

private const val MAX_IMAGE_LINK_LENGTH = 2500

internal enum class ContextMenuSection {
    TAB,
    LINK,
    MEDIA,
    EMAIL,
    EXTERNAL,
}

internal sealed interface WebContextMenuAction {
    val id: String

    @get:DrawableRes
    val icon: Int

    @get:StringRes
    val labelRes: Int
    val section: ContextMenuSection

    data class OpenInNewTab(val url: String) : WebContextMenuAction {
        override val id: String = "open_in_new_tab"
        override val icon: Int = OopsIcons.Plus
        override val labelRes: Int = R.string.feature_browser_impl_context_open_new_tab
        override val section: ContextMenuSection = ContextMenuSection.TAB
    }

    data class OpenInPrivateTab(val url: String) : WebContextMenuAction {
        override val id: String = "open_in_private_tab"
        override val icon: Int = OopsIcons.Anonymous
        override val labelRes: Int = R.string.feature_browser_impl_context_open_private_tab
        override val section: ContextMenuSection = ContextMenuSection.TAB
    }

    data class CopyLink(val url: String) : WebContextMenuAction {
        override val id: String = "copy_link"
        override val icon: Int = OopsIcons.LinkFilled
        override val labelRes: Int = R.string.feature_browser_impl_context_copy_link
        override val section: ContextMenuSection = ContextMenuSection.LINK
    }

    data class ShareLink(val url: String) : WebContextMenuAction {
        override val id: String = "share_link"
        override val icon: Int = OopsIcons.ShareAndroid
        override val labelRes: Int = R.string.feature_browser_impl_context_share_link
        override val section: ContextMenuSection = ContextMenuSection.LINK
    }

    data class ShareImage(val imageUrl: String) : WebContextMenuAction {
        override val id: String = "share_image"
        override val icon: Int = OopsIcons.ShareAndroid
        override val labelRes: Int = R.string.feature_browser_impl_context_share_image
        override val section: ContextMenuSection = ContextMenuSection.MEDIA
    }

    data class OpenImageInNewTab(val imageUrl: String) : WebContextMenuAction {
        override val id: String = "open_image_in_new_tab"
        override val icon: Int = OopsIcons.AddImage
        override val labelRes: Int = R.string.feature_browser_impl_context_open_image
        override val section: ContextMenuSection = ContextMenuSection.MEDIA
    }

    data class CopyImage(val imageUrl: String) : WebContextMenuAction {
        override val id: String = "copy_image"
        override val icon: Int = OopsIcons.SquareBehindSquare
        override val labelRes: Int = R.string.feature_browser_impl_context_copy_image
        override val section: ContextMenuSection = ContextMenuSection.MEDIA
    }

    data class SaveImage(val imageUrl: String) : WebContextMenuAction {
        override val id: String = "save_image"
        override val icon: Int = OopsIcons.Download
        override val labelRes: Int = R.string.feature_browser_impl_context_save_image
        override val section: ContextMenuSection = ContextMenuSection.MEDIA
    }

    data class SaveFileToDevice(val mediaUrl: String) : WebContextMenuAction {
        override val id: String = "save_file_to_device"
        override val icon: Int = OopsIcons.Download
        override val labelRes: Int = R.string.feature_browser_impl_context_save_file_to_device
        override val section: ContextMenuSection = ContextMenuSection.MEDIA
    }

    data class AddToContact(val email: String) : WebContextMenuAction {
        override val id: String = "add_to_contact"
        override val icon: Int = OopsIcons.UserAdd
        override val labelRes: Int = R.string.feature_browser_impl_context_add_to_contact
        override val section: ContextMenuSection = ContextMenuSection.EMAIL
    }

    data class ShareEmailAddress(val email: String) : WebContextMenuAction {
        override val id: String = "share_email"
        override val icon: Int = OopsIcons.ShareAndroid
        override val labelRes: Int = R.string.feature_browser_impl_context_share_email_address
        override val section: ContextMenuSection = ContextMenuSection.EMAIL
    }

    data class CopyEmailAddress(val email: String) : WebContextMenuAction {
        override val id: String = "copy_email_address"
        override val icon: Int = OopsIcons.Email
        override val labelRes: Int = R.string.feature_browser_impl_context_copy_email_address
        override val section: ContextMenuSection = ContextMenuSection.EMAIL
    }

    data class OpenInExternalApp(val url: String) : WebContextMenuAction {
        override val id: String = "open_in_external_app"
        override val icon: Int = OopsIcons.SquareArrowTopRight2
        override val labelRes: Int = R.string.feature_browser_impl_context_open_external_app
        override val section: ContextMenuSection = ContextMenuSection.EXTERNAL
    }
}

/**
 * Resolves the ordered list of context menu actions for [target], matching Firefox for Android's
 * `ContextMenuCandidate.defaultCandidates` + `createOpenInExternalAppCandidate` rules and order,
 * plus Oops's Firefox-parity Copy Clean Link action for HTTP links.
 */
internal fun resolveWebContextMenuActions(
    target: ContextMenuTarget,
    canOpenInExternalApp: Boolean = false,
): List<WebContextMenuAction> {
    val linkUrl = target.linkUrl?.takeIf { it.isNotBlank() }
    val srcUrl = target.srcUrl?.takeIf { it.isNotBlank() }

    val isImage = (target.elementType == ContextElementType.IMAGE || target.elementType == ContextElementType.LINKED_IMAGE) &&
        srcUrl != null
    val isVideoAudio = (target.elementType == ContextElementType.VIDEO || target.elementType == ContextElementType.AUDIO) &&
        srcUrl != null
    val isUri = (target.elementType == ContextElementType.LINK_ONLY && linkUrl != null) ||
        (target.elementType == ContextElementType.LINKED_IMAGE && linkUrl != null)
    val isHttpLink = isUri && linkUrl!!.startsWith("http", ignoreCase = true)
    val isIntent = target.elementType == ContextElementType.LINK_ONLY &&
        linkUrl != null &&
        linkUrl.startsWith("intent:", ignoreCase = true)
    val isMailto = target.elementType == ContextElementType.EMAIL &&
        linkUrl != null &&
        linkUrl.startsWith("mailto:", ignoreCase = true)

    val resolvedLink = target.resolvedDisplayLink()

    return buildList {
        if (isHttpLink && !target.isPrivate) {
            add(WebContextMenuAction.OpenInNewTab(linkUrl!!))
        }
        if (isHttpLink) {
            add(WebContextMenuAction.OpenInPrivateTab(linkUrl!!))
        }
        if (isUri && !isImage) {
            add(WebContextMenuAction.CopyLink(resolvedLink))
        }
        if ((isUri && !isImage) || isVideoAudio) {
            add(WebContextMenuAction.ShareLink(resolvedLink))
        }
        if (isImage) {
            val imageUrl = srcUrl!!
            add(WebContextMenuAction.OpenImageInNewTab(imageUrl))
            add(WebContextMenuAction.CopyImage(imageUrl))
            add(WebContextMenuAction.SaveImage(imageUrl))
            add(WebContextMenuAction.ShareImage(imageUrl))
        }
        if (isVideoAudio) {
            add(WebContextMenuAction.SaveFileToDevice(srcUrl!!))
        }
        if (isMailto) {
            val email = linkUrl!!.stripMailToProtocol()
            add(WebContextMenuAction.AddToContact(email))
            add(WebContextMenuAction.ShareEmailAddress(email))
            add(WebContextMenuAction.CopyEmailAddress(email))
        }
        val externalUrl = if (isVideoAudio) srcUrl!! else linkUrl ?: srcUrl.orEmpty()
        if ((isHttpLink || isIntent || isVideoAudio) && canOpenInExternalApp && externalUrl.isNotBlank()) {
            add(WebContextMenuAction.OpenInExternalApp(externalUrl))
        }
    }
}

/**
 * Mirrors Firefox's `HitResult.getLink()` / header display text.
 */
internal fun ContextMenuTarget.resolvedDisplayLink(): String = when (elementType) {
    ContextElementType.LINK_ONLY,
    ContextElementType.LINKED_IMAGE,
    -> linkUrl.orEmpty()

    ContextElementType.IMAGE ->
        titleOrAlt?.takeIf { it.isNotBlank() } ?: srcUrl.orEmpty().take(MAX_IMAGE_LINK_LENGTH)

    ContextElementType.VIDEO,
    ContextElementType.AUDIO,
    -> titleOrAlt?.takeIf { it.isNotBlank() } ?: srcUrl.orEmpty()

    ContextElementType.EMAIL -> linkUrl.orEmpty()
}

internal fun String.stripMailToProtocol(): String = if (startsWith("mailto:", ignoreCase = true)) {
    substring("mailto:".length).substringBefore('?')
} else {
    this
}
