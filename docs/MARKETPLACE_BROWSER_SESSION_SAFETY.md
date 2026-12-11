# Marketplace browser session safety

This change adds a fail-closed navigation/action policy for Upwork, Fiverr and Freelancer.

- WebView navigation accepts HTTPS only; URL-embedded credentials and non-standard ports are rejected.
- Marketplace hosts are matched exactly by the action guard; redirects are checked before navigation.
- Other HTTPS sites remain available for the general-purpose browser.
- Password, OTP, telephone and hidden fields are excluded from autofill.
- Marketplace submit/send/contract/bid/withdrawal-style button clicks are blocked pending an approval UI.
- CAPTCHA, password and OTP barriers require manual completion by the account owner.
- Sending messages, submitting proposals, accepting contracts, changing rates/bids,
  creating/releasing milestones, withdrawal requests and account-security changes require
  separate human approval.
- Read-only inspection, job search and draft preparation do not require that approval.

## Browser profile implementation boundary

- Fiverr and Freelancer now open in separate Android processes with separate WebView data-directory
  suffixes on Android 9+. Their WebView cookies are flushed locally on pause/destroy and are never
  copied into Room or sent to the backend.
- Upwork now has a dedicated marketplace activity in the existing main WebView process. This
  intentionally reuses the main WebView cookie store to avoid silently discarding the current
  user-reported Upwork login; it is not isolated from other general-browser tabs.
- Each marketplace browser exposes a read-only page inspection action that displays visible DOM text
  and detected login/CAPTCHA barriers. This is inspection only; it does not queue or execute freelance work.
- The new Fiverr/Freelancer profile login and restart persistence still require on-device testing.
  No credentials are auto-filled; the account owner signs in manually.
- The AccessibilityService now blocks high-impact action labels (submit/send/accept/hire/bid/withdraw)
  and refuses autofill into password, phone, OTP and verification-code fields.
- A dedicated human-approval UI and connection from browser actions to the freelance task queue
  are not implemented yet.

## Required next gates

1. Device-test Fiverr/Freelancer profile separation, restart persistence, logout and session expiry.
2. Add an explicit approval UI and connect browser tasks to the freelance task queue.
3. If needed, design an opt-in Upwork profile migration that preserves the existing session only through a user-approved platform sign-in; never copy cookies between profiles.
4. Verify host firewall, renderer sandbox, metadata blocking and task isolation before enabling
   remote browser workers.
