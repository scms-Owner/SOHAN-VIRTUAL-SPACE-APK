/**
 * SOHAN DIAMOND STORE — Trusted Firebase Cloud Functions (Gen 2)
 * VertexBazaar API Integration (Read-Only Catalog & Player Verification)
 *
 * STRICT API RESTRICTIONS:
 * Uses ONLY these 3 endpoints on https://vertexbazaar.com with X-Api-Key header:
 *   1. GET  /api/v1/reseller/products
 *   2. GET  /api/v1/reseller/products/{id}
 *   3. POST /api/v1/reseller/player-id-check
 *
 * NEVER calls any order creation endpoint or wallet endpoint.
 * NEVER purchases diamonds automatically or deducts reseller wallet funds.
 * NEVER reads, stores, logs, or displays `reseller_price`.
 * Reads ONLY the explicit normal customer-facing `price` field.
 *
 * Secret Manager Requirement:
 *   firebase functions:secrets:set VERTEXBAZAAR_API_KEY
 */

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");

const OWNER_EMAIL = "singer.sohanbd@gmail.com";
const DATABASE_ID = "ai-studio-android-sohanspa-8926832b-98e9-45cb-9f1f-b015db83f3f0";
const REGION = "asia-south1";
const VERTEXBAZAAR_BASE_URL = "https://vertexbazaar.com";
const DEFAULT_BIGO_PRODUCT_ID = "134"; // VertexBazaar: Bigo Live#134 (14 packages)
const VERIFICATION_TTL_MS = 30 * 60 * 1000; // 30 minutes
const ALLOWED_PAYMENT_METHODS = new Set(["BKASH", "NAGAD", "ROCKET"]);

const VERTEXBAZAAR_API_KEY = defineSecret("VERTEXBAZAAR_API_KEY");

initializeApp();
const db = getFirestore(DATABASE_ID);

async function assertAdmin(auth) {
  if (!auth || !auth.uid) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const email = (auth.token?.email || "").toLowerCase();
  const isOwner = email === OWNER_EMAIL && auth.token?.email_verified === true;
  if (isOwner) return;

  const adminDoc = await db.collection("admin_users").doc(auth.uid).get();
  if (!adminDoc.exists || adminDoc.data()?.active !== true) {
    throw new HttpsError("permission-denied", "Owner or admin access required.");
  }
}

function getApiKey() {
  return String(VERTEXBAZAAR_API_KEY.value() || "").trim();
}

function safeDocId(raw) {
  return String(raw || "")
    .toLowerCase()
    .replace(/[^a-z0-9_-]/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 80) || "pkg";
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

/**
 * STRICT PRICE RULE:
 * Reads ONLY the explicit normal customer-facing `price` field.
 * NEVER reads `reseller_price`, `wholesale_price`, `cost_price`, or `dealer_price`.
 * Returns null if normal customer-facing `price` is missing or invalid.
 */
function extractStrictCustomerPrice(obj) {
  if (!obj || typeof obj !== "object") return null;
  if (!Object.prototype.hasOwnProperty.call(obj, "price")) return null;
  const raw = obj.price;
  if (raw === null || raw === undefined || raw === "") return null;
  const num = Number(raw);
  if (!Number.isFinite(num) || num <= 0) return null;
  return Math.round(num);
}

function extractAvailability(variation) {
  if (typeof variation?.in_stock === "boolean") return variation.in_stock;
  if (typeof variation?.available === "boolean") return variation.available;
  if (typeof variation?.is_available === "boolean") return variation.is_available;
  if (typeof variation?.active === "boolean") return variation.active;
  const status = String(variation?.status || "").trim().toLowerCase();
  if (status === "out_of_stock" || status === "unavailable" || status === "inactive" || status === "disabled") {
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

function unwrapArray(json) {
  if (Array.isArray(json)) return json;
  if (Array.isArray(json?.data)) return json.data;
  if (Array.isArray(json?.products)) return json.products;
  if (Array.isArray(json?.data?.products)) return json.data.products;
  if (Array.isArray(json?.data?.data)) return json.data.data;
  return [];
}

function unwrapVariations(productPayload) {
  const p = productPayload?.data?.product || productPayload?.data || productPayload?.product || productPayload;
  if (Array.isArray(p?.variations)) return p.variations;
  if (Array.isArray(p?.packages)) return p.packages;
  if (Array.isArray(p?.items)) return p.items;
  if (Array.isArray(p?.variants)) return p.variants;
  if (Array.isArray(productPayload?.variations)) return productPayload.variations;
  return [];
}

async function vertexFetch(path, options, apiKey) {
  // Strictly enforce base URL and allowed endpoints only (no order/wallet endpoints).
  const allowed =
    path === "/api/v1/reseller/products" ||
    /^\/api\/v1\/reseller\/products\/[a-zA-Z0-9_-]+$/.test(path) ||
    path === "/api/v1/reseller/player-id-check";
  if (!allowed) {
    throw new Error("Blocked disallowed VertexBazaar endpoint.");
  }

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 12000);
  try {
    const res = await fetch(`${VERTEXBAZAAR_BASE_URL}${path}`, {
      ...options,
      signal: controller.signal,
      headers: {
        "X-Api-Key": apiKey,
        Accept: "application/json",
        "Content-Type": "application/json",
        ...(options?.headers || {}),
      },
    });
    const text = await res.text();
    let json = null;
    try {
      json = text ? JSON.parse(text) : {};
    } catch {
      json = null;
    }
    return { ok: res.ok, status: res.status, json };
  } finally {
    clearTimeout(timer);
  }
}

function extractNickname(json) {
  if (!json || typeof json !== "object") return "";
  const candidates = [
    json.nickname,
    json.username,
    json.player_name,
    json.account_name,
    json.name,
    json.data?.nickname,
    json.data?.username,
    json.data?.player_name,
    json.data?.account_name,
    json.data?.name,
    json.result?.nickname,
    json.result?.username,
    json.result?.player_name,
  ];
  for (const c of candidates) {
    const s = String(c || "").trim();
    if (s.length > 0 && s.length <= 120) return s;
  }
  return "";
}

/**
 * Endpoint 3: POST /api/v1/reseller/player-id-check
 * Verifies a BIGO ID and returns the actual profile nickname from VertexBazaar.
 * Saves a short-lived server-issued proof in `bigo_verifications/{uid}`.
 */
exports.verifyBigoAccount = onCall(
  { region: REGION, secrets: [VERTEXBAZAAR_API_KEY] },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "Please sign in with Google first.");
    }
    const uid = request.auth.uid;
    const bigoId = String(request.data?.bigoId || "").trim();
    const productId = String(request.data?.productId || DEFAULT_BIGO_PRODUCT_ID).trim().slice(0, 80) || DEFAULT_BIGO_PRODUCT_ID;

    if (bigoId.length < 2 || bigoId.length > 64 || !/^[a-zA-Z0-9._-]+$/.test(bigoId)) {
      throw new HttpsError("invalid-argument", "Enter a valid BIGO ID (2–64 alphanumeric characters).");
    }

    const apiKey = getApiKey();
    if (!apiKey) {
      return {
        configured: false,
        verified: false,
        bigoId,
        accountName: "",
        message: "VERTEXBAZAAR_API_KEY is not configured in Firebase Secret Manager yet.",
      };
    }

    const payload = { player_id: bigoId };
    if (productId) payload.product_id = productId;

    let apiRes;
    try {
      apiRes = await vertexFetch(
        "/api/v1/reseller/player-id-check",
        {
          method: "POST",
          body: JSON.stringify(payload),
        },
        apiKey
      );
    } catch {
      return {
        configured: true,
        verified: false,
        bigoId,
        accountName: "",
        message: "Unable to reach VertexBazaar verification service right now. Please try again.",
      };
    }

    if (!apiRes.ok || !apiRes.json) {
      const apiMsg = String(apiRes.json?.message || apiRes.json?.error || "").trim().slice(0, 160);
      return {
        configured: true,
        verified: false,
        bigoId,
        accountName: "",
        message: apiMsg || `BIGO ID verification failed (HTTP ${apiRes.status}). Check ID and try again.`,
      };
    }

    const explicitFail =
      apiRes.json.success === false ||
      apiRes.json.status === false ||
      apiRes.json.valid === false ||
      Boolean(apiRes.json.error);

    const nickname = extractNickname(apiRes.json);
    if (explicitFail || !nickname) {
      const apiMsg = String(apiRes.json?.message || "").trim().slice(0, 160);
      return {
        configured: true,
        verified: false,
        bigoId,
        accountName: "",
        message: apiMsg || "Could not verify this BIGO ID. Please double-check your ID and retry.",
      };
    }

    const expiresAt = Timestamp.fromMillis(Date.now() + VERIFICATION_TTL_MS);
    await db.collection("bigo_verifications").doc(uid).set({
      userId: uid,
      bigoId,
      nickname,
      productId,
      verifiedAt: FieldValue.serverTimestamp(),
      expiresAt,
    });

    return {
      configured: true,
      verified: true,
      bigoId,
      accountName: nickname,
      message: "BIGO ID verified via VertexBazaar API.",
    };
  }
);

/**
 * Trusted server-side manual order creation.
 * IMPORTANT: Does NOT call VertexBazaar order creation or wallet endpoints!
 * Enforces that BIGO ID was verified by `verifyBigoAccount` within the last 30 minutes
 * and snapshots the authoritative package price + margin immutably into Firestore.
 */
exports.createVerifiedDiamondOrder = onCall(
  { region: REGION },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "Please sign in with Google first.");
    }
    const uid = request.auth.uid;
    const data = request.data || {};
    const packageId = String(data.packageId || "").trim();
    const bigoId = String(data.bigoId || "").trim();
    const paymentMethod = String(data.paymentMethod || "").trim().toUpperCase();
    const submitPaymentNow = data.submitPaymentNow === true;
    const transactionId = String(data.transactionId || "").trim().toUpperCase();
    const senderNumber = String(data.senderNumber || "").trim();
    const paidAmountBdt = Math.round(Number(data.paidAmountBdt || 0));

    if (!packageId || !/^[a-zA-Z0-9_-]{1,128}$/.test(packageId)) {
      throw new HttpsError("invalid-argument", "Select a valid diamond package.");
    }
    if (bigoId.length < 2 || bigoId.length > 64 || !/^[a-zA-Z0-9._-]+$/.test(bigoId)) {
      throw new HttpsError("invalid-argument", "Enter a valid BIGO ID.");
    }
    if (!ALLOWED_PAYMENT_METHODS.has(paymentMethod)) {
      throw new HttpsError("invalid-argument", "Select bKash, Nagad, or Rocket.");
    }
    if (submitPaymentNow) {
      if (transactionId.length < 4 || transactionId.length > 64) {
        throw new HttpsError("invalid-argument", "Transaction ID must be 4–64 characters.");
      }
      if (senderNumber.length < 6 || senderNumber.length > 20) {
        throw new HttpsError("invalid-argument", "Sender number must be 6–20 digits.");
      }
      if (!Number.isFinite(paidAmountBdt) || paidAmountBdt < 1 || paidAmountBdt > 10000000) {
        throw new HttpsError("invalid-argument", "Paid amount must be greater than 0.");
      }
    }

    // 1. Check user is not suspended
    const userSnap = await db.collection("users").doc(uid).get();
    if (!userSnap.exists) {
      throw new HttpsError("failed-precondition", "Complete registration before placing an order.");
    }
    const userData = userSnap.data() || {};
    if (userData.status === "SUSPENDED") {
      throw new HttpsError("permission-denied", "Your account is currently suspended.");
    }

    // 2. Verify server-issued BIGO ID verification proof
    const proofSnap = await db.collection("bigo_verifications").doc(uid).get();
    if (!proofSnap.exists) {
      throw new HttpsError("failed-precondition", "Verify your BIGO ID first before placing an order.");
    }
    const proof = proofSnap.data() || {};
    const expiresMs = proof.expiresAt?.toMillis?.() || 0;
    const verifiedNickname = String(proof.nickname || "").trim();
    if (proof.bigoId !== bigoId || !verifiedNickname || expiresMs < Date.now()) {
      throw new HttpsError("failed-precondition", "BIGO ID verification expired or does not match. Please verify again.");
    }

    // 3. Read authoritative package & global margin snapshot from Firestore
    const [pkgSnap, settingsSnap] = await Promise.all([
      db.collection("diamond_packages").doc(packageId).get(),
      db.collection("app_settings").doc("global").get(),
    ]);
    if (!pkgSnap.exists) {
      throw new HttpsError("not-found", "Selected package no longer exists.");
    }
    const pkg = pkgSnap.data() || {};
    if (pkg.active !== true || pkg.inStock === false) {
      throw new HttpsError("failed-precondition", "Selected package is currently unavailable.");
    }

    const globalMarginBdt = Math.max(0, Math.round(Number(settingsSnap.data()?.globalMarginBdt || 0)));
    const baseCustomerPriceBdt = Math.max(0, Math.round(Number(pkg.botxCustomerPriceBdt || 0)));
    const marginBdt = pkg.useIndividualMargin
      ? Math.max(0, Math.round(Number(pkg.individualMarginBdt || 0)))
      : globalMarginBdt;
    const finalPriceBdt = baseCustomerPriceBdt + marginBdt;
    if (finalPriceBdt < 1) {
      throw new HttpsError("failed-precondition", "Package price is not configured yet.");
    }

    // 4. Write immutable manual order snapshot (never calls VertexBazaar order API)
    const orderRef = db.collection("diamond_orders").doc();
    await orderRef.set({
      userId: uid,
      userName: String(userData.fullName || userData.email || "Member").slice(0, 80),
      userEmail: String(userData.email || request.auth.token?.email || "").slice(0, 120),
      packageId,
      packageName: String(pkg.name || `${pkg.diamondQuantity} Diamonds`).slice(0, 80),
      diamondQuantity: Math.max(1, Math.round(Number(pkg.diamondQuantity || 1))),
      baseCustomerPriceBdt,
      marginBdt,
      finalPriceBdt,
      bigoId,
      bigoAccountName: verifiedNickname.slice(0, 120),
      bigoVerificationStatus: "VERIFIED",
      paymentMethod,
      transactionId: submitPaymentNow ? transactionId : "",
      senderNumber: submitPaymentNow ? senderNumber : String(userData.mobileNumber || "").slice(0, 20),
      paidAmountBdt: submitPaymentNow ? paidAmountBdt : 0,
      status: submitPaymentNow ? "PAYMENT_SUBMITTED" : "PENDING_PAYMENT",
      adminNote: "",
      rejectionReason: "",
      reviewedBy: "",
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    return {
      orderId: orderRef.id,
      status: submitPaymentNow ? "PAYMENT_SUBMITTED" : "PENDING_PAYMENT",
      finalPriceBdt,
      bigoAccountName: verifiedNickname,
    };
  }
);

/**
 * Endpoints 1 & 2:
 *   GET /api/v1/reseller/products
 *   GET /api/v1/reseller/products/{id}
 * Syncs ONLY normal customer-facing `price` field. Never uses `reseller_price`.
 * Never modifies existing orders in `diamond_orders`.
 */
async function runPriceSync() {
  const settingsRef = db.collection("app_settings").doc("global");
  const apiKey = getApiKey();

  if (!apiKey) {
    await settingsRef.set(
      {
        botxApiConfigured: false,
        botxLastSyncStatus: "VERTEXBAZAAR_API_KEY missing in Secret Manager.",
        botxPriceModeNote: "VertexBazaar customer 'price' field only (never reseller_price)",
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    return {
      configured: false,
      synced: false,
      updatedCount: 0,
      importedCount: 0,
      message: "VERTEXBAZAAR_API_KEY is not configured in Firebase Secret Manager yet.",
    };
  }

  let listRes;
  try {
    listRes = await vertexFetch("/api/v1/reseller/products", { method: "GET" }, apiKey);
  } catch {
    const msg = "Unable to reach VertexBazaar products API. Check network or IP whitelist.";
    await settingsRef.set({ botxApiConfigured: true, botxLastSyncStatus: msg, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    return { configured: true, synced: false, updatedCount: 0, importedCount: 0, message: msg };
  }

  if (!listRes.ok || !listRes.json) {
    const msg = `VertexBazaar products API failed (HTTP ${listRes.status}). Verify API key & IP whitelist.`;
    await settingsRef.set({ botxApiConfigured: true, botxLastSyncStatus: msg, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    return { configured: true, synced: false, updatedCount: 0, importedCount: 0, message: msg };
  }

  const allProducts = unwrapArray(listRes.json);
  let bigoProducts = allProducts.filter(isBigoProduct);
  if (bigoProducts.length === 0) {
    // Fallback directly to known BIGO Live product ID #134 if list endpoint omits/paginates it.
    bigoProducts = [{ id: DEFAULT_BIGO_PRODUCT_ID, name: "Bigo Live" }];
  }

  const settingsSnap = await settingsRef.get();
  const globalMarginBdt = Math.max(0, Math.round(Number(settingsSnap.data()?.globalMarginBdt || 0)));

  const pkgSnap = await db.collection("diamond_packages").get();
  const byCode = new Map();
  pkgSnap.forEach((doc) => {
    const d = doc.data() || {};
    const varId = String(d.vertexVariationId || "").trim();
    const code = String(d.botxProductCode || "").trim();
    if (varId) byCode.set(varId, doc);
    if (code) byCode.set(code, doc);
  });

  const batch = db.batch();
  let updatedCount = 0;
  let importedCount = 0;
  let skippedMissingPriceCount = 0;
  let sawAnyVariation = false;
  let sortCursor = pkgSnap.size + 1;

  for (const product of bigoProducts) {
    const productId = String(product.id ?? product.product_id ?? "").trim();
    if (!productId || !/^[a-zA-Z0-9_-]+$/.test(productId)) continue;

    const detailRes = await vertexFetch(`/api/v1/reseller/products/${encodeURIComponent(productId)}`, { method: "GET" }, apiKey);
    if (!detailRes.ok || !detailRes.json) continue;

    const variations = unwrapVariations(detailRes.json);
    for (const v of variations) {
      sawAnyVariation = true;
      const variationId = String(v.id ?? v.variation_id ?? "").trim();
      if (!variationId) continue;

      const customerPrice = extractStrictCustomerPrice(v);
      if (customerPrice === null) {
        // Strictly refuse to fall back to reseller_price!
        skippedMissingPriceCount += 1;
        continue;
      }

      const inStock = extractAvailability(v);
      const label = String(v.name || v.title || v.label || `BIGO ${variationId}`).trim().slice(0, 80);
      const diamondQty = extractDiamondQuantity(label);
      const compositeCode = `${productId}:${variationId}`.slice(0, 80);
      const existingDoc = byCode.get(variationId) || byCode.get(compositeCode);

      if (existingDoc) {
        const d = existingDoc.data() || {};
        const margin = d.useIndividualMargin
          ? Math.max(0, Math.round(Number(d.individualMarginBdt || 0)))
          : globalMarginBdt;
        batch.update(existingDoc.ref, {
          botxCustomerPriceBdt: customerPrice,
          finalSellingPriceBdt: customerPrice + margin,
          botxProductCode: compositeCode,
          vertexProductId: productId,
          vertexVariationId: variationId,
          inStock,
          updatedAt: FieldValue.serverTimestamp(),
        });
        updatedCount += 1;
      } else {
        // Auto-import newly discovered BIGO variation as draft (active: false) for owner review.
        const newId = `vb_${safeDocId(productId)}_${safeDocId(variationId)}`.slice(0, 120);
        const ref = db.collection("diamond_packages").doc(newId);
        batch.set(ref, {
          name: label,
          diamondQuantity: diamondQty,
          botxCustomerPriceBdt: customerPrice,
          useIndividualMargin: false,
          individualMarginBdt: 0,
          finalSellingPriceBdt: customerPrice + globalMarginBdt,
          botxProductCode: compositeCode,
          vertexProductId: productId,
          vertexVariationId: variationId,
          inStock,
          active: false,
          sortOrder: Math.min(1000, sortCursor++),
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
        importedCount += 1;
      }
    }
  }

  if (updatedCount === 0 && importedCount === 0) {
    const msg =
      sawAnyVariation && skippedMissingPriceCount > 0
        ? `VertexBazaar returned ${skippedMissingPriceCount} variation(s) without a normal customer-facing "price" field. Sync aborted — reseller_price was NOT substituted.`
        : "No valid BIGO variations with customer-facing 'price' field found.";
    await settingsRef.set(
      {
        botxApiConfigured: true,
        botxLastSyncStatus: msg.slice(0, 200),
        botxPriceModeNote: "VertexBazaar customer 'price' field only (never reseller_price)",
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    return { configured: true, synced: false, updatedCount: 0, importedCount: 0, message: msg };
  }

  const summary = `Synced ${updatedCount} updated, ${importedCount} draft imported${skippedMissingPriceCount > 0 ? ` (${skippedMissingPriceCount} skipped: missing customer 'price')` : ""}.`;
  batch.set(
    settingsRef,
    {
      botxApiConfigured: true,
      botxLastSyncAt: FieldValue.serverTimestamp(),
      botxLastSyncStatus: summary.slice(0, 200),
      botxPriceModeNote: "VertexBazaar customer 'price' field only (never reseller_price)",
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  await batch.commit();
  return {
    configured: true,
    synced: true,
    updatedCount,
    importedCount,
    message: summary,
  };
}

/**
 * Callable: Admin-only manual price sync trigger from Sohan Diamond Store Admin Panel.
 */
exports.syncBotxDiamondPrices = onCall(
  { region: REGION, secrets: [VERTEXBAZAAR_API_KEY] },
  async (request) => {
    await assertAdmin(request.auth);
    return await runPriceSync();
  }
);

/**
 * Scheduled: Automatic customer-facing price refresh every 1 hour.
 */
exports.scheduledBotxPriceSync = onSchedule(
  {
    region: REGION,
    schedule: "every 1 hours",
    secrets: [VERTEXBAZAAR_API_KEY],
  },
  async () => {
    await runPriceSync();
  }
);
