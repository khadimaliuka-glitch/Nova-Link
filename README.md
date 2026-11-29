# NOVA LINK (native Android, Kotlin + Jetpack Compose)

Offline Android-to-Android text messaging, location sharing and text status.
No SIM, no internet, no server, no extra hardware.

## Status: NOT YET BUILT OR TESTED
This code was written without a compiler or phones available. It may contain compile errors
and has never been run on a device. Treat it as a first draft. Run the GitHub build, then test
with two real phones, and send back any error text so it can be fixed.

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
- Location: one-shot or live (live only while the app is open), sent only to connected trusted devices.

## Not included / limits
- Wi-Fi Direct is NOT implemented. Range and speed are those of Bluetooth LE.
- No distance is guaranteed. Walls, bodies, phone models and interference all matter.
- No boot auto-start. Open the app and tap "Turn on" after a reboot.
- Live location stops when the app leaves the screen (no background-location permission is requested).
- Android or the phone maker may still limit background scanning (battery saver, Doze).
- No Accessibility Service, no permission bypass.
- Messages are stored unencrypted in app-private storage on the phone.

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
