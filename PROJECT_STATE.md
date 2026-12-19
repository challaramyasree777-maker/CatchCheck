# CatchCheck — Project State

> **Last updated:** 2026-12-19
> **Current phase:** TASK 2 (species rules + batch management) — **complete**. 15 new unit tests pass, build green, app installed. Next: **TASK 3 — Camera capture**.

## RESUME HERE

### Tasks fully done and tested
- **Step 0:** Reference mat PDFs (4 variants, 10 mm quiet zones, `tools/mats/`)
- **Step 0.5:** Synthetic test image generator with ground-truth sidecars (`tools/test_images/`)
- **Step 1.5:** MediaPipe MagicTouch smoke test (CPU mask produced, ~4383 ms)
- **Step 4:** OpenCV mat calibration (ArUco detect, homography, rectify) — on-device tested, 5/5 instrumented + 12/12 unit tests
- **TASK 1:** Manual fish length measurement — 25/25 unit tests pass, build green, installed on device
- **TASK 2:** Species rules + batch management — 15/15 unit tests pass, build green, installed on device

### Tasks done but untested on the phone
- TASK 1 measurement screen interactive UX (needs printed mat + phone interaction)
- TASK 2 species selection + classification + batch recording interactive UX

### Tasks skipped or failed
- None so far

### Exact next step
**TASK 3:** Camera capture with `ActivityResultContracts.TakePicture` + app-owned content URI. Full resolution, correct orientation, gallery import retained. Marker detection → perspective correction → measurement. Clear error messages for missing markers, poor lighting, invalid calibration. Show processing duration.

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
│   │   └── (4 PDF variants + README)
│   └── test_images/
│       └── (generated PNGs + JSONs, git-ignored)
├── docs/
│   └── (README, ARCHITECTURE, DECISIONS, DEMO_SCRIPT, EVIDENCE_MODEL, MLS_RULES, VALIDATION_PLAN)
└── android/
    ├── gradle/libs.versions.toml          # mediapipe 1.4.0 + opencv 4.9.0 pinned
    └── app/
        ├── build.gradle.kts
        └── src/
            ├── main/
            │   ├── assets/
            │   │   └── rules_demo.json            # NEW — TASK 2: 4 species demo ruleset
            │   └── java/com/example/catchcheck/
            │       ├── MainActivity.kt
            │       ├── calibration/               # Step 4
            │       │   ├── MatCalibrationProfile.kt
            │       │   ├── CalibrationGeometry.kt
            │       │   ├── CalibrationOutput.kt
            │       │   └── ArUcoCalibrator.kt
            │       ├── measurement/               # TASK 1
            │       │   ├── MeasurementConvention.kt
            │       │   ├── FishMeasurement.kt
            │       │   └── MeasurementEngine.kt
            │       ├── species/                   # NEW — TASK 2
            │       │   ├── SpeciesRule.kt         #   data model + DemoRuleset
            │       │   ├── SpeciesClassifier.kt   #   3-state classifier (Below/Above/Review)
            │       │   └── RulesetLoader.kt       #   JSON asset loader
            │       ├── batch/                     # NEW — TASK 2
            │       │   ├── BatchRecord.kt         #   per-fish batch entry
            │       │   └── BatchManager.kt        #   in-memory batch singleton
            │       ├── ml/MagicTouchSegmenter.kt
            │       └── ui/screens/
            │           ├── HomeScreen.kt              # updated: REAL ruleset ref
            │           ├── CalibrationScreen.kt
            │           ├── MeasurementScreen.kt       # TASK 1 + species dropdown + classify
            │           ├── AISelectionScreen.kt       # TASK 2: loads from rules_demo.json
            │           ├── MeasurementResultsScreen.kt # TASK 2: real data from BatchManager
            │           ├── BatchEvidenceScreen.kt     # TASK 2: real data from BatchManager
            │           └── ... (other screens unchanged)
            └── test/java/com/example/catchcheck/
                ├── calibration/
                │   └── CalibrationGeometryTest.kt    # 12 tests
                ├── measurement/
                │   └── MeasurementEngineTest.kt      # 25 tests
                └── species/
                    └── SpeciesClassifierTest.kt      # NEW — 15 tests
```

## 02 · Features Already Implemented

**TASK 2 — Species rules + batch management (2026-12-19):**

| # | Requirement | Status | Notes |
|---|---|---|---|
| 1 | rules_demo.json with 4 species | ✅ Done | Oil sardine 10cm, Indian mackerel 14cm, Red threadfin bream 10cm, Yellow threadfin bream 12cm |
| 2 | Fields: commonName, scientificName (unverified), demoThresholdCm, measurementConvention, sourceStatus, rulesetVersion, rulesetStatus="DEMO ONLY" | ✅ Done | All 4 species marked "unverified"; sourceStatus = "DEMO ONLY — NOT A GAZETTE NOTIFICATION" |
| 3 | Configurable margin, default 0.5 cm, labelled "PROVISIONAL, NOT VALIDATED" | ✅ Done | `defaultMarginCm` and `marginLabel` in ruleset; adjustable via JSON |
| 4 | Classification on [L-m, L+m]: Below/Above/Review | ✅ Done | `ScreeningVerdict.classify()` — exact bounds tested at all edges |
| 5 | Labels exactly Below, Above, Review with icon + text; Red, Green, Amber | ✅ Done | ⬇/⬆/⚠ icons; StatusBelow (red), StatusCompliant (green), StatusBorderline (amber) |
| 6 | Multi-fish batch per fish: image, species, measurement, convention, result | ✅ Done | `BatchRecord` + `BatchManager`; species dropdown + classify in MeasurementScreen |
| 7 | Batch screen: total, Below, Above, Review counts + per-fish records | ✅ Done | `BatchEvidenceScreen` shows real `BatchManager` data via `collectAsState()` |
| 8 | Remove fake hardcoded sample fish and batch records | ✅ Done | Removed `demoSpecies` (8 fake species), `demoBatch` (6 fake fish), hardcoded names |
| 9 | Retain only 4 explicitly specified species in rules_demo.json | ✅ Done | Only 4 species; no fake extras |
| 10 | Always show "DEMO RULESET, NOT A LEGAL DETERMINATION" | ✅ Done | `DemoRuleset.DEMO_LABEL` constant; shown on Home, Batch, AISelection, Results |
| 11 | Never compute legal enforcement percentage or claim violation | ✅ Done | No violation claims anywhere |
| 12 | Tests: three states, multiple species, batch counts, boundaries | ✅ Done | **15/15 tests pass**: all bounds, all 4 species, batch snapshots, zero margin, negative margin rejection, label exactness |

**TASK 1 — Manual fish length measurement (unchanged, verified still working):**

| # | Requirement | Status | Notes |
|---|---|---|---|
| 1-10 | All measurement features | ✅ Done | 25/25 tests still pass; calibration 5/5 still pass |

**Step 4 — OpenCV mat calibration (unchanged):**

| # | Requirement | Status | Notes |
|---|---|---|---|
| 1-12 | All calibration features | ✅ Done, device-verified | 5/5 instrumented tests still pass |

**Step 0 / 0.5 / 1.5 remain as before.**

## 03 · Features Not Implemented

| # | Feature | Status |
|---|---|---|
| 1 | Manual fish endpoint measurement | **Done (TASK 1)** |
| 2 | Species selection + batch management + MLS rules | **Done (TASK 2)** |
| 3 | CameraX capture with TakePicture | **Not started — TASK 3** |
| 4 | MediaPipe MagicTouch in production flow | Smoke-test screen only — TASK 4 |
| 5 | Android Keystore evidence signing | Not started — TASK 5 |
| 6 | QR-based offline verification | Not started — TASK 5 |
| 7 | Room database persistence | Not started (BatchManager is in-memory) |
| 8 | Voice guidance (Malayalam/Hindi/English) | Not started |
| 9 | Automated species classification | Deferred |

## 04 · What Works and What Does Not Work

**TASK 2 species + batch pipeline (2026-12-19):**

- `rules_demo.json` loads from assets at runtime via `RulesetLoader` (cached singleton)
- `ScreeningVerdict.classify()` computes three-state outcome with configurable margin
- Classification boundaries ([L-m, L+m)) are verified at all edges for all 4 species
- `BatchManager` is an in-memory singleton with `StateFlow<List<BatchRecord>>`
- `BatchRecord` links `FishMeasurement` + `SpeciesRule` + `MeasurementConvention` + `ScreeningVerdict`
- Hardcoded `demoSpecies` (8 fake species) and `demoBatch` (6 fake fish) are removed
- All screens (AISelection, Batch, Results) load real data from ruleset/batch manager
- Demo ruleset label appears on every relevant screen

**Known limitations:**
- `BatchManager` is in-memory — clearing the app or process death loses the batch
- No Room persistence yet (future step)
- Ruleset is baked into the APK assets (no dynamic update yet)

**TASK 1 + calibration pipeline (unchanged):**
- All previously verified features intact

## 05 · Build and Test Status

| Item | Status |
|---|---|
| `assembleDebug` | ✅ Success (JDK 21 per-invocation) |
| `testDebugUnitTest` | ✅ **53/53 pass** (1 Example + 12 CalibrationGeometry + 25 MeasurementEngine + 15 SpeciesClassifier) |
| `assembleDebugAndroidTest` | ✅ Success |
| Instrumented — calibration package | ✅ **5/5 pass on device** |
| App installed on device | ✅ `adb install -r` Success |
| App launches without crash | ✅ `am start` success, no logcat errors |

## 06 · Current Errors

**No build errors; all tests green.**

Deprecation warnings only (ArrowBack icons → AutoMirrored in newer Material Icons; `menuAnchor()` overload). Not blocking.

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

**TASK 3: Camera capture.** Implement `ActivityResultContracts.TakePicture` with an app-owned content URI. Full resolution, correct orientation. Keep gallery import as fallback. After capture: marker detection → perspective correction → measurement. Clear error messages for missing markers, poor lighting, invalid calibration, invalid measurement. Show processing duration. No live-camera AI.

## 09 · Files Changed

| Date | Files | Description |
|---|---|---|
| 2026-12-19 | (Steps 0–4, TASK 1 rows) | Prior work |
| 2026-12-19 | `assets/rules_demo.json` | TASK 2: 4 species demo ruleset with margin config |
| 2026-12-19 | `species/SpeciesRule.kt` | TASK 2: data model + DemoRuleset + DEMO_LABEL |
| 2026-12-19 | `species/SpeciesClassifier.kt` | TASK 2: ScreeningVerdict 3-state classifier + classifyFish |
| 2026-12-19 | `species/RulesetLoader.kt` | TASK 2: JSON asset loader (cached) |
| 2026-12-19 | `batch/BatchRecord.kt` | TASK 2: per-fish batch record |
| 2026-12-19 | `batch/BatchManager.kt` | TASK 2: in-memory batch singleton with StateFlow |
| 2026-12-19 | `ui/screens/AISelectionScreen.kt` | TASK 2: replaced demoSpecies with RulesetLoader |
| 2026-12-19 | `ui/screens/BatchEvidenceScreen.kt` | TASK 2: replaced demoBatch with BatchManager |
| 2026-12-19 | `ui/screens/MeasurementResultsScreen.kt` | TASK 2: real data from BatchManager |
| 2026-12-19 | `ui/screens/MeasurementScreen.kt` | TASK 2: added species dropdown + classify + Add to Batch |
| 2026-12-19 | `ui/screens/HomeScreen.kt` | TASK 2: updated demo card to reference DemoRuleset.DEMO_LABEL |
| 2026-12-19 | `test/.../species/SpeciesClassifierTest.kt` | TASK 2: 15 unit tests (all pass) |
| 2026-12-19 | `PROJECT_STATE.md` | TASK 2 checkpoint update |

## 10 · Commands and Tests Executed

| Command / Action | Result |
|---|---|
| `gradlew assembleDebug` (JDK 21) | ✅ Success |
| `gradlew testDebugUnitTest` | ✅ **53/53 pass** (1+12+25+15) |
| `gradlew assembleDebugAndroidTest` | ✅ Success |
| `adb install -r` (debug APK) | ✅ Success |
| `am instrument -e package com.example.catchcheck.calibration` | ✅ **OK (5 tests)** |
| `am start` (launch MainActivity) | ✅ No crash, no logcat errors |
