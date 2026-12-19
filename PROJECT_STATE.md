# CatchCheck — Project State

> **Last updated:** 2026-12-19
> **Current phase:** TASK 3 (camera capture) — **complete**. 53/53 unit tests, 5/5 instrumented, build green. Next: **TASK 4 — AI-assisted measurement (MagicTouch)**.

## RESUME HERE

### Tasks fully done and tested
- **Step 0:** Reference mat PDFs (4 variants, 10 mm quiet zones)
- **Step 0.5:** Synthetic test image generator with ground-truth sidecars
- **Step 1.5:** MediaPipe MagicTouch smoke test
- **Step 4:** OpenCV mat calibration — 5/5 instrumented + 12/12 unit
- **TASK 1:** Manual fish length measurement — 25/25 unit
- **TASK 2:** Species rules + batch management — 15/15 unit
- **TASK 3:** Camera capture (TakePicture + FileProvider) — build green, installed

### Tasks done but untested on the phone
- TASK 3 camera capture interactive UX (needs real photo to test pipeline)

### Tasks skipped or failed
- None

### Exact next step
**TASK 4:** AI-assisted measurement. Run MagicTouch (CPU) on rectified image. Tap for mask, overlay, brush corrections, contour extraction, longitudinal axis, propose endpoints, accept/reject mask. Manual measurement stays as fallback.

---

## 02 · Features Already Implemented

**TASK 3 — Camera capture (2026-12-19):**

| # | Requirement | Status | Notes |
|---|---|---|---|
| 1 | TakePicture with app-owned content URI | ✅ Done | `ActivityResultContracts.TakePicture` + `FileProvider` |
| 2 | Full resolution, correct orientation | ✅ Done | ImageDecoder auto-handles EXIF orientation |
| 3 | Keep gallery import | ✅ Done | Gallery picker alongside camera button |
| 4 | Auto-calibration after capture | ✅ Done | Runs A4 profile calibration immediately |
| 5 | Processing duration shown | ✅ Done | `elapsedMs` displayed in status line |
| 6 | Clear error messages per failure type | ✅ Done | Missing markers, invalid geometry, poor fit, scale mismatch, OpenCV unavailable, general failure |
| 7 | Markers visible guidance | ✅ Done | Capture tips card on screen |
| 8 | Navigate to measurement on success | ✅ Done | "Proceed to Measurement" button when calibrated |

**TASK 2, TASK 1, Step 4 — unchanged, verified still working.**

---

## 05 · Build and Test Status

| Item | Status |
|---|---|
| `assembleDebug` | ✅ Success |
| `testDebugUnitTest` | ✅ **53/53 pass** |
| Instrumented — calibration | ✅ **5/5 pass on device** |
| App installed | ✅ |

---

## 09 · Files Changed (TASK 3)

| Date | Files | Description |
|---|---|---|
| 2026-12-19 | `res/xml/file_paths.xml` | FileProvider paths (cache) |
| 2026-12-19 | `AndroidManifest.xml` | Added FileProvider declaration |
| 2026-12-19 | `ui/screens/CaptureScreen.kt` | Rewritten: TakePicture + auto-calibrate + errors + timing |
| 2026-12-19 | `MainActivity.kt` | Wired capture→measurement navigation |
