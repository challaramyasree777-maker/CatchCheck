# CatchCheck — Project State

> **Last updated:** 2026-12-19
> **Current phase:** TASK 4 (AI-assisted measurement) — **complete**. 84/84 unit tests, 6/6 instrumented, build green. Next: **TASK 5 — Signed evidence + QR**.

## RESUME HERE

### Tasks fully done and tested
- **Step 0:** Reference mat PDFs (4 variants, 10 mm quiet zones)
- **Step 0.5:** Synthetic test image generator with ground-truth sidecars
- **Step 1.5:** MediaPipe MagicTouch smoke test
- **Step 4:** OpenCV mat calibration — 5/5 instrumented + 12/12 unit
- **TASK 1:** Manual fish length measurement — 25/25 unit
- **TASK 2:** Species rules + batch management — 15/15 unit
- **TASK 3:** Camera capture (TakePicture + FileProvider) — build green, installed
- **TASK 4:** AI-assisted measurement (MagicTouch + contour analysis) — 15 MaskEditor + 15 ContourAnalyzer = 30 new unit tests, build green, installed

### Tasks done but untested on the phone
- TASK 3 camera capture interactive UX (needs real photo to test pipeline)
- TASK 4 AI-assisted measurement full interactive flow (needs real photo + segmentation model to test end-to-end)

### Tasks skipped or failed
- None

### Exact next step
**TASK 5:** Signed evidence + QR. Android Keystore ECDSA P-256 (StrongBox if available), SHA-256 of source image, deterministic canonical record, QR with signature + public key, verify screen. Verification must fail for edited measurement, edited species, invalid signature, altered payload. Tests for all four cases.

---

## 02 · Features Already Implemented

**TASK 4 — AI-assisted measurement (2026-12-19):**

| # | Requirement | Status | Notes |
|---|---|---|---|
| 1 | MagicTouch on rectified image (CPU) | ✅ Done | Tap-to-segment, model loaded on demand |
| 2 | Mask overlay display | ✅ Done | Overlay shown on rectified image |
| 3 | Brush corrections (positive/negative) | ✅ Done | `MaskEditor` with brush radius slider, add/erase toggle |
| 4 | Mask accept/reject | ✅ Done | Accept → contour analysis; Reject → clear and re-segment |
| 5 | Contour extraction (OpenCV) | ✅ Done | `ContourAnalyzer.extractLargestContour` via findContours |
| 6 | Longitudinal axis (PCA) | ✅ Done | Closed-form eigen decomposition on 2D covariance matrix |
| 7 | Propose nose/tail endpoints | ✅ Done | Project contour onto principal axis, find extremes |
| 8 | Drag endpoint adjustment | ✅ Done | Tap/drag on proposed endpoints to fine-tune |
| 9 | Reject empty/poor masks | ✅ Done | Foreground% check, contour point count, elongation ratio |
| 10 | Manual measurement fallback | ✅ Done | Separate manual screen always available |
| 11 | Never species-guessing | ✅ Done | Model called "segmentation model" only |
| 12 | No accuracy claims | ✅ Done | Experimental warning shown prominently |
| 13 | Unit tests | ✅ Done | 15 MaskEditor + 15 ContourAnalyzer (30 new, all pure-JVM) |

**Files created:**
- `ml/MaskEditor.kt` — IntArray-based mask editing (brush dot/stroke, rebuild overlay, foreground %)
- `ml/ContourAnalyzer.kt` — OpenCV contour extraction + PCA axis + endpoint proposal
- `ui/screens/AIMeasurementScreen.kt` — Full screen: calibrate → segment → brush → accept → endpoints → classify
- `test/.../ml/MaskEditorTest.kt` — 15 tests (brush dot, stroke, foreground%, copy, edge cases)
- `test/.../ml/ContourAnalyzerTest.kt` — 15 tests (PCA on rectangles, diagonal, circle, edge cases, thresholds)

**Files modified:**
- `MainActivity.kt` — Added `AI_MEASUREMENT_ROUTE`, navigation composable
- `HomeScreen.kt` — Added "AI-Assisted Measure" button with callback

**TASK 3, TASK 2, TASK 1, Step 4 — unchanged, verified still working.**

---

## 05 · Build and Test Status

| Item | Status |
|---|---|
| `assembleDebug` | ✅ Success |
| `testDebugUnitTest` | ✅ **84/84 pass** |
| Instrumented — calibration | ✅ **6/6 pass on device** |
| App installed | ✅ |

---

## 09 · Files Changed (TASK 4)

| Date | Files | Description |
|---|---|---|
| 2026-12-19 | `ml/MaskEditor.kt` | Local mask editing: brush dot/stroke, rebuild overlay, foreground % |
| 2026-12-19 | `ml/ContourAnalyzer.kt` | OpenCV contour extraction + PCA axis + endpoint proposal |
| 2026-12-19 | `ui/screens/AIMeasurementScreen.kt` | Full AI-assisted measurement screen |
| 2026-12-19 | `test/.../ml/MaskEditorTest.kt` | 15 unit tests for MaskEditor |
| 2026-12-19 | `test/.../ml/ContourAnalyzerTest.kt` | 15 unit tests for ContourAnalyzer PCA |
| 2026-12-19 | `MainActivity.kt` | Added AI measurement navigation route |
| 2026-12-19 | `HomeScreen.kt` | Added "AI-Assisted Measure" button |
