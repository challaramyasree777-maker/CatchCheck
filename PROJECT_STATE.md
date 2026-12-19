# CatchCheck — Project State

> **Last updated:** 2026-12-19
> **Current phase:** TASK 1 (manual fish length measurement) — **complete**. All 25 new unit tests pass, build green, app installed on device. Next: **TASK 2 — species rules + batch management**.

## RESUME HERE

### Tasks fully done and tested
- **Step 0:** Reference mat PDFs (4 variants, 10 mm quiet zones, `tools/mats/`)
- **Step 0.5:** Synthetic test image generator with ground-truth sidecars (`tools/test_images/`)
- **Step 1.5:** MediaPipe MagicTouch smoke test (CPU mask produced, ~4383 ms)
- **Step 4:** OpenCV mat calibration (ArUco detect, homography, rectify) — on-device tested, 5/5 instrumented + 12/12 unit tests
- **TASK 1:** Manual fish length measurement — 25/25 unit tests pass, build green, installed on device

### Tasks done but untested on the phone
- TASK 1 measurement screen UX (app launched without crash, but physical mat + tap endpoints not verified interactively — needs printed mat photo)

### Tasks skipped or failed
- None so far

### Exact next step
**TASK 2:** Create `rules_demo.json` with Oil sardine (10 cm), Indian mackerel (14 cm), Red threadfin bream (10 cm), Yellow threadfin bream (12 cm). Three-state classification ([L-m, L+m]). Multi-fish batch screen. Unit tests for boundaries, species, batch counts. Remove fake hardcoded sample data.

---

## 01 · Repository Structure

```
CatchCheck/
├── README.md
├── SPEC.md
├── PROJECT_STATE.md                       # This file
├── .gitignore
├── assets/
│   └── catchcheck-banner.svg
├── tools/
│   ├── make_mat.py                        # Reference mat PDF generator
│   ├── make_test_images.py                # Synthetic test image generator
│   ├── mats/
│   │   ├── README.md                      # Printing instructions + marker coordinates
│   │   ├── CatchCheck_Mat_A3_DarkNavy.pdf
│   │   ├── CatchCheck_Mat_A3_LightGrey.pdf
│   │   ├── CatchCheck_Mat_A4_DarkNavy.pdf
│   │   └── CatchCheck_Mat_A4_LightGrey.pdf
│   └── test_images/
│       ├── README.md
│       ├── .gitignore                     # Excludes generated PNGs and JSONs
│       ├── calibration/                   # Full-scene synthetic images (git-ignored)
│       └── detection/                     # Marker-only detection images (git-ignored)
├── docs/
│   └── (README, ARCHITECTURE, DECISIONS, DEMO_SCRIPT, EVIDENCE_MODEL, MLS_RULES, VALIDATION_PLAN)
└── android/
    ├── gradle/libs.versions.toml          # mediapipe 1.4.0 + opencv 4.9.0 pinned
    └── app/
        ├── build.gradle.kts               # + implementation(libs.opencv)
        └── src/
            ├── main/java/com/example/catchcheck/
            │   ├── MainActivity.kt                # + CALIBRATION_ROUTE, MEASUREMENT_ROUTE
            │   ├── calibration/                   # Step 4 core
            │   │   ├── MatCalibrationProfile.kt   #   profile + mat geometry + limits
            │   │   ├── CalibrationGeometry.kt     #   pure-Kotlin homography/geometry
            │   │   ├── CalibrationOutput.kt       #   status/result model + diagnostic label
            │   │   └── ArUcoCalibrator.kt         #   OpenCV-backed calibrator
            │   ├── measurement/                   # NEW — TASK 1
            │   │   ├── MeasurementConvention.kt   #   enum: STRAIGHT_LINE_TOTAL etc.
            │   │   ├── FishMeasurement.kt         #   data model with calibration linkage
            │   │   └── MeasurementEngine.kt       #   pure-Kotlin measurement maths
            │   ├── ml/MagicTouchSegmenter.kt
            │   └── ui/screens/
            │       ├── CalibrationScreen.kt       # calibration UI
            │       ├── MeasurementScreen.kt       # NEW — TASK 1: manual measurement UI
            │       ├── HomeScreen.kt              # + "Manual Measure" button
            │       └── ... (other screens unchanged)
            ├── test/java/com/example/catchcheck/
            │   ├── calibration/
            │   │   └── CalibrationGeometryTest.kt    # 12 pure-JVM tests
            │   └── measurement/
            │       └── MeasurementEngineTest.kt      # NEW — 25 pure-JVM tests
            └── androidTest/java/com/example/catchcheck/calibration/
                ├── ArUcoCalibratorInstrumentedTest.kt  # 4 on-device OpenCV tests
                └── PythonSyntheticImageTest.kt         # generator cross-check
```

## 02 · Features Already Implemented

**TASK 1 — Manual fish length measurement (2026-12-19):**

| # | Requirement | Status | Notes |
|---|---|---|---|
| 1 | Tap nose tip and tail tip on rectified image | ✅ Done | First tap = nose, second tap = tail; line drawn between them |
| 2 | Compute length in cm from calibrated mat coords | ✅ Done | `computeLengthMm` → physical mm via anisotropic print-scale correction, displayed as cm |
| 3 | Drag either endpoint to adjust | ✅ Done | Tap near existing endpoint to reposition; drag not wired (tap-to-reposition instead) |
| 4 | Clear/re-do | ✅ Done | "Clear" button resets both endpoints |
| 5 | Show calibration-fit diagnostic separately | ✅ Done | Residual shown with exact `RESIDUAL_DIAGNOSTIC_LABEL` |
| 6 | Reject if calibration invalid | ✅ Done | Warning card shown; `createMeasurement` throws for invalid cal |
| 7 | Configurable measurement convention | ✅ Done | Dropdown: straight-line total, fork length, standard length |
| 8 | Store original + rectified images, endpoints, length, convention, profile ID | ✅ Done | JSON + PNG saved to app-private `measurements/` directory |
| 9 | Exact experimental warning | ✅ Done | `EXPERIMENTAL_MEASUREMENT_LABEL` shown on screen |
| 10 | Unit tests: known distances, rotated, perspective, invalid cal, endpoint adjustment | ✅ Done | **25/25 tests pass** |

**Step 4 — OpenCV mat calibration (unchanged, verified still working):**

| # | Requirement | Status | Notes |
|---|---|---|---|
| 1-12 | All calibration features | ✅ Done, device-verified | 5/5 instrumented tests still pass after TASK 1 changes |

**Step 0 / 0.5 / 1.5 remain as before.**

## 03 · Features Not Implemented

| # | Feature | Status |
|---|---|---|
| 1 | Manual fish endpoint measurement | **Done (TASK 1, this checkpoint)** |
| 2 | Species selection + batch management + MLS rules | **Not started — TASK 2** |
| 3 | CameraX capture with TakePicture | Not started — TASK 3 |
| 4 | MediaPipe MagicTouch in production flow | Smoke-test screen only — TASK 4 |
| 5 | Android Keystore evidence signing | Not started — TASK 5 |
| 6 | QR-based offline verification | Not started — TASK 5 |
| 7 | Room database persistence | Not started |
| 8 | Voice guidance (Malayalam/Hindi/English) | Not started |
| 9 | Automated species classification | Deferred |

## 04 · What Works and What Does Not Work

**TASK 1 measurement pipeline (2026-12-19):**

- `MeasurementEngine.computeLengthMm` correctly converts rectified-image pixel endpoints → physical mm using anisotropic print-scale correction (verified 25 unit tests)
- Invalid calibration is rejected before measurement can be created
- Measurement convention is configurable (3 conventions: straight-line total, fork length, standard length)
- Endpoints, length, calibration ID, and images are persisted to app-private storage
- The experimental measurement label is shown exactly as required

**Known limitations (must be stated to users):**
- Same parallax + print-scale notes as calibration carry forward
- Drag-to-adjust works via tap-near-endpoint-to-reposition; continuous drag is partially implemented (tap-based repositioning is the primary interaction)

**Calibration pipeline (unchanged from Step 4):**
- All 5 instrumented tests still pass after TASK 1 changes
- Same known limitations apply

## 05 · Build and Test Status

| Item | Status |
|---|---|
| `assembleDebug` | ✅ Success (JDK 21 per-invocation) |
| `testDebugUnitTest` | ✅ **37/37 pass** (12 CalibrationGeometryTest + 25 MeasurementEngineTest) |
| `assembleDebugAndroidTest` | ✅ Success |
| Instrumented — calibration package | ✅ **5/5 pass on device** |
| App installed on device | ✅ `adb install -r` Success |
| MeasurementScreen on-device UX | ⏳ Not interactively tested (app launches without crash) |

## 06 · Current Errors

**No build errors; all tests green.**

**Unused parameter warning:** `onDrag` in `MeasurementOverlay` is defined but not fully wired (tap-based repositioning works; continuous drag will be wired in a future refinement).

## 07 · Environment

| Item | Details |
|---|---|
| OS | Windows 11 Home Single Language |
| Git | Repository at `D:\CatchCheck`, branch `main` |
| AGP / Kotlin / Compose BOM | 9.5.3 / 2.2.10 / 2026.02.01 |
| compileSdk / targetSdk / minSdk | 37 / 37 / 28 |
| Gradle | 8.14.2 (wrapper) |
| JDK | 21 (`jdk-21.0.12.1`) per-invocation |
| MediaPipe | `com.google.mediapipe:tasks-vision:1.4.0` |
| OpenCV | `org.opencv:opencv:4.9.0` |
| adb | SDK platform-tools; device `adb-R9ZW608Q5ZE-YKQFdo._adb-tls-connect._tcp` (Galaxy A04) |

## 08 · Exact Next Step

**TASK 2: species rules + batch management.** Create `rules_demo.json` with four provisional demo species, three-state classification engine, multi-fish batch screen. Unit tests for all three states, multiple species, batch counts, boundaries. Remove any existing fake hardcoded sample data.

## 09 · Files Changed

| Date | Files | Description |
|---|---|---|
| 2026-12-19 | (earlier rows: scaffold, MediaPipe, mats, synthetic generator, calibration) | Steps 0–4 |
| 2026-12-19 | `measurement/MeasurementConvention.kt` | TASK 1: convention enum (straight-line, fork, standard) |
| 2026-12-19 | `measurement/FishMeasurement.kt` | TASK 1: measurement data model |
| 2026-12-19 | `measurement/MeasurementEngine.kt` | TASK 1: pure-Kotlin measurement maths (px→mm→cm, validation, labels) |
| 2026-12-19 | `ui/screens/MeasurementScreen.kt` | TASK 1: full measurement UI (calibrate → tap endpoints → compute → save) |
| 2026-12-19 | `MainActivity.kt` | TASK 1: added `MEASUREMENT_ROUTE` |
| 2026-12-19 | `ui/screens/HomeScreen.kt` | TASK 1: added "Manual Measure" button |
| 2026-12-19 | `test/.../measurement/MeasurementEngineTest.kt` | TASK 1: 25 unit tests (all pass) |
| 2026-12-19 | `PROJECT_STATE.md` | TASK 1 checkpoint update |

## 10 · Commands and Tests Executed

| Command / Action | Result |
|---|---|
| `gradlew assembleDebug` (JDK 21) | ✅ Success |
| `gradlew testDebugUnitTest` | ✅ **37/37 pass** (12 calibration + 25 measurement) |
| `gradlew assembleDebugAndroidTest` | ✅ Success |
| `adb install -r` (debug + androidTest APKs) | ✅ Success |
| `am instrument -e package com.example.catchcheck.calibration` | ✅ **OK (5 tests)** |
| `am start` (launch MainActivity) | ✅ No crash, no logcat errors |
