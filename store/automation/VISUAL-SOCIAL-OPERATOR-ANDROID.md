# AETHER Visual Social Operator — Android UI automation specification

## Goal
Operate supported social apps through the Android user interface using visual understanding and accessibility gestures, rather than platform publishing APIs. This is a device-side automation mode, not a claim that all apps permit automation or that it works while the device is offline/locked.

## Required Android capabilities
- Android AccessibilityService with only the minimum necessary capabilities to inspect the active app's accessible UI tree and perform user-interface actions (tap, scroll, set text, back, gesture where permitted).
- MediaProjection screen capture only after the Android system consent dialog; capture frames locally and release the projection when the session ends.
- On-device OCR / UI text extraction plus vision model interpretation for screenshots where accessibility labels are absent.
- Foreground service with persistent notification while a user-authorized automation session is active. Respect Android background execution limits, battery restrictions, screen lock, and secure-window protections.
- Explicit setup guide explaining Android Settings > Accessibility > AETHER Visual Operator and the separate screen-capture consent prompt. Never silently enable these permissions.

## Task flow
1. User enables the service and starts an automation session.
2. Agent checks the foreground package/app, reads visible UI text and accessibility nodes, and classifies the current screen.
3. Agent plans one small action (tap, scroll, swipe, type, navigate back), executes it, then re-captures/re-reads the screen.
4. Validate each state transition. If the screen differs from expectation, stop, recover safely, and report rather than blindly repeating taps.
5. For a post: choose the user-selected account, open composer, select approved media from the app's media picker, enter generated caption/hashtags, inspect preview, submit, then verify the resulting post appears in the profile/feed. Record evidence such as timestamp and visible post URL/ID if the app exposes it.
6. If a CAPTCHA, login challenge, 2FA, policy warning, unexpected dialog, account switch, payment prompt, or permission prompt appears, stop and ask the owner to handle it. Do not bypass CAPTCHA or security checks.
7. Maintain an action audit log with app package, timestamps, high-level action, result, and error. Avoid retaining screenshots or message contents unless necessary and explicitly configured.

## Autonomous publishing policy
- After one-time owner setup and account login, routine unpaid posts from the approved AETHER product catalogue may be published without per-post confirmation.
- Initial safety cap: one routine post per selected account per day. Owner can pause automation at any time.
- Never automate paid boosts, purchases, subscriptions, refunds, payout changes, or account/security settings.
- No unsolicited bulk DMs, scraping, fake engagement, auto-follow/like/comment campaigns, or deceptive activity.
- Never publish unverified claims, fake reviews, guaranteed earnings, or third-party copyrighted material without rights.
- Do not publish private customer data, credentials, phone numbers, order details, or personal messages.
- If content is outside the approved catalogue/brand policy or the agent is uncertain, save as draft and notify the owner.
- Respect each platform's terms, rate limits, anti-spam controls, and UI restrictions. UI automation is not a way to evade platform policies.

## Architecture
- Android app module: VisualOperatorAccessibilityService, ScreenCaptureManager, OcrPipeline, ScreenStateClassifier, ActionPlanner, GestureExecutor, PostWorkflow, SafetyGuard, AuditRepository.
- Keep AI provider keys in encrypted Android Keystore-backed storage; never hardcode secrets. Prefer on-device OCR and only send a screenshot to a remote vision model if the owner has explicitly enabled that provider and understands what screen data may be transmitted.
- Add per-app workflow adapters because Instagram, Facebook, TikTok, YouTube, and LinkedIn UI layouts differ and change frequently.
- Use bounded retries, screen-state checks, action timeouts, duplicate-post detection, and a global emergency stop.
- Keep existing static Pages storefront and Gumroad links unchanged. This Android visual operator is a separate client capability; Cloudflare Worker may provide content queue/reporting but is not required for UI taps.

## Privacy and security
- Never capture password managers, banking/payment screens, OTPs, private chats, or other sensitive screens. Pause when these are foregrounded.
- Do not store passwords or session cookies. The user logs into social apps themselves.
- Screen capture and accessibility are highly privileged Android permissions; explain scope clearly and offer an immediate stop/revoke path.
- Respect Android secure-window flags: do not attempt to bypass protected content or capture blocked screens.
- Do not use hidden APIs, root exploits, accessibility overlays that mislead users, or stealth operation.

## Test and acceptance criteria
- Unit tests for screen-state transitions, duplicate prevention, policy guardrails, and pause/stop behavior.
- Instrumented tests using a dedicated test app with labelled controls for tap, swipe, scroll, and text entry.
- Manual tests on each supported social app version and Android version. A successful test requires a post to appear in the intended account and a verified UI confirmation; simulated screens do not count.
- Demonstrate safe stop on CAPTCHA, login challenge, account switch, payment screen, unknown UI, network error, and app update.
- No production rollout until user-visible permission onboarding, audit log, daily cap, and emergency stop are implemented.

## Current implementation status
This document is a specification only. It does not add an Android application, enable accessibility, capture screens, or publish posts. The repository must be checked for an Android app module before implementation. API-free UI interaction is subject to platform terms and may be fragile when app screens change.
