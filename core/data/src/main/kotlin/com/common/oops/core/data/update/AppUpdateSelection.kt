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
import com.common.oops.core.model.update.UpdateInfo

/**
 * Pure release compatibility selector implementing `update-flow-contract.md` §2.2.
 *
 * Only stable (`draft=false`, `prerelease=false`) releases tagged with the configured prefix and
 * a strict `major.minor.patch` version are considered. The newest stable release strictly newer
 * than the installed version decides the result: it is either [Result.Available] with a matching
 * ABI APK backed by a checksum source, or [Result.NoCompatibleUpdate] (never falling back to an
 * older release). Older/equal versions yield [Result.UpToDate].
 */
internal object AppUpdateSelection {
    sealed interface Result {
        data object UpToDate : Result
        data object NoCompatibleUpdate : Result
        data class Available(val info: UpdateInfo) : Result
    }

    internal data class SemVer(val major: Int, val minor: Int, val patch: Int) : Comparable<SemVer> {
        override fun compareTo(other: SemVer): Int = compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })
    }

    private data class CandidateRelease(
        val descriptor: ReleaseDescriptor,
        val version: SemVer,
        val versionName: String,
    )

    private val SUPPORTED_ABIS = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
    private val CHECKSUM_DIGEST_REGEX = Regex("^sha256:([0-9a-fA-F]{64})$")

    fun select(
        releases: List<ReleaseDescriptor>,
        config: AppUpdateRuntimeConfig,
    ): Result {
        val installedVersion = parseStrictVersion(config.installedVersionName)
            ?: return Result.NoCompatibleUpdate
        val tagRegex = Regex("^${Regex.escape(config.tagPrefix)}(\\d+)\\.(\\d+)\\.(\\d+)$")

        val stableCandidates = releases.mapNotNull { release ->
            if (release.isDraft || release.isPrerelease) return@mapNotNull null
            val match = tagRegex.matchEntire(release.tagName) ?: return@mapNotNull null
            val version = SemVer(
                major = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null,
                minor = match.groupValues[2].toIntOrNull() ?: return@mapNotNull null,
                patch = match.groupValues[3].toIntOrNull() ?: return@mapNotNull null,
            )
            CandidateRelease(
                descriptor = release,
                version = version,
                versionName = "${version.major}.${version.minor}.${version.patch}",
            )
        }

        val newest = stableCandidates.maxWithOrNull(compareBy<CandidateRelease> { it.version })
            ?: return Result.UpToDate
        if (newest.version <= installedVersion) return Result.UpToDate
        // Any stale duplicate tag of the same newest version: pick deterministically first.
        val versionName = newest.versionName
        val release = newest.descriptor

        val abiPriority = config.deviceAbis
            .filter { it in SUPPORTED_ABIS }
            .distinct()
        if (abiPriority.isEmpty()) return Result.NoCompatibleUpdate

        for (abi in abiPriority) {
            val apkAssetName = "${config.assetPrefix}-$versionName-$abi.apk"
            val apkAsset = release.assets.firstOrNull { it.name == apkAssetName }
                ?: continue
            if (apkAsset.sizeBytes <= 0L) continue
            if (!apkAsset.downloadUrl.startsWith("https://", ignoreCase = true)) continue

            val checksumAssetName = "$apkAssetName.sha256"
            val hasChecksumAsset = release.assets.any {
                it.name == checksumAssetName &&
                    it.downloadUrl.startsWith("https://", ignoreCase = true)
            }
            val digestHex = parseDigest(apkAsset.digestSha256)
            if (!hasChecksumAsset && digestHex == null) continue

            return Result.Available(
                UpdateInfo(
                    versionName = versionName,
                    tagName = release.tagName,
                    abi = abi,
                    apkAssetName = apkAssetName,
                    apkUrl = apkAsset.downloadUrl,
                    apkSizeBytes = apkAsset.sizeBytes,
                    sha256Hex = digestHex,
                    releaseUrl = release.htmlUrl,
                    publishedAtEpochMs = release.publishedAtEpochMs,
                ),
            )
        }
        return Result.NoCompatibleUpdate
    }

    fun parseStrictVersion(value: String): SemVer? {
        val match = STRICT_VERSION_REGEX.matchEntire(value.trim()) ?: return null
        return SemVer(
            major = match.groupValues[1].toIntOrNull() ?: return null,
            minor = match.groupValues[2].toIntOrNull() ?: return null,
            patch = match.groupValues[3].toIntOrNull() ?: return null,
        )
    }

    fun parseDigest(digest: String?): String? {
        if (digest.isNullOrBlank()) return null
        val match = CHECKSUM_DIGEST_REGEX.matchEntire(digest.trim()) ?: return null
        return match.groupValues[1].lowercase()
    }

    private val STRICT_VERSION_REGEX = Regex("^(\\d+)\\.(\\d+)\\.(\\d+)$")
}
