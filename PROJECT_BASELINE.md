# NOVA LINK — Project Baseline (verified against the actual archive)

Inspected: `NOVA-LINK-ULTIMATE-COMPLETE.zip` (913,327 bytes, 167 entries, root folder `NovaLink/`). Only this one archive was supplied.

## Actual baseline
- applicationId `com.novalink.app`, **versionName 0.9.1, versionCode 12** (app/build.gradle.kts). compileSdk/targetSdk 34, minSdk 29.
- AGP 8.5.2, Kotlin 1.9.24, KSP 1.9.24-1.0.20, Compose compiler 1.5.14, Gradle 8.9 (wrapper properties only), JDK 17 target.
- Room 2.6.1, **database version 1**, no migrations yet, destructive fallback not used. `schemas/` export directory does not exist yet.
- OkHttp 4.12.0 is a declared dependency (NovaWebSocket compiles against it).
- Backend `backend/` v1.1.0: server.js, db.js, migrations/001_init.sql, Dockerfile, docker-compose.yml, .env.example, one test file.

## Verified missing / wrong at baseline
| Item | Finding |
|---|---|
| `backend/src/migrate.js` | Missing (confirmed). `npm run migrate` failed. |
| `server.js` DB access | `const { db, isPg } = require('./db')` captured `null`/`false` at import, so every query would throw. Server could not work. |
| SQLite migration | Stripped FOREIGN KEYs and the duplicate-prevention unique index. |
| Authorization | No membership check on message history, acks, or typing frames; ack did not update message status or notify sender. |
| Backend tests | Previous `auth_flow.test.js` only asserted `true`; it tested nothing. |
| `gradlew`, `gradle-wrapper.jar` | Absent; workflow generates them with `gradle wrapper --gradle-version 8.9`. |
| Android UI | `LoginScreen`, `RegisterScreen`, `ChatsListScreen`, `CallsScreen` exist as files but are **not referenced from MainActivity navigation**. No Settings field for the backend URL (`Core.setBackendBaseUrl` is never called from UI). No Account / New-chat / online conversation screens exist. |
| Token storage | `HttpAuthRepository` keeps access/refresh tokens in **plain SharedPreferences** (not Keystore-encrypted). |
| Packaging | Workflow can build from a stale `NOVA-LINK-VIP-FINAL.zip` fallback instead of the checked-out repo. |

## Duplicate implementations
`LocalAuthRepository` and `HttpAuthRepository` both implement `AuthRepository` (intentional: local vs server). `NoOp*` repositories are placeholders. The older Claude 0.8.0 UI ZIP was not supplied, so none of its screens could be recovered beyond what is in this archive.

## Merge plan
1. Backend defects (done this pass). 2. Wire existing screens into navigation + Settings backend URL + Account/New-chat/Conversation screens (NOT done). 3. Encrypt tokens with Keystore (NOT done). 4. Room schema export + migration test setup (NOT done). 5. Real Gradle build in CI (NOT run). 6. Remove stale-ZIP fallback from workflow (NOT done).
