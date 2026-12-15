# CatchCheck Documentation

CatchCheck is a proposed offline-first Android application for fish size-compliance screening. The Android app is not implemented yet; these documents describe the planned design and how it will be validated.

| Document | Contents |
|---|---|
| [Architecture](ARCHITECTURE.md) | Capture, geometry, segmentation, measurement, rules, storage and security |
| [MLS rules workflow](MLS_RULES.md) | Source verification, transcription process, uncertainty logic and rule versioning |
| [Validation plan](VALIDATION_PLAN.md) | Physical measurement study, metrics, test gates and benchmark template |
| [Evidence model](EVIDENCE_MODEL.md) | Signed record, key trust, offline verification and privacy |
| [Demo script](DEMO_SCRIPT.md) | Three-minute demo flow and claims checklist |
| [Architecture decisions](DECISIONS.md) | Key design choices and trade-offs |

## Documentation principles

- Proposed features are not described as implemented.
- Legal rule values remain disabled until their source and current validity are verified.
- Measurement accuracy is not claimed until benchmarked against a physical reference.
- Cryptographic integrity is not presented as proof of physical accuracy or legal compliance.
