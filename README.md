# Oops

Welcome to **Oops**, an Android web browser built with **Mozilla GeckoView** and **Jetpack Compose**.

## Overview

- **GeckoView engine**: Rendering, privacy controls, zoom, downloads, and bundled WebExtensions (`ublock_origin`, `darkreader`, `oops_favicon`, `oops_zoom`).
- **Modern UI**: 100% Jetpack Compose with Material 3, dynamic theming (`material-kolor`), edge-to-edge layouts, and Navigation 3.
- **Core features**: Tabbed browsing, address bar with search suggestions, tab previews, archive, foreground-service downloads, multi-step onboarding, and categorized settings (privacy, search, connections, tabs & links, appearance, address bar, site settings, and open-source licenses).
- **Offline-first data**: Room, Proto DataStore, OkHttp, Hilt (KSP), and Kotlin Coroutines/`Flow`.

## Architecture

Oops follows a layered reactive Clean Architecture (`UI → Domain → Data → Models`) with strict module boundaries—keeping pure domain models independent of Android, isolating GeckoView inside the browser layer, and separating public navigation contracts from feature implementations.

## Building the Project

### Prerequisites

- **JDK 17+**
- **Android SDK** (`compileSdk = 37`, `minSdk = 26`, `targetSdk = 37`)

### Build & Test

```bash
./gradlew testDebugUnitTest :app:assembleDebug --no-daemon
```

## Contributing

We'd love your help! Please read [CONTRIBUTING.md](CONTRIBUTING.md) and our [Code of Conduct](CODE_OF_CONDUCT.md) before opening an issue or pull request.

## License

Oops is distributed under the Apache License, Version 2.0. See [LICENSE](LICENSE).
