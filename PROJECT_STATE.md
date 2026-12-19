# CatchCheck — Project State

> **Last updated:** 2026-12-19
> **Current phase:** Step 1.5 (temporary, out of sequence) — MediaPipe MagicTouch interactive-segmentation smoke-test screen built and APK installed on the phone. Build and unit tests green. On-device checks (model load, mask output, fish outline quality) are pending manual verification by the user — wireless adb dropped mid-session.

## 01 · Repository Structure

```
CatchCheck/
├── README.md
├── SPEC.md
├── PROJECT_STATE.md                       # This file
├── .gitignore
├── assets/
│   └── catchcheck-banner.svg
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

**Step 1.5 — temporary MediaPipe MagicTouch smoke test (build-verified; device checks pending):**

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
| 1 | Reference mat detection and ArUco calibration | Not started |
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

**Build-level, machine-verified on 2026-12-19:**

### Confirmed working (built and packaged)
- `./gradlew assembleDebug` succeeds — APK at `android/app/build/outputs/apk/debug/app-debug.apk` (~173 MB debug; includes `libmediapipe_tasks_jni.so` for arm64-v8a, armeabi-v7a, x86, x86_64)
- Model asset packaged uncompressed inside the APK (`assets/interactive_segmentation.task`, stored size = compressed size)
- `./gradlew testDebugUnitTest` passes (template test only)
- APK installed on the phone via wireless adb — `adb install -r` returned **Success**
- Build requires JDK 17+ — machine `JAVA_HOME` currently points at `C:\Program Files\Java\jre1.8.0_503\bin` **which is broken for Gradle 8.14**. Working builds set `JAVA_HOME=C:\Program Files\Java\jdk-21.0.12.1` per-invocation.

### NOT yet verified (needs the phone — adb wireless link dropped mid-session)
- Whether the app launches cleanly after this install
- Whether the MagicTouch model actually loads on-device (CPU)
- Whether tapping produces a usable mask overlay
- Whether the mask outlines a fish usefully
- No real fish image is available in the repo or in the user's common folders (Pictures/Downloads/Desktop/Documents searched by filename) — user must supply one from the phone

### Known not working (pre-existing, from Step 1)
- Camera capture, "Set Endpoints"/"Re-measure", "Sign"/"Export QR", "Confirm Species" — all stubs (unchanged)
- All species/MLS/batch data remains hardcoded placeholder, marked TEST_ONLY in UI

## 05 · Build and Test Status

| Item | Status |
|---|---|
| Gradle build (`assembleDebug`) | ✅ Success (2026-12-19, with MediaPipe 1.4.0) |
| `testDebugUnitTest` | ✅ Passed (template `ExampleUnitTest`) |
| Model SHA-256 | ✅ `38431bc66b883404e8397f74c3579404315b9b52b04a46c6346fe906a7309b03` (matches required value exactly) |
| Model in APK | ✅ Present, uncompressed |
| APK installed on device | ✅ `adb install -r` → Success |
| App launched on device (this build) | ⚠️ Attempted; connection dropped before confirmation |
| Model loaded on device | ❓ Not yet observed |
| Segmentation produced a mask | ❓ Not yet observed |
| Fish outline usable | ❓ Not yet observed — no fish image available on this machine |
| Unit tests | Template only, passing |
| Integration/UI tests | None |
| iQOO device benchmarked | N/A |

## 06 · Current Errors

**No build errors.** Compile, package, and unit tests all green. Remaining Kotlin warnings are pre-existing `Icons.Default.ArrowBack` deprecations (same pattern as the other screens).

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

**On-device verification of the smoke-test screen (user, on the phone), then commit results and return to the planned build sequence.**

Do this on the phone (app is already installed as `com.example.catchcheck`):
1. **Re-enable wireless debugging** or plug in via USB, and run `adb devices` (optional but lets us capture logcat).
2. Open CatchCheck → Home → tap **"AI Smoke Test (temporary)"**.
3. Watch the "Segmentation model" card: it should change from "Loading…" to **"Loaded in N ms · interactive_segmentation.task · CPU delegate"**. Report N ms and any error text instead.
4. Tap **"Pick Image"** → select a real fish photo from the gallery. Image should appear (downsampled ≤1024 px).
5. **Tap once on the middle of a fish.** A spinner shows, then a **teal translucent outline** should cover the fish. Report:
   - status line (mask W×H, foreground %, inference ms)
   - whether the outline hugs the fish or bleeds onto the background
   - what happens if you tap the background (empty mask message?) and tap two overlapping fish
6. Try the back arrow and the **"Clear Mask"** button.
7. If anything crashes or shows a red status line, report the exact text (and, if connected, `adb logcat -d | Select-String "mediapipe|AndroidRuntime"`).

Blocking on: the report from step 5 to decide whether the MagicTouch smoke test passes. After it is signed off, the temporary screen and Home button get removed/retired and the project returns to **Step 2: CameraX capture** (per SPEC §07 build sequence). No other project features were touched in this step.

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
