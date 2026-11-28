#!/usr/bin/env python3
"""Convert selected static GLB 2.0 meshes into TitanGLRenderer's packed GLES format.

The converter intentionally accepts only static, single-node, triangle GLBs with
POSITION/NORMAL/TEXCOORD_0 and an embedded base-color texture. It does not alter
the source GLB; generated files are runtime derivatives for the existing GLES
renderer, not a replacement for the original PBR assets in the asset library.

Runtime mesh format: b'TMSH' + little-endian uint32 version + uint32 vertex_count
+ vertex_count records of 12 little-endian float32 values:
[x,y,z, nx,ny,nz, r,g,b, emissive, u, 1-v].
"""
from __future__ import annotations

import argparse
import io
import json
import struct
from pathlib import Path

from PIL import Image

GLB_MAGIC = 0x46546C67
JSON_CHUNK = 0x4E4F534A
BIN_CHUNK = 0x004E4942
COMPONENTS = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4}
COMPONENT_FORMATS = {5121: ("B", 1), 5123: ("H", 2), 5125: ("I", 4), 5126: ("f", 4)}


def read_glb(path: Path) -> tuple[dict, bytes]:
    data = path.read_bytes()
    if len(data) < 20:
        raise ValueError(f"{path}: too short to be a GLB")
    magic, version, declared_size = struct.unpack_from("<III", data, 0)
    if magic != GLB_MAGIC or version != 2 or declared_size != len(data):
        raise ValueError(f"{path}: invalid GLB 2.0 header")
    offset = 12
    document = None
    binary = None
    while offset < len(data):
        length, chunk_type = struct.unpack_from("<II", data, offset)
        offset += 8
        chunk = data[offset:offset + length]
        if len(chunk) != length:
            raise ValueError(f"{path}: truncated GLB chunk")
        offset += length
        if chunk_type == JSON_CHUNK:
            document = json.loads(chunk.decode("utf-8").rstrip(" \0\t\r\n"))
        elif chunk_type == BIN_CHUNK:
            binary = chunk
    if document is None or binary is None:
        raise ValueError(f"{path}: missing JSON or BIN chunk")
    return document, binary


def accessor_values(document: dict, binary: bytes, accessor_index: int) -> list[tuple]:
    accessor = document["accessors"][accessor_index]
    if "sparse" in accessor:
        raise ValueError("Sparse accessors are not supported by the GLES packer")
    component_type = accessor["componentType"]
    fmt, component_size = COMPONENT_FORMATS[component_type]
    width = COMPONENTS[accessor["type"]]
    count = accessor["count"]
    view = document["bufferViews"][accessor["bufferView"]]
    stride = view.get("byteStride", component_size * width)
    start = view.get("byteOffset", 0) + accessor.get("byteOffset", 0)
    rows = []
    for index in range(count):
        row_start = start + index * stride
        row = struct.unpack_from("<" + fmt * width, binary, row_start)
        if accessor.get("normalized", False) and component_type != 5126:
            if component_type == 5121:
                row = tuple(value / 255.0 for value in row)
            elif component_type == 5123:
                row = tuple(value / 65535.0 for value in row)
            else:
                raise ValueError("Normalized signed/integer accessor is not supported")
        rows.append(row)
    return rows


def extract_base_color(document: dict, binary: bytes, primitive: dict, output: Path, stem: str) -> tuple[str | None, tuple[float, float, float]]:
    material_index = primitive.get("material")
    if material_index is None:
        return None, (1.0, 1.0, 1.0)
    material = document.get("materials", [])[material_index]
    pbr = material.get("pbrMetallicRoughness", {})
    factor = pbr.get("baseColorFactor", [1.0, 1.0, 1.0, 1.0])
    color = tuple(float(factor[i]) for i in range(3))
    texture_info = pbr.get("baseColorTexture")
    if texture_info is None:
        return None, color
    texture = document["textures"][texture_info["index"]]
    image = document["images"][texture["source"]]
    if "bufferView" not in image:
        raise ValueError("Only embedded GLB images are supported")
    view = document["bufferViews"][image["bufferView"]]
    image_bytes = binary[view.get("byteOffset", 0):view.get("byteOffset", 0) + view["byteLength"]]
    if not image_bytes:
        raise ValueError("Empty embedded base-color image")
    image_path = output / f"{stem}_base.jpg"
    with Image.open(io.BytesIO(image_bytes)) as source:
        converted = source.convert("RGB")
        converted.thumbnail((512, 512), Image.Resampling.LANCZOS)
        converted.save(image_path, format="JPEG", quality=88, optimize=True, progressive=False)
    return image_path.name, color


def convert(path: Path, output: Path, stem: str) -> dict:
    document, binary = read_glb(path)
    if document.get("skins") or document.get("animations"):
        raise ValueError(f"{path}: animated/skinned assets are excluded from static scenery")
    nodes = document.get("nodes", [])
    if len(nodes) != 1 or nodes[0].get("children"):
        raise ValueError(f"{path}: expected a single static root node")
    if any(key in nodes[0] for key in ("matrix", "translation", "rotation", "scale")):
        raise ValueError(f"{path}: root transforms must be baked before packing")
    mesh_index = nodes[0].get("mesh")
    if mesh_index is None:
        raise ValueError(f"{path}: root node has no mesh")

    output.mkdir(parents=True, exist_ok=True)
    packed_vertices: list[float] = []
    triangle_count = 0
    texture_names: list[str] = []
    for primitive_index, primitive in enumerate(document["meshes"][mesh_index]["primitives"]):
        if primitive.get("mode", 4) != 4:
            raise ValueError(f"{path}: only TRIANGLES primitives are supported")
        attributes = primitive["attributes"]
        if not all(name in attributes for name in ("POSITION", "NORMAL", "TEXCOORD_0")):
            raise ValueError(f"{path}: requires POSITION, NORMAL and TEXCOORD_0")
        positions = accessor_values(document, binary, attributes["POSITION"])
        normals = accessor_values(document, binary, attributes["NORMAL"])
        uvs = accessor_values(document, binary, attributes["TEXCOORD_0"])
        if not (len(positions) == len(normals) == len(uvs)):
            raise ValueError(f"{path}: mismatched vertex attribute counts")
        if "indices" in primitive:
            indices = [int(row[0]) for row in accessor_values(document, binary, primitive["indices"])]
        else:
            indices = list(range(len(positions)))
        if len(indices) % 3:
            raise ValueError(f"{path}: triangle index count is not divisible by 3")
        texture_name, color = extract_base_color(document, binary, primitive, output, f"{stem}_mat{primitive_index}")
        if texture_name:
            texture_names.append(texture_name)
        for vertex_index in indices:
            px, py, pz = positions[vertex_index]
            nx, ny, nz = normals[vertex_index]
            u, v = uvs[vertex_index]
            packed_vertices.extend((
                float(px), float(py), float(pz),
                float(nx), float(ny), float(nz),
                color[0], color[1], color[2], 0.0,
                float(u), float(1.0 - v),
            ))
        triangle_count += len(indices) // 3

    vertex_count = len(packed_vertices) // 12
    if vertex_count == 0:
        raise ValueError(f"{path}: no triangle vertices found")
    mesh_path = output / f"{stem}.mesh"
    with mesh_path.open("wb") as file:
        file.write(b"TMSH")
        file.write(struct.pack("<II", 1, vertex_count))
        file.write(struct.pack("<" + "f" * len(packed_vertices), *packed_vertices))
    return {
        "source": path.as_posix(),
        "mesh": mesh_path.name,
        "textures": texture_names,
        "vertices": vertex_count,
        "triangles": triangle_count,
        "mesh_bytes": mesh_path.stat().st_size,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source-dir", type=Path, default=Path("game_assets/processed"))
    parser.add_argument("--output-dir", type=Path, default=Path("app/src/main/assets/scenery"))
    args = parser.parse_args()
    assets = (
        ("environments/Barrel_02_1k.glb", "barrel_02"),
        ("environments/utility_box_02_1k.glb", "utility_box_02"),
        ("environments/steel_frame_shelves_01_1k.glb", "steel_frame_shelves_01"),
        ("props/Barrel_01_1k.glb", "barrel_01"),
        ("props/utility_box_01_1k.glb", "utility_box_01"),
        ("props/plastic_crate_02_1k.glb", "plastic_crate_02"),
        ("props/barrel_03_1k.glb", "barrel_03"),
    )
    for relative_path, stem in assets:
        result = convert(args.source_dir / relative_path, args.output_dir, stem)
        print(json.dumps(result, ensure_ascii=False))


if __name__ == "__main__":
    main()
