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
from asset_processor import AssetParseError, inspect_asset  # noqa: E402
from harvester.adapters import ADAPTERS, provider_status  # noqa: E402
from harvester.catalog import build_catalog  # noqa: E402
from harvester.library import write_library_report  # noqa: E402
from harvester.score import rank, score_asset  # noqa: E402
from harvester.status import STATUSES, TransitionError  # noqa: E402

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

    inspection = None
    if metadata["file_format"] in {"glb", "gltf"}:
        try:
            inspection = inspect_asset(Path(primary["file"]))
            _apply_inspection(metadata, inspection)
        except (AssetParseError, OSError):
            inspection = None

    assessment = assess_asset(metadata)
    assessment["triangle_count"] = metadata.get("triangle_count") or 0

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
        "metadata": metadata,
        "inspection": inspection,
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


def _apply_inspection(metadata: dict, inspection: dict) -> dict:
    """Fold structural GLB/glTF findings into the harvester classification input."""
    metadata["node_count"] = inspection.get("nodes")
    metadata["triangle_count"] = inspection.get("triangles")
    metadata["material_count"] = inspection.get("materials")
    metadata["rigged"] = bool(inspection.get("skins") or inspection.get("animations"))
    metadata["has_uv"] = inspection.get("has_uv")
    return metadata


def _store() -> HarvestStore:
    return HarvestStore(ROOT / "game_assets")


def cmd_list(args: argparse.Namespace) -> int:
    store = _store()
    rows = store.records()
    if args.status:
        rows = [r for r in rows if r.get("status") == args.status]
    if args.category:
        rows = [r for r in rows if r.get("category") == args.category]
    if args.provider:
        rows = [r for r in rows if r.get("provider") == args.provider]
    if args.license:
        rows = [r for r in rows if r.get("license_level") == args.license]
    if args.json:
        print(json.dumps(rows, indent=2, ensure_ascii=False))
        return 0
    for record in rows:
        print(
            f"{record.get('status',''):<22} {record.get('license_level',''):<6} "
            f"{record.get('category',''):<14} {record.get('size',0):>9} "
            f"{record.get('id','')}"
        )
    if not rows:
        print("(no matching assets)")
    return 0


def cmd_inspect_asset(args: argparse.Namespace) -> int:
    record = _store().find(args.asset_id)
    if record is None:
        print(f"not found: {args.asset_id}", file=sys.stderr)
        return 1
    path = Path(str(record.get("path", "")))
    try:
        report = inspect_asset(path)
    except (AssetParseError, OSError) as exc:
        print(f"FAILED: {exc}", file=sys.stderr)
        return 2
    print(json.dumps({"id": record.get("id"), **report}, indent=2, ensure_ascii=False))
    return 0


def cmd_show(args: argparse.Namespace) -> int:
    record = _store().find(args.asset_id)
    if record is None:
        print(f"not found: {args.asset_id}", file=sys.stderr)
        return 1
    print(json.dumps(record, indent=2, ensure_ascii=False))
    return 0


def _transition_command(asset_id: str, new_status: str, note: str) -> int:
    try:
        record = _store().apply_transition(asset_id, new_status, note)
    except (KeyError, TransitionError) as exc:
        print(f"REFUSED: {exc}", file=sys.stderr)
        return 1
    print(json.dumps({"id": record.get("id"), "status": record.get("status")}, indent=2))
    return 0


def cmd_review(args: argparse.Namespace) -> int:
    return _transition_command(args.asset_id, "REVIEWED", args.note)


def cmd_approve(args: argparse.Namespace) -> int:
    return _transition_command(args.asset_id, "APPROVED", args.note)


def cmd_reject(args: argparse.Namespace) -> int:
    return _transition_command(args.asset_id, "REJECTED", args.reason)


def cmd_quarantine(args: argparse.Namespace) -> int:
    return _transition_command(args.asset_id, "QUARANTINED", args.reason)


def cmd_block_license(args: argparse.Namespace) -> int:
    return _transition_command(args.asset_id, "LICENSE_BLOCKED", args.reason)


def cmd_mark(args: argparse.Namespace) -> int:
    return _transition_command(args.asset_id, args.status, args.note)


def cmd_score(args: argparse.Namespace) -> int:
    store = _store()
    rows = store.records()
    if args.category:
        rows = [r for r in rows if r.get("category") == args.category]
    ranked = rank(rows)
    if args.compare:
        ranked = [row for row in ranked if row["category"] == args.compare]
    print(json.dumps(ranked, indent=2, ensure_ascii=False))
    return 0


def cmd_catalog(args: argparse.Namespace) -> int:
    out_dir = Path(args.out) if args.out else ROOT / "docs" / "asset_catalog"
    result = build_catalog(
        ROOT / "game_assets/manifests/ASSET_MANIFEST.json",
        ROOT / "game_assets/inbox/harvest_state.json",
        out_dir,
        fetch_thumbs=not args.no_thumbs,
    )
    print(json.dumps(result, indent=2))
    return 0


def cmd_library(args: argparse.Namespace) -> int:
    out_path = Path(args.out) if args.out else ROOT / "game_assets/manifests/library_report.json"
    payload = write_library_report(
        ROOT / "game_assets/manifests/ASSET_MANIFEST.json",
        ROOT / "game_assets/inbox/harvest_state.json",
        ROOT / "app/src/main/assets",
        out_path,
        ROOT / "app/src/debug/assets",
    )
    print(json.dumps({"library": payload["library"]["by_status"], "release_assets_bytes": payload["apk"]["total_bytes"],
                      "debug_only_bytes": payload["debug_apk"]["total_bytes"],
                      "large_files": payload["apk"]["large_files"]}, indent=2))
    return 0


def cmd_probe(_: argparse.Namespace) -> int:
    import urllib.error
    import urllib.request

    targets = {
        "polyhaven_api": "https://api.polyhaven.com/assets?t=models",
        "ambientcg_api": "https://ambientcg.com/api/v3/assets?limit=1",
        "opengameart": "https://opengameart.org/",
        "kenney": "https://kenney.nl/assets",
        "quaternius": "https://quaternius.com/",
        "polypizza_api": "https://api.poly.pizza/v1.1/search/gun",
        "sketchfab_api": "https://api.sketchfab.com/v3/models?count=1",
        "sonniss": "https://sonniss.com/gameaudiogdc/",
    }
    rows = []
    for name, url in targets.items():
        try:
            request = urllib.request.Request(url, headers={"User-Agent": "TitanAssetHarvester/1.0"})
            with urllib.request.urlopen(request, timeout=10) as response:
                rows.append({"provider": name, "http": response.status})
        except urllib.error.HTTPError as exc:
            rows.append({"provider": name, "http": exc.code})
        except Exception as exc:  # network timeout, DNS, TLS
            rows.append({"provider": name, "http": 0, "error": type(exc).__name__})
    print(json.dumps(rows, indent=2))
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

    listing = sub.add_parser("list", help="list harvested assets by status/category/provider/license")
    listing.add_argument("--status", choices=sorted(STATUSES))
    listing.add_argument("--category")
    listing.add_argument("--provider")
    listing.add_argument("--license", choices=["GREEN", "YELLOW", "RED"])
    listing.add_argument("--json", action="store_true")
    listing.set_defaults(func=cmd_list)

    show = sub.add_parser("show", help="show one harvested asset record")
    show.add_argument("asset_id")
    show.set_defaults(func=cmd_show)

    inspector = sub.add_parser("inspect", help="run the V3 structural inspection on a harvested asset")
    inspector.add_argument("asset_id")
    inspector.set_defaults(func=cmd_inspect_asset)

    review = sub.add_parser("review", help="mark INBOX asset as REVIEWED")
    review.add_argument("asset_id")
    review.add_argument("--note", required=True)
    review.set_defaults(func=cmd_review)

    approve = sub.add_parser("approve", help="approve a GREEN-licensed REVIEWED asset")
    approve.add_argument("asset_id")
    approve.add_argument("--note", required=True)
    approve.set_defaults(func=cmd_approve)

    reject = sub.add_parser("reject", help="reject an asset and keep the reason")
    reject.add_argument("asset_id")
    reject.add_argument("--reason", required=True)
    reject.set_defaults(func=cmd_reject)

    quarantine = sub.add_parser("quarantine", help="quarantine an asset pending investigation")
    quarantine.add_argument("asset_id")
    quarantine.add_argument("--reason", required=True)
    quarantine.set_defaults(func=cmd_quarantine)

    block = sub.add_parser("block-license", help="block an asset for license reasons")
    block.add_argument("asset_id")
    block.add_argument("--reason", required=True)
    block.set_defaults(func=cmd_block_license)

    mark = sub.add_parser("mark", help="explicit status change (state machine enforced)")
    mark.add_argument("asset_id")
    mark.add_argument("status", choices=sorted(STATUSES))
    mark.add_argument("--note", required=True)
    mark.set_defaults(func=cmd_mark)

    score = sub.add_parser("score", help="score assets 0-100 with evidence")
    score.add_argument("--category")
    score.add_argument("--compare", help="only rank assets in this category")
    score.set_defaults(func=cmd_score)

    catalog = sub.add_parser("catalog", help="build thumbnail/HTML catalog and contact sheets")
    catalog.add_argument("--out")
    catalog.add_argument("--no-thumbs", action="store_true")
    catalog.set_defaults(func=cmd_catalog)

    library = sub.add_parser("library", help="build library index and APK asset audit")
    library.add_argument("--out")
    library.set_defaults(func=cmd_library)

    sub.add_parser("probe", help="probe provider reachability without credentials").set_defaults(func=cmd_probe)

    args = parser.parse_args()
    return args.func(args)


if __name__ == "__main__":
    raise SystemExit(main())
