"""Poly Haven adapter (official API v1, CC0 1.0)."""
from __future__ import annotations

from ..classify import infer_category
from ..license import provider_license
from ..model import Candidate
from .base import Adapter, http_json

API = "https://api.polyhaven.com"


class PolyHavenAdapter(Adapter):
    name = "polyhaven"
    homepage = "https://polyhaven.com/"
    license_policy = "All assets CC0 1.0; API attribution appreciated."

    def search(self, query: str, limit: int = 10) -> list[Candidate]:
        data = http_json(f"{API}/assets?t=models", self.name)
        needle = query.lower().strip()
        results: list[Candidate] = []
        license_name, license_url = provider_license(self.name)
        for asset_id, meta in data.items():
            haystack = " ".join(
                [asset_id, meta.get("name", ""), " ".join(meta.get("tags", [])),
                 " ".join(meta.get("categories", []))]
            ).lower()
            if needle and needle not in haystack:
                continue
            results.append(
                Candidate(
                    provider=self.name,
                    asset_id=asset_id,
                    title=meta.get("name", asset_id),
                    page_url=f"https://polyhaven.com/a/{asset_id}",
                    category=infer_category(meta.get("name", asset_id), meta.get("tags", [])),
                    author=", ".join(meta.get("authors", {}).keys()),
                    license_name=license_name,
                    license_url=license_url,
                    file_format="gltf",
                    metadata={
                        "polycount": meta.get("polycount"),
                        "categories": meta.get("categories", []),
                        "tags": meta.get("tags", []),
                        "max_resolution": meta.get("max_resolution"),
                    },
                )
            )
            if len(results) >= limit:
                break
        return results

    def resolve(self, asset_id: str) -> Candidate:
        info = http_json(f"{API}/info/{asset_id}", self.name)
        files = http_json(f"{API}/files/{asset_id}", self.name)
        gltf_1k = files["gltf"]["1k"]["gltf"]
        license_name, license_url = provider_license(self.name)
        return Candidate(
            provider=self.name,
            asset_id=asset_id,
            title=info.get("name", asset_id),
            page_url=f"https://polyhaven.com/a/{asset_id}",
            category=infer_category(info.get("name", asset_id), info.get("tags", [])),
            author=", ".join(info.get("authors", {}).keys()),
            license_name=license_name,
            license_url=license_url,
            download_url=gltf_1k["url"],
            file_format="gltf",
            metadata={
                "polycount": info.get("polycount"),
                "tags": info.get("tags", []),
                "categories": info.get("categories", []),
                "include": gltf_1k.get("include", {}),
                "resolution": "1k",
                "api_credit": "Assets provided by Poly Haven (CC0); metadata via api.polyhaven.com",
            },
        )
