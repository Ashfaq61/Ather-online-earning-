# Marketplace browser session safety

This change adds a fail-closed navigation/action policy for Upwork, Fiverr and Freelancer.

- Only HTTPS URLs on exact marketplace hosts are accepted.
- URL-embedded credentials, non-standard ports, HTTP and lookalike domains are rejected.
- Password, OTP, telephone and hidden fields are excluded from autofill.
- CAPTCHA, password and OTP barriers require manual completion by the account owner.
- Sending messages, submitting proposals, accepting contracts, changing rates/bids,
  creating/releasing milestones, withdrawal requests and account-security changes require
  separate human approval.
- Read-only inspection, job search and draft preparation do not require that approval.

## Not yet implemented

This policy is not a complete browser runtime. It does not create separate Android WebView
data-directory processes, persist marketplace sessions, or connect browser actions to the
freelance task queue. Cookies are not exported or copied to Room/cloud storage.

## Required next gates

1. Wire this policy into every WebView navigation and action dispatcher.
2. Implement one dedicated WebView process/data directory per marketplace. Each process
   must set its WebView data-directory suffix before any WebView initialization.
3. Device-test profile separation, restart persistence, logout and session expiry.
4. Verify host firewall, renderer sandbox, metadata blocking and task isolation before enabling
   remote browser workers.
