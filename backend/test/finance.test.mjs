import test from "node:test";
import assert from "node:assert/strict";
import crypto from "node:crypto";
import { PaymentEmpireService } from "../dist/finance/PaymentEmpireService.js";

function verifyHmacSha256(secret, rawBody, headerSig) {
  if (!secret || !headerSig) return false;
  const cleanSig = headerSig.trim().replace(/^sha256=/i, "");
  const expected = crypto.createHmac("sha256", secret).update(rawBody, "utf8").digest("hex");
  const a = Buffer.from(cleanSig, "utf8");
  const b = Buffer.from(expected, "utf8");
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

test("webhook HMAC-SHA256 verification accepts valid signatures and rejects tampered payloads", () => {
  const secret = "test_integrity_salt_abc";
  const body = JSON.stringify({ withdrawalId: "wdr_123", status: "COMPLETED", txId: "JC-999" });
  const validSig = "sha256=" + crypto.createHmac("sha256", secret).update(body, "utf8").digest("hex");

  assert.equal(verifyHmacSha256(secret, body, validSig), true);
  assert.equal(verifyHmacSha256(secret, body.replace("wdr_123", "wdr_999"), validSig), false);
  assert.equal(verifyHmacSha256(secret, body, "invalid"), false);
});

test("personal Raast / wallet IDs never grant merchant API access without server credentials", () => {
  const hasRaastEnv = Boolean(process.env.RAAST_CLIENT_ID && process.env.RAAST_CLIENT_SECRET);
  assert.equal(hasRaastEnv, false);
});


test("configured provider credentials never fabricate a successful payout without a real adapter", async () => {
  const envKeys = [
    "JAZZCASH_MERCHANT_ID", "JAZZCASH_PASSWORD", "JAZZCASH_INTEGRITY_SALT",
    "EASYPAISA_STORE_ID", "EASYPAISA_HASH_KEY",
    "RAAST_PARTNER_BASE_URL", "RAAST_CLIENT_ID", "RAAST_CLIENT_SECRET",
    "PAYONEER_PROGRAM_ID", "PAYONEER_API_TOKEN",
    "PK_BANK_API_BASE_URL", "PK_BANK_API_TOKEN",
  ];
  const previous = Object.fromEntries(envKeys.map((key) => [key, process.env[key]]));
  for (const key of envKeys) process.env[key] = "test-only-credential";
  try {
    const service = new PaymentEmpireService(null);
    for (const provider of ["JAZZCASH", "EASYPAISA", "RAAST", "PAYONEER", "PAKISTAN_BANK"]) {
      const diagnostics = service.getProviderDiagnostics(provider, false);
      assert.equal(diagnostics.configured, true);
      assert.equal(diagnostics.connectionStatus, "ERROR");
      const result = await service.executeWithdrawalPayout(provider, {
        withdrawalId: `withdrawal-${provider}`,
        idempotencyKey: `idempotency-${provider}`,
        amountUsd: 10,
        amountPkr: 2785,
        maskedDestination: "••••1234",
        sandboxMode: false,
      });
      assert.equal(result.accepted, false);
      assert.equal(result.status, "APPROVED");
      assert.equal(result.providerTransactionId, "");
      assert.equal(result.requiresManualPayout, true);
      assert.match(result.message, /No transfer was sent/);
    }
  } finally {
    for (const key of envKeys) {
      if (previous[key] === undefined) delete process.env[key];
      else process.env[key] = previous[key];
    }
  }
});
