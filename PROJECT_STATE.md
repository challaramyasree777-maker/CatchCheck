# CatchCheck — Project State

> **Last updated:** 2026-12-19
> **Current phase:** Step 1 — Android/Kotlin/Jetpack Compose project scaffold built. Five-screen Compose UI shell navigable, all content is hardcoded placeholder data. No real camera, measurement, or ML integration yet.

## 01 · Repository Structure

```
CatchCheck/
├── README.md
├── SPEC.md
├── PROJECT_STATE.md                       # This file
├── .gitignore
├── assets/
│   └── catchcheck-banner.svg
├── docs/
│   ├── README.md
│   ├── ARCHITECTURE.md
│   ├── DECISIONS.md
│   ├── DEMO_SCRIPT.md
│   ├── EVIDENCE_MODEL.md
│   ├── MLS_RULES.md
│   └── VALIDATION_PLAN.md
└── android/
    ├── .gitignore
    ├── build.gradle.kts                   # Root build (applies plugins)
    ├── gradle.properties                  # JVM args, caching, Kotlin style
    ├── gradle/
    │   ├── libs.versions.toml             # Version catalog (AGP 9.5.3, Kotlin 2.2.10, Compose BOM 2026.02.01)
    │   └── wrapper/
    │       └── gradle-wrapper.properties  # Gradle 8.14.2
    ├── gradlew / gradlew.bat              # Wrapper scripts
    ├── settings.gradle.kts                # Root project name, :app include
    └── app/
        ├── .gitignore
        ├── build.gradle.kts               # compileSdk 37, minSdk 28, Compose enabled, Navigation + Material3 + Icons
        └── src/
            ├── androidTest/.../ExampleInstrumentedTest.kt
            ├── test/.../ExampleUnitTest.kt
            └── main/
                ├── AndroidManifest.xml    # Camera permission NOT yet declared
                ├── keepRules/rules.keep
                ├── res/                    # Launcher icons, themes.xml, colors.xml, strings.xml, backup/data-extraction rules
                └── java/com/example/catchcheck/
                    ├── MainActivity.kt                # NavHost, bottom NavigationBar, 5 routes
                    ├── navigation/
                    │   └── Screen.kt                  # Screen enum: Home, Capture, AISelection, MeasurementResults, BatchEvidence
                    └── ui/
                        ├── theme/
                        │   ├── Color.kt               # Navy/teal dark palette, status colors
                        │   ├── Theme.kt               # darkColorScheme, status bar styling
                        │   └── Type.kt                # Typography scale
                        └── screens/
                            ├── HomeScreen.kt          # New Inspection button, quick actions, demo-ruleset warning
                            ├── CaptureScreen.kt       # Camera placeholder (no CameraX yet), gallery pick stub
                            ├── AISelectionScreen.kt   # 8 demo species with MLS (hardcoded), radio selection
                            ├── MeasurementResultsScreen.kt  # "--.- cm" placeholder, MLS comparison stub
                            └── BatchEvidenceScreen.kt # 6 demo fish with static counts, Sign/Export QR stubs
```

## 02 · Features Already Implemented

**Step 1 scaffold — Jetpack Compose UI shell only, all data hardcoded:**

| # | Feature | Status | Notes |
|---|---|---|---|
| 1 | Android project scaffold | Done | AGP 9.5.3, Kotlin 2.2.10, Compose BOM 2026.02.01, compileSdk 37, minSdk 28 |
| 2 | Five-screen Compose navigation | Done | `NavHost` with 5 routes; back navigation works on child screens; bottom `NavigationBar` on Home only |
| 3 | HomeScreen | Done | Title, subtitle, "DEMO RULESET" warning card, "New Inspection" button, quick-action cards for Species/Results/Batch, "No recent batches" placeholder, offline-mode indicator |
| 4 | CaptureScreen | Done | "Camera feed" placeholder with icon, alignment guidance card, "Capture Image" button (stub), "Pick from Gallery" button (stub) |
| 5 | AISelectionScreen | Done | Scrollable species list (8 hardcoded species), radio-button selection, "Confirm Species" button (stub), "TEST_ONLY" warning |
| 6 | MeasurementResultsScreen | Done | Species label (hardcoded "Indian Mackerel"), "--.- cm" placeholder, MLS comparison row (MLS 14.0 / Measured --.- / Status PENDING), uncertainty band card, "Set Endpoints" and "Re-measure" buttons (both stubs) |
| 7 | BatchEvidenceScreen | Done | Summary chips (Total/Compliant/Below/Border — counts from static list), scrollable batch list (6 hardcoded fish), "Sign" and "Export QR" buttons (stubs), ruleset reference footer |
| 8 | Dark theme | Done | Navy/teal palette: `darkColorScheme`, custom `Typography`, status bar/nav bar styled dark |

## 03 · Features Not Implemented

| # | Feature | Status |
|---|---|---|
| 1 | Reference mat detection and ArUco calibration | Not started |
| 2 | Perspective correction (homography) | Not started |
| 3 | Manual fish endpoint measurement | Not started — "Set Endpoints" button is a stub |
| 4 | MediaPipe MagicTouch interactive segmentation | Not started |
| 5 | Real species selection with persistence | Not started — list is hardcoded `demoSpecies` |
| 6 | Local demo MLS rules engine | Not started — MLS values are hardcoded in `FishSpecies.mlsCm` |
| 7 | Uncertainty-aware three-state screening | Not started — status labels are hardcoded |
| 8 | Multi-fish batch management | Not started — `demoBatch` is a static list |
| 9 | Room database persistence | Not started — no database dependency added yet |
| 10 | Android Keystore evidence signing | Not started — "Sign" button is a stub |
| 11 | QR-based offline verification | Not started — "Export QR" button is a stub |
| 12 | CameraX capture with alignment guide | Not started — only a placeholder icon shown; camera permission not yet in manifest |
| 13 | Capture quality gate | Not started |
| 14 | Gallery image import | Not started — "Pick from Gallery" button is a stub |
| 15 | Ruleset update distribution | Not started |
| 16 | Optional cloud sync | Not started |
| 17 | Voice guidance (Malayalam/Hindi/English) | Not started |
| 18 | Automated species classification | Deferred to later version |

## 04 · What Works and What Does Not Work

**Based on manual testing on a real device (Android phone), 2026-12-19:**

### Confirmed working
- App launches and stays open — no crashes or ANRs
- All five screens are reachable via bottom navigation and quick-action cards
- Back navigation returns from child screens to Home
- Scrollable lists (species selection, batch observations) render and scroll correctly
- Dark theme applies correctly across all screens
- Iconography and typography render correctly

### Known not working (expected for this step)
- **Camera capture**: "Capture Image" button shows a placeholder camera icon with the text "CameraX integration pending"; tapping does nothing meaningful
- **Gallery import**: "Pick from Gallery" button does nothing (stub)
- **"Set Endpoints"** and **"Re-measure"** buttons on MeasurementResultsScreen are stubs — tapping does nothing
- **"Sign"** and **"Export QR"** buttons on BatchEvidenceScreen are stubs — tapping does nothing
- **"Confirm Species"** button on AISelectionScreen is a stub — tapping does nothing beyond visual selection state

### Placeholder / hardcoded data (clearly marked as such)
- **Species list** (`AISelectionScreen.kt:25-34`): `demoSpecies` — 8 hardcoded `FishSpecies` entries with fabricated MLS values (e.g. Indian Mackerel 14.0 cm). Marked as "TEST_ONLY — MLS values are demo placeholders" in the UI.
- **Measurement display** (`MeasurementResultsScreen.kt:86-87`): shows `--.-` with "PENDING" status. The species "Indian Mackerel / Rastrelliger kanagurta" and MLS "14.0 cm" are hardcoded constants, not real measurements.
- **Batch list** (`BatchEvidenceScreen.kt:31-38`): `demoBatch` — 6 hardcoded `BatchFish` entries with synthetic lengths and statuses (2 Compliant, 1 Below, 2 Borderline). Summary chip counts are computed from this static list.
- **Screening status labels**: "Compliant", "Below MLS", "Borderline", "Unmeasured" — these are the current wording used on the BatchEvidenceScreen. The "Below / Above / Review" three-state labels planned for Step 6 are not yet applied.
- **Demo ruleset notice**: "DEMO RULESET — All MLS rules are TEST_ONLY. Not yet verified against official Gazette." — shown on HomeScreen. The Step 6 "DEMO RULESET, NOT A LEGAL DETERMINATION" banner will replace this wording.

## 05 · Build and Test Status

| Item | Status |
|---|---|
| Android project created | Yes — `android/` directory |
| Gradle build (`assembleDebug`) | Yes — APK built and installed on device for manual testing |
| Unit tests (`ExampleUnitTest.kt`) | Template only, not yet run |
| Integration tests | None |
| UI tests (`ExampleInstrumentedTest.kt`) | Template only, not yet run |
| APK installed on device | Yes |
| Device tested | Yes — manual walkthrough on Android phone |
| iQOO device benchmarked | N/A |

## 06 · Current Errors

**No build errors.** The project compiles and the APK installs and runs.

**No runtime crashes.** All five screens are reachable and stable.

**Known gaps (not errors — intentionally deferred):**
- No `CAMERA` permission declared in `AndroidManifest.xml` — will be added when CameraX is integrated (Step 2)
- No CameraX, OpenCV, MediaPipe, Room, or Keystore dependencies in `build.gradle.kts` — will be added per-step
- `gradle.properties` is committed and contains no secrets or machine-specific paths

## 07 · Environment

| Item | Details |
|---|---|
| Operating system | Windows 11 Home Single Language |
| Git | Installed; repository at `D:\CatchCheck` |
| Branch | `main` |
| AGP | 9.5.3 |
| Kotlin | 2.2.10 |
| Compose BOM | 2026.02.01 |
| compileSdk / targetSdk | 37 |
| minSdk | 28 |
| Gradle | 8.14.2 (wrapper) |
| JDK | foojay-resolver-convention 1.0.0 (auto-provisioned by Gradle) |

## 08 · Exact Next Step

**Step 2: Integrate CameraX with alignment guide overlay.**

1. Add `CAMERA` permission to `AndroidManifest.xml`.
2. Add CameraX dependencies to `app/build.gradle.kts` (camera-core, camera-camera2, camera-lifecycle, camera-view).
3. Implement runtime permission request flow for `CAMERA`.
4. Replace the placeholder camera icon in `CaptureScreen.kt` with a real `PreviewView` (or Compose `AndroidView` wrapping it).
5. Draw alignment guide overlay (ArUco marker zones, fish placement rectangle) on top of the preview.
6. Wire the "Capture Image" button to `ImageCapture.takePicture()`.
7. Save captured frame to app-internal storage for later measurement.

Do **not** add OpenCV, MediaPipe, or ArUco detection yet — only the camera feed and capture.

See [SPEC.md](SPEC.md) §07 for the full build sequence.

## 09 · Files Changed

| Date | Files | Description |
|---|---|---|
| 2026-12-19 | SPEC.md, PROJECT_STATE.md, .gitignore | Created project specification, state tracking, and ignore rules |
| 2026-12-19 | `android/` (all files) | Step 1: Android/Kotlin/Compose project scaffold with 5-screen navigation shell, dark theme, and hardcoded demo data |
| 2026-12-19 | PROJECT_STATE.md | Updated with build status, what works / doesn't work, placeholder data audit, and Step 2 next action |

## 10 · Commands and Tests Executed

| Date | Command / Action | Result |
|---|---|---|
| 2026-12-19 | `git log --oneline -20` | Confirmed 14 documentation-only commits on main |
| 2026-12-19 | Android project scaffold created | AGP 9.5.3, Kotlin 2.2.10, Compose, Navigation, Material3 |
| 2026-12-19 | `./gradlew assembleDebug` | Build succeeded; APK generated |
| 2026-12-19 | APK installed on Android phone | Installed successfully |
| 2026-12-19 | Manual walkthrough on device | All 5 screens reachable; camera/gallery/sign/export stubs confirmed non-functional; no crashes |
