"""Safe, resumable, size-capped downloads into the harvester inbox."""
from __future__ import annotations

import hashlib
import os
import time
import urllib.error
import urllib.request
import zipfile
from pathlib import Path, PurePosixPath

from .model import DownloadedAsset

USER_AGENT = "TitanAssetHarvester/1.0 (+https://github.com/vukiengiang2025-sys/gametitan)"


class DownloadError(RuntimeError):
    pass


class UnsafeArchive(RuntimeError):
    pass


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        while chunk := handle.read(1 << 16):
            digest.update(chunk)
    return digest.hexdigest()


def inspect_archive(path: Path) -> list[str]:
    """Reject archives with absolute paths, traversal or symlink-like entries."""
    if not zipfile.is_zipfile(path):
        raise UnsafeArchive(f"{path.name}: not a zip archive")
    with zipfile.ZipFile(path) as archive:
        for info in archive.infolist():
            name = info.filename
            pure = PurePosixPath(name)
            if name.startswith("/") or ".." in pure.parts or "\\" in name:
                raise UnsafeArchive(f"{path.name}: unsafe entry {name!r}")
            if info.external_attr >> 16 & 0o120000 == 0o120000:
                raise UnsafeArchive(f"{path.name}: symlink entry {name!r}")
        return [info.filename for info in archive.infolist()]


class Downloader:
    def __init__(self, inbox: Path, max_bytes: int = 25_000_000, min_interval_sec: float = 1.0) -> None:
        self.inbox = inbox
        self.max_bytes = max_bytes
        self.min_interval_sec = min_interval_sec
        self._last_request = 0.0
        self.inbox.mkdir(parents=True, exist_ok=True)

    def _throttle(self) -> None:
        wait = self.min_interval_sec - (time.monotonic() - self._last_request)
        if wait > 0:
            time.sleep(wait)
        self._last_request = time.monotonic()

    def download(self, url: str, filename: str, declared_size: int = 0) -> DownloadedAsset:
        if declared_size and declared_size > self.max_bytes:
            raise DownloadError(f"{filename}: declared {declared_size} bytes exceeds cap {self.max_bytes}")
        if not url.startswith(("https://", "http://")):
            raise DownloadError(f"{filename}: unsupported URL scheme")

        destination = self.inbox / filename
        if destination.exists() and destination.stat().st_size > 0:
            return DownloadedAsset(
                path=str(destination),
                sha256=sha256_file(destination),
                size=destination.stat().st_size,
                format=destination.suffix.lstrip("."),
                resumed=False,
            )

        part = destination.with_suffix(destination.suffix + ".part")
        resumed = part.exists() and part.stat().st_size > 0
        headers = {"User-Agent": USER_AGENT}
        if resumed:
            headers["Range"] = f"bytes={part.stat().st_size}-"

        self._throttle()
        request = urllib.request.Request(url, headers=headers)
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                if response.status == 200 and resumed:
                    part.unlink(missing_ok=True)  # server ignored the range request
                    resumed = False
                total = int(response.headers.get("Content-Length") or 0)
                if total and total > self.max_bytes:
                    raise DownloadError(f"{filename}: {total} bytes exceeds cap {self.max_bytes}")
                written = part.stat().st_size if part.exists() else 0
                mode = "ab" if resumed else "wb"
                with part.open(mode) as handle:
                    while chunk := response.read(1 << 16):
                        written += len(chunk)
                        if written > self.max_bytes:
                            raise DownloadError(f"{filename}: exceeded cap while streaming")
                        handle.write(chunk)
        except urllib.error.HTTPError as exc:
            raise DownloadError(f"{filename}: HTTP {exc.code}") from exc

        os.replace(part, destination)
        return DownloadedAsset(
            path=str(destination),
            sha256=sha256_file(destination),
            size=destination.stat().st_size,
            format=destination.suffix.lstrip("."),
            resumed=resumed,
        )
