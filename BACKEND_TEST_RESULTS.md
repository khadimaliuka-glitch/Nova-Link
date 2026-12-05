# Backend test results (this environment: Node 22, no network, no Docker, no PostgreSQL)

| Test | Command | Result |
|---|---|---|
| Syntax: server.js, db.js, migrate.js | `node --check <file>` | PASS |
| Migrations apply + idempotent (SQLite via node:sqlite) | `node --test tests/migrate.test.js` | PASS (re-run for 0.9.2: 3/3) |
| SQLite keeps FKs + duplicate-prevention index | same | PASS |
| Failed migration rolls back, existing data preserved | same | PASS |
| `npm run migrate` CLI on SQLite, run twice | `DB_PATH=… node src/migrate.js` | PASS (applied, then "up to date") |
| Live API suite (register, login, refresh rotation/reuse, search, conversations, send, duplicate prevention, authorization, acks, logout) | `TEST_BASE_URL=… npm test` | **NOT RUN** — express, ws, bcryptjs, jsonwebtoken, pg, etc. cannot be installed offline, so the server could not start |
| WebSocket auth / typing / incoming frames | — | **NOT RUN** (no test written yet either) |
| PostgreSQL migration + API | CI `backend` job | **NOT RUN** (no PostgreSQL here; the CI job is written but has never executed) |
| Docker build / compose | — | **NOT RUN** (Docker unavailable) |
| Health endpoint | — | **NOT RUN** |
| Android build, unit tests, Room migration tests | — | **NOT RUN** (no Gradle, no Android SDK, no network) |

The edited `server.js` has only been syntax-checked, never executed.


## 0.9.2 changes not yet executed
- `GET /v1/conversations` now returns `participants`; asserted in `tests/auth_flow.test.js` (live, NOT RUN).
- `/v1/auth/refresh` has its own rate limiter (300/15 min); NOT RUN.
