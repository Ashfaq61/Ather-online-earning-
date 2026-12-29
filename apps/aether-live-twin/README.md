# AETHER AI Live Twin

Standalone Android companion prototype. This project is deliberately separate from JARVIS-PRO and the main AETHER application.

## Current implementation

- Browser rehearsal dashboard: local video/camera preview, device speech recognition/TTS, voice sample recording, draft replies, disclosure, moderation rehearsal, and emergency stop.
- Android runtime library: low-memory RAM preflight, private GGUF import/store (550 MiB maximum), and a JNI adapter for llama.cpp.
- Standalone Android app: import a user-selected GGUF model, assess available RAM, load the local model, draft short replies, use Android system TTS, accept speech-to-text from the installed recognizer, preview a user-selected reference video, and stop speech/generation.
- Voice sample can be replayed and explicitly exported to a user-selected file location; it is not uploaded or trained automatically.
- Native runtime build: GitHub Actions compiles llama.cpp and the JNI bridge for arm64-v8a, packages native libraries in the runtime AAR, and builds a separate debug APK.

## Important feature boundaries

This is **not yet a complete digital face/voice clone or TikTok LIVE broadcaster**.

- The Android speech output is the device's system TTS voice, not a cloned voice.
- The selected video is a reference preview only; there is no generated talking-head avatar or lip-sync.
- The local model produces text drafts. It is not connected to TikTok comments or LIVE broadcast controls.
- Speech recognition availability and Urdu language quality depend on the installed Android recognition service.
- A successful CI build does not prove that a GGUF model runs smoothly on a specific handset. Actual 4 GB device testing is required for memory, heat, battery, latency, and Urdu/English quality.
- Use only a model whose license permits your intended use. Model weights are selected/imported by the user and are not bundled in the APK.

## Android 4 GB strategy

- First test a small 360M-parameter 4-bit GGUF model.
- Allow a cautious 0.5B 4-bit trial only when available RAM is at least 1.2 GiB.
- Model weights stay outside the APK in app-private storage; no automatic download or broad storage permission.
- Use short prompts, one request at a time, two CPU threads, and conservative output limits.
- The 550 MiB model-file cap is a safety limit, not a guarantee that every model below that size fits in memory.

## Free-first and safety constraints

- No paid APIs, subscriptions, hosting, or credits without explicit approval.
- Never store source video or voice recordings in the repository.
- Never extract TikTok passwords/session cookies, bypass access controls, or evade platform restrictions.
- Clearly disclose that viewers are interacting with an AI digital twin.
- Keep broadcast start/stop and consequential replies under the user's control.

## Build

GitHub Actions workflow: `.github/workflows/aether-live-twin-llama-android.yml`

Branch: `feature/aether-ai-live-twin-v1`

The workflow builds:
1. llama.cpp shared libraries for `arm64-v8a`
2. The JNI inference bridge
3. The standalone runtime AAR with native libraries
4. A separate debug APK for the Live Twin app

Artifacts are temporary GitHub Actions artifacts and expire after seven days. They are not signed with or distributed as the main AETHER app; the main app's package/signing identity remains untouched.

## Browser rehearsal

Open `index.html` in a modern browser. Local media remains in the browser session and is not uploaded by the prototype.


## Latest verified build (2026-12-29)

The manual GitHub Actions run [52498816229](https://github.com/Ashfaq61/Ather-online-earning-/actions/runs/52498816229) completed successfully. It built the arm64-v8a llama.cpp libraries, JNI bridge, runtime AAR, and standalone Android debug APK. The APK is available as the workflow artifact `aether-live-twin-android-debug-apk` (artifact ID `18133949641`; expires after seven days). This is a CI build verification only; installation and runtime performance on the target 4 GB phone still need to be tested.

The APK contains the arm64 native JNI/llama.cpp libraries, but no GGUF model weights. It is not yet a face/voice clone and does not connect to TikTok LIVE. Do not treat the debug build as a production release.
