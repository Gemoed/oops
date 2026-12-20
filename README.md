# Oops

Welcome to **Oops**, an Android web browser built with **Mozilla GeckoView**, **Jetpack Compose**, and a multi-module Clean Architecture.

## Overview

Oops pairs the GeckoView rendering engine with a 100% Jetpack Compose Material 3 UI, strict module boundaries, and offline-first reactive state management.

### Key Features

- **GeckoView Engine (`:core:browser`)**: Isolated GeckoView integration with bundled WebExtensions (`ublock_origin`, `darkreader`, `oops_favicon`, `oops_zoom`) and engine-level privacy, zoom, and download handling.
- **100% Jetpack Compose & Navigation 3**: Declarative Material 3 UI (`:core:designsystem`, `:core:ui`) with dynamic theming (`material-kolor`), edge-to-edge layouts, and typed Navigation 3 destinations (`:core:navigation`).
- **Modular Features (`:feature:*`)**:
  - `browser` — tabbed browsing, address bar, search suggestions, and page controls
  - `tabs` — tab management and previews
  - `archive` — archived tabs and browsing archive
  - `downloads` — file downloads backed by `DownloadForegroundService`
  - `onboarding` — interactive multi-step onboarding experience
  - `settings` — privacy, search, connections, tabs & links, appearance, address bar, site settings, and about/open-source licenses
- **Offline-First Data Layer**: Room, Proto DataStore, OkHttp, Hilt (KSP), and Kotlin Coroutines/`Flow`.

## Architecture

Oops follows a three-layer reactive Clean Architecture (`UI → Domain → Data → Pure Models`) with strict dependency boundaries:

- `:app` — application shell, root navigation host, and foreground services
- `:core:*` — `model` (pure JVM), `domain`, `data`, `database`, `datastore`, `datastore-proto`, `network`, `browser`, `common`, `navigation`, `ui`, `designsystem`, and test support modules (`testing`, `data-test`, `browser-test`, `datastore-test`)
- `:feature:<name>:{api,impl}` — public `NavKey` contracts in `:api` and isolated Compose UI + ViewModels in `:impl`
- `:build-logic` — Gradle convention plugins (`oops.*`)
- `:benchmarks` — Macrobenchmark and baseline profile verification

## Building the Project

### Prerequisites

- **JDK 17+** (required by Gradle toolchain check in `settings.gradle.kts`)
- **Android SDK** (`compileSdk = 37`, `minSdk = 26`, `targetSdk = 37`)

### Required Configuration

`app/build.gradle.kts` requires two configuration properties to populate `BuildConfig`:

- `oops.termsPrivacyUrl` (absolute `https://` URL; placeholder/loopback hosts are rejected)
- `oops.contactTeamEmail` (valid contact email; placeholder/loopback domains are rejected)

Provide them via `local.properties` (ignored by Git), `~/.gradle/gradle.properties`, Gradle `-P` flags, or the environment variables `OOPS_TERMS_PRIVACY_URL` and `OOPS_CONTACT_TEAM_EMAIL`:

```properties
# local.properties
oops.termsPrivacyUrl=https://your-domain.example/privacy
oops.contactTeamEmail=team@your-domain.example
```

Optional ABI split target (defaults to `arm64-v8a`):

```bash
./gradlew :app:assembleDebug -Poops.abiTarget=x86_64
```

Supported values for `oops.abiTarget`: `arm64-v8a` (default), `x86_64`, or `all`.

### Build, Format & Test

Format code with Spotless (ktlint + license headers):

```bash
./gradlew spotlessApply --no-daemon
```

Run unit tests and assemble the debug APK:

```bash
./gradlew testDebugUnitTest :app:assembleDebug --no-daemon
```

## Contributing

We welcome contributions! Please read [CONTRIBUTING.md](CONTRIBUTING.md) and our [Code of Conduct](CODE_OF_CONDUCT.md) before opening an issue or pull request. Always run `./gradlew spotlessApply --no-daemon` before submitting changes.

## License

Oops is distributed under the **Apache License, Version 2.0**. See [LICENSE](LICENSE) for details.

Bundled third-party components—including **uBlock Origin** (GPLv3), **Dark Reader** (MIT), and **Mozilla GeckoView** (MPL-2.0)—remain under their respective licenses, with full notices available in **Settings → About → Open source licenses** in the app (and inside `core/browser/src/main/assets/`).
