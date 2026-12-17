# Dataset builder

Builds `data/bundle/trails.json`, the trail dataset both apps ship, from OpenStreetMap (via the
public Overpass API) and open elevation data. Schema: `data/SCHEMA.md`. Licences: `data/ATTRIBUTION.md`.

## Regenerate

```sh
cd tools/dataset
python3 -m venv .venv && . .venv/bin/activate
pip install -r requirements.txt            # requests, nothing else
python3 build_dataset.py                   # rewrites ../../data/bundle/trails.json
python3 build_dataset.py --region cascades --out /tmp/one.json   # one region, elsewhere
python3 -m unittest discover -s tests      # geometry and heuristics tests
```

Every network response is cached in `.cache/` (git-ignored), so a second run is offline and
byte-identical. Delete `.cache/` to fetch fresh OpenStreetMap data (the output will then change as
the map does). A cold run takes 15 to 30 minutes because it waits politely between requests and
backs off when a server is busy. Overpass requests retry with exponential backoff and rotate
through the alternate public endpoints listed in `overpass.py`.

## Add a region

Append a `Region(key, label, (south, west, north, east))` to `regions.py` and rerun. Keep the box
to roughly 30 x 40 km: bigger boxes make slow Overpass queries. `label` is what users see in
`Trail.region`.

## How a trail is built

1. **Fetch** named `route=hiking` relations in the region box, with member geometry.
2. **Assemble** the member ways into one ordered line (`geo.assemble_ways`). Routes with gaps or
   branches, or that leave any way unused, are dropped rather than guessed at.
3. **Filter**: 2 to 26 km long, starting inside the box, one trail per name.
4. **Choose** per region by round-robin over four length bands (under 5, 5 to 10, 10 to 16, over 16 km)
   in relation-id order, so each region mixes short and long routes. Choice is deterministic.
5. **Simplify** with Douglas-Peucker at 7 m tolerance, then round to 5 decimals (about 1 m).
6. **Orient**: routes that are not loops start at their lower end (OSM way order is arbitrary).
7. **Elevation**: 60 to 120 evenly spaced points (one per 100 m) are looked up in the Open-Meteo
   Elevation API (Copernicus DEM GLO-90), smoothed with a 5-point moving average, then
   `elevationGainMeters` sums climbs larger than 3 m (hysteresis) and min/max come from the smoothed profile.

## Derived fields

| Field | Rule |
| --- | --- |
| `routeType` | `out_and_back` if the line retraces itself (first half matches the reversed second half within 40 m), or it is a **spur**: a one-way line of at most 10 km that ends within 150 m of a summit, viewpoint, waterfall or lake shore. For a spur the stored path, length, gain and profile are the **round trip**. Otherwise `loop` if start and end are within 150 m (or 5% of the length) and the route is at least 1 km; otherwise `point_to_point`. |
| `difficulty` | Effort = km + gain/100 (Naismith: 100 m of climb costs as much as 1 km flat). Under 7 easy, under 14 moderate, otherwise hard. |
| `estimatedMinutes` | Naismith (5 km/h plus 10 min per 100 m climbed) times a Tranter-style fitness factor of 1.2, rounded to 5 minutes. |
| `tags` | `summit`: a mapped peak within 100 m. `views`: a summit or a viewpoint within 100 m. `waterfall`: within 150 m. `lake`: edge of a water body with a 150 m+ diagonal within 100 m. `coast`: coastline within 250 m. `forest`: 40% or more of points inside mapped woods. `kid-friendly`: easy, up to 5 km, up to 120 m climb. `dog-friendly`: only if the relation says `dog=yes` or `leashed`. |
| `id` | `<slug of name>-<relation id>`: stable and unique. |
| `summary` | Written by `summary.py` from the facts above; no source text is copied (OSM `description` tags are not read). |
| `source` | `OpenStreetMap relation <id>`. |

Known limits: the DEM is 90 m resolution, so short steep sections are smoothed and small climbs
can read low; tags only reflect what OpenStreetMap maps; difficulty is a heuristic and does not
know about exposure or scrambling.
