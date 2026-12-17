# Switchback for iOS

SwiftUI app (iOS 17+) reading the same bundled dataset as the Android app: `data/bundle/trails.json`.
The project references that file directly (`../data/bundle/trails.json`, in Copy Bundle Resources); there is no second copy.

## Verification status

| Part | Status |
| --- | --- |
| `SwitchbackKit` package (models, dataset decoding, search, filters, geometry, formatting, track processing) | **Verified on Linux**: `swift build` and `swift test` pass (21 tests, 0 failures, Swift 6.0.3), including decoding and validating the real `data/bundle/trails.json`. |
| App target (SwiftUI views, MapLibre map, Charts, CoreLocation recorder) | **Not verified.** Written without access to a Mac; never compiled. |
| Xcode project, simulator run, screenshots | **Not done.** `Switchback.xcodeproj` is not committed yet. The hosted-Mac service (Revyl) refused the org's key (`api_key_valid=false`, computers "unauthenticated"). |

## Build

Needs Xcode 15 or newer and XcodeGen. No signing team is needed for the simulator.

```sh
# Platform-independent core, runs anywhere Swift runs (macOS or Linux):
cd ios/SwitchbackKit && swift test

# The app:
cd ios
xcodegen generate                  # creates Switchback.xcodeproj; commit it once it builds
xcodebuild -project Switchback.xcodeproj -scheme Switchback \
  -destination 'platform=iOS Simulator,name=iPhone 15' build
xcodebuild -project Switchback.xcodeproj -scheme Switchback \
  -destination 'platform=iOS Simulator,name=iPhone 15' test
```

## Layout

```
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

- Map: MapLibre Native with keyless OpenFreeMap tiles (`https://tiles.openfreemap.org/styles/liberty`). Trail lines are coloured by difficulty; tap one to select it. Attribution is shown on the map. The Map tab needs network access for tiles.
- Photo placeholder: `ContourArt` draws deterministic topographic contours per trail id with SwiftUI `Canvas`.
- Recording uses CoreLocation while the app is open (when-in-use permission only). Debug builds show a "Simulate walk" button on the Record tab that replays a path without GPS.
- Saved trails live in `UserDefaults`; recorded hikes in `Documents/hikes.json`.
- Brand colours: Pine `#1F4D3A`, Ember `#E8743B`, Sandstone `#F6F1E7`, Granite `#1B1F1D`; dark background `#0E1411`, surfaces `#161D19`.
