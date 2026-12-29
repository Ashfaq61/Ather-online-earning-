# AETHER AI Live Twin

Standalone TikTok LIVE companion prototype. This is deliberately separate from JARVIS-PRO.

## Current status
This commit creates the responsive setup dashboard only. It does **not** yet generate a photorealistic talking-head clone, clone a voice, connect to TikTok LIVE, read live comments, or start a broadcast.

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
