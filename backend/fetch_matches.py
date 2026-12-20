"""Fetch today's football fixtures from the public 365Scores web endpoint.

Use only in accordance with the provider's terms and reasonable request limits.
This adapter does not authenticate, bypass access controls, or scrape private data.
"""
from __future__ import annotations

import json
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo

import httpx

ROOT = Path(__file__).resolve().parent
OUTPUT = ROOT / "matches.json"
ENDPOINT = "https://webws.365scores.com/web/games/allscores/"
ALGIERS = ZoneInfo("Africa/Algiers")
HEADERS = {
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36",
    "Accept": "application/json",
}


def fetch_today_matches() -> dict:
    today = datetime.now(ALGIERS).date().isoformat()
    params = {
        "appTypeId": 5,
        "langId": 27,
        "timezoneName": "Africa/Algiers",
        "userCountryId": 1,
        "sports": 1,
        "startDate": today,
        "endDate": today,
    }
    with httpx.Client(timeout=httpx.Timeout(12.0), follow_redirects=False, headers=HEADERS) as client:
        response = client.get(ENDPOINT, params=params)
        response.raise_for_status()
        if len(response.content) > 8_000_000:
            raise ValueError("365Scores response exceeded the 8 MB safety limit.")
        payload = response.json()

    games = payload.get("games", []) if isinstance(payload, dict) else []
    matches = []
    for game in games:
        if not isinstance(game, dict):
            continue
        home = game.get("homeCompetitor") or {}
        away = game.get("awayCompetitor") or {}
        competition = game.get("competition") or {}
        networks = game.get("tvNetworks") or []
        if not isinstance(home, dict) or not isinstance(away, dict):
            continue
        home_name = str(home.get("name") or "").strip()
        away_name = str(away.get("name") or "").strip()
        if not home_name or not away_name:
            continue
        channel_hint = ""
        if networks and isinstance(networks[0], dict):
            channel_hint = str(networks[0].get("name") or "")
        matches.append({
            "id": str(game.get("id") or ""),
            "home_team": home_name,
            "away_team": away_name,
            "competition": str(competition.get("name") or ""),
            "status": str(game.get("statusText") or "scheduled"),
            "kickoff": str(game.get("startTime") or ""),
            "channel_hint": channel_hint,
            "date": today,
        })

    return {
        "updated_at": datetime.now(ALGIERS).isoformat(),
        "provider": "365Scores",
        "matches": matches,
    }


def main() -> None:
    data = fetch_today_matches()
    OUTPUT.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Saved {len(data['matches'])} fixtures to {OUTPUT}")


if __name__ == "__main__":
    main()
