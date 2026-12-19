# CatchCheck — Project Specification

> **Status:** Specification and design phase. No Android application code has been implemented yet.

## 01 · Project Identity

**CatchCheck** is an offline-first Android application for screening landed fish against Kerala's species-specific Minimum Legal Size (MLS) rules. It is designed for fishers, auction staff, fisheries cooperatives and officers who need a quick, repeatable way to review a batch and preserve a verifiable record.

The iQOO Builders Cup entry targets a repeatable ~3-minute demonstration.

## 02 · Platform & Technology

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI framework | Jetpack Compose |
| Camera | CameraX |
| Computer vision | OpenCV (ArUco marker detection, perspective correction) |
| Interactive segmentation | MediaPipe MagicTouch (on-device interactive segmentation) |
| ML runtime | LiteRT (formerly TensorFlow Lite) — optional lightweight models |
| Local database | Room (SQLite) |
| Evidence signing | Android Keystore (ECDSA P-256 / SHA-256) |
| QR generation | ZXing or CameraX ML Kit Barcode Scanning |
| Build system | Gradle with Kotlin DSL |
| Min SDK | TBD (targeting Android 8.0 / API 26 as floor; verify against dependencies) |
| Target SDK | Latest stable at implementation time |

## 03 · Core Features (v1 prototype)

### 3.1 — Reference Mat Calibration
- Printed mat with ArUco fiducial markers at known physical spacing.
- Each marker surrounded by a 10 mm printed white quiet zone (border) for reliable ArUco detection.
- CameraX capture with orientation sensor alignment guidance.
- OpenCV marker detection → homography → perspective rectification.
- Pixel-to-centimetre scale conversion from known marker geometry.
- Capture quality gate: reject missing markers, excessive tilt, motion blur, clipped fish, poor exposure, obvious overlap.
- Print-size verification: a mis-scaled print must not silently distort measurements.

### 3.2 — Manual Fish Endpoint Measurement
- User taps or drags two endpoints per fish on the rectified image.
- App computes Euclidean distance in physical units (cm) from calibrated scale.
- Measurement stored with the species-specific measurement convention (total length, fork length, etc.).

### 3.3 — MediaPipe MagicTouch Interactive Segmentation
- On-device interactive segmentation using MediaPipe MagicTouch.
- User provides a click/region hint; model produces a refined mask for the target fish.
- Classical colour/contrast fallback when the model is unavailable or inappropriate.
- Morphological cleanup and contour checks post-segmentation.
- If multiple fish cannot be reliably separated, prompt the user to reposition.

### 3.4 — Manual Species Selection
- User selects from a short list of species supported by the current prototype.
- Each species entry references its verified measurement convention.
- Automatic species classification is deferred to a later, separately validated version.

### 3.5 — Local Demo MLS Rules
- Versioned, signed rules package stored locally.
- Each rule: species ID, common name, scientific name, MLS value (cm), measurement convention, source notification reference, effective period, review status.
- **All rules marked `TEST_ONLY`** until the official Kerala Gazette notification is transcribed, verified and independently reviewed.
- Screening logic: three-state output (below-size flag / compliant / borderline-remeasure) using uncertainty intervals.

### 3.6 — Multi-Fish Batch Management
- Batch groups observations from one capture session.
- Per-fish overlays with measurement, species, and screening state.
- Batch summary: count of below-size, compliant, borderline, and unmeasured fish.
- Local Room database persistence.

### 3.7 — Android Keystore Evidence Signing
- Canonical JSON payload: record ID, timestamp, batch ID, observations, ruleset reference, image hash, key ID, signature algorithm.
- Sign with Android Keystore ECDSA P-256 / SHA-256.
- Export public key or certificate reference with the record.
- Signature proves post-signing integrity — not measurement accuracy or legal compliance.

### 3.8 — QR-Based Offline Verification
- Generate QR code carrying compact signed payload or evidence ID + digest.
- Offline verifier checks: payload integrity, cryptographic signature, trusted signer status, schema completeness, version/ruleset references, image hash match (when image available).
- Verification does not require network access, subject to pre-distributed trusted public keys.

## 04 · Architecture Principles

1. **Offline-first:** capture, measurement, rules comparison, evidence signing, and verification must work without internet access.
2. **Measurement first, species AI later:** geometry and deterministic rules are the baseline; ML is added only where it improves a measured failure mode.
3. **Uncertainty-aware:** preserve uncertainty; abstain near thresholds rather than forcing pass/fail.
4. **Versioned rules:** MLS rules are a signed package independent of the app; every evidence record stores the exact ruleset version used.
5. **Advisory screening, not enforcement:** the product is screening and review assistance, not an automatic legal determination.
6. **User-controlled sharing:** evidence remains local by default; export and sync require explicit user action.
7. **Privacy by default:** no personal names, phone numbers, or location data in demo or default payloads.

## 05 · Component Architecture

```
┌─────────────────────────────────────────────────┐
│                 Android Device (offline-first)    │
│                                                   │
│  Jetpack Compose UI                               │
│       │                                           │
│  CameraX + orientation sensors                    │
│       │                                           │
│  Capture quality gate                             │
│       │                                           │
│  OpenCV ArUco → mat detection → homography        │
│       │                                           │
│  MediaPipe MagicTouch / classical segmentation    │
│       │                                           │
│  Manual endpoint measurement → length + uncert.   │
│       │                                           │
│  Manual species selection → versioned MLS rules   │
│       │                                           │
│  Three-state screening verdict                    │
│       │                                           │
│  Room local database                              │
│       │                                           │
│  Android Keystore signing → QR export             │
│       │                                           │
│  Offline verifier                                 │
│                                                   │
│  ┌─ Optional ─────────────────────────────────┐  │
│  │  User-approved sync → Supabase / backend    │  │
│  │  Signed ruleset distribution                 │  │
│  └─────────────────────────────────────────────┘  │
└───────────────────────────────────────────────────┘
```

## 06 · Data Model (proposed)

| Object | Key Fields |
|---|---|
| Batch | batchId, createdAt, captureId, rulesetId, status |
| FishObservation | observationId, speciesId, lengthEstimateCm, uncertaintyLowCm, uncertaintyHighCm, screeningState, reviewReason, endpointPoints |
| SpeciesProfile | speciesId, commonName, scientificName, measurementConvention |
| MlsRule | speciesId, minimumLegalSizeCm, unit, sourceNotificationRef, effectiveFrom, effectiveTo, reviewStatus, rulesetVersion |
| EvidenceRecord | recordId, payloadHash, imageHash, rulesetHash, appVersion, keyId, signatureAlgorithm, signatureBytes |
| MatCalibration | calibrationId, markerPositions, scaleFactorPxPerCm, homographyMatrix |

## 07 · Build Sequence

1. Reference mat detection, perspective correction, and calibration.
2. Manual endpoint measurement on a single fish.
3. MediaPipe MagicTouch interactive segmentation integration.
4. Multi-fish batch management with overlap/poor-quality refusal.
5. Uncertainty bands and three-state screening logic.
6. Versioned MLS rules engine (demo/test rules only until verified).
7. Batch overlays, local result history (Room).
8. Signed evidence card and QR offline verifier.
9. Optional: voice guidance, species classifier, cloud sync.

## 08 · Validation Gates

| Gate | Scope |
|---|---|
| A — Calibration | Mat marker detection and scale conversion on known printed reference objects |
| B — Single specimen | Isolated, straight specimens against reference board |
| C — Multi-specimen | Touching/overlapping fish separation and abstention triggering |
| D — Threshold screening | Specimens near MLS with uncertainty/abstention behaviour |
| E — Device | Repeatable suite on the actual iQOO finalist handset |

A gate is not passed because a demo looks plausible. Store raw measurements, test conditions, and version identifiers.

## 09 · Reporting Rules

- Never fabricate accuracy results.
- All unverified legal thresholds must be `DEMO ONLY` / `TEST_ONLY`.
- Never commit API keys, passwords, tokens, or private credentials.
- Do not add personal data or location to demo records.
- Core functionality must not depend on cloud services.
- Do not claim any feature works until it has been tested.
- Report results by species and capture condition; do not hide difficult cases inside an overall average.

## 10 · References

- [Architecture decisions](docs/DECISIONS.md)
- [Technical architecture](docs/ARCHITECTURE.md)
- [MLS rules workflow](docs/MLS_RULES.md)
- [Validation plan](docs/VALIDATION_PLAN.md)
- [Evidence model](docs/EVIDENCE_MODEL.md)
- [Demo script](docs/DEMO_SCRIPT.md)
