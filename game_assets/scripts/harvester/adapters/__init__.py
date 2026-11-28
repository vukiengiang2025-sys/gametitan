"""Provider registry for the asset harvester."""
from __future__ import annotations

from ..license import BLOCKED_PROVIDERS
from .ambientcg import AmbientCgAdapter
from .opengameart import OpenGameArtAdapter
from .polyhaven import PolyHavenAdapter

ADAPTERS = {
    adapter.name: adapter
    for adapter in (PolyHavenAdapter(), AmbientCgAdapter(), OpenGameArtAdapter())
}


def provider_status() -> list[dict[str, str]]:
    rows = [
        {
            "provider": adapter.name,
            "status": "ENABLED",
            "homepage": adapter.homepage,
            "license_policy": adapter.license_policy,
        }
        for adapter in ADAPTERS.values()
    ]
    rows += [
        {"provider": name, "status": "DISABLED", "homepage": "", "license_policy": reason}
        for name, reason in BLOCKED_PROVIDERS.items()
    ]
    return sorted(rows, key=lambda row: row["provider"])
