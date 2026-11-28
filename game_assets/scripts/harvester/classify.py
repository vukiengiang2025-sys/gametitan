"""Deterministic classification of harvested assets (no LLM context spent on files)."""
from __future__ import annotations

from pathlib import PurePosixPath
from typing import Any

CATEGORY_KEYWORDS = {
    "weapons": ("gun", "rifle", "cannon", "launcher", "sword", "weapon", "blade"),
    "characters": ("character", "human", "pilot", "soldier"),
    "enemies": ("enemy", "monster", "drone", "robot"),
    "bosses": ("boss", "colossus", "titan"),
    "props": ("barrel", "crate", "box", "shelf", "generator", "toolbox", "radio", "prop"),
    "vehicles": ("vehicle", "car", "tank", "truck", "ship", "aircraft"),
    "buildings": ("building", "house", "warehouse", "container", "structure"),
    "environment": ("terrain", "tree", "rock", "ground", "road", "landscape"),
    "ui": ("ui", "hud", "menu", "icon"),
    "fonts": ("font", "typeface"),
    "music": ("music", "soundtrack"),
    "sound_effects": ("sfx", "sound", "explosion", "laser", "shoot"),
    "pbr_materials": ("material", "pbr", "concrete", "metal", "asphalt", "fabric"),
    "hdri": ("hdri", "environment map"),
    "animation": ("animation", "anim", "rig"),
    "vfx": ("vfx", "particle", "effect"),
}

MODEL_EXTS = {".glb", ".gltf", ".fbx", ".obj", ".blend", ".usd", ".usdz"}
TEXTURE_EXTS = {".png", ".jpg", ".jpeg", ".exr", ".hdr", ".ktx", ".tga", ".webp"}
AUDIO_EXTS = {".ogg", ".wav", ".mp3", ".flac"}
ARCHIVE_EXTS = {".zip", ".7z", ".tar", ".gz", ".tgz"}

# Triangles per asset that fit the Redmi 15 5G GLES budget with the current renderer.
PROP_BUDGET_TRIS = 8_000
NODE_BUDGET_STATIC = 1


def infer_category(title: str, tags: list[str] | None = None, declared: str = "") -> str:
    haystack = " ".join([title.lower(), " ".join(tags or []), declared.lower()])
    scores = {
        category: sum(1 for word in words if word in haystack)
        for category, words in CATEGORY_KEYWORDS.items()
    }
    best = max(scores, key=lambda category: scores[category])
    return best if scores[best] > 0 else "unknown"


def infer_format(url_or_name: str) -> str:
    suffix = PurePosixPath(url_or_name.split("?")[0]).suffix.lower()
    return suffix.lstrip(".") or "unknown"


def is_archive(fmt: str) -> bool:
    return f".{fmt}" in ARCHIVE_EXTS


def assess_asset(metadata: dict[str, Any]) -> dict[str, Any]:
    """Derive dimensionality, rig state, engine compatibility and mobile fit."""
    fmt = str(metadata.get("file_format") or "unknown").lower()
    triangles = int(metadata.get("triangle_count") or 0)
    nodes = int(metadata.get("node_count") or 0)
    rigged = bool(metadata.get("rigged")) or bool(metadata.get("animation_count"))

    if fmt in {ext.lstrip(".") for ext in MODEL_EXTS}:
        dimension = "3d"
    elif fmt in {ext.lstrip(".") for ext in TEXTURE_EXTS}:
        dimension = "2d"
    elif fmt in {ext.lstrip(".") for ext in AUDIO_EXTS}:
        dimension = "audio"
    else:
        dimension = "unknown"

    if dimension != "3d":
        engine = "NOT_APPLICABLE"
    elif rigged or (nodes and nodes > NODE_BUDGET_STATIC):
        engine = "FUTURE_ENGINE_FEATURE"
    elif nodes == NODE_BUDGET_STATIC:
        engine = "GLB_STATIC_OK"
    else:
        engine = "REQUIRES_CONVERSION_CHECK"

    if triangles and triangles <= PROP_BUDGET_TRIS:
        mobile = "FITS_PROP_BUDGET"
    elif triangles:
        mobile = "OVER_PROP_BUDGET"
    else:
        mobile = "UNKNOWN"

    return {
        "dimension": dimension,
        "rigged": rigged or None,
        "engine_compatibility": engine,
        "mobile_suitability": mobile,
    }
