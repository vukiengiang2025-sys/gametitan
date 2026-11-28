#!/usr/bin/env python3
"""Offline tests for Asset Processing V3 (GLB/glTF inspect + optimize copies)."""
from __future__ import annotations

import hashlib
import json
import struct
import sys
import tempfile
import unittest
from io import BytesIO
from pathlib import Path

from PIL import Image

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from asset_processor import AssetParseError, inspect_asset, optimize_glb, optimize_gltf_dir, read_glb  # noqa: E402

GLB_MAGIC = 0x46546C67
JSON_CHUNK = 0x4E4F534A
BIN_CHUNK = 0x004E4942


def _png(size: int) -> bytes:
    buffer = BytesIO()
    Image.new("RGB", (size, size), (12, 24, 36)).save(buffer, format="PNG")
    return buffer.getvalue()


def _pad(data: bytes, byte: bytes = b"\x00") -> bytes:
    return data + byte * ((4 - len(data) % 4) % 4)


def build_glb(path: Path, texture_size: int = 2048, indices: tuple[int, int, int] = (0, 1, 2),
              nan_position: bool = False) -> Path:
    coords = [0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0, 0.0]
    if nan_position:
        coords[0] = float("nan")
    positions = struct.pack("<9f", *coords)
    indices = struct.pack("<3H", *indices)
    image = _png(texture_size)
    binary = _pad(positions) + _pad(indices) + _pad(image)
    view_pos = {"buffer": 0, "byteOffset": 0, "byteLength": len(positions)}
    view_idx = {"buffer": 0, "byteOffset": len(_pad(positions)), "byteLength": len(indices)}
    image_offset = len(_pad(positions)) + len(_pad(indices))
    view_img = {"buffer": 0, "byteOffset": image_offset, "byteLength": len(image)}
    document = {
        "asset": {"version": "2.0"},
        "scene": 0,
        "scenes": [{"nodes": [0]}],
        "nodes": [{"mesh": 0}],
        "meshes": [{"primitives": [{"attributes": {"POSITION": 0}, "indices": 1, "material": 0}]}],
        "materials": [{"pbrMetallicRoughness": {"baseColorTexture": {"index": 0}}}],
        "textures": [{"source": 0}],
        "images": [{"bufferView": 2, "mimeType": "image/png"}],
        "accessors": [
            {"bufferView": 0, "componentType": 5126, "count": 3, "type": "VEC3"},
            {"bufferView": 1, "componentType": 5123, "count": 3, "type": "SCALAR"},
        ],
        "bufferViews": [view_pos, view_idx, view_img],
        "buffers": [{"byteLength": len(binary)}],
    }
    json_bytes = _pad(json.dumps(document, separators=(",", ":")).encode("utf-8"), b" ")
    binary_bytes = _pad(binary)
    total = 12 + 8 + len(json_bytes) + 8 + len(binary_bytes)
    with path.open("wb") as handle:
        handle.write(struct.pack("<III", GLB_MAGIC, 2, total))
        handle.write(struct.pack("<II", len(json_bytes), JSON_CHUNK))
        handle.write(json_bytes)
        handle.write(struct.pack("<II", len(binary_bytes), BIN_CHUNK))
        handle.write(binary_bytes)
    return path


class InspectTest(unittest.TestCase):
    def test_inspect_reports_geometry_textures_and_budget(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            path = build_glb(Path(tmp) / "asset.glb")
            report = inspect_asset(path)
            self.assertEqual(report["triangles"], 1)
            self.assertEqual(report["images"], 1)
            self.assertEqual(report["max_texture_px"], 2048)
            self.assertTrue(any("texture" in issue for issue in report["issues"]))
            self.assertFalse(report["budget"]["texture_ok"])
            self.assertFalse(report["has_uv"])

    def test_invalid_glb_raises(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "broken.glb"
            path.write_bytes(b"not a glb")
            with self.assertRaises(AssetParseError):
                inspect_asset(path)

    def test_missing_external_texture_is_detected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            gltf = Path(tmp) / "asset.gltf"
            gltf.write_text(json.dumps({
                "asset": {"version": "2.0"},
                "images": [{"uri": "missing.png"}],
                "textures": [{"source": 0}],
                "meshes": [],
            }), encoding="utf-8")
            report = inspect_asset(gltf)
            self.assertTrue(any("MISSING" in row["status"] for row in report["texture_reports"]))
            self.assertTrue(any("image[0]" in issue for issue in report["issues"]))


class SpecValidationTest(unittest.TestCase):
    def test_out_of_range_index_is_reported(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            path = build_glb(Path(tmp) / "bad_index.glb", texture_size=64, indices=(0, 1, 9))
            report = inspect_asset(path)
            self.assertTrue(any("exceeds vertex count" in issue for issue in report["issues"]))

    def test_non_finite_positions_are_reported(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            path = build_glb(Path(tmp) / "nan.glb", texture_size=64, nan_position=True)
            report = inspect_asset(path)
            self.assertTrue(any("non-finite" in issue for issue in report["issues"]))

    def test_unused_image_is_a_warning(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            gltf = Path(tmp) / "asset.gltf"
            gltf.write_text(json.dumps({
                "asset": {"version": "2.0"},
                "images": [{"uri": "a.png"}, {"uri": "b.png"}],
                "textures": [{"source": 0}],
                "meshes": [],
            }), encoding="utf-8")
            report = inspect_asset(gltf)
            self.assertTrue(any("image[1]" in warning for warning in report["warnings"]))

    def test_node_cycle_is_reported(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            gltf = Path(tmp) / "cycle.gltf"
            gltf.write_text(json.dumps({
                "asset": {"version": "2.0"},
                "nodes": [{"children": [1]}, {"children": [0]}],
                "meshes": [],
            }), encoding="utf-8")
            report = inspect_asset(gltf)
            self.assertTrue(any("cycle" in issue for issue in report["issues"]))

    def test_clean_asset_has_no_warnings(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            path = build_glb(Path(tmp) / "clean.glb", texture_size=64)
            report = inspect_asset(path)
            self.assertEqual(report["warnings"], [])


class OptimizeGlbTest(unittest.TestCase):
    def test_texture_resized_without_touching_geometry(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            source = build_glb(Path(tmp) / "source.glb")
            source_hash = hashlib.sha256(source.read_bytes()).hexdigest()
            destination = Path(tmp) / "out" / "optimized.glb"
            report = optimize_glb(source, destination, max_texture=512)

            self.assertTrue(destination.is_file())
            self.assertLess(report["bytes_after"], report["bytes_before"])
            self.assertEqual(report["triangles"], 1)
            self.assertEqual(report["texture_replacements"][0]["after"], [512, 512])
            self.assertEqual(hashlib.sha256(source.read_bytes()).hexdigest(), source_hash)

            before_doc, before_bin = read_glb(source)
            after_doc, after_bin = read_glb(destination)
            for view_index in (0, 1):  # positions and indices must be byte-identical
                before_view = before_doc["bufferViews"][view_index]
                after_view = after_doc["bufferViews"][view_index]
                before = before_bin[before_view["byteOffset"]:before_view["byteOffset"] + before_view["byteLength"]]
                after = after_bin[after_view["byteOffset"]:after_view["byteOffset"] + after_view["byteLength"]]
                self.assertEqual(before, after)

            image_view = after_doc["bufferViews"][2]
            image_bytes = after_bin[image_view["byteOffset"]:image_view["byteOffset"] + image_view["byteLength"]]
            with Image.open(BytesIO(image_bytes)) as image:
                self.assertEqual(max(image.size), 512)

    def test_destination_must_differ_from_source(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            source = build_glb(Path(tmp) / "source.glb", texture_size=64)
            with self.assertRaises(ValueError):
                optimize_glb(source, source)

    def test_small_texture_is_not_reencoded(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            source = build_glb(Path(tmp) / "source.glb", texture_size=64)
            report = optimize_glb(source, Path(tmp) / "out.glb", max_texture=512)
            self.assertEqual(report["texture_replacements"], [])


class OptimizeGltfTest(unittest.TestCase):
    def test_directory_copy_resizes_textures_and_keeps_bin(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            source_dir = Path(tmp) / "src"
            source_dir.mkdir()
            (source_dir / "asset.bin").write_bytes(struct.pack("<9f", *([1.0] * 9)))
            image_path = source_dir / "textures" / "diff.png"
            image_path.parent.mkdir()
            image_path.write_bytes(_png(1024))
            gltf = source_dir / "asset.gltf"
            gltf.write_text(json.dumps({
                "asset": {"version": "2.0"},
                "buffers": [{"uri": "asset.bin", "byteLength": 36}],
                "images": [{"uri": "textures/diff.png"}],
                "textures": [{"source": 0}],
                "meshes": [],
            }), encoding="utf-8")
            source_hash = hashlib.sha256(image_path.read_bytes()).hexdigest()

            destination = Path(tmp) / "out"
            report = optimize_gltf_dir(gltf, destination, max_texture=256)

            self.assertTrue((destination / "asset.gltf").is_file())
            self.assertEqual((destination / "asset.bin").read_bytes(), (source_dir / "asset.bin").read_bytes())
            with Image.open(destination / "textures" / "diff.png") as image:
                self.assertEqual(max(image.size), 256)
            self.assertEqual(hashlib.sha256(image_path.read_bytes()).hexdigest(), source_hash)
            self.assertEqual(report["texture_replacements"][0]["after"], [256, 256])

    def test_destination_equal_to_source_dir_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            source_dir = Path(tmp) / "src"
            source_dir.mkdir()
            gltf = source_dir / "asset.gltf"
            gltf.write_text(json.dumps({"asset": {"version": "2.0"}, "meshes": []}), encoding="utf-8")
            with self.assertRaises(ValueError):
                optimize_gltf_dir(gltf, source_dir)


if __name__ == "__main__":
    unittest.main()
