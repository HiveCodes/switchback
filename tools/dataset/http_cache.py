"""Tiny disk cache plus polite retrying HTTP, shared by the Overpass and elevation clients."""
from __future__ import annotations

import hashlib
import json
import sys
import time
from pathlib import Path

import requests

CACHE_DIR = Path(__file__).parent / ".cache"
USER_AGENT = "switchback-dataset/1.0 (+https://github.com/HiveCodes/switchback)"
RETRY_STATUS = {429, 500, 502, 503, 504}


def cache_key(*parts: str) -> str:
    return hashlib.sha256("\n".join(parts).encode()).hexdigest()[:24]


def cached_json(namespace: str, key: str):
    path = CACHE_DIR / namespace / f"{key}.json"
    return json.loads(path.read_text()) if path.exists() else None


def store_json(namespace: str, key: str, value) -> None:
    path = CACHE_DIR / namespace / f"{key}.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, separators=(",", ":")))


def log(message: str) -> None:
    print(message, file=sys.stderr, flush=True)


def backoff_seconds(attempt: int, base: float = 5.0, cap: float = 120.0) -> float:
    return min(cap, base * 2 ** attempt)


def request_json(method: str, urls: list[str], *, attempts: int = 6, timeout: float = 240, **kwargs):
    """Send the request to each URL in turn, backing off between rounds, until one returns JSON.

    ``urls`` are alternates for the same service (public Overpass mirrors).
    """
    last_error = "no attempt"
    for attempt in range(attempts):
        for url in urls:
            try:
                resp = requests.request(method, url, headers={"User-Agent": USER_AGENT}, timeout=timeout, **kwargs)
                if resp.status_code in RETRY_STATUS:
                    last_error = f"{url}: HTTP {resp.status_code}"
                    continue
                resp.raise_for_status()
                data = resp.json()
                if isinstance(data, dict) and "runtime error" in str(data.get("remark", "")):
                    last_error = f"{url}: {data['remark']}"
                    continue
                return data
            except (requests.RequestException, ValueError) as e:
                last_error = f"{url}: {e}"
        wait = backoff_seconds(attempt)
        log(f"  request failed ({last_error}); retrying in {wait:.0f}s")
        time.sleep(wait)
    raise RuntimeError(f"giving up after {attempts} rounds: {last_error}")
