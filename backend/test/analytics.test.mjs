import test from "node:test";
import assert from "node:assert/strict";
import {
  ACTIVITY_ACCOUNTS, MARKETPLACE_PLATFORMS, WEBSITE_KEYS,
  boundedDays, isOneOf, safeText, validAmount,
} from "../src/analytics.ts";

test("account and platform allowlists reject arbitrary values", () => {
  assert.equal(isOneOf("UPWORK", ACTIVITY_ACCOUNTS), true);
  assert.equal(isOneOf("ADMIN", ACTIVITY_ACCOUNTS), false);
  assert.equal(isOneOf("FIVERR", MARKETPLACE_PLATFORMS), true);
  assert.equal(isOneOf("MONETAG", MARKETPLACE_PLATFORMS), false);
  assert.equal(isOneOf("FLOWAI_GUIDES", WEBSITE_KEYS), true);
});

test("date window is bounded to 1..90 days", () => {
  assert.equal(boundedDays(7), 7);
  assert.equal(boundedDays(0), 30);
  assert.equal(boundedDays(999), 30);
  assert.equal(boundedDays("nope"), 30);
});

test("safeText strips control characters and truncates", () => {
  assert.equal(safeText("hello\nworld", 20), "hello world");
  assert.equal(safeText("abcdef", 3), "abc");
});

test("amount validation rejects negatives, non-finite and huge values", () => {
  assert.equal(validAmount("12.345"), 12.35);
  assert.equal(validAmount(-1), null);
  assert.equal(validAmount("NaN"), null);
  assert.equal(validAmount(1_000_000_001), null);
});
