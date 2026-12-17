"""Derived trail fields: route type, difficulty, time estimate, elevation statistics.

The rules are documented in README.md; keep the two in step.
"""
from __future__ import annotations

from typing import Sequence

from geo import Point, haversine, resample

LOOP_CLOSE_M = 150.0        # start and end this close (or closer) make a loop ...
LOOP_CLOSE_FRACTION = 0.05  # ... as does a gap below this fraction of the length
RETRACE_MEAN_M = 40.0       # first half vs reversed second half closer than this: already out-and-back
SPUR_MAX_M = 10_000.0       # a one-way line up to this long that ends at a feature is a spur

EASY_MAX_EFFORT = 7.0
MODERATE_MAX_EFFORT = 14.0
TRANTER_FACTOR = 1.2
ELEVATION_NOISE_M = 3.0


def is_loop(path: Sequence[Point], length_m: float) -> bool:
    gap = haversine(path[0], path[-1])
    return length_m >= 1000 and (gap <= LOOP_CLOSE_M or gap <= LOOP_CLOSE_FRACTION * length_m)


def retraces_itself(path: Sequence[Point]) -> bool:
    """True when the second half of the line runs back over the first half."""
    pts, _ = resample(path, 21)
    pairs = zip(pts[:10], reversed(pts[11:]))
    return sum(haversine(a, b) for a, b in pairs) / 10 <= RETRACE_MEAN_M


def route_type(path: Sequence[Point], length_m: float, ends_at_feature: bool) -> str:
    """``loop``, ``out_and_back`` or ``point_to_point``.

    * out_and_back: the line retraces itself, or it is a spur: no longer than ``SPUR_MAX_M`` and
      ending at a summit, viewpoint, waterfall or lake. For a spur the builder stores the round trip.
    * loop: start and end coincide (see ``is_loop``).
    * point_to_point: everything else.
    """
    if retraces_itself(path):
        return "out_and_back"  # checked first: a there-and-back also ends where it started
    if is_loop(path, length_m):
        return "loop"
    if length_m <= SPUR_MAX_M and ends_at_feature:
        return "out_and_back"
    return "point_to_point"


def effort_score(length_m: float, gain_m: float) -> float:
    """Naismith-style effort in 'flat kilometre equivalents': each 100 m of climb costs 1 km."""
    return length_m / 1000 + gain_m / 100


def difficulty(length_m: float, gain_m: float) -> str:
    e = effort_score(length_m, gain_m)
    if e < EASY_MAX_EFFORT:
        return "easy"
    return "moderate" if e < MODERATE_MAX_EFFORT else "hard"


def estimated_minutes(length_m: float, gain_m: float) -> int:
    """Naismith's rule (5 km/h plus 10 min per 100 m climbed) scaled by a Tranter fitness factor, to 5 min."""
    naismith = length_m / 1000 / 5 * 60 + gain_m / 100 * 10
    return int(round(naismith * TRANTER_FACTOR / 5)) * 5


def smooth(values: Sequence[float], window: int = 5) -> list[float]:
    """Centred moving average that shrinks at the ends; first and last values stay exact."""
    half = window // 2
    out = []
    for i in range(len(values)):
        k = min(half, i, len(values) - 1 - i)
        seg = values[i - k:i + k + 1]
        out.append(sum(seg) / len(seg))
    return out


def elevation_stats(elevations: Sequence[float], noise_m: float = ELEVATION_NOISE_M) -> tuple[float, float, float]:
    """(gain, min, max). Gain only counts climbs once they exceed ``noise_m`` from the last turning point."""
    # Hysteresis: a climb or descent only registers once it exceeds the noise threshold.
    gain = 0.0
    low = elevations[0]
    peak = elevations[0]
    climbing = False
    for e in elevations[1:]:
        if climbing:
            if e > peak:
                peak = e
            elif peak - e >= noise_m:
                gain += peak - low
                climbing = False
                low = e
        else:
            if e < low:
                low = e
            elif e - low >= noise_m:
                climbing = True
                peak = e
    if climbing:
        gain += peak - low
    return gain, min(elevations), max(elevations)
