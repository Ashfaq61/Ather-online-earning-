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
- Comment rehearsal with language-specific canned replies for the 13 rehearsal languages, explicit approve/reject controls, a basic local safety hold for selected phrases, and a simple local rate limit (not comprehensive moderation).
- Editable AI-host opening/disclosure script for rehearsal.
- Emergency Stop cancels speech, stops microphone recognition/recording where active, and disables speaking/reply controls until the page is reloaded.
- Disabled LIVE controls until an authorized integration is implemented.

## Not implemented yet
- Photorealistic face recreation, facial animation, or lip-sync.
- A voice model trained on the owner's recording.
- An AI/LLM response backend.
- TikTok LIVE authentication, comment ingestion, or broadcasting.
- APK packaging or production deployment.

## Run locally
Open `index.html` in a modern browser. Microphone access and speech recognition generally require HTTPS or localhost and explicit browser permission. If speech recognition is unavailable, use the comment text box. On Android, behavior depends on the browser and installed speech services.

## Remaining work that cannot be completed from this browser-only prototype alone
1. Owner must record and download a clean 2–5 minute voice sample. It has not been supplied to this project; do not commit it to Git.
2. A voice-clone model requires a compatible local computer/runtime or an approved inference host. No trained voice model exists yet.
3. A photorealistic face twin and lip-sync require an avatar/video model and suitable compute; no face model has been created.
4. A real AI reply engine needs a chosen local model/runtime and hardware budget. Current replies are canned templates only.
5. TikTok LIVE comment ingestion and broadcast require an authorized supported interface and access approval. No login automation or session-cookie extraction is used.
6. Moderation, stream-level human takeover, and emergency-stop integration must be tested in a real broadcast environment. Current safety controls are prototype-only.

## Cost policy
No paid APIs, subscriptions, hosted inference, or credits are configured. Ask the owner before introducing any cost.
