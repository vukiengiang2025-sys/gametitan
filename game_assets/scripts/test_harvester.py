#!/usr/bin/env python3
"""Offline unit tests for the asset harvester core (no network)."""
from __future__ import annotations

import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from harvester import (  # noqa: E402
    DownloadError,
    Downloader,
    HarvestStore,
    UnsafeArchive,
    assess_asset,
    classify_license,
    infer_category,
    inspect_archive,
)
from harvester.adapters import provider_status  # noqa: E402


class LicenseGateTest(unittest.TestCase):
    def test_green_licenses(self) -> None:
        for text in ("CC0 1.0 Universal", "Public Domain", "cc0"):
            with self.subTest(text=text):
                self.assertEqual(classify_license(text).level, "GREEN")

    def test_yellow_licenses(self) -> None:
        for text in ("CC BY 4.0", "CC BY-SA 4.0", "GPL 3.0", "Quaternius Attribution License"):
            with self.subTest(text=text):
                self.assertEqual(classify_license(text).level, "YELLOW")

    def test_red_licenses(self) -> None:
        for text in ("CC BY-NC 4.0", "All Rights Reserved", "", "Editorial use only"):
            with self.subTest(text=text):
                self.assertEqual(classify_license(text).level, "RED")

    def test_blocked_provider_overrides_text(self) -> None:
        verdict = classify_license("CC0 1.0", "sonniss")
        self.assertEqual(verdict.level, "RED")
        self.assertIn("AI/ML", verdict.reason)

    def test_provider_status_lists_enabled_and_disabled(self) -> None:
        rows = {row["provider"]: row["status"] for row in provider_status()}
        self.assertEqual(rows["polyhaven"], "ENABLED")
        self.assertEqual(rows["ambientcg"], "ENABLED")
        self.assertEqual(rows["opengameart"], "ENABLED")
        self.assertEqual(rows["sonniss"], "DISABLED")
        self.assertEqual(rows["sketchfab"], "DISABLED")


class ClassificationTest(unittest.TestCase):
    def test_category_inference(self) -> None:
        self.assertEqual(infer_category("Industrial Barrel 01", ["industrial"]), "props")
        self.assertEqual(infer_category("Concrete034", ["concrete"], "pbr material"), "pbr_materials")

    def test_static_mobile_asset(self) -> None:
        result = assess_asset({"file_format": "gltf", "triangle_count": 1500, "node_count": 1})
        self.assertEqual(result["engine_compatibility"], "GLB_STATIC_OK")
        self.assertEqual(result["mobile_suitability"], "FITS_PROP_BUDGET")

    def test_rigged_asset_is_future_feature(self) -> None:
        result = assess_asset({"file_format": "glb", "triangle_count": 6000, "node_count": 12,
                               "animation_count": 3})
        self.assertEqual(result["engine_compatibility"], "FUTURE_ENGINE_FEATURE")
        self.assertTrue(result["rigged"])

    def test_heavy_asset_over_budget(self) -> None:
        result = assess_asset({"file_format": "glb", "triangle_count": 90_000, "node_count": 1})
        self.assertEqual(result["mobile_suitability"], "OVER_PROP_BUDGET")


class ArchiveSafetyTest(unittest.TestCase):
    def _zip(self, path: Path, entries: dict[str, bytes]) -> Path:
        with zipfile.ZipFile(path, "w") as archive:
            for name, data in entries.items():
                archive.writestr(name, data)
        return path

    def test_safe_archive(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            path = self._zip(Path(tmp) / "ok.zip", {"models/a.glb": b"x", "readme.txt": b"y"})
            self.assertEqual(sorted(inspect_archive(path)), ["models/a.glb", "readme.txt"])

    def test_traversal_archive_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            path = self._zip(Path(tmp) / "bad.zip", {"../evil.sh": b"x"})
            with self.assertRaises(UnsafeArchive):
                inspect_archive(path)

    def test_absolute_path_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            path = self._zip(Path(tmp) / "abs.zip", {"/etc/passwd": b"x"})
            with self.assertRaises(UnsafeArchive):
                inspect_archive(path)


class DownloaderLimitTest(unittest.TestCase):
    def test_declared_size_over_cap_is_refused_without_network(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            downloader = Downloader(Path(tmp), max_bytes=1000)
            with self.assertRaises(DownloadError):
                downloader.download("https://example.invalid/big.zip", "big.zip", declared_size=5000)

    def test_unsupported_scheme_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            downloader = Downloader(Path(tmp), max_bytes=1000)
            with self.assertRaises(DownloadError):
                downloader.download("file:///etc/passwd", "x")


class StoreTest(unittest.TestCase):
    def _record(self, sha: str, title: str = "Barrel") -> dict:
        return {
            "provider": "polyhaven",
            "asset_id": title.lower(),
            "title": title,
            "sha256": sha,
            "path": "/nonexistent/file.glb",
            "license_level": "GREEN",
        }

    def test_duplicate_identity_returns_existing(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            store = HarvestStore(Path(tmp))
            first = store.register(self._record("a" * 64))
            second = store.register(self._record("b" * 64))
            self.assertEqual(first["sha256"], second["sha256"])
            self.assertIsNotNone(store.find_by_identity("polyhaven:barrel"))

    def test_missing_file_detection_and_summary(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            store = HarvestStore(Path(tmp))
            store.register(self._record("c" * 64, "Crate"))
            summary = store.summary()
            self.assertEqual(summary["total"], 1)
            self.assertEqual(summary["by_license"]["GREEN"], 1)
            self.assertEqual(len(summary["missing_files"]), 1)


if __name__ == "__main__":
    unittest.main()
