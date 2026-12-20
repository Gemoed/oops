# Contributing to Oops

Thank you for taking the time to contribute to **Oops**! We welcome community participation across bug reports, discussions, testing, documentation, and code changes.

By participating in this project, you agree to abide by our [Code of Conduct](CODE_OF_CONDUCT.md).

## Ways to Contribute

### Report an Issue

Bug reports help make Oops more stable and reliable. Before opening a new issue in the [issue tracker](https://github.com/am8x/lore/issues):

1. Search existing issues to avoid duplicates.
2. Include clear reproduction steps, expected vs. actual behavior, and relevant details (device model, Android version, app version/commit, and logs or screenshots when helpful).

> **Security issues:** Please do **not** report security vulnerabilities in a public issue or pull request. Contact the project maintainers privately instead.

### Suggest Feedback or Improvements

Open an issue to discuss ideas, enhancements, or UX improvements before investing significant time in an implementation.

## What to Expect

When an issue is opened, maintainers review and categorize it using labels such as:

- `needs triage` — awaiting initial review
- `under investigation` — being reproduced or evaluated
- `help wanted` — open for community contributions
- `wontfix` — out of scope or will not be addressed

## Contributing Code

### Before You Start

- For bug fixes, comment on or open an issue describing the problem and proposed fix.
- For larger changes, refactors, or new features, open an issue first so maintainers can align on scope and architecture before you submit a pull request.
- Looking for a place to start? Check open issues labeled [`help wanted`](https://github.com/am8x/lore/issues?q=is%3Aissue+is%3Aopen+label%3A%22help+wanted%22).

### Submitting a Patch

1. Fork the repository and create a branch from `main`.
2. Make sure your local build configuration (`oops.termsPrivacyUrl` and `oops.contactTeamEmail`) is set up as described in [README.md](README.md#required-configuration).
3. Keep changes focused and minimal—avoid unrelated formatting or refactoring.
4. Follow the project's architecture and conventions:
   - Respect module boundaries (`:app`, `:core:*`, `:feature:<name>:{api,impl}`).
   - Keep `:core:model` pure Kotlin/JVM and isolate GeckoView strictly inside `:core:browser`.
   - Keep UI in Jetpack Compose / Material 3 with proper edge-to-edge inset handling and previews where appropriate.
   - Include the Apache 2.0 license header on new source files.
5. Add or update unit tests covering your changes.
6. Format code and verify your build locally before opening a PR:

   ```bash
   ./gradlew spotlessApply --no-daemon
   ./gradlew testDebugUnitTest :app:assembleDebug --no-daemon
   ```

7. Write clear, concise commit messages using conventional prefixes (for example: `feat(...)`, `fix(...)`, `perf(...)`, `refactor(...)`, `docs(...)`, `chore(...)`).
8. Open a pull request against `main` summarizing the change, linking any related issue, and noting how you verified it.

## Code Formatting & Checks

Oops uses **Spotless** (with **ktlint**) to enforce consistent formatting and Apache 2.0 license headers across Kotlin, Gradle, and XML files.

If checks fail due to formatting or missing license headers, run:

```bash
./gradlew spotlessApply --no-daemon
```

## License

Unless explicitly stated otherwise, any contribution intentionally submitted for inclusion in Oops is licensed under the **Apache License, Version 2.0** (see [LICENSE](LICENSE)).
