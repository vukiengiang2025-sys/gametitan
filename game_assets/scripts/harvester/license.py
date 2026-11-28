"""License gate: classify provider license text into GREEN / YELLOW / RED."""
from __future__ import annotations

from .model import LICENSE_GREEN, LICENSE_RED, LICENSE_YELLOW, LicenseVerdict

# Provider-wide licenses verified from the official license pages.
PROVIDER_LICENSES = {
    "polyhaven": ("CC0 1.0 Universal (Public Domain Dedication)", "https://polyhaven.com/license"),
    "ambientcg": ("CC0 1.0 Universal (Public Domain Dedication)", "https://docs.ambientcg.com/license/"),
}

# Providers that cannot be used by this pipeline, with the binding reason.
BLOCKED_PROVIDERS = {
    "sonniss": "Sonniss GDC bundle EULA forbids AI/ML training use; not cleared for this automated pipeline",
    "sketchfab": "Public listing API, but model downloads require OAuth; disabled without credentials",
    "polypizza": "Requires API key; no automated acquisition without credentials",
    "kenney": "No public API; asset pages need manual per-asset license verification before ingest",
    "quaternius": "No official API; per-pack license must be verified manually before ingest",
}

_YELLOW_TERMS = (
    "cc by-sa",
    "cc-by-sa",
    "sharealike",
    "share-alike",
    "gpl",
    "lgpl",
    "quaternius attribution",
    "qal",
    "cc by",
    "cc-by",
    "attribution",
)

_RED_TERMS = (
    "non-commercial",
    "noncommercial",
    "non commercial",
    "cc by-nc",
    "cc-by-nc",
    "editorial",
    "all rights reserved",
    "no ai",
    "no machine learning",
)


def classify_license(text: str, provider: str = "") -> LicenseVerdict:
    """Classify a license string. Unknown text is RED, never silently green."""
    provider = provider.lower().strip()
    if provider in BLOCKED_PROVIDERS:
        return LicenseVerdict(LICENSE_RED, BLOCKED_PROVIDERS[provider], "provider-blocked")

    normalized = " ".join(text.lower().split())
    if not normalized:
        return LicenseVerdict(LICENSE_RED, "empty license text", "")

    if any(term in normalized for term in _RED_TERMS):
        return LicenseVerdict(LICENSE_RED, "non-commercial or restricted term detected", normalized)
    if "cc0" in normalized or "public domain" in normalized or "cc-zero" in normalized:
        return LicenseVerdict(LICENSE_GREEN, "CC0/Public Domain", normalized)
    if any(term in normalized for term in _YELLOW_TERMS):
        return LicenseVerdict(LICENSE_YELLOW, "attribution/share-alike obligation", normalized)
    return LicenseVerdict(LICENSE_RED, "unrecognized license text", normalized)


def provider_license(provider: str) -> tuple[str, str]:
    """Return the site-wide license for providers whose terms are uniform."""
    return PROVIDER_LICENSES.get(provider.lower(), ("", ""))
