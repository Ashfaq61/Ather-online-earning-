# AETHER AI Live Twin

Standalone TikTok LIVE companion prototype. This is deliberately separate from JARVIS-PRO.

## Current status
The browser dashboard is a rehearsal prototype. It does **not** yet generate a photorealistic talking-head clone, clone a voice, connect to TikTok LIVE, read live comments, or start a broadcast.

An Android low-memory runtime preflight scaffold now exists at `android/src/main/kotlin/com/aether/livetwin/runtime/LiveTwinRuntimePolicy.kt`. It checks currently available RAM, selects a cautious model tier, validates a model file size, and defines an inference-backend interface. It does not contain llama.cpp, download weights, or perform inference, and is not yet wired into an Android Gradle module.

## Android 4 GB RAM model strategy
- First candidate: a 360M-parameter instruction model in 4-bit GGUF for a minimal local text-reply trial.
- Second candidate: Qwen2.5-0.5B-Instruct GGUF in 4-bit quantization, only if the runtime preflight reports at least 1.2 GiB currently available RAM.
- Keep model weights outside the APK and do not auto-download on mobile data.
- Start with short prompts, a small context window, one generation at a time, and a conservative output-token limit.
- Use Android TTS voices initially; voice cloning and photorealistic face animation are not part of this low-memory model trial.
- The RAM thresholds are conservative engineering gates, not proof that a model will run smoothly. Benchmark actual peak memory, latency, heat, battery drain, and Urdu/English output before enabling it.

## Planned stages
1. Capture consented source media and validate face/audio quality.
2. Add a replaceable avatar-rendering adapter (local/open-source first).
3. Add a voice adapter with explicit speaker consent and a clear AI disclosure.
4. Add a TikTok LIVE comment ingestion adapter using supported/authorized interfaces.
5. Add moderation, host controls, and a human stop switch.
6. Test locally before any production deployment.

## Free-first constraints
- No paid APIs, subscriptions, hosting, or credits without explicit approval.
- Never store source video or voice recordings in the repository.
- Do not automate login, bypass platform restrictions, or represent the AI as a human.
- Keep broadcast start/stop under the user's control.

## Run
Open `index.html` in a modern browser. The video preview is local to the browser tab and is not uploaded anywhere.

## Native runtime build (GitHub Actions)
A manual workflow is provided at `.github/workflows/aether-live-twin-llama-android.yml`. In GitHub, open Actions → “Build Live Twin llama.cpp Android arm64” → Run workflow on branch `feature/aether-ai-live-twin-v1`. It checks out the branch, builds the standalone Android runtime library into a short-lived AAR artifact, then builds upstream llama.cpp for `arm64-v8a` using the Android NDK and uploads the native-library artifact.

Important: this workflow currently builds native llama.cpp libraries only. It does not yet create a JNI bridge, package the libraries into the AETHER APK, download model weights, or prove inference works on the handset. Those steps remain before this can be called an integrated on-device AI engine. The workflow is manual so it does not consume build minutes on every commit.

## Standalone Android runtime module (new)
- Registered `:live-twin-runtime` as an isolated Android library module at `apps/aether-live-twin/android`; it is not yet a dependency of the main AETHER app, so the existing APK behavior and signing configuration remain untouched.
- Added `ModelFileStore` for app-private GGUF storage. It accepts a stream supplied by a future Android document-picker UI, enforces the existing 550 MiB cap, validates the `.gguf` extension, and supports deleting the staged model.
- This is model-file handling only. There is still no JNI bridge, llama.cpp runtime linkage, model download, UI import flow, or actual inference. The module has not been built or device-tested.
