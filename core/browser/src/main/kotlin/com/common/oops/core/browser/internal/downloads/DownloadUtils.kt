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
package com.common.oops.core.browser.internal.downloads

import android.webkit.MimeTypeMap
import java.io.ByteArrayOutputStream
import java.io.UnsupportedEncodingException
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Download filename guessing and MIME-type sanitization adapted from Mozilla's `DownloadUtils`.
 */
internal object DownloadUtils {

    private const val CONTENT_DISPOSITION_TYPE = "(inline|attachment)\\s*;"
    private const val CONTENT_DISPOSITION_FILE_NAME_ASTERISK =
        "\\s*filename\\*\\s*=\\s*(utf-8|iso-8859-1)'[^']*'([^;\\s]*)"

    private val contentDispositionPattern = Pattern.compile(
        CONTENT_DISPOSITION_TYPE +
            "\\s*filename\\s*=\\s*(\"((?:\\\\.|[^\"\\\\])*)\"|[^;]*)\\s*" +
            "(?:;$CONTENT_DISPOSITION_FILE_NAME_ASTERISK)?",
        Pattern.CASE_INSENSITIVE,
    )

    private val fileNameAsteriskContentDispositionPattern = Pattern.compile(
        CONTENT_DISPOSITION_TYPE + CONTENT_DISPOSITION_FILE_NAME_ASTERISK,
        Pattern.CASE_INSENSITIVE,
    )

    private const val ENCODED_FILE_NAME_GROUP = 5
    private const val ENCODING_GROUP = 4
    private const val QUOTED_FILE_NAME_GROUP = 3
    private const val UNQUOTED_FILE_NAME = 2
    private const val ALTERNATIVE_FILE_NAME_GROUP = 3
    private const val ALTERNATIVE_ENCODING_GROUP = 2

    private val encodedSymbolPattern = Pattern.compile(
        "%[0-9a-f]{2}|[0-9a-z!#$&+-.^_`|~]",
        Pattern.CASE_INSENSITIVE,
    )

    private val validMimePattern = Regex("^[a-z0-9!#$&^_+.-]+/[a-z0-9!#$&^_+.-]+$")
    private val bidiOrControlCharsRegex = Regex("[\\u0000-\\u001F\\u007F\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]")
    private const val MAX_FILE_NAME_LENGTH = 255

    private val fallbackMimeExtensions = mapOf(
        "application/pdf" to "pdf",
        "application/x-pdf" to "pdf",
        "application/zip" to "zip",
        "application/json" to "json",
        "text/plain" to "txt",
        "text/html" to "html",
        "image/png" to "png",
        "image/jpeg" to "jpg",
        "image/webp" to "webp",
        "video/mp4" to "mp4",
        "audio/mpeg" to "mp3",
    )

    const val DEFAULT_FILE_NAME = "downloadfile"

    fun sanitizeMimeType(mimeType: String?): String? {
        val candidate = mimeType
            ?.substringBefore(";")
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        return candidate.takeIf { validMimePattern.matches(it) }
    }

    /**
     * Sanitizes an untrusted download filename by stripping BiDi override/isolate controls,
     * control/null characters, directory traversal segments, and path separators, while capping
     * length at 255 characters.
     */
    fun sanitizeFileName(
        fileName: String?,
        fallbackMimeType: String? = null,
    ): String {
        val fallbackExt = createExtension(fallbackMimeType)
        val cleaned = fileName
            .orEmpty()
            .replace(bidiOrControlCharsRegex, "")
            .replace('/', '_')
            .replace('\\', '_')
            .replace("..", "_")
            .trim()
            .trimStart('.')
            .takeIf { it.isNotBlank() && it != "." && it != ".." }
            ?: return "$DEFAULT_FILE_NAME$fallbackExt"

        if (cleaned.length <= MAX_FILE_NAME_LENGTH) return cleaned
        val dotIndex = cleaned.lastIndexOf('.')
        if (dotIndex > 0 && dotIndex < cleaned.length - 1) {
            val ext = cleaned.substring(dotIndex)
            if (ext.length < MAX_FILE_NAME_LENGTH - 1) {
                val baseMax = MAX_FILE_NAME_LENGTH - ext.length
                return cleaned.substring(0, baseMax) + ext
            }
        }
        return cleaned.take(MAX_FILE_NAME_LENGTH)
    }

    fun extractFileNameFromUrl(
        contentDisposition: String?,
        url: String?,
        mimeType: String? = null,
    ): String {
        val extracted = extractFileNameFromUrlOrNull(contentDisposition, url)
        return sanitizeFileName(extracted, mimeType)
    }

    fun fileNameFromContentDisposition(contentDisposition: String?): String? {
        if (contentDisposition == null) return null
        return parseContentDisposition(contentDisposition)?.substringAfterLast('/')
    }

    fun extractFileNameFromUrlOrNull(contentDisposition: String?, url: String?): String? {
        var filename: String? = fileNameFromContentDisposition(contentDisposition)

        if (filename.isNullOrEmpty()) {
            val decodedUrl: String? = url?.decodePercentSafely()?.substringBefore('?')?.substringBefore('#')
            if (decodedUrl?.endsWith('/') == false && !decodedUrl.startsWith("data:") && !decodedUrl.startsWith("blob:")) {
                filename = decodedUrl.substringAfterLast('/')
            }
        }

        if (filename.isNullOrEmpty() || filename.startsWith(".")) {
            return null
        }

        return filename
    }

    fun createExtension(mimeType: String?): String {
        val sanitized = sanitizeMimeType(mimeType)
        val extension = sanitized?.let { getExtensionFromMimeType(it)?.let { ext -> ".$ext" } }
        if (extension != null) return extension

        return when {
            sanitized?.startsWith("text/html", ignoreCase = true) == true -> ".html"
            sanitized?.startsWith("text/", ignoreCase = true) == true -> ".txt"
            else -> ".bin"
        }
    }

    private fun getExtensionFromMimeType(mimeType: String): String? {
        val platformExt = runCatching {
            MimeTypeMap.getSingleton()?.getExtensionFromMimeType(mimeType)
        }.getOrNull()
        return platformExt ?: fallbackMimeExtensions[mimeType.lowercase()]
    }

    private fun parseContentDisposition(contentDisposition: String): String? = try {
        val fileName = parseContentDispositionWithFileName(contentDisposition)
            ?: parseContentDispositionWithFileNameAsterisk(contentDisposition)
        fileName?.decodePercentSafely()
    } catch (_: IllegalStateException) {
        null
    } catch (_: UnsupportedEncodingException) {
        null
    }

    private fun getUnencodedFileName(contentDisposition: String): String? {
        val marker = "utf-8''"
        val indexOfMarker = contentDisposition.indexOf(marker, ignoreCase = true)
        if (indexOfMarker != -1) {
            val startIndex = indexOfMarker + marker.length
            val rest = contentDisposition.substring(startIndex)
            val nextSemicolon = rest.indexOf(';')
            return if (nextSemicolon != -1) rest.take(nextSemicolon) else rest
        }
        return null
    }

    private fun parseContentDispositionWithFileName(contentDisposition: String): String? {
        val matcher = contentDispositionPattern.matcher(contentDisposition)
        if (!matcher.find()) return null

        val unencodedOverride = getUnencodedFileName(contentDisposition)
        val encodedFileName = matcher.group(ENCODED_FILE_NAME_GROUP)
        if (unencodedOverride != null && unencodedOverride != encodedFileName) {
            return unencodedOverride
        }

        val encoding = matcher.group(ENCODING_GROUP)
        if (encodedFileName != null && encoding != null) {
            return try {
                decodeHeaderField(encodedFileName, encoding)
            } catch (_: UnsupportedEncodingException) {
                null
            }
        }

        return extractQuotedOrUnquoted(matcher)
    }

    private fun extractQuotedOrUnquoted(matcher: Matcher): String? {
        val quotedFileName = matcher.group(QUOTED_FILE_NAME_GROUP)
        if (quotedFileName != null) {
            return quotedFileName.replace("\\\\(.)".toRegex(), "$1")
        }
        return matcher.group(UNQUOTED_FILE_NAME)
    }

    private fun parseContentDispositionWithFileNameAsterisk(contentDisposition: String): String? {
        val alternative = fileNameAsteriskContentDispositionPattern.matcher(contentDisposition)
        return if (alternative.find()) {
            val encoding = alternative.group(ALTERNATIVE_ENCODING_GROUP) ?: return null
            val fileName = alternative.group(ALTERNATIVE_FILE_NAME_GROUP) ?: return null
            decodeHeaderField(fileName, encoding)
        } else {
            null
        }
    }

    @Throws(UnsupportedEncodingException::class)
    private fun decodeHeaderField(field: String, encoding: String): String {
        val matcher = encodedSymbolPattern.matcher(field)
        val stream = ByteArrayOutputStream()
        while (matcher.find()) {
            val symbol = matcher.group()
            if (symbol.startsWith("%")) {
                stream.write(symbol.substring(1).toInt(radix = 16))
            } else {
                stream.write(symbol[0].code)
            }
        }
        return stream.toString(encoding)
    }

    private fun String.decodePercentSafely(): String {
        if ('%' !in this) return this
        val out = ByteArrayOutputStream(length)
        var i = 0
        while (i < length) {
            val c = this[i]
            if (c == '%' && i + 2 < length) {
                val hex = substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) {
                    out.write(hex)
                    i += 3
                    continue
                }
            }
            out.write(c.toString().toByteArray(Charsets.UTF_8))
            i++
        }
        return out.toString(Charsets.UTF_8.name())
    }
}
