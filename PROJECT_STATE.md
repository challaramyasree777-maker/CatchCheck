# CatchCheck — Project State

> **Last updated:** 2026-12-19
> **Current phase:** Step 4 (OpenCV mat calibration) — implemented, on-device tested, **all tests green**. Reference mats (Step 0), synthetic test images (Step 0.5), MediaPipe smoke test (Step 1.5) remain. Next: **Step 5 — manual fish length measurement**.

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
            │   ├── MainActivity.kt                # + CALIBRATION_ROUTE
            │   ├── calibration/                   # NEW — Step 4 core
            │   │   ├── MatCalibrationProfile.kt   #   profile + mat geometry + limits
            │   │   ├── CalibrationGeometry.kt     #   pure-Kotlin homography/geometry
            │   │   ├── CalibrationOutput.kt       #   status/result model + diagnostic label
            │   │   └── ArUcoCalibrator.kt         #   OpenCV-backed calibrator
            │   ├── ml/MagicTouchSegmenter.kt
            │   └── ui/screens/
            │       ├── CalibrationScreen.kt       # NEW — calibration UI
            │       ├── HomeScreen.kt              # + "Mat Calibration" button
            │       └── ... (other screens unchanged)
            ├── test/java/com/example/catchcheck/calibration/
            │   └── CalibrationGeometryTest.kt     # NEW — 12 pure-JVM tests
            └── androidTest/java/com/example/catchcheck/calibration/
                ├── ArUcoCalibratorInstrumentedTest.kt  # NEW — 4 on-device OpenCV tests
                └── PythonSyntheticImageTest.kt         # NEW — generator cross-check
```

## 02 · Features Already Implemented

**Step 4 — OpenCV mat calibration (2026-12-19, on-device tested):**

| # | Requirement | Status | Notes |
|---|---|---|---|
| 1 | Detect ArUco DICT_4X4_50 markers 0-3 | ✅ Done, device-verified | OpenCV 4.9.0; classes live in **`org.opencv.objdetect`** (no `org.opencv.aruco` package); init via `OpenCVLoader.initLocal()` |
| 2 | Extract all 16 corner correspondences | ✅ Done, device-verified | Corner `Mat`s come back as **1×4 CV_32FC2** (not 4×1) — handled |
| 3 | Map to known physical mm coordinates | ✅ Done | From `MatSize` geometry matching `tools/make_mat.py` |
| 4 | Editable calibration profile | ✅ Done | `MatCalibrationProfile`: mat size, marker mm, H/V spacing, profile ID `CAL-XXXXXXXX` |
| 5 | Actual print-scale correction, separate H/V | ✅ Done | scaleX/scaleY from actual vs designed H/V spacings; anisotropy limit |
| 6 | Homography + rectification | ✅ Done | `Calib3d.findHomography` (RANSAC, design-mm→image-px) + inverse + `warpPerspective` at 3 px/mm |
| 7 | Reprojection residual in mm | ✅ Done | Labeled exactly `"Calibration-fit diagnostic, not measurement accuracy."` |
| 8 | Configurable quality limits | ✅ Done | max residual mm, max anisotropy, max marker-scale disagreement |
| 9 | Reject missing markers / invalid geometry | ✅ Done, device-verified | MISSING_MARKERS with the missing-ID set; INVALID_GEOMETRY; asks for retake |
| 10 | Save profile ID with imagery/results | ✅ Done | ID on every `CalibrationOutput`; UI shows it; pairing survives for Step 5 |
| 11 | Reuse gallery picker | ✅ Done | `rememberGalleryImagePicker()` as in the smoke-test screen |
| 12 | Show status, rectified preview, residual | ✅ Done | `CalibrationScreen.kt` — status chip, preview, residual card, parallax note |

**Step 0 / 0.5 / 1.5 remain as before:** reference mat PDFs (4 variants, 10 mm quiet zones, `tools/mats/`), synthetic test-image generator with truth sidecars, MediaPipe MagicTouch smoke test (temporary screen).

## 03 · Features Not Implemented

| # | Feature | Status |
|---|---|---|
| 1 | ArUco detection + homography (mat calibration) | **Done (Step 4, this checkpoint)** |
| 2 | Perspective correction (homography) | **Done for calibration; fish-measurement reuse = Step 5** |
| 3 | Manual fish endpoint measurement | **Not started — exact next step** (use rectified image + saved profile's img2mat homography) |
| 4 | MediaPipe MagicTouch in production flow | Smoke-test screen only |
| 5 | Real species selection with persistence | Not started |
| 6 | Local demo MLS rules engine | Not started |
| 7 | Uncertainty-aware three-state screening | Not started |
| 8 | Multi-fish batch management | Not started |
| 9 | Room database persistence | Not started |
| 10 | Android Keystore evidence signing | Not started |
| 11 | QR-based offline verification | Not started |
| 12 | CameraX capture with alignment guide | Not started |
| 13 | Capture quality gate | Not started |
| 14 | Gallery image import in production flow | Picker exists (reused by calibration) |
| 15 | Ruleset update distribution | Not started |
| 16 | Optional cloud sync | Not started |
| 17 | Voice guidance (Malayalam/Hindi/English) | Not started |
| 18 | Automated species classification | Deferred |

## 04 · What Works and What Does Not Work

**Mat calibration pipeline — verified ON DEVICE (Galaxy A04, arm64), 2026-12-19:**

- OpenCV native lib loads on the phone (`libopencv_java4.so` from the `org.opencv:opencv:4.9.0` Maven Central AAR)
- All 4 markers detected under synthetic perspective warp (~30% corner offset); homography corner error < 5 px; **residual < 1 mm**
- Missing-marker rejection verified (missing set reported correctly)
- Anisotropic print scale rejected as SCALE_INCONSISTENT
- **Python generator cross-check (real generator feed-through on device):**
  - `detect_005` (the only image with all 4 markers fully in-frame): **status OK, residual 0.176 mm**
  - `detect_000` (marker 1 clipped): detected `[0,2,3]` = exactly the 3 fully-visible markers → correct MISSING_MARKERS rejection
  - `test_000` (blur + noise, markers 1/3 clipped): detected `[0,2]` = exactly the 2 fully-visible markers → correct rejection
- Rectification produces a top-down mat bitmap at 3 px/mm (A4: 891×630 px; A3: 1260×891 px)

**Known limitations (must be stated to users):**
- **Parallax:** a fish with a raised body (measuring the 3-D surface, not the flat mat) adds a systematic length bias; calibration quality is not measurement accuracy. Shown in-app.
- Synthetic results are software-test results, **never real accuracy claims**.
- The physical print of the mats has not been verified with a ruler yet (printer scale check pending).
- The generator's `visible` flag only means ≥ 1 marker corner in frame ("loose visibility"); **`detect_005` is the only fully-in-frame image** in the current set. The on-device test derives its assertion from full-frame visibility rather than that flag.
- A clipped marker that ArUco still detects will pass — detection of all 4 is the gate, which is the correct contract.

**Earlier steps (unchanged):** mat PDFs generated + validated; synthetic generator + truth sidecars; MagicTouch smoke test verified on device (mask produced, ~4383 ms CPU inference).

## 05 · Build and Test Status

| Item | Status |
|---|---|
| `assembleDebug` | ✅ Success (JDK 21 per-invocation) |
| `testDebugUnitTest` | ✅ **12/12 CalibrationGeometryTest pass** (pure geometry: corners, homography solve/invert/round-trip, residual scaling, anisotropy, mm length, profile ID stability) |
| `assembleDebugAndroidTest` | ✅ Success |
| Instrumented — calibration package | ✅ **5/5 pass on device**: native load, 4-marker warp detect, missing-marker rejection, anisotropic rejection, Python-image cross-check |
| Python cross-check residual (detect_005) | ✅ 0.176 mm (fit diagnostic) |
| App installed on device | ✅ `adb install -r` Success (wireless adb) |
| CalibrationScreen on-device visual check | ⏳ Pending user verification (see checklist) |
| Physical print + ruler verification of mat | ⏳ Not done (needs printer) |

## 06 · Current Errors

**No build errors; all tests green.**

**Fixed this session:**
- `readDetectedMarkers` checked `rows() != 4` but `ArucoDetector.detectMarkers` returns corners as **1×4** `Mat`s → all markers were silently skipped (MISSING_MARKERS everywhere). Fixed to read `rows()*cols()` and iterate both dimensions; also releases `idsMat`/corner `Mat`s.
- `CalibrationGeometry.solveHomographyDlt` indexing bug (`s[i][0]` → `s.pts[i][0]`).
- `MatCalibrationProfile` calibrationId truncated the `"CAL-"` prefix; now unique.
- A masked Gradle failure (piping through `tail` swallows the exit code) — now always `set -o pipefail`.

**Environment notes (not code errors):**
- Machine `JAVA_HOME` points at a JRE 1.8 — always build with `JAVA_HOME=C:\Program Files\Java\jdk-21.0.12.1`.
- Wireless adb: use `adb -s adb-R9ZW608Q5ZE-YKQFdo._adb-tls-connect._tcp`; set `MSYS_NO_PATHCONV=1` before `adb shell`/`adb push` with Unix-style paths, and give `adb install` a relative path (from the APK directory) or a Windows path.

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
| **OpenCV** | **`org.opencv:opencv:4.9.0` (Maven Central AAR; verified ArUco API in `org.opencv.objdetect`)** |
| adb | SDK platform-tools at `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`; device `adb-R9ZW608Q5ZE-YKQFdo._adb-tls-connect._tcp` (Galaxy A04) |

## 08 · Exact Next Step

**Step 5: manual fish length measurement.** With a calibrated profile in hand (img2mat homography + rectified preview), set two endpoints on the fish in the rectified (or raw) view and compute mm length via `physicalLengthMm(...)` on the homography-mapped points, then apply the MLS rule engine lookup. Keep the calibration profile ID attached to the measurement.

Pre-requisite for real-world use: physically print an A3/A4 mat at 100% and verify the 100 mm calibration bar with a ruler; feed any print-scale error into the profile's actual mm fields. If the phone is unreachable for interactive checks, stop and report rather than looping.

Also: remove the temporary AI smoke-test screen/button once the production flow lands.

## 09 · Files Changed

| Date | Files | Description |
|---|---|---|
| 2026-12-19 | (earlier rows: scaffold, MediaPipe, mats, synthetic generator) | Steps 0–1.5 |
| 2026-12-19 | `android/gradle/libs.versions.toml`, `android/app/build.gradle.kts` | Step 4: OpenCV 4.9.0 dependency |
| 2026-12-19 | `android/app/src/main/java/com/example/catchcheck/calibration/MatCalibrationProfile.kt` | Step 4: profile + A3/A4 designed-mat geometry (matches make_mat.py) + limits |
| 2026-12-19 | `android/app/src/main/java/com/example/catchcheck/calibration/CalibrationGeometry.kt` | Step 4: pure-JVM DLT homography, residual, anisotropic scale, mm length |
| 2026-12-19 | `android/app/src/main/java/com/example/catchcheck/calibration/CalibrationOutput.kt` | Step 4: status enum, output model, `"Calibration-fit diagnostic, not measurement accuracy."` label |
| 2026-12-19 | `android/app/src/main/java/com/example/catchcheck/calibration/ArUcoCalibrator.kt` | Step 4: OpenCV detect→correspondences→homography→rectify→quality gates |
| 2026-12-19 | `android/app/src/main/java/com/example/catchcheck/ui/screens/CalibrationScreen.kt` | Step 4: calibration UI (chips, editable fields, picker, preview, residual card, parallax note) |
| 2026-12-19 | `android/app/src/main/java/com/example/catchcheck/MainActivity.kt`, `ui/screens/HomeScreen.kt` | Step 4: `calibration` route + Home entry button |
| 2026-12-19 | `android/app/src/test/java/com/example/catchcheck/calibration/CalibrationGeometryTest.kt` | 12 pure unit tests (all pass) |
| 2026-12-19 | `android/app/src/androidTest/java/com/example/catchcheck/calibration/ArUcoCalibratorInstrumentedTest.kt` | 4 on-device tests: native load, warp detect, rejections |
| 2026-12-19 | `android/app/src/androidTest/java/com/example/catchcheck/calibration/PythonSyntheticImageTest.kt` | On-device cross-check against real generator images + truth sidecars |
| 2026-12-19 | `PROJECT_STATE.md` | This update |

## 10 · Commands and Tests Executed

| Command / Action | Result |
|---|---|
| Verified OpenCV AAR API (curl + unzip Maven artifact) | ArUco confirmed in `org.opencv.objdetect` (ArucoDetector, Dictionary, Objdetect); no `org.opencv.aruco` |
| `gradlew assembleDebug` (JDK 21) | ✅ Success |
| `gradlew testDebugUnitTest` | ✅ 12/12 calibration tests pass |
| `gradlew assembleDebugAndroidTest` | ✅ Success |
| `adb install -r` (debug + androidTest APKs) | ✅ Success |
| `am instrument … ArUcoCalibratorInstrumentedTest` | ✅ 4/4 pass (warp detect residual < 1 mm; rejections correct) |
| `adb push` synthetic images + truth JSONs → `filesDir/synthetic/` (run-as) | ✅ 8 files |
| `am instrument … PythonSyntheticImageTest` | ✅ 1/1: detect_005 OK @ 0.176 mm; detect_000 [0,2,3]; test_000 [0,2] — fully-visible-markers contract holds |
| `am instrument -e package com.example.catchcheck.calibration` | ✅ **OK (5 tests)** |

**On-device UX check checklist for the user (no screenshots — verify by eye):**
1. Home screen now shows a **"Mat Calibration"** button → opens the calibration screen.
2. Tap **A4/A3** chip, pick a photo of the printed mat from the gallery via the picker.
3. Tap **Calibrate** against a photo of a real printed mat → expect "4/4 markers detected", green status, a rectified top-down mat preview, profile ID, scale X/Y ~1.0, and a residual line exactly worded "Calibration-fit diagnostic, not measurement accuracy."
4. Feed a photo of a hand/scissors/tilted mat → expect red "Missing marker(s)" with the missing IDs.
5. Adjust the *actual* printed mm values if your printout differs from designed.

**Commit pending:** working checkpoint commit once the user confirms the on-device screen, or immediately as the build/tests are green.
