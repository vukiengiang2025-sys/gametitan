#!/usr/bin/env python3
"""V2.1 packaging policy: Lab-only GLBs ship in debug only; gameplay assets stay in main."""
from __future__ import annotations

import json
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
MAIN_MODELS = REPO_ROOT / "app/src/main/assets/models"
DEBUG_MODELS = REPO_ROOT / "app/src/debug/assets/models"
MANIFESTS = [
    REPO_ROOT / "game_assets/manifests/ASSET_MANIFEST.json",
    REPO_ROOT / "app/src/main/assets/manifests/ASSET_MANIFEST.json",
]

GAMEPLAY_MODELS = {"ammo_box_1k.glb", "Barrel_01_1k.glb", "utility_box_01_1k.glb"}
LAB_ONLY_MODELS = {"vanguard_modular_1k.glb", "portable_generator_1k.glb"}
SCENERY_MESHES = {
    "barrel_01.mesh", "barrel_02.mesh", "barrel_03.mesh",
    "utility_box_01.mesh", "utility_box_02.mesh",
    "steel_frame_shelves_01.mesh", "plastic_crate_02.mesh",
}


class PackagingPolicyTest(unittest.TestCase):
    def test_main_models_exclude_lab_only_glbs(self) -> None:
        shipped = {path.name for path in MAIN_MODELS.glob("*.glb")}
        self.assertEqual(shipped, GAMEPLAY_MODELS)
        self.assertTrue(LAB_ONLY_MODELS.isdisjoint(shipped))

    def test_debug_source_set_contains_lab_only_glbs(self) -> None:
        debug = {path.name for path in DEBUG_MODELS.glob("*.glb")}
        self.assertEqual(debug, LAB_ONLY_MODELS)
        for name in LAB_ONLY_MODELS:
            self.assertFalse((MAIN_MODELS / name).exists(), f"{name} must not be in main assets")

    def test_manifest_marks_debug_scope(self) -> None:
        for path in MANIFESTS:
            with self.subTest(manifest=path.name):
                doc = json.loads(path.read_text(encoding="utf-8"))
                scoped = {a["id"] for a in doc["assets"] if a.get("apk_build_scope") == "debug"}
                self.assertEqual(scoped, {"vanguard_modular_1k", "portable_generator"})
                for asset in doc["assets"]:
                    if asset.get("apk_build_scope") != "debug":
                        self.assertNotIn("apk_build_scope", asset)

    def test_gameplay_runtime_assets_stay_in_main(self) -> None:
        scenery = {path.name for path in (REPO_ROOT / "app/src/main/assets/scenery").glob("*.mesh")}
        self.assertEqual(scenery, SCENERY_MESHES)
        sfx = {path.name for path in (REPO_ROOT / "app/src/main/assets/sfx").glob("*.ogg")}
        self.assertEqual(len(sfx), 9)
        fonts = {path.name for path in (REPO_ROOT / "app/src/main/res/font").glob("*.ttf")}
        self.assertTrue({"orbitron.ttf", "space_grotesk.ttf", "jetbrains_mono.ttf"}.issubset(fonts))
        self.assertEqual(len([f for f in fonts if f.startswith("be_vietnam_pro_")]), 3)

    def test_release_asset_budget_stays_bounded(self) -> None:
        main_assets = REPO_ROOT / "app/src/main/assets"
        files = [path for path in main_assets.rglob("*") if path.is_file()]
        total = sum(path.stat().st_size for path in files)
        largest = max(path.stat().st_size for path in files)
        self.assertLessEqual(total, 10_000_000, f"release assets total {total} bytes")
        self.assertLess(largest, 6_000_000, "no single release asset should exceed 6 MB")
        debug_total = sum(
            path.stat().st_size for path in (REPO_ROOT / "app/src/debug/assets").rglob("*") if path.is_file()
        )
        self.assertLessEqual(debug_total, 12_000_000, f"debug-only assets total {debug_total} bytes")

    def test_debug_source_set_is_registered_by_gradle_layout(self) -> None:
        self.assertTrue((REPO_ROOT / "app/src/debug/assets").is_dir())
        build_file = (REPO_ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
        self.assertIn("buildTypes", build_file)
        self.assertIn("debug", build_file)


if __name__ == "__main__":
    unittest.main()
