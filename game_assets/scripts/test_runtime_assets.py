#!/usr/bin/env python3
"""Verify GLES runtime derivatives match their processed GLB sources."""
from __future__ import annotations

import struct
import sys
import unittest
from pathlib import Path

from PIL import Image

SCRIPT_DIR = Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parents[1]
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from asset_processor import inspect_asset  # noqa: E402

SCENERY_DIR = REPO_ROOT / "app/src/main/assets/scenery"
RENDERER = REPO_ROOT / "app/src/main/java/com/example/engine/TitanGLRenderer.kt"

# stem -> processed GLB used to build the runtime mesh
ASSET_MAP = {
    "barrel_01": "game_assets/processed/props/Barrel_01_1k.glb",
    "barrel_02": "game_assets/processed/environments/Barrel_02_1k.glb",
    "barrel_03": "game_assets/processed/props/barrel_03_1k.glb",
    "utility_box_01": "game_assets/processed/props/utility_box_01_1k.glb",
    "utility_box_02": "game_assets/processed/environments/utility_box_02_1k.glb",
    "steel_frame_shelves_01": "game_assets/processed/environments/steel_frame_shelves_01_1k.glb",
    "plastic_crate_02": "game_assets/processed/props/plastic_crate_02_1k.glb",
}


class RuntimeAssetTest(unittest.TestCase):
    def test_tmsh_header_and_vertex_count_match_source(self) -> None:
        for stem, glb_relative in ASSET_MAP.items():
            with self.subTest(stem=stem):
                mesh_path = SCENERY_DIR / f"{stem}.mesh"
                self.assertTrue(mesh_path.is_file(), f"missing {mesh_path.name}")
                payload = mesh_path.read_bytes()
                self.assertEqual(payload[:4], b"TMSH")
                version, vertex_count = struct.unpack_from("<II", payload, 4)
                self.assertEqual(version, 1)
                self.assertEqual(len(payload), 12 + vertex_count * 12 * 4)

                source = inspect_asset(REPO_ROOT / glb_relative)
                self.assertEqual(vertex_count, source["triangles"] * 3, stem)
                self.assertEqual(source["issues"], [], f"{stem} source has issues")

    def test_runtime_textures_are_mobile_base_color_jpegs(self) -> None:
        for stem in ASSET_MAP:
            with self.subTest(stem=stem):
                texture = SCENERY_DIR / f"{stem}_mat0_base.jpg"
                self.assertTrue(texture.is_file(), f"missing {texture.name}")
                with Image.open(texture) as image:
                    self.assertEqual(image.format, "JPEG")
                    self.assertEqual(image.size, (512, 512))

    def test_renderer_references_every_runtime_mesh(self) -> None:
        source = RENDERER.read_text(encoding="utf-8")
        for stem in ASSET_MAP:
            with self.subTest(stem=stem):
                self.assertIn(f"scenery/{stem}.mesh", source)


if __name__ == "__main__":
    unittest.main()
