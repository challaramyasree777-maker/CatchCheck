# CatchCheck Evidence Record — Proposed Model

> **Status:** Design proposal. No signing or verification code has been implemented.

## What the evidence is meant to establish

A signed evidence record is intended to make post-capture edits detectable and preserve the context of a screening result. It does **not** prove that a fish was correctly identified, measured, photographed, handled or legally classified.

## Proposed signed payload

| Field | Purpose |
|---|---|
| recordId | Unique evidence record identifier |
| capturedAt | Device timestamp, explicitly labelled as device-reported |
| batchId | Groups observations from one capture session |
| observations | Species selection, length estimate, uncertainty and screening state |
| measurementConvention | Exact configured method |
| rulesetId, rulesetVersion, rulesetHash | Identifies the MLS package used |
| appVersion, modelVersion | Reproduction and audit context |
| imageHash | Binds the record to the retained source image without embedding it in the QR |
| calibrationId | Identifies the mat geometry / calibration profile |
| keyId | Identifies the signing key |
| signatureAlgorithm | Identifies the approved signing algorithm |

Do not put personal names, phone numbers or unnecessary location data in the QR payload.

## Signing flow

1. Build a stable payload with a defined canonical JSON serialization.
2. Hash the canonical bytes.
3. Sign those bytes using a private key generated and held by Android Keystore.
4. Export the public key or a public-key certificate reference with the record.
5. Store the signed record and image hash locally.
6. Generate a QR code containing a compact record ID and/or signed payload reference.

A candidate first implementation is a Keystore-backed ECDSA P-256 / SHA-256 key, subject to Android API and device compatibility testing. StrongBox should be an optional hardware-backed enhancement, not a requirement.

## Offline verification and key trust

Offline verification needs more than a signature blob. The verifier must already trust the public key or carry a verifiable certificate chain rooted in a trusted public key.

A deployment must decide how keys are enrolled, how public keys are distributed to verifier devices, how a lost or revoked device key is handled and how key rotation works. Until that trust model exists, the UI should say **“signature mathematically valid; signer not yet trusted”** rather than imply provenance.

Verification should check:
- canonical payload integrity;
- cryptographic signature validity;
- trusted signer / key status;
- required schema fields;
- version and ruleset references;
- whether the image hash matches the retained image, where that image is available.

## QR payload size

A QR code may not be suitable for a full source image or a large batch. Keep image bytes in local storage and export a compact signed record or a QR containing an opaque evidence ID plus signed digest. A standalone offline verifier must also receive the signed payload and trusted public-key material by a defined transfer path.

## Threats and controls

| Threat | Mitigation / limitation |
|---|---|
| Someone edits a saved measurement | Signature verification detects payload modification |
| Someone replaces the image | Image hash mismatch, if original image is available |
| Someone uses an untrusted signing key | Trust-store / key-enrolment check |
| Device clock is wrong | Timestamp is device-reported, not independently trusted |
| Original capture is misleading | Signature cannot prove capture authenticity |
| Measurement algorithm is wrong | Independent physical validation is required |
| Ruleset was wrong or obsolete | Record source and ruleset hash; legal review remains necessary |
| Device is lost | Define local data protection, export and key revocation procedures |

## Privacy defaults

Evidence remains local by default. Export and cloud sync require explicit user action. If an exported record includes image bytes, show the user what is being shared. Avoid personal identifiers in demo data and define a deletion policy for batches and exports.
