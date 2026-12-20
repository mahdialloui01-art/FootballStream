# Backend notes

- `main.py`: public read-only FastAPI endpoints.
- `organizer.py`: deterministic fixture-to-channel matching.
- `fetch_matches.py`: optional importer. Set `MATCHES_PROVIDER_URL` only to a provider endpoint whose terms permit your use. No undocumented provider is hard-coded.
- `matches.json`, `channels.json`, `schedule.json`: starter data stores.

The channel API exposes only records with verified redistribution permission. Never commit private IPTV credentials or private playlist URLs.
