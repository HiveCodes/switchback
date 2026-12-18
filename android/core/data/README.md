# core:data

Repository interfaces (`Repositories.kt`), the bundled-data implementation and the search behind it.

## Search

`BundledTrailRepository` loads `trails.json` from assets once, builds a spatial index and
bounding boxes, and answers everything from memory.

### Nearby: an S2 cell index

The idea comes from the `jamra/s2db` engine, which stores objects under the key
`cell_id ‖ object_id` in a sorted store so that a region query turns into a few range scans.
This is a small in-memory version of that idea. **No code was copied from s2db.** (s2db is now MIT-licensed, © 2026 Jacob Amrany; reused code would need to keep that notice.)

* **Build** (`TrailSpatialIndex`): each trail's trailhead and path are densified to at most 250 m
  between points. Every point becomes `(S2 cell id at level 13, trail index)`, level 13 cells being
  about a kilometre wide. The pairs sit in two parallel arrays sorted by cell id.
* **Query**: cover the circle (centre, radius + 250 m) with S2 cells, merge them into id ranges,
  binary-search each range in the array, collect the trail indices, de-duplicate, then keep the
  trails whose line really comes within the radius (distance to the nearest point of the path).
  The covering is conservative, so the exact filter is what decides, and the result equals a scan
  of every trail. A test checks that on random data and on the real dataset.
* `TrailFilter.near` without a radius skips the index and measures every trail.
* A result's `distanceMeters` is the distance to the nearest point of the trail, not to the trailhead.

### S2 implementation

`s2/S2.kt` holds the few S2 operations needed: point to leaf cell id, parent at a level, id
ranges, and a cap covering. I wrote it instead of using `com.google.geometry:s2-geometry`
(Apache-2.0) because that library depends on Guava, which adds several megabytes of dex to an app
that needs a few hundred lines of geometry. The library is a **test-only dependency**: `S2Test`
checks our cell ids, parents and ranges against it on 20,000 random points.

### Text: relevance ranking

`TextRelevance` ignores case and accents and requires every query word to match. A word scores by
the best place it matches: name prefix, then a word of the name, then elsewhere in the name, then
the region, then a tag. A query that is a prefix of the whole name gets a bonus. With
`TrailSort.RELEVANCE` results sort by score, then distance (when `near` is set), then name.

### Map viewport

`TrailRepository.trailsInBounds(sw, ne)` returns the trails whose bounding box overlaps the
viewport.

## Tests

`./gradlew :core:data:testDebugUnitTest`. `BundledDatasetTest` (Robolectric) validates the real
`trails.json` and times nearby queries.
