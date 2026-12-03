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
package com.common.lore.feature.settings.impl.about

import com.common.lore.core.testing.util.TestDispatcherRule
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpenSourceLicensesRepositoryTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    @Test
    fun `getLicenses parses JSON once, caches items and details, and handles zero resId`() = runTest {
        var readCount = 0
        var parseCount = 0
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val expectedItem = LicenseLibraryItem(
            uniqueId = "androidx.core:core-ktx",
            name = "Core KTX",
            subtitle = "The Apache Software License, Version 2.0, 1.19.1",
        )
        val expectedDetail = OpenSourceLicenseDetail(
            uniqueId = "androidx.core:core-ktx",
            name = "Core KTX",
            licenseText = "Apache License 2.0 full text",
        )
        val repository = OpenSourceLicensesRepository(
            readRawJson = {
                readCount++
                """{"libraries":[]}"""
            },
            parseBundle = {
                parseCount++
                CachedLicensesBundle(
                    items = listOf(expectedItem),
                    detailsById = mapOf(expectedDetail.uniqueId to expectedDetail),
                )
            },
            ioDispatcher = dispatcher,
            defaultDispatcher = dispatcher,
        )

        val empty = repository.getLicenses(0)
        assertTrue(empty.items.isEmpty())
        assertEquals(0, readCount)
        assertEquals(0, parseCount)

        val first = repository.getLicenses(42)
        val second = repository.getLicenses(42)
        assertEquals(1, readCount)
        assertEquals(1, parseCount)
        assertEquals(listOf(expectedItem), first.items)
        assertEquals(first, second)

        val detail = repository.getLicenseDetail(42, "androidx.core:core-ktx")
        assertNotNull(detail)
        assertEquals(expectedDetail, detail)
        assertEquals(1, parseCount)

        assertNull(repository.getLicenseDetail(42, "non.existent:lib"))
        assertNull(repository.getLicenseDetail(0, "androidx.core:core-ktx"))
    }
}
