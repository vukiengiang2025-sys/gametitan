"""ambientCG adapter (official API v3, CC0 1.0)."""
from __future__ import annotations

from urllib.parse import quote

from ..classify import infer_category
from ..license import provider_license
from ..model import Candidate
from .base import Adapter, http_json

API = "https://ambientcg.com/api/v3"
INCLUDE = "title,tags,downloads,previewImage"


def _pick_download(downloads: list[dict]) -> dict | None:
    if not downloads:
        return None
    preferred = [d for d in downloads if d.get("attributes") == "1K-JPG"]
    return preferred[0] if preferred else downloads[0]


class AmbientCgAdapter(Adapter):
    name = "ambientcg"
    homepage = "https://ambientcg.com/"
    license_policy = "All assets CC0 1.0."

    def search(self, query: str, limit: int = 10) -> list[Candidate]:
        url = f"{API}/assets?q={quote(query)}&limit={limit}&include={INCLUDE}"
        data = http_json(url, self.name)
        license_name, license_url = provider_license(self.name)
        results: list[Candidate] = []
        for meta in data.get("assets", []):
            download = _pick_download(meta.get("downloads", []))
            if download is None:
                continue
            results.append(
                Candidate(
                    provider=self.name,
                    asset_id=meta["id"],
                    title=meta.get("title") or meta["id"],
                    page_url=f"https://ambientcg.com/view?id={meta['id']}",
                    category=infer_category(meta.get("title", ""), meta.get("tags", []), "pbr material"),
                    author="ambientCG contributors",
                    license_name=license_name,
                    license_url=license_url,
                    download_url=download["url"],
                    file_size=int(download.get("size") or 0),
                    file_format=str(download.get("extension") or "zip"),
                    metadata={
                        "tags": meta.get("tags", []),
                        "attributes": download.get("attributes"),
                        "preview_image": meta.get("previewImage"),
                    },
                )
            )
        return results

    def resolve(self, asset_id: str) -> Candidate:
        results = self.search(asset_id, limit=5)
        for candidate in results:
            if candidate.asset_id.lower() == asset_id.lower():
                return candidate
        if results:
            return results[0]
        raise LookupError(f"ambientCG asset not found: {asset_id}")
