# Oops Style Guide

We care about clean, readable, self-documenting code. Oops primarily uses Kotlin and follows the [Android Kotlin Style Guide](https://developer.android.com/kotlin/style-guide), enforced automatically with **Spotless** and **ktlint**.

Older code that predates a convention can be cleaned up as you touch it.

## Code Formatting

Check formatting with:

```bash
./gradlew spotlessCheck --no-daemon
```

Auto-format your changes with:

```bash
./gradlew spotlessApply --no-daemon
```

Spotless enforces:

- **4-space indentation** (standard and continuation indent).
- **ktlint** rules, with `function-naming` disabled so PascalCase `@Composable` functions are allowed.
- **Apache 2.0 license headers** on `.kt`, `.gradle.kts`, and `.xml` files (from `spotless/copyright.*`).

## Conventions

### Package Names

Use all-lowercase package names to avoid case-sensitivity issues across operating systems and tools:

```kotlin
// Good
package com.common.oops.feature.settings.impl.sitesettings

// Avoid
package com.common.oops.feature.settings.impl.siteSettings
```

### File Names

Name each file after its top-level class or provider (`<ClassName>.kt`) to satisfy ktlint's `filename` rule. Keep files focused and under 1,000 lines by extracting collaborators, UI components, or preview providers into separate files when a screen or ViewModel grows.

### Compose & Resources

- **Screens**: Separate stateful `<Feature>Route` composables (collects ViewModel state) from stateless `<Feature>Screen` composables (takes state and event lambdas), with `@ThemePreviews` previews for distinct states.
- **Strings**: Prefix string resource names with the module name in `snake_case` (for example, `feature_settings_impl_<feature>_<detail>`).
- **Design system drawables**: Prefix drawables in `:core:designsystem` with `core_designsystem_` (for example, `core_designsystem_ic_<name>.xml`).

### Unit Test Names

Use descriptive, backtick-quoted sentences describing the behavior under test:

```kotlin
@Test
fun `extractSanitizedWebUrl rejects empty, malformed, and unsafe schemes`() {
    // ...
}
```
