# Architecture Decisions

This file records current design choices for the CatchCheck proposal. Decisions may change after prototyping and validation.

## D-001 — Measurement first, species AI later

**Decision:** The first prototype uses manual species selection. The core pipeline is mat geometry, fish outline, length estimate and deterministic rules.

**Reason:** A species classifier requires representative data and can silently select the wrong legal threshold. Geometry and rules can be evaluated independently first.

## D-002 — Printed calibration mat

**Decision:** Use a matte reference mat with known dimensions and detectable markers.

**Reason:** Known geometry reduces dependence on camera distance and helps correct planar perspective.

**Trade-off:** It does not correct specimen curvature, elevation, bending or all forms of occlusion.

## D-003 — Abstain near the threshold

**Decision:** Each observation has three states: below-size screening flag, compliant screening result or borderline / remeasure.

**Reason:** A single length estimate without a quantified error margin can create unsafe false confidence near a legal threshold.

## D-004 — Local rules, versioned separately from the app

**Decision:** Keep MLS rules in a signed, versioned package and store the exact package reference with each record.

**Reason:** Legal thresholds can change independently of application releases, and historical records must remain reproducible.

**Trade-off:** Source, transcription, jurisdiction and update process require careful review.

## D-005 — Sign evidence, but do not overclaim it

**Decision:** Use Android Keystore to sign a canonical record and verify edits offline.

**Reason:** This can make post-signing modification detectable.

**Boundary:** It does not prove source-image authenticity, correct measurement, correct species selection or legal compliance. Offline verification also requires a defined trust root and public-key distribution model.

## D-006 — Offline-first, sync optional

**Decision:** The core workflow uses local storage and does not require cloud access.

**Reason:** Landing-centre connectivity may be unreliable, and users should retain control of evidence sharing.

## D-007 — Advisory screening, not enforcement

**Decision:** Describe the product as screening and review assistance, not as an automatic legal determination.

**Reason:** A phone measurement has uncertainty and depends on user selection, capture conditions and authoritative rule interpretation.
