"""Elevation lookups from the Open-Meteo elevation API (Copernicus DEM GLO-90), cached on disk."""
from __future__ import annotations

import time
from typing import Sequence

from geo import Point
from http_cache import cache_key, cached_json, request_json, store_json

URL = "https://api.open-meteo.com/v1/elevation"
BATCH = 100          # the API accepts at most 100 coordinates per request
PAUSE_SECONDS = 2.5  # between uncached requests, well inside the free tier


def elevations(points: Sequence[Point]) -> list[float]:
    out: list[float] = []
    for i in range(0, len(points), BATCH):
        batch = points[i:i + BATCH]
        lat = ",".join(f"{p[0]:.5f}" for p in batch)
        lon = ",".join(f"{p[1]:.5f}" for p in batch)
        key = cache_key(lat, lon)
        values = cached_json("elevation", key)
        if values is None:
            values = request_json("GET", [URL], params={"latitude": lat, "longitude": lon}, timeout=60)["elevation"]
            store_json("elevation", key, values)
            time.sleep(PAUSE_SECONDS)
        out.extend(values)
    return out
