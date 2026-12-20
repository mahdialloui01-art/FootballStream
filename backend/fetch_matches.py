"""Optional fixture importer.

Configure MATCHES_PROVIDER_URL with a provider endpoint whose terms permit your
intended use. The importer intentionally does not assume an undocumented
third-party endpoint or bypass authentication/rate limits.
"""
from __future__ import annotations

import json
import os
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urlparse
import ipaddress
import socket

import httpx

ROOT = Path(__file__).resolve().parent
OUTPUT = ROOT / "matches.json"


def validate_public_url(raw: str) -> str:
    parsed = urlparse(raw)
    if parsed.scheme != "https" or not parsed.hostname:
        raise ValueError("Provider URL must be an HTTPS URL.")
    host = parsed.hostname
    try:
        addresses = {item[4][0] for item in socket.getaddrinfo(host, None)}
    except socket.gaierror as exc:
        raise ValueError("Provider host could not be resolved.") from exc
    for address in addresses:
        ip = ipaddress.ip_address(address)
        if not ip.is_global:
            raise ValueError("Provider URL resolves to a non-public address.")
    return raw


def normalize(payload: object) -> list[dict]:
    raw_matches = payload.get("matches", []) if isinstance(payload, dict) else payload
    if not isinstance(raw_matches, list):
        raise ValueError("Provider response must contain a matches array.")
    normalized = []
    for item in raw_matches:
        if not isinstance(item, dict):
            continue
        home = str(item.get("home_team") or item.get("home") or "").strip()
        away = str(item.get("away_team") or item.get("away") or "").strip()
        if not home or not away:
            continue
        normalized.append({
            "id": str(item.get("id") or ""),
            "home_team": home,
            "away_team": away,
            "competition": str(item.get("competition") or item.get("league") or ""),
            "date": str(item.get("date") or ""),
            "kickoff": str(item.get("kickoff") or item.get("start_time") or ""),
            "status": str(item.get("status") or "scheduled"),
            "channel_hint": str(item.get("channel_hint") or ""),
        })
    return normalized


def main() -> None:
    provider_url = os.environ.get("MATCHES_PROVIDER_URL", "").strip()
    if not provider_url:
        raise SystemExit("Set MATCHES_PROVIDER_URL to an authorized fixtures API endpoint.")
    validate_public_url(provider_url)
    with httpx.Client(timeout=httpx.Timeout(15.0), follow_redirects=False) as client:
        response = client.get(provider_url, headers={"Accept": "application/json"})
        response.raise_for_status()
        if len(response.content) > 5_000_000:
            raise ValueError("Provider response is too large.")
        matches = normalize(response.json())
    document = {
        "updated_at": datetime.now(timezone.utc).isoformat(),
        "provider": urlparse(provider_url).hostname,
        "matches": matches,
    }
    OUTPUT.write_text(json.dumps(document, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Saved {len(matches)} fixtures to {OUTPUT}")


if __name__ == "__main__":
    main()
