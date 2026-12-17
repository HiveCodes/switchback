"""Plain geometry helpers: distances, simplification, resampling and way assembly.

Everything works on ``(lat, lon)`` tuples in degrees and returns metres. Nothing here
touches the network, so it is covered by ``tests/test_geo.py``.
"""
from __future__ import annotations

import math
from typing import Sequence

Point = tuple[float, float]  # (lat, lon)

EARTH_RADIUS_M = 6_371_008.8


def haversine(a: Point, b: Point) -> float:
    """Great-circle distance in metres."""
    la1, lo1, la2, lo2 = map(math.radians, (a[0], a[1], b[0], b[1]))
    h = math.sin((la2 - la1) / 2) ** 2 + math.cos(la1) * math.cos(la2) * math.sin((lo2 - lo1) / 2) ** 2
    return 2 * EARTH_RADIUS_M * math.asin(math.sqrt(h))


def path_length(path: Sequence[Point]) -> float:
    return sum(haversine(a, b) for a, b in zip(path, path[1:]))


def cumulative_distances(path: Sequence[Point]) -> list[float]:
    out = [0.0]
    for a, b in zip(path, path[1:]):
        out.append(out[-1] + haversine(a, b))
    return out


def _project(path: Sequence[Point], lat0: float) -> list[tuple[float, float]]:
    """Local equirectangular projection to metres; accurate enough for sub-100 km features."""
    k = math.cos(math.radians(lat0))
    m = math.pi / 180 * EARTH_RADIUS_M
    return [(p[1] * k * m, p[0] * m) for p in path]


def _segment_distance(p, a, b) -> float:
    dx, dy = b[0] - a[0], b[1] - a[1]
    if dx == 0 and dy == 0:
        return math.hypot(p[0] - a[0], p[1] - a[1])
    t = max(0.0, min(1.0, ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / (dx * dx + dy * dy)))
    return math.hypot(p[0] - (a[0] + t * dx), p[1] - (a[1] + t * dy))


def douglas_peucker(path: Sequence[Point], tolerance_m: float) -> list[Point]:
    """Ramer-Douglas-Peucker simplification (iterative, so long paths cannot overflow the stack)."""
    if len(path) < 3:
        return list(path)
    xy = _project(path, path[0][0])
    keep = [False] * len(path)
    keep[0] = keep[-1] = True
    stack = [(0, len(path) - 1)]
    while stack:
        lo, hi = stack.pop()
        worst, index = 0.0, -1
        for i in range(lo + 1, hi):
            d = _segment_distance(xy[i], xy[lo], xy[hi])
            if d > worst:
                worst, index = d, i
        if worst > tolerance_m:
            keep[index] = True
            stack.append((lo, index))
            stack.append((index, hi))
    return [p for p, k in zip(path, keep) if k]


def interpolate_along(path: Sequence[Point], distances: Sequence[float], target: float) -> Point:
    """Point at ``target`` metres along ``path`` (``distances`` is its cumulative distance list)."""
    if target <= 0:
        return path[0]
    if target >= distances[-1]:
        return path[-1]
    lo, hi = 0, len(distances) - 1
    while hi - lo > 1:
        mid = (lo + hi) // 2
        if distances[mid] <= target:
            lo = mid
        else:
            hi = mid
    span = distances[hi] - distances[lo]
    f = 0.0 if span == 0 else (target - distances[lo]) / span
    return (path[lo][0] + f * (path[hi][0] - path[lo][0]), path[lo][1] + f * (path[hi][1] - path[lo][1]))


def resample(path: Sequence[Point], count: int) -> tuple[list[Point], list[float]]:
    """``count`` points evenly spaced along the path, with their distance from the start."""
    dist = cumulative_distances(path)
    total = dist[-1]
    steps = [total * i / (count - 1) for i in range(count)]
    return [interpolate_along(path, dist, s) for s in steps], steps


def distance_to_polyline(p: Point, line: Sequence[Point]) -> float:
    """Shortest distance in metres from ``p`` to the polyline."""
    if len(line) == 1:
        return haversine(p, line[0])
    xy = _project(list(line) + [p], p[0])
    q = xy[-1]
    return min(_segment_distance(q, xy[i], xy[i + 1]) for i in range(len(xy) - 2))


def point_in_polygon(p: Point, ring: Sequence[Point]) -> bool:
    """Ray casting; ``ring`` may be open or closed."""
    inside = False
    n = len(ring)
    for i in range(n):
        (y1, x1), (y2, x2) = ring[i], ring[(i + 1) % n]
        if (y1 > p[0]) != (y2 > p[0]) and p[1] < (x2 - x1) * (p[0] - y1) / (y2 - y1) + x1:
            inside = not inside
    return inside


def bbox(points: Sequence[Point]) -> tuple[float, float, float, float]:
    """(south, west, north, east)."""
    lats = [p[0] for p in points]
    lons = [p[1] for p in points]
    return min(lats), min(lons), max(lats), max(lons)


def bbox_intersects(a, b, margin_deg: float = 0.0) -> bool:
    return not (a[2] + margin_deg < b[0] or b[2] + margin_deg < a[0] or a[3] + margin_deg < b[1] or b[3] + margin_deg < a[1])


def assemble_ways(ways: Sequence[Sequence[Point]], tolerance_m: float = 3.0) -> list[Point] | None:
    """Chain relation member ways into one ordered line, or ``None`` if they do not form one.

    Ways are attached greedily at either end of the growing chain (reversing them when needed).
    A route that leaves any way unused (a branching or gapped relation) is rejected rather than
    guessed at, because a wrong line is worse than a missing trail.
    """
    usable = [list(w) for w in ways if len(w) >= 2]
    if not usable:
        return None
    chain = usable[0]
    unused = usable[1:]
    progress = True
    while unused and progress:
        progress = False
        for way in list(unused):
            head, tail = chain[0], chain[-1]
            if haversine(tail, way[0]) <= tolerance_m:
                chain = chain + way[1:]
            elif haversine(tail, way[-1]) <= tolerance_m:
                chain = chain + way[-2::-1]
            elif haversine(head, way[-1]) <= tolerance_m:
                chain = way[:-1] + chain
            elif haversine(head, way[0]) <= tolerance_m:
                chain = way[:0:-1] + chain
            else:
                continue
            unused.remove(way)
            progress = True
    return chain if not unused else None
