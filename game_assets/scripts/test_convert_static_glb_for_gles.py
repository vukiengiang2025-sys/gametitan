#!/usr/bin/env python3
"""Offline smoke tests for the staged scenery-to-GLES asset pipeline."""
from __future__ import annotations

import math
import struct
import sys
import tempfile
import unittest
from pathlib import Path

from PIL import Image

SCRIPT_DIR = Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parents[1]
sys.path.insert(0, str(SCRIPT_DIR))
from convert_static_glb_for_gles import convert  # noqa: E402


class StaticGlbGlesConverterTest(unittest.TestCase):
    def test_static_props_output_valid_runtime_assets(self) -> None:
        sources = {
            "environments/Barrel_02_1k.glb": ("barrel_02", 2688),
            "environments/utility_box_02_1k.glb": ("utility_box_02", 6268),
            "environments/steel_frame_shelves_01_1k.glb": ("steel_frame_shelves_01", 4348),
            "props/Barrel_01_1k.glb": ("barrel_01", 2682),
            "props/utility_box_01_1k.glb": ("utility_box_01", 4404),
            "props/plastic_crate_02_1k.glb": ("plastic_crate_02", 5840),
            "props/barrel_03_1k.glb": ("barrel_03", 1473),
        }
        with tempfile.TemporaryDirectory() as tmp:
            output = Path(tmp)
            for relative_path, (stem, expected_triangles) in sources.items():
                result = convert(
                    REPO_ROOT / "game_assets/processed" / relative_path,
                    output,
                    stem,
                )
                mesh_path = output / result["mesh"]
                payload = mesh_path.read_bytes()
                self.assertEqual(payload[:4], b"TMSH")
                version, vertex_count = struct.unpack_from("<II", payload, 4)
                self.assertEqual(version, 1)
                self.assertEqual(vertex_count, expected_triangles * 3)
                self.assertEqual(len(payload), 12 + vertex_count * 12 * 4)
                self.assertEqual(result["triangles"], expected_triangles)

                values = struct.unpack_from(f"<{vertex_count * 12}f", payload, 12)
                self.assertTrue(all(math.isfinite(value) for value in values))
                texture_path = output / result["textures"][0]
                with Image.open(texture_path) as image:
                    self.assertEqual(image.format, "JPEG")
                    self.assertEqual(image.size, (512, 512))


if __name__ == "__main__":
    unittest.main()
