"""Evidence-based 0-100 asset scoring (V2)."""
from __future__ import annotations

from typing import Any

ART_KEYWORDS = (
    "military", "industrial", "sci-fi", "scifi", "rust", "rusted", "worn", "barrel",
    "crate", "concrete", "metal", "bunker", "warehouse", "generator", "container",
    "ruin", "ruined", "city", "urban", "weapon", "mech",
)

REUSABILITY = {
    "props": 10,
    "environment": 10,
    "pbr_materials": 10,
    "buildings": 7,
    "weapons": 7,
    "sound_effects": 6,
    "vehicles": 6,
    "characters": 5,
    "enemies": 5,
    "music": 5,
    "hdri": 6,
    "ui": 6,
    "fonts": 6,
}

ENGINE_POINTS = {
    "GLB_STATIC_OK": 20,
    "REQUIRES_CONVERSION_CHECK": 12,
    "FUTURE_ENGINE_FEATURE": 5,
    "NOT_APPLICABLE": 10,
}


def _triangles(record: dict) -> int:
    validation = record.get("validation") or {}
    if validation.get("triangle_count"):
        return int(validation["triangle_count"])
    specs = record.get("specs") or {}
    metadata = record.get("metadata") or {}
    for value in (specs.get("triangle_count"), metadata.get("polycount"), record.get("triangle_count")):
        if value:
            return int(value)
    return 0


def _max_resolution(record: dict) -> int:
    metadata = record.get("metadata") or {}
    resolution = metadata.get("max_resolution")
    if isinstance(resolution, list) and resolution:
        return int(max(resolution))
    resolution_label = str(metadata.get("resolution") or "").upper()
    if resolution_label.startswith("8K"):
        return 8192
    if resolution_label.startswith("4K"):
        return 4096
    if resolution_label.startswith("2K"):
        return 2048
    if resolution_label.startswith("1K"):
        return 1024
    attributes = str(metadata.get("attributes") or "")
    if attributes.upper().startswith("1K"):
        return 1024
    if attributes.upper().startswith("2K"):
        return 2048
    if attributes.upper().startswith("4K"):
        return 4096
    validation = record.get("validation") or {}
    if validation.get("embedded_image_count"):
        return 1024  # bundled GLB base color is resampled to 512-1024
    return 0


def score_asset(record: dict, has_preview: bool = False) -> dict[str, Any]:
    components: dict[str, dict[str, Any]] = {}

    level = str(record.get("license_level") or "RED").upper()
    license_points = {"GREEN": 15, "YELLOW": 6, "RED": 0}.get(level, 0)
    components["license_confidence"] = {
        "score": license_points, "max": 15, "evidence": f"license_level={level}"
    }

    specs = record.get("specs") or {}
    engine = specs.get("engine_compatibility") or "NOT_APPLICABLE"
    components["technical_compatibility"] = {
        "score": ENGINE_POINTS.get(engine, 0), "max": 20, "evidence": f"engine_compatibility={engine}"
    }

    tris = _triangles(record)
    if tris == 0:
        mobile, evidence = 6, "triangle count unknown"
    elif tris <= 3000:
        mobile, evidence = 15, f"{tris} tris <= 3000"
    elif tris <= 8000:
        mobile, evidence = 12, f"{tris} tris <= 8000 prop budget"
    elif tris <= 15000:
        mobile, evidence = 6, f"{tris} tris over 8000 prop budget"
    else:
        mobile, evidence = 0, f"{tris} tris over 15000 mobile threshold"
    components["mobile_performance"] = {"score": mobile, "max": 15, "evidence": evidence}

    resolution = _max_resolution(record)
    if resolution == 0:
        tex_score, tex_evidence = 5, "texture resolution unknown"
    elif resolution <= 1024:
        tex_score, tex_evidence = 10, f"max texture {resolution}px"
    elif resolution <= 2048:
        tex_score, tex_evidence = 6, f"max texture {resolution}px"
    else:
        tex_score, tex_evidence = 2, f"max texture {resolution}px above mobile budget"
    components["texture_budget"] = {"score": tex_score, "max": 10, "evidence": tex_evidence}

    haystack = " ".join(
        [str(record.get("title", "")), " ".join(record.get("metadata", {}).get("tags", []))]
    ).lower()
    matches = sorted({word for word in ART_KEYWORDS if word in haystack})
    art_points = min(len(matches) * 4, 20)
    components["art_direction"] = {
        "score": art_points, "max": 20,
        "evidence": f"titan keywords matched: {', '.join(matches) or 'none'}",
    }

    category = str(record.get("category") or "unknown")
    reuse_points = REUSABILITY.get(category, 3)
    components["reusability"] = {"score": reuse_points, "max": 10, "evidence": f"category={category}"}

    validation = record.get("validation") or {}
    material_count = int(validation.get("material_count") or 0)
    image_count = int(validation.get("embedded_image_count") or 0)
    visual = (5 if has_preview else 0) + (3 if material_count >= 1 else 0) + (2 if image_count >= 1 else 0)
    components["visual_quality"] = {
        "score": visual, "max": 10,
        "evidence": f"preview={has_preview}, materials={material_count}, embedded_images={image_count}",
    }

    total = sum(component["score"] for component in components.values())
    return {
        "total": total,
        "max": 100,
        "components": components,
        "notes": "Score reflects evidence available at review time; rerun after validation.",
    }


def rank(records: list[dict]) -> list[dict]:
    scored = []
    for record in records:
        result = score_asset(record, bool(record.get("preview_url")))
        scored.append({"id": record.get("id"), "category": record.get("category"), **result})
    return sorted(scored, key=lambda item: item["total"], reverse=True)
