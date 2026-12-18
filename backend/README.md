# Switchback API (optional)

A small Rust service that serves nearby, search, bounding-box and by-id queries over the same
`data/bundle/trails.json` the apps ship. **The apps never need it**: they work fully offline from
the bundled data. It exists to show a real search API and to give forks something to extend.

Crate `switchback-api`: axum, tokio, serde, and the `s2` crate for cell maths. Everything is held in
memory; there is no database.

## Run locally

```sh
cd backend
cargo run --release -- --data ../data/bundle/trails.json     # listens on 0.0.0.0:8080
```

| Flag / env | Default | Meaning |
|---|---|---|
| `--data` / `SWITCHBACK_DATA` | `../data/bundle/trails.json` | Dataset file ([schema](../data/SCHEMA.md)) |
| `--addr` / `SWITCHBACK_ADDR` | `0.0.0.0:8080` | Listen address |
| `RUST_LOG` | `info` | Log filter |

The dataset is read once at startup; restart to pick up a new file. Unknown JSON fields are ignored,
as in the apps.

## Endpoints

The full contract is [`openapi.yaml`](openapi.yaml). Errors are JSON:
`{"error":{"code":"bad_request","message":"..."}}`. CORS is open (`*`). List endpoints return
`{"count":n,"results":[...]}` of summaries (no `path`, no `elevationProfile`); add `full=true` to
include them.

```sh
curl localhost:8080/v1/health

# nearest trails within 20 km, each with distanceMeters (to the closest path point)
curl 'localhost:8080/v1/trails/nearby?lat=37.83&lng=-122.48&radius_m=20000&limit=5'

# filtered search; with lat/lng results carry the distance to the trailhead, nearest first
curl 'localhost:8080/v1/trails/search?q=lake&difficulty=easy,moderate&max_length_m=10000&max_gain_m=500&lat=37.8&lng=-122.4'
curl 'localhost:8080/v1/trails/search?route_type=loop&tags=views&sort=length'

# trails with a point inside a box (min_lng > max_lng crosses the antimeridian)
curl 'localhost:8080/v1/trails/bbox?min_lat=37.7&min_lng=-122.6&max_lat=37.9&max_lng=-122.3'

# one trail with path and elevation profile
curl localhost:8080/v1/trails/placeholder-0
```

`search` mirrors the Android `TrailFilter` / `TrailSearch`: `q` is a case-insensitive substring of
name, region or a tag; `difficulty` and `route_type` take comma-separated sets; the length and gain
bounds are inclusive; `tags` (comma-separated) must all be present; `radius_m` applies to the
trailhead distance. `sort` is `relevance` (default), `distance`, `length`, `elevation_gain` or `name`.

## How the S2 index works

Design credit: [`jamra/s2db`](https://github.com/jamra/s2db). This service uses the same idea,
with original code in `src/index.rs`:

1. Each indexed point becomes a key `leaf_cell_id || point_index` (a `(u64, u32)` pair) in one sorted
   `Vec`. That is the in-memory equivalent of s2db's RocksDB key space.
2. A region query (a rectangle, or the bounding box of a radius) is turned into an S2 **covering**
   of at most 16 cells, no finer than level 16.
3. Covering cells become leaf-id intervals (`range_min..=range_max`), and intervals separated by
   only a few cells are **merged** so there are fewer seeks.
4. Each interval is a **range scan**: a binary search for the start, then a linear walk.
5. An **exact filter** (rectangle test or haversine) removes the false positives from the cover.

What is indexed: each trailhead, plus path points thinned so no two kept points of one trail are
closer than 25 m. Queries widen their area by 25 m and then measure against the trail's *full* path,
so `nearby` distances are to the true closest path point and `bbox` is exact; the thinning only
shrinks the index. `search` scans all trails (it is tiny next to the path data) and does not use the
index. `src/index.rs` tests radius, rectangle, antimeridian and polar queries against brute force on
random points.

### s2db dependency decision

**The `s2db-engine` crate is not a dependency.** After reading s2db's `README.md`, `CONTRACT.md` and
`crates/engine`, we chose the open `s2` crate (Apache-2.0, the same one s2db uses) plus a small
index of our own, because:

- When this was built, s2db had no licence file, so its code could not be copied. It has since
  been released under the MIT licence (Copyright (c) 2026 Jacob Amrany). Switchback still contains
  no s2db code; anything reused from it later must keep that copyright notice with the copied code.
- `s2db-engine` is a RocksDB store: it needs a C++ toolchain and libclang (`bindgen-runtime`) and
  builds for many minutes, which is a poor first experience for forkers. This dataset is a few
  thousand trails and fits in memory.
- Its API is built around generic datasets, ingest and Arrow output; trails need exact
  "closest path point" semantics and a plain JSON API.

If a lighter s2db build becomes useful, swapping `SpatialIndex` for it is local to
`src/index.rs`: the rest of the service only calls `within_rect` and `within_radius`.

## Tests and checks

```sh
cd backend
cargo fmt --check
cargo clippy --all-targets -- -D warnings
cargo test        # index vs brute force, filters, and router tests on data/bundle/trails.json
```

### CI job to add

Pushes to `.github/workflows` are not possible from this change, so here is the job to add to a
workflow (pin actions by full commit SHA, as `AGENTS.md` requires):

```yaml
backend:
  runs-on: ubuntu-latest
  defaults: { run: { working-directory: backend } }
  steps:
    - uses: actions/checkout@<sha>        # pin by SHA
    - uses: dtolnay/rust-toolchain@<sha>  # stable, with components: rustfmt, clippy
    - run: cargo fmt --check
    - run: cargo clippy --all-targets --locked -- -D warnings
    - run: cargo test --locked
```

Run it on pull requests that touch `backend/**` or `data/bundle/**` (the router tests read the dataset).

## Deploy

Build from the **repository root** so the dataset is in the Docker context:

```sh
docker build -f backend/Dockerfile -t switchback-api .
docker run --rm -p 8080:8080 switchback-api
```

The image is multi-stage (Rust builder, `debian:bookworm-slim` runtime, non-root user) and bakes in
`data/bundle/trails.json`; mount another file and set `SWITCHBACK_DATA` to override. It needs no
secrets and no volume, and it is stateless, so run as many replicas as you like.
Note: the Dockerfile has not been built in the environment where it was written (no Docker there).
Base images are tagged, not digest-pinned; pin digests for production.

Suggested hosting is `switchback.hivecodes.app` (any container host works). This repository does not
deploy it. Put TLS in front, and add rate limiting at the proxy if it is public.

## Using it from an app later

Nothing in the apps calls this service today. A good follow-up is a `RemoteTrailRepository` in
Android's `core:data` that implements the existing repository interfaces over `nearby` and `search`
and **falls back to the bundled data** on any network error or timeout, so offline behaviour never
changes. The base URL would be an optional setting (documented in `docs/CONFIG.md`), empty by default.
The JSON is the `data/SCHEMA.md` shape, so the existing Kotlin and Swift decoders work unchanged; the
only addition is the `distanceMeters` field on list results.

## Extending it

Ideas: reload the dataset on `SIGHUP`; add a `tags` facet endpoint; paginate with an offset; index
`search` when `radius_m` is given; serve GeoJSON.
