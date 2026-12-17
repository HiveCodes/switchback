"""Nearby map features used to derive tags (summit, views, lake, waterfall, coast, forest)."""
from __future__ import annotations

from dataclasses import dataclass, field

import overpass
from geo import Point, bbox, bbox_intersects, distance_to_polyline, haversine, point_in_polygon

NODE_NEAR_M = 100.0
WATERFALL_NEAR_M = 150.0
LAKE_NEAR_M = 100.0
COAST_NEAR_M = 250.0
FOREST_FRACTION = 0.4
MIN_LAKE_DIAGONAL_M = 150.0  # ignores ponds and fountains
END_FEATURE_M = 150.0


@dataclass
class Area:
    ring: list[Point]
    box: tuple[float, float, float, float]


def _areas(elements) -> list[Area]:
    out = []
    for el in elements:
        ring = [(g["lat"], g["lon"]) for g in el.get("geometry", [])]
        if len(ring) >= 3:
            out.append(Area(ring, bbox(ring)))
    return out


@dataclass
class FeatureIndex:
    peaks: list[Point] = field(default_factory=list)
    viewpoints: list[Point] = field(default_factory=list)
    waterfalls: list[Point] = field(default_factory=list)
    lakes: list[Area] = field(default_factory=list)
    coast: list[Area] = field(default_factory=list)
    woods: list[Area] = field(default_factory=list)

    @classmethod
    def load(cls, region_bbox) -> "FeatureIndex":
        idx = cls()
        for el in overpass.point_features(region_bbox):
            p = (el["lat"], el["lon"])
            t = el.get("tags", {})
            if t.get("natural") == "peak":
                idx.peaks.append(p)
            elif t.get("tourism") == "viewpoint":
                idx.viewpoints.append(p)
            elif t.get("waterway") == "waterfall":
                idx.waterfalls.append(p)
        idx.lakes = [a for a in _areas(overpass.area_features(region_bbox, '["natural"="water"]'))
                     if haversine(a.box[:2], a.box[2:]) >= MIN_LAKE_DIAGONAL_M]
        idx.coast = _areas(overpass.area_features(region_bbox, '["natural"="coastline"]'))
        idx.woods = (_areas(overpass.area_features(region_bbox, '["natural"="wood"]'))
                     + _areas(overpass.area_features(region_bbox, '["landuse"="forest"]')))
        return idx

    def ends_at_feature(self, end: Point) -> bool:
        """True if a summit, viewpoint, waterfall or lake shore is within reach of the route's end."""
        points = self.peaks + self.viewpoints + self.waterfalls
        if any(haversine(end, p) <= END_FEATURE_M for p in points):
            return True
        return any(distance_to_polyline(end, a.ring) <= END_FEATURE_M for a in self._near(self.lakes, [end], END_FEATURE_M))

    @staticmethod
    def _near(areas: list[Area], path: list[Point], margin_m: float) -> list[Area]:
        box = bbox(path)
        margin = margin_m / 111_000 * 1.5
        return [a for a in areas if bbox_intersects(a.box, box, margin)]

    def tags(self, path: list[Point], samples: list[Point]) -> list[str]:
        """Feature tags for a route; ``samples`` are points spaced roughly 100 m along it."""
        tags = []
        box = bbox(path)
        margin = 0.003

        def near_any(points: list[Point], limit: float) -> bool:
            return any(bbox_intersects((p[0], p[1], p[0], p[1]), box, margin)
                       and distance_to_polyline(p, path) <= limit for p in points)

        summit = near_any(self.peaks, NODE_NEAR_M)
        if summit:
            tags.append("summit")
        if summit or near_any(self.viewpoints, NODE_NEAR_M):
            tags.append("views")
        if near_any(self.waterfalls, WATERFALL_NEAR_M):
            tags.append("waterfall")
        if any(min(distance_to_polyline(s, a.ring) for s in samples) <= LAKE_NEAR_M
               for a in self._near(self.lakes, path, LAKE_NEAR_M)):
            tags.append("lake")
        if any(min(distance_to_polyline(s, a.ring) for s in samples) <= COAST_NEAR_M
               for a in self._near(self.coast, path, COAST_NEAR_M)):
            tags.append("coast")
        woods = self._near(self.woods, path, 0)
        inside = sum(1 for s in samples if any(point_in_polygon(s, a.ring) for a in woods if bbox_intersects(a.box, (s[0], s[1], s[0], s[1]))))
        if samples and inside / len(samples) >= FOREST_FRACTION:
            tags.append("forest")
        return tags
