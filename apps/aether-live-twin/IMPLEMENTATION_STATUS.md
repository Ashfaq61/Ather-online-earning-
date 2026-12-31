# AETHER AI Live Twin — implementation status

This is a standalone project under `apps/aether-live-twin/`, separate from JARVIS-PRO.

## Working in this prototype
- Responsive setup dashboard.
- Local video preview using a browser object URL; the file is not uploaded.
- Android-friendly front-camera preview using the browser camera API; it requests permission only on tap, displays locally, and stops camera tracks on close/emergency stop/page exit. This is not face capture, cloning, or avatar animation.
- Local microphone recorder for a consented voice sample, with playback, download, and discard; it displays elapsed time and stops automatically at five minutes. Browser-supported WebM/MP4 recording formats are selected where available; audio is not uploaded.
- Recorder requests echo cancellation, noise suppression, and automatic gain control where supported.
- Rehearsal language selector includes Urdu, English, Hindi, Arabic, Punjabi, Bangla, Turkish, French, German, Spanish, Chinese, Japanese, and Indonesian; actual voice availability depends on the device.
- Browser text-to-speech using voices installed on the device (not a cloned voice).
- Optional browser speech recognition where the browser supports it.
- Comment rehearsal with language-specific canned replies for the 13 rehearsal languages, explicit approve/reject controls, a basic local safety hold for selected phrases, and a simple local rate limit (not comprehensive moderation).
- Editable AI-host opening/disclosure script for rehearsal.
- Emergency Stop cancels speech, stops microphone recognition/recording where active, and disables speaking/reply controls until the page is reloaded.
- Disabled LIVE controls until an authorized integration is implemented.

## Not implemented yet
- Photorealistic face recreation, facial animation, or lip-sync.
- A voice model trained on the owner's recording.
- An AI/LLM response backend.
- TikTok LIVE authentication, comment ingestion, or broadcasting.
- Production deployment and physical handset validation. A debug APK has been built in GitHub Actions, but it has not been installed or benchmarked on the user's phone.

## Run locally
Open `index.html` in a modern browser. Microphone access and speech recognition generally require HTTPS or localhost and explicit browser permission. If speech recognition is unavailable, use the comment text box. On Android, behavior depends on the browser and installed speech services.

## Android-only direction
- Target is the user's Android phone only; do not assume access to a Windows PC or NVIDIA GPU.
- User reports the handset has 4 GB RAM. Treat this as a strict low-memory target; Android and background apps consume a substantial share, so do not assume all 4 GB is available to the model.
- Initial on-device AI target: benchmark a small 0.5B–1B parameter instruction model in 4-bit quantization, with a short context window and one request at a time. A 1.5B model is an optional experiment only if measured free RAM, thermal behavior, and latency permit it.
- Do not promise reliable Urdu quality, sustained LIVE performance, voice cloning, or photorealistic lip-sync from this hardware without on-device testing. Start with text replies; keep speech output on Android's installed TTS voices until a local voice model is proven viable.
- Prefer Android-compatible runtimes and browser-native capabilities first. Benchmark cold start, peak memory, first-token latency, sustained response time, battery/heat, and Urdu/English reply quality before selecting or bundling a model.
- A front-camera preview is available for framing tests. It does not save or upload face images.
- Android voice sample can be recorded for up to five minutes, replayed, deleted, and exported through Android's document picker. It remains a private reference recording; it has not been trained into a cloned voice model.

## Remaining work that cannot be completed from this browser-only prototype alone
1. Owner must record and download a clean 2–5 minute voice sample. It has not been supplied to this project; do not commit it to Git.
2. A voice-clone model requires an Android-compatible runtime/model and enough device resources, or a separately approved inference host. No trained voice model exists yet.
3. A photorealistic face twin and lip-sync require an Android-compatible avatar/video model and suitable compute; no face model has been created.
4. A real AI reply engine needs an Android runtime integration and measured model choice. Current replies are canned templates only.
5. TikTok LIVE comment ingestion and broadcast require an authorized supported interface and access approval. No login automation or session-cookie extraction is used.
6. Moderation, stream-level human takeover, and emergency-stop integration must be tested in a real broadcast environment. Current safety controls are prototype-only.

## Cost policy
No paid APIs, subscriptions, hosted inference, or credits are configured. Ask the owner before introducing any cost.


## 4 GB Android runtime scaffold (new)
- Added `android/src/main/kotlin/com/aether/livetwin/runtime/LiveTwinRuntimePolicy.kt`.
- The scaffold reads currently available RAM and gates model selection: 500M tier at 1.2 GiB available, 360M tier at 800 MiB available, otherwise model loading is blocked.
- Model files are capped at 550 MiB by the preflight helper.
- Added a suspend inference-backend contract for a future native runtime adapter.
- These are conservative preflight thresholds, not measured device results. The scaffold is not yet part of a Gradle Android module and does not load or run a model.
- Candidate sequence: 360M 4-bit instruction model first; Qwen2.5-0.5B-Instruct 4-bit only if memory preflight allows. Keep model weights separate from the APK.
- Still required: standalone Android module wiring, llama.cpp/JNI backend, model acquisition/verification, actual handset benchmarks, and Urdu/English quality checks. No model is installed or benchmarked yet.


## Native Android build preparation (new)
- Added a manual GitHub Actions workflow at `.github/workflows/aether-live-twin-llama-android.yml` to compile the standalone `:live-twin-runtime` Android library into an AAR, then compile upstream llama.cpp shared libraries for Android `arm64-v8a` with the NDK. It is manually triggered to avoid builds on every commit.
- Added a conservative generation profile: 768 context / 64 output tokens for the 360M tier; 1024 context / 96 output tokens for the 500M tier; two CPU threads and one request at a time.
- Model file validation now requires GGUF format and a file size no larger than 550 MiB.
- Workflow now also builds the standalone runtime AAR and uploads it separately. It has been committed but has NOT been dispatched or tested. No AAR or native artifact has been verified yet.
- The native library build is not yet connected to a JNI bridge, Android app module, APK, or model file. Do not describe the local LLM as working until those steps and handset tests pass.

## Standalone Android runtime module (new)
- Added `apps/aether-live-twin/android/build.gradle.kts` and registered it as `:live-twin-runtime` in `settings.gradle.kts`.
- The library module contains the existing RAM preflight policy plus `ModelFileStore`, which stages a user-provided GGUF stream in app-private storage, enforces the 550 MiB size cap, validates the `.gguf` extension, and can delete the staged model.
- The standalone `:live-twin-app` now depends on `:live-twin-runtime`; it uses its own application ID `com.aether.livetwin` and does not alter the main AETHER app signing identity.
- Implemented: Android document-picker GGUF import, JNI bridge, llama.cpp linkage, local inference calls, voice-sample record/playback/export/delete, and debug APK packaging.
- Verified: GitHub Actions produced a successful arm64 APK build. Not yet verified: physical installation, model inference on the user's 4 GB handset, voice-clone model, face animation/lip-sync, or TikTok LIVE integration.


## Latest CI verification — 2026-12-29
- Workflow run [52498816229](https://github.com/Ashfaq61/Ather-online-earning-/actions/runs/52498816229) completed successfully on branch `feature/aether-ai-live-twin-v1`.
- Verified CI steps: arm64-v8a llama.cpp native libraries, JNI bridge, standalone runtime AAR, and standalone debug APK all built and uploaded.
- Debug APK artifact: `aether-live-twin-android-debug-apk` (artifact ID `18133949641`; 22,793,834 bytes). APK SHA-256: `8a8a010dafea8b2d7dbd1abe91bfdb9ca9a1d0a88ec4b4b20b911289b2c25a89`.
- APK archive inspection confirms the APK contains `libaether_llama_jni.so`, `libggml-base.so`, `libggml-cpu.so`, `libggml.so`, and `libllama.so` for `arm64-v8a`.
- This confirms packaging/build only. It does not establish successful installation, model loading, Urdu quality, stable inference, or performance on the owner's phone. No model weights are bundled.
- The Android app is a single standalone Live Twin package (`com.aether.livetwin`). Face animation/lip-sync, cloned voice, and TikTok LIVE integration remain unimplemented.


## Private audio reference import (2026-12-31)
- Android app now has an `Import my existing voice audio` document-picker action, so an already-recorded owner audio file can be selected without recording it again.
- The app copies the selected audio into app-private storage, rejects empty/over-100 MiB files and recordings outside 10 seconds to 5 minutes, and makes the imported file available to the existing playback, export, and delete controls.
- This is secure local asset intake only. It does not train a voice model, synthesize the owner's voice, or provide voice cloning. No source audio is committed to Git.
