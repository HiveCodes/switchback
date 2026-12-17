# Switchback for iOS

SwiftUI app (iOS 17+) reading the same bundled dataset as the Android app: `data/bundle/trails.json`.
The project references that file directly (`../data/bundle/trails.json`, in Copy Bundle Resources); there is no second copy.

## Build and test

Needs Xcode 16 or newer (built and tested with Xcode 26.5). No signing team and no API keys are needed for the simulator.
`Switchback.xcodeproj` is committed and generated from `project.yml` with XcodeGen; after editing `project.yml`, run
`xcodegen generate` and commit the result. MapLibre is pinned by `Package.resolved` inside the project.

```sh
# Platform-independent core, runs anywhere Swift runs (macOS or Linux):
cd ios/SwitchbackKit && swift test

# The app (pick any available simulator):
xcodebuild -project ios/Switchback.xcodeproj -scheme Switchback \
  -destination 'platform=iOS Simulator,name=iPhone 17' build
xcodebuild -project ios/Switchback.xcodeproj -scheme Switchback \
  -destination 'platform=iOS Simulator,name=iPhone 17' test
```

### Revyl cloud build (no Mac needed)

`.revyl/config.yaml` at the repo root is a Revyl remote-build recipe: it checks the committed project still matches
`project.yml`, runs `swift test` for SwitchbackKit, builds the simulator app, runs the app tests on a simulator, and
uploads `Switchback.app`.

```sh
revyl build --remote --platform ios --profile development
revyl device start --platform ios --build-version-id <version id>
```

Debug builds accept `-SwitchbackAppearance dark` (or `light`) as a launch argument to force an appearance.

## Layout

```
Switchback.xcodeproj   Generated from project.yml by XcodeGen (committed)
project.yml            XcodeGen spec (bundle id app.switchback.ios, iOS 17, SwitchbackKit + MapLibre via SwiftPM)
SwitchbackKit/         Local Swift package, Foundation only (no SwiftUI, CoreLocation, MapLibre or Charts)
  Sources/             Codable models mirroring data/SCHEMA.md, dataset loading, TrailSearch (search, filters,
                       sort, nearby), Geo (haversine, polylines), Format (metric + imperial),
                       TrackAccumulator (distance, gain with hysteresis, moving time)
  Tests/               XCTest suite, including one that decodes ../../data/bundle/trails.json
Switchback/App         app entry, tab bar
Switchback/Data        TrailStore, SavedStore (UserDefaults), HikeStore (JSON file), LocationService, Recorder
Switchback/Theme       Theme.swift (colours come from Assets.xcassets, with dark variants)
Switchback/Features    Explore, FilterSheet, TrailDetail, MapScreen, Record, Saved, Onboarding, ContourArt
SwitchbackTests        App-level tests (bundled dataset in the app bundle, saved and hike stores)
```

## Notes

- Map: MapLibre Native with keyless OpenFreeMap tiles (`liberty` style in light mode, `dark` in dark mode). The dataset spans several regions on different continents, so the map frames one region at a time (nearest to the user when location is allowed, otherwise the first); a menu switches region. Trail lines are coloured by difficulty; tap one to select it. Attribution is shown on the map. The Map tab needs network access for tiles.
- Photo placeholder: `ContourArt` draws deterministic topographic contours per trail id with SwiftUI `Canvas`.
- Recording uses CoreLocation while the app is open (when-in-use permission only). Debug builds show a "Simulate walk" button on the Record tab that replays a path without GPS.
- Saved trails live in `UserDefaults`; recorded hikes in `Documents/hikes.json`.
- Brand colours: Pine `#1F4D3A`, Ember `#E8743B`, Sandstone `#F6F1E7`, Granite `#1B1F1D`; dark background `#0E1411`, surfaces `#161D19`.
