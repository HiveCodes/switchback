# Working on Switchback

Instructions for coding agents (and people). Read this before changing code.

## Layout

```
android/            Gradle project (Kotlin, Jetpack Compose). The flagship app.
  app/              Application, MainActivity, navigation graph (SwitchbackApp.kt). Wiring only.
  core/model/       Plain data types (Trail, RecordedHike, TrailFilter...) and Format helpers.
  core/designsystem Theme, colours, type, shared components (TrailCard, ElevationChart, TrailArt...).
  core/data/        Repository interfaces (Repositories.kt), the bundled-data implementation,
                    search, persistence, and in-memory fakes in `testing/`.
  core/map/         TrailMap composable (MapLibre), shared by every screen that shows a map.
  feature/<name>/   One screen or flow each: discover, map, trail, record, saved, onboarding, settings.
ios/                SwiftUI app reading the same dataset.
data/bundle/        trails.json, the bundled dataset both apps ship. Schema: data/SCHEMA.md.
tools/dataset/      Script that rebuilds trails.json from OpenStreetMap and open elevation data.
backend/            Optional nearby/search API. The apps never need it.
docs/               Screenshots and longer docs.
```

## Rules

- **Module boundaries.** A feature module depends on `core:*` only, never on another feature.
  Cross-screen navigation goes through callbacks to `app/SwitchbackApp.kt`.
- **Contracts.** Each feature exposes one `@Composable fun XxxRoute(...)` entry point; its
  signature is the contract with `app`. `core/data/Repositories.kt`, `core/model` and the public
  composables in `core/designsystem` and `core/map` are shared contracts: add to them freely,
  but change or remove existing members only when you update every caller in the same PR.
- **State.** Screens take repositories, build a `ViewModel` with `viewModel { ... }`, and expose
  a single immutable UI state. Keep a stateless `XxxScreen(state, callbacks)` composable next to
  the route so it can be previewed and screenshot-tested with fake data.
- **Design.** Use `SwitchbackTheme` colours, type and spacing and the shared components. No
  hard-coded colours in features. Every screen must look right in light and dark mode.
- **Branding and content.** Switchback has its own name, copy, icons and art. Do not name, copy
  or imitate other trail or hiking apps, in code, docs, assets, commits or PR text. No scraped
  data or photos: trail data comes from OpenStreetMap (ODbL, attributed) or is written by us.
- **Keys and secrets.** The app must run with no API keys. Optional keys go in
  `android/secrets.properties` (git-ignored, documented in docs/CONFIG.md). Never commit one.
- **Dependencies.** Versions live in `android/gradle/libs.versions.toml`. GitHub Actions are
  pinned by full commit SHA with a version comment.

## Build and check

```sh
cd android
./gradlew assembleDebug                         # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest                     # unit tests + Robolectric UI tests
./gradlew recordRoborazziDebug                  # re-record screenshot baselines after a UI change
./gradlew verifyRoborazziDebug                  # what CI runs: compare against baselines
./gradlew lintDebug
```

Needs JDK 17 and the Android SDK (compileSdk 37.2). CI (`.github/workflows/android.yml`, staged in `ci/github-actions/` until enabled) runs
assemble, unit + screenshot tests and lint on every PR. Screenshot baselines live next to each
module's tests in `src/test/screenshots/` and are committed; re-record them in the same PR as
the UI change and look at the images before committing.

## Pull requests

Branch from `main`, keep a PR to one module or concern where possible, include screenshots
for anything visible, and say how you verified it.
