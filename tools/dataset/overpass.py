"""Overpass API client for hiking relations and the nearby features used for tags."""
from __future__ import annotations

import time

from http_cache import cache_key, cached_json, log, request_json, store_json

ENDPOINTS = [
    "https://overpass-api.de/api/interpreter",
    "https://overpass.private.coffee/api/interpreter",
    "https://overpass.kumi.systems/api/interpreter",
]
PAUSE_SECONDS = 3.0  # between uncached queries, out of courtesy to the public servers


def run_query(query: str) -> dict:
    """Run an Overpass QL query, using the disk cache when the identical query was answered before."""
    key = cache_key(query)
    hit = cached_json("overpass", key)
    if hit is not None:
        return hit
    log(f"overpass: {query.splitlines()[-2][:90]}")
    data = request_json("POST", ENDPOINTS, data={"data": query})
    store_json("overpass", key, data)
    time.sleep(PAUSE_SECONDS)
    return data


def _bbox(b) -> str:
    return ",".join(f"{v:.4f}" for v in b)


def hiking_relations(bbox) -> list[dict]:
    """Named ``route=hiking`` relations in the box, with member way geometry."""
    q = f'[out:json][timeout:180];\nrelation["route"="hiking"]["name"]({_bbox(bbox)});\nout geom;'
    return run_query(q)["elements"]


def point_features(bbox) -> list[dict]:
    """Peaks, viewpoints and waterfalls as nodes."""
    b = _bbox(bbox)
    q = (f'[out:json][timeout:180];\n(node["natural"="peak"]({b});node["tourism"="viewpoint"]({b});'
         f'node["waterway"="waterfall"]({b}););\nout;')
    return run_query(q)["elements"]


def area_features(bbox, selector: str) -> list[dict]:
    """Ways matching ``selector`` (e.g. ``["natural"="water"]``) with geometry."""
    q = f'[out:json][timeout:180];\nway{selector}({_bbox(bbox)});\nout geom;'
    return run_query(q)["elements"]


def named_footpaths(bbox) -> list[dict]:
    """Named paths and footways with geometry: the fallback where few hiking relations are mapped."""
    q = (f'[out:json][timeout:180];\nway["highway"~"^(path|footway)$"]["name"]["foot"!="no"]'
         f'["access"!~"^(private|no)$"]({_bbox(bbox)});\nout geom;')
    return run_query(q)["elements"]
