/**
 * Pure, testable VertexBazaar API helpers for SOHAN DIAMOND STORE.
 *
 * STRICT RULES:
 * 1. Allowed endpoints ONLY:
 *    - GET  /api/v1/reseller/products
 *    - GET  /api/v1/reseller/products/{id}
 *    - POST /api/v1/reseller/player-id-check
 *    (Never order creation, never wallet endpoints.)
 * 2. NEVER reads or substitutes `reseller_price`, `wholesale_price`, `cost_price`,
 *    `dealer_price`, `buying_price`, or `agent_price`.
 * 3. NEVER assumes `price` is BDT. Converts USDT/USD -> BDT using API `usdt_rate`
 *    when present; fails closed if currency is ambiguous or `usdt_rate` is missing.
 * 4. Explicitly checks `data.ok === false` (and top-level/nested failure flags) on
 *    BIGO ID verification responses.
 */

const DEFAULT_BIGO_PRODUCT_ID = "134"; // VertexBazaar: Bigo Live#134 (14 packages)
const MIN_REASONABLE_USDT_RATE = 10;
const MAX_REASONABLE_USDT_RATE = 500;

function isAllowedVertexEndpoint(path) {
  return (
    path === "/api/v1/reseller/products" ||
    /^\/api\/v1\/reseller\/products\/[a-zA-Z0-9_-]+$/.test(path) ||
    path === "/api/v1/reseller/player-id-check"
  );
}

function isBigoProduct(product) {
  const id = String(product?.id ?? product?.product_id ?? "").trim();
  if (id === DEFAULT_BIGO_PRODUCT_ID) return true;
  const haystack = [
    product?.name,
    product?.title,
    product?.slug,
    product?.category?.name,
    product?.category_name,
    product?.game_name,
  ]
    .filter(Boolean)
    .join(" ")
    .toLowerCase();
  return haystack.includes("bigo");
}

function toPositiveFiniteNumber(val) {
  if (val === null || val === undefined || val === "") return null;
  if (typeof val === "boolean") return null;
  const num = Number(val);
  if (!Number.isFinite(num) || num <= 0) return null;
  return num;
}

function firstValidUsdtRate(objects) {
  const keys = ["usdt_rate", "usdtRate", "usd_rate", "usdt_to_bdt", "exchange_rate", "rate_bdt"];
  for (const obj of objects) {
    if (!obj || typeof obj !== "object") continue;
    for (const k of keys) {
      if (!Object.prototype.hasOwnProperty.call(obj, k)) continue;
      const n = toPositiveFiniteNumber(obj[k]);
      if (n !== null && n >= MIN_REASONABLE_USDT_RATE && n <= MAX_REASONABLE_USDT_RATE) {
        return { rate: n, key: k };
      }
    }
  }
  return null;
}

function firstExplicitCurrency(objects) {
  const keys = ["price_currency", "currency", "currency_code", "base_currency"];
  for (const obj of objects) {
    if (!obj || typeof obj !== "object") continue;
    for (const k of keys) {
      if (!Object.prototype.hasOwnProperty.call(obj, k)) continue;
      const raw = String(obj[k] || "").trim().toUpperCase();
      if (raw) return { currency: raw, key: k };
    }
    if (obj.is_usdt === true || obj.price_in_usdt === true) {
      return { currency: "USDT", key: obj.is_usdt === true ? "is_usdt" : "price_in_usdt" };
    }
    if (obj.is_bdt === true || obj.price_in_bdt === true) {
      return { currency: "BDT", key: obj.is_bdt === true ? "is_bdt" : "price_in_bdt" };
    }
  }
  return null;
}

/**
 * Strictly extracts ONLY the explicit normal customer-facing `price` field
 * and converts it into integer BDT when required.
 *
 * Returns:
 *   { ok: true, priceBdt, sourcePrice, sourceCurrency, usdtRateUsed, modeLabel }
 * or:
 *   { ok: false, reason, detail }
 */
function resolveCustomerPriceBdt(variation, contextObjects = []) {
  if (!variation || typeof variation !== "object") {
    return { ok: false, reason: "invalid_variation", detail: "Variation object missing." };
  }
  if (!Object.prototype.hasOwnProperty.call(variation, "price")) {
    return {
      ok: false,
      reason: "missing_price",
      detail: 'Normal customer-facing "price" field is absent (reseller_price is never substituted).',
    };
  }

  const rawPrice = toPositiveFiniteNumber(variation.price);
  if (rawPrice === null) {
    return {
      ok: false,
      reason: "invalid_price",
      detail: 'Normal customer-facing "price" field is not a positive number.',
    };
  }

  // Context precedence: variation -> product -> detail payload -> list payload
  const searchObjects = [variation, ...contextObjects.filter((o) => o && typeof o === "object")];
  const explicitCurrency = firstExplicitCurrency(searchObjects);
  const rateInfo = firstValidUsdtRate(searchObjects);

  const cur = explicitCurrency?.currency || "";

  if (cur === "BDT" || cur === "TAKA" || cur === "৳" || cur === "TK") {
    return {
      ok: true,
      priceBdt: Math.round(rawPrice),
      sourcePrice: rawPrice,
      sourceCurrency: "BDT",
      usdtRateUsed: null,
      modeLabel: `BDT (${explicitCurrency.key})`,
    };
  }

  if (cur === "USDT" || cur === "USD" || cur === "TETHER") {
    if (!rateInfo) {
      return {
        ok: false,
        reason: "missing_usdt_rate",
        detail: `API price currency is ${cur}, but a valid "usdt_rate" (${MIN_REASONABLE_USDT_RATE}–${MAX_REASONABLE_USDT_RATE}) was not found.`,
      };
    }
    return {
      ok: true,
      priceBdt: Math.round(rawPrice * rateInfo.rate),
      sourcePrice: rawPrice,
      sourceCurrency: cur,
      usdtRateUsed: rateInfo.rate,
      modeLabel: `${cur}->BDT @ ${rateInfo.rate} (${rateInfo.key})`,
    };
  }

  if (cur) {
    return {
      ok: false,
      reason: "unsupported_currency",
      detail: `Unsupported API currency "${cur}". Expected BDT or USDT/USD with usdt_rate.`,
    };
  }

  // No explicit currency field provided — never blindly assume BDT!
  if (rateInfo) {
    return {
      ok: true,
      priceBdt: Math.round(rawPrice * rateInfo.rate),
      sourcePrice: rawPrice,
      sourceCurrency: "USDT_INFERRED_FROM_RATE",
      usdtRateUsed: rateInfo.rate,
      modeLabel: `USDT->BDT @ ${rateInfo.rate} (via ${rateInfo.key}; no currency field)`,
    };
  }

  return {
    ok: false,
    reason: "ambiguous_currency",
    detail:
      'API response omitted both "currency" and "usdt_rate"; refusing to assume "price" is BDT.',
  };
}

function extractAvailability(variation) {
  if (typeof variation?.in_stock === "boolean") return variation.in_stock;
  if (typeof variation?.available === "boolean") return variation.available;
  if (typeof variation?.is_available === "boolean") return variation.is_available;
  if (typeof variation?.active === "boolean") return variation.active;
  const status = String(variation?.status || "").trim().toLowerCase();
  if (["out_of_stock", "unavailable", "inactive", "disabled", "sold_out"].includes(status)) {
    return false;
  }
  return true;
}

function extractDiamondQuantity(label) {
  const text = String(label || "");
  const match = text.match(/(\d[\d,]*)\s*(?:diamond|diamonds|dm|d\b)/i) || text.match(/(\d[\d,]*)/);
  if (!match) return 1;
  const qty = Number(String(match[1]).replace(/,/g, ""));
  if (!Number.isFinite(qty) || qty < 1 || qty > 10000000) return 1;
  return Math.floor(qty);
}

function extractNickname(json) {
  if (!json || typeof json !== "object") return "";
  const candidates = [
    json.data?.nickname,
    json.data?.username,
    json.data?.player_name,
    json.data?.account_name,
    json.data?.name,
    json.result?.nickname,
    json.result?.username,
    json.result?.player_name,
    json.nickname,
    json.username,
    json.player_name,
    json.account_name,
    json.name,
  ];
  const invalidLiterals = new Set([
    "null",
    "undefined",
    "n/a",
    "na",
    "none",
    "error",
    "failed",
    "invalid",
    "not found",
    "unknown",
  ]);
  for (const c of candidates) {
    const s = String(c || "").trim();
    if (s.length > 0 && s.length <= 120 && !invalidLiterals.has(s.toLowerCase())) {
      return s;
    }
  }
  return "";
}

/**
 * Evaluates POST /api/v1/reseller/player-id-check response strictly.
 * Explicitly rejects data.ok === false and nested failure flags even on HTTP 200.
 */
function evaluatePlayerIdCheckResponse(json, httpOk, httpStatus, requestedBigoId) {
  if (!httpOk || !json || typeof json !== "object") {
    const apiMsg = String(json?.message || json?.data?.message || json?.error || "").trim().slice(0, 160);
    return {
      verified: false,
      accountName: "",
      message: apiMsg || `BIGO ID verification failed (HTTP ${httpStatus}). Check ID and try again.`,
    };
  }

  const topStatus = String(json.status ?? "").trim().toLowerCase();
  const dataStatus = String(json.data?.status ?? "").trim().toLowerCase();
  const failStatuses = new Set(["error", "failed", "fail", "false", "invalid", "not_found"]);

  const explicitFail =
    json.ok === false ||
    json.success === false ||
    json.status === false ||
    json.valid === false ||
    json.data?.ok === false ||
    json.data?.success === false ||
    json.data?.status === false ||
    json.data?.valid === false ||
    json.result?.ok === false ||
    json.result?.success === false ||
    Boolean(json.error) ||
    Boolean(json.data?.error) ||
    failStatuses.has(topStatus) ||
    failStatuses.has(dataStatus);

  if (explicitFail) {
    const apiMsg = String(
      json.data?.message || json.data?.error || json.message || json.error || ""
    )
      .trim()
      .slice(0, 160);
    return {
      verified: false,
      accountName: "",
      message: apiMsg || "Invalid BIGO ID or account not found. Please verify your BIGO ID.",
    };
  }

  const nickname = extractNickname(json);
  const echoedId = String(requestedBigoId || "").trim().toLowerCase();
  if (!nickname || (echoedId && nickname.toLowerCase() === echoedId && json.data?.ok !== true && json.ok !== true)) {
    const apiMsg = String(json.data?.message || json.message || "").trim().slice(0, 160);
    return {
      verified: false,
      accountName: "",
      message: apiMsg || "Could not retrieve a verified BIGO profile nickname. Please double-check your ID.",
    };
  }

  return {
    verified: true,
    accountName: nickname,
    message: "BIGO ID verified via VertexBazaar API.",
  };
}

function unwrapArray(json) {
  if (Array.isArray(json)) return json;
  if (Array.isArray(json?.data)) return json.data;
  if (Array.isArray(json?.products)) return json.products;
  if (Array.isArray(json?.data?.products)) return json.data.products;
  if (Array.isArray(json?.data?.data)) return json.data.data;
  return [];
}

function unwrapProductObject(productPayload) {
  return (
    productPayload?.data?.product ||
    productPayload?.data ||
    productPayload?.product ||
    productPayload ||
    {}
  );
}

function unwrapVariations(productPayload) {
  const p = unwrapProductObject(productPayload);
  if (Array.isArray(p?.variations)) return p.variations;
  if (Array.isArray(p?.packages)) return p.packages;
  if (Array.isArray(p?.items)) return p.items;
  if (Array.isArray(p?.variants)) return p.variants;
  if (Array.isArray(productPayload?.variations)) return productPayload.variations;
  return [];
}

module.exports = {
  DEFAULT_BIGO_PRODUCT_ID,
  isAllowedVertexEndpoint,
  isBigoProduct,
  resolveCustomerPriceBdt,
  extractAvailability,
  extractDiamondQuantity,
  evaluatePlayerIdCheckResponse,
  unwrapArray,
  unwrapProductObject,
  unwrapVariations,
};
