# NOVA LINK — Next Generation Communication Platform

**Offline-first · Secure · Peer-to-peer · Android (Kotlin + Jetpack Compose)**

## Current Status — Ultimate UI Upgrade 0.8.0 (2026-12-04)

| Area | Status |
|------|--------|
| BLE discovery + encrypted messaging | Implemented (needs 2-device test) |
| Wi-Fi Direct transport | Implemented (optional, needs 2-device test) |
| Mesh store-and-forward | Implemented (relay ACKs honest) |
| QR pairing | Implemented |
| Live location + Safe zones | Implemented |
| SOS emergency | Implemented |
| Offline maps | Implemented |
| Modern dark design system | Implemented |
| Local account profile | Implemented (offline) |
| Internet accounts / OTP | Architecture ready — needs backend |
| Online messaging / push | Architecture ready — needs backend |
| Voice / Video calls | Not implemented (needs WebRTC + signalling) |
| AI assistant | Not implemented (needs external service) |
| Admin panel | Not implemented |

**Build**: GitHub Actions workflow produces debug + release APKs.  
**This authoring environment has no Android SDK** — compilation and device testing must be done via CI and physical phones.

See `AUDIT.md` for the full repository audit and `docs/BACKEND_CONTRACTS.md` for the exact server APIs required to unlock internet features.

---

# NOVA LINK (native Android, Kotlin + Jetpack Compose)

## VIP4 pass (2026-12-02) — not compiled here
Version 0.3.0. Visible changes: live link ribbon on titled screens, full-screen map with device cards (status, accuracy, age, battery only when received), Diagnostics screen, Safe zones (encrypted, real GPS centre, entry/exit only on a clear crossing).
This environment has no Android SDK and no Gradle wrapper jar, so the author did not run `./gradlew :app:assembleDebug` or the unit tests. Do not treat two-phone BLE, Wi-Fi Direct, QR, mesh, or offline routing as tested.
The workflow at `.github/workflows/android.yml` builds whichever tree contains `settings.gradle.kts`, or extracts `NOVA-LINK-VIP-FINAL.zip` if the Gradle project is not already checked out.

## VIP redesign pass (2026-12-02)
Design system in ui/Theme.kt (colour tokens N, spacing Sp, radii Rad, typography, Glass cards with neon outline and entrance
animation, press-feedback buttons, pulsing status dots, tech-grid backdrop, MapFab). Floating glass navigation bar with animated
active tab, animated screen transitions, redesigned splash, first-launch onboarding, Home dashboard with Mesh/Nearby tiles and
Mesh quick access, gradient chat bubbles, map recentre buttons and an inverted-colour night tile filter.
All screens pick up the new look through the shared components; screens were NOT individually re-laid-out.
Build status: the previous version built on GitHub Actions; this redesign pass has NOT been compiled by the author.

Offline Android-to-Android text messaging, location sharing and text status.
No SIM, no internet, no server, no extra hardware.

## Update 2026-12-01 (everything below is UNCOMPILED and UNTESTED on devices)
No Android SDK / Gradle / Kotlin compiler was available, so NOTHING here has been built, unit-tested or run.
Library calls were checked against official docs/javadoc only for: zxing-android-embedded 4.3.0 (ScanContract/ScanOptions,
needs SDK 24+), osmdroid 6.1.x CacheManager (possibleTilesInArea, downloadAreaAsyncNoUI, cleanAreaAsync) and
SqlTileWriter (purgeCache, getSize). Room 2.6.1 + KSP 1.9.24-1.0.20 versions were NOT verified against each other.

Contents of the source tree (reviewed, not compiled):
- Emergency contacts (encrypted, Call/SMS via intents, no silent sending), SOS delivery status, low-battery alerts.
- Wi-Fi Direct (link/WifiDirectManager.kt, link/Transport.kt): same encrypted Session protocol over TCP; optional, off by
  default; Bluetooth is unaffected. Connection type shown in the UI.
- QR pairing (data/QrPayload.kt, ui/QrScreens.kt): signed public identity only, 10-minute validity, then the normal
  6-digit confirmation on both phones.
- Room database (db/*, data/Store.kt): peers, messages, fixes, history, mesh queue, regions, places; sensitive fields
  encrypted with an Android Keystore AES-256-GCM key; one-time migration from the old SharedPreferences.
- Mesh (mesh/*): signed, end-to-end encrypted store-and-forward envelopes with ids, duplicate suppression, hop limit,
  expiry, acks, retry with backoff. Needs other NOVA LINK phones as relays; range is NOT unlimited.
- Maps (maps/*, ui/MapScreen.kt, ui/OfflineMapsScreen.kt): osmdroid tile downloads (max 15,000 tiles per region) stored
  locally, offline display, region list/delete, free-space display.

Honest limits of the maps feature:
- Offline SEARCH covers only saved places, paired devices and a built-in list of ~30 Pakistani cities. No street/address/POI search.
- Routing is a STRAIGHT LINE with distance and bearing. There is NO road routing engine and no turn-by-turn.
- Downloads use the public OpenStreetMap tile server, whose policy limits bulk downloading.
Unit tests written (not run): BatteryAlertTrackerTest, EmergencyRulesTest, QrPayloadTest, MeshPolicyTest,
MeshEnvelopeTest, DirectRouteTest, GeoMathTest. No instrumented tests exist; Wi-Fi Direct, camera scanning, Room
migration and mesh over real radios have never been exercised.

## Status: NOT YET BUILT OR TESTED (changes of 2026-11-30 also uncompiled)
Update 2026-11-30: automatic two-way live location added (Core.peerFix, Session "p" frame, LinkService location
tracking, new Location screen, GeoMath + GeoMathTest). Written without a compiler: no Android SDK was available.
This code was written without a compiler or phones available. It may contain compile errors
and has never been run on a device. Treat it as a first draft. Run the GitHub build, then test
with two real phones, and send back any error text so it can be fixed.

## Redesign (2026-11-30, second pass, uncompiled)
Visible changes: new Home dashboard (animated radar hero, live stats, quick access, recent activity), floating
navigation bar, new Map tab (real OpenStreetMap via osmdroid, adds INTERNET permission for tiles only), device
dashboard (battery, charging, carrier, SIM, Wi-Fi, Bluetooth received from the paired phone), Emergency screen
(real SOS text + location to paired devices). Not implemented: light theme, Urdu, voice/image/video/file chat,
read receipts, emergency contacts, safe zones, offline map packages, route display, Wi-Fi Direct, mesh.

## What is implemented
- Splash, Home, Nearby, Pairing, Chat, Location, Text status, Settings (dark theme, Compose).
- Discovery: BLE advertising + scanning (service UUID + 8-byte id from the identity key).
- Data link: BLE L2CAP socket (Android 10+). PSM is published via a GATT characteristic.
- Security: ECDSA P-256 identity key in Android Keystore; per-session ECDH P-256; HKDF-SHA256;
  AES-256-GCM with strict counters (replay/reorder rejected).
- Pairing: both users confirm the same 6-digit code (protects against interception). An unknown
  device is only accepted while "Allow pairing" is on (2 minutes) or when you start the pairing.
- Trusted devices reconnect automatically while NOVA LINK is on (foreground service, visible notification).
- Notification when a trusted device really connects (max once per minute per device).
- Messages: Queued -> Sent -> Delivered (acknowledged). Unacknowledged texts are re-sent on reconnect.
- Location: automatic two-way sharing. While at least one trusted device is connected, GPS runs inside the
  foreground service and each position is sent (encrypted, not added to chat) to every connected trusted device.
  Received positions are stored as "last known" with a timestamp and shown after disconnection.
  Unpairing removes the device and its stored position at once. "Send once" chat locations still exist as before.

## Not included / limits
- Wi-Fi Direct is optional (see above); without it range and speed are those of Bluetooth LE.
- No distance is guaranteed. Walls, bodies, phone models and interference all matter.
- No boot auto-start. Open the app and tap "Turn on" after a reboot.
- Live location needs the Precise location permission and the foreground service started from the open app.
  After a reboot or if Android kills the service you must reopen the app (no boot auto-start, no ACCESS_BACKGROUND_LOCATION).
- Android or the phone maker may still limit background scanning (battery saver, Doze).
- No Accessibility Service, no permission bypass.
- Messages and trusted devices are stored encrypted in the Room database (see above; unverified on devices).

## Build with GitHub only (phone is enough)
1. Create a repository on github.com (browser) and upload every file/folder of this project,
   keeping the structure (including the `.github` folder).
2. Open the **Actions** tab, select **Android build**, tap **Run workflow** (it also runs on every push).
3. When it finishes, open the run and download the artifact `novalink-debug-apk`; unzip it and install the APK.
4. If it fails, open the run summary ("Build failed") or download `build-logs`.

The workflow creates the Gradle wrapper itself (`gradle wrapper`), so no wrapper jar has to be uploaded.

### Release signing (optional)
Add repository secrets `NOVA_KEYSTORE_BASE64`, `NOVA_KEYSTORE_PASSWORD`, `NOVA_KEY_ALIAS`, `NOVA_KEY_PASSWORD`.
Without them the release APK is signed with the debug key: installable for testing, not for stores.

## Testing with two phones (Android 10+, Bluetooth LE with advertising support)
1. Install on both, open, grant Bluetooth (and notification) permissions, tap **Turn on**.
2. Phone B: Nearby -> **Allow pairing**. Phone A: Nearby -> **Pair** next to the new device.
3. Compare the 6-digit codes, tap **Codes match** on both.
4. Chat, share location, set status. Walk out of range and back to check automatic reconnection.
