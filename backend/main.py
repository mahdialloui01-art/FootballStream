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

app = FastAPI(title="FootballStream API", version="0.2.0",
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
    return {"status": "ok", "service": "FootballStream API", "version": "0.2.0"}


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
