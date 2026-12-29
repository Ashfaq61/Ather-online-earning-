# AETHER AI Live Twin — implementation status

This is a standalone project under `apps/aether-live-twin/`, separate from JARVIS-PRO.

## Working in this prototype
- Responsive setup dashboard.
- Local video preview using a browser object URL; the file is not uploaded.
- Local microphone recorder for a consented voice sample, with playback, download, and discard; it displays elapsed time and stops automatically at five minutes. Browser-supported WebM/MP4 recording formats are selected where available; audio is not uploaded.
- Recorder requests echo cancellation, noise suppression, and automatic gain control where supported.
- Rehearsal language selector includes Urdu, English, Hindi, Arabic, Punjabi, Bangla, Turkish, French, German, Spanish, Chinese, Japanese, and Indonesian; actual voice availability depends on the device.
- Browser text-to-speech using voices installed on the device (not a cloned voice).
- Optional browser speech recognition where the browser supports it.
- Comment rehearsal with deterministic sample replies, explicit approve/reject controls for drafts, and a basic local safety hold for selected abusive/sensitive phrases (not comprehensive moderation).
- Editable AI-host opening/disclosure script for rehearsal.
- Emergency Stop cancels speech, stops microphone recognition/recording where active, and disables speaking controls until the page is reloaded.
- Disabled LIVE controls until an authorized integration is implemented.

## Not implemented yet
- Photorealistic face recreation, facial animation, or lip-sync.
- A voice model trained on the owner's recording.
- An AI/LLM response backend.
- TikTok LIVE authentication, comment ingestion, or broadcasting.
- APK packaging or production deployment.

## Run locally
Open `index.html` in a modern browser. Microphone access and speech recognition generally require HTTPS or localhost and explicit browser permission. If speech recognition is unavailable, use the comment text box. On Android, behavior depends on the browser and installed speech services.

## Next engineering steps
1. Owner records and downloads a clean 2–5 minute voice sample using the in-app local recorder; keep it out of Git. The recorder now shows elapsed time and caps a session at five minutes.
2. Evaluate a local/open-source TTS and voice-conversion stack on suitable hardware before selecting a model.
3. Evaluate a photorealistic lip-sync renderer and its compute requirements.
4. Add a server-side adapter only after choosing a free/local runtime and confirming device/hosting capacity.
5. Integrate TikTok LIVE only through an authorized supported interface; do not automate credential/session-cookie extraction or bypass platform controls.
6. Expand moderation, add rate limits and a reliable human takeover path before any public broadcast. The prototype now has an editable disclosure script and a local emergency stop, but neither is a production broadcast safeguard.

## Cost policy
No paid APIs, subscriptions, hosted inference, or credits are configured. Ask the owner before introducing any cost.
