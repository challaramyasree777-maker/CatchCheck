# CatchCheck — Project State

> **Last updated:** 2026-12-20
> **Current phase:** TASK 5 (Submission preparation) — **DONE** | **ALL TASKS COMPLETE**

## RESUME HERE

All five tasks (TASK 0–5) are complete and committed:
- TASK 0: Fixed measurement image sizing and tap mapping (single Canvas, aspectRatio, debug overlay) — 127→139 tests
- TASK 1: Evidence export pack (ZIP with images/CSV/JSON/evidence/manifest/README) — 12 new tests, 139 total
- TASK 2: Multi-language UI (EN/ML/HI strings, LocaleManager, language switcher, CMFRI local names) — 139 tests
- TASK 3: Species suggestion (SpeciesSuggester interface, NoOpSpeciesSuggester) — 10 new tests, 149 total
- TASK 4: Full test and audit — all clear, 149/149 tests pass
- TASK 5: README.md updated, final APK assembled

**Exact next step:** Push to GitHub. Phone checks for TASK 0 (uiautomator bounds, tap test) and TASK 1 (export UX) remain blocked by pattern lock — user must unlock device to complete.

- Build green: `assembleDebug` succeeds
- Unit tests: **127/127 pass** (was 113; +14 from DisplayImageMappingTest including 6 new imagePxToMm tests)
- APK: `android\app\build\outputs\apk\debug\app-debug.apk` (296 MB)

### Ruleset update — demo → source-referenced (2026-12-20, done)
- `rules_demo.json` replaced with four source-referenced entries (Oil sardine, Indian mackerel, Yellow/Red threadfin bream). Thresholds from Kerala G.O.(P) No.40/15/F&PD (2015) and CMFRI MLS guidance (2014). Red threadfin bream from CMFRI 2014 recommendation only.
- `rulesetVersion` → `kerala-mls-2015-cmfri-2014-v1`, `rulesetStatus` → `SOURCE-REFERENCED, CURRENCY NOT VERIFIED`
- `measuresmentConvention` → `Total length (TL)` for all four entries
- Scientific names corrected: Red threadfin bream changed from `Nemipterus furcosus` to `Nemipterus randalli`
- `DemoRuleset.DEMO_LABEL` updated: `"SOURCE-REFERENCED RULESET, CURRENCY NOT VERIFIED. NOT A LEGAL DETERMINATION"`
- `MeasurementResultsScreen` now shows a dedicated source-reference card with the full `sourceStatus` text
- Evidence record schema unchanged — `rulesetId` / `rulesetStatus` fields already carry version and status
- `SpeciesClassifierTest` and `EvidenceVerifierTest` updated for new version/status/label strings
- `README.md` ruleset section and limitations rewritten to cite the source documents and the currency caveat

### Bugfix — OpenCV native library now loads at app start (2026-12-20, fixed)
- **Symptom (Galaxy A04):** calibration crashed with `UnsatisfiedLinkError` — "No implementation found for long org.opencv.objdetect.Objdetect.getPredefinedDictionary_0(int)". The `ArUcoCalibrator` constructor's `init` block called native OpenCV (`getPredefinedDictionary` / `ArucoDetector`) before `OpenCVLoader.initLocal()` had ever run in the app. Instrumented tests passed only because their `@BeforeClass` called `ArUcoCalibrator.ensureLoaded()` first.
- **Fix:** `OpenCvRuntime.ensureLoaded()` is now called once at process start from a new `CatchCheckApplication` (registered via `android:name` in `AndroidManifest.xml`). The result is cached in a shared `OpenCvRuntime` holder and logged with tag `CatchCheck`. Every OpenCV entry point (`ArUcoCalibrator`, `ContourAnalyzer`, `CalibrationScreen`, `CaptureScreen`, `AIMeasurementScreen`) now checks the holder and shows a clear "OpenCV not loaded" message instead of crashing. The `ArUcoCalibrator` ArUco detector is created lazily (no native call in the constructor).
- **ABI check:** device reports `arm64-v8a,armeabi-v7a,armeabi`; `libopencv_java4.so` is packaged for both `arm64-v8a` and `armeabi-v7a` in the APK — packaging was not the problem.
- **Verified on device:** `adb logcat` shows `I CatchCheck: OpenCV native library (opencv_java4) loaded successfully.` after installing and launching.

### Files changed (bugfix)
- `opencv/OpenCvRuntime.kt` — new shared holder (thread-safe one-shot `initLocal`, `CatchCheck` logging)
- `CatchCheckApplication.kt` — new `Application` subclass calling `OpenCvRuntime.ensureLoaded()` in `onCreate`
- `AndroidManifest.xml` — registered `android:name=".CatchCheckApplication"`
- `calibration/ArUcoCalibrator.kt` — detector created lazily; `ensureLoaded()` delegates to holder; no native constructor calls
- `ml/ContourAnalyzer.kt` — `openCvAvailable`/`initOpenCv` delegate to holder; `extractLargestContour` checks `isLoaded`
- `ui/screens/CalibrationScreen.kt`, `CaptureScreen.kt`, `AIMeasurementScreen.kt` — guard OpenCV entry points with a clear error message

### Tasks fully done and tested
- **Step 0:** Reference mat PDFs (4 variants, 10 mm quiet zones)
- **Step 0.5:** Synthetic test image generator with ground-truth sidecars
- **Step 1.5:** MediaPipe MagicTouch smoke test
- **Step 4:** OpenCV mat calibration — 5/5 instrumented + 12/12 unit
- **TASK 1:** Manual fish length measurement — 25/25 unit
- **TASK 2:** Species rules + batch management — 15/15 unit
- **TASK 3:** Camera capture (TakePicture + FileProvider) — build green, installed
- **TASK 4:** AI-assisted measurement (MagicTouch + contour analysis) — 17 MaskEditor + 14 ContourAnalyzer = 31 unit tests, build green, installed
- **TASK 5:** Signed evidence + QR — 29 new unit tests (EvidenceVerifierTest), build green
- **TASK 6:** Submission prep — README.md updated, APK assembled, committed and pushed

### Tasks done but untested on the phone
- TASK 3 camera capture interactive UX (needs real photo to test pipeline)
- TASK 4 AI-assisted measurement full interactive flow (needs real photo + segmentation model to test end-to-end)
- TASK 5 evidence signing interactive UX (needs real Keystore interaction on device)

### Tasks skipped or failed
- None

### Exact next step
Interactive phone verification by user. Then real-fish tape-measure validation.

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
- `HomeScreen.kt` — Added "AI-Assisted Measure" button

---

## 05 · Build and Test Status

| Item | Status |
|---|---|
| `assembleDebug` | ✅ Success |
| `testDebugUnitTest` | ✅ **139/139 pass** (was 127; +12 EvidenceExporterTest) |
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
