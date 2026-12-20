"""Check authorized HLS playlist URLs without following redirects or probing private IPs."""
from __future__ import annotations

import ipaddress
import json
import socket
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urlparse

import httpx

ROOT = Path(__file__).resolve().parent
CHANNELS_FILE = ROOT / "channels.json"
MAX_SOURCES = 30
MAX_BYTES = 64 * 1024


def validate_public_url(raw: str) -> None:
    parsed = urlparse(raw)
    if parsed.scheme not in {"https", "http"} or not parsed.hostname:
        raise ValueError("invalid_url")
    if parsed.username or parsed.password:
        raise ValueError("credentials_in_url_not_allowed")
    addresses = {entry[4][0] for entry in socket.getaddrinfo(parsed.hostname, parsed.port, type=socket.SOCK_STREAM)}
    if not addresses:
        raise ValueError("host_unresolved")
    for address in addresses:
        if not ipaddress.ip_address(address).is_global:
            raise ValueError("non_public_host")


def check_playlist(client: httpx.Client, raw_url: str) -> tuple[bool, str]:
    try:
        validate_public_url(raw_url)
        with client.stream("GET", raw_url, headers={"Accept": "application/vnd.apple.mpegurl,application/x-mpegURL,*/*"}) as response:
            if response.status_code != 200:
                return False, f"http_{response.status_code}"
            sample = bytearray()
            for chunk in response.iter_bytes(chunk_size=4096):
                sample.extend(chunk)
                if len(sample) >= MAX_BYTES:
                    break
            if not bytes(sample).lstrip().startswith(b"#EXTM3U"):
                return False, "not_hls_manifest"
            return True, "ok"
    except (httpx.HTTPError, OSError, ValueError):
        return False, "unreachable_or_blocked"


def main() -> None:
    try:
        data = json.loads(CHANNELS_FILE.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError):
        raise SystemExit("channels.json is missing or invalid")

    checked_at = datetime.now(timezone.utc).isoformat()
    examined = 0
    with httpx.Client(timeout=httpx.Timeout(8.0), follow_redirects=False, max_redirects=0) as client:
        for channel in data.get("channels", []):
            # Do not probe sources without explicit permission to redistribute.
            if channel.get("rights_status") != "verified" or channel.get("redistribution_allowed") is not True:
                continue
            for source in channel.get("sources", []):
                if examined >= MAX_SOURCES:
                    break
                examined += 1
                url = str(source.get("url") or "")
                alive, reason = check_playlist(client, url)
                source["alive"] = alive
                source["last_checked"] = checked_at
                source["check_status"] = reason
            if examined >= MAX_SOURCES:
                break

    CHANNELS_FILE.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Checked {examined} authorized sources.")


if __name__ == "__main__":
    main()
