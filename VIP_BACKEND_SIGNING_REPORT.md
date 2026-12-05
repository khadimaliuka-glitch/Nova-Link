# NOVA LINK — VIP Backend, Session Security & Android Signing Upgrade
**Date**: 2026-12-04  
**Branch concept**: `nova-vip-backend-signing`  
**Source**: Existing project (NOVA-LINK-ULTIMATE-COMPLLETE)

## Status Summary

| Area | Status |
|------|--------|
| Project audit | COMPLETED AND TESTED (static) |
| Android secure session storage | COMPLETED (Keystore-backed) |
| Backend logout / session revocation | COMPLETED |
| Security headers | COMPLETED |
| Rate limiting improvements | COMPLETED |
| GitHub Actions APK verification + SHA-256 | COMPLETED |
| Release signing configuration | ALREADY PRESENT (env-driven, no keystore in repo) |
| Existing offline features (BLE, mesh, Wi-Fi, location…) | PRESERVED |
| E2EE for internet messages | PARTIALLY IMPLEMENTED (transport + local E2EE exist; server still stores plaintext for online path) |
| Email OTP / full NOVA ID recovery | NOT IMPLEMENTED (stubs remain honest) |
| Physical device / two-phone tests | BLOCKED BY MISSING ACCESS (no Android SDK / devices in this environment) |

## Changes Made

### 1. Android – Secure session storage (HIGH)
- **New file**: `app/src/main/java/com/novalink/app/auth/SecureSessionStore.kt`
  - Uses existing `SecureBox` (AES-256-GCM + Android Keystore).
  - Access token, refresh token and account JSON are encrypted at rest.
  - Device ID remains in ordinary private SharedPreferences (not a secret).
  - Backward-compatible read path for any pre-upgrade plaintext values.
- **Updated**: `app/src/main/java/com/novalink/app/auth/HttpAuthRepository.kt`
  - All token / account persistence now goes through `SecureSessionStore`.
  - Logout improved: if access token is already expired it still sends the refresh token so the server can revoke it.
  - No logging of tokens.

### 2. Backend – Session & transport hardening
- **Logout** (`POST /v1/auth/logout`) now accepts:
  - Valid access token + optional refresh token, or
  - Refresh token alone (so an expired access token no longer blocks revocation).
- **Security headers** added on every response:
  - `X-Content-Type-Options: nosniff`
  - `X-Frame-Options: DENY`
  - `Referrer-Policy: no-referrer`
  - `Permissions-Policy` (camera/microphone/geolocation denied by default)
  - HSTS when `NODE_ENV=production`
- **Rate limit** on `GET /v1/conversations` (60/min).

### 3. GitHub Actions
- After APK collection the workflow now:
  - Runs `apksigner verify --print-certs` when available.
  - Generates SHA-256 checksum files for every APK.
  - Writes results into the job summary.

### 4. Tests
- Added `SecureSessionStoreTest.kt` (contract / model smoke test).
- Existing backend tests and Android unit tests left intact.

## What Was Intentionally NOT Changed
- Package name / applicationId (`com.novalink.app`)
- Offline BLE, Wi-Fi Direct, mesh, QR, location, safe zones, SOS, offline maps
- Room schema and existing migrations
- Compose UI / Chats redesign
- No production keystore was generated or committed (owner retains control)

## Signing Instructions (Owner)

1. Generate a production keystore **once** (keep it offline / in a password manager):
   ```bash
   keytool -genkeypair -v -keystore novalink-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias novalink
   ```
2. Store the following as **GitHub repository secrets** (never commit them):
   - `NOVA_KEYSTORE_BASE64` – base64 of the `.jks` file
   - `NOVA_KEYSTORE_PASSWORD`
   - `NOVA_KEY_ALIAS`
   - `NOVA_KEY_PASSWORD`
3. The existing workflow already reads these secrets and signs the release APK when present. Without them the release APK is still produced but signed with the debug key (explicitly logged).

## Remaining Limitations (Honest)
- Full E2EE for *online* messages (server still sees plaintext) requires a dedicated key-exchange protocol; local/offline path already uses ECDH + AES-GCM.
- Email verification, OTP, and password-reset flows remain stubs (return clear “not available” messages).
- No Android SDK in this authoring environment → compilation and device tests must run via GitHub Actions / physical phones.
- Access-token revocation list (before natural 15-minute expiry) is not yet implemented; refresh-token revocation and rotation are in place.

## Verification Performed
- Static review of all modified files.
- Syntax integrity of backend (structure preserved).
- No deletion of existing features or tests.
- Manifest, package identity and signing config left compatible with future updates.

---
**Next recommended steps for the owner**
1. Push this tree to the private repository on branch `nova-vip-backend-signing`.
2. Add the four signing secrets listed above.
3. Trigger the GitHub Actions workflow and download the signed APK + `.sha256` files.
4. Perform two-device BLE / mesh regression tests.
