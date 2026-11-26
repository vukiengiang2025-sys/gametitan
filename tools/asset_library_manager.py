#!/usr/bin/env python3
"""
Entrypoint wrapper for Universal Military Sci-Fi Asset Library - V1.
Forwards execution cleanly to game_assets/scripts/asset_library_manager.py
so both `tools/asset_library_manager.py` and `game_assets/scripts/asset_library_manager.py`
share a single canonical engine without duplicated logic.
"""

from __future__ import annotations

import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCRIPTS_DIR = ROOT / "game_assets" / "scripts"
if str(SCRIPTS_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPTS_DIR))

from asset_library_manager import main  # noqa: E402

if __name__ == "__main__":
    raise SystemExit(main())
