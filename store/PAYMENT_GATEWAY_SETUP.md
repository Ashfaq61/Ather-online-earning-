# AETHER Store — Payment Gateway Activation Checklist

## Current state
- The storefront catalogue is published on the working branch.
- JazzCash number and Payoneer email are manual contact/payment instructions only.
- Gumroad checkout URLs, JazzCash merchant credentials, product download assets and verified webhook delivery are not configured.
- Do not advertise automatic checkout or automatic release as active until the live tests below pass.

## Product publishing
1. Create the seven products listed in `products.json` in the AETHER Studio Gumroad account.
2. Prepare and upload the actual original product files for each listing. Do not publish placeholder/empty files.
3. Record each Gumroad product permalink and product ID in server-side configuration. Do not expose API tokens in HTML, JavaScript, Git, or public repository files.
4. Test each product with a real low-value purchase and confirm Gumroad's own receipt/download flow works.

## Gumroad verification
Gumroad Ping callbacks are not signed, so never release a file solely because a callback says a sale occurred. Configure Ping to a server endpoint, then re-fetch/verify the sale against Gumroad's authenticated API using the private access token. Check seller, product, sale ID, amount, currency, refund/dispute/chargeback state, and idempotency before marking an order paid. Gumroad's own delivery can remain the first delivery channel; any AETHER-hosted copy must be protected until verification succeeds.

## JazzCash activation
1. Complete JazzCash merchant onboarding and obtain production merchant ID, password, integrity salt/shared secret, and the correct payment mode/API documentation from JazzCash.
2. Configure sandbox credentials first. The integration must generate a unique transaction reference, calculate and verify the official HMAC-SHA256 secure hash, and match transaction reference, amount and PKR currency.
3. Treat a browser redirect as untrusted. Verify the transaction server-to-server / through the approved JazzCash status or IPN flow before changing order status.
4. Configure production credentials only after JazzCash certification/go-live approval and successful end-to-end test transactions.

## Cloudflare deployment requirements
- Keep all merchant/API secrets in Cloudflare Pages environment variables or encrypted secrets, never in repository files.
- Provision a durable order store (Cloudflare D1 or another supported database) with unique order IDs and unique provider transaction IDs.
- Store only minimal customer/order data. Do not store card numbers, CVV, OTPs or JazzCash account credentials.
- Use signed, expiring, one-time download tokens; rate-limit order lookup and download endpoints.
- Handle duplicate callbacks idempotently. Refunds, disputes and chargebacks must revoke or suspend access where the delivery model permits.
- Configure separate Preview and Production secrets and test both independently.

## Required secret names (names only; never commit values)
- `GUMROAD_ACCESS_TOKEN`
- `GUMROAD_SELLER_ID`
- `JAZZCASH_MERCHANT_ID`
- `JAZZCASH_PASSWORD`
- `JAZZCASH_INTEGRITY_SALT`

## Go-live acceptance checklist
- [ ] All seven real product files are authored, reviewed and uploaded.
- [ ] Every Gumroad listing has a working checkout URL and correct file delivery.
- [ ] Gumroad Ping is re-verified against the authenticated API; duplicate/fake/refunded/disputed events do not release files.
- [ ] JazzCash sandbox request/response hash tests pass.
- [ ] JazzCash live merchant credentials and production endpoint are approved.
- [ ] JazzCash amount/currency/reference/status are verified server-side.
- [ ] D1 order persistence, idempotency, expiring download links and access control are tested.
- [ ] Real low-value purchase and refund tests pass for both providers.
- [ ] Production deployment and domain are checked after merge.

## Important
A phone number or Payoneer email is not a merchant API credential. Never ask customers to pay an unconfirmed amount, and never accept a payment screenshot as proof of payment.
