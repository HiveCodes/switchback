# Configuration

Switchback needs no configuration to run. You do not need an API key to build, run or test the
Android app, and it works offline on first run with the bundled dataset.

## Local config: `android/secrets.properties`

If you ever need a local, optional setting such as a key, put it in `android/secrets.properties`.
That file is git-ignored, so it stays on your machine. Never commit it.

There are no settings in this file today.

## Map tiles

Maps use [OpenFreeMap](https://openfreemap.org), which is keyless. The map must show this
attribution wherever it appears:

> © OpenFreeMap © OpenMapTiles © OpenStreetMap contributors

## Backend URL (future)

The apps work without a server. An optional backend, for nearby and search queries, may come
later. When it does, its base URL will be configurable here. Until then, nothing reads a URL.

## Map style (future)

Switchback uses MapLibre. Pointing the app at a different MapLibre style, for example a self-hosted
one, is a possible future option. It is not configurable yet.
