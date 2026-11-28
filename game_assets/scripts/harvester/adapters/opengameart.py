"""OpenGameArt adapter.

OpenGameArt has no official JSON API, so this adapter reads the public search and
asset pages at one request per second, only to extract metadata and the official
download links. It never submits forms, logs in or downloads whole collections.
"""
from __future__ import annotations

import re
from urllib.parse import quote_plus

from ..classify import infer_category
from ..license import classify_license
from ..model import Candidate
from .base import Adapter, http_get

BASE = "https://opengameart.org"
ART_TYPES = {"2d": "9", "3d": "10", "sound": "13", "music": "12"}
CC0_LICENSE_TID = "4"

_FILE_RE = re.compile(r"https://opengameart\.org/sites/default/files/[^\"'<> ]+\.(?:zip|ogg|wav|glb|gltf|blend|fbx|obj|png|jpg)")
_TITLE_RE = re.compile(r"<title>([^<]+?)(?:\s*\|\s*OpenGameArt\.org)?</title>", re.I)
_AUTHOR_RE = re.compile(r"/users/([A-Za-z0-9_-]+)")
_LICENSE_RE = re.compile(r"<div class='license-name'>([^<]+)</div>", re.I)
_LINK_RE = re.compile(r'href="(/content/[^"#?]+)"[^>]*>([^<]{3,120})<', re.I)


class OpenGameArtAdapter(Adapter):
    name = "opengameart"
    homepage = "https://opengameart.org/"
    license_policy = "Per-asset license; CC0 filter applied by default."

    def search(self, query: str, limit: int = 10, art_type: str = "3d") -> list[Candidate]:
        type_id = ART_TYPES.get(art_type, "")
        url = (
            f"{BASE}/art-search-advanced?keys={quote_plus(query)}"
            f"&field_art_type_tid%5B%5D={type_id}"
            f"&field_art_licenses_tid%5B%5D={CC0_LICENSE_TID}"
        )
        html = http_get(url, self.name).decode("utf-8", errors="replace")
        results: list[Candidate] = []
        seen: set[str] = set()
        for href, title in _LINK_RE.findall(html):
            if href in seen or href.endswith("/faq"):
                continue
            seen.add(href)
            results.append(
                Candidate(
                    provider=self.name,
                    asset_id=href.rsplit("/", 1)[-1],
                    title=title.strip(),
                    page_url=f"{BASE}{href}",
                    category=infer_category(title, [art_type]),
                    license_name="CC0 1.0",
                    license_url="https://creativecommons.org/publicdomain/zero/1.0/",
                )
            )
            if len(results) >= limit:
                break
        return results

    def resolve(self, asset_id: str) -> Candidate:
        url = asset_id if asset_id.startswith("http") else f"{BASE}/content/{asset_id}"
        html = http_get(url, self.name).decode("utf-8", errors="replace")

        title_match = _TITLE_RE.search(html)
        title = title_match.group(1).strip() if title_match else asset_id
        license_match = _LICENSE_RE.search(html)
        license_text = license_match.group(1).strip() if license_match else ""
        verdict = classify_license(license_text, self.name)

        files = [f for f in dict.fromkeys(_FILE_RE.findall(html)) if not f.endswith(".png")]
        archives = [f for f in files if f.endswith(".zip")]
        download_url = archives[0] if archives else (files[0] if files else "")
        authors = [a for a in _AUTHOR_RE.findall(html) if a not in {"admin"}]

        return Candidate(
            provider=self.name,
            asset_id=asset_id.rsplit("/", 1)[-1],
            title=title,
            page_url=url,
            category=infer_category(title),
            author=authors[0] if authors else "",
            license_name=license_text or "unknown",
            license_url="https://creativecommons.org/publicdomain/zero/1.0/",
            download_url=download_url,
            file_format=download_url.rsplit(".", 1)[-1] if download_url else "",
            metadata={"license_verdict": verdict.level, "candidate_files": files[:10]},
        )
