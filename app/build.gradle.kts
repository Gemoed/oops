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

import com.common.oops.OopsBuildType
import java.net.URI
import java.util.Base64
import java.util.Locale
import java.util.Properties
import org.gradle.api.GradleException

plugins {
    alias(libs.plugins.oops.android.application)
    alias(libs.plugins.oops.android.application.compose)
    alias(libs.plugins.oops.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.aboutlibraries.android)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.isFile) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

fun resolveOfficialConfigValue(
    propertyName: String,
    localProperties: Properties,
    gradleValue: String?,
    envValue: String?,
): String = gradleValue
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: envValue
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
    ?: localProperties.getProperty(propertyName).orEmpty().trim()

fun isPlaceholderOrLoopbackHost(host: String): Boolean {
    val normalized = host.trimStart('[').trimEnd(']').trimEnd('.').lowercase(Locale.ROOT)
    if (normalized == "localhost" || normalized.endsWith(".localhost")) return true
    if (normalized == "example.com" || normalized.endsWith(".example.com")) return true
    if (normalized == "example.org" || normalized.endsWith(".example.org")) return true
    if (normalized == "example.net" || normalized.endsWith(".example.net")) return true
    if (normalized == "0.0.0.0" || normalized.startsWith("127.")) return true
    if (normalized == "::1" || normalized == "0:0:0:0:0:0:0:1") return true
    return false
}

fun validateTermsPrivacyUrl(rawValue: String): String {
    val value = rawValue.trim()
    if (value.isEmpty()) {
        throw GradleException(
            "Missing required Gradle property 'oops.termsPrivacyUrl'. Set the official Oops-hosted " +
                "Terms & Privacy https URL via -Poops.termsPrivacyUrl=..., ~/.gradle/gradle.properties, " +
                "local.properties (local dev), or OOPS_TERMS_PRIVACY_URL.",
        )
    }
    val uri = runCatching { URI(value) }.getOrNull()
        ?: throw GradleException(
            "Invalid 'oops.termsPrivacyUrl' value '$value': expected an absolute https URL.",
        )
    if (!uri.isAbsolute || !uri.scheme.equals("https", ignoreCase = true)) {
        throw GradleException(
            "Invalid 'oops.termsPrivacyUrl' value '$value': expected an absolute https URL.",
        )
    }
    val host = uri.host
        ?.trim()
        ?.trimStart('[')
        ?.trimEnd(']')
        ?.trimEnd('.')
        ?.lowercase(Locale.ROOT)
    if (host.isNullOrBlank()) {
        throw GradleException(
            "Invalid 'oops.termsPrivacyUrl' value '$value': expected an absolute https URL with a host.",
        )
    }
    if (isPlaceholderOrLoopbackHost(host)) {
        throw GradleException(
            "Invalid 'oops.termsPrivacyUrl' value '$value': placeholder and loopback hosts are not allowed. " +
                "Set the official Oops-hosted Terms & Privacy URL.",
        )
    }
    return value
}

fun validateContactTeamEmail(rawValue: String): String {
    val value = rawValue.trim()
    if (value.isEmpty()) {
        throw GradleException(
            "Missing required Gradle property 'oops.contactTeamEmail'. Set the official Oops team " +
                "contact email via -Poops.contactTeamEmail=..., ~/.gradle/gradle.properties, " +
                "local.properties (local dev), or OOPS_CONTACT_TEAM_EMAIL.",
        )
    }
    val emailRegex = Regex(
        "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@" +
            "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?" +
            "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$",
    )
    val localPart = value.substringBefore('@')
    val validLocalPart = !localPart.startsWith(".") &&
        !localPart.endsWith(".") &&
        !localPart.contains("..")
    if (!emailRegex.matches(value) || !validLocalPart) {
        throw GradleException(
            "Invalid 'oops.contactTeamEmail' value '$value': expected a syntactically valid email address.",
        )
    }
    val domain = value.substringAfter('@').lowercase(Locale.ROOT)
    if (isPlaceholderOrLoopbackHost(domain)) {
        throw GradleException(
            "Invalid 'oops.contactTeamEmail' value '$value': placeholder and loopback domains are not allowed. " +
                "Set the official Oops team contact email.",
        )
    }
    return value
}

fun validateTelemetryIngestUrl(rawValue: String): String {
    val value = rawValue.trim()
    if (value.isEmpty()) {
        throw GradleException(
            "Missing required Gradle property 'oops.telemetryUrl' for release builds. Set the " +
                "telemetry Supabase project https URL via -Poops.telemetryUrl=..., " +
                "~/.gradle/gradle.properties, local.properties, or OOPS_TELEMETRY_URL.",
        )
    }
    val uri = runCatching { URI(value) }.getOrNull()
        ?: throw GradleException(
            "Invalid 'oops.telemetryUrl' value '$value': expected an absolute https URL.",
        )
    if (!uri.isAbsolute || !uri.scheme.equals("https", ignoreCase = true)) {
        throw GradleException(
            "Invalid 'oops.telemetryUrl' value '$value': expected an absolute https URL.",
        )
    }
    val host = uri.host
        ?.trim()
        ?.trimStart('[')
        ?.trimEnd(']')
        ?.trimEnd('.')
        ?.lowercase(Locale.ROOT)
    if (host.isNullOrBlank()) {
        throw GradleException(
            "Invalid 'oops.telemetryUrl' value '$value': expected an absolute https URL with a host.",
        )
    }
    if (isPlaceholderOrLoopbackHost(host)) {
        throw GradleException(
            "Invalid 'oops.telemetryUrl' value '$value': placeholder and loopback hosts are not allowed.",
        )
    }
    return value.trimEnd('/')
}

fun validateTelemetryIngestKey(rawValue: String): String {
    val value = rawValue.trim()
    if (value.isEmpty()) {
        throw GradleException(
            "Missing required Gradle property 'oops.telemetryKey' for release builds. Set the " +
                "Supabase publishable/anon key for the telemetry project via " +
                "-Poops.telemetryKey=..., local.properties, or OOPS_TELEMETRY_KEY. Never use a " +
                "service-role or secret key.",
        )
    }
    if (value.startsWith("sb_secret_", ignoreCase = true) ||
        value.contains("service_role", ignoreCase = true) ||
        value.contains("placeholder", ignoreCase = true) ||
        value.contains("your_", ignoreCase = true)
    ) {
        throw GradleException(
            "Invalid 'oops.telemetryKey': only the Supabase publishable/anon key is allowed; " +
                "service-role/secret keys and placeholders are rejected.",
        )
    }
    val jwtParts = value.split('.')
    if (jwtParts.size == 3) {
        val decodedPayload = runCatching {
            String(Base64.getUrlDecoder().decode(jwtParts[1]), Charsets.UTF_8)
        }.getOrNull()
        if (decodedPayload != null && decodedPayload.contains("\"role\":\"service_role\"")) {
            throw GradleException(
                "Invalid 'oops.telemetryKey': the JWT payload has role service_role; only the " +
                    "publishable/anon key is allowed.",
            )
        }
    }
    return value
}

fun validateTelemetryEnvironment(rawValue: String): String {
    val value = rawValue.trim().ifBlank { "production" }.lowercase(Locale.ROOT)
    val allowed = setOf("dev", "test", "production")
    if (value !in allowed) {
        throw GradleException(
            "Invalid 'oops.telemetryEnvironment' value '$rawValue': expected one of $allowed.",
        )
    }
    return value
}

fun parseBooleanFlag(name: String, rawValue: String, default: Boolean): Boolean {
    val value = rawValue.trim().lowercase(Locale.ROOT)
    if (value.isEmpty()) return default
    return when (value) {
        "true", "1", "yes" -> true
        "false", "0", "no" -> false
        else -> throw GradleException("Invalid '$name' value '$rawValue': expected true or false.")
    }
}

fun validateUpdateRepository(rawValue: String): String {
    val value = rawValue.trim().ifBlank { "Gemoed/oops" }
    val repositoryRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    if (!repositoryRegex.matches(value) ||
        value.contains("example", ignoreCase = true) ||
        value.contains("placeholder", ignoreCase = true)
    ) {
        throw GradleException(
            "Invalid 'oops.updateRepository' value '$rawValue': expected an owner/repo pair.",
        )
    }
    return value
}

fun validateNonBlankConfig(name: String, rawValue: String, default: String): String {
    val value = rawValue.trim().ifBlank { default }
    if (value.any { it.isWhitespace() }) {
        throw GradleException("Invalid '$name' value '$rawValue': whitespace is not allowed.")
    }
    return value
}

fun resolveBuildConfigValue(propertyName: String, envName: String): String = resolveOfficialConfigValue(
    propertyName = propertyName,
    localProperties = localProperties,
    gradleValue = providers.gradleProperty(propertyName).getOrNull(),
    envValue = providers.environmentVariable(envName).getOrNull(),
)

val releaseConfigRequested = gradle.startParameter.taskNames.any { taskName ->
    val normalized = taskName.substringAfterLast(':').lowercase(Locale.ROOT)
    normalized.contains("release") ||
        normalized == "assemble" ||
        normalized == "build" ||
        normalized == "package" ||
        normalized == "install"
}
val rawTelemetryUrl = resolveBuildConfigValue("oops.telemetryUrl", "OOPS_TELEMETRY_URL")
val rawTelemetryKey = resolveBuildConfigValue("oops.telemetryKey", "OOPS_TELEMETRY_KEY")
val rawTelemetryEnvironment = resolveBuildConfigValue("oops.telemetryEnvironment", "OOPS_TELEMETRY_ENVIRONMENT")
val rawSelfUpdateEnabled = resolveBuildConfigValue("oops.selfUpdateEnabled", "OOPS_SELF_UPDATE_ENABLED")
val rawUpdateRepository = resolveBuildConfigValue("oops.updateRepository", "OOPS_UPDATE_REPOSITORY")
val rawUpdateTagPrefix = resolveBuildConfigValue("oops.updateTagPrefix", "OOPS_UPDATE_TAG_PREFIX")
val rawUpdateAssetPrefix = resolveBuildConfigValue("oops.updateAssetPrefix", "OOPS_UPDATE_ASSET_PREFIX")

val releaseTelemetryUrl = if (releaseConfigRequested) {
    validateTelemetryIngestUrl(rawTelemetryUrl)
} else {
    rawTelemetryUrl.trim()
}
val releaseTelemetryKey = if (releaseConfigRequested) {
    validateTelemetryIngestKey(rawTelemetryKey)
} else {
    rawTelemetryKey.trim()
}
val releaseTelemetryEnvironment = if (releaseConfigRequested) {
    validateTelemetryEnvironment(rawTelemetryEnvironment)
} else {
    rawTelemetryEnvironment.trim().ifBlank { "production" }
}
val releaseSelfUpdateEnabled = if (releaseConfigRequested) {
    parseBooleanFlag("oops.selfUpdateEnabled", rawSelfUpdateEnabled, true)
} else {
    false
}
val releaseUpdateRepository = if (releaseConfigRequested) {
    validateUpdateRepository(rawUpdateRepository)
} else {
    rawUpdateRepository.trim().ifBlank { "Gemoed/oops" }
}
val releaseUpdateTagPrefix = if (releaseConfigRequested) {
    validateNonBlankConfig("oops.updateTagPrefix", rawUpdateTagPrefix, "android-v")
} else {
    rawUpdateTagPrefix.trim().ifBlank { "android-v" }
}
val releaseUpdateAssetPrefix = if (releaseConfigRequested) {
    validateNonBlankConfig("oops.updateAssetPrefix", rawUpdateAssetPrefix, "Oops")
} else {
    rawUpdateAssetPrefix.trim().ifBlank { "Oops" }
}

val officialTermsPrivacyUrl = validateTermsPrivacyUrl(
    resolveOfficialConfigValue(
        propertyName = "oops.termsPrivacyUrl",
        localProperties = localProperties,
        gradleValue = providers.gradleProperty("oops.termsPrivacyUrl").getOrNull(),
        envValue = providers.environmentVariable("OOPS_TERMS_PRIVACY_URL").getOrNull(),
    ),
)
val officialContactTeamEmail = validateContactTeamEmail(
    resolveOfficialConfigValue(
        propertyName = "oops.contactTeamEmail",
        localProperties = localProperties,
        gradleValue = providers.gradleProperty("oops.contactTeamEmail").getOrNull(),
        envValue = providers.environmentVariable("OOPS_CONTACT_TEAM_EMAIL").getOrNull(),
    ),
)

fun escapeForBuildConfig(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.common.oops"

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.common.oops"
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "com.common.oops.core.testing.OopsTestRunner"

        buildConfigField(
            "String",
            "TERMS_PRIVACY_URL",
            "\"${escapeForBuildConfig(officialTermsPrivacyUrl)}\"",
        )
        buildConfigField(
            "String",
            "CONTACT_TEAM_EMAIL",
            "\"${escapeForBuildConfig(officialContactTeamEmail)}\"",
        )
    }

    buildTypes {
        debug {
            applicationIdSuffix = OopsBuildType.DEBUG.applicationIdSuffix
            buildConfigField("boolean", "TELEMETRY_ENABLED", "false")
            buildConfigField("String", "TELEMETRY_INGEST_URL", "\"\"")
            buildConfigField("String", "TELEMETRY_INGEST_KEY", "\"\"")
            buildConfigField("String", "TELEMETRY_ENVIRONMENT", "\"dev\"")
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "false")
            buildConfigField("String", "APP_UPDATE_REPOSITORY", "\"Gemoed/oops\"")
            buildConfigField("String", "APP_UPDATE_TAG_PREFIX", "\"android-v\"")
            buildConfigField("String", "APP_UPDATE_ASSET_PREFIX", "\"Oops\"")
            buildConfigField("String", "BUILD_TYPE_NAME", "\"debug\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            applicationIdSuffix = OopsBuildType.RELEASE.applicationIdSuffix
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            buildConfigField("boolean", "TELEMETRY_ENABLED", "true")
            buildConfigField(
                "String",
                "TELEMETRY_INGEST_URL",
                "\"${escapeForBuildConfig(releaseTelemetryUrl)}\"",
            )
            buildConfigField(
                "String",
                "TELEMETRY_INGEST_KEY",
                "\"${escapeForBuildConfig(releaseTelemetryKey)}\"",
            )
            buildConfigField(
                "String",
                "TELEMETRY_ENVIRONMENT",
                "\"${escapeForBuildConfig(releaseTelemetryEnvironment)}\"",
            )
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", releaseSelfUpdateEnabled.toString())
            buildConfigField(
                "String",
                "APP_UPDATE_REPOSITORY",
                "\"${escapeForBuildConfig(releaseUpdateRepository)}\"",
            )
            buildConfigField(
                "String",
                "APP_UPDATE_TAG_PREFIX",
                "\"${escapeForBuildConfig(releaseUpdateTagPrefix)}\"",
            )
            buildConfigField(
                "String",
                "APP_UPDATE_ASSET_PREFIX",
                "\"${escapeForBuildConfig(releaseUpdateAssetPrefix)}\"",
            )
            buildConfigField("String", "BUILD_TYPE_NAME", "\"release\"")
        }
        create("benchmark") {
            initWith(buildTypes.getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            buildConfigField("boolean", "TELEMETRY_ENABLED", "false")
            buildConfigField("String", "TELEMETRY_INGEST_URL", "\"\"")
            buildConfigField("String", "TELEMETRY_INGEST_KEY", "\"\"")
            buildConfigField("String", "TELEMETRY_ENVIRONMENT", "\"test\"")
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "false")
            buildConfigField("String", "BUILD_TYPE_NAME", "\"benchmark\"")
        }
    }

    androidResources {
        // GeckoView packages internal JS/chrome in omni.ja; compressing it forces a costly
        // decompression pass before the engine can initialize on cold start.
        noCompress += "ja"

        // Preserve WebExtension _locales/ directories (e.g., ublock_origin/_locales, darkreader/_locales)
        // which aapt2's default <dir>_* pattern otherwise strips, while keeping standard VCS/OS ignores.
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~"
    }

    splits {
        abi {
            isEnable = true
            reset()
            val abiTarget = providers.gradleProperty("oops.abiTarget").orNull?.trim()
            when {
                abiTarget.equals("x86_64", ignoreCase = true) -> include("x86_64")
                abiTarget.equals("all", ignoreCase = true) -> include("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
                else -> include("arm64-v8a")
            }
            isUniversalApk = false
        }
    }

    val compressNativeLibs = providers.gradleProperty("oops.compressNativeLibs")
        .map { it.equals("true", ignoreCase = true) }
        .getOrElse(true)

    packaging {
        resources {
            excludes.add("/META-INF/{AL2.0,LGPL2.1}")
        }
        jniLibs {
            useLegacyPackaging = compressNativeLibs
        }
    }

    testOptions.unitTests.isIncludeAndroidResources = true
}

aboutLibraries {
    collect {
        configPath = file("config")
    }
}

dependencies {
    implementation(projects.core.browser)
    implementation(projects.core.common)
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(projects.core.domain)
    implementation(projects.core.model)
    implementation(projects.core.navigation)
    implementation(projects.core.ui)
    implementation(projects.feature.archive.api)
    implementation(projects.feature.archive.impl)
    implementation(projects.feature.browser.api)
    implementation(projects.feature.browser.impl)
    implementation(projects.feature.downloads.api)
    implementation(projects.feature.downloads.impl)
    implementation(projects.feature.onboarding.api)
    implementation(projects.feature.onboarding.impl)
    implementation(projects.feature.settings.api)
    implementation(projects.feature.settings.impl)
    implementation(projects.feature.tabs.api)
    implementation(projects.feature.tabs.impl)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigationevent.compose)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.tracing.ktx)
    implementation(libs.coil.kt)
    implementation(libs.coil.kt.compose)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.kotlinx.serialization.json)

    ksp(libs.hilt.compiler)
    kspTest(libs.hilt.compiler)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    "benchmarkImplementation"(libs.androidx.compose.runtime.tracing)

    testImplementation(projects.core.browserTest)
    testImplementation(projects.core.dataTest)
    testImplementation(projects.core.testing)
    testImplementation(libs.hilt.android.testing)
    testImplementation(libs.junit4)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.turbine)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(projects.core.testing)
    androidTestImplementation(projects.core.dataTest)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext)
    androidTestImplementation(libs.androidx.test.espresso.core)
}
