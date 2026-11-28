#!/usr/bin/env python3
"""TITAN asset harvester CLI.

Examples:
    python3 game_assets/scripts/harvest.py providers
    python3 game_assets/scripts/harvest.py search polyhaven barrel --limit 5
    python3 game_assets/scripts/harvest.py fetch polyhaven barrel_03 --max-mb 8
    python3 game_assets/scripts/harvest.py verify
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from datetime import datetime, timezone
from pathlib import Path, PurePosixPath

SCRIPT_DIR = Path(__file__).resolve().parent
ROOT = SCRIPT_DIR.parents[1]
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from harvester import (  # noqa: E402
    Candidate,
    DownloadError,
    Downloader,
    HarvestStore,
    UnsafeArchive,
    assess_asset,
    classify_license,
    infer_format,
    inspect_archive,
)
from harvester.adapters import ADAPTERS, provider_status  # noqa: E402

SAFE_ID = re.compile(r"[^A-Za-z0-9._-]+")


def _safe(part: str) -> str:
    cleaned = SAFE_ID.sub("_", part).strip("._")
    if not cleaned or cleaned in {".", ".."}:
        raise ValueError(f"unsafe path component: {part!r}")
    return cleaned


def _download_candidate(candidate: Candidate, store: HarvestStore, max_bytes: int) -> list[dict]:
    downloader = Downloader(store.inbox, max_bytes=max_bytes)
    asset_dir = store.inbox / _safe(candidate.provider) / _safe(candidate.asset_id)
    downloaded = []

    includes = candidate.metadata.get("include") or {}
    for rel_path, file_info in includes.items():
        pure = PurePosixPath(rel_path)
        if pure.is_absolute() or ".." in pure.parts:
            raise ValueError(f"unsafe include path: {rel_path}")
        target = asset_dir.joinpath(*pure.parts)
        target.parent.mkdir(parents=True, exist_ok=True)
        result = downloader.download(file_info["url"], str(target.relative_to(store.inbox)))
        downloaded.append({"file": str(target), "sha256": result.sha256, "size": result.size})

    suffix = "." + infer_format(candidate.download_url) if candidate.download_url else ""
    relative = Path(_safe(candidate.provider)) / _safe(candidate.asset_id) / f"{_safe(candidate.asset_id)}{suffix}"
    primary = downloader.download(candidate.download_url, str(relative), candidate.file_size)
    downloaded.append({"file": primary.path, "sha256": primary.sha256, "size": primary.size, "primary": True})

    if infer_format(primary.path) == "zip":
        inspect_archive(Path(primary.path))
    return downloaded


def cmd_providers(_: argparse.Namespace) -> int:
    print(json.dumps(provider_status(), indent=2))
    return 0


def cmd_search(args: argparse.Namespace) -> int:
    adapter = ADAPTERS[args.provider]
    kwargs = {"limit": args.limit}
    if args.provider == "opengameart" and args.art_type:
        kwargs["art_type"] = args.art_type
    results = adapter.search(args.query, **kwargs)
    rows = []
    for candidate in results:
        verdict = classify_license(candidate.license_name, candidate.provider)
        row = candidate.to_dict()
        row["identity"] = candidate.identity()
        row["license_level"] = verdict.level
        row["license_reason"] = verdict.reason
        rows.append(row)
    print(json.dumps(rows, indent=2, ensure_ascii=False))
    return 0


def cmd_fetch(args: argparse.Namespace) -> int:
    adapter = ADAPTERS[args.provider]
    candidate = adapter.resolve(args.asset_id)

    verdict = classify_license(candidate.license_name, candidate.provider)
    if verdict.level == "RED":
        print(f"REFUSED (RED): {verdict.reason}", file=sys.stderr)
        return 3
    if verdict.level == "YELLOW" and not args.allow_yellow:
        print(f"REFUSED (YELLOW, needs review): {verdict.reason}", file=sys.stderr)
        return 3
    if not candidate.download_url:
        print("No official download URL resolved.", file=sys.stderr)
        return 2

    max_bytes = int(args.max_mb * 1_000_000)
    if candidate.file_size > max_bytes:
        print(f"REFUSED: {candidate.file_size} bytes exceeds --max-mb {args.max_mb}", file=sys.stderr)
        return 4

    store = HarvestStore(ROOT / "game_assets")
    existing = store.find_by_identity(candidate.identity())
    if existing:
        print(json.dumps({"status": "ALREADY_HARVESTED", "record": existing}, indent=2))
        return 0
    if args.dry_run:
        print(json.dumps({"status": "DRY_RUN", "candidate": candidate.to_dict()}, indent=2))
        return 0

    try:
        files = _download_candidate(candidate, store, max_bytes)
    except (DownloadError, UnsafeArchive, ValueError) as exc:
        print(f"FAILED: {exc}", file=sys.stderr)
        return 5

    primary = next(entry for entry in files if entry.get("primary"))
    metadata = dict(candidate.metadata)
    metadata["file_format"] = infer_format(primary["file"])
    metadata["triangle_count"] = candidate.metadata.get("polycount")
    assessment = assess_asset(metadata)

    record = {
        "id": candidate.identity(),
        "provider": candidate.provider,
        "asset_id": candidate.asset_id,
        "title": candidate.title,
        "category": candidate.category,
        "page_url": candidate.page_url,
        "download_url": candidate.download_url,
        "author": candidate.author,
        "license": candidate.license_name,
        "license_url": candidate.license_url,
        "license_level": verdict.level,
        "license_reason": verdict.reason,
        "attribution_required": verdict.level != "GREEN",
        "sha256": primary["sha256"],
        "size": primary["size"],
        "path": primary["file"],
        "files": files,
        "format": metadata["file_format"],
        "specs": assessment,
        "harvested_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "status": "INBOX",
        "test_result": "PENDING",
    }
    stored = store.register(record)
    print(json.dumps({"status": "STORED", "record": stored}, indent=2, ensure_ascii=False))
    return 0


def cmd_verify(_: argparse.Namespace) -> int:
    store = HarvestStore(ROOT / "game_assets")
    summary = store.summary()
    print(json.dumps(summary, indent=2, ensure_ascii=False))
    ok = not summary["duplicates"] and not summary["missing_files"]
    return 0 if ok else 1


def cmd_report(args: argparse.Namespace) -> int:
    store = HarvestStore(ROOT / "game_assets")
    payload = {"generated_at": datetime.now(timezone.utc).isoformat(timespec="seconds"), **store.state}
    destination = Path(args.out) if args.out else store.inbox / "harvest_report.json"
    destination.write_text(json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Wrote {destination}")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="command", required=True)

    sub.add_parser("providers", help="list adapters and their status").set_defaults(func=cmd_providers)

    search = sub.add_parser("search", help="search a provider")
    search.add_argument("provider", choices=sorted(ADAPTERS))
    search.add_argument("query")
    search.add_argument("--limit", type=int, default=10)
    search.add_argument("--art-type", default="3d", choices=["2d", "3d", "sound", "music"],
                        help="OpenGameArt art type filter")
    search.set_defaults(func=cmd_search)

    fetch = sub.add_parser("fetch", help="resolve, license-gate and download one asset")
    fetch.add_argument("provider", choices=sorted(ADAPTERS))
    fetch.add_argument("asset_id")
    fetch.add_argument("--max-mb", type=float, default=25.0)
    fetch.add_argument("--dry-run", action="store_true")
    fetch.add_argument("--allow-yellow", action="store_true",
                       help="accept YELLOW licenses; records attribution obligation")
    fetch.set_defaults(func=cmd_fetch)

    sub.add_parser("verify", help="check duplicates, missing files and license levels").set_defaults(func=cmd_verify)

    report = sub.add_parser("report", help="export harvest state as JSON")
    report.add_argument("--out")
    report.set_defaults(func=cmd_report)

    args = parser.parse_args()
    return args.func(args)


if __name__ == "__main__":
    raise SystemExit(main())
