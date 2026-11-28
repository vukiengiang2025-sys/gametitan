#!/usr/bin/env python3
"""
TITAN: LAST PILOT — Stage 3 CC0 1.0 crate acquisition.
Downloads one Poly Haven CC0 1.0 static prop within the mobile triangle budget,
packs it into a self-contained GLB 2.0 file, validates geometry, and writes a
staging manifest. Oversized or multi-node candidates are recorded as rejected.

Sources are official Poly Haven assets (CC0 1.0 Universal). No paid or
attribution-only assets are used.
"""

from __future__ import annotations

import json
import sys
from datetime import datetime, timezone
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from build_and_validate_assets import (  # noqa: E402
    GAME_ASSETS,
    ROOT,
    download_file,
    fetch_json,
    pack_gltf_to_glb,
    validate_glb,
)

STAGE3_MODELS = [
    {
        "asset_id": "plastic_crate_02",
        "title": "Plastic Crate 02",
        "target_role": "prop_supply_crate",
        "polyhaven_url": "https://polyhaven.com/a/plastic_crate_02",
    },
]

# Rejected in this stage (documented, not integrated):
#   wooden_military_crate — 22,986 tris, exceeds the mobile prop budget.
#   wooden_crate_02       — 2 nodes, unsupported by the static GLES packer.
#   old_military_crate    — 10,476 tris, exceeds the 8k stage budget.
REJECTED_CANDIDATES = [
    {"asset_id": "wooden_military_crate", "reason": "22986 triangles > 8000 budget"},
    {"asset_id": "wooden_crate_02", "reason": "multi-node GLB, static packer requires a single root"},
    {"asset_id": "old_military_crate", "reason": "10476 triangles > 8000 budget"},
]

MAX_TRIANGLES = 8000


def main() -> None:
    raw_root = GAME_ASSETS / "raw" / "crates"
    processed_dir = GAME_ASSETS / "processed" / "props"
    manifest_path = GAME_ASSETS / "manifests" / "stage3_crate_imports.json"
    processed_dir.mkdir(parents=True, exist_ok=True)

    records = []
    for item in STAGE3_MODELS:
        asset_id = item["asset_id"]
        info = fetch_json(f"https://api.polyhaven.com/info/{asset_id}")
        files = fetch_json(f"https://api.polyhaven.com/files/{asset_id}")
        gltf_1k = files["gltf"]["1k"]["gltf"]

        raw_dir = raw_root / asset_id
        raw_gltf = download_file(gltf_1k["url"], raw_dir / Path(gltf_1k["url"]).name)
        for rel_path, file_info in gltf_1k.get("include", {}).items():
            download_file(file_info["url"], raw_dir / rel_path)

        glb_path = processed_dir / f"{asset_id}_1k.glb"
        pack_gltf_to_glb(raw_gltf, glb_path)
        validation = validate_glb(glb_path)

        if validation["triangle_count"] > MAX_TRIANGLES:
            raise ValueError(
                f"{asset_id}: {validation['triangle_count']} tris exceeds mobile budget {MAX_TRIANGLES}"
            )
        if validation["node_count"] != 1:
            raise ValueError(f"{asset_id}: expected 1 node, found {validation['node_count']}")
        if validation["material_count"] != 1:
            raise ValueError(f"{asset_id}: expected 1 material, found {validation['material_count']}")

        record = {
            "asset_id": asset_id,
            "title": item["title"],
            "type": "3d_static_prop",
            "target_role": item["target_role"],
            "author": ", ".join(info.get("authors", {}).keys()) or "Poly Haven contributor",
            "source_url": item["polyhaven_url"],
            "download_url": gltf_1k["url"],
            "license": "CC0 1.0 Universal",
            "license_url": "https://polyhaven.com/license",
            "downloaded_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
            "attribution_required": False,
            "modifications": "glTF 2.0 packed into GLB; no geometry edits",
            "raw_path": str(raw_gltf.relative_to(ROOT)),
            "processed_glb_path": str(glb_path.relative_to(ROOT)),
            "file_bytes": glb_path.stat().st_size,
            "sha256": validation["sha256"],
            "triangle_count": validation["triangle_count"],
            "vertex_count": validation["vertex_count"],
            "material_count": validation["material_count"],
            "embedded_image_count": validation["embedded_image_count"],
            "dimensions_m": validation["dimensions_m"],
            "integration_status": "STAGED",
        }
        records.append(record)
        print(
            f"OK {asset_id}: {validation['triangle_count']} tris, "
            f"{validation['vertex_count']} verts, {glb_path.stat().st_size} bytes, "
            f"{validation['dimensions_m']}"
        )

    manifest_path.write_text(
        json.dumps(
            {
                "stage": "stage3_crate_imports",
                "generated_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
                "license_policy": "CC0 1.0 only",
                "assets": records,
                "rejected_candidates": REJECTED_CANDIDATES,
            },
            indent=2,
        )
        + "\n",
        encoding="utf-8",
    )
    print(f"Manifest: {manifest_path.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
