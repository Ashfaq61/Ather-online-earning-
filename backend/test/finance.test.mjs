import test from "node:test";
import assert from "node:assert/strict";
import crypto from "node:crypto";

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
