# NOVA LINK 0.9.2 — integration report

Status date: this delivery. Read this before trusting anything else in the repository.
Earlier documents (AUDIT.md, FEATURE_STATUS.md, FEATURE_VERIFICATION.md, IMPLEMENTATION_REPORT.md, PHASES.md) describe earlier states and are superseded where they conflict with this file.

## A. ZIP verification
- Input ZIP `NOVA-LINK-ULTIMATE-COMPLETE__1_.zip`: `unzip -t` reports no errors. SHA-256 `999d223ec1e9a7471182916fd91082363a52bef3b9b3f3a75b9dfd741479688c`.
- Output ZIP: see the hash reported with the delivery.

## B. Android navigation
- `MainActivity` now has these routes: `login`, `register`, `chats` (Online + Nearby tabs), `newchat`, `online/{id}`, `calls`, `settings`, `status`, plus all previous routes.
- The bottom tab bar has Home, Nearby, Map, Mesh, Chats, Settings. **Status moved out of the bar** and is reached from Settings → My status.
- The tab bar is hidden for `chat/…`, `online/…`, `login`, `register`, `newchat`, `calls`. The old check `startsWith("chat")` also hid it on the new `chats` tab; that is fixed.
- Offline use does not require an account. Login is only needed for internet messaging.

## C. Authentication
- `HttpAuthRepository` calls the real `/v1/auth/*` routes.
- Access tokens are refreshed 60 s before expiry (exp read from the JWT, signature not checked client-side), and once more after a 401. Concurrent refreshes share one lock.
- Refresh tokens rotate on every refresh (server side).
- A refresh is treated as "session ended" only on HTTP 400/401. Network errors and 429/5xx keep the session.
- Without a configured server, login and register return a clear error. The former silent fallback to a local fake login is removed.
- `deleteAccount` and password recovery return honest "not available" errors. They previously reported success or were stubs.
- Passwords and tokens are not logged. Tokens are stored in private SharedPreferences (not encrypted with Keystore — see limitations).

## D. Internet messaging
- Conversation list, 1:1 creation (reuses the existing conversation on the server), user search, history, send, incoming messages, delivery and read receipts, typing, live/connecting indicator.
- Client message ids: a retry of a failed send reuses the id, so the server returns the original message instead of creating a duplicate.
- Realtime reconnects with backoff 1 s → 30 s and fetches a fresh access token for every connection attempt.
- Incoming messages are acknowledged as delivered.
- Outbox is in memory only: failed sends survive while the chat screen is open, not across an app restart.
- Group chats are not offered in the UI (the server supports them; the client does not create them).

## E. Backend integration and contracts
- Android request and response shapes were checked against `backend/src/server.js`. No mismatches remain in the routes the app calls.
- Server change in this delivery: `GET /v1/conversations` returns `participants: [{id, username, displayName}]`, so the app can show names instead of "Chat". The live test asserts it. **Not executed** (see H).
- Server change: `/v1/auth/refresh` has its own rate limit (300 per 15 min per IP). Login and register keep 40 per 15 min.
- `docs/BACKEND_CONTRACTS.md` is updated to match.

## F. Offline feature preservation
- Diff against the uploaded ZIP lists no changes to BLE, Wi-Fi Direct, mesh, QR pairing, mesh crypto, location, SOS, safe zones, maps, Room/Vault, Keystore or the offline chat screen.
- `Core` changed in its account/internet block only.

## G. Build and CI
- `versionName` 0.9.2, `versionCode` 13 (up from 0.9.1 / 12). `applicationId` remains `com.novalink.app`.
- The CI workflow searched for `NOVA-LINK-VIP-FINAL.zip`. It now finds the Gradle project at the repository root or one folder down, and no longer references that ZIP.
- The Gradle wrapper jar and `gradlew` are **not in the ZIP**. CI runs `gradle wrapper --gradle-version 8.9` to create them. Local builds need Gradle 8.9 installed, or running that command once.
- Debug builds allow cleartext HTTP (`src/debug/AndroidManifest.xml`) so `http://10.0.2.2:8080` works. Release builds are HTTPS-only.
- Icon note: `material-icons-core` is the only icon dependency. The old `Videocam` import (extended set) was removed from `CallsScreen`.

## H. Test results (exact)

| Test | Result | Evidence |
|---|---|---|
| ZIP integrity | PASS | `unzip -t` on the uploaded ZIP |
| Android Gradle build | NOT RUN | No Android SDK, no Gradle, no network in this environment |
| Android unit tests | NOT RUN | As above. New tests written: `ApiConfigTest`, `JwtExpiryTest` |
| Backend syntax (`server.js`, `db.js`, `migrate.js`) | PASS | `node --check`, Node 22.23.5 |
| Backend unit tests | NOT RUN | `npm test` needs express, ws, bcryptjs, jsonwebtoken, pg; not installable offline |
| Backend integration (live API) | NOT RUN | Server cannot start without the dependencies above |
| SQLite migrations | PASS | `node --test tests/migrate.test.js`: 3 of 3 pass (`node:sqlite`) |
| PostgreSQL migrations | NOT RUN | No PostgreSQL here; CI job written, never executed |
| WebSocket E2E | NOT RUN | Needs a running server |
| Android API integration | NOT RUN | Code checked against the server source only |
| Navigation verification | NOT RUN | Static reading only |
| Real-device tests | NOT RUN | No device |
| Kotlin static checks | PASS (partial) | Bracket balance on 15 touched files; stale-reference search; call-site check. **This is not a compile.** |
| Validator logic mirror | PASS | Python mirror of `ApiConfig.validate` against the same cases as `ApiConfigTest` |

## I. Feature status (exact labels)

| Feature | Label | Notes |
|---|---|---|
| Login / registration / session restore / logout | IMPLEMENTED, NOT FULLY TESTED | Compiles unverified; live server not run |
| Token refresh and rotation | IMPLEMENTED, NOT FULLY TESTED | Server-side reuse detection is covered by the live test that could not run |
| Internet 1:1 messaging (send, history, receipts, typing) | IMPLEMENTED, NOT FULLY TESTED | |
| Group chat creation in the app | NOT IMPLEMENTED | Server accepts groups; client does not offer them |
| Realtime reconnect | IMPLEMENTED, NOT FULLY TESTED | |
| Persistent outbox across restarts | NOT IMPLEMENTED | |
| Voice / video calls (WebRTC) | NOT IMPLEMENTED | `CallManager` is a no-op. Server relays `offer`/`answer`/`ice`/`hangup`/`reject` frames only. Needs WebRTC library, STUN/TURN, permissions, audio/video UI |
| STUN / TURN infrastructure | NOT IMPLEMENTED | |
| OTP / phone verification | BACKEND REQUIRED | Client returns honest error |
| Password recovery | BACKEND REQUIRED | Client returns honest error |
| Firebase Cloud Messaging | NOT IMPLEMENTED | |
| Media upload / download | NOT IMPLEMENTED | |
| Group management and roles | NOT IMPLEMENTED | |
| Contact sync, blocking, privacy controls | NOT IMPLEMENTED | |
| AI assistant | BACKEND REQUIRED | Server proxy exists; needs `AI_API_KEY`. Android AI is a no-op |
| Production hosting and HTTPS | EXTERNAL CREDENTIAL REQUIRED | Needs domain, certificate and managed PostgreSQL |
| Real-device Bluetooth and Wi-Fi | REAL DEVICE TEST REQUIRED | Unchanged code, unverified in this delivery |
| Offline BLE / Wi-Fi Direct / mesh / SOS | IMPLEMENTED, NOT FULLY TESTED | Unchanged; prior unit tests exist, not run here |

## J. Known limitations and risks
1. **Nothing in the Kotlin has been compiled.** Expect at least one compile error to fix. The GitHub Actions run is the first real check.
2. `LocalAuthRepositoryTest` asserts constants, not behaviour. It proves nothing and should be replaced.
3. Access and refresh tokens sit in SharedPreferences, not Keystore-encrypted. Moving them to an encrypted store is recommended before release.
4. The server keeps online presence in process memory. It does not work across several server instances.
5. Read receipts are per message; the client acknowledges up to 20 incoming messages on opening a chat.
6. The conversation list shows `unreadCount: 0` (the server always returns 0).
7. The HTTP rate limits are per IP. Behind one NAT, many users share a limit.
8. Account deletion is not available; the server has no endpoint for it.

## K. Build and run

Emulator, backend on the same computer:
```
cd backend && cp .env.example .env   # set JWT_SECRET (16+ characters)
npm install && npm run migrate && npm start
```
In the app: Settings → Server → `http://10.0.2.2:8080` → Save → Test.

Physical phone on the same Wi-Fi: use the computer's LAN address, e.g. `http://192.168.1.20:8080`. The phone and computer must be on the same network, and the firewall must allow port 8080.

Production: `https://your-domain` behind TLS (Caddy, nginx, or a managed proxy). Release APKs refuse `http://`.
