## 0.9.2 (versionCode 13)
- Build fix: added ui/Atoms.kt defining Dot and SectionTitle, which five existing screens called but the project never defined (CI :app:compileDebugKotlin, 13 unresolved references).
- Navigation: login, register, Chats (Online + Nearby), new chat, online chat, calls, Settings → Server and Account. Status moved from the tab bar to Settings.
- Auth: real refresh on expiry and after 401; network errors keep the session; honest errors when no server is configured; no fake local login.
- Messaging: client message ids for idempotent retry; realtime reconnect with fresh tokens; delivery, read, typing.
- Backend: conversation list includes participant names; refresh has its own rate limit.
- Build: CI project discovery fixed; debug-only cleartext HTTP.
- Calls remain NOT IMPLEMENTED (WebRTC). See INTEGRATION_REPORT.md.

# NOVA LINK — Changelog

## 0.9.1 (versionCode 12) — Backend hardening pass (2026-12-04)
- Fix: server.js captured a null DB handle at import time (server could not serve any request).
- Add: `backend/src/migrate.js` and a transactional migration runner (PostgreSQL + SQLite); SQLite keeps FKs and the duplicate-prevention index; SQLite falls back to Node's built-in `node:sqlite`.
- Fix: authorization (membership checks), validation, LIKE escaping, refresh reuse detection, ack status + sender notification, WebSocket auth hardening.
- Tests: replaced placeholder tests with real migration tests and a live API suite (live suite not yet executed).
- CI: added a `backend` job (SQLite tests, PostgreSQL migrate, live API tests).
- Not changed: Android code. Android UI wiring, Settings backend URL, Keystore token encryption and a real Gradle build are still outstanding (see PROJECT_BASELINE.md).

## 0.9.0 — Ultimate Complete Package (2026-12-04)

### Brand & UI
- Premium design system (deep navy, neon cyan, glass, gradients) applied app-wide
- Splash with cyan halo and brand wordmark
- Home brand header refined
- Expanded string resources for permissions and unavailable states
- Display name remains **NOVA LINK**; package **com.novalink.app** preserved

### Architecture added (previous passes, retained)
- Local + modular internet auth (LocalAuthRepository + AuthRepository contract)
- Internet messaging repository + models (NoOp until backend deployed)
- WebRTC CallManager contract (NoOp until WebRTC + signalling + TURN)
- AI assistant contract (NoOp until backend proxy + API key)
- Full reference backend (Node.js): auth, messages, WebSocket signalling, AI proxy, admin list

### Offline core (preserved)
- BLE L2CAP encrypted messaging, Wi-Fi Direct, mesh store-and-forward
- QR pairing, live location, SOS, safe zones, offline maps
- Keystore + AES-GCM, Room vault, unit tests, GitHub Actions

### Honesty
Internet messaging, phone OTP, media, groups, status, real WebRTC calls, FCM and full E2E multi-device protocol are **not** claimed operational. See FEATURE_VERIFICATION.md.

## 0.8.0 — Ultimate UI Upgrade
Design system overhaul, Splash, Home header.

## 0.7.x — Modular contracts + reference backend
