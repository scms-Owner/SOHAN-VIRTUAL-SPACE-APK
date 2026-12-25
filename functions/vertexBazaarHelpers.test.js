const test = require("node:test");
const assert = require("node:assert/strict");
const {
  isAllowedVertexEndpoint,
  isBigoProduct,
  resolveCustomerPriceBdt,
  evaluatePlayerIdCheckResponse,
  extractDiamondQuantity,
} = require("./vertexBazaarHelpers");

test("allows strictly the 3 approved VertexBazaar endpoints only", () => {
  assert.equal(isAllowedVertexEndpoint("/api/v1/reseller/products"), true);
  assert.equal(isAllowedVertexEndpoint("/api/v1/reseller/products/134"), true);
  assert.equal(isAllowedVertexEndpoint("/api/v1/reseller/player-id-check"), true);
  assert.equal(isAllowedVertexEndpoint("/api/v1/reseller/orders"), false);
  assert.equal(isAllowedVertexEndpoint("/api/v1/reseller/orders/create"), false);
  assert.equal(isAllowedVertexEndpoint("/api/v1/reseller/wallet"), false);
  assert.equal(isAllowedVertexEndpoint("/api/v1/reseller/products/134/buy"), false);
});

test("recognizes Bigo Live #134 by ID or name", () => {
  assert.equal(isBigoProduct({ id: 134, name: "Live Streaming" }), true);
  assert.equal(isBigoProduct({ id: 99, name: "Bigo Live" }), true);
  assert.equal(isBigoProduct({ id: 12, name: "Free Fire" }), false);
});

test("converts explicit USDT price to BDT using API usdt_rate", () => {
  const result = resolveCustomerPriceBdt(
    { id: "v1", price: 2.0 },
    [{ currency: "USDT", usdt_rate: 126 }]
  );
  assert.equal(result.ok, true);
  assert.equal(result.priceBdt, 252);
  assert.equal(result.sourceCurrency, "USDT");
  assert.equal(result.usdtRateUsed, 126);
});

test("fails closed when currency is USDT and usdt_rate is missing", () => {
  const result = resolveCustomerPriceBdt(
    { id: "v1", price: 2.0, currency: "USDT" },
    []
  );
  assert.equal(result.ok, false);
  assert.equal(result.reason, "missing_usdt_rate");
});

test("keeps explicit BDT price unchanged even if usdt_rate is present", () => {
  const result = resolveCustomerPriceBdt(
    { id: "v1", price: 252, currency: "BDT" },
    [{ usdt_rate: 126 }]
  );
  assert.equal(result.ok, true);
  assert.equal(result.priceBdt, 252);
  assert.equal(result.sourceCurrency, "BDT");
  assert.equal(result.usdtRateUsed, null);
});

test("converts using usdt_rate when currency field is omitted", () => {
  const result = resolveCustomerPriceBdt(
    { id: "v1", price: 1.5 },
    [{ usdt_rate: 124 }]
  );
  assert.equal(result.ok, true);
  assert.equal(result.priceBdt, 186);
  assert.equal(result.usdtRateUsed, 124);
});

test("fails closed when both currency and usdt_rate are missing (never assumes BDT)", () => {
  const result = resolveCustomerPriceBdt({ id: "v1", price: 252 }, []);
  assert.equal(result.ok, false);
  assert.equal(result.reason, "ambiguous_currency");
});

test("never substitutes reseller_price when price is missing", () => {
  const result = resolveCustomerPriceBdt(
    { id: "v1", reseller_price: 210, currency: "BDT" },
    []
  );
  assert.equal(result.ok, false);
  assert.equal(result.reason, "missing_price");
});

test("explicitly rejects data.ok === false even on HTTP 200 with a name field", () => {
  const res = evaluatePlayerIdCheckResponse(
    { success: true, data: { ok: false, name: "FakeName", message: "Player not found" } },
    true,
    200,
    "123456789"
  );
  assert.equal(res.verified, false);
  assert.equal(res.accountName, "");
  assert.equal(res.message, "Player not found");
});

test("accepts valid player-id-check response with data.ok === true and nickname", () => {
  const res = evaluatePlayerIdCheckResponse(
    { data: { ok: true, nickname: "SohanHost" } },
    true,
    200,
    "123456789"
  );
  assert.equal(res.verified, true);
  assert.equal(res.accountName, "SohanHost");
});

test("rejects invalid literal nicknames like 'null' or 'not found'", () => {
  const res = evaluatePlayerIdCheckResponse(
    { data: { ok: true, nickname: "null" } },
    true,
    200,
    "123456789"
  );
  assert.equal(res.verified, false);
  assert.equal(res.accountName, "");
});

test("extracts diamond quantity from package labels", () => {
  assert.equal(extractDiamondQuantity("100 Diamonds"), 100);
  assert.equal(extractDiamondQuantity("1,500 DM"), 1500);
});
