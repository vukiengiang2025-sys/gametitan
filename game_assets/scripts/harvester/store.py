"""Inbox state, duplicate detection and provenance records."""
from __future__ import annotations

import json
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

STATE_VERSION = 1


def _now() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


class HarvestStore:
    def __init__(self, root: Path) -> None:
        self.root = root
        self.inbox = root / "inbox"
        self.inbox.mkdir(parents=True, exist_ok=True)
        self.state_path = self.inbox / "harvest_state.json"
        self.state = self._load()

    def _load(self) -> dict[str, Any]:
        if self.state_path.is_file():
            return json.loads(self.state_path.read_text(encoding="utf-8"))
        return {"version": STATE_VERSION, "assets": {}, "identities": {}}

    def save(self) -> None:
        self.state_path.write_text(
            json.dumps(self.state, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
        )

    def find_by_sha(self, sha256: str) -> dict[str, Any] | None:
        return self.state["assets"].get(sha256)

    def find_by_identity(self, identity: str) -> dict[str, Any] | None:
        sha = self.state["identities"].get(identity)
        return self.state["assets"].get(sha) if sha else None

    def register(self, record: dict[str, Any]) -> dict[str, Any]:
        """Insert a provenance record; returns the stored record (existing one wins)."""
        sha = record["sha256"]
        identity = f"{record['provider']}:{record['asset_id']}"

        # Same provider/asset already harvested -> keep the first provenance record.
        known_sha = self.state["identities"].get(identity)
        if known_sha and known_sha in self.state["assets"]:
            return self.state["assets"][known_sha]

        # Identical bytes already present under another identity -> content duplicate.
        existing = self.state["assets"].get(sha)
        if existing:
            return existing

        record.setdefault("harvested_at", _now())
        record.setdefault("status", "INBOX")
        self.state["assets"][sha] = record
        self.state["identities"][identity] = sha
        self.save()
        return record

    def duplicates(self) -> dict[str, list[str]]:
        seen: dict[str, list[str]] = {}
        for sha, record in self.state["assets"].items():
            seen.setdefault(record.get("sha256", sha), []).append(record.get("title", ""))
        return {sha: titles for sha, titles in seen.items() if len(titles) > 1}

    def missing_files(self) -> list[str]:
        return [
            record["path"]
            for record in self.state["assets"].values()
            if not Path(record["path"]).is_file()
        ]

    def summary(self) -> dict[str, Any]:
        by_level: dict[str, int] = {}
        for record in self.state["assets"].values():
            level = record.get("license_level", "RED")
            by_level[level] = by_level.get(level, 0) + 1
        return {
            "total": len(self.state["assets"]),
            "by_license": by_level,
            "duplicates": self.duplicates(),
            "missing_files": self.missing_files(),
        }
