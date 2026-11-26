#!/usr/bin/env python3
"""
TITAN: LAST PILOT — Stage 2 CC0 1.0 Battlefield & Environment Asset Pack Acquisition.
Downloads lightweight, mobile-budgeted (< 8k tris) Poly Haven glTF props &
ambientCG Asphalt012 PBR textures into game_assets/ Universal Library.
"""

from __future__ import annotations

import json
import sys
import zipfile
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
    sha256_file,
    validate_glb,
)

ENV_POLYHAVEN_MODELS = [
    {
        "id": "Barrel_02",
        "title": "Industrial Corrugated Fuel Drum 02",
        "target_role": "env_battlefield_cover_drum",
        "polyhaven_url": "https://polyhaven.com/a/Barrel_02",
    },
    {
        "id": "steel_frame_shelves_01",
        "title": "Industrial Steel Rack Shelves 01",
        "target_role": "env_hangar_industrial_rack",
        "polyhaven_url": "https://polyhaven.com/a/steel_frame_shelves_01",
    },
    {
        "id": "utility_box_02",
        "title": "Urban Street Utility Cabinet 02",
        "target_role": "env_city_street_cabinet",
        "polyhaven_url": "https://polyhaven.com/a/utility_box_02",
    },
]

ENV_AMBIENTCG_MATERIALS = [
    {
        "id": "Asphalt012",
        "title": "Ruined City Road Asphalt012 (1K JPG)",
        "url": "https://ambientcg.com/get?file=Asphalt012_1K-JPG.zip",
        "source_page": "https://ambientcg.com/view?id=Asphalt012",
        "author": "Lennart Demes (ambientCG)",
        "target_role": "pbr_battlefield_road_asphalt",
    }
]


def main() -> None:
    results = []

    print("[1/2] Downloading & packing lightweight CC0 1.0 Poly Haven environment GLBs...")
    for item in ENV_POLYHAVEN_MODELS:
        aid = item["id"]
        files_info = fetch_json(f"https://api.polyhaven.com/files/{aid}")
        meta = fetch_json(f"https://api.polyhaven.com/info/{aid}")
        gltf_1k = files_info["gltf"]["1k"]["gltf"]

        raw_dir = GAME_ASSETS / "raw" / "environments" / aid
        raw_dir.mkdir(parents=True, exist_ok=True)
        main_url = gltf_1k["url"]
        main_filename = main_url.split("/")[-1]
        raw_gltf = download_file(main_url, raw_dir / main_filename)
        for rel_path, finfo in gltf_1k.get("include", {}).items():
            download_file(finfo["url"], raw_dir / rel_path)

        glb_name = f"{aid}_1k.glb"
        processed_glb = GAME_ASSETS / "processed" / "environments" / glb_name
        pack_gltf_to_glb(raw_gltf, processed_glb)
        val = validate_glb(processed_glb)

        authors = ", ".join(meta.get("authors", {}).keys()) or "Poly Haven Contributor"
        print(
            f"  OK {glb_name}: {val['triangle_count']} tris, "
            f"{val['file_bytes']//1024} KB, embedded={val['embedded_image_count']} imgs"
        )
        results.append(
            {
                "id": aid,
                "title": item["title"],
                "category": "environment_prop",
                "target_role": item["target_role"],
                "source_library": "Poly Haven",
                "source_url": item["polyhaven_url"],
                "download_url": main_url,
                "author": authors,
                "license": "CC0 1.0 Universal (Public Domain Dedication)",
                "license_url": "https://polyhaven.com/license",
                "commercial_use": True,
                "attribution_required": False,
                "modification_allowed": True,
                "raw_path": str(raw_gltf.relative_to(ROOT)),
                "processed_glb_path": str(processed_glb.relative_to(ROOT)),
                "validation": val,
            }
        )

    print("[2/2] Downloading & extracting ambientCG Asphalt012 (runtime maps + Godot .tres)...")
    for mat in ENV_AMBIENTCG_MATERIALS:
        mid = mat["id"]
        zip_path = download_file(mat["url"], GAME_ASSETS / "raw" / "materials" / f"{mid}_1K-JPG.zip")
        extract_dir = GAME_ASSETS / "processed" / "materials" / mid
        extract_dir.mkdir(parents=True, exist_ok=True)
        allowed_suffixes = {".jpg", ".jpeg", ".png", ".tres"}
        with zipfile.ZipFile(zip_path, "r") as zf:
            for member in zf.infolist():
                if member.is_dir():
                    continue
                suffix = Path(member.filename).suffix.lower()
                if suffix in allowed_suffixes and "NormalDX" not in member.filename:
                    target = extract_dir / Path(member.filename).name
                    target.write_bytes(zf.read(member.filename))
        maps = sorted(
            p.name for p in extract_dir.iterdir() if p.is_file() and p.suffix.lower() in (".jpg", ".png")
        )
        print(f"  OK {mid}: {zip_path.stat().st_size // 1024} KB zip -> {len(maps)} clean PBR maps")
        results.append(
            {
                "id": mid,
                "title": mat["title"],
                "category": "pbr_material",
                "target_role": mat["target_role"],
                "source_library": "ambientCG",
                "source_url": mat["source_page"],
                "download_url": mat["url"],
                "author": mat["author"],
                "license": "CC0 1.0 Universal (Public Domain Dedication)",
                "license_url": "https://docs.ambientcg.com/license/",
                "commercial_use": True,
                "attribution_required": False,
                "modification_allowed": True,
                "raw_path": str(zip_path.relative_to(ROOT)),
                "processed_dir": str(extract_dir.relative_to(ROOT)),
                "pbr_maps": maps,
                "file_bytes": zip_path.stat().st_size,
                "sha256": sha256_file(zip_path),
            }
        )

    out_meta = GAME_ASSETS / "manifests" / "environment_stage2_imports.json"
    out_meta.write_text(json.dumps(results, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"DONE. Wrote {len(results)} environment entries to {out_meta.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
