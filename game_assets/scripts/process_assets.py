#!/usr/bin/env python3
"""Asset Processing V3 CLI: inspect, optimize and report GLB/glTF assets.

Optimization always writes to a new destination; sources are never modified.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
ROOT = SCRIPT_DIR.parents[1]
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from asset_processor.inspect import AssetParseError, inspect_asset  # noqa: E402
from asset_processor.optimize import optimize_glb, optimize_gltf_dir  # noqa: E402


def cmd_inspect(args: argparse.Namespace) -> int:
    results = []
    for raw in args.paths:
        path = Path(raw)
        try:
            results.append(inspect_asset(path))
        except (AssetParseError, OSError) as exc:
            results.append({"path": raw, "error": str(exc)})
    print(json.dumps(results, indent=2, ensure_ascii=False))
    return 1 if any("error" in row for row in results) else 0


def cmd_optimize(args: argparse.Namespace) -> int:
    source = Path(args.source)
    destination = Path(args.out)
    try:
        if source.suffix.lower() == ".glb":
            report = optimize_glb(source, destination, args.max_texture)
        elif source.suffix.lower() == ".gltf":
            report = optimize_gltf_dir(source, destination, args.max_texture)
        else:
            print("unsupported source format", file=sys.stderr)
            return 2
    except (AssetParseError, ValueError, OSError) as exc:
        print(f"FAILED: {exc}", file=sys.stderr)
        return 3
    print(json.dumps(report, indent=2, ensure_ascii=False))
    return 0


def cmd_report(args: argparse.Namespace) -> int:
    root = Path(args.directory)
    files = sorted(
        [p for p in root.rglob("*") if p.is_file() and p.suffix.lower() in {".glb", ".gltf"}]
    )
    if args.limit:
        files = files[: args.limit]
    rows = []
    for path in files:
        try:
            rows.append(inspect_asset(path))
        except (AssetParseError, OSError) as exc:
            rows.append({"path": str(path), "error": str(exc)})
    payload = {
        "root": str(root),
        "count": len(rows),
        "with_issues": sum(1 for row in rows if row.get("issues") or row.get("error")),
        "assets": rows,
    }
    if args.out:
        Path(args.out).write_text(json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps({"count": payload["count"], "with_issues": payload["with_issues"]}, indent=2))
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)

    inspect = sub.add_parser("inspect", help="inspect one or more GLB/glTF files")
    inspect.add_argument("paths", nargs="+")
    inspect.set_defaults(func=cmd_inspect)

    optimize = sub.add_parser("optimize", help="write an optimized copy (never overwrites source)")
    optimize.add_argument("source")
    optimize.add_argument("--out", required=True)
    optimize.add_argument("--max-texture", type=int, default=512)
    optimize.set_defaults(func=cmd_optimize)

    report = sub.add_parser("report", help="inspect a directory tree and write a JSON report")
    report.add_argument("directory")
    report.add_argument("--out")
    report.add_argument("--limit", type=int, default=200)
    report.set_defaults(func=cmd_report)

    args = parser.parse_args()
    return args.func(args)


if __name__ == "__main__":
    raise SystemExit(main())
