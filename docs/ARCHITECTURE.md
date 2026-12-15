# CatchCheck — Technical Architecture

> **Status:** Proposed architecture. The Android app and components described here have not yet been implemented or benchmarked.

## Design goals

1. Complete the primary capture, measurement and review flow offline.
2. Make image geometry and deterministic rules the baseline; use ML only where it improves a tested failure mode.
3. Preserve uncertainty and abstain when a measurement cannot support a reliable screening state.
4. Record app, model and rule versions so each result is reproducible.
5. Keep users in control of sharing. A signature protects record integrity; it does not certify physical truth.

## Component architecture

~~~mermaid
flowchart TD
  subgraph DEVICE["Android device · offline-first"]
    UI["Jetpack Compose UI"]
    CAM["CameraX + orientation sensors"]
    QUALITY["Capture quality gate"]
    MAT["Mat marker detection"]
    RECTIFY["Perspective transform"]
    SEG["Fish segmentation"]
    MEASURE["Length + uncertainty"]
    PICK["Manual species selection"]
    RULES["Versioned MLS rules"]
    VERDICT["Three-state screening"]
    STORE["Room local database"]
    SIGN["Android Keystore signing"]
    VERIFY["Offline verifier"]
    UI --> CAM --> QUALITY --> MAT --> RECTIFY --> SEG --> MEASURE
    MEASURE --> PICK --> RULES --> VERDICT --> STORE
    STORE --> SIGN --> STORE
    STORE --> VERIFY
  end
  subgraph OPTIONAL["Optional connectivity"]
    SYNC["User-approved sync"]
    SERVER["Rules distribution / optional backend"]
    SYNC <--> SERVER
  end
  STORE <--> SYNC
~~~

## Capture and calibration

The printed mat is a calibration object, not a decorative background. It should use a matte, low-glare surface, fiducial markers with known spacing, a high-contrast background and a documented print-size check. A mis-scaled print must not silently distort measurements.

The app should reject images with missing markers, excessive tilt, motion blur, clipped fish, poor exposure or obvious overlap. The first release should use a fixed, documented capture setup.

A homography can rectify the mat plane. It does **not** recover 3D curvature or guarantee that a curved fish's body axis is represented by a straight 2D segment. Curved, elevated, bent, damaged or partly hidden fish may need manual measurement or a borderline state.

## Segmentation strategy

**Stage 1 — classical vision:** use colour/contrast separation in a controlled mat environment, morphological cleanup and contour checks. This establishes a geometry baseline without requiring a large fish-image dataset.

**Stage 2 — optional lightweight model:** evaluate on-device instance segmentation only if the classical pipeline fails on repeatable cases such as touching fish. Model selection must include licence review, Android conversion support, latency, memory use and measurable improvement over the baseline.

If multiple fish cannot be separated reliably, ask the user to reposition them.

## Measurement and rules pipeline

1. Detect and rectify the mat.
2. Segment each visible fish.
3. Derive the species-appropriate measurement path or axis.
4. Convert rectified pixels to physical units.
5. Propagate uncertainty from calibration, image resolution, segmentation and repeatability.
6. Ask the user to select a species supported by the current build.
7. Load the exact measurement convention and MLS rule version.
8. Compare the uncertainty interval with the threshold.
9. Return below-size screening flag, compliant screening result or borderline / remeasure.

The exact comparison semantics must be locked only after the official notification and legal measurement definition are transcribed and reviewed. See [MLS rules workflow](MLS_RULES.md).

## Proposed domain objects

| Object | Key fields |
|---|---|
| Batch | batchId, createdAt, captureId, rulesetId, status |
| FishObservation | observationId, speciesId, lengthEstimate, uncertainty, screeningState, reviewReason |
| SpeciesProfile | speciesId, commonName, scientificName, measurementConvention |
| MlsRule | speciesId, threshold, unit, sourceId, effectiveFrom, version |
| EvidenceRecord | recordId, payloadHash, imageHash, rulesetHash, modelVersion, keyId, signature |

These are proposed data structures, not populated legal rule data.

## Offline and optional sync

Room stores batches, records and rules on-device. A later sync component may upload user-selected records or retrieve a signed rules package. Capture, measurement, rules comparison and evidence verification must not depend on Supabase or a live API.

A rules update must be signed, versioned, scope-limited and verified before activation. Historical evidence continues to refer to the exact rule package used at the time.

## Performance strategy

- Capture a short burst, then run one bounded processing pass rather than infer continuously on every preview frame.
- Keep live preview guidance lightweight.
- Unload optional models when inactive.
- Provide CPU fallback; do not assume an NPU or vendor delegate.
- Benchmark startup, capture-to-result latency, memory, battery and thermal behaviour on the actual finalist handset.

## Security and privacy

- Request camera access only for capture; location is not required by the core workflow.
- Keep image bytes local by default.
- Sign a canonical evidence payload with a device-held Android Keystore key.
- Store a key identifier and public-key trust reference so a verifier can distinguish cryptographic validity from key trust.
- Do not use personal names, phone numbers or account identifiers in demo data.
- Treat sync as opt-in and document which fields and images leave the device.

## Known technical limits

- A 2D photograph does not reveal every 3D body shape or curvature.
- A reference mat corrects planar perspective, not all specimen geometry.
- Species selection can be wrong; the first prototype uses a manual picker and records that selection.
- A digital signature proves post-signing integrity, not measurement accuracy or legal compliance.
- Model, timing and accuracy claims remain unverified until a repeatable benchmark exists.
