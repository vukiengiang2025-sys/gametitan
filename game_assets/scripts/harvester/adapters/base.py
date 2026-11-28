"""HTTP helpers shared by provider adapters."""
from __future__ import annotations

import json
import time
import urllib.request
from typing import Any

USER_AGENT = "TitanAssetHarvester/1.0 (+https://github.com/vukiengiang2025-sys/gametitan)"
_last_call: dict[str, float] = {}


def throttle(provider: str, min_interval: float = 1.0) -> None:
    wait = min_interval - (time.monotonic() - _last_call.get(provider, 0.0))
    if wait > 0:
        time.sleep(wait)
    _last_call[provider] = time.monotonic()


def http_get(url: str, provider: str = "", timeout: int = 30) -> bytes:
    throttle(provider or url)
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return response.read()


def http_json(url: str, provider: str = "") -> Any:
    return json.loads(http_get(url, provider).decode("utf-8"))


class Adapter:
    name = "base"
    homepage = ""
    license_policy = ""

    def search(self, query: str, limit: int = 10) -> list:
        raise NotImplementedError

    def resolve(self, asset_id: str):
        raise NotImplementedError
