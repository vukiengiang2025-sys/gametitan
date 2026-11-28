"""Structural inspection for GLB/glTF assets (V3). Read-only analysis."""
from __future__ import annotations

import json
import struct
from io import BytesIO
from pathlib import Path
from typing import Any

from PIL import Image

GLB_MAGIC = 0x46546C67
JSON_CHUNK = 0x4E4F534A
BIN_CHUNK = 0x004E4942
PROP_TRI_BUDGET = 8_000
MOBILE_TEX_BUDGET = 1024


class AssetParseError(ValueError):
    pass


def read_glb(path: Path) -> tuple[dict, bytes]:
    data = path.read_bytes()
    if len(data) < 20:
        raise AssetParseError(f"{path}: too short to be GLB")
    magic, version, declared = struct.unpack_from("<III", data, 0)
    if magic != GLB_MAGIC or version != 2 or declared != len(data):
        raise AssetParseError(f"{path}: invalid GLB 2.0 header")
    offset = 12
    document = None
    binary = b""
    while offset < len(data):
        length, chunk_type = struct.unpack_from("<II", data, offset)
        offset += 8
        chunk = data[offset:offset + length]
        if len(chunk) != length:
            raise AssetParseError(f"{path}: truncated chunk")
        offset += length
        if chunk_type == JSON_CHUNK:
            document = json.loads(chunk.decode("utf-8").rstrip(" \0\t\r\n"))
        elif chunk_type == BIN_CHUNK:
            binary = chunk
    if document is None:
        raise AssetParseError(f"{path}: missing JSON chunk")
    return document, binary


def load_asset(path: Path) -> dict[str, Any]:
    suffix = path.suffix.lower()
    if suffix == ".glb":
        document, binary = read_glb(path)
        return {"document": document, "binary": binary, "base_dir": path.parent, "kind": "glb"}
    if suffix == ".gltf":
        document = json.loads(path.read_text(encoding="utf-8"))
        binary = b""
        for buffer in document.get("buffers", []):
            uri = buffer.get("uri")
            if uri and not uri.startswith("data:"):
                buffer_path = path.parent / uri
                if buffer_path.is_file():
                    binary = buffer_path.read_bytes()
                    break
        return {"document": document, "binary": binary, "base_dir": path.parent, "kind": "gltf"}
    raise AssetParseError(f"{path}: unsupported format (expected .glb or .gltf)")


def _image_bytes(image: dict, binary: bytes, base_dir: Path, kind: str) -> bytes | None:
    if "bufferView" in image and kind == "glb":
        return None  # resolved by the caller with the document's bufferViews
    uri = image.get("uri")
    if not uri or uri.startswith("data:"):
        return None
    candidate = (base_dir / uri).resolve()
    if base_dir.resolve() not in candidate.parents:
        return None
    return candidate.read_bytes() if candidate.is_file() else None


def _dimensions(data: bytes) -> tuple[int, int, str, str] | None:
    try:
        with Image.open(BytesIO(data)) as image:
            return image.width, image.height, image.format or "unknown", image.mode
    except Exception:
        return None


def _glb_image_bytes(image: dict, document: dict, binary: bytes) -> bytes | None:
    view_index = image.get("bufferView")
    if view_index is None:
        return None
    view = document["bufferViews"][view_index]
    start = view.get("byteOffset", 0)
    return binary[start:start + view["byteLength"]]


def inspect_asset(path: Path) -> dict[str, Any]:
    asset = load_asset(path)
    document = asset["document"]
    binary = asset["binary"]
    base_dir = asset["base_dir"]
    kind = asset["kind"]
    issues: list[str] = []

    accessors = document.get("accessors", [])
    meshes = document.get("meshes", [])
    materials = document.get("materials", [])
    textures = document.get("textures", [])
    images = document.get("images", [])
    buffer_views = document.get("bufferViews", [])
    nodes = document.get("nodes", [])

    triangles = 0
    primitives = 0
    has_uv = False
    for mesh in meshes:
        for primitive in mesh.get("primitives", []):
            primitives += 1
            attributes = primitive.get("attributes", {})
            if "TEXCOORD_0" in attributes:
                has_uv = True
            if "indices" in primitive and primitive["indices"] < len(accessors):
                triangles += accessors[primitive["indices"]].get("count", 0) // 3
            elif "POSITION" in attributes and attributes["POSITION"] < len(accessors):
                triangles += accessors[attributes["POSITION"]].get("count", 0) // 3

    texture_reports = []
    max_texture = 0
    for index, image in enumerate(images):
        data = (
            _glb_image_bytes(image, document, binary)
            if kind == "glb"
            else _image_bytes(image, binary, base_dir, kind)
        )
        if data is None:
            issues.append(f"image[{index}] has no readable data (uri={image.get('uri')!r})")
            texture_reports.append({"index": index, "uri": image.get("uri"), "status": "MISSING"})
            continue
        dims = _dimensions(data)
        if dims is None:
            issues.append(f"image[{index}] is not a decodable image")
            texture_reports.append({"index": index, "status": "UNDECODABLE"})
            continue
        width, height, fmt, mode = dims
        max_texture = max(max_texture, width, height)
        texture_reports.append(
            {"index": index, "width": width, "height": height, "format": fmt, "mode": mode,
             "bytes": len(data), "status": "OK"}
        )

    for index, texture in enumerate(textures):
        source = texture.get("source")
        if source is None or source >= len(images):
            issues.append(f"texture[{index}] points to missing image source")
    for index, primitive in enumerate(p for mesh in meshes for p in mesh.get("primitives", [])):
        material = primitive.get("material")
        if material is not None and material >= len(materials):
            issues.append(f"primitive[{index}] references missing material {material}")

    if triangles > 15_000:
        issues.append(f"{triangles} triangles exceed the 15k mobile threshold")
    elif triangles > PROP_TRI_BUDGET:
        issues.append(f"{triangles} triangles exceed the 8k prop budget")
    if max_texture > MOBILE_TEX_BUDGET:
        issues.append(f"texture {max_texture}px exceeds the {MOBILE_TEX_BUDGET}px mobile budget")
    if not has_uv:
        issues.append("no TEXCOORD_0 attribute; textured rendering is not possible")

    return {
        "path": str(path),
        "kind": kind,
        "file_bytes": path.stat().st_size,
        "nodes": len(nodes),
        "meshes": len(meshes),
        "primitives": primitives,
        "materials": len(materials),
        "textures": len(textures),
        "images": len(images),
        "buffer_views": len(buffer_views),
        "skins": len(document.get("skins", [])),
        "animations": len(document.get("animations", [])),
        "triangles": triangles,
        "has_uv": has_uv,
        "max_texture_px": max_texture,
        "texture_reports": texture_reports,
        "issues": issues,
        "budget": {
            "triangles_ok": triangles <= PROP_TRI_BUDGET,
            "texture_ok": max_texture <= MOBILE_TEX_BUDGET,
            "static_single_node": len(nodes) == 1 and not document.get("skins"),
        },
    }
