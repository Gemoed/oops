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
package com.common.oops.di

import android.content.Context
import android.os.Build
import com.common.oops.BuildConfig
import com.common.oops.core.model.runtime.AppUpdateRuntimeConfig
import com.common.oops.core.model.runtime.TelemetryEnvironment
import com.common.oops.core.model.runtime.TelemetryRuntimeConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Maps generated [BuildConfig] configuration into pure runtime config objects owned by the app
 * shell. Debug, benchmark, and non-official builds never transmit telemetry or offer updates.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object OfficialRuntimeModule {

    @Provides
    @Singleton
    fun providesTelemetryRuntimeConfig(
        @ApplicationContext context: Context,
    ): TelemetryRuntimeConfig {
        val isOfficialBuild = isOfficialBuild(context)
        val endpointUrl = BuildConfig.TELEMETRY_INGEST_URL.trim()
        val apiKey = BuildConfig.TELEMETRY_INGEST_KEY.trim()
        val enabled = BuildConfig.TELEMETRY_ENABLED &&
            isOfficialBuild &&
            endpointUrl.isNotBlank() &&
            apiKey.isNotBlank()
        return TelemetryRuntimeConfig(
            enabled = enabled,
            endpointUrl = endpointUrl,
            apiKey = apiKey,
            environment = TelemetryEnvironment.fromWireValue(BuildConfig.TELEMETRY_ENVIRONMENT),
            appVersion = BuildConfig.VERSION_NAME,
            appBuild = BuildConfig.VERSION_CODE.toLong(),
            osVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        )
    }

    @Provides
    @Singleton
    fun providesAppUpdateRuntimeConfig(
        @ApplicationContext context: Context,
    ): AppUpdateRuntimeConfig {
        val isOfficialBuild = isOfficialBuild(context)
        val versionName = BuildConfig.VERSION_NAME.trim()
        val offered = BuildConfig.SELF_UPDATE_ENABLED &&
            isOfficialBuild &&
            versionName.isNotBlank()
        return AppUpdateRuntimeConfig(
            offered = offered,
            repository = BuildConfig.APP_UPDATE_REPOSITORY,
            tagPrefix = BuildConfig.APP_UPDATE_TAG_PREFIX,
            assetPrefix = BuildConfig.APP_UPDATE_ASSET_PREFIX,
            installedVersionName = versionName,
            packageName = context.packageName,
            deviceAbis = Build.SUPPORTED_ABIS.toList(),
            userAgent = "Oops-Android/$versionName",
        )
    }

    private fun isOfficialBuild(context: Context): Boolean {
        val buildType = BuildConfig.BUILD_TYPE_NAME
        return !BuildConfig.DEBUG &&
            buildType != "debug" &&
            buildType != "benchmark" &&
            context.packageName == AppUpdateRuntimeConfig.OFFICIAL_PACKAGE_NAME
    }
}
