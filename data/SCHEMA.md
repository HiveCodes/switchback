# Trail dataset schema

`data/bundle/trails.json` is the one dataset both apps ship. Android reads it from assets
(`android/core/data` adds `data/bundle` as an assets directory) and iOS bundles the same file.
The Kotlin types in `android/core/model/.../Trail.kt` and the Swift types in `ios/` mirror this shape.

```jsonc
{
  "version": 1,
  "attribution": "Trail data © OpenStreetMap contributors, ODbL. Elevation: ...",
  "trails": [
    {
      "id": "string, stable, url-safe",
      "name": "string",
      "region": "string, e.g. 'Marin Headlands, California'",
      "summary": "string, 1-3 original sentences",
      "difficulty": "easy | moderate | hard",
      "routeType": "loop | out_and_back | point_to_point",
      "lengthMeters": 0.0,
      "elevationGainMeters": 0.0,
      "minElevationMeters": 0.0,
      "maxElevationMeters": 0.0,
      "estimatedMinutes": 0,
      "trailhead": { "lat": 0.0, "lng": 0.0 },
      "path": [{ "lat": 0.0, "lng": 0.0 }],
      "elevationProfile": [{ "distanceMeters": 0.0, "elevationMeters": 0.0 }],
      "tags": ["views", "waterfall", "lake", "forest", "summit", "coast", "wildflowers", "kid-friendly", "dog-friendly"],
      "source": "OpenStreetMap relation 123456"
    }
  ]
}
```

Rules: unknown fields are ignored by both apps, so adding a field is safe; renaming or removing
one needs both apps changed in the same pull request.

Conventions of the generated dataset (see `tools/dataset/README.md`): `path` starts at the trailhead, and
for `out_and_back` trails it is the full round trip, so `lengthMeters`, `elevationGainMeters` and
`elevationProfile` cover the round trip too. `elevationProfile` ends at `lengthMeters`.
