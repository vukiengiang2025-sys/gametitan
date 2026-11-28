"""Visual catalog: provider thumbnails, HTML catalog and contact sheets (V2)."""
from __future__ import annotations

import html
import json
import urllib.request
from io import BytesIO
from pathlib import Path
from typing import Any

from PIL import Image, ImageDraw

from .classify import assess_asset
from .license import classify_license
from .score import score_asset

USER_AGENT = "TitanAssetHarvester/1.0 (+https://github.com/vukiengiang2025-sys/gametitan)"
THUMB_LIMIT = 400_000
THUMB_SIZE = (320, 240)

CATEGORY_MAP = {
    "prop": "props",
    "props": "props",
    "environment_prop": "props",
    "mech_component_cc0": "props",
    "pbr_material": "pbr_materials",
    "pbr_materials": "pbr_materials",
    "hdri_environment": "hdri",
    "hdri": "hdri",
    "mech_modular_rigged": "mechs",
    "audio_sfx": "sound_effects",
    "font": "fonts",
}


def preview_url(record: dict) -> str:
    provider = str(record.get("provider") or record.get("source_library") or "").lower()
    provider = "".join(ch for ch in provider if ch.isalnum())
    asset_id = str(record.get("asset_id") or record.get("id") or "")
    if "polyhaven" in provider and asset_id:
        return f"https://cdn.polyhaven.com/asset_img/thumbs/{asset_id}.png?width=320&height=240"
    metadata = record.get("metadata") or {}
    candidate = metadata.get("preview_image")
    if candidate and str(candidate).startswith("http"):
        return str(candidate)
    return ""


def normalize(record: dict) -> dict:
    provider = str(record.get("provider") or record.get("source_library") or "unknown")
    asset_id = str(record.get("asset_id") or record.get("id") or "asset")
    license_text = str(record.get("license") or "")
    level = str(record.get("license_level") or "").upper()
    if level not in {"GREEN", "YELLOW", "RED"}:
        level = classify_license(license_text, provider).level

    validation = record.get("validation") or {}
    specs = record.get("specs") or {}
    if not specs:
        metadata = dict(record.get("metadata") or {})
        metadata.setdefault("file_format", record.get("format") or record.get("file_format"))
        metadata.setdefault("triangle_count", validation.get("triangle_count") or metadata.get("polycount"))
        metadata.setdefault("node_count", validation.get("node_count"))
        metadata.setdefault("rigged", bool(validation.get("rigged")))
        specs = assess_asset(metadata)

    provider_key = "".join(ch for ch in provider.lower() if ch.isalnum()) or "unknown"
    entry = {
        "key": f"{provider_key}:{asset_id.lower()}",
        "id": record.get("id") or f"{provider}:{asset_id}",
        "title": record.get("title") or asset_id,
        "provider": provider,
        "category": CATEGORY_MAP.get(str(record.get("category") or "unknown"), str(record.get("category") or "unknown")),
        "license": license_text or "unknown",
        "license_level": level,
        "status": record.get("status") or "INTEGRATED",
        "size": int(record.get("size") or record.get("file_bytes") or validation.get("file_bytes") or 0),
        "triangles": int(validation.get("triangle_count") or (record.get("metadata") or {}).get("polycount") or 0),
        "node_count": int(validation.get("node_count") or 0),
        "material_count": int(validation.get("material_count") or 0),
        "rigged": bool(specs.get("rigged") if isinstance(specs, dict) else False),
        "engine": str(specs.get("engine_compatibility") or "UNKNOWN") if isinstance(specs, dict) else "UNKNOWN",
        "mobile": str(specs.get("mobile_suitability") or "UNKNOWN") if isinstance(specs, dict) else "UNKNOWN",
        "specs": specs,
        "preview_url": preview_url({**record, "provider": provider, "asset_id": asset_id}),
    }
    entry["score"] = score_asset({**record, "license_level": level}, bool(entry["preview_url"]))
    return entry


def merge_sources(manifest_path: Path, state_path: Path) -> list[dict]:
    entries: dict[str, dict] = {}
    if manifest_path.is_file():
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        for record in manifest.get("assets", []):
            entry = normalize(record)
            entries[entry["key"]] = entry
    if state_path.is_file():
        state = json.loads(state_path.read_text(encoding="utf-8"))
        for record in state.get("assets", {}).values():
            entry = normalize(record)
            entries[entry["key"]] = entry
    return sorted(entries.values(), key=lambda entry: (entry["category"], entry["title"].lower()))


def ambientcg_preview(asset_id: str) -> str:
    """Official ambientCG preview endpoint used by the asset page's og:image meta tag."""
    from urllib.parse import quote

    if not asset_id:
        return ""
    return f"https://ambientcg.com/api/metaimage-list?ratio=1.5&id={quote(asset_id)}"


def fetch_thumbnail(url: str, destination: Path) -> bool:
    if destination.is_file() and destination.stat().st_size > 0:
        return True
    if not url.startswith("https://"):
        return False
    try:
        request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
        with urllib.request.urlopen(request, timeout=60) as response:
            data = response.read(THUMB_LIMIT + 1)
        if not data or len(data) > THUMB_LIMIT:
            return False
        with Image.open(BytesIO(data)) as image:
            image = image.convert("RGB")
            image.thumbnail(THUMB_SIZE, Image.Resampling.LANCZOS)
            destination.parent.mkdir(parents=True, exist_ok=True)
            image.save(destination, format="PNG", optimize=True)
        return True
    except Exception:
        return False


def build_catalog(manifest_path: Path, state_path: Path, out_dir: Path, fetch_thumbs: bool = True) -> dict:
    entries = merge_sources(manifest_path, state_path)
    thumbs_dir = out_dir / "thumbs"
    for entry in entries:
        entry["thumb"] = ""
        if fetch_thumbs and not entry["preview_url"] and "ambientcg" in entry["provider"].lower():
            entry["preview_url"] = ambientcg_preview(str(entry["id"]))
        if fetch_thumbs and entry["preview_url"]:
            safe = "".join(ch if ch.isalnum() or ch in "-_" else "_" for ch in entry["id"])
            target = thumbs_dir / f"{safe}.png"
            if fetch_thumbnail(entry["preview_url"], target):
                entry["thumb"] = f"thumbs/{safe}.png"

    out_dir.mkdir(parents=True, exist_ok=True)
    (out_dir / "index.json").write_text(
        json.dumps({"generated": True, "count": len(entries), "assets": entries}, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )
    (out_dir / "index.html").write_text(_render_html(entries), encoding="utf-8")
    sheets = _render_contact_sheets(entries, out_dir)
    return {"assets": len(entries), "with_thumbnail": sum(1 for e in entries if e["thumb"]), "contact_sheets": sheets}


def _render_html(entries: list[dict]) -> str:
    rows = []
    for entry in entries:
        thumb = (
            f'<img src="{html.escape(entry["thumb"])}" alt="{html.escape(entry["title"])}" loading="lazy">'
            if entry["thumb"] else '<div class="noimg">no preview</div>'
        )
        rows.append(
            f"""<article class="card" data-category="{html.escape(entry['category'])}" data-status="{html.escape(entry['status'])}">
  <div class="thumb">{thumb}</div>
  <h3>{html.escape(entry['title'])}</h3>
  <p class="meta">{html.escape(entry['provider'])} · {html.escape(entry['category'])}</p>
  <dl>
    <dt>License</dt><dd class="{entry['license_level'].lower()}">{html.escape(entry['license_level'])} · {html.escape(entry['license'])}</dd>
    <dt>Status</dt><dd>{html.escape(entry['status'])}</dd>
    <dt>Score</dt><dd>{entry['score']['total']}/100</dd>
    <dt>Size</dt><dd>{entry['size']:,} B</dd>
    <dt>Triangles</dt><dd>{entry['triangles']:,}</dd>
    <dt>Nodes / Materials</dt><dd>{entry['node_count']} / {entry['material_count']}</dd>
    <dt>Rigged</dt><dd>{'yes' if entry['rigged'] else 'no'}</dd>
    <dt>Engine</dt><dd>{html.escape(entry['engine'])}</dd>
    <dt>Mobile</dt><dd>{html.escape(entry['mobile'])}</dd>
  </dl>
</article>"""
        )
    return f"""<!doctype html>
<html lang="vi"><head><meta charset="utf-8"><title>TITAN Asset Catalog</title>
<style>
body{{background:#0B0F14;color:#d8e0e8;font-family:system-ui,sans-serif;margin:24px}}
h1{{color:#00E5FF;letter-spacing:1px}}
.grid{{display:grid;grid-template-columns:repeat(auto-fill,minmax(260px,1fr));gap:16px}}
.card{{background:#141B24;border:1px solid #24303c;border-radius:8px;padding:12px}}
.card img{{width:100%;height:150px;object-fit:cover;border-radius:4px;background:#0B0F14}}
.noimg{{height:150px;display:flex;align-items:center;justify-content:center;color:#5c6b7a;border:1px dashed #24303c}}
h3{{font-size:15px;margin:10px 0 4px}}
.meta{{color:#8fa1b3;font-size:12px;margin:0 0 8px}}
dl{{display:grid;grid-template-columns:auto 1fr;gap:2px 8px;font-size:12px;margin:0}}
dt{{color:#8fa1b3}} dd{{margin:0}}
.green{{color:#5ee08a}} .yellow{{color:#FFB800}} .red{{color:#FF3B4E}}
</style></head><body>
<h1>TITAN: LAST PILOT — Asset Catalog</h1>
<p>{len(rows)} assets · generated by harvester V2</p>
<div class="grid">{''.join(rows)}</div>
</body></html>"""


def _render_contact_sheets(entries: list[dict], out_dir: Path, cols: int = 4) -> dict[str, str]:
    by_category: dict[str, list[dict]] = {}
    for entry in entries:
        if entry["thumb"]:
            by_category.setdefault(entry["category"], []).append(entry)

    sheets_dir = out_dir / "contact_sheets"
    sheets_dir.mkdir(parents=True, exist_ok=True)
    generated: dict[str, str] = {}
    cell_w, cell_h = THUMB_SIZE[0], THUMB_SIZE[1] + 34
    for category, items in by_category.items():
        rows = (len(items) + cols - 1) // cols
        sheet = Image.new("RGB", (cols * cell_w, rows * cell_h), (11, 15, 20))
        draw = ImageDraw.Draw(sheet)
        for index, item in enumerate(items):
            x = (index % cols) * cell_w
            y = (index // cols) * cell_h
            with Image.open(out_dir / item["thumb"]) as thumb:
                sheet.paste(thumb.convert("RGB"), (x, y))
            draw.text((x + 6, y + THUMB_SIZE[1] + 6), item["title"][:42], fill=(216, 224, 232))
            draw.text((x + 6, y + THUMB_SIZE[1] + 20), item["license_level"], fill=(94, 224, 138))
        name = "".join(ch if ch.isalnum() or ch in "-_" else "_" for ch in category) or "unknown"
        path = sheets_dir / f"{name}.png"
        sheet.save(path, format="PNG", optimize=True)
        generated[category] = str(path.relative_to(out_dir))
    return generated
