# Contributing to Switchback

Thanks for wanting to help. Switchback is a trail discovery and hiking app, Android first, and
every change, small or large, is welcome as a pull request.

Before you start, read [AGENTS.md](AGENTS.md). It is the source of truth for the layout and the
rules (module boundaries, state, design, branding). Coding agents read the same file, via the
`CLAUDE.md` symlink.

## Prerequisites

- JDK 17
- Android SDK with compileSdk 37.2. Install the platform and build tools with:

  ```sh
  sdkmanager "platforms;android-37.2" "build-tools;37.0.0"
  ```

## Clone and build

```sh
git clone https://github.com/HiveCodes/switchback
cd switchback/android
./gradlew installDebug
```

The app runs with no API keys and works offline on first run, using the bundled dataset.

## Module map

The Android project is multi-module. `app/` wires the screens together, `core/*` holds shared
code (model, design system, data, map), and `feature/*` holds one screen or flow each. A feature
module depends on `core:*` only, never on another feature. The full map and the rules are in
[AGENTS.md](AGENTS.md#layout).

## Checks before you open a PR

Run these from `android/`:

```sh
./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug
```

CI runs the same checks once the workflow is enabled (see [CI](#ci)).

## Screenshot tests

Screenshot tests use [Roborazzi](https://github.com/takahirom/roborazzi). Baselines are committed
next to each module's tests, in `src/test/screenshots/`.

After a UI change, re-record the baselines, look at the images, then commit them:

```sh
./gradlew recordRoborazziDebug
```

Check the images in the changed modules before you commit. A baseline you have not looked at is
not a check.

## CI

The Android workflow is staged in `ci/github-actions/android.yml` and is not active yet. To
enable it on your fork, copy it to `.github/workflows/android.yml`. See
[ci/README.md](ci/README.md).

## Adding a feature module

1. Create `android/feature/<name>/` with a `build.gradle.kts`. Copy one from an existing feature
   module, such as `feature/saved`, and change the namespace.
2. Add the module to `android/settings.gradle.kts`.
3. Expose one entry point, `@Composable fun XxxRoute(...)`. Its signature is the contract with
   `app`.
4. Add the dependency in `android/app/build.gradle.kts` and wire the route into
   `android/app/src/main/kotlin/app/switchback/SwitchbackApp.kt`. Navigation between screens goes
   through callbacks there.

## Regenerating the dataset

The bundled dataset, `data/bundle/trails.json`, is built from OpenStreetMap by the script in
`tools/dataset/`. The schema is in [data/SCHEMA.md](data/SCHEMA.md). The regeneration guide,
[tools/dataset/README.md](tools/dataset/README.md), is still being written.

## Data licensing

Trail data comes from [OpenStreetMap](https://www.openstreetmap.org/copyright) and is licensed
under the ODbL. The attribution must stay visible in the app wherever trail data is shown. Do not
remove it or hide it behind a menu that users cannot reach.

## Branding

Switchback uses only original assets: its own name, copy, icons and art. Do not name, reference,
copy or imitate other trail or hiking apps, in code, docs, assets, commits or PR text. No scraped
data or photos.

## Pull request expectations

- Keep PRs small and focused on one module or concern.
- Include tests for behaviour you change.
- For anything visible, include screenshots in both light and dark mode.
- Say how you verified the change, with the commands you ran.
- Never commit secrets. See [docs/CONFIG.md](docs/CONFIG.md).

## Working with AI agents (Hive)

[AGENTS.md](AGENTS.md) (symlinked as `CLAUDE.md`) is what coding agents read first. Hive, an
agent platform that runs parallel AI coding workers, is one way to build here. Keeping module
boundaries clean lets several agents work on different features at the same time without
stepping on each other. Agents follow the same rules and PR expectations as people.

## Code of conduct

Be kind and specific. This project follows the [Code of Conduct](CODE_OF_CONDUCT.md). To report
a security issue, see [SECURITY.md](SECURITY.md) and do not open a public issue.
