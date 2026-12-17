# Switchback for iOS

SwiftUI app (iOS 17+) reading the same bundled dataset as the Android app: `data/bundle/trails.json`.
The project references that file directly (`../data/bundle/trails.json`, in Copy Bundle Resources); there is no second copy.

## Build

Needs Xcode 15 or newer and XcodeGen. No signing team is needed for the simulator.

Status: this code has **not been compiled yet** (it was written without access to a Mac), and
`Switchback.xcodeproj` is not committed yet. Run `xcodegen generate` first, fix any compile errors,
then commit the generated project.

```sh
cd ios
xcodegen generate                  # creates Switchback.xcodeproj
xcodebuild -project Switchback.xcodeproj -scheme Switchback \
  -destination 'platform=iOS Simulator,name=iPhone 15' build
xcodebuild -project Switchback.xcodeproj -scheme Switchback \
  -destination 'platform=iOS Simulator,name=iPhone 15' test
```

Regenerate the project after changing `project.yml` or adding files: `brew install xcodegen && cd ios && xcodegen generate`.

## Layout

```
project.yml            XcodeGen spec (bundle id app.switchback.ios, iOS 17, MapLibre via SwiftPM)
Switchback/App         app entry, tab bar
Switchback/Model       Codable models mirroring data/SCHEMA.md, Format, Geo (distance maths)
Switchback/Data        TrailStore + TrailSearch, SavedStore (UserDefaults), HikeStore (JSON file),
                       LocationService, Recorder
Switchback/Theme       Theme.swift (colours come from Assets.xcassets, with dark variants)
Switchback/Features    Explore, FilterSheet, TrailDetail, MapScreen, Record, Saved, Onboarding, ContourArt
SwitchbackTests        XCTest: search, filters, distance maths, formatting, track accumulation, stores
```

## Notes

- Map: MapLibre Native with keyless OpenFreeMap tiles (`https://tiles.openfreemap.org/styles/liberty`). Trail lines are coloured by difficulty; tap one to select it. Attribution is shown on the map. The Map tab needs network access for tiles.
- Photo placeholder: `ContourArt` draws deterministic topographic contours per trail id with SwiftUI `Canvas`.
- Recording uses CoreLocation while the app is open (when-in-use permission only). Debug builds show a "Simulate walk" button on the Record tab that replays a path without GPS.
- Saved trails live in `UserDefaults`; recorded hikes in `Documents/hikes.json`.
- Brand colours: Pine `#1F4D3A`, Ember `#E8743B`, Sandstone `#F6F1E7`, Granite `#1B1F1D`; dark background `#0E1411`, surfaces `#161D19`.
