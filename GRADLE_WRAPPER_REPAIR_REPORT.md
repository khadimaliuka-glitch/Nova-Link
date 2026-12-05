# Gradle Wrapper Repair Report
**Date**: 2026-12-04  
**Cause of CI failure #120**: Gradle wrapper script missing (`gradlew` / `gradle-wrapper.jar` not present in repository).

## Root cause
The project ZIP contained only:
- `gradle/wrapper/gradle-wrapper.properties` (pointing at Gradle 8.9)

It was missing:
- `gradlew`
- `gradlew.bat`
- `gradle/wrapper/gradle-wrapper.jar`

The previous workflow step tried to run `gradle wrapper` to generate them, but that requires a pre-installed `gradle` binary and failed, producing the error “Gradle wrapper script is missing”.

## Fix applied
1. Added official Gradle 8.9 wrapper files:
   - `gradlew` (Unix, executable bit set)
   - `gradlew.bat` (Windows)
   - `gradle/wrapper/gradle-wrapper.jar`
   - Kept existing `gradle/wrapper/gradle-wrapper.properties` (`distributionUrl=.../gradle-8.9-bin.zip`)
2. Updated `.github/workflows/android.yml`:
   - Replaced “Generate Gradle wrapper” step with “Verify Gradle wrapper”
   - The step now checks that the three required files exist, makes `gradlew` executable, and prints `./gradlew --version`
3. No Gradle version, AGP, Kotlin, SDK, or dependency versions were changed.
4. No application features, backend code, or security changes were touched.

## Local verification performed
| Check | Result |
|-------|--------|
| Wrapper files present | PASS |
| `bash gradlew --version` | PASS — Gradle 8.9 reported |
| Workflow YAML syntax | PASS |
| Android SDK / full `assembleDebug` | NOT RUN (no Android SDK in this environment) |
| GitHub Actions live run | NOT RUN (must be triggered by owner) |

## Changed files
- `gradlew` (new)
- `gradlew.bat` (new)
- `gradle/wrapper/gradle-wrapper.jar` (new)
- `.github/workflows/android.yml` (verify step instead of generate)
- `GRADLE_WRAPPER_REPAIR_REPORT.md` (this file)

## Upload instructions
1. Download `NOVA-LINK-VIP-BACKEND-SIGNING-FIXED.zip`
2. Extract it
3. Push the contents of the `NovaLink/` folder to the root of your GitHub repository (or keep the `NovaLink/` subfolder if that matches your previous layout — the workflow detects either)
4. Commit and push; the workflow will pick up the committed wrapper and should pass the “Verify Gradle wrapper” step.

## Remaining / unverified
- Full Android debug/release build on GitHub Actions must still be run by you.
- Production signing still requires the four secrets (`NOVA_KEYSTORE_BASE64`, etc.).
