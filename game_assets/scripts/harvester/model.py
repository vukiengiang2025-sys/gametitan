"""Shared data types for the TITAN asset harvester."""
from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any

LICENSE_GREEN = "GREEN"
LICENSE_YELLOW = "YELLOW"
LICENSE_RED = "RED"

FREE_LICENSE_NAMES = {
    "CC0 1.0 Universal (Public Domain Dedication)",
    "CC0 1.0",
    "Public Domain",
}


@dataclass
class Candidate:
    """A provider-neutral search result or resolved download target."""

    provider: str
    asset_id: str
    title: str
    page_url: str
    category: str = "unknown"
    author: str = ""
    license_name: str = ""
    license_url: str = ""
    download_url: str = ""
    file_size: int = 0
    file_format: str = ""
    metadata: dict[str, Any] = field(default_factory=dict)

    def identity(self) -> str:
        return f"{self.provider}:{self.asset_id}"

    def to_dict(self) -> dict[str, Any]:
        return {
            "provider": self.provider,
            "asset_id": self.asset_id,
            "title": self.title,
            "page_url": self.page_url,
            "category": self.category,
            "author": self.author,
            "license_name": self.license_name,
            "license_url": self.license_url,
            "download_url": self.download_url,
            "file_size": self.file_size,
            "file_format": self.file_format,
            "metadata": self.metadata,
        }


@dataclass
class DownloadedAsset:
    path: str
    sha256: str
    size: int
    format: str
    resumed: bool = False


@dataclass
class LicenseVerdict:
    level: str
    reason: str
    normalized: str = ""
