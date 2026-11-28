"""Asset review state machine (V2)."""
from __future__ import annotations

from datetime import datetime, timezone

from .model import LICENSE_GREEN

DISCOVERED = "DISCOVERED"
DOWNLOADED = "DOWNLOADED"
INBOX = "INBOX"
REVIEWED = "REVIEWED"
APPROVED = "APPROVED"
PROCESSED = "PROCESSED"
INTEGRATED = "INTEGRATED"
DEVICE_VERIFIED = "DEVICE_VERIFIED"
REJECTED = "REJECTED"
LICENSE_BLOCKED = "LICENSE_BLOCKED"
TECHNICAL_INCOMPATIBLE = "TECHNICAL_INCOMPATIBLE"
QUARANTINED = "QUARANTINED"

STATUSES = {
    DISCOVERED, DOWNLOADED, INBOX, REVIEWED, APPROVED, PROCESSED, INTEGRATED,
    DEVICE_VERIFIED, REJECTED, LICENSE_BLOCKED, TECHNICAL_INCOMPATIBLE, QUARANTINED,
}

ALLOWED_TRANSITIONS: dict[str, set[str]] = {
    DISCOVERED: {DOWNLOADED, LICENSE_BLOCKED, REJECTED},
    DOWNLOADED: {INBOX, QUARANTINED, REJECTED},
    INBOX: {REVIEWED, REJECTED, LICENSE_BLOCKED, TECHNICAL_INCOMPATIBLE, QUARANTINED},
    REVIEWED: {APPROVED, REJECTED, LICENSE_BLOCKED, TECHNICAL_INCOMPATIBLE},
    APPROVED: {PROCESSED, REJECTED},
    PROCESSED: {INTEGRATED, REJECTED},
    INTEGRATED: {DEVICE_VERIFIED, REJECTED},
    DEVICE_VERIFIED: set(),
    REJECTED: set(),
    LICENSE_BLOCKED: set(),
    TECHNICAL_INCOMPATIBLE: set(),
    QUARANTINED: {REVIEWED, REJECTED},
}

NOTE_REQUIRED = {APPROVED, REJECTED, QUARANTINED, LICENSE_BLOCKED, TECHNICAL_INCOMPATIBLE}


class TransitionError(ValueError):
    pass


def transition(record: dict, new_status: str, note: str = "", actor: str = "cli") -> dict:
    if new_status not in STATUSES:
        raise TransitionError(f"unknown status: {new_status}")
    current = record.get("status", INBOX)
    if new_status not in ALLOWED_TRANSITIONS.get(current, set()):
        raise TransitionError(f"illegal transition {current} -> {new_status}")
    if new_status in NOTE_REQUIRED and not note.strip():
        raise TransitionError(f"{new_status} requires a review note")
    if new_status == APPROVED:
        level = record.get("license_level")
        if level != LICENSE_GREEN:
            raise TransitionError(
                f"cannot approve license level {level}; only GREEN can be approved"
            )
    record["status"] = new_status
    record.setdefault("history", []).append(
        {
            "at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
            "from": current,
            "to": new_status,
            "note": note.strip(),
            "actor": actor,
        }
    )
    return record


def status_of(record: dict) -> str:
    return record.get("status", INBOX)
