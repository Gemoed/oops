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
package com.common.oops.core.data.update

import com.common.oops.core.model.runtime.AppUpdateRuntimeConfig
import com.common.oops.core.model.update.ReleaseAsset
import com.common.oops.core.model.update.ReleaseDescriptor
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AppUpdateSelectionTest {

    private val digest = "a".repeat(64)

    private fun config(
        installedVersion: String = "1.0.0",
        abis: List<String> = listOf("arm64-v8a"),
        tagPrefix: String = "android-v",
        assetPrefix: String = "Oops",
    ) = AppUpdateRuntimeConfig(
        offered = true,
        repository = "Gemoed/oops",
        tagPrefix = tagPrefix,
        assetPrefix = assetPrefix,
        installedVersionName = installedVersion,
        packageName = "com.common.oops",
        deviceAbis = abis,
        userAgent = "Oops-Android/$installedVersion",
    )

    private fun apk(
        version: String = "1.2.0",
        abi: String = "arm64-v8a",
        size: Long = 1000L,
        url: String = "https://github.com/Gemoed/oops/releases/download/android-v$version/Oops-$version-$abi.apk",
        digestSha256: String? = null,
        segment: String = "Oops",
    ) = ReleaseAsset(
        name = "$segment-$version-$abi.apk",
        downloadUrl = url,
        sizeBytes = size,
        digestSha256 = digestSha256,
    )

    private fun checksumAsset(
        version: String = "1.2.0",
        abi: String = "arm64-v8a",
        segment: String = "Oops",
    ) = ReleaseAsset(
        name = "$segment-$version-$abi.apk.sha256",
        downloadUrl = "https://github.com/Gemoed/oops/releases/download/android-v$version/$segment-$version-$abi.apk.sha256",
        sizeBytes = 64,
    )

    private fun release(
        version: String = "1.2.0",
        tag: String = "android-v$version",
        draft: Boolean = false,
        prerelease: Boolean = false,
        assets: List<ReleaseAsset>,
    ) = ReleaseDescriptor(
        tagName = tag,
        versionName = version,
        isDraft = draft,
        isPrerelease = prerelease,
        assets = assets,
        publishedAtEpochMs = 123L,
        htmlUrl = "https://github.com/Gemoed/oops/releases/tag/$tag",
    )

    @Test
    fun `newer stable release with matching ABI apk and checksum asset is offered`() {
        val result = AppUpdateSelection.select(
            releases = listOf(release(assets = listOf(apk(), checksumAsset()))),
            config = config(),
        )
        val available = assertIs<AppUpdateSelection.Result.Available>(result)
        val info = available.info
        assertEquals("1.2.0", info.versionName)
        assertEquals("android-v1.2.0", info.tagName)
        assertEquals("arm64-v8a", info.abi)
        assertEquals("Oops-1.2.0-arm64-v8a.apk", info.apkAssetName)
        assertEquals(1000L, info.apkSizeBytes)
        assertEquals(null, info.sha256Hex)
        assertEquals("https://github.com/Gemoed/oops/releases/tag/android-v1.2.0", info.releaseUrl)
        assertEquals(123L, info.publishedAtEpochMs)
    }

    @Test
    fun `github digest alone acts as checksum source and is normalized`() {
        val result = AppUpdateSelection.select(
            releases = listOf(
                release(
                    assets = listOf(apk(digestSha256 = "sha256:${"A".repeat(64)}")),
                ),
            ),
            config = config(),
        )
        val info = assertIs<AppUpdateSelection.Result.Available>(result).info
        assertEquals(digest, info.sha256Hex)
    }

    @Test
    fun `draft and prerelease releases are ignored`() {
        val draft = release(draft = true, assets = listOf(apk(), checksumAsset()))
        val pre = release(version = "1.1.0", prerelease = true, assets = listOf(apk(version = "1.1.0"), checksumAsset(version = "1.1.0")))
        assertEquals(
            AppUpdateSelection.Result.UpToDate,
            AppUpdateSelection.select(listOf(draft, pre), config()),
        )
    }

    @Test
    fun `wrong tag prefix and malformed version tags are ignored`() {
        val releases = listOf(
            release(version = "1.2.0", tag = "ios-v1.2.0", assets = listOf(apk(), checksumAsset())),
            release(version = "1.2.0", tag = "v1.2.0", assets = listOf(apk(), checksumAsset())),
            release(version = "1.2.0", tag = "android-v1.2.0-beta.1", assets = listOf(apk(), checksumAsset())),
            release(version = "1.2.0", tag = "android-v1.2", assets = listOf(apk(), checksumAsset())),
        )
        assertEquals(
            AppUpdateSelection.Result.UpToDate,
            AppUpdateSelection.select(releases, config()),
        )
        // Custom configured prefix/tag is honored.
        val custom = AppUpdateSelection.select(
            releases = listOf(
                release(version = "1.2.0", tag = "android-v1.2.0", assets = listOf(apk(), checksumAsset())),
            ),
            config(tagPrefix = "desktop-v"),
        )
        assertEquals(AppUpdateSelection.Result.UpToDate, custom)
    }

    @Test
    fun `same or older versions are up to date and downgrades are never offered`() {
        val same = release(version = "1.0.0", assets = listOf(apk(version = "1.0.0"), checksumAsset(version = "1.0.0")))
        val older = release(version = "0.9.0", assets = listOf(apk(version = "0.9.0"), checksumAsset(version = "0.9.0")))
        assertEquals(
            AppUpdateSelection.Result.UpToDate,
            AppUpdateSelection.select(listOf(same, older), config(installedVersion = "1.0.0")),
        )
        val result = AppUpdateSelection.select(listOf(older), config(installedVersion = "1.2.0"))
        assertEquals(AppUpdateSelection.Result.UpToDate, result)
    }

    @Test
    fun `unparsable installed version fails closed`() {
        val releases = listOf(release(assets = listOf(apk(), checksumAsset())))
        assertEquals(
            AppUpdateSelection.Result.NoCompatibleUpdate,
            AppUpdateSelection.select(releases, config(installedVersion = "dev-debug")),
        )
        assertEquals(
            AppUpdateSelection.Result.NoCompatibleUpdate,
            AppUpdateSelection.select(releases, config(installedVersion = "1.0")),
        )
    }

    @Test
    fun `newer release missing ABI asset or checksum is not offered and never falls back to older valid release`() {
        val olderValid = release(
            version = "1.1.0",
            assets = listOf(apk(version = "1.1.0"), checksumAsset(version = "1.1.0")),
        )
        val newerMissingAbi = release(
            version = "1.2.0",
            assets = listOf(apk(version = "1.2.0", abi = "x86_64"), checksumAsset(version = "1.2.0", abi = "x86_64")),
        )
        val newerMissingChecksum = release(
            version = "1.2.0",
            assets = listOf(apk(version = "1.2.0")),
        )
        assertEquals(
            AppUpdateSelection.Result.NoCompatibleUpdate,
            AppUpdateSelection.select(listOf(olderValid, newerMissingAbi), config(abis = listOf("arm64-v8a"))),
        )
        assertEquals(
            AppUpdateSelection.Result.NoCompatibleUpdate,
            AppUpdateSelection.select(listOf(olderValid, newerMissingChecksum), config()),
        )
        // Missing only checksum asset name suffix `.apk.sha256` is not accepted.
        val wrongChecksumName = release(
            version = "1.2.0",
            assets = listOf(apk(), ReleaseAsset("Oops-1.2.0-arm64-v8a.sha256", "https://example.invalid/x", 64)),
        )
        assertEquals(
            AppUpdateSelection.Result.NoCompatibleUpdate,
            AppUpdateSelection.select(listOf(wrongChecksumName), config()),
        )
    }

    @Test
    fun `non-https apk or zero size apk is not offered`() {
        val insecure = release(
            version = "1.2.0",
            assets = listOf(
                apk(url = "http://github.com/Gemoed/oops/releases/download/android-v1.2.0/Oops-1.2.0-arm64-v8a.apk"),
                checksumAsset(),
            ),
        )
        val zeroSize = release(assets = listOf(apk(size = 0L), checksumAsset()))
        assertEquals(AppUpdateSelection.Result.NoCompatibleUpdate, AppUpdateSelection.select(listOf(insecure), config()))
        assertEquals(AppUpdateSelection.Result.NoCompatibleUpdate, AppUpdateSelection.select(listOf(zeroSize), config()))
    }

    @Test
    fun `malformed github digest without checksum asset is treated as missing checksum`() {
        val malformed = release(
            assets = listOf(apk(digestSha256 = "sha256:not-a-valid-digest")),
        )
        assertEquals(
            AppUpdateSelection.Result.NoCompatibleUpdate,
            AppUpdateSelection.select(listOf(malformed), config()),
        )
    }

    @Test
    fun `abi priority follows device order filtered to supported abis`() {
        val release = release(
            assets = listOf(
                apk(abi = "arm64-v8a"),
                checksumAsset(abi = "arm64-v8a"),
                apk(abi = "armeabi-v7a"),
                checksumAsset(abi = "armeabi-v7a"),
                apk(abi = "x86_64"),
                checksumAsset(abi = "x86_64"),
            ),
        )
        val first = AppUpdateSelection.select(
            releases = listOf(release),
            config = config(abis = listOf("x86_64", "arm64-v8a")),
        )
        assertEquals("x86_64", assertIs<AppUpdateSelection.Result.Available>(first).info.abi)

        val second = AppUpdateSelection.select(
            releases = listOf(release),
            config = config(abis = listOf("mips", "armeabi-v7a", "arm64-v8a")),
        )
        assertEquals("armeabi-v7a", assertIs<AppUpdateSelection.Result.Available>(second).info.abi)

        val third = AppUpdateSelection.select(
            releases = listOf(release),
            config = config(abis = listOf("unsupported-abi")),
        )
        assertEquals(AppUpdateSelection.Result.NoCompatibleUpdate, third)
    }

    @Test
    fun `selects newest compatible stable release among multiple newer releases`() {
        val newerCompatible = release(
            version = "1.1.0",
            assets = listOf(apk(version = "1.1.0"), checksumAsset(version = "1.1.0")),
        )
        val newestCompatible = release(
            version = "2.0.0",
            assets = listOf(apk(version = "2.0.0"), checksumAsset(version = "2.0.0")),
        )
        val result = AppUpdateSelection.select(
            releases = listOf(newerCompatible, newestCompatible),
            config = config(installedVersion = "1.0.0"),
        )
        assertEquals("2.0.0", assertIs<AppUpdateSelection.Result.Available>(result).info.versionName)
    }

    @Test
    fun `asset prefix must match configured prefix`() {
        val wrongPrefix = release(
            assets = listOf(
                apk(segment = "Other"),
                checksumAsset(segment = "Other"),
            ),
        )
        assertEquals(
            AppUpdateSelection.Result.NoCompatibleUpdate,
            AppUpdateSelection.select(listOf(wrongPrefix), config(assetPrefix = "Oops")),
        )
        val customPrefix = release(
            assets = listOf(
                apk(segment = "OopsTest"),
                checksumAsset(segment = "OopsTest"),
            ),
        )
        val result = AppUpdateSelection.select(
            listOf(customPrefix),
            config(assetPrefix = "OopsTest"),
        )
        assertTrue(result is AppUpdateSelection.Result.Available)
    }
}
