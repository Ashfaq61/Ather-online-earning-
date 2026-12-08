import test from "node:test";
import assert from "node:assert/strict";
import { validateProductInput, validateMarketingDraft } from "../dist/business/BusinessOperations.js";

test("product drafts require useful descriptions, safe checkout URLs and bounded prices", () => {
  assert.equal(validateProductInput({title:"Starter pack",description:"A".repeat(40),priceCents:700,currency:"USD",checkoutUrl:"https://gumroad.com/l/test"}).ok,true);
  assert.equal(validateProductInput({title:"x",description:"short",priceCents:700}).ok,false);
  assert.equal(validateProductInput({title:"Starter pack",description:"A".repeat(40),priceCents:0}).ok,false);
  assert.equal(validateProductInput({title:"Starter pack",description:"A".repeat(40),priceCents:700,checkoutUrl:"http://example.com"}).ok,false);
});

test("marketing drafts validate platform and content length", () => {
  assert.equal(validateMarketingDraft({platform:"LINKEDIN",body:"A useful update for our customers."}).ok,true);
  assert.equal(validateMarketingDraft({platform:"UNKNOWN",body:"A useful update for our customers."}).ok,false);
  assert.equal(validateMarketingDraft({platform:"X",body:"tiny"}).ok,false);
});
