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
package com.common.oops.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import coil.size.Size
import com.common.oops.core.ui.search.CircularizeSquareFaviconTransformation
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CircularizeSquareFaviconTransformationTest {

    @Test
    fun `opaque square bitmap is detected and transformed into a square ARGB_8888 circle bitmap`() = runTest {
        val square = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.MAGENTA)
        }

        assertTrue(CircularizeSquareFaviconTransformation.isOpaqueSquareFavicon(square))

        val result = CircularizeSquareFaviconTransformation.transform(square, Size.ORIGINAL)

        assertNotSame(square, result)
        assertEquals(64, result.width)
        assertEquals(64, result.height)
        assertEquals(Bitmap.Config.ARGB_8888, result.config)
    }

    @Test
    fun `transparent logo bitmap is returned untouched`() = runTest {
        val transparentLogo = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.TRANSPARENT)
            for (y in 16..48) {
                for (x in 16..48) {
                    setPixel(x, y, Color.BLUE)
                }
            }
        }

        assertFalse(CircularizeSquareFaviconTransformation.isOpaqueSquareFavicon(transparentLogo))

        val result = CircularizeSquareFaviconTransformation.transform(transparentLogo, Size.ORIGINAL)

        assertSame(transparentLogo, result)
        assertEquals(0, Color.alpha(result.getPixel(0, 0)))
        assertEquals(Color.BLUE, result.getPixel(32, 32))
    }

    @Test
    fun `wide non-square opaque bitmap is returned untouched`() = runTest {
        val wideLogo = Bitmap.createBitmap(80, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLACK)
        }

        assertFalse(CircularizeSquareFaviconTransformation.isOpaqueSquareFavicon(wideLogo))
        assertSame(wideLogo, CircularizeSquareFaviconTransformation.transform(wideLogo, Size.ORIGINAL))
    }
}
