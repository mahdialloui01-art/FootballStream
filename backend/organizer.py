"""Build a deterministic schedule from fixtures and authorized channels."""
from __future__ import annotations

import json
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent


def load(name: str, fallback: dict) -> dict:
    try:
        return json.loads((ROOT / name).read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError):
        return fallback


def main() -> None:
    matches = load("matches.json", {"matches": []}).get("matches", [])
    channels = load("channels.json", {"channels": []}).get("channels", [])
    eligible = [c for c in channels if c.get("redistribution_allowed") is True
                and c.get("rights_status") == "verified"]
    by_name = {str(c.get("name", "")).strip().casefold(): c
               for c in eligible if c.get("name")}
    output = []
    for match in matches:
        hint = str(match.get("channel_hint") or "").strip().casefold()
        output.append({**match, "channel": by_name.get(hint)})
    payload = {"updated_at": datetime.now(timezone.utc).isoformat(), "matches": output}
    (ROOT / "schedule.json").write_text(
        json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8"
    )


if __name__ == "__main__":
    main()
