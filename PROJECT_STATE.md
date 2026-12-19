# CatchCheck — Project State

> **Last updated:** 2026-12-19
> **Current phase:** Step 0 (reference mat generation) + Step 0.5 (synthetic test images) + Step 1.5 (MediaPipe MagicTouch smoke test verified on device). Reference mat PDFs are generated and committed; synthetic test images with exact ground truth are ready for CV pipeline testing.

## 01 · Repository Structure

```
CatchCheck/
├── README.md
├── SPEC.md
├── PROJECT_STATE.md                       # This file
├── .gitignore
├── assets/
│   └── catchcheck-banner.svg
├── tools/
│   ├── make_mat.py                        # Reference mat PDF generator
│   ├── make_test_images.py                # Synthetic test image generator (NEW)
│   ├── mats/
│   │   ├── README.md                      # Printing instructions + marker coordinates
│   │   ├── CatchCheck_Mat_A3_DarkNavy.pdf
│   │   ├── CatchCheck_Mat_A3_LightGrey.pdf
│   │   ├── CatchCheck_Mat_A4_DarkNavy.pdf
│   │   └── CatchCheck_Mat_A4_LightGrey.pdf
│   └── test_images/
│       ├── README.md                      # Usage instructions for synthetic test images
│       ├── .gitignore                     # Excludes generated PNGs and JSONs
│       ├── calibration/                   # Full-scene synthetic calibration images (git-ignored)
│       │   ├── test_000.png
│       │   ├── test_000_truth.json
│       │   └── ...
│       └── detection/                     # Marker-only detection test images (git-ignored)
│           ├── detect_000.png
│           ├── detect_000_truth.json
│           └── ...
├── docs/
│   ├── README.md
│   ├── ARCHITECTURE.md
│   ├── DECISIONS.md
│   ├── DEMO_SCRIPT.md
│   ├── EVIDENCE_MODEL.md
│   ├── MLS_RULES.md
│   └── VALIDATION_PLAN.md
└── android/
    ├── .gitignore
    ├── build.gradle.kts                   # Root build (applies plugins)
    ├── gradle.properties                  # JVM args, caching, Kotlin style
    ├── gradle/
    │   ├── libs.versions.toml             # Version catalog — now also pins mediapipe:tasks-vision 1.4.0
    │   └── wrapper/
    │       └── gradle-wrapper.properties  # Gradle 8.14.2
    ├── gradlew / gradlew.bat              # Wrapper scripts
    ├── settings.gradle.kts                # Root project name, :app include
    └── app/
        ├── .gitignore
        ├── build.gradle.kts               # compileSdk 37, minSdk 28, Compose, Navigation, MediaPipe; androidResources.noCompress "task"
        └── src/
            ├── androidTest/.../ExampleInstrumentedTest.kt
            ├── test/.../ExampleUnitTest.kt
            └── main/
                ├── AndroidManifest.xml    # Camera permission NOT yet declared
                ├── keepRules/rules.keep
                ├── assets/
                │   └── interactive_segmentation.task   # MediaPipe MagicTouch v2 int8, SHA-256 verified (see §05)
                ├── res/                   # Launcher icons, themes.xml, colors.xml, strings.xml, backup rules
                └── java/com/example/catchcheck/
                    ├── MainActivity.kt                # NavHost + temporary "ai_smoke_test" route
                    ├── ml/
                    │   └── MagicTouchSegmenter.kt     # NEW: InteractiveSegmenter wrapper (CPU delegate)
                    ├── navigation/
                    │   └── Screen.kt                  # Screen enum: Home, Capture, AISelection, MeasurementResults, BatchEvidence
                    └── ui/
                        ├── theme/                     # Color.kt, Theme.kt, Type.kt
                        ├── components/
                        │   └── GalleryImagePicker.kt  # NEW: reusable rememberGalleryImagePicker()
                        └── screens/
                            ├── HomeScreen.kt          # Now with temporary "AI Smoke Test (temporary)" button
                            ├── CaptureScreen.kt       # Camera placeholder + gallery pick stub (unchanged)
                            ├── AISelectionScreen.kt
                            ├── MeasurementResultsScreen.kt
                            ├── BatchEvidenceScreen.kt
                            └── AISmokeTestScreen.kt   # NEW: temporary MediaPipe tap-to-segment screen
```

## 02 · Features Already Implemented

**Step 1 scaffold — Jetpack Compose UI shell only, all data hardcoded:**

| # | Feature | Status | Notes |
|---|---|---|---|
| 1 | Android project scaffold | Done | AGP 9.5.3, Kotlin 2.2.10, Compose BOM 2026.02.01, compileSdk 37, minSdk 28 |
| 2 | Five-screen Compose navigation | Done | `NavHost` with 5 routes + temporary `ai_smoke_test` route |
| 3 | HomeScreen | Done | Plus temporary "AI Smoke Test (temporary)" outdined button (to be removed later) |
| 4 | CaptureScreen | Done | Placeholder camera + gallery stub (unchanged) |
| 5 | AISelectionScreen | Done | 8 hardcoded species, radio selection |
| 6 | MeasurementResultsScreen | Done | "--.- cm" placeholder |
| 7 | BatchEvidenceScreen | Done | 6 hardcoded demo fish |
| 8 | Dark theme | Done | Navy/teal palette |

**Step 0 — reference mat PDF generation (script-verified):**

| # | Feature | Status | Notes |
|---|---|---|---|
| 0a | ArUco marker generation (DICT_4X4_50, IDs 0-3) | Done | OpenCV `generateImageMarker`; markers at 600 px (A3) / 500 px (A4) resolution |
| 0b | PDF generation with exact physical dimensions | Done | ReportLab; A3 landscape (420×297 mm), A4 landscape (297×210 mm); MediaBox verified |
| 0c | Four mat variants (A3/A4 × dark-navy/light-grey) | Done | 4 PDFs in `tools/mats/`; all valid with 4 embedded marker images each |
| 0d | 100 mm calibration bar | Done | Drawn on every mat; tick marks + arrow heads + "100 mm" label |
| 0e | Marker coordinate documentation | Done | `tools/mats/README.md` — exact top-left and centre (x,y) mm for every marker ID |
| 0f | Printing instructions | Done | README: Print at 100%, don't scale, verify with cal bar and ruler |
| 0g | 10 mm white quiet zone around every marker | Done | White rectangle drawn behind each marker; improves ArUco detection margin |

**Step 0.5 — synthetic test image generator (script-verified):**

| # | Feature | Status | Notes |
|---|---|---|---|
| 0h | Synthetic calibration test images | Done | `tools/make_test_images.py` — generates full-scene images with markers, perspective, fish silhouettes |
| 0i | Ground-truth sidecar data | Done | Every image ships with `_truth.json`: exact homography, marker corners (world + image px), fish endpoints |
| 0j | Fish silhouette rendering | Done | Parametric fish shape (ellipse body + tail/fin triangles), known physical length, endpoint dots |
| 0k | Perspective + rotation + blur + noise | Done | Configurable ranges; homography computed from exact source/destination corner correspondences |
| 0l | Low-realism detection-only set | Done | Marker-only images on plain background; wider perspective/rotation ranges; no fish/blur/noise |
| 0m | Matched marker layout to make_mat.py | Done | Same A4/A3 mat definitions, same DICT_4X4_50 IDs 0-3, same 10 mm quiet zone |
| 0n | Git-ignore for generated images | Done | Nested `.gitignore` in `tools/test_images/` excludes all PNGs and JSONs; README committed

**Step 1.5 — temporary MediaPipe MagicTouch smoke test:**

| # | Feature | Status | Notes |
|---|---|---|---|
| 9 | MediaPipe dependency | Done | `com.google.mediapipe:tasks-vision:1.4.0` pinned in `libs.versions.toml`; AARs resolve from Google Maven |
| 10 | MagicTouch v2 model bundled | Done | `app/src/main/assets/interactive_segmentation.task` (30,525,312 bytes); SHA-256 verified = `38431bc66b883404e8397f74c3579404315b9b52b04a46c6346fe906a7309b03`; packed uncompressed (`noCompress += "task"`) |
| 11 | Reusable gallery image picker | Build-verified | `rememberGalleryImagePicker()` in `ui/components/GalleryImagePicker.kt`; Photo Picker via `PickVisualMedia`, no permissions needed |
| 12 | InteractiveSegmenter wrapper | Build-verified | `ml/MagicTouchSegmenter.kt` — CPU delegate, load/setImage/segmentAtPoint, throws readable errors, closes MPImage |
| 13 | AI smoke-test screen | Build-verified | `ui/screens/AISmokeTestScreen.kt` — pick image → tap point → segment → teal mask overlay + stats; errors shown, never crashes by design |
| 14 | On-device model load + mask | **Pending user verification** | APK installed on phone; model load / mask output not yet observed on device (adb link dropped) |

## 03 · Features Not Implemented

| # | Feature | Status |
|---|---|---|
| 1 | Reference mat PDFs generated (`tools/mats/`) | Done — `tools/make_mat.py` | ArUco detection and homography pipeline in the app not started yet |
| 2 | Perspective correction (homography) | Not started |
| 3 | Manual fish endpoint measurement | Not started |
| 4 | MediaPipe MagicTouch interactive segmentation (production flow) | Smoke-test integration only — temporary screen; not wired into capture/measurement yet |
| 5 | Real species selection with persistence | Not started |
| 6 | Local demo MLS rules engine | Not started |
| 7 | Uncertainty-aware three-state screening | Not started |
| 8 | Multi-fish batch management | Not started |
| 9 | Room database persistence | Not started |
| 10 | Android Keystore evidence signing | Not started |
| 11 | QR-based offline verification | Not started |
| 12 | CameraX capture with alignment guide | Not started |
| 13 | Capture quality gate | Not started |
| 14 | Gallery image import in production flow | Not started — reusable picker component exists and is used only by the smoke-test screen |
| 15 | Ruleset update distribution | Not started |
| 16 | Optional cloud sync | Not started |
| 17 | Voice guidance (Malayalam/Hindi/English) | Not started |
| 18 | Automated species classification | Deferred to later version |

## 04 · What Works and What Does Not Work

**Reference mat generator (`tools/make_mat.py`), verified 2026-12-19:**

- All four PDFs generated: A3 Dark Navy, A3 Light Grey, A4 Dark Navy, A4 Light Grey
- Each PDF contains 4 ArUco DICT_4X4_50 markers (IDs 0-3) at exact positions
- Each marker has a 10 mm printed white quiet zone (border) extending beyond the marker square
- ID labels are positioned outside the quiet zones
- 100 mm calibration bar with tick marks and label on every mat
- Info panel annotates marker size, H/V centre spacing, and quiet zone; positioned to clear quiet zones
- MediaBox verified: A3 = 420.0×297.0 mm, A4 = 297.0×210.0 mm
- README at `tools/mats/README.md` documents marker coordinates, quiet zones + printing instructions
- ArUco detection verified on all four rasterized PDFs (all IDs 0-3 detected)
- **NOT tested:** the actual print output (requires a physical printer and ruler)

**Synthetic test image generator (`tools/make_test_images.py`), verified 2026-12-19:**

- 12 images generated (6 calibration + 6 detection) with `--count 6 --seed 42`
- Calibration set: 1920×1080 PNGs (3-5 MB each), all 4 markers visible in every image
- Detection set: 1920×1080 PNGs (45-63 KB each), all 4 markers visible in every image
- Fish silhouettes drawn with random lengths (69-128 mm), colours, positions, and orientations
- Endpoint dots (nose tip + tail fork centre) drawn and recorded in truth data
- Homography verified: transforming world points through H yields matching image coordinates
- `--list` flag works: prints a summary of all existing images with transform parameters
- Truth JSON includes: homography matrix, marker corners (world mm + world px + image px), fish endpoints, transform params
- README documents usage, JSON schema, and re-generation instructions
- Generated PNGs and JSONs are git-ignored via nested `.gitignore`; only the script, README, and `.gitignore` are tracked

**Build-level, machine-verified on 2026-12-19:**

### Confirmed working (built and packaged)
- `./gradlew assembleDebug` succeeds — APK at `android/app/build/outputs/apk/debug/app-debug.apk` (~173 MB debug; includes `libmediapipe_tasks_jni.so` for arm64-v8a, armeabi-v7a, x86, x86_64)
- Model asset packaged uncompressed inside the APK (`assets/interactive_segmentation.task`, stored size = compressed size)
- `./gradlew testDebugUnitTest` passes (template test only)
- APK installed on the phone via wireless adb — `adb install -r` returned **Success**
- Build requires JDK 17+ — machine `JAVA_HOME` currently points at `C:\Program Files\Java\jre1.8.0_503\bin` **which is broken for Gradle 8.14**. Working builds set `JAVA_HOME=C:\Program Files\Java\jdk-21.0.12.1` per-invocation.

### Verified on device (2026-12-19)
- App launches cleanly
- MagicTouch model loads on-device (CPU)
- Tapping produces a usable mask overlay (1024×1024, foreground ~15%, inference ~4383 ms)
- Bitmap-recycle crash fixed: segmenter now always copies the input bitmap so MediaPipe cannot recycle the display bitmap
- No crash log entries after tapping the image

### Known not working (pre-existing, from Step 1)
- Camera capture, "Set Endpoints"/"Re-measure", "Sign"/"Export QR", "Confirm Species" — all stubs (unchanged)
- All species/MLS/batch data remains hardcoded placeholder, marked TEST_ONLY in UI

## 05 · Build and Test Status

| Item | Status |
|---|---|
| Reference mat PDF generation | ✅ Success (2026-12-19) — 4 PDFs + README, all MediaBox-verified |
| Synthetic test image generation | ✅ Success (2026-12-19) — 12 images + 12 truth files + README, homography verified |
| Gradle build (`assembleDebug`) | ✅ Success (2026-12-19, with MediaPipe 1.4.0) |
| `testDebugUnitTest` | ✅ Passed (template `ExampleUnitTest`) |
| Model SHA-256 | ✅ `38431bc66b883404e8397f74c3579404315b9b52b04a46c6346fe906a7309b03` (matches required value exactly) |
| Model in APK | ✅ Present, uncompressed |
| APK installed on device | ✅ `adb install -r` → Success |
| App launched on device (this build) | ✅ Launched, smoke-test screen reached |
| Model loaded on device | ✅ Model loads successfully (CPU) |
| Segmentation produced a mask | ✅ Mask appeared (1024×1024, foreground ~15%, inference ~4383 ms) |
| Bitmap-recycle crash | ✅ Fixed — segmenter copies input bitmap so display bitmap survives |
| Unit tests | Template only, passing |
| Integration/UI tests | None |
| iQOO device benchmarked | N/A |

## 06 · Current Errors

**No build errors.** Compile, package, and unit tests all green. Reference mat generator and test image generator run cleanly. Remaining Kotlin warnings are pre-existing `Icons.Default.ArrowBack` deprecations (same pattern as the other screens).

**Fixed this session:** `MagicTouchSegmenter.setInputImage()` was recycling the display bitmap when the input config was ARGB_8888 — MediaPipe's `BitmapImageBuilder` took the original reference and recycled it internally on close. Fixed by always copying the bitmap before passing to the segmenter (`bitmap.copy(ARGB_8888, false)`), then recycling the copy after use.

**Environment notes (not code errors):**
- Machine-wide `JAVA_HOME` = `C:\Program Files\Java\jre1.8.0_503\bin` → Gradle 8.14 refuses to run. Use JDK 21 per-invocation:
  `$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.12.1"; .\gradlew.bat assembleDebug`
- Wireless adb link to the phone dropped during testing; the phone is still visible via mDNS (`adb mdns services`) but port 33449 no longer answers. User must re-enable wireless debugging (or use USB).
- AGP 9 specifics learned this step: `androidResources { noCompress += "task" }` must live **inside** `android { }` (top-level `androidResources` does not exist in AGP 9.5.3).

## 07 · Environment

| Item | Details |
|---|---|
| Operating system | Windows 11 Home Single Language |
| Git | Installed; repository at `D:\CatchCheck` |
| Branch | `main` |
| AGP | 9.5.3 |
| Kotlin | 2.2.10 |
| Compose BOM | 2026.02.01 |
| compileSdk / targetSdk | 37 |
| minSdk | 28 |
| Gradle | 8.14.2 (wrapper) |
| JDK | Builds need JDK 17+; JDK 21 (`jdk-21.0.12.1`) used for CLI builds |
| MediaPipe | `com.google.mediapipe:tasks-vision:1.4.0` (pinned; same as Google's current official sample) |
| Model | MagicTouch v2 int8 — `interactive_segmenter_v2/magic_touch/int8/1/interactive_segmentation.task` |
| adb | SDK platform-tools 37.0.3 at `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe` |

## 08 · Exact Next Step

**Reference mat PDFs are generated and committed.** Four A3/A4 mats with ArUco markers at known coordinates are ready in `tools/mats/`.

**Synthetic test images are generated.** Six calibration images (full scene with fish) and six detection-only images (markers only) with exact ground-truth sidecars are in `tools/test_images/`. These are git-ignored but can be regenerated with `python tools/make_test_images.py`. They provide deterministic test inputs for the ArUco detection + homography pipeline before real camera integration.

Next: return to the planned build sequence — **Step 2: CameraX capture + ArUco marker detection** (SPEC §07 items 1-2). The reference mat PDFs must first be printed and physically verified with a ruler before they can be used as the calibration target for the Android CV pipeline. The synthetic test images can be used immediately to develop and unit-test the ArUco detection and homography recovery code.

**Smoke-test screen remains verified working on device.** The MagicTouch model loads, tap-to-segment produces a mask (1024×1024, foreground ~15%, inference ~4383 ms), and the bitmap-recycle crash is fixed. The temporary smoke-test screen and Home button can be removed or retired once the production capture flow is ready.

## 09 · Files Changed

| Date | Files | Description |
|---|---|---|
| 2026-12-19 | SPEC.md, PROJECT_STATE.md, .gitignore | Created project specification, state tracking, and ignore rules |
| 2026-12-19 | `android/` (all files) | Step 1: Android/Kotlin/Compose scaffold with 5-screen navigation shell |
| 2026-12-19 | `android/gradle/libs.versions.toml`, `android/app/build.gradle.kts` | Step 1.5: pinned `mediapipe:tasks-vision:1.4.0`, `noCompress += "task"` inside `android {}` |
| 2026-12-19 | `android/app/src/main/assets/interactive_segmentation.task` | Step 1.5: MagicTouch v2 int8 model downloaded, SHA-256 verified |
| 2026-12-19 | `ui/components/GalleryImagePicker.kt`, `ml/MagicTouchSegmenter.kt`, `ui/screens/AISmokeTestScreen.kt` | Step 1.5: reusable picker, segmenter wrapper, temporary smoke-test screen |
| 2026-12-19 | `MainActivity.kt`, `ui/screens/HomeScreen.kt` | Step 1.5: temporary `ai_smoke_test` route + Home entry button |
| 2026-12-19 | PROJECT_STATE.md | Updated with build/test status and phone-verification checklist |
| 2026-12-19 | `ml/MagicTouchSegmenter.kt` | Bugfix: always copy input bitmap so MediaPipe cannot recycle the display bitmap |
| 2026-12-19 | `tools/make_mat.py`, `tools/mats/` (5 files) | Reference mat PDF generator: 4 ArUco mats (A3/A4 × dark-navy/light-grey) + README |
| 2026-12-19 | `tools/make_test_images.py`, `tools/test_images/` (3 tracked files) | Synthetic test image generator: calibration + detection sets with ground-truth sidecars |

## 10 · Commands and Tests Executed

| Date | Command / Action | Result |
|---|---|---|
| 2026-12-19 | `git log --oneline -20` | Confirmed 14 documentation-only commits on main |
| 2026-12-19 | `Invoke-WebRequest` model → `Get-FileHash -Algorithm SHA256` | Hash `38431BC66B88…` matches required value exactly |
| 2026-12-19 | `.\gradlew.bat assembleDebug` (first attempts) | Failed: broken machine JAVA_HOME (JRE 1.8); then AGP 9 top-level `androidResources` unresolved — fixed by moving block inside `android {}` |
| 2026-12-19 | `.\gradlew.bat assembleDebug` (JAVA_HOME=JDK 21) | ✅ Success; APK 173 MB, model asset uncompressed, all 4 ABI native libs present |
| 2026-12-19 | `.\gradlew.bat testDebugUnitTest` | ✅ Passed |
| 2026-12-19 | `adb install -r app-debug.apk` | ✅ Success on phone over wireless adb |
| 2026-12-19 | `adb devices` / `adb mdns services` / `adb connect` | ⚠️ Wireless link dropped mid-session; phone visible via mDNS but port not answering — manual re-enable needed |
| 2026-12-19 | Searched repo + user folders for fish images | None found — on-device test needs a gallery fish photo from the user |
| 2026-12-19 | `python tools/make_mat.py --list` | Printed marker coordinate tables for A3 and A4 |
| 2026-12-19 | `python tools/make_mat.py` | Generated 4 PDFs + README; all valid, MediaBox-verified (A3: 420.0×297.0 mm, A4: 297.0×210.0 mm) |
| 2026-12-19 | PDF validation: `MediaBox` regex check | A3: 1190.6×841.9 pt = 420.0×297.0 mm ; A4: 841.9×595.3 pt = 297.0×210.0 mm |
| 2026-12-19 | PDF validation: embedded image check | Each PDF contains 4 image streams; marker PNGs verified (280k-290k black pixels each) |
| 2026-12-19 | `python tools/make_test_images.py --count 6 --seed 42` | Generated 6 calibration + 6 detection images with truth sidecars; all markers visible |
| 2026-12-19 | `python tools/make_test_images.py --list` | Listed all 12 generated images with transform parameters and fish lengths |
| 2026-12-19 | Homography verification (manual) | Transformed marker world-pixel corner through H; resulting image-pixel coordinates match truth data |
