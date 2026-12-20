from __future__ import annotations

import json
import time
from pathlib import Path
from typing import Any

import httpx
from fastapi import FastAPI, Query
from fastapi.middleware.cors import CORSMiddleware

from .fetch_matches import fetch_today_matches

DATA_DIR = Path(__file__).resolve().parent
MATCH_CACHE_TTL_SECONDS = 300
_match_cache: dict[str, Any] = {"at": 0.0, "data": None}

app = FastAPI(title="FootballStream API", version="0.2.1",
              description="Football fixtures and authorized channel catalogue.")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["GET"],
    allow_headers=["*"],
)


def read_json(filename: str, fallback: dict[str, Any]) -> dict[str, Any]:
    try:
        with (DATA_DIR / filename).open("r", encoding="utf-8") as handle:
            data = json.load(handle)
        return data if isinstance(data, dict) else fallback
    except (OSError, json.JSONDecodeError):
        return fallback


def current_matches() -> dict[str, Any]:
    now = time.monotonic()
    cached = _match_cache.get("data")
    if cached is not None and now - float(_match_cache["at"]) < MATCH_CACHE_TTL_SECONDS:
        return cached
    try:
        data = fetch_today_matches()
        _match_cache.update({"at": now, "data": data})
        return data
    except (httpx.HTTPError, ValueError, KeyError, TypeError):
        # Serve the last local snapshot when the external provider is unavailable.
        fallback = read_json("matches.json", {"matches": [], "provider": "offline"})
        if cached is not None:
            return cached
        return fallback


def authorized_channels() -> list[dict[str, Any]]:
    data = read_json("channels.json", {"channels": []})
    return [
        {k: v for k, v in channel.items() if k not in {"secret", "password", "token"}}
        for channel in data.get("channels", [])
        if channel.get("listing_allowed") is True and (channel.get("rights_status") == "official_public" or (channel.get("redistribution_allowed") is True and channel.get("rights_status") == "verified"))
    ]


@app.get("/")
def root() -> dict[str, str]:
    return {"service": "FootballStream API", "docs": "/docs", "health": "/health"}


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok", "service": "FootballStream API", "version": "0.2.1"}


@app.get("/api/matches")
def get_matches(date: str | None = Query(default=None), status: str | None = None) -> dict[str, Any]:
    data = current_matches()
    matches = data.get("matches", [])
    if date:
        matches = [m for m in matches if m.get("date") == date]
    if status:
        matches = [m for m in matches if str(m.get("status", "")).lower() == status.lower()]
    return {"updated_at": data.get("updated_at"), "provider": data.get("provider"),
            "count": len(matches), "matches": matches}


@app.get("/api/channels")
def get_channels() -> dict[str, Any]:
    channels = authorized_channels()
    return {"count": len(channels), "channels": channels}


@app.get("/api/schedule")
def get_schedule() -> dict[str, Any]:
    data = current_matches()
    channels = {str(c.get("name", "")).strip().casefold(): c for c in authorized_channels() if c.get("name")}
    scheduled = []
    for match in data.get("matches", []):
        hint = str(match.get("channel_hint") or "").strip().casefold()
        scheduled.append({**match, "channel": channels.get(hint)})
    return {"updated_at": data.get("updated_at"), "count": len(scheduled), "matches": scheduled}


# Yacine TV catalogue adapter.
# Upstream responses are Base64-wrapped XOR JSON; decode only the documented
# response format and expose the catalogue to the app. Playback remains direct
# from the provider's HTTPS HLS URL; no third-party open proxy is used.
import base64
import json as _json
import os


YACINE_API_BASE = os.getenv("YACINE_API_BASE", "http://ver3.yacinelive.com").rstrip("/")
YACINE_API_KEY = "c!xZj+N9&G@Ev@vw"


def yacine_request(path: str) -> dict[str, Any]:
    if not path.startswith("/api/") or ".." in path:
        raise ValueError("Invalid upstream path")
    response = httpx.get(
        f"{YACINE_API_BASE}{path}",
        headers={"User-Agent": "FootballStream/1.0", "Accept": "text/plain"},
        timeout=15.0,
        follow_redirects=False,
    )
    response.raise_for_status()
    timestamp = response.headers.get("t", str(int(time.time())))
    encrypted = base64.b64decode(response.text.strip(), validate=True).decode("ascii")
    key = YACINE_API_KEY + timestamp
    decoded = "".join(chr(ord(char) ^ ord(key[i % len(key)])) for i, char in enumerate(encrypted))
    payload = _json.loads(decoded)
    if not isinstance(payload, dict) or payload.get("success") is False:
        raise ValueError("Upstream returned an unsuccessful response")
    return payload


@app.get("/api/yacine/categories")
def yacine_categories() -> dict[str, Any]:
    try:
        return yacine_request("/api/categories")
    except (httpx.HTTPError, ValueError, KeyError, TypeError, _json.JSONDecodeError) as exc:
        from fastapi import HTTPException
        raise HTTPException(status_code=502, detail="Yacine TV catalogue is temporarily unavailable") from exc


@app.get("/api/yacine/categories/{category_id}/channels")
def yacine_category_channels(category_id: int) -> dict[str, Any]:
    try:
        return yacine_request(f"/api/categories/{category_id}/channels")
    except (httpx.HTTPError, ValueError, KeyError, TypeError, _json.JSONDecodeError) as exc:
        from fastapi import HTTPException
        raise HTTPException(status_code=502, detail="Yacine TV channels are temporarily unavailable") from exc


@app.get("/api/yacine/channel/{channel_id}")
def yacine_channel(channel_id: int) -> dict[str, Any]:
    try:
        return yacine_request(f"/api/channel/{channel_id}")
    except (httpx.HTTPError, ValueError, KeyError, TypeError, _json.JSONDecodeError) as exc:
        from fastapi import HTTPException
        raise HTTPException(status_code=502, detail="Yacine TV stream details are temporarily unavailable") from exc
