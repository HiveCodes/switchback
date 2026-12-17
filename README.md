# Switchback

An open-source trail discovery and hiking app. Find trails nearby, see them on a map, read the
details and elevation profile, record your hike with GPS, and keep your favourites.
Android first (Kotlin + Jetpack Compose), with a SwiftUI iOS app reading the same data.

Works offline on first run with a bundled dataset of 60 real trails from OpenStreetMap.
No accounts, no API keys.

## Screenshots

**Android**

<p>
  <img src="docs/screenshots/android-explore.png" width="200" alt="Explore: trails near you, short and sweet, big climbs">
  <img src="docs/screenshots/android-trail-detail.png" width="200" alt="Trail detail for Dipsea Trail with its route on the map">
  <img src="docs/screenshots/android-record-live.png" width="200" alt="Recording a hike along Dipsea Trail">
  <img src="docs/screenshots/android-saved-dark.png" width="200" alt="Saved trails in dark mode">
</p>
<p>
  <img src="docs/screenshots/android-onboarding.png" width="200" alt="Onboarding">
  <img src="docs/screenshots/android-explore-dark.png" width="200" alt="Explore in dark mode">
  <img src="docs/screenshots/android-trail-detail-dark.png" width="200" alt="Trail detail in dark mode">
  <img src="docs/screenshots/map-overview-light.png" width="200" alt="Map tab framing the Marin and Bay Area trails, with the region picker">
</p>
<p>
  <img src="docs/screenshots/map-selected-light.png" width="200" alt="Map with Dipsea Race route selected">
  <img src="docs/screenshots/map-selected-dark.png" width="200" alt="Map with a selected trail in dark mode">
  <img src="docs/screenshots/map-offline-fallback.png" width="200" alt="Map offline fallback in airplane mode">
</p>

**iOS**

<p>
  <img src="docs/screenshots/ios-explore-light.png" width="160" alt="Explore on iOS">
  <img src="docs/screenshots/ios-trail-detail-dark.png" width="160" alt="Trail detail on iOS, dark mode">
  <img src="docs/screenshots/ios-map-selected-dark.png" width="160" alt="Map with a selected trail on iOS, dark mode">
  <img src="docs/screenshots/ios-map-regions-light.png" width="160" alt="Region menu on the iOS map">
  <img src="docs/screenshots/ios-record-live-dark.png" width="160" alt="Recording a hike on iOS, dark mode">
</p>

Android screenshots are from a Pixel 8 emulator (API 35); iOS from an iPhone simulator (iOS 26.5).

## What it does

- **Explore:** trails near you, plus shelves such as "Short & sweet" and "Big climbs". Search by
  name, place or tag, and filter by difficulty, length and route type.
- **Trail detail:** the route on a real map, length, climb, estimated time, high and low points,
  and the elevation profile.
- **Map:** trails drawn on an OpenStreetMap base map, one region at a time (the one nearest you
  first), in light and dark styles, with a plain fallback when you are offline.
- **Record:** GPS recording in a foreground service, with live time, distance, climb and pace.
  Follow a trail or head out on your own, then save the hike with its track and profile.
- **Saved and History:** bookmarked trails and every hike you've recorded.

## The data

`data/bundle/trails.json` holds 60 trails in six regions: Marin and the Bay Area, Colorado Front Range,
Lake District, Bernese Oberland, Blue Mountains and the Cascades near Seattle. Paths come from
OpenStreetMap and elevation from open elevation data. Summaries, difficulty and time estimates are
computed by our own script, so nothing is scraped. Both apps ship the same file, and "near you" uses an S2 cell index
over it. The schema is in [data/SCHEMA.md](data/SCHEMA.md), attribution in
[data/ATTRIBUTION.md](data/ATTRIBUTION.md), and [tools/dataset](tools/dataset) rebuilds the file.

## Build

**Android** (JDK 17 and the Android SDK):

```sh
git clone https://github.com/HiveCodes/switchback
cd switchback/android
./gradlew installDebug          # or assembleDebug: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest     # unit, Robolectric UI and screenshot tests
```

Debug builds have a "Simulate walk" option on the Record tab, so you can try recording on an
emulator.

**iOS** (Xcode 16 or newer). See [ios/README.md](ios/README.md):

```sh
xcodebuild -project ios/Switchback.xcodeproj -scheme Switchback \
  -destination 'platform=iOS Simulator,name=iPhone 17' build
```

There is no configuration to do. Optional local settings are described in [docs/CONFIG.md](docs/CONFIG.md).

## Project layout

```
android/   Kotlin + Compose app: app/, core/{model,designsystem,data,map}, feature/<screen>
ios/       SwiftUI app and the SwitchbackKit core package
data/      The bundled trail dataset, its schema and attribution
tools/     The dataset build script
backend/   Optional nearby and search API (the apps don't need it)
docs/      Screenshots, brand and config notes
```

[AGENTS.md](AGENTS.md) explains the module rules, and [CONTRIBUTING.md](CONTRIBUTING.md) explains how to send a change.

## Build this with Hive

Switchback was built by a team of AI coding agents coordinated in [Hive](https://hive.codes). A lead
session split the app into pieces (design system, dataset and search, maps, recording, iOS) and
handed each one to a worker. It then integrated the pull requests and checked the app on emulators
and simulators. The repo's agent instructions are in [AGENTS.md](AGENTS.md) and
[CLAUDE.md](CLAUDE.md). The issues labelled `good first issue` are a good place for people or
agents to start.

## Licence

MIT, see [LICENSE](LICENSE). Trail data © OpenStreetMap contributors, available under the
[ODbL](https://opendatacommons.org/licenses/odbl/). Map tiles from [OpenFreeMap](https://openfreemap.org)
and OpenMapTiles.
