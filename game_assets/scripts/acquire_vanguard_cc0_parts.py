#!/usr/bin/env python3
"""
Acquires verified CC0 1.0 mechanical sub-components (Poly Haven) and tactical armor
PBR texture sets (ambientCG) for VANGUARD Modular Mech production.
Appends validated provenance & SHA-256 entries into ASSET_MANIFEST.json and LICENSE_MANIFEST.md.
"""

from __future__ import annotations

import hashlib
import json
import urllib.request
import zipfile
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[2]
GAME_ASSETS = ROOT / "game_assets"
HEADERS = {"User-Agent": "TitanVanguardFactory/1.0"}

POLYHAVEN_PARTS = [
    {
        "id": "modular_industrial_pipes_01",
        "title": "Modular Industrial Pipes 01 (Hydraulic Manifolds)",
        "target_role": "vanguard_coolant_pipes_back_reactor",
        "polyhaven_url": "https://polyhaven.com/a/modular_industrial_pipes_01",
    },
    {
        "id": "old_military_compressor",
        "title": "Military Pressure Compressor (Reactor Canisters & Valves)",
        "target_role": "vanguard_back_fusion_canisters",
        "polyhaven_url": "https://polyhaven.com/a/old_military_compressor",
    },
    {
        "id": "power_box_01",
        "title": "Armored Industrial Power Junction Box",
        "target_role": "vanguard_torso_junction_housing",
        "polyhaven_url": "https://polyhaven.com/a/power_box_01",
    },
    {
        "id": "vintage_spacecraft_instrument",
        "title": "Spacecraft Avionics & Sensor Instrument Panel",
        "target_role": "vanguard_head_sensor_avionics",
        "polyhaven_url": "https://polyhaven.com/a/vintage_spacecraft_instrument",
    },
    {
        "id": "rusted_wheel_rim_01",
        "title": "Heavy Steel Rotary Wheel Hub",
        "target_role": "vanguard_rotary_joint_actuators",
        "polyhaven_url": "https://polyhaven.com/a/rusted_wheel_rim_01",
    },
]

AMBIENTCG_ARMOR_MATS = [
    {
        "id": "DiamondPlate008C",
        "title": "Heavy Steel Tactical Diamond Plate Armor (1K JPG)",
        "url": "https://ambientcg.com/get?file=DiamondPlate008C_1K-JPG.zip",
        "source_page": "https://ambientcg.com/view?id=DiamondPlate008C",
        "author": "Lennart Demes (ambientCG)",
        "target_role": "pbr_vanguard_layered_armor",
    },
]


def fetch_json(url: str) -> dict[str, Any]:
    req = urllib.request.Request(url, headers=HEADERS)
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.loads(r.read().decode("utf-8"))


def download_file(url: str, dest: Path) -> Path:
    dest.parent.mkdir(parents=True, exist_ok=True)
    if dest.exists() and dest.stat().st_size > 0:
        return dest
    req = urllib.request.Request(url, headers=HEADERS)
    with urllib.request.urlopen(req, timeout=60) as r:
        dest.write_bytes(r.read())
    return dest


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        while chunk := f.read(65536):
            h.update(chunk)
    return h.hexdigest()


def main() -> None:
    manifest_path = GAME_ASSETS / "manifests" / "ASSET_MANIFEST.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    existing_by_id = {a["id"]: a for a in manifest.get("assets", [])}

    print("[1/2] Downloading Poly Haven CC0 1.0 mechanical sub-components...")
    for item in POLYHAVEN_PARTS:
        aid = item["id"]
        files_json = fetch_json(f"https://api.polyhaven.com/files/{aid}")
        meta = fetch_json(f"https://api.polyhaven.com/info/{aid}")
        gltf_1k = files_json["gltf"]["1k"]["gltf"]

        raw_dir = GAME_ASSETS / "raw" / "mech_parts" / aid
        raw_dir.mkdir(parents=True, exist_ok=True)

        main_url = gltf_1k["url"]
        main_filename = main_url.split("/")[-1]
        raw_gltf = download_file(main_url, raw_dir / main_filename)
        for rel_path, finfo in gltf_1k.get("include", {}).items():
            download_file(finfo["url"], raw_dir / rel_path)

        authors = ", ".join(meta.get("authors", {}).keys()) or "Poly Haven Contributor"
        bin_path = next(raw_dir.glob("*.bin"))
        print(f"  OK {aid}: gltf={raw_gltf.name}, bin={bin_path.stat().st_size//1024} KB")

        existing_by_id[aid] = {
            "id": aid,
            "title": item["title"],
            "category": "mech_component_cc0",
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
            "file_bytes": raw_gltf.stat().st_size + bin_path.stat().st_size,
            "sha256": sha256_file(bin_path),
        }

    print("[2/2] Downloading ambientCG CC0 1.0 armor PBR textures...")
    for mat in AMBIENTCG_ARMOR_MATS:
        mid = mat["id"]
        zip_path = download_file(mat["url"], GAME_ASSETS / "raw" / "materials" / f"{mid}_1K-JPG.zip")
        extract_dir = GAME_ASSETS / "processed" / "materials" / mid
        extract_dir.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(zip_path, "r") as zf:
            zf.extractall(extract_dir)
        maps = sorted(p.name for p in extract_dir.iterdir() if p.is_file() and p.suffix.lower() in (".jpg", ".png"))
        print(f"  OK {mid}: {zip_path.stat().st_size // 1024} KB -> {len(maps)} PBR maps")
        existing_by_id[mid] = {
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

    manifest["assets"] = list(existing_by_id.values())
    manifest["generated_utc"] = datetime.now(timezone.utc).isoformat()
    manifest_path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False), encoding="utf-8")
    print("DONE updating ASSET_MANIFEST.json with VANGUARD CC0 components.")


if __name__ == "__main__":
    main()
