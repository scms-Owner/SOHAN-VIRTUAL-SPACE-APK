import {
  collection,
  doc,
  setDoc,
  updateDoc,
  deleteDoc,
  writeBatch,
  serverTimestamp,
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-firestore.js";
import { CLOUD_FUNCTIONS_REGION, OWNER_EMAIL, firebaseConfig } from "./firebase-config.js";

function effectiveMarginBdt(pkg, globalMarginBdt) {
  const g = Math.max(0, Math.round(Number(globalMarginBdt || 0)));
  const ind = Math.max(0, Math.round(Number(pkg.individualMarginBdt || 0)));
  return pkg.useIndividualMargin ? ind : g;
}

export function buildGlobalSettingsPayload(existing, overrides = {}) {
  const s = existing || {};
  const payload = {
    appName: String(overrides.appName ?? s.appName ?? "SOHAN DIAMOND STORE").trim().slice(0, 60) || "SOHAN DIAMOND STORE",
    ownerName: String(overrides.ownerName ?? s.ownerName ?? "MD SOHAN MONDOL").trim().slice(0, 80) || "MD SOHAN MONDOL",
    supportContact: String(overrides.supportContact ?? s.supportContact ?? "WhatsApp: 01410590555").trim().slice(0, 120),
    maintenanceMode: Boolean(overrides.maintenanceMode ?? s.maintenanceMode ?? false),
    maintenanceMessage: String(overrides.maintenanceMessage ?? s.maintenanceMessage ?? "").trim().slice(0, 400),
    minAppVersionCode: Math.max(1, Math.min(100000, Math.round(Number(overrides.minAppVersionCode ?? s.minAppVersionCode ?? 1)))),
    latestAppVersionCode: Math.max(1, Math.min(100000, Math.round(Number(overrides.latestAppVersionCode ?? s.latestAppVersionCode ?? 1)))),
    latestAppVersionName: String(overrides.latestAppVersionName ?? s.latestAppVersionName ?? "1.0").trim().slice(0, 40) || "1.0",
    updateDownloadUrl: String(overrides.updateDownloadUrl ?? s.updateDownloadUrl ?? "").trim().slice(0, 500),
    heartbeatWindowSeconds: Math.max(30, Math.min(3600, Math.round(Number(overrides.heartbeatWindowSeconds ?? s.heartbeatWindowSeconds ?? 120)))),
    paymentInstructions: String(overrides.paymentInstructions ?? s.paymentInstructions ?? "").trim().slice(0, 1000),
    globalMarginBdt: Math.max(0, Math.min(1000000, Math.round(Number(overrides.globalMarginBdt ?? s.globalMarginBdt ?? 0)))),
    botxApiConfigured: Boolean(overrides.botxApiConfigured ?? s.botxApiConfigured ?? false),
    botxLastSyncStatus: String(
      overrides.botxLastSyncStatus ?? s.botxLastSyncStatus ?? "Set VERTEXBAZAAR_API_KEY in Secret Manager & deploy functions"
    ).slice(0, 200),
    botxPriceModeNote: String(
      overrides.botxPriceModeNote ?? s.botxPriceModeNote ?? "Customer 'price' field only (USDT converted via usdt_rate; never reseller_price)"
    ).slice(0, 300),
    updatedAt: serverTimestamp(),
  };
  if (s.botxLastSyncAt) {
    payload.botxLastSyncAt = s.botxLastSyncAt;
  }
  return payload;
}

export function initDiamondStoreModule({ db, state, $, esc, fmtDate, toDate, pill, safeId, toast, logAdminAction }) {
  const getGlobalMargin = () => Math.max(0, Math.round(Number(state.settings?.globalMarginBdt || 0)));

  function updatePricePreview() {
    const base = Math.max(0, Math.round(Number($("dpkg-base-price").value || 0)));
    const useInd = $("dpkg-use-ind").checked;
    const ind = Math.max(0, Math.round(Number($("dpkg-ind-margin").value || 0)));
    const margin = useInd ? ind : getGlobalMargin();
    const finalPrice = Math.max(1, base + margin);
    $("dpkg-price-preview").textContent = `Final Selling Price: ৳${finalPrice} (Base ৳${base} + ${useInd ? "Custom" : "Global"} ৳${margin})`;
    $("dpkg-ind-margin").disabled = !useInd;
  }

  function renderSyncStatus() {
    const s = state.settings;
    const lastSync = s?.botxLastSyncAt ? fmtDate(s.botxLastSyncAt) : "Never synced yet";
    const statusText = s?.botxLastSyncStatus || "Set VERTEXBAZAAR_API_KEY in Secret Manager & deploy functions.";
    const modeNote = s?.botxPriceModeNote || "Customer 'price' field only (USDT converted via usdt_rate; never reseller_price)";
    const gm = getGlobalMargin();
    $("global-margin-bdt").value = String(gm);
    $("vertex-sync-status").innerHTML = `
      <div><strong>API Status:</strong> ${pill(s?.botxApiConfigured ? "KEY CONFIGURED" : "AWAITING SETUP", s?.botxApiConfigured ? "active" : "warning")}</div>
      <div><strong>Last Sync:</strong> ${esc(lastSync)}</div>
      <div><strong>Sync Message:</strong> ${esc(statusText)}</div>
      <div><strong>Pricing Mode:</strong> ${esc(modeNote)}</div>
      <div><strong>Product Target:</strong> <code>Bigo Live#134</code> • <strong>Active Global Margin:</strong> <code>৳${gm}</code></div>
    `;
    updatePricePreview();
  }

  function renderOverviewOrders() {
    const pending = state.diamondOrders
      .filter((o) => o.status === "PAYMENT_SUBMITTED" || o.status === "PROCESSING")
      .sort((a, b) => (toDate(b.createdAt)?.getTime() || 0) - (toDate(a.createdAt)?.getTime() || 0));
    $("overview-pending-orders").innerHTML = pending.length === 0
      ? `<p class="muted">No diamond orders awaiting manual verification or delivery.</p>`
      : `<table><thead><tr><th>Customer</th><th>Package</th><th>BIGO Account</th><th>Price</th><th>TrxID</th><th>Status</th><th>Action</th></tr></thead><tbody>` +
        pending.slice(0, 8).map((o) => `<tr>
          <td><strong>${esc(o.userName)}</strong><br><span class="muted">${esc(o.userEmail)}</span></td>
          <td>${esc(o.packageName)}<br><span class="muted">${esc(o.diamondQuantity)} diamonds</span></td>
          <td><code>${esc(o.bigoId)}</code><br><span class="muted">${esc(o.bigoAccountName || "—")}</span></td>
          <td><strong>৳${esc(o.finalPriceBdt)}</strong><br><span class="muted">Paid ৳${esc(o.paidAmountBdt || 0)}</span></td>
          <td>${esc(o.paymentMethod)}<br><code>${esc(o.transactionId || "—")}</code></td>
          <td>${pill(o.status, o.status)}</td>
          <td class="actions-row">
            <button class="btn btn-success btn-sm" data-order-action="COMPLETED" data-id="${esc(o.id)}">Complete</button>
            <button class="btn btn-danger btn-sm" data-order-action="REJECTED" data-id="${esc(o.id)}">Reject</button>
          </td>
        </tr>`).join("") + `</tbody></table>`;
  }

  function renderDiamondOrders() {
    const sf = $("order-status-filter").value;
    const q = $("order-search").value.trim().toLowerCase();
    const rows = state.diamondOrders
      .filter((o) => sf === "ALL" || o.status === sf)
      .filter((o) => !q || `${o.bigoId} ${o.bigoAccountName} ${o.transactionId} ${o.senderNumber} ${o.userEmail} ${o.userName} ${o.packageName}`.toLowerCase().includes(q))
      .sort((a, b) => (toDate(b.createdAt)?.getTime() || 0) - (toDate(a.createdAt)?.getTime() || 0));

    $("diamond-orders-table").innerHTML = rows.length === 0
      ? `<p class="muted">No diamond orders match this filter.</p>`
      : `<table><thead><tr><th>Order / Customer</th><th>Package &amp; Snapshot</th><th>BIGO Account</th><th>Payment Proof</th><th>Status</th><th>Manual Actions</th></tr></thead><tbody>` +
        rows.map((o) => {
          const isCompleted = o.status === "COMPLETED";
          const canProcess = !isCompleted && (o.status === "PAYMENT_SUBMITTED" || o.status === "PENDING_PAYMENT");
          const canComplete = !isCompleted && o.status !== "REJECTED";
          const canReject = !isCompleted && o.status !== "REJECTED";
          return `<tr>
            <td><strong>${esc(o.userName)}</strong><br><span class="muted">${esc(o.userEmail)}</span><br><span class="muted">${fmtDate(o.createdAt)}</span></td>
            <td><strong>${esc(o.packageName)}</strong> (${esc(o.diamondQuantity)} DM)<br><span class="muted">Base ৳${esc(o.baseCustomerPriceBdt)} + Margin ৳${esc(o.marginBdt)} = <strong>৳${esc(o.finalPriceBdt)}</strong></span></td>
            <td><code>${esc(o.bigoId)}</code><br><span class="muted">${esc(o.bigoAccountName || "No nickname")}</span><br>${pill(o.bigoVerificationStatus, o.bigoVerificationStatus)}</td>
            <td>${esc(o.paymentMethod)} • ৳${esc(o.paidAmountBdt || 0)}<br><span class="muted">Sender: ${esc(o.senderNumber || "—")}</span><br><code>${esc(o.transactionId || "Unpaid")}</code></td>
            <td>${pill(o.status, o.status)}${o.adminNote ? `<br><span class="muted">${esc(o.adminNote)}</span>` : ""}${o.rejectionReason ? `<br><span class="muted">Reason: ${esc(o.rejectionReason)}</span>` : ""}</td>
            <td class="actions-row">
              ${isCompleted
                ? `<span class="muted">Delivered by ${esc(o.reviewedBy || "Admin")}</span>`
                : `
                  ${canProcess ? `<button class="btn btn-amber btn-sm" data-order-action="PROCESSING" data-id="${esc(o.id)}">Process</button>` : ""}
                  ${canComplete ? `<button class="btn btn-success btn-sm" data-order-action="COMPLETED" data-id="${esc(o.id)}">Complete</button>` : ""}
                  ${canReject ? `<button class="btn btn-danger btn-sm" data-order-action="REJECTED" data-id="${esc(o.id)}">Reject</button>` : ""}
                `}
            </td>
          </tr>`;
        }).join("") + `</tbody></table>`;
  }

  function renderDiamondPackages() {
    const gm = getGlobalMargin();
    const rows = [...state.diamondPackages].sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
    $("diamond-packages-table").innerHTML = rows.length === 0
      ? `<p class="muted">No diamond packages yet. Configure VERTEXBAZAAR_API_KEY in Secret Manager and click "Sync Prices from VertexBazaar", or add one manually above.</p>`
      : `<table><thead><tr><th>Package</th><th>Base (BDT)</th><th>Margin</th><th>Final (BDT)</th><th>Vertex ID</th><th>Stock / Visibility</th><th>Actions</th></tr></thead><tbody>` +
        rows.map((p) => {
          const base = Math.max(0, Math.round(Number(p.botxCustomerPriceBdt || 0)));
          const margin = effectiveMarginBdt(p, gm);
          const finalPrice = Math.max(1, base + margin);
          const inStock = p.inStock !== false;
          return `<tr>
            <td><strong>${esc(p.name)}</strong><br><span class="muted">${esc(p.diamondQuantity)} Diamonds • Sort ${esc(p.sortOrder || 0)}</span></td>
            <td>৳${base}</td>
            <td>${p.useIndividualMargin ? `Custom ৳${margin}` : `Global ৳${margin}`}</td>
            <td><strong>৳${finalPrice}</strong></td>
            <td><code>${esc(p.vertexProductId || "134")}:${esc(p.vertexVariationId || p.botxProductCode || "manual")}</code></td>
            <td>${pill(inStock ? "IN STOCK" : "OUT", inStock ? "active" : "oos")} ${pill(p.active ? "ACTIVE" : "HIDDEN", p.active ? "active" : "offline")}</td>
            <td class="actions-row">
              <button class="btn btn-outline btn-sm" data-pkg-action="toggle" data-id="${esc(p.id)}">${p.active ? "Hide" : "Activate"}</button>
              <button class="btn btn-outline btn-sm" data-pkg-action="edit" data-id="${esc(p.id)}">Edit</button>
              <button class="btn btn-danger btn-sm" data-pkg-action="delete" data-id="${esc(p.id)}">Delete</button>
            </td>
          </tr>`;
        }).join("") + `</tbody></table>`;
  }

  async function updateOrderStatus(orderId, newStatus) {
    const order = state.diamondOrders.find((o) => o.id === orderId);
    if (!order) return;
    if (order.status === "COMPLETED") {
      toast("Completed orders are locked and cannot be modified.");
      return;
    }

    let note = "";
    let rejectionReason = "";
    if (newStatus === "REJECTED") {
      const input = prompt("Reason for rejecting this diamond order:", "Payment TrxID not found / amount mismatch");
      if (input === null) return;
      rejectionReason = input.trim().slice(0, 500) || "Rejected by admin";
      note = rejectionReason;
    } else if (newStatus === "COMPLETED") {
      const input = prompt(`Confirm manual delivery completed for BIGO ID ${order.bigoId} (${order.diamondQuantity} DM)? Optional note:`, "Diamonds delivered manually");
      if (input === null) return;
      note = input.trim().slice(0, 500);
    } else {
      const input = prompt("Processing note (optional):", "Payment verified, delivering diamonds manually");
      if (input === null) return;
      note = input.trim().slice(0, 500);
    }

    try {
      const batch = writeBatch(db);
      const updateFields = {
        status: newStatus,
        adminNote: note,
        rejectionReason,
        reviewedBy: String(state.user?.email || OWNER_EMAIL).slice(0, 120),
        reviewedAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (newStatus === "COMPLETED") {
        updateFields.completedAt = serverTimestamp();
      }
      batch.update(doc(db, "diamond_orders", orderId), updateFields);

      if (order.userId) {
        const notifRef = doc(collection(db, "users", order.userId, "notifications"));
        const notifMap = {
          PROCESSING: ["অর্ডার প্রসেসিংয়ে আছে", `${order.packageName} (BIGO: ${order.bigoId}) ভেরিফাই হয়েছে, ডায়মন্ড পাঠানো হচ্ছে।`, "TOPUP"],
          COMPLETED: ["ডায়মন্ড টপ-আপ সম্পন্ন!", `${order.packageName} (${order.diamondQuantity} DM) আপনার BIGO ID ${order.bigoId}-তে সফলভাবে পাঠানো হয়েছে।`, "TOPUP"],
          REJECTED: ["অর্ডার বাতিল হয়েছে", `${order.packageName} অর্ডারটি বাতিল করা হয়েছে। কারণ: ${rejectionReason}`, "WARNING"],
        };
        const [title, message, category] = notifMap[newStatus] || ["অর্ডার আপডেট", `${order.packageName} স্ট্যাটাস: ${newStatus}`, "INFO"];
        batch.set(notifRef, {
          title: title.slice(0, 100),
          message: message.slice(0, 800),
          category,
          read: false,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      }

      await batch.commit();
      await logAdminAction(`DIAMOND_ORDER_${newStatus}`, "diamond_orders", orderId, `${order.bigoId} • ৳${order.finalPriceBdt} • ${note}`);
      toast(`Order marked as ${newStatus}.`);
    } catch (err) {
      toast(`Order update failed: ${err.message}`);
    }
  }

  async function handlePackageAction(action, id) {
    const p = state.diamondPackages.find((x) => x.id === id);
    if (!p) return;
    if (action === "edit") {
      $("dpkg-id").value = p.id;
      $("dpkg-name").value = p.name || "";
      $("dpkg-qty").value = p.diamondQuantity || 1;
      $("dpkg-base-price").value = p.botxCustomerPriceBdt || 0;
      $("dpkg-sort").value = p.sortOrder || 0;
      $("dpkg-vertex-pid").value = p.vertexProductId || "134";
      $("dpkg-vertex-vid").value = p.vertexVariationId || "";
      $("dpkg-code").value = p.botxProductCode || "";
      $("dpkg-use-ind").checked = Boolean(p.useIndividualMargin);
      $("dpkg-ind-margin").value = p.individualMarginBdt || 0;
      $("dpkg-instock").checked = p.inStock !== false;
      $("dpkg-active").checked = Boolean(p.active);
      updatePricePreview();
      $("dpkg-name").focus();
      return;
    }
    if (action === "toggle") {
      try {
        await updateDoc(doc(db, "diamond_packages", id), {
          active: !p.active,
          updatedAt: serverTimestamp(),
        });
        await logAdminAction("TOGGLE_DIAMOND_PACKAGE", "diamond_packages", id, `active=${!p.active}`);
        toast(p.active ? "Package hidden from store." : "Package activated in store.");
      } catch (err) {
        toast(`Error: ${err.message}`);
      }
      return;
    }
    if (action === "delete") {
      if (!confirm(`Delete diamond package "${p.name}"? Existing orders will keep their price snapshot.`)) return;
      try {
        await deleteDoc(doc(db, "diamond_packages", id));
        await logAdminAction("DELETE_DIAMOND_PACKAGE", "diamond_packages", id, p.name || "Deleted");
        toast("Diamond package deleted.");
      } catch (err) {
        toast(`Error: ${err.message}`);
      }
    }
  }

  // Event listeners
  $("order-status-filter").addEventListener("change", renderDiamondOrders);
  $("order-search").addEventListener("input", renderDiamondOrders);

  document.body.addEventListener("click", (e) => {
    const orderBtn = e.target.closest("[data-order-action]");
    if (orderBtn) {
      updateOrderStatus(orderBtn.dataset.id, orderBtn.dataset.orderAction);
      return;
    }
    const pkgBtn = e.target.closest("[data-pkg-action]");
    if (pkgBtn) {
      handlePackageAction(pkgBtn.dataset.pkgAction, pkgBtn.dataset.id);
    }
  });

  ["dpkg-base-price", "dpkg-use-ind", "dpkg-ind-margin"].forEach((id) => {
    $(id).addEventListener("input", updatePricePreview);
    $(id).addEventListener("change", updatePricePreview);
  });

  $("btn-dpkg-reset").addEventListener("click", () => {
    $("dpkg-form").reset();
    $("dpkg-id").value = "";
    $("dpkg-vertex-pid").value = "134";
    $("dpkg-instock").checked = true;
    $("dpkg-active").checked = true;
    updatePricePreview();
  });

  $("dpkg-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const id = $("dpkg-id").value || safeId(`pkg_${$("dpkg-name").value.toLowerCase()}_${Date.now()}`);
    const existing = state.diamondPackages.find((x) => x.id === id);
    const base = Math.max(0, Math.min(10000000, Math.round(Number($("dpkg-base-price").value || 0))));
    const useInd = $("dpkg-use-ind").checked;
    const ind = Math.max(0, Math.min(1000000, Math.round(Number($("dpkg-ind-margin").value || 0))));
    const margin = useInd ? ind : getGlobalMargin();
    const finalSellingPriceBdt = Math.max(1, Math.min(10000000, base + margin));
    const vPid = $("dpkg-vertex-pid").value.trim().slice(0, 80);
    const vVid = $("dpkg-vertex-vid").value.trim().slice(0, 80);
    const compositeCode = $("dpkg-code").value.trim().slice(0, 80) || (vPid && vVid ? `${vPid}:${vVid}`.slice(0, 80) : "");

    const payload = {
      name: $("dpkg-name").value.trim().slice(0, 80),
      diamondQuantity: Math.max(1, Math.min(10000000, Math.round(Number($("dpkg-qty").value || 1)))),
      botxCustomerPriceBdt: base,
      useIndividualMargin: useInd,
      individualMarginBdt: ind,
      finalSellingPriceBdt,
      botxProductCode: compositeCode,
      vertexProductId: vPid,
      vertexVariationId: vVid,
      inStock: $("dpkg-instock").checked,
      active: $("dpkg-active").checked,
      sortOrder: Math.max(0, Math.min(1000, Math.round(Number($("dpkg-sort").value || 0)))),
      updatedAt: serverTimestamp(),
    };

    try {
      if (existing) await updateDoc(doc(db, "diamond_packages", id), payload);
      else await setDoc(doc(db, "diamond_packages", id), { ...payload, createdAt: serverTimestamp() });
      await logAdminAction("SAVE_DIAMOND_PACKAGE", "diamond_packages", id, `${payload.name} -> ৳${finalSellingPriceBdt}`);
      $("btn-dpkg-reset").click();
      toast(`Package saved (Final: ৳${finalSellingPriceBdt}).`);
    } catch (err) {
      toast(`Error saving package: ${err.message}`);
    }
  });

  $("global-margin-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const margin = Math.max(0, Math.min(1000000, Math.round(Number($("global-margin-bdt").value || 0))));
    try {
      const batch = writeBatch(db);
      batch.set(doc(db, "app_settings", "global"), buildGlobalSettingsPayload(state.settings, { globalMarginBdt: margin }));
      let updatedCount = 0;
      for (const p of state.diamondPackages) {
        if (!p.useIndividualMargin) {
          const base = Math.max(0, Math.round(Number(p.botxCustomerPriceBdt || 0)));
          batch.update(doc(db, "diamond_packages", p.id), {
            finalSellingPriceBdt: Math.max(1, base + margin),
            updatedAt: serverTimestamp(),
          });
          updatedCount += 1;
        }
      }
      await batch.commit();
      await logAdminAction("UPDATE_GLOBAL_MARGIN", "app_settings", "global", `Global margin set to ৳${margin}; recomputed ${updatedCount} packages`);
      toast(`Global margin saved (৳${margin}). Updated ${updatedCount} package(s); custom margins & past orders preserved.`);
    } catch (err) {
      toast(`Margin update failed: ${err.message}`);
    }
  });

  $("btn-sync-vertex").addEventListener("click", async () => {
    if (!state.user) return;
    const btn = $("btn-sync-vertex");
    btn.disabled = true;
    const origLabel = btn.textContent;
    btn.textContent = "Syncing...";
    try {
      const idToken = await state.user.getIdToken(false);
      const url = `https://${CLOUD_FUNCTIONS_REGION}-${firebaseConfig.projectId}.cloudfunctions.net/syncBotxDiamondPrices`;
      const res = await fetch(url, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${idToken}`,
        },
        body: JSON.stringify({ data: {} }),
      });
      const json = await res.json().catch(() => ({}));
      if (!res.ok) {
        const msg = json?.error?.message || `Cloud Function sync failed (HTTP ${res.status}). Ensure VERTEXBAZAAR_API_KEY is set in Secret Manager and functions are deployed.`;
        toast(msg);
        return;
      }
      const result = json.result || json;
      await logAdminAction("SYNC_VERTEX_PRICES", "diamond_packages", "134", String(result.message || "Synced").slice(0, 300));
      toast(result.message || "VertexBazaar sync completed.");
    } catch (err) {
      toast(`Sync error: ${err.message || "Check deployed Cloud Functions."}`);
    } finally {
      btn.disabled = false;
      btn.textContent = origLabel;
    }
  });

  return {
    renderSyncStatus,
    renderOverviewOrders,
    renderDiamondOrders,
    renderDiamondPackages,
  };
}
