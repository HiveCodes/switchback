# Switchback

An open-source trail discovery and hiking app: find trails nearby, see them on a map, read the
details and elevation profile, record your hike with GPS, and keep your favourites.
Android first (Kotlin + Jetpack Compose), with a SwiftUI iOS app.

Works offline on first run with a bundled sample dataset; no API keys needed.

> This README is being written as the app is built. See [AGENTS.md](AGENTS.md) for the layout.

## Build (Android)

```sh
git clone https://github.com/HiveCodes/switchback
cd switchback/android
./gradlew installDebug
```

## Licence

MIT, see [LICENSE](LICENSE). Trail data © OpenStreetMap contributors (ODbL).
