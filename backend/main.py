from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from fastapi import FastAPI, Query
from fastapi.middleware.cors import CORSMiddleware

DATA_DIR = Path(__file__).resolve().parent

app = FastAPI(title="FootballStream API", version="0.1.0",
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


@app.get("/")
def root() -> dict[str, str]:
    return {"service": "FootballStream API", "docs": "/docs", "health": "/health"}


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok", "service": "FootballStream API", "version": "0.1.0"}


@app.get("/api/matches")
def get_matches(date: str | None = Query(default=None), status: str | None = None) -> dict[str, Any]:
    data = read_json("matches.json", {"matches": []})
    matches = data.get("matches", [])
    if date:
        matches = [m for m in matches if m.get("date") == date]
    if status:
        matches = [m for m in matches if str(m.get("status", "")).lower() == status.lower()]
    return {"updated_at": data.get("updated_at"), "provider": data.get("provider"),
            "count": len(matches), "matches": matches}


@app.get("/api/channels")
def get_channels() -> dict[str, Any]:
    data = read_json("channels.json", {"channels": []})
    channels = [
        {k: v for k, v in channel.items() if k not in {"secret", "password", "token"}}
        for channel in data.get("channels", [])
        if channel.get("redistribution_allowed") is True and channel.get("rights_status") == "verified"
    ]
    return {"count": len(channels), "channels": channels}


@app.get("/api/schedule")
def get_schedule() -> dict[str, Any]:
    return read_json("schedule.json", {"matches": [], "updated_at": None})
