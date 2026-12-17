"""Regions the dataset covers. To add one, append an entry (see README.md)."""
from __future__ import annotations

from dataclasses import dataclass


@dataclass(frozen=True)
class Region:
    key: str
    label: str                                  # shown to users as Trail.region
    bbox: tuple[float, float, float, float]     # south, west, north, east
    count: int = 10                             # trails to keep


REGIONS = [
    Region("bay-area", "Marin and the Bay Area, California", (37.72, -122.65, 38.10, -122.15)),
    Region("front-range", "Colorado Front Range, Colorado", (39.85, -105.75, 40.35, -105.25)),
    Region("lake-district", "Lake District, England", (54.35, -3.35, 54.65, -2.85)),
    Region("bernese-oberland", "Bernese Oberland, Switzerland", (46.50, 7.70, 46.75, 8.20)),
    Region("blue-mountains", "Blue Mountains, New South Wales", (-33.80, 150.20, -33.60, 150.45)),
    Region("cascades", "Cascades near Seattle, Washington", (47.35, -121.85, 47.70, -121.35)),
]
