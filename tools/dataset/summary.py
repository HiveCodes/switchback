"""Original, template-based trail summaries written from the facts (never copied from sources)."""
from __future__ import annotations

import zlib

ROUTE_PHRASE = {
    "loop": ["circuit", "loop", "round trip that finishes where it starts"],
    "out_and_back": ["out-and-back walk", "there-and-back route", "return route along one line"],
    "point_to_point": ["one-way route", "linear route", "point-to-point walk"],
}
FEATURE_PHRASE = {
    "summit": "a summit",
    "views": "wide views",
    "waterfall": "a waterfall",
    "lake": "a lake",
    "coast": "the coast",
    "forest": "stretches of woodland",
}
CHARACTER = {
    "easy": ["Gentle underfoot and easy to fit into a morning.", "An unhurried outing that suits most walkers."],
    "moderate": ["A steady day out that rewards some fitness.", "Expect sustained climbing and a few steeper pitches."],
    "hard": ["A demanding day that calls for strong legs, food and water.", "Long and steep enough to plan around daylight and weather."],
}


def _pick(options: list[str], seed: str, salt: int) -> str:
    return options[(zlib.crc32(seed.encode()) >> salt) % len(options)]


def join_words(items: list[str]) -> str:
    return items[0] if len(items) == 1 else ", ".join(items[:-1]) + " and " + items[-1]


def summarize(trail_id: str, region: str, route_type: str, difficulty: str, length_m: float,
              gain_m: float, max_m: float, tags: list[str]) -> str:
    km = f"{length_m / 1000:.1f}".rstrip("0").rstrip(".")
    shape = _pick(ROUTE_PHRASE[route_type], trail_id, 0)
    first = f"A {km} km {shape} in {region.split(',')[0]}, climbing {round(gain_m)} m to a high point of {round(max_m)} m."
    features = [FEATURE_PHRASE[t] for t in tags if t in FEATURE_PHRASE]
    if features:
        first = first[:-1] + f", passing {join_words(features)}."
    return f"{first} {_pick(CHARACTER[difficulty], trail_id, 3)}"
