<p align="center">
  <img src="assets/catchcheck-banner.svg" alt="CatchCheck — fish size-compliance screening" width="100%" />
</p>

<p align="center">
  <strong>Offline-first fish size-compliance screening for landing centres</strong><br/>
  Measure · Compare · Review · Preserve evidence
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Track-Open%20Innovation-0F766E" alt="Open Innovation" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Processing-Offline--first-155E75" alt="Offline-first" />
  <img src="https://img.shields.io/badge/Build-Passing-brightgreen" alt="Build passing" />
</p>

---

## Overview

**CatchCheck** is an Android application for screening landed fish against Kerala's species-specific Minimum Legal Size (MLS) rules. It is designed for fishers, auction staff, fisheries cooperatives and officers who need a quick, repeatable way to review a batch and preserve a verifiable record.

A user arranges fish on a printed reference mat, captures an image, and selects each supported species from a short list. The phone rectifies the mat perspective, outlines visible fish, estimates length, and compares the result with a locally stored, versioned MLS ruleset.

The output is a **screening result, not a legal determination**. Every signed evidence record carries a disclaimer stating that the signature proves record integrity, not that the physical measurement is true.

**Current status:** The Android application builds, installs, and passes 149 unit tests and 6 instrumented tests. The core workflow (mat calibration, corrected manual measurement, AI-assisted measurement, species rules engine, batch management, evidence export pack, signed evidence with QR, multi-language UI, species suggestion framework) is implemented and tested. An autonomous engineering audit was completed 2026-12-20: the image-proportions pipeline was verified end-to-end (TASK 0 fix confirmed), duplicated decode logic was consolidated, evidence-exporter logging was hardened, and stale version strings were corrected. Real-fish validation and camera-capture UX verification are pending user testing.

## Architecture

```mermaid
flowchart TB
    subgraph DEVICE["Android device · offline-first"]
      UI["Jetpack Compose UI · Material 3"]
      CAM["CameraX · TakePicture + FileProvider"]
      CAL["OpenCV · ArUco marker detection + homography"]
      SEG["MediaPipe MagicTouch · interactive segmentation"]
      CONTOUR["OpenCV findContours + PCA axis"]
      MEASURE["Manual & AI-assisted measurement"]
      RULES["Local versioned MLS rules engine"]
      BATCH["Batch management · three-state screening"]
      SIGN["Android Keystore · ECDSA P-256 signing"]
      QR["ZXing · QR generation and offline scan"]
      VERIFY["Pure-JVM evidence verifier"]
      EXPORT["Evidence Export · ZIP pack with manifest"]
      LANG["Multi-language · EN/ML/HI"]
      UI --> CAM
      CAM --> CAL
      CAL --> SEG --> CONTOUR --> MEASURE
      CAL --> MEASURE
      MEASURE --> RULES --> BATCH
      BATCH --> SIGN --> QR
      BATCH --> EXPORT
      QR --> VERIFY
      UI --> LANG
    end
```

### Technology stack

| Layer | Technology | Responsibility |
|---|---|---|
| Platform | Kotlin, Jetpack Compose, Material 3 | Screens, workflow and state |
| Camera | CameraX | Capture, focus, exposure and preview |
| Geometry | OpenCV 4.9 + ArUco markers | Mat detection, homography, pixel-to-centimetre calibration |
| Segmentation | MediaPipe MagicTouch (Apache 2.0) | Interactive tap-to-segment on rectified image |
| Contour analysis | OpenCV findContours + PCA | Extract fish outline, longitudinal axis, endpoints |
| Measurement | Calibrated geometry + species convention | Estimate length (manual and AI-assisted paths) |
| Rules | Local, versioned rules package | Apply MLS thresholds to selected species |
| Batch management | In-memory + Room-ready data model | Batch records with three-state classification |
| Evidence signing | Android Keystore ECDSA P-256 | Sign deterministic canonical JSON payloads |
| QR codes | ZXing 3.5.3 (Apache 2.0) | Generate and scan evidence QR codes |
| Verification | Pure-JVM EvidenceVerifier | Offline signature and integrity checks |
| Evidence export | ZIP + SHA-256 manifest + FileProvider | Package a batch for offline review and sharing |
| Localisation | Android resources (values-ml, values-hi) | English/Malayalam/Hindi UI with in-app switch |

### Implemented features

| Feature | Status | Tests |
|---|---|---|
| Reference mat PDF generation (4 variants) | Done | Manual |
| Synthetic test image generator with ground-truth | Done | 5 instrumented (CalibrationGeometryTest) |
| OpenCV mat calibration (ArUco + homography) | Done | 12 unit + 5 instrumented |
| Manual fish length measurement on rectified image | Done | 25 unit (MeasurementEngineTest) |
| Measurement image display + tap mapping (single Canvas) | Done | 14 unit (DisplayImageMappingTest) |
| Species rules engine with MLS thresholds | Done | 15 unit (SpeciesClassifierTest) |
| Batch management with three-state screening | Done | Inline tested |
| Camera capture (TakePicture + FileProvider) | Done | Build + install verified |
| AI-assisted measurement (MagicTouch + contour) | Done | 31 unit (MaskEditor + ContourAnalyzer) |
| Signed evidence with ECDSA P-256 + QR codes | Done | 29 unit (EvidenceVerifierTest) |
| Offline evidence verification | Done | 29 unit (EvidenceVerifierTest) |
| Evidence export pack (ZIP + manifest + README) | Done | 12 unit (EvidenceExporterTest) |
| Multi-language UI (English/Malayalam/Hindi) | Done | Resource-compile verified |
| Species suggestion framework (honest no-op) | Done | 10 unit (SpeciesSuggesterTest) |

## Setup

### Prerequisites

- **JDK 21** — tested with `C:\Program Files\Java\jdk-21.0.12.1`
- **Android SDK** — API 37 (compileSdk), API 28 (minSdk)
- **Android Studio** — optional; project builds from the command line with Gradle

### Clone and open

```bash
git clone https://github.com/challaramyasree777-maker/CatchCheck
cd CatchCheck
```

Open the `android/` directory in Android Studio, or build directly with Gradle (see below).

## Building

### Debug APK

```powershell
cd android
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12.1'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat clean assembleDebug
```

The APK is written to `app\build\outputs\apk\debug\app-debug.apk`.

### Run unit tests

```powershell
.\gradlew.bat testDebugUnitTest
```

### Run instrumented tests (requires a connected device)

```powershell
.\gradlew.bat connectedAndroidTest
```

## Reference mat

Generate reference mat PDFs for printing:

```bash
python tools/make_mat.py
```

This produces four variants (letter, A4, 600×400mm, 900×600mm) with ArUco markers and 10 mm quiet zones. Print at 100% scale on matte paper.

Generate synthetic test images with known ground-truth calibration:

```bash
python tools/make_test_images.py
```

## Ruleset

The ruleset bundled in the app (`rules_demo.json`) contains source-referenced MLS thresholds for four species (Oil sardine, Indian mackerel, Yellow threadfin bream, Red threadfin bream). The threshold values are drawn from Kerala G.O.(P) No.40/15/F&PD dated 24 July 2015 (S.R.O. 477/2015) and CMFRI MLS guidance 2014. **The current legal validity of these thresholds is NOT verified** — the 2015 prohibition ran five years from notification and the currently operative order has not been reviewed. The Red threadfin bream entry is based on the 2014 CMFRI recommendation only; it was not in the 2015 order's schedule, and a later G.O.(P) No.11/2017/F&PD has not been reviewed.

Every source reference is recorded in the species entry's `sourceStatus` field and is displayed on the result screen. The app is a **screening aid, not a legal determination.** Before any production use, each rule must be transcribed from the applicable Kerala Gazette notification, checked against current amendments, and independently reviewed.

The ruleset is versioned (`kerala-mls-2015-cmfri-2014-v1`). Every evidence record stores the exact ruleset ID, version (`rulesetVersion`) and status (`rulesetStatus: \"SOURCE-REFERENCED, CURRENCY NOT VERIFIED\"`) used, so a later rule update does not silently rewrite historical decisions.

## Test results

| Suite | Files | Tests | Status |
|---|---|---|---|
| Unit tests | 10 files | **149/149 passing** | ✅ |
| Instrumented tests | 3 files | **6/6 passing** | ✅ |

### Unit test breakdown

| File | Tests | Area |
|---|---|---|
| `ExampleUnitTest.kt` | 1 | Placeholder |
| `CalibrationGeometryTest.kt` | 12 | Mat calibration geometry |
| `DisplayImageMappingTest.kt` | 14 | Image px ↔ mm coordinate mapping |
| `MeasurementEngineTest.kt` | 25 | Manual length measurement |
| `SpeciesClassifierTest.kt` | 15 | MLS rules engine |
| `SpeciesSuggesterTest.kt` | 10 | Species suggestion framework |
| `MaskEditorTest.kt` | 17 | AI mask editing |
| `ContourAnalyzerTest.kt` | 14 | PCA + contour analysis |
| `EvidenceExporterTest.kt` | 12 | SHA-256, CSV, manifest hashes |
| `EvidenceVerifierTest.kt` | 29 | Signature verification, payload integrity |

### Instrumented test breakdown

| File | Tests | Area |
|---|---|---|
| `ExampleInstrumentedTest.kt` | 1 | Placeholder |
| `ArUcoCalibratorInstrumentedTest.kt` | 4 | ArUco detection on device |
| `PythonSyntheticImageTest.kt` | 1 | Synthetic image round-trip |

## Known limitations

1. **Parallax:** The mat calibrates the table plane. A raised fish body sits above that plane, which can bias the measured length. The screen displays a warning about this.
2. **No real tape-measure validation:** No accuracy claim can be made until measurements are compared against a physical reference (tape measure or measuring board) on real fish.
3. **Source-referenced but currency NOT verified:** The MLS threshold values are drawn from Kerala G.O.(P) No.40/15/F&PD (2015) and CMFRI MLS guidance (2014). The currently operative order has not been reviewed and may have been amended or superseded. Each species entry carries its source reference and the ruleset is marked `SOURCE-REFERENCED, CURRENCY NOT VERIFIED`. The app is a screening aid, not a legal determination.
4. **Offline operation not tested in airplane mode:** The app is designed for offline use, but has not yet been verified with airplane mode enabled end-to-end.
5. **AI model is a general interactive segmentation model** (MediaPipe MagicTouch), not fish-specific. It does not identify species. Species selection is manual.
6. **Synthetic/simulated images are software tests only:** Test images generated by `make_test_images.py` validate the calibration geometry pipeline. They are not substitutes for real-fish measurement validation.
7. **Translations are drafts:** The Malayalam and Hindi translations in `values-ml/` and `values-hi/` have NOT been proofread by a native speaker. They are machine-assisted drafts provided for demonstration only. Species local names (Mathi, Aiyala, Kilimeen, Puthiyappla kora) are sourced from CMFRI publications.
8. **No species classification model:** The SpeciesSuggester interface exists as a framework for future ML-based species suggestions. The current NoOpSpeciesSuggester always returns an empty list — the app never guesses what species a fish belongs to.
9. **Debug APK is ~309 MB:** The debug build packages native libraries for all 5 Android ABIs (arm64-v8a, armeabi-v7a, x86, x86_64). OpenCV contributes ~128 MB and MediaPipe ~104 MB (libraries + model). For release, enabling ABI splitting (`splits.abi.isEnable = true`) or building via Android App Bundle will produce per-ABI APKs under ~170 MB for arm64-v8a alone. Code shrinking (R8) will further reduce dex size.

## Licence and attribution

CatchCheck is an Open Innovation track project. Source code is available under the MIT License.

### Third-party components

| Component | Version | Licence | Usage |
|---|---|---|---|
| [MediaPipe MagicTouch](https://ai.google.dev/edge/mediapipe/solutions/vision/interactive_segmenter) | 1.4.0 | Apache 2.0 | Interactive image segmentation |
| [OpenCV](https://opencv.org/) | 4.9.0 | Apache 2.0 | ArUco marker detection, findContours, PCA, homography |
| [ZXing ("Zebra Crossing")](https://github.com/zxing/zxing) | 3.5.3 | Apache 2.0 | QR code generation and scanning |
| [Jetpack Compose](https://developer.android.com/compose) | BOM 2026.02.01 | Apache 2.0 | UI framework |
| [CameraX](https://developer.android.com/camerax) | (via Compose BOM) | Apache 2.0 | Camera capture |
| [Kotlin](https://kotlinlang.org/) | 2.2.10 | Apache 2.0 | Programming language |

## Current status

| Component | Status |
|---|---|
| Problem statement and concept | Documented |
| Reference mat generation | Implemented (4 variants) |
| Mat calibration (ArUco + homography) | Implemented, 12 unit + 5 instrumented tests |
| Manual length measurement | Implemented, 25 unit tests |
| AI-assisted measurement (MagicTouch) | Implemented, 31 unit tests |
| MLS rules engine | Implemented, 15 unit tests |
| Batch management | Implemented, inline tested |
| Camera capture | Implemented, build + install verified |
| Signed evidence + QR | Implemented, 29 unit tests |
| Offline evidence verification | Implemented, 29 unit tests |
| Evidence export pack (ZIP) | Implemented, 12 unit tests |
| Multi-language UI (EN/ML/HI) | Implemented, resource-compile verified |
| Species suggestion framework | Implemented, 10 unit tests |
| Real-fish validation | Pending |
| Camera capture interactive UX | Pending user verification |
| Airplane-mode end-to-end test | Pending |
| Kerala MLS rules — Gazette-backed | Source-referenced, currency NOT verified |
| Measurement benchmark | Pending |
| Engineering audit (image pipeline) | ✅ Verified — no residual distortion bug |
| Code quality audit (dedup, logging, stale docs) | ✅ Fixed |
| APK size analysis | ✅ 309 MB debug (78% native libs; ABI splitting for release will save ~139 MB) |

## Documentation

| Document | What it covers |
|---|---|
| [Architecture](docs/ARCHITECTURE.md) | Android components, capture geometry, vision, offline data flow and security |
| [MLS rules workflow](docs/MLS_RULES.md) | Gazette verification, species schema, uncertainty logic and ruleset versioning |
| [Validation plan](docs/VALIDATION_PLAN.md) | Physical measurement study, metrics, test gates and device benchmark template |
| [Evidence model](docs/EVIDENCE_MODEL.md) | Signed payload design, offline trust model and privacy boundary |
| [Demo script](docs/DEMO_SCRIPT.md) | Three-minute walkthrough, honest demo claims and fallback |
| [Architecture decisions](docs/DECISIONS.md) | The rationale and trade-offs behind the proposed design |
| [Project state](PROJECT_STATE.md) | Detailed implementation status, build commands, next steps |

---
<p align="center">
  <strong>CatchCheck</strong><br/>
  <em>Measure with context. Screen with confidence. Preserve the evidence.</em>
</p>
