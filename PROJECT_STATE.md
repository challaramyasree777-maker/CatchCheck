# CatchCheck — Project State

> **Last updated:** 2026-12-19
> **Current phase:** Specification and design. No Android application code exists yet.

## 01 · Repository Structure

```
CatchCheck/
├── README.md                          # Project overview and concept
├── SPEC.md                            # Complete project specification
├── PROJECT_STATE.md                   # This file
├── .gitignore                         # Git ignore rules
├── assets/
│   └── catchcheck-banner.svg          # Project banner image
└── docs/
    ├── README.md                      # Documentation index
    ├── ARCHITECTURE.md                # Technical architecture (proposed)
    ├── DECISIONS.md                   # Architecture decision records
    ├── DEMO_SCRIPT.md                 # 3-minute demo walkthrough plan
    ├── EVIDENCE_MODEL.md              # Signed evidence payload design
    ├── MLS_RULES.md                   # Kerala MLS rules research workflow
    └── VALIDATION_PLAN.md             # Measurement and device validation plan
```

## 02 · Features Already Implemented

**None.** No Android application code, build scripts, or test suites exist yet.

The following are **documented and designed**, not implemented:
- Problem statement and project concept (README.md)
- Proposed architecture with component diagrams (docs/ARCHITECTURE.md)
- Architecture decisions and trade-offs (docs/DECISIONS.md)
- MLS rules source research trail (docs/MLS_RULES.md)
- Measurement validation protocol (docs/VALIDATION_PLAN.md)
- Evidence signing and trust model design (docs/EVIDENCE_MODEL.md)
- Demo script plan (docs/DEMO_SCRIPT.md)

## 03 · Features Not Implemented

**All features are not yet implemented:**

| # | Feature | Status |
|---|---|---|
| 1 | Reference mat detection and ArUco calibration | Not started |
| 2 | Perspective correction (homography) | Not started |
| 3 | Manual fish endpoint measurement | Not started |
| 4 | MediaPipe MagicTouch interactive segmentation | Not started |
| 5 | Manual species selection UI | Not started |
| 6 | Local demo MLS rules engine | Not started |
| 7 | Uncertainty-aware three-state screening | Not started |
| 8 | Multi-fish batch management | Not started |
| 9 | Room database persistence | Not started |
| 10 | Android Keystore evidence signing | Not started |
| 11 | QR-based offline verification | Not started |
| 12 | CameraX capture with alignment guide | Not started |
| 13 | Capture quality gate | Not started |
| 14 | Kotlin/Compose project scaffolding | Not started |
| 15 | Ruleset update distribution | Not started |
| 16 | Optional cloud sync | Not started |
| 17 | Voice guidance (Malayalam/Hindi/English) | Not started |
| 18 | Automated species classification | Deferred to later version |

## 04 · Build and Test Status

| Item | Status |
|---|---|
| Android project created | No |
| Gradle build | N/A |
| Unit tests | None |
| Integration tests | None |
| UI tests | None |
| APK / AAB built | N/A |
| Device tested | N/A |
| iQOO device benchmarked | N/A |

## 05 · Current Errors

**None.** No buildable code exists yet, so there are no compilation, runtime, or test errors.

## 06 · Environment

| Item | Details |
|---|---|
| Operating system | Windows 11 Home Single Language |
| Git | Installed; repository at `D:\CatchCheck` |
| Branch | `main` |
| Android Studio | Not yet configured in this environment |
| JDK | Not yet verified |
| Android SDK | Not yet installed / configured |
| Python | Not yet verified (may be needed for MediaPipe model conversion) |
| OpenCV | Not yet downloaded / integrated |

## 07 · Exact Next Step

**Set up the Android/Kotlin/Jetpack Compose project scaffold.**

Before any feature work:
1. Verify the development environment: JDK 17+, Android Studio, Android SDK (API 34+).
2. Create a new Android project with Kotlin and Jetpack Compose using Android Studio or the `gradle init` / AGP template.
3. Add required dependencies to `build.gradle.kts`: CameraX, Compose BOM, Room, OpenCV Android SDK, MediaPipe tasks vision.
4. Configure `AndroidManifest.xml` with camera permission.
5. Set up the project directory structure: `app/src/main/java/com/catchcheck/...` with packages for `capture`, `calibration`, `segmentation`, `measurement`, `rules`, `data`, `signing`, `verification`, and `ui`.
6. Verify that `./gradlew assembleDebug` succeeds.
7. Commit the scaffold as the first working checkpoint.

See [SPEC.md](SPEC.md) §07 for the full build sequence.

## 08 · Files Changed

| Date | Files | Description |
|---|---|---|
| 2026-12-19 | SPEC.md, PROJECT_STATE.md, .gitignore | Created project specification, state tracking, and ignore rules |

## 09 · Commands and Tests Executed

| Date | Command | Result |
|---|---|---|
| 2026-12-19 | `git log --oneline -20` | Confirmed 14 documentation-only commits on main |
| 2026-12-19 | Repository inspection | Confirmed no Android code, build scripts, or tests exist |
