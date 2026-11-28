"""Library layout index and APK packaging audit (V2)."""
from __future__ import annotations

import json
from pathlib import Path

APK_WARN_BYTES = 2_000_000


def apk_asset_audit(apk_assets_dir: Path) -> dict:
    files = [path for path in apk_assets_dir.rglob("*") if path.is_file()] if apk_assets_dir.is_dir() else []
    entries = [
        {"path": str(path.relative_to(apk_assets_dir)), "bytes": path.stat().st_size}
        for path in files
    ]
    total = sum(entry["bytes"] for entry in entries)
    models = sorted(entry["path"] for entry in entries if entry["path"].startswith("models/"))
    large = sorted(
        (entry for entry in entries if entry["bytes"] > APK_WARN_BYTES),
        key=lambda entry: entry["bytes"], reverse=True,
    )
    return {
        "total_bytes": total,
        "file_count": len(entries),
        "model_files": models,
        "large_files": large,
        "warnings": [f"{entry['path']} is {entry['bytes']} bytes" for entry in large],
    }


def library_index(manifest_path: Path, state_path: Path) -> dict:
    by_category: dict[str, int] = {}
    by_status: dict[str, int] = {}
    records: dict[str, dict] = {}

    if manifest_path.is_file():
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        for record in manifest.get("assets", []):
            records[record.get("id", "")] = {
                "id": record.get("id"),
                "category": record.get("category", "unknown"),
                "status": record.get("runtime_integration_status", "UNKNOWN"),
                "license": record.get("license", ""),
                "paths": [
                    record.get("raw_path"),
                    record.get("processed_glb_path"),
                    *(record.get("runtime_derivatives") or []),
                ],
            }
    if state_path.is_file():
        state = json.loads(state_path.read_text(encoding="utf-8"))
        for record in state.get("assets", {}).values():
            records[record.get("id", "")] = {
                "id": record.get("id"),
                "category": record.get("category", "unknown"),
                "status": record.get("status", "INBOX"),
                "license": record.get("license", ""),
                "paths": [record.get("path")],
            }

    for record in records.values():
        by_category[record["category"]] = by_category.get(record["category"], 0) + 1
        by_status[record["status"]] = by_status.get(record["status"], 0) + 1

    return {
        "total": len(records),
        "by_category": dict(sorted(by_category.items())),
        "by_status": dict(sorted(by_status.items())),
        "assets": sorted(records.values(), key=lambda item: str(item["id"])),
    }


def write_library_report(
    manifest_path: Path,
    state_path: Path,
    apk_assets_dir: Path,
    out_path: Path,
    debug_assets_dir: Path | None = None,
) -> dict:
    payload = {
        "library": library_index(manifest_path, state_path),
        "apk": apk_asset_audit(apk_assets_dir),
        "debug_apk": apk_asset_audit(debug_assets_dir) if debug_assets_dir else None,
    }
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return payload
