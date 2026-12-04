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

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        maven {
            url = uri("https://maven.mozilla.org/maven2/")
            content {
                includeGroup("org.mozilla.geckoview")
            }
        }
        // Architectural Guard: Future GeckoView dependency (org.mozilla.geckoview:geckoview)
        // MUST use maven.mozilla.org scoped via includeGroup("org.mozilla.geckoview") ONLY,
        // and MUST ONLY be declared in :core:browser (and packaged via :app).
        // Never add org.mozilla.fenix or mozilla.components repositories or dependencies.
    }
}

rootProject.name = "Lore"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
include(":app")
include(":benchmarks")
include(":core:browser")
include(":core:common")
include(":core:data")
include(":core:data-test")
include(":core:database")
include(":core:datastore")
include(":core:datastore-proto")
include(":core:datastore-test")
include(":core:designsystem")
include(":core:domain")
include(":core:model")
include(":core:navigation")
include(":core:network")
include(":core:testing")
include(":core:ui")
include(":feature:browser:api")
include(":feature:browser:impl")
include(":feature:downloads:api")
include(":feature:downloads:impl")
include(":feature:extensions:api")
include(":feature:extensions:impl")
include(":feature:history:api")
include(":feature:history:impl")
include(":feature:onboarding:api")
include(":feature:onboarding:impl")
include(":feature:settings:api")
include(":feature:settings:impl")
include(":feature:tabs:api")
include(":feature:tabs:impl")
include(":sync:work")

check(JavaVersion.current().isCompatibleWith(JavaVersion.VERSION_17)) {
    """
    Lore requires JDK 17+ but it is currently using JDK ${JavaVersion.current()}.
    Java Home: [${System.getProperty("java.home")}]
    https://developer.android.com/build/jdks#jdk-config-in-gradle
    """.trimIndent()
}
