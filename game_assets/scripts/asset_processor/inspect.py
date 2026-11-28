"""Structural inspection for GLB/glTF assets (V3). Read-only analysis."""
from __future__ import annotations

import json
import math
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


_COMPONENT_FORMATS = {5120: ("b", 1), 5121: ("B", 1), 5122: ("h", 2), 5123: ("H", 2), 5125: ("I", 4), 5126: ("f", 4)}
_TYPE_WIDTHS = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4}


def _read_accessor_values(document: dict, binary: bytes, accessor_index: int, limit: int = 200_000) -> list[tuple]:
    accessor = document["accessors"][accessor_index]
    view = document["bufferViews"][accessor["bufferView"]]
    fmt, component_size = _COMPONENT_FORMATS[accessor["componentType"]]
    width = _TYPE_WIDTHS[accessor["type"]]
    stride = view.get("byteStride", component_size * width)
    start = view.get("byteOffset", 0) + accessor.get("byteOffset", 0)
    count = min(int(accessor.get("count", 0)), limit)
    rows = []
    for index in range(count):
        rows.append(struct.unpack_from("<" + fmt * width, binary, start + index * stride))
    return rows


def inspect_asset(path: Path) -> dict[str, Any]:
    asset = load_asset(path)
    document = asset["document"]
    binary = asset["binary"]
    base_dir = asset["base_dir"]
    kind = asset["kind"]
    issues: list[str] = []
    warnings: list[str] = []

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
    for mesh_index, mesh in enumerate(meshes):
        for primitive_index, primitive in enumerate(mesh.get("primitives", [])):
            primitives += 1
            attributes = primitive.get("attributes", {})
            if "TEXCOORD_0" in attributes:
                has_uv = True
            if "indices" in primitive and primitive["indices"] < len(accessors):
                triangles += accessors[primitive["indices"]].get("count", 0) // 3
            elif "POSITION" in attributes and attributes["POSITION"] < len(accessors):
                triangles += accessors[attributes["POSITION"]].get("count", 0) // 3

            pos_index = attributes.get("POSITION")
            if binary and pos_index is not None and pos_index < len(accessors):
                try:
                    values = _read_accessor_values(document, binary, pos_index)
                    if any(not math.isfinite(component) for row in values for component in row):
                        issues.append(f"mesh[{mesh_index}].primitive[{primitive_index}] has non-finite positions")
                except (struct.error, KeyError, IndexError):
                    issues.append(f"mesh[{mesh_index}].primitive[{primitive_index}] POSITION data is unreadable")

            index_accessor = primitive.get("indices")
            if (
                binary
                and pos_index is not None
                and index_accessor is not None
                and pos_index < len(accessors)
                and index_accessor < len(accessors)
            ):
                try:
                    indices = [row[0] for row in _read_accessor_values(document, binary, index_accessor)]
                    vertex_count = int(accessors[pos_index].get("count", 0))
                    if indices and max(indices) >= vertex_count:
                        issues.append(
                            f"mesh[{mesh_index}].primitive[{primitive_index}] index {max(indices)} "
                            f"exceeds vertex count {vertex_count}"
                        )
                except (struct.error, KeyError, IndexError):
                    issues.append(f"mesh[{mesh_index}].primitive[{primitive_index}] index data is unreadable")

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

    # --- spec-level validation -------------------------------------------------
    declared = int((document.get("buffers") or [{}])[0].get("byteLength") or len(binary))
    for index, view in enumerate(buffer_views):
        start = view.get("byteOffset", 0)
        end = start + view.get("byteLength", 0)
        if end > declared:
            issues.append(f"bufferView[{index}] exceeds buffer length ({end} > {declared})")

    stride_map = {5120: 1, 5121: 1, 5122: 2, 5123: 2, 5125: 4, 5126: 4}
    width_map = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4}
    for index, accessor in enumerate(accessors):
        view_index = accessor.get("bufferView")
        if view_index is None or view_index >= len(buffer_views):
            if accessor.get("count", 0) > 0:
                issues.append(f"accessor[{index}] has no valid bufferView")
            continue
        component = accessor.get("componentType")
        width = width_map.get(accessor.get("type", ""), 0)
        if component not in stride_map or width == 0:
            issues.append(f"accessor[{index}] has unsupported componentType/type")
            continue
        size = stride_map[component] * width
        view = buffer_views[view_index]
        stride = view.get("byteStride") or size
        count = accessor.get("count", 0)
        needed = accessor.get("byteOffset", 0) + max(count - 1, 0) * stride + size
        if needed > view.get("byteLength", 0):
            issues.append(f"accessor[{index}] exceeds its bufferView ({needed} > {view.get('byteLength', 0)})")

    for index, node in enumerate(nodes):
        for child in node.get("children", []):
            if child >= len(nodes):
                issues.append(f"node[{index}] references missing child {child}")
        if node.get("mesh") is not None and node["mesh"] >= len(meshes):
            issues.append(f"node[{index}] references missing mesh {node['mesh']}")

    # Node cycles make traversal recursive forever.
    state = [0] * len(nodes)  # 0 unvisited, 1 in-stack, 2 done

    def visit(node_index: int) -> bool:
        if state[node_index] == 1:
            return True
        if state[node_index] == 2:
            return False
        state[node_index] = 1
        for child in nodes[node_index].get("children", []):
            if child < len(nodes) and visit(child):
                return True
        state[node_index] = 2
        return False

    if any(visit(index) for index in range(len(nodes)) if state[index] == 0):
        issues.append("node hierarchy contains a cycle")

    referenced_images = {texture.get("source") for texture in textures}
    for index in range(len(images)):
        if index not in referenced_images:
            warnings.append(f"image[{index}] is not referenced by any texture")

    for mesh_index, mesh in enumerate(meshes):
        for primitive_index, primitive in enumerate(mesh.get("primitives", [])):
            if primitive.get("mode", 4) != 4:
                warnings.append(
                    f"mesh[{mesh_index}].primitive[{primitive_index}] is not TRIANGLES"
                )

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
        "warnings": warnings,
        "budget": {
            "triangles_ok": triangles <= PROP_TRI_BUDGET,
            "texture_ok": max_texture <= MOBILE_TEX_BUDGET,
            "static_single_node": len(nodes) == 1 and not document.get("skins"),
        },
    }
