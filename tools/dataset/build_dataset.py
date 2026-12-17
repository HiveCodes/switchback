#!/usr/bin/env python3
"""Build data/bundle/trails.json from OpenStreetMap and open elevation data.

    python3 build_dataset.py                 # all regions, writes data/bundle/trails.json
    python3 build_dataset.py --region cascades --out /tmp/cascades.json

Network responses are cached under tools/dataset/.cache/, so a second run is offline and
produces byte-identical output. See README.md for the rules behind every derived field.
"""
from __future__ import annotations

import argparse
import json
import re
import unicodedata
from pathlib import Path

import elevation
import features
import heuristics
import overpass
from geo import (Point, assemble_ways, cumulative_distances, douglas_peucker, haversine, path_length,
                 resample)
from http_cache import log
from regions import REGIONS, Region
from summary import summarize

OUTPUT = Path(__file__).resolve().parents[2] / "data" / "bundle" / "trails.json"
ATTRIBUTION = (
    "Trail data © OpenStreetMap contributors (ODbL, https://www.openstreetmap.org/copyright). "
    "Elevation: Open-Meteo Elevation API using the Copernicus DEM GLO-90 "
    "(© DLR e.V. 2010-2014 and © Airbus Defence and Space GmbH 2014-2018, provided under COPERNICUS "
    "by the European Union and ESA; free licence, https://open-meteo.com/en/licence)."
)
SIMPLIFY_M = 7.0
MIN_LENGTH_M, MAX_LENGTH_M = 2_000.0, 26_000.0
PATH_ROLES = {"", "main", "forward", "backward", "route", "hike", "trail"}
LENGTH_BUCKETS = [(0, 5_000), (5_000, 10_000), (10_000, 16_000), (16_000, 30_000)]


def slugify(text: str) -> str:
    folded = unicodedata.normalize("NFKD", text).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", "-", folded.lower()).strip("-")


def relation_path(rel: dict) -> list[Point] | None:
    ways = [[(g["lat"], g["lon"]) for g in m["geometry"]]
            for m in rel.get("members", [])
            if m["type"] == "way" and m.get("role", "") in PATH_ROLES and m.get("geometry")]
    return assemble_ways(ways)


def candidates(region: Region) -> list[dict]:
    """Cleanly assembled, plausibly sized, uniquely named routes starting inside the region, by id."""
    s, w, n, e = region.bbox
    seen: set[str] = set()
    out = []
    for rel in sorted(overpass.hiking_relations(region.bbox), key=lambda r: r["id"]):
        name = rel["tags"]["name"].strip()
        key = slugify(name)
        path = relation_path(rel)
        if not key or key in seen or path is None:
            continue
        length = path_length(path)
        if not MIN_LENGTH_M <= length <= MAX_LENGTH_M or not (s <= path[0][0] <= n and w <= path[0][1] <= e):
            continue
        seen.add(key)
        out.append({"id": rel["id"], "kind": "relation", "name": name, "tags": rel["tags"], "path": path, "length": length})
    if len(out) < region.count:
        out += footpath_candidates(region, seen)
    return out


def footpath_candidates(region: Region, seen: set[str]) -> list[dict]:
    """Named footpath ways, grouped by name and assembled, for regions with few hiking relations."""
    s, w, n, e = region.bbox
    by_name: dict[str, list[dict]] = {}
    for way in overpass.named_footpaths(region.bbox):
        by_name.setdefault(way["tags"]["name"].strip(), []).append(way)
    out = []
    for name, ways in sorted(by_name.items(), key=lambda kv: min(x["id"] for x in kv[1])):
        key = slugify(name)
        if not key or key in seen:
            continue
        ways.sort(key=lambda x: x["id"])
        path = assemble_ways([[(g["lat"], g["lon"]) for g in x["geometry"]] for x in ways])
        if path is None:
            continue
        length = path_length(path)
        if not MIN_LENGTH_M <= length <= MAX_LENGTH_M or not (s <= path[0][0] <= n and w <= path[0][1] <= e):
            continue
        seen.add(key)
        out.append({"id": ways[0]["id"], "kind": "way", "name": name, "tags": ways[0]["tags"], "path": path, "length": length})
    return out


def choose(cands: list[dict], count: int) -> list[dict]:
    """Round-robin over length buckets so the set mixes short strolls and long days, deterministically."""
    buckets = [[c for c in cands if lo <= c["length"] < hi] for lo, hi in LENGTH_BUCKETS]
    chosen: list[dict] = []
    while len(chosen) < count and any(buckets):
        for b in buckets:
            if b and len(chosen) < count:
                chosen.append(b.pop(0))
    return chosen


def orient_uphill(path: list[Point]) -> list[Point]:
    """OSM way order is arbitrary; start non-loop routes at their lower end, where trailheads usually are."""
    start, end = elevation.elevations([path[0], path[-1]])
    return path[::-1] if start > end else path


def build_trail(region: Region, cand: dict, index: features.FeatureIndex) -> dict:
    one_way = douglas_peucker(cand["path"], SIMPLIFY_M)
    if not heuristics.is_loop(one_way, path_length(one_way)):
        one_way = orient_uphill(one_way)
    length_one_way = path_length(one_way)
    samples, _ = resample(one_way, max(2, round(length_one_way / 100)))
    ends_at_feature = index.ends_at_feature(one_way[-1])
    route = heuristics.route_type(one_way, length_one_way, ends_at_feature)
    tags = index.tags(one_way, samples)

    if route == "out_and_back" and not heuristics.retraces_itself(one_way):
        path = one_way + one_way[-2::-1]      # a spur: store the round trip
        mirrored = True
    else:
        path, mirrored = one_way, False
    length = path_length(path)

    count = min(max(round(length_one_way / 100), 31 if mirrored else 60), 61 if mirrored else 120)
    points, dist = resample(one_way, count)
    elev = heuristics.smooth(elevation.elevations(points))
    if mirrored:
        dist = dist + [dist[-1] + d for d in dist[1:]]
        elev = elev + elev[-2::-1]
    gain, low, high = heuristics.elevation_stats(elev)

    trail_id = f"{slugify(cand['name'])}-{cand['id']}"
    diff = heuristics.difficulty(length, gain)
    if "easy" == diff and length <= 5_000 and gain <= 120:
        tags.append("kid-friendly")
    if cand["tags"].get("dog") in {"yes", "leashed"}:
        tags.append("dog-friendly")
    return {
        "id": trail_id,
        "name": cand["name"],
        "region": region.label,
        "summary": summarize(trail_id, region.label, route, diff, length, gain, high, tags),
        "difficulty": diff,
        "routeType": route,
        "lengthMeters": round(length, 1),
        "elevationGainMeters": round(gain, 1),
        "minElevationMeters": round(low, 1),
        "maxElevationMeters": round(high, 1),
        "estimatedMinutes": heuristics.estimated_minutes(length, gain),
        "trailhead": {"lat": round(path[0][0], 5), "lng": round(path[0][1], 5)},
        "path": [{"lat": round(p[0], 5), "lng": round(p[1], 5)} for p in path],
        "elevationProfile": [{"distanceMeters": round(d, 1), "elevationMeters": round(e, 1)} for d, e in zip(dist, elev)],
        "tags": tags,
        "source": f"OpenStreetMap {cand['kind']} {cand['id']}",
    }


def write(trails: list[dict], out: Path) -> None:
    """One trail per line: compact, diff-friendly, deterministic."""
    head = json.dumps({"version": 1, "attribution": ATTRIBUTION}, ensure_ascii=False)[:-1]
    body = ",\n".join(json.dumps(t, ensure_ascii=False, separators=(",", ":")) for t in trails)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(f'{head},"trails":[\n{body}\n]}}\n', encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--region", action="append", help="region key to build (repeatable); default all")
    parser.add_argument("--out", type=Path, default=OUTPUT)
    args = parser.parse_args()

    trails: list[dict] = []
    for region in REGIONS:
        if args.region and region.key not in args.region:
            continue
        log(f"== {region.label}")
        cands = candidates(region)
        chosen = choose(cands, region.count)
        log(f"  {len(cands)} clean candidates, keeping {len(chosen)}")
        index = features.FeatureIndex.load(region.bbox)
        trails += [build_trail(region, c, index) for c in chosen]
    write(trails, args.out)
    log(f"wrote {len(trails)} trails to {args.out} ({args.out.stat().st_size / 1e6:.2f} MB)")


if __name__ == "__main__":
    main()
