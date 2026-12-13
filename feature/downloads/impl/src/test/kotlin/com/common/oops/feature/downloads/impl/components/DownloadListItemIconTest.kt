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
package com.common.oops.feature.downloads.impl.components

import com.common.oops.core.designsystem.icon.OopsIcons
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadListItemIconTest {

    @Test
    fun `downloadFileTypeIcon matches Firefox icon mapping by mimeType and fileName`() {
        assertEquals(OopsIcons.Image, downloadFileTypeIcon("image/png", "MyAwesomeFile"))
        assertEquals(OopsIcons.MusicNote, downloadFileTypeIcon("audio/mp3", "MyAwesomeFile"))
        assertEquals(OopsIcons.Movie, downloadFileTypeIcon("video/mp4", "MyAwesomeFile"))
        assertEquals(OopsIcons.Description, downloadFileTypeIcon("text/csv", "MyAwesomeFile"))
        assertEquals(OopsIcons.FolderZip, downloadFileTypeIcon("application/gzip", "MyAwesomeFile"))
        assertEquals(OopsIcons.FolderZip, downloadFileTypeIcon("application/x-rar-compressed", "archive.rar"))
        assertEquals(OopsIcons.FolderZip, downloadFileTypeIcon("application/x-7z-compressed", "archive.7z"))
        assertEquals(OopsIcons.FolderZip, downloadFileTypeIcon("application/x-tar", "archive.tar"))
        assertEquals(OopsIcons.FolderZip, downloadFileTypeIcon("application/x-freearc", "archive.arc"))
        assertEquals(OopsIcons.Description, downloadFileTypeIcon("application/pdf", "guide.pdf"))
        assertEquals(OopsIcons.Android, downloadFileTypeIcon("application/vnd.android.package-archive", "app.apk"))
        assertEquals(OopsIcons.Draft, downloadFileTypeIcon("application/octet-stream", "binary.bin"))
        assertEquals(OopsIcons.Android, downloadFileTypeIcon(null, "Oops.apk"))
        assertEquals(OopsIcons.FolderZip, downloadFileTypeIcon(null, "Oops.zip"))
        assertEquals(OopsIcons.Description, downloadFileTypeIcon(null, "Oops.pdf"))
        assertEquals(OopsIcons.Draft, downloadFileTypeIcon(null, null))
    }
}
