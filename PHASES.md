## UI/UX professional redesign pass (0.6.1)

Goal: minimalist, clean, premium, human-designed interface while preserving every feature.

### Design system
- Softer navy surfaces, reduced neon intensity, no background grid.
- Tighter spacing scale (4 pt base) and slightly smaller corner radii.
- Cleaner typography hierarchy (two clear roles: headings + body).
- Glass cards with subtler borders and lighter entry animation.
- Compact LinkRibbon (short labels, only show non-zero chips where useful).
- Cleaner floating nav bar (less glow, clearer active state).

### Screens simplified
- Home: shorter labels on stat tiles, cleaner brand line.
- Nearby: short Wi-Fi Direct description; shorter titles.
- Mesh, Emergency, Safe zones, Offline maps, Diagnostics, Status/Settings: long explanatory paragraphs shortened to one clear line where possible.
- All ScreenTitle headers: title + optional one-line subtitle + compact status.

### Preserved
- All Bluetooth, Wi-Fi Direct, GPS, mesh, encryption, chat, maps, SOS, pairing logic.
- Existing navigation graph and real data bindings.
- Unit tests and GitHub Actions workflow.

Not build-verified in this environment (no Android SDK). Physical two-phone testing still required for networking claims.

## VIP Phase 6 — Instant Connect / Ultra Speed (static edits; NOT compiled in the authoring environment)

Version 0.6.0 (versionCode 6).

### Implemented in this pass (code changes only)
- **Instant Connect Engine (LinkManager)**:
  - BLE advertise mode set to `ADVERTISE_MODE_LOW_LATENCY` + high TX power for faster discovery.
  - BLE scan mode set to `SCAN_MODE_LOW_LATENCY` with aggressive match settings and zero report delay when actively discovering.
  - Faster UI publish on first sighting or significant RSSI change (≤600 ms).
  - Auto-reconnect: lower-fingerprint side initiates after ~3 s, higher side after ~8 s; simple backoff after failures.
  - L2CAP connect bounded to 8 s; GATT/PSM read timeout reduced to 6 s for snappier failure feedback.
  - `reevaluateScan()`: after sessions connect/disconnect, scan mode backs off to BALANCED when sessions exist (still scans so new devices appear).
  - Explicit connection progress via existing Core.connecting / linkError paths; no fake “connected” states.
- Preserved: existing L2CAP data path, Session ECDH + AES-GCM, Wi-Fi Direct promotion path, mesh store-and-forward, Keystore crypto, Room vault, minSdk 29, package `com.novalink.app`.
- GitHub Actions workflow still extracts ZIP / finds settings, generates wrapper, builds debug+release, runs unit tests.

### Still not done / requires physical two-phone testing
- Measured discovery time, connection establishment time, location latency, battery impact.
- Real multi-hop mesh route table (current design remains bounded flood + hop limit + E2E encryption).
- Road-based offline routing (still straight-line + gazetteer).
- Continuous background scanning without user consent (intentionally avoided).
- Hardware validation of BLE L2CAP, Wi-Fi Direct group formation, automatic transport switch, SOS background delivery.
- No Android SDK / Gradle wrapper jar in this authoring environment; builds are expected from GitHub Actions on the uploaded ZIP.

### Compatibility notes
- minSdk remains 29 (BLE L2CAP requirement). Feature detection already used for Wi-Fi Direct and missing hardware.
- LOW_LATENCY scan/advertise may be throttled by some OEMs or when the screen is off; the app does not claim fixed connection times.

## VIP4 pass (static edits; NOT compiled in the authoring environment)
Done in code, not build-verified here (no Android SDK, no Gradle wrapper jar, no devices):
- Shared chrome: every screen that uses ScreenTitle now shows a live link ribbon (link on/off, connected, nearby, paired) from Core state. Chips wrap on narrow screens.
- Home: safe-zone count, SOS reachability, and shortcuts to Safe zones, Nearby, and Diagnostics. Values come from Core.
- Map: full-screen osmdroid with LIVE/STALE/OFFLINE badges, accuracy, update age, battery only when a reading exists, offline-tile chip, permission and empty states. Straight-line routes and region outlines are unchanged. Night tiles remain an invert filter, not a separate style.
- New Diagnostics screen: real permission, Bluetooth, GPS, notification, camera, Wi-Fi Direct, and battery-optimization checks.
- New Safe zones: encrypted local storage (same Keystore AES-GCM path as contacts), circle from a real GPS fix, entry/exit alerts only after a clear crossing (accuracy that overlaps the edge does not alert). Unit tests in SafeZoneRulesTest.
- Chat header uses the midnight surface. Version 0.3.0 (versionCode 3).
- GitHub workflow finds settings.gradle.kts or extracts NOVA-LINK-VIP-FINAL.zip, generates the Gradle 8.9 wrapper, builds debug and release, runs unit tests, and uploads the APK.
Not done / not verified:
- No `./gradlew :app:assembleDebug` and no unit-test run in this environment.
- BLE, Wi-Fi Direct, QR scan, two-phone GPS sharing, mesh relays, and offline tile downloads were not exercised on hardware.
- Mesh still floods encrypted envelopes to connected neighbours. There is no discovered multi-hop route table. Unpaired phones still cannot relay.
- Offline search is still the built-in gazetteer plus saved places. Routing is still a straight line, not roads.
- gradle-wrapper.jar is still absent from the ZIP; the workflow generates it.

# NOVA LINK phase record (nothing here is compiled or run in the authoring environment)

## Phase 2 - location state machine: CODE COMPLETE, AWAITING GITHUB ACTIONS
Already present at start: LocState (LIVE/UPDATING/STALE/OFFLINE/PERMISSION_REQUIRED/GPS_UNAVAILABLE), per-device state,
age-based timestamps (clock-skew safe), 15 s heartbeat, last-successful-update display, unpair stops sharing.
Fixed in this pass:
1. A position frame no longer resets the peer's reported "no permission / GPS off" to OK (race with the status frame).
2. A phone whose GPS is off or permission missing no longer re-sends its old fix (LocationRules.shouldSendPosition).
3. Re-sent older fixes keep the stored coordinates and only update the reception time (LocationRules.merge).
Tests added: positionOnlySentWhileTrackingWithAFix, ageFromWireMissingIsNull, mergeKeepsNewestMeasurementAndRecordsReception.
Known limits: GPS runs only while a paired device is connected (battery choice); Android may kill the service on
aggressive-battery phones; START_STICKY restart from background can be refused by Android 12+.
## Phase 3 mesh / Phase 4 redesign / Phase 5 two-phone tests: NOT STARTED

## Build fix 1 (from the first real GitHub Actions error log)
MainActivity.kt: added import androidx.compose.runtime.saveable.rememberSaveable.
MapScreen.kt: added imports androidx.compose.material3.Text and TextButton.
More compile errors may appear once these are fixed; each CI run is the only real check.

## Ultimate upgrade pass (static edits only; NOT compiled or run by the author)
Done in code:
- New MESH tab / MeshScreen: real node graph (this phone, paired connected, paired offline), store-and-forward queue size,
  nearby unpaired count, relay on/off, paired-device list with Message button, mesh message list with states.
- Message states now QUEUED/SENT/RELAYED/DELIVERED/FAILED (RECEIVED for incoming). UI labels: Sending, Sent, Relayed,
  Delivered, Pending, Failed (data/MeshStatus.kt, unit tested).
- RELAYED only after a relay phone sends a hop-level "ra" frame saying it accepted the envelope; DELIVERED only after the
  destination's end-to-end acknowledgement. FAILED when the mesh expires or gives up.
- Map: markers are persistent and glide to new positions (900 ms) instead of being recreated each update.
- Tests: MeshStatusTest (states, topology).
Not done / limits:
- gradlew, gradlew.bat and gradle-wrapper.jar are NOT in this ZIP (no network here to obtain the jar); the GitHub workflow regenerates them.
- No route discovery: envelopes are flooded to connected neighbours; relays that are not direct neighbours are not visible.
- Relays and the origin only know directly connected paired phones; unpaired phones cannot relay (no mesh key / trust).
- Wi-Fi Direct and BLE paths are unchanged and untested on real phones. No two-phone or three-phone test was run.
- Full premium redesign of all 14 screens is NOT finished: the existing dark/glass theme is reused; only the new Mesh screen was added.
- Two peers with the same display name share one map marker.

## First green build (GitHub Actions run #53): APK built successfully.
Unit tests: 68 ran, 62 passed, 6 failed (all MeshEnvelopeTest). Cause: JSONObject is stubbed in plain-JVM tests.
Fix applied: testImplementation("org.json:json:20231013"). Needs one more CI run to confirm the 6 tests now pass.

## VIP redesign pass (static edits; NOT compiled or run by the author)
Done: design system (Theme.kt), glass neon cards with entrance animation, press-feedback buttons, pulsing connected dots,
grid+glow backdrop, floating glass nav bar (6 tabs), NavHost transitions, new splash, new onboarding (first launch only),
Home: Mesh + Nearby tiles (real data), Mesh quick tile, neon hero; chat gradient bubbles; map: Me/Peer recentre buttons, night tile filter.
Not done: per-screen re-layout of Nearby, Pairing, QR, Device, Emergency, Settings, Offline maps (they only inherit the new components);
no bottom sheets or custom dialogs; no screenshots were produced; the night map filter is an inverted-colour approximation;
gradle wrapper jar still absent from the ZIP (workflow regenerates it); no on-device or two-phone testing.

## Master Upgrade Pass — 2026-12-03 (static edits; NOT compiled in authoring environment)

Version target: 0.7.0

### Delivered in this pass
1. **Complete repository audit** → `AUDIT.md`
2. **Modular authentication architecture**
   - `auth/AuthModels.kt` — NovaAccount, SessionToken, AuthResult, AuthState
   - `auth/AuthRepository.kt` — full contract (register, login, OTP, recovery, devices…)
   - `auth/LocalAuthRepository.kt` — offline local profile so UI works today
   - Wired into `Core` (`account`, `authState`, `authRepo`)
3. **Backend contracts** → `docs/BACKEND_CONTRACTS.md`
   - Exact API shapes for auth, internet messaging, WebRTC signalling, AI proxy, admin
   - Security requirements for any future server
4. **Preserved 100% of existing offline functionality**
   - BLE L2CAP, Wi-Fi Direct, encrypted sessions, mesh store-and-forward,
     QR, location, SOS, safe zones, offline maps, design system, unit tests, CI.

### Explicitly NOT claimed as working
- Internet login / OTP / password recovery (requires backend)
- Online messaging / presence / push
- Voice & video calls (requires WebRTC + signalling + TURN)
- AI features (requires external service)
- Admin panel
- Any runtime behaviour not verified on physical devices

### How to verify
1. Push to GitHub → Actions builds debug + release APKs
2. Install on two phones → test BLE discovery, pairing, messaging, location, SOS
3. When a backend is ready, implement `AuthRepository` against the contracts; the UI can switch from LocalAuthRepository without rewriting screens.


## Complete Remaining Features Pass — 2026-12-03

Version 0.7.1 (versionCode 9).

### Client
- Internet messaging repository + models + NoOp implementation
- WebRTC CallManager contract + NoOp implementation (never fakes active calls)
- AI assistant contract + NoOp implementation
- Core wires all three to safe defaults-ops

### Backend (new)
- Complete runnable Node.js server (Express + WebSocket + SQLite)
- Auth, conversations, messages, user search, AI proxy, admin list
- WebRTC signalling relay over /v1/realtime
- .env.example, package.json, README with deployment instructions

### Documentation
- IMPLEMENTATION_REPORT.md
- Updated FEATURE_STATUS.md

### Honesty
No internet, voice, video or AI feature is claimed operational until the backend is deployed, client HTTP/WebSocket clients are wired, WebRTC + STUN/TURN are configured, and real devices are used for testing.

## Ultimate UI Upgrade — 0.8.0 (2026-12-04)

Visible redesign of the shared design system (Theme.kt), Splash, and Home brand header.
All screens inherit the new deep-navy / neon-cyan identity through Glass, GradientButton, StatusChip, StatTile, NovaBackdrop.
No offline functionality removed. Backend and contracts from 0.7.x retained.
Not compiled in authoring environment (no Android SDK).

## Ultimate Complete Package — 0.9.0 (2026-12-04)
- Version 0.9.0 / versionCode 11
- FEATURE_VERIFICATION.md matrix (exact statuses)
- Expanded strings.xml (permissions, backend/call/AI unavailable messages)
- Single delivery ZIP: NOVA-LINK-ULTIMATE-COMPLETE.zip
- Package name and offline core preserved
- No claim of WhatsApp-level internet feature completion without backend + devices
