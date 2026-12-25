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
 * Reads ONLY the explicit normal customer-facing `price` field and converts
 * USDT/USD to BDT using the API's `usdt_rate` when applicable.
 *
 * Secret Manager Requirement (exact name everywhere):
 *   firebase functions:secrets:set VERTEXBAZAAR_API_KEY
 */

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const {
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
} = require("./vertexBazaarHelpers");

const OWNER_EMAIL = "singer.sohanbd@gmail.com";
const DATABASE_ID = "ai-studio-android-sohanspa-8926832b-98e9-45cb-9f1f-b015db83f3f0";
const REGION = "asia-south1";
const VERTEXBAZAAR_BASE_URL = "https://vertexbazaar.com";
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
  return (
    String(raw || "")
      .toLowerCase()
      .replace(/[^a-z0-9_-]/g, "_")
      .replace(/^_+|_+$/g, "")
      .slice(0, 80) || "pkg"
  );
}

async function vertexFetch(path, options, apiKey) {
  if (!isAllowedVertexEndpoint(path)) {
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

/**
 * Endpoint 3: POST /api/v1/reseller/player-id-check
 * Verifies a BIGO ID and returns the actual profile nickname from VertexBazaar.
 * Explicitly rejects `data.ok === false` and deletes any stale proof on failure.
 */
exports.verifyBigoAccount = onCall(
  { region: REGION, secrets: [VERTEXBAZAAR_API_KEY] },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "Please sign in with Google first.");
    }
    const uid = request.auth.uid;
    const bigoId = String(request.data?.bigoId || "").trim();
    const productId =
      String(request.data?.productId || DEFAULT_BIGO_PRODUCT_ID)
        .trim()
        .slice(0, 80) || DEFAULT_BIGO_PRODUCT_ID;

    if (bigoId.length < 2 || bigoId.length > 64 || !/^[a-zA-Z0-9._-]+$/.test(bigoId)) {
      throw new HttpsError("invalid-argument", "Enter a valid BIGO ID (2–64 alphanumeric characters).");
    }

    const proofRef = db.collection("bigo_verifications").doc(uid);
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

    const payload = { player_id: bigoId, product_id: productId };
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

    const check = evaluatePlayerIdCheckResponse(apiRes.json, apiRes.ok, apiRes.status, bigoId);
    if (!check.verified) {
      // Remove any stale proof so an earlier valid ID check cannot be reused.
      await proofRef.delete().catch(() => {});
      return {
        configured: true,
        verified: false,
        bigoId,
        accountName: "",
        message: check.message,
      };
    }

    const expiresAt = Timestamp.fromMillis(Date.now() + VERIFICATION_TTL_MS);
    await proofRef.set({
      userId: uid,
      bigoId,
      nickname: check.accountName,
      productId,
      verifiedAt: FieldValue.serverTimestamp(),
      expiresAt,
    });

    return {
      configured: true,
      verified: true,
      bigoId,
      accountName: check.accountName,
      message: check.message,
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
 * Syncs ONLY normal customer-facing `price` field converted to BDT (using `usdt_rate`
 * when currency is USDT/USD or rate is provided). Never uses `reseller_price`.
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
        botxPriceModeNote: "Customer 'price' field only (USDT converted via usdt_rate; never reseller_price)",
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
    await settingsRef.set(
      { botxApiConfigured: true, botxLastSyncStatus: msg, updatedAt: FieldValue.serverTimestamp() },
      { merge: true }
    );
    return { configured: true, synced: false, updatedCount: 0, importedCount: 0, message: msg };
  }

  if (!listRes.ok || !listRes.json) {
    const msg = `VertexBazaar products API failed (HTTP ${listRes.status}). Verify API key & IP whitelist.`;
    await settingsRef.set(
      { botxApiConfigured: true, botxLastSyncStatus: msg, updatedAt: FieldValue.serverTimestamp() },
      { merge: true }
    );
    return { configured: true, synced: false, updatedCount: 0, importedCount: 0, message: msg };
  }

  const allProducts = unwrapArray(listRes.json);
  let bigoProducts = allProducts.filter(isBigoProduct);
  if (bigoProducts.length === 0) {
    // Fallback directly to known BIGO Live product ID #134 if list omits/paginates it.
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
  let skippedCount = 0;
  let lastSkipDetail = "";
  let lastModeLabel = "";
  let sawAnyVariation = false;
  let sortCursor = pkgSnap.size + 1;

  for (const product of bigoProducts) {
    const productId = String(product.id ?? product.product_id ?? "").trim();
    if (!productId || !/^[a-zA-Z0-9_-]+$/.test(productId)) continue;

    const detailRes = await vertexFetch(
      `/api/v1/reseller/products/${encodeURIComponent(productId)}`,
      { method: "GET" },
      apiKey
    );
    if (!detailRes.ok || !detailRes.json) continue;

    const detailProduct = unwrapProductObject(detailRes.json);
    const priceContext = [
      detailProduct,
      detailRes.json?.data,
      detailRes.json,
      product,
      listRes.json?.data,
      listRes.json,
    ];

    const variations = unwrapVariations(detailRes.json);
    for (const v of variations) {
      sawAnyVariation = true;
      const variationId = String(v.id ?? v.variation_id ?? "").trim();
      if (!variationId) continue;

      const resolved = resolveCustomerPriceBdt(v, priceContext);
      if (!resolved.ok) {
        // Strictly refuse to fall back to reseller_price or assume BDT!
        skippedCount += 1;
        lastSkipDetail = resolved.detail;
        continue;
      }

      lastModeLabel = resolved.modeLabel;
      const customerPriceBdt = resolved.priceBdt;
      const inStock = extractAvailability(v);
      const label = String(v.name || v.title || v.label || `BIGO ${variationId}`)
        .trim()
        .slice(0, 80);
      const diamondQty = extractDiamondQuantity(label);
      const compositeCode = `${productId}:${variationId}`.slice(0, 80);
      const existingDoc = byCode.get(variationId) || byCode.get(compositeCode);

      if (existingDoc) {
        const d = existingDoc.data() || {};
        // Preserve individual package margin settings!
        const margin = d.useIndividualMargin
          ? Math.max(0, Math.round(Number(d.individualMarginBdt || 0)))
          : globalMarginBdt;
        batch.update(existingDoc.ref, {
          botxCustomerPriceBdt: customerPriceBdt,
          finalSellingPriceBdt: customerPriceBdt + margin,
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
          botxCustomerPriceBdt: customerPriceBdt,
          useIndividualMargin: false,
          individualMarginBdt: 0,
          finalSellingPriceBdt: customerPriceBdt + globalMarginBdt,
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
      sawAnyVariation && skippedCount > 0
        ? `Sync aborted (${skippedCount} skipped): ${lastSkipDetail}`
        : "No valid BIGO variations with verifiable customer-facing 'price' found.";
    await settingsRef.set(
      {
        botxApiConfigured: true,
        botxLastSyncStatus: msg.slice(0, 200),
        botxPriceModeNote: "Customer 'price' field only (USDT converted via usdt_rate; never reseller_price)",
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    return { configured: true, synced: false, updatedCount: 0, importedCount: 0, message: msg };
  }

  const modeNote = lastModeLabel
    ? `Customer 'price' [${lastModeLabel}] — never reseller_price`
    : "Customer 'price' field only (USDT converted via usdt_rate; never reseller_price)";
  const summary = `Synced ${updatedCount} updated, ${importedCount} draft imported [${lastModeLabel || "verified"}]${
    skippedCount > 0 ? ` (${skippedCount} skipped)` : ""
  }.`;

  batch.set(
    settingsRef,
    {
      botxApiConfigured: true,
      botxLastSyncAt: FieldValue.serverTimestamp(),
      botxLastSyncStatus: summary.slice(0, 200),
      botxPriceModeNote: modeNote.slice(0, 300),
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
