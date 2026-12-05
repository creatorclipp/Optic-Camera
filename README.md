# OpticAI

**OpticAI** is a native Android camera and on-device AI photo restoration application built with Kotlin, Jetpack Compose, CameraX, ML Kit, and ONNX Runtime in a Liquid Glass UI.

## Key Features

- **Photo & Portrait Camera (`CameraX` + `Camera2` Extensions)**: Full-screen live preview, flash (`Auto`, `On`, `Off`, `Torch`), HDR, countdown timer, tap-to-focus, pinch & preset zoom, and resolution presets (`12MP`, `High Res`, `2X AI`).
- **Automatic On-Device AI Enhancement**:
  - **Built-in Offline Pipeline**: ML Kit face/landmark detection, Selfie Segmentation, adaptive HDR tone mapping, gray-world white balance, edge-preserving denoising, micro-detail sharpening, and eye clarity recovery.
  - **Optional Neural ONNX Models** *(Settings → AI Models)*: On-device **GFPGAN v1.4** face restoration and tiled **Real-ESRGAN x2** super-resolution via ONNX Runtime (NNAPI + CPU fallback).
- **AI Portrait Mode**: Subject, hair, and shoulder segmentation, adjustable DSLR bokeh blur, portrait lighting modes, and studio or custom photo background replacement.
- **Smart Gallery & Before/After Viewer**: Scoped `MediaStore` storage (`Pictures/OpticAI`), Room metadata persistence, interactive Before/After comparison slider, share, delete, and Portrait re-editing.

## Requirements

- Android Studio Ladybug / Narwhal or newer
- JDK 21
- Android SDK 36 (`minSdk 24`, `targetSdk 36`)

## Local Build & Tests

1. Decode the debug keystore (if not already present):
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```
2. Run unit and Robolectric tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
3. Build the debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```

## GitHub Actions Workflows

- **`Android CI`** (`.github/workflows/android-ci.yml`): Runs on pushes/PRs to `main`/`master` and manual dispatch. Executes `:app:testDebugUnitTest`, builds `:app:assembleDebug`, and uploads test reports and the debug APK artifact.
- **`Release Build`** (`.github/workflows/release.yml`): Runs on `v*` tags or manual dispatch to build release `.apk` and `.aab` artifacts and attach them to GitHub Releases.

### Release Signing Secrets (Optional for Signed Releases)

Configure these repository secrets under **Settings → Secrets and variables → Actions** for Play Store / signed release builds:

| Secret | Description |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded `.jks` upload keystore (`base64 -w 0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for alias `upload` |
