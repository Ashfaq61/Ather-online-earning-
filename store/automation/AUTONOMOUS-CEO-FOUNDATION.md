

## Visual UI automation mode — API-free publishing path

The owner also wants a screen-driven operator that behaves like a person using the visible website/app UI. This is a separate publishing adapter and does not require social-platform publishing APIs.

### Supported interaction model
- **Android mode:** a dedicated AETHER Android companion uses Android AccessibilityService for visible UI hierarchy, tap, long-press, text entry, swipe, and scroll; MediaProjection is used only after the user grants screen-capture consent for visual screenshots. Camera access is not required.
- **Desktop/browser mode:** a controlled browser session uses visible page screenshots plus DOM/accessibility information where available, and performs ordinary click, type, scroll, and file-upload interactions.
- **Vision and reading:** OCR plus a vision model identifies page headings, labels, post composers, buttons, dialogs, selected account, and confirmation banners. Keep coordinates anchored to the latest screenshot and re-check after navigation, scrolling, resizing, or modal changes.
- **Human-like posting flow:** open the platform, confirm the intended account, open the composer, enter approved caption, attach the selected media, inspect the preview, publish, then wait for and read the visible success state. Save a screenshot/time/status record without exposing private messages or unrelated screen content.
- **Recovery:** if the UI differs from the expected screen, a login expires, a challenge appears, or the app returns an ambiguous result, stop safely and ask the owner to take over. Never repeatedly click Publish when the result is uncertain.

### Important constraints
- This avoids using the platform's publishing API, but it still uses the platform's normal website/app and is subject to that platform's terms, rate limits, anti-automation rules, and account restrictions. UI automation is not a promise that every platform permits unattended posting.
- The owner must sign in and grant Android accessibility/screen-capture permissions or authenticate the controlled browser session. Do not collect or store passwords, OTPs, recovery codes, or session cookies in AETHER.
- Do not bypass CAPTCHA, MFA, identity checks, paywalls, rate limits, or platform security controls. Pause and request manual completion when these appear.
- Keep posting conservative: one routine organic post per platform per day in the pilot, with randomized but bounded spacing; no spam, bulk cold messages, fake engagement, or repeated identical posts.
- Paid ads, spending, refunds, payout changes, security changes, and sensitive claims remain approval-gated.
- Provide a visible emergency Stop/Pause control and a full action log. The owner can revoke AccessibilityService, screen-capture, or browser-session permissions at any time.

### Revised adapter priority
1. Prefer screen-driven UI automation when the owner explicitly chooses API-free operation and the platform permits it.
2. Use official APIs only if the owner later opts in or UI automation cannot safely perform a task.
3. Never describe an API-free UI workflow as universally supported. Mark each platform as tested, unsupported, or requiring manual takeover based on a real end-to-end test.

### UI automation acceptance checks
- Read the current screen and correctly identify the target account before editing.
- Demonstrate tap, type, swipe, scroll, media attachment, preview inspection, and publish confirmation on a test/draft flow.
- Verify the post appears on the intended account before marking it published.
- Detect login expiry, MFA/CAPTCHA, unexpected dialogs, wrong account, and ambiguous publish outcomes; stop instead of guessing.
- Confirm emergency pause interrupts the next action and that logs contain only necessary metadata.
