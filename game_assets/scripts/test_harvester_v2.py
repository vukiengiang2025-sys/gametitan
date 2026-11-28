#!/usr/bin/env python3
"""Offline tests for harvester V2: state machine, scoring, catalog and library audit."""
from __future__ import annotations

import json
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from harvester.catalog import build_catalog, normalize, preview_url  # noqa: E402
from harvester.library import apk_asset_audit, library_index  # noqa: E402
from harvester.score import rank, score_asset  # noqa: E402
from harvester.status import TransitionError, transition  # noqa: E402
from harvester.store import HarvestStore  # noqa: E402


def _record(**overrides) -> dict:
    record = {
        "id": "polyhaven:barrel_03",
        "provider": "polyhaven",
        "asset_id": "barrel_03",
        "title": "Industrial Barrel 03",
        "category": "props",
        "license": "CC0 1.0",
        "license_level": "GREEN",
        "status": "INBOX",
        "sha256": "d" * 64,
        "size": 588_000,
        "specs": {"engine_compatibility": "GLB_STATIC_OK", "mobile_suitability": "FITS_PROP_BUDGET"},
        "metadata": {"resolution": "1k", "tags": ["barrel", "industrial", "fuel"]},
    }
    record.update(overrides)
    return record


class StatusMachineTest(unittest.TestCase):
    def test_happy_path_to_integrated(self) -> None:
        record = _record()
        for status, note in (
            ("REVIEWED", "visual check"),
            ("APPROVED", "fits art direction"),
            ("PROCESSED", "converted"),
            ("INTEGRATED", "slot 4"),
            ("DEVICE_VERIFIED", "Redmi QA"),
        ):
            transition(record, status, note)
        self.assertEqual(record["status"], "DEVICE_VERIFIED")
        self.assertEqual(len(record["history"]), 5)

    def test_illegal_transition_rejected(self) -> None:
        with self.assertRaises(TransitionError):
            transition(_record(), "INTEGRATED", "skip")

    def test_approve_requires_green_license(self) -> None:
        record = _record(license_level="YELLOW")
        transition(record, "REVIEWED", "checked")
        with self.assertRaises(TransitionError):
            transition(record, "APPROVED", "looks fine")

    def test_approve_requires_note(self) -> None:
        record = _record()
        transition(record, "REVIEWED", "checked")
        with self.assertRaises(TransitionError):
            transition(record, "APPROVED", "")

    def test_reject_preserves_reason_in_history(self) -> None:
        record = _record()
        transition(record, "REJECTED", "polycount too high")
        self.assertEqual(record["status"], "REJECTED")
        self.assertEqual(record["history"][-1]["note"], "polycount too high")

    def test_terminal_state_is_final(self) -> None:
        record = _record()
        transition(record, "REJECTED", "no")
        with self.assertRaises(TransitionError):
            transition(record, "REVIEWED", "retry")


class StoreTransitionTest(unittest.TestCase):
    def test_apply_transition_persists(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            store = HarvestStore(Path(tmp))
            store.register(_record())
            store.apply_transition("polyhaven:barrel_03", "REVIEWED", "visual check")
            reloaded = HarvestStore(Path(tmp))
            self.assertEqual(reloaded.find("barrel_03")["status"], "REVIEWED")


class ScoringTest(unittest.TestCase):
    def test_score_is_bounded_and_has_evidence(self) -> None:
        result = score_asset(_record(), has_preview=True)
        self.assertGreaterEqual(result["total"], 0)
        self.assertLessEqual(result["total"], 100)
        for component in result["components"].values():
            self.assertIn("evidence", component)

    def test_heavy_asset_not_rewarded(self) -> None:
        light = _record(validation={"triangle_count": 1500, "material_count": 1, "embedded_image_count": 1})
        heavy = _record(validation={"triangle_count": 90_000, "material_count": 1, "embedded_image_count": 1})
        self.assertGreater(score_asset(light)["total"], score_asset(heavy)["total"])

    def test_red_license_scores_zero_confidence(self) -> None:
        result = score_asset(_record(license_level="RED"))
        self.assertEqual(result["components"]["license_confidence"]["score"], 0)

    def test_rank_orders_by_total(self) -> None:
        rows = rank([
            _record(id="a", title="Concrete Bunker Wall", metadata={"resolution": "1k",
                    "tags": ["concrete", "military", "bunker"]}),
            _record(id="b", title="Barrel", metadata={"resolution": "8k", "tags": []},
                    validation={"triangle_count": 60_000}),
        ])
        self.assertEqual(rows[0]["id"], "a")


class CatalogTest(unittest.TestCase):
    def test_preview_url_polyhaven(self) -> None:
        url = preview_url(_record())
        self.assertIn("cdn.polyhaven.com", url)
        self.assertIn("barrel_03", url)

    def test_normalize_extracts_required_fields(self) -> None:
        entry = normalize(_record())
        for field in ("title", "provider", "license", "size", "triangles", "node_count",
                      "material_count", "rigged", "engine", "mobile", "score"):
            self.assertIn(field, entry)
        self.assertEqual(entry["license_level"], "GREEN")

    def test_build_catalog_without_thumbs(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            manifest = root / "manifest.json"
            manifest.write_text(json.dumps({"assets": [
                {"id": "Barrel_01", "title": "Barrel 01", "category": "prop",
                 "license": "CC0 1.0", "source_library": "Poly Haven",
                 "validation": {"triangle_count": 2682, "node_count": 1, "material_count": 1}}
            ]}), encoding="utf-8")
            result = build_catalog(manifest, root / "missing_state.json", root / "out", fetch_thumbs=False)
            self.assertEqual(result["assets"], 1)
            html = (root / "out/index.html").read_text(encoding="utf-8")
            self.assertIn("Barrel 01", html)
            self.assertTrue((root / "out/index.json").is_file())


class LibraryAuditTest(unittest.TestCase):
    def test_apk_audit_flags_large_files(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            assets = Path(tmp) / "assets"
            (assets / "models").mkdir(parents=True)
            (assets / "models/big.glb").write_bytes(b"x" * 2_100_000)
            (assets / "sfx").mkdir()
            (assets / "sfx/a.ogg").write_bytes(b"y" * 100)
            audit = apk_asset_audit(assets)
            self.assertEqual(audit["file_count"], 2)
            self.assertEqual(len(audit["large_files"]), 1)
            self.assertEqual(audit["model_files"], ["models/big.glb"])

    def test_inspection_metadata_merge(self) -> None:
        from harvest import _apply_inspection

        metadata = {"polycount": 9999}
        _apply_inspection(metadata, {
            "nodes": 3, "triangles": 1200, "materials": 2,
            "skins": [], "animations": [], "has_uv": True,
        })
        self.assertEqual(metadata["triangle_count"], 1200)
        self.assertEqual(metadata["node_count"], 3)
        self.assertEqual(metadata["material_count"], 2)
        self.assertFalse(metadata["rigged"])
        self.assertTrue(metadata["has_uv"])

    def test_library_index_counts(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            manifest = root / "manifest.json"
            manifest.write_text(json.dumps({"assets": [
                {"id": "a", "category": "props", "license": "CC0", "runtime_integration_status": "INTEGRATED"}
            ]}), encoding="utf-8")
            state = root / "state.json"
            state.write_text(json.dumps({"assets": {"x": {
                "id": "b", "category": "props", "license": "CC0", "status": "INBOX"
            }}}), encoding="utf-8")
            index = library_index(manifest, state)
            self.assertEqual(index["total"], 2)
            self.assertEqual(index["by_category"]["props"], 2)


if __name__ == "__main__":
    unittest.main()
