#!/usr/bin/env python3
"""Validate bundled CC0 audio cues against the engine mapping and license ledger."""
from __future__ import annotations

import re
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
ENGINE = REPO_ROOT / "app/src/main/java/com/example/engine/ProceduralAudioEngine.kt"
ASSETS = REPO_ROOT / "app/src/main/assets"
LICENSE_MANIFEST = REPO_ROOT / "licenses/LICENSE_MANIFEST.md"
MAX_CUE_BYTES = 200_000


class AudioAssetTest(unittest.TestCase):
    def test_every_mapped_cue_has_a_valid_ogg(self) -> None:
        source = ENGINE.read_text(encoding="utf-8")
        mapping = re.findall(r'SoundCue\.(\w+) to "(sfx/[^"]+\.ogg)"', source)
        self.assertGreaterEqual(len(mapping), 9)
        for cue, relative_path in mapping:
            with self.subTest(cue=cue):
                path = ASSETS / relative_path
                self.assertTrue(path.is_file(), f"missing asset for {cue}: {path}")
                self.assertEqual(path.read_bytes()[:4], b"OggS")
                self.assertLess(path.stat().st_size, MAX_CUE_BYTES)

    def test_unmapped_cues_keep_the_synthesized_fallback(self) -> None:
        source = ENGINE.read_text(encoding="utf-8")
        mapped = set(re.findall(r"SoundCue\.(\w+) to ", source))
        fallback_cues = {"STEP_HEAVY", "RADIO_STATIC", "SERVO_HISS"}
        self.assertTrue(fallback_cues.isdisjoint(mapped))
        self.assertIn("synthesizeTone(", source)

    def test_license_ledger_records_the_pack(self) -> None:
        ledger = LICENSE_MANIFEST.read_text(encoding="utf-8")
        self.assertIn("oga_sci_fi_sfx_pack", ledger)
        self.assertIn("rubberduck", ledger)
        self.assertIn("be_vietnam_pro", ledger)

    def test_no_unreferenced_ogg_files(self) -> None:
        source = ENGINE.read_text(encoding="utf-8")
        referenced = set(re.findall(r'"(sfx/[^"]+\.ogg)"', source))
        bundled = {f"sfx/{p.name}" for p in (ASSETS / "sfx").glob("*.ogg")}
        self.assertEqual(bundled - referenced, set())


if __name__ == "__main__":
    unittest.main()
