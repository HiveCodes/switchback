# Switchback

An open-source trail discovery and hiking app. Find trails nearby, see them on a map, read the
details and elevation profile, record your hike with GPS, and keep your favourites.
Android first (Kotlin + Jetpack Compose), with a SwiftUI iOS app reading the same data.

Works offline on first run with a bundled dataset of 60 real trails from OpenStreetMap.
No accounts, no API keys. **Try it in your browser: https://switchback.hivecodes.app/**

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
over it, a design credited to [jamra/s2db](https://github.com/jamra/s2db) (MIT, © 2026 Jacob Amrany).
The index code in Switchback is our own. The schema is in [data/SCHEMA.md](data/SCHEMA.md), attribution in
[data/ATTRIBUTION.md](data/ATTRIBUTION.md), and [tools/dataset](tools/dataset) rebuilds the file.

## Build

**Android** (JDK 17 and the Android SDK):

```sh
git clone https://github.com/HiveCodes/switchback
cd switchback/android
./gradlew installDebug          # or assembleDebug: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest     # unit, Robolectric UI and screenshot tests
```

You need JDK 17 and the Android SDK. `compileSdk` is 37.2, `minSdk` is 26. Gradle downloads the
missing SDK platform and build-tools itself once the SDK licences are accepted
(`sdkmanager --licenses`). The first build takes a few minutes.

Debug builds have a "Simulate walk" option on the Record tab, so you can try recording on an
emulator.

**iOS** (Xcode 16 or newer). See [ios/README.md](ios/README.md):

```sh
xcodebuild -project ios/Switchback.xcodeproj -scheme Switchback \
  -destination 'platform=iOS Simulator,name=iPhone 17' build
```

There is no configuration to do. Optional local settings are described in [docs/CONFIG.md](docs/CONFIG.md).

## Run it on an emulator

### 1. Set up an emulator on your computer

With Android Studio: open **Device Manager**, choose **Create device**, pick a phone (for example
Pixel 8) and the **API 36** system image (Google APIs). Use the arm64 image on an Apple silicon
Mac and the x86_64 image elsewhere. Then press **Start**.

Or from the command line, with the [Android command-line tools](https://developer.android.com/studio#command-line-tools-only)
installed (use `x86_64` instead of `arm64-v8a` on an Intel or AMD computer):

```sh
sdkmanager "platform-tools" "emulator" "system-images;android-36;google_apis;arm64-v8a"
avdmanager create avd -n switchback -k "system-images;android-36;google_apis;arm64-v8a" -d pixel_8
emulator -avd switchback
```

Check that it is up with `adb devices`; the emulator shows as `emulator-5554`. Install and start
the app by hand with:

```sh
cd android
./gradlew installDebug
adb shell am start -n app.switchback/.MainActivity
```

### 2. Let Hive build and run it for you

[Hive](https://hive.codes) can drive the emulator on your computer. It clones this repository
into its own session, installs the JDK and Android SDK there, builds the debug APK, installs it
on your emulator, starts it and sends back a screenshot and any logcat errors. This is the same
flow the rest of this README describes by hand.

1. **Turn on device access.** In Hive, open **Settings → Experimental** and switch on
   **Android devices**.
2. **Connect your computer to Hive.** Open **Settings → Computers**, choose **Connect this
   computer**, then **Create installer command**, and run the command it shows in Terminal (Mac
   and Linux) or PowerShell (Windows). It installs Hive Host, a small background service. The code
   in the command works once, for ten minutes. Details:
   [Run workers on your computer](https://hive.codes/docs/computer/your-computer.md).
3. **Make sure Hive Host can find adb.** Hive Host uses the `adb` from the Android SDK it finds in
   `ANDROID_HOME`, `ANDROID_SDK_ROOT`, `~/Library/Android/sdk` or `~/Android/Sdk`. Android Studio
   installs the SDK to one of these. Start your emulator before the next step; emulators show up
   whether or not an adb server is already running.
4. **Add the emulator.** In **Settings → Computers → Android devices**, choose **Through your
   computer** and **Add** the emulator.
5. **Start a session on this repository.** Launch a Hive worker on
   `https://github.com/HiveCodes/switchback` with a goal such as:

   > Build the Android debug app, install it on my emulator, launch it and attach a screenshot.
   > Report any build warnings or logcat errors at launch.

   Hive clones the repository for you. The worker runs its Android toolchain setup first, which
   installs JDK 17 and the SDK packages the project needs.
6. **Attach the emulator to the session.** In the session's **Preview** tab, open the device view
   and **Attach** the emulator. An emulator is attached to one session at a time, and the device
   view stays live so you can tap and type in it as well.

The worker then runs `./gradlew assembleDebug` in `android/`, installs
`app/build/outputs/apk/debug/app-debug.apk` and launches `app.switchback/.MainActivity`. The emulator
and your own settings are left alone apart from the app install.

More about devices in Hive: [Android and iOS devices](https://hive.codes/docs/computer/devices.md).

## Project layout

```
android/   Kotlin + Compose app: app/, core/{model,designsystem,data,map}, feature/<screen>
ios/       SwiftUI app and the SwitchbackKit core package
data/      The bundled trail dataset, its schema and attribution
tools/     The dataset build script
web/       Static web version (Explore, trail detail, Map), live at switchback.hivecodes.app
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
