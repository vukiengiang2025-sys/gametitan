#!/usr/bin/env python3
"""
Automated Unit & Integration Tests for Universal Military Sci-Fi Asset Library - V1.
Verifies:
1. Binary JPEG/PNG texture header parsing & strict 1K (<=1024px) compliance.
2. Deep GLB 2.0 inspection (PBR materials, embedded textures, 10 animations, 22 nodes).
3. PBR material folder validation (NormalGL vs NormalDX separation, Godot .tres).
4. License verification & Quarantine enforcement (rejects missing CC0/QAL/Mixamo).
5. Renderer compatibility profiles (android-gles3, android-filament, godot4).
6. VANGUARD Redmi 15 5G Device QA release gate blocking TITAN APK release export.
7. SHA-256 duplicate & audit integrity.
"""

from __future__ import annotations

import json
import shutil
import struct
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from asset_library_manager import (  # noqa: E402
    ASSET_LIBRARY_DIR,
    GAME_ASSETS,
    ROOT,
    cmd_export_package,
    cmd_import_candidate,
    inspect_glb_deep,
    inspect_image_dimensions,
    inspect_pbr_material_dir,
    load_project_release_gate,
    load_renderer_profiles,
    run_quality_audit,
    verify_license_evidence,
)


class UniversalAssetLibraryV1Test(unittest.TestCase):
    def test_01_renderer_profiles_and_release_gates_exist(self) -> None:
        profiles = load_renderer_profiles()
        self.assertEqual(set(profiles.keys()), {"android-gles3", "android-filament", "godot4"})
        vg_gate = load_project_release_gate("VANGUARD_MK_IV")
        titan_gate = load_project_release_gate("TITAN_LAST_PILOT")
        self.assertFalse(vg_gate["device_qa_passed"])
        self.assertEqual(len(vg_gate["approved_apk_models"]), 5)
        self.assertFalse(titan_gate["allow_apk_release_export_when_locked"])

    def test_02_image_dimension_parser_png_and_1k_budget(self) -> None:
        # Minimal synthetic PNG header (2048x2048 -> exceeds 1K budget)
        oversize_png = b"\x89PNG\r\n\x1a\n" + struct.pack(">II", 13, 0x49484452)[:8] + struct.pack(">II", 2048, 2048)
        parsed = inspect_image_dimensions(oversize_png)
        self.assertEqual(parsed["format"], "PNG")
        self.assertEqual((parsed["width"], parsed["height"]), (2048, 2048))
        self.assertFalse(parsed["within_1k_budget"])

    def test_03_vanguard_glb_deep_inspection_and_1k_textures(self) -> None:
        # VANGUARD is Lab-only and ships from the debug source set (V2.1 packaging policy).
        vg_glb = ROOT / "app" / "src" / "debug" / "assets" / "models" / "vanguard_modular_1k.glb"
        deep = inspect_glb_deep(vg_glb)
        self.assertTrue(deep["valid"])
        self.assertEqual(deep["node_count"], 22)
        self.assertEqual(deep["material_count"], 14)
        self.assertEqual(deep["rig_and_animations"]["animation_count"], 10)
        self.assertTrue(deep["pbr"]["has_pbr_metallic_roughness"])
        self.assertTrue(deep["textures"]["all_within_1k"])
        self.assertLessEqual(deep["textures"]["max_width"], 1024)
        self.assertLessEqual(deep["textures"]["max_height"], 1024)
        self.assertTrue(deep["renderer_compatibility"]["android-filament"]["compatible"])
        self.assertTrue(deep["renderer_compatibility"]["godot4"]["compatible"])
        self.assertTrue(deep["renderer_compatibility"]["android-gles3"]["compatible"])

    def test_04_pbr_material_packs_enforce_normalgl_and_1k(self) -> None:
        for mat_name in ("Metal049A", "Concrete034", "DiamondPlate008C", "Asphalt012"):
            mdir = GAME_ASSETS / "processed" / "materials" / mat_name
            rep = inspect_pbr_material_dir(mdir)
            self.assertTrue(rep["all_within_1k"], f"{mat_name} exceeded 1K texture budget")
            self.assertTrue(rep["has_color"], f"{mat_name} missing Color map")
            self.assertTrue(rep["has_normal_gl"], f"{mat_name} missing NormalGL map")
            self.assertTrue(rep["has_godot_tres"], f"{mat_name} missing Godot .tres")

    def test_05_license_evidence_gate_rejects_and_quarantines_unverified_assets(self) -> None:
        qal_ev = verify_license_evidence(
            {
                "id": "bad_qal_mech",
                "license": "Quaternius Attribution License (QAL)",
                "source_url": "https://quaternius.com/",
                "license_url": "https://quaternius.com/",
                "author": "Quaternius",
                "sha256": "abc123",
            }
        )
        self.assertFalse(qal_ev["verified_cc0"])

        unverified_cc0 = verify_license_evidence(
            {
                "id": "unproven_cc0",
                "license": "CC0 1.0",
                "source_url": "",
                "license_url": "",
                "author": "",
                "sha256": "",
            }
        )
        self.assertFalse(unverified_cc0["verified_cc0"])

        with tempfile.TemporaryDirectory() as td:
            cand_json = Path(td) / "test_unverified_candidate.json"
            cand_json.write_text(
                json.dumps(
                    {
                        "id": "unit_test_quarantine_fixture",
                        "license": "Mixamo Adobe Terms",
                        "source_url": "https://www.mixamo.com/",
                    }
                ),
                encoding="utf-8",
            )
            rc = cmd_import_candidate(cand_json)
            self.assertEqual(rc, 2)
            q_report = ASSET_LIBRARY_DIR / "quarantine" / "unit_test_quarantine_fixture" / "QUARANTINE_REPORT.json"
            self.assertTrue(q_report.exists())
            shutil.rmtree(q_report.parent, ignore_errors=True)

    def test_06_release_gate_blocks_titan_apk_release_and_exports_three_profiles(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            base = Path(td)
            # Rule B check: TITAN_LAST_PILOT release mode MUST be blocked
            rc_blocked = cmd_export_package(
                out_dir=base / "titan_release_blocked",
                category=None,
                profile="android-filament",
                project="TITAN_LAST_PILOT",
                mode="release",
            )
            self.assertEqual(rc_blocked, 2)
            self.assertFalse((base / "titan_release_blocked" / "PACKAGE_MANIFEST.json").exists())

            # Candidate staging for TITAN_LAST_PILOT succeeds on all 3 profiles
            for prof in ("android-gles3", "android-filament", "godot4"):
                out_p = base / f"pkg_{prof}"
                rc = cmd_export_package(
                    out_dir=out_p,
                    category=None,
                    profile=prof,
                    project="TITAN_LAST_PILOT",
                    mode="candidate",
                )
                self.assertEqual(rc, 0)
                manifest = json.loads((out_p / "PACKAGE_MANIFEST.json").read_text(encoding="utf-8"))
                self.assertGreater(manifest["exported_count"], 0)
                if prof in ("android-gles3", "android-filament"):
                    self.assertFalse(any(p.suffix == ".tres" for p in out_p.rglob("*")))
                    self.assertFalse(any(p.suffix == ".hdr" for p in out_p.rglob("*")))
                else:
                    self.assertTrue(any(p.suffix == ".tres" for p in out_p.rglob("*")))
                    self.assertTrue(any(p.suffix == ".hdr" for p in out_p.rglob("*")))

    def test_07_full_quality_audit_passes_with_zero_errors(self) -> None:
        audit = run_quality_audit()
        self.assertTrue(audit["audit_passed"], f"Audit errors: {audit['errors']}")
        self.assertEqual(audit["errors"], [])
        self.assertEqual(audit["unexpected_duplicates"], [])
        self.assertEqual(audit["apk_bundled_glb_count"], 3)


if __name__ == "__main__":
    unittest.main(verbosity=2)
