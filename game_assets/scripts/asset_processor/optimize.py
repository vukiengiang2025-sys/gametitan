"""Staging-copy optimization for GLB/glTF textures (V3).

Source files are never modified: every function writes to a new destination and
returns a before/after report.
"""
from __future__ import annotations

import json
import shutil
import struct
from io import BytesIO
from pathlib import Path

from PIL import Image

from .inspect import BIN_CHUNK, GLB_MAGIC, JSON_CHUNK, inspect_asset, read_glb

JPEG_QUALITY = 85


def _resize(data: bytes, max_dim: int) -> tuple[bytes, tuple[int, int], tuple[int, int], str]:
    with Image.open(BytesIO(data)) as image:
        before = (image.width, image.height)
        fmt = (image.format or "PNG").upper()
        if max(image.size) <= max_dim:
            return data, before, before, fmt
        image = image.copy()
        image.thumbnail((max_dim, max_dim), Image.Resampling.LANCZOS)
        after = (image.width, image.height)
        buffer = BytesIO()
        if fmt == "JPEG":
            image.convert("RGB").save(buffer, format="JPEG", quality=JPEG_QUALITY, optimize=True, progressive=False)
        elif fmt == "WEBP":
            image.save(buffer, format="WEBP", quality=JPEG_QUALITY)
        else:
            image.save(buffer, format="PNG", optimize=True)
            fmt = "PNG"
        return buffer.getvalue(), before, after, fmt


def _pad(data: bytes, alignment: int = 4, pad_byte: bytes = b"\x00") -> bytes:
    remainder = len(data) % alignment
    return data if remainder == 0 else data + pad_byte * (alignment - remainder)


def optimize_glb(source: Path, destination: Path, max_texture: int = 512) -> dict:
    if source.resolve() == destination.resolve():
        raise ValueError("destination must differ from source")
    document, binary = read_glb(source)
    before = inspect_asset(source)
    buffers = document.get("buffers", [])
    if len(buffers) != 1:
        raise ValueError(f"{source.name}: expected a single embedded buffer")

    image_views = {
        image["bufferView"]: index
        for index, image in enumerate(document.get("images", []))
        if "bufferView" in image
    }
    views = document.get("bufferViews", [])
    new_binary = bytearray()
    replacements: list[dict] = []
    for view_index, view in enumerate(views):
        start = view.get("byteOffset", 0)
        length = view["byteLength"]
        payload = binary[start:start + length]
        if view_index in image_views:
            image_index = image_views[view_index]
            resized, size_before, size_after, fmt = _resize(payload, max_texture)
            if resized != payload:
                payload = resized
                document["images"][image_index]["mimeType"] = (
                    "image/jpeg" if fmt == "JPEG" else "image/webp" if fmt == "WEBP" else "image/png"
                )
                replacements.append(
                    {"image": image_index, "before": list(size_before), "after": list(size_after),
                     "bytes_before": len(binary[start:start + length]), "bytes_after": len(payload)}
                )
        view["byteOffset"] = len(new_binary)
        view["byteLength"] = len(payload)
        new_binary.extend(_pad(payload))

    buffers[0]["byteLength"] = len(new_binary)
    json_bytes = _pad(json.dumps(document, separators=(",", ":"), ensure_ascii=False).encode("utf-8"), 4, b" ")
    binary_bytes = _pad(bytes(new_binary), 4)

    total = 12 + 8 + len(json_bytes) + 8 + len(binary_bytes)
    destination.parent.mkdir(parents=True, exist_ok=True)
    with destination.open("wb") as handle:
        handle.write(struct.pack("<III", GLB_MAGIC, 2, total))
        handle.write(struct.pack("<II", len(json_bytes), JSON_CHUNK))
        handle.write(json_bytes)
        handle.write(struct.pack("<II", len(binary_bytes), BIN_CHUNK))
        handle.write(binary_bytes)

    after = inspect_asset(destination)
    if after["triangles"] != before["triangles"]:
        destination.unlink(missing_ok=True)
        raise ValueError(f"{source.name}: triangle count changed during optimization")
    if after["images"] != before["images"]:
        destination.unlink(missing_ok=True)
        raise ValueError(f"{source.name}: image count changed during optimization")

    return {
        "source": str(source),
        "destination": str(destination),
        "kind": "glb",
        "max_texture": max_texture,
        "bytes_before": before["file_bytes"],
        "bytes_after": after["file_bytes"],
        "texture_replacements": replacements,
        "triangles": after["triangles"],
        "before_issues": before["issues"],
        "after_issues": after["issues"],
    }


def optimize_gltf_dir(source_gltf: Path, destination_dir: Path, max_texture: int = 512) -> dict:
    if source_gltf.suffix.lower() != ".gltf":
        raise ValueError("expected a .gltf entry file")
    if destination_dir.resolve() == source_gltf.parent.resolve():
        raise ValueError("destination must differ from the source directory")
    before = inspect_asset(source_gltf)
    document = json.loads(source_gltf.read_text(encoding="utf-8"))
    destination_dir.mkdir(parents=True, exist_ok=True)
    copied: list[str] = []
    replacements: list[dict] = []

    for buffer in document.get("buffers", []):
        uri = buffer.get("uri")
        if not uri or uri.startswith("data:"):
            continue
        target = destination_dir / uri
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(source_gltf.parent / uri, target)
        copied.append(uri)

    for index, image in enumerate(document.get("images", [])):
        uri = image.get("uri")
        if not uri or uri.startswith("data:"):
            continue
        source_path = source_gltf.parent / uri
        if not source_path.is_file():
            continue
        data, size_before, size_after, fmt = _resize(source_path.read_bytes(), max_texture)
        target = destination_dir / uri
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        copied.append(uri)
        if data != source_path.read_bytes():
            replacements.append({"image": index, "before": list(size_before), "after": list(size_after),
                                 "bytes_before": source_path.stat().st_size, "bytes_after": len(data)})

    shutil.copy2(source_gltf, destination_dir / source_gltf.name)
    after = inspect_asset(destination_dir / source_gltf.name)
    if after["triangles"] != before["triangles"]:
        raise ValueError("triangle count changed during glTF optimization")

    return {
        "source": str(source_gltf),
        "destination": str(destination_dir / source_gltf.name),
        "kind": "gltf",
        "max_texture": max_texture,
        "bytes_before": before["file_bytes"],
        "bytes_after": after["file_bytes"],
        "texture_replacements": replacements,
        "copied_files": copied,
        "triangles": after["triangles"],
        "before_issues": before["issues"],
        "after_issues": after["issues"],
    }
