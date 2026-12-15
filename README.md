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
  <img src="https://img.shields.io/badge/Status-Concept%20%26%20Prototype%20Plan-64748B" alt="Concept and prototype plan" />
</p>

---

## 01 · Overview

**CatchCheck** is a proposed Android application for screening landed fish against Kerala's species-specific Minimum Legal Size (MLS) rules. It is designed for fishers, auction staff, fisheries cooperatives and officers who need a quick, repeatable way to review a batch and preserve a verifiable record.

A user arranges fish on a printed reference mat, captures an image, and selects each supported species from a short list. The phone rectifies the mat perspective, outlines visible fish, estimates length with an uncertainty range, and compares the result with a locally stored, versioned MLS ruleset.

The output is a **screening result, not a legal determination**. Borderline measurements, unclear species, overlap or poor image quality are sent for manual review rather than forced into a pass/fail answer.

> **Project status:** This repository currently documents the proposal, intended architecture, validation plan and demo design. It does not yet contain a working Android application, trained fish model, validated measurement results or an authoritative populated MLS database.

## 02 · Why this problem matters

Kerala has notified minimum legal sizes for commercially important marine fish species as a fisheries-management measure intended to reduce juvenile fishing and support sustainable stocks.

A June 2023 report from ICAR-CMFRI reported that **31% of threadfin bream (Kilimeen) caught off the Kerala coast in 2022 were below MLS**. The report associated juvenile fishing of this species with an estimated **₹178 crore loss** to the sector.

This statistic is specific to threadfin bream in the reported period. It is not a claim that 31% of all Kerala landings are undersized.

**Source:** [The New Indian Express — CMFRI findings, 15 June 2023](https://www.newindianexpress.com/states/kerala/2023/jun/15/juvenile-fishing-continues-to-be-major-challenge-in-keralas-marine-fisheries-sector-says-cmfri-2585335.html) · [CMFRI Library record](https://eprints.cmfri.org.in/17089/)

## 03 · The proposed workflow

~~~mermaid
flowchart TD
    A["Arrange fish on reference mat"] --> B["Camera capture + alignment checks"]
    B --> C["Detect mat markers and rectify perspective"]
    C --> D["Segment visible fish"]
    D --> E["Measure using calibrated image geometry"]
    E --> F["User selects supported species"]
    F --> G["Apply versioned Kerala MLS rule"]
    G --> H{"Measurement confidence"}
    H -->|"Clearly below MLS"| I["Below-size screening flag"]
    H -->|"Clearly at/above MLS"| J["Compliant screening result"]
    H -->|"Near threshold / uncertain"| K["Borderline: manual remeasurement"]
    I --> L["Build signed evidence record"]
    J --> L
    K --> L
    L --> M["Offline record + QR verification"]
    M --> N["Optional, user-approved sync"]
~~~

### User journey

1. **Prepare the batch** — place fish on a matte, high-contrast reference mat with known dimensions and fiducial markers.
2. **Capture** — use the live alignment guide; device orientation sensors help detect tilt and prompt a better capture.
3. **Rectify and outline** — detect the mat, correct perspective and segment visible fish. Overlap and poor-quality frames are rejected or sent to review.
4. **Select species** — choose from the small set supported by the prototype. Automatic species identification is not required for the first version.
5. **Measure and compare** — calculate length using the measurement convention configured for that species, then apply the matching MLS rule.
6. **Review the batch** — show per-fish overlays and a batch summary with below-size, compliant and borderline counts.
7. **Preserve evidence** — sign the record locally and create a QR-verifiable evidence card. Sharing remains opt-in.

## 04 · What makes CatchCheck different

Smartphone-based fish measurement already exists. ICAR-CMFRI's **MatsyaMetri** uses camera / augmented-reality measurement for fish length and width. Its published description also covers multiple individuals of the same species in one sampling session, saved measurements and photographs, length-frequency distributions and CSV export. Therefore, image-based fish measurement, a flat-surface AR workflow and session-level collection are **not unique claims** for CatchCheck.

CatchCheck's proposed differentiation is narrower and must be validated against the actual MatsyaMetri app:

- **Kerala MLS-linked screening:** compare a selected species and measurement with a verified, versioned legal ruleset.
- **Uncertainty-aware decisions:** show a borderline / remeasure state rather than imply certainty near a threshold.
- **Tamper-evident screening records:** bind the measurement, image hash, rule version and software version into a signed record.
- **Offline verification and user-controlled evidence sharing:** verify the signed record without network access, subject to a defined trusted-key model.

A batch summary remains useful for the proposed workflow, but it is not presented as unique to CatchCheck. The exact product gap, rule coverage and usability advantage must be established through hands-on comparison before making a novelty claim.

**References:** [ICAR-CMFRI — MatsyaMetri announcement, 16 September 2026](https://icar.gov.in/en/icar-cmfri-kochi-develops-smartphone-app-measure-fish-length-and-width-without-physical-handling) · [ICAR-CMFRI — application details](https://www.cmfri.org.in/news/icar-cmfri-develops-app-to-measure-fish-length-and-width-without-touching-them) · [MatsyaMetri on Google Play](https://play.google.com/store/apps/details?id=com.arrulermeasure)

## 05 · Phone-first design

| Phone capability | Intended role |
|---|---|
| Camera / CameraX | Capture the tray, mat markers and fish |
| Accelerometer + gyroscope | Detect device tilt and guide alignment |
| On-device computer vision | Rectify perspective, segment fish and estimate length |
| LiteRT | Optional lightweight segmentation or classification model |
| Android Keystore | Sign evidence records with a device-held private key |
| Text-to-Speech | Optional Malayalam, Hindi and English voice prompts |
| Room database | Store batches, measurements, ruleset versions and evidence offline |
| QR scanner / generator | Export and verify compact evidence records offline |

The core workflow must not depend on an NPU or continuous internet access. The implementation will use supported GPU/CPU paths and benchmark available accelerators on the finalist device rather than assume a particular NPU integration.

## 06 · Proposed technical architecture

~~~mermaid
flowchart TB
    subgraph DEVICE["Android device · offline-first"]
      UI["Jetpack Compose UI"]
      CAM["CameraX + orientation sensors"]
      CV["OpenCV geometry and image quality"]
      SEG["Classical segmentation / optional LiteRT model"]
      MEASURE["Calibrated length + uncertainty"]
      SPECIES["User species selection"]
      RULES["Local versioned MLS rules engine"]
      RESULT["Batch overlays + review states"]
      SIGN["Android Keystore signing"]
      DB["Room local database"]
      VERIFY["Offline evidence verifier"]
      UI --> CAM
      CAM --> CV --> SEG --> MEASURE
      MEASURE --> SPECIES --> RULES --> RESULT
      RESULT --> SIGN --> DB
      DB --> VERIFY
    end
    subgraph OPTIONAL["Optional connectivity"]
      SYNC["User-approved sync"]
      SERVER["Supabase / PostgreSQL"]
      PACK["Signed ruleset update"]
      SYNC <--> SERVER
      PACK --> SYNC
    end
    DB <--> SYNC
~~~

### Technology choices

| Layer | Proposed technology | Responsibility |
|---|---|---|
| Android app | Kotlin, Jetpack Compose | Screens, workflow and state |
| Camera | CameraX | Capture, focus, exposure and preview |
| Geometry | OpenCV / ArUco markers | Mat detection, homography and pixel-to-centimetre calibration |
| Segmentation | Classical colour/contrast pipeline first; optional LiteRT model | Separate visible fish from the mat |
| Measurement | Calibrated geometry + species measurement convention | Estimate length and uncertainty |
| Rules | Local, versioned rules package | Apply MLS thresholds to selected species |
| Local persistence | Room | Offline batches, measurements and rule versions |
| Evidence signing | Android Keystore | Sign compact evidence payloads |
| Optional backend | Supabase / PostgreSQL | Opt-in synchronisation and ruleset distribution |

### Measurement principle

The reference mat provides known dimensions and fiducial markers. The app detects the marker geometry and computes a perspective transform to rectify the mat plane. Fish length is then estimated in the rectified image using the configured measurement method.

The species' legal measurement convention matters. Total length, fork length and other definitions are not interchangeable. Each supported species must have its measurement convention explicitly represented in the rules package. Curved, damaged, partially hidden or non-coplanar fish may require manual measurement.

## 07 · MLS rules package

No legal threshold should be guessed or copied from an unverified secondary table. Before a rule is enabled, it must be transcribed from the applicable Gazette notification, checked against later amendments or extensions, and independently reviewed.

Each rule entry is expected to contain:

| Field | Purpose |
|---|---|
| Species ID | Stable internal identifier |
| Common + scientific name | Unambiguous species reference |
| MLS value + unit | Published minimum size |
| Measurement convention | Total length, fork length, or the notified definition |
| Geographic scope | Applicable state / area |
| Source notification | Gazette number, date and source URL |
| Effective period | Start and, where applicable, end date |
| Rule version + hash | Reproducible offline decisions |

A signed rules package can be updated independently of an app release. Every evidence record stores the exact ruleset version used, so a later rule update does not silently rewrite historical decisions.

**Starting scope:** 3–5 species selected only after the official notification and measurement conventions have been verified. The first prototype uses a manual species picker; automatic species classification is a later, separately validated feature.

## 08 · Evidence card and trust model

A proposed evidence card contains:

- Batch ID and capture timestamp
- Per-fish measurement and uncertainty range
- User-selected species
- Applied MLS value and measurement convention
- Ruleset version and hash
- App / model version
- Image hash (the image itself remains local unless sharing is enabled)
- Signing key identifier and digital signature

The QR code should carry a compact signed payload or a reference to an exported signed record. An offline verifier checks the signature using a trusted public key and flags modified content.

**Important boundary:** a valid signature proves that the signed record has not changed since signing. It does not prove that the fish was measured accurately, that the image was genuine, or that the underlying legal rule was correctly transcribed.

## 09 · Demo plan

Target a repeatable demonstration of approximately three minutes:

| Step | Demonstration | What it proves |
|---|---|---|
| 1 | Explain the 31% threadfin-bream finding | Why the problem matters |
| 2 | Capture a tray on the reference mat | Camera-first workflow |
| 3 | Show fish outlines, measurements and batch overlay | Geometry and screening output |
| 4 | Introduce glare or overlap | The app abstains instead of guessing |
| 5 | Enable airplane mode and run the workflow | Offline capability |
| 6 | Edit an exported evidence value and verify it | Tamper detection |
| 7 | Switch a test ruleset version | Results are tied to the rule version |

Use real fish for the final measurement validation where possible. Printed fish cut-outs may demonstrate mat calibration and geometric plumbing, but they are not evidence of real-fish segmentation or measurement accuracy. Any simulated rule change must be labelled as a test fixture, not a live legal update.

## 10 · Validation plan

Accuracy claims will be reported only after measurement against a physical reference.

**Initial measurement study**
- Collect 30–50 appropriately sourced fish or representative specimens across the selected size range.
- Record the reference measurement with a calibrated tape or measuring board.
- Repeat phone measurements under controlled and varied lighting.
- Record the species-specific measurement convention used.
- Include difficult cases: curved fish, reflective surfaces, partial overlap, poor alignment and threshold-adjacent lengths.

**Metrics to publish**
- Mean absolute length error (cm)
- 95th-percentile absolute error
- Measurement repeatability
- Below-MLS screening sensitivity and false-negative rate
- Borderline / abstention rate
- Capture-to-result latency
- RAM, battery and thermal behaviour on the target phone

No accuracy percentage or performance figure is claimed until these tests have been run and the test conditions are documented.

## 11 · Build sequence

1. Reference mat detection, perspective correction and calibration.
2. Single-fish outline and length measurement.
3. Multi-fish segmentation with overlap / poor-quality refusal.
4. Uncertainty bands and three-state result logic.
5. Versioned MLS rules engine with a small verified species set.
6. Batch overlays and local result history.
7. Signed evidence card and offline verifier.
8. Optional voice guidance, species classifier and cloud synchronisation.

The first goal is a reliable geometry-and-rules prototype. Optional AI components must improve a measured failure mode; they are not included merely to make the architecture look more complex.

## 12 · Risks and boundaries

| Risk | Design response |
|---|---|
| Wrong or outdated MLS value | Gazette-backed, versioned rules; no unverified thresholds |
| Wrong length definition | Store and display the notified species-specific convention |
| Curved, overlapping or partly hidden fish | Confidence checks and manual remeasurement |
| Glare, wet surfaces or poor lighting | Capture-quality gate and abstention |
| False confidence in a measurement | Show uncertainty; validate against physical references |
| Species misclassification | Manual picker is the first-version default |
| Misuse as an enforcement verdict | Explicit advisory-screening language |
| Evidence misunderstood as proof of truth | Explain that signatures prove integrity, not measurement accuracy |
| Device / accelerator differences | CPU fallback and device benchmarking |

CatchCheck is intended as a **referee, not a policeman**: it supports pre-sale screening and transparent review, while keeping data on the device by default and sharing under the user's control.

## 13 · Project status

| Component | Status |
|---|---|
| Problem statement and concept | Documented |
| Proposed Android architecture | Documented; not implemented |
| Reference mat and geometry pipeline | Planned; not validated |
| Multi-fish segmentation | Planned; dataset and approach to be evaluated |
| Kerala MLS rules package | Pending Gazette transcription and verification |
| Signed evidence card / offline verifier | Planned; not implemented |
| Measurement benchmark | Pending |
| iQOO device benchmark | Pending device availability |
| Demo application | Not yet implemented |

## 14 · Documentation

| Document | What it covers |
|---|---|
| [Architecture](docs/ARCHITECTURE.md) | Android components, capture geometry, vision, offline data flow and security |
| [MLS rules workflow](docs/MLS_RULES.md) | Gazette verification, species schema, uncertainty logic and ruleset versioning |
| [Validation plan](docs/VALIDATION_PLAN.md) | Physical measurement study, metrics, test gates and device benchmark template |
| [Evidence model](docs/EVIDENCE_MODEL.md) | Signed payload design, offline trust model and privacy boundary |
| [Demo script](docs/DEMO_SCRIPT.md) | Three-minute walkthrough, honest demo claims and fallback |
| [Architecture decisions](docs/DECISIONS.md) | The rationale and trade-offs behind the proposed design |

## 15 · Sources

1. **CMFRI finding — juvenile threadfin bream:** [The New Indian Express, 15 June 2023](https://www.newindianexpress.com/states/kerala/2023/jun/15/juvenile-fishing-continues-to-be-major-challenge-in-keralas-marine-fisheries-sector-says-cmfri-2585335.html) · [CMFRI Library record](https://eprints.cmfri.org.in/17089/)
2. **Kerala MLS order references:** [MPEDA state summary](https://mpeda.gov.in/fishers/?page_id=1921) lists G.O. (P) No. 40/2015/F&PD and G.O. (P) No. 11/2017/F&PD as the orders notifying MLS for 58 species. This is a useful index; the underlying official orders and current amendments must be checked before implementation.
3. **2022 Kerala Gazette:** [CMFRI repository — Gazette notification, 17 May 2022](https://eprints.cmfri.org.in/15933/). Important: the text describes a separate prohibition covering 44 species for a stated period ending 31 May 2023. Do not treat this document alone as proof of the currently operative schedule.
4. **Current policy context:** [PIB, 11 February 2026 — Catch limits for fishing](https://www.pib.gov.in/PressReleasePage.aspx?PRID=2226347&lang=1&reg=1) notes that Kerala is among states that have notified MLS for fish, including pomfrets.
5. **Existing smartphone fish measurement:** [ICAR-CMFRI — MatsyaMetri announcement, 16 September 2026](https://icar.gov.in/en/icar-cmfri-kochi-develops-smartphone-app-measure-fish-length-and-width-without-physical-handling)

The exact operative MLS schedule, measurement convention and any subsequent changes must be confirmed from the authoritative Gazette before rules are encoded. The links above are research starting points, not a legal opinion.

---

<p align="center">
  <strong>CatchCheck</strong><br/>
  <em>Measure with context. Screen with confidence. Preserve the evidence.</em>
</p>
