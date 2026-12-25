import { initializeApp } from "https://www.gstatic.com/firebasejs/11.0.2/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  addDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  writeBatch,
  serverTimestamp,
  Timestamp
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-firestore.js";
import { firebaseConfig, FIRESTORE_DATABASE_ID, OWNER_EMAIL } from "./firebase-config.js";
import { initDiamondStoreModule, buildGlobalSettingsPayload } from "./diamond-store.js";

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DATABASE_ID);

const state = {
  user: null,
  isSuperOwner: false,
  users: [],
  sessions: [],
  payments: [],
  subscriptions: [],
  plans: [],
  methods: [],
  announcements: [],
  diamondOrders: [],
  diamondPackages: [],
  admins: [],
  logs: [],
  settings: null,
  unsubs: []
};

const $ = (id) => document.getElementById(id);
const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const toDate = (ts) => (ts && typeof ts.toDate === "function" ? ts.toDate() : ts ? new Date(ts) : null);
const fmtDate = (ts) => {
  const d = toDate(ts);
  return d ? d.toLocaleString("en-GB", { day: "2-digit", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit" }) : "—";
};
const toast = (msg) => {
  const el = $("toast");
  el.textContent = msg;
  el.classList.remove("hidden");
  clearTimeout(toast._t);
  toast._t = setTimeout(() => el.classList.add("hidden"), 3500);
};
const pill = (text, tone) => `<span class="pill pill-${esc(String(tone || "info").toLowerCase())}">${esc(text)}</span>`;
const safeId = (raw) => String(raw).replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 80);

async function logAdminAction(action, targetType, targetId, details) {
  if (!state.user) return;
  try {
    await addDoc(collection(db, "admin_activity_logs"), {
      adminUid: state.user.uid,
      adminEmail: state.user.email || "",
      action,
      targetType,
      targetId: String(targetId || ""),
      details: String(details || "").slice(0, 800),
      createdAt: serverTimestamp()
    });
  } catch (e) {
    console.warn("Failed to write audit log:", e);
  }
}

// Navigation
document.querySelectorAll(".nav-item").forEach((btn) => {
  btn.addEventListener("click", () => switchTab(btn.dataset.tab));
});
document.querySelectorAll("[data-goto]").forEach((btn) => {
  btn.addEventListener("click", () => switchTab(btn.dataset.goto));
});
function switchTab(tab) {
  document.querySelectorAll(".nav-item").forEach((b) => b.classList.toggle("active", b.dataset.tab === tab));
  document.querySelectorAll(".tab-panel").forEach((p) => p.classList.toggle("active", p.id === `tab-${tab}`));
  const titles = {
    overview: "Overview",
    orders: "BIGO Diamond Orders",
    "diamond-packages": "Diamond Packages & VertexBazaar Sync",
    users: "User Management",
    live: "Live User Monitoring",
    payments: "Legacy Payment Verification Queue",
    plans: "Subscription Plans",
    methods: "Manual Payment Methods",
    announcements: "Announcements",
    settings: "System Settings & Audit Logs"
  };
  $("page-title").textContent = titles[tab] || "Admin";
}

const diamondModule = initDiamondStoreModule({
  db, state, $, esc, fmtDate, toDate, pill, safeId, toast, logAdminAction
});

// Modal helpers
$("modal-close").addEventListener("click", () => $("modal-overlay").classList.add("hidden"));
function openModal(title, html) {
  $("modal-title").textContent = title;
  $("modal-body").innerHTML = html;
  $("modal-overlay").classList.remove("hidden");
}

// Auth
$("btn-admin-signin").addEventListener("click", async () => {
  $("auth-error").classList.add("hidden");
  try {
    await signInWithPopup(auth, new GoogleAuthProvider());
  } catch (e) {
    $("auth-error").textContent = e.message || "Google Sign-In failed.";
    $("auth-error").classList.remove("hidden");
  }
});
$("btn-signout").addEventListener("click", async () => {
  clearSubscriptions();
  await signOut(auth);
});

function clearSubscriptions() {
  state.unsubs.forEach((u) => { try { u(); } catch {} });
  state.unsubs = [];
}

onAuthStateChanged(auth, async (user) => {
  clearSubscriptions();
  if (!user) {
    state.user = null;
    $("auth-gate").classList.remove("hidden");
    $("admin-shell").classList.add("hidden");
    return;
  }

  state.user = user;
  state.isSuperOwner = user.email === OWNER_EMAIL && user.emailVerified;

  // Attempt read on admin-only collection to verify Firestore rules authorization
  try {
    startRealtimeListeners();
    $("admin-identity").textContent = `${user.displayName || "Admin"} (${user.email})`;
    $("auth-gate").classList.add("hidden");
    $("admin-shell").classList.remove("hidden");
  } catch (e) {
    $("auth-error").textContent = "Access denied: this account is not authorized as an administrator.";
    $("auth-error").classList.remove("hidden");
    await signOut(auth);
  }
});

function onAccessDenied(err) {
  if (err && err.code === "permission-denied") {
    clearSubscriptions();
    $("auth-error").textContent =
      "Access Denied by database security rules. Sign in with the verified owner Gmail or an owner-approved admin account.";
    $("auth-error").classList.remove("hidden");
    $("admin-shell").classList.add("hidden");
    $("auth-gate").classList.remove("hidden");
    signOut(auth);
  } else {
    console.error("Firestore listener error:", err);
  }
}

function startRealtimeListeners() {
  const bind = (colName, key, cb) => {
    const unsub = onSnapshot(collection(db, colName), (snap) => {
      state[key] = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      cb();
    }, onAccessDenied);
    state.unsubs.push(unsub);
  };

  bind("users", "users", () => { renderOverview(); renderUsers(); renderLive(); });
  bind("login_sessions", "sessions", () => renderLive());
  bind("diamond_orders", "diamondOrders", () => { renderOverview(); diamondModule.renderDiamondOrders(); });
  bind("diamond_packages", "diamondPackages", () => diamondModule.renderDiamondPackages());
  bind("payments", "payments", () => { renderOverview(); renderPayments(); });
  bind("subscriptions", "subscriptions", () => renderOverview());
  bind("subscription_plans", "plans", () => renderPlans());
  bind("payment_methods", "methods", () => renderMethods());
  bind("announcements", "announcements", () => renderAnnouncements());
  bind("admin_users", "admins", () => renderAdmins());
  bind("admin_activity_logs", "logs", () => renderLogs());

  const setUnsub = onSnapshot(doc(db, "app_settings", "global"), (snap) => {
    state.settings = snap.exists() ? snap.data() : null;
    populateSettingsForm();
    diamondModule.renderSyncStatus();
    diamondModule.renderDiamondPackages();
    renderLive();
  }, (err) => console.warn("Settings read:", err));
  state.unsubs.push(setUnsub);
}

// Refresh online/offline badges every 15s
setInterval(() => {
  if (state.user) renderLive();
}, 15000);

function getHeartbeatWindowMs() {
  const secs = Number(state.settings?.heartbeatWindowSeconds || 120);
  return Math.max(30, secs) * 1000;
}

function isUserOnline(u) {
  const d = toDate(u.lastHeartbeatAt);
  if (!d) return false;
  return Date.now() - d.getTime() <= getHeartbeatWindowMs();
}

function isSubActive(u) {
  const exp = toDate(u.subscriptionExpiryAt);
  return u.status === "APPROVED" && u.subscriptionStatus === "ACTIVE" && exp && exp.getTime() > Date.now();
}

// ---- OVERVIEW ----
function renderOverview() {
  const now = Date.now();
  const totalUsers = state.users.length;
  const approvedUsers = state.users.filter((u) => u.status === "APPROVED").length;
  const pendingUsers = state.users.filter((u) => u.status === "PENDING" || u.status === "PAYMENT_PENDING").length;
  const activeSubs = state.users.filter((u) => isSubActive(u)).length;
  const expiredSubs = state.users.filter((u) => {
    const exp = toDate(u.subscriptionExpiryAt);
    return u.status === "EXPIRED" || (exp && exp.getTime() <= now);
  }).length;
  const suspendedUsers = state.users.filter((u) => u.status === "SUSPENDED").length;

  const totalPayments = state.payments.length;
  const pendingPayments = state.payments.filter((p) => p.status === "PENDING");
  const approvedPayments = state.payments.filter((p) => p.status === "APPROVED");
  const rejectedPayments = state.payments.filter((p) => p.status === "REJECTED");
  const totalRevenue = approvedPayments.reduce((sum, p) => sum + Number(p.amountBdt || 0), 0);

  const totalDiamondOrders = state.diamondOrders.length;
  const pendingDiamondOrders = state.diamondOrders.filter((o) => o.status === "PAYMENT_SUBMITTED" || o.status === "PROCESSING");
  const completedDiamondOrders = state.diamondOrders.filter((o) => o.status === "COMPLETED");
  const diamondRevenue = completedDiamondOrders.reduce((sum, o) => sum + Number(o.finalPriceBdt || 0), 0);

  const kpis = [
    ["Diamond Orders", totalDiamondOrders, ""],
    ["Pending Orders", pendingDiamondOrders.length, "amber"],
    ["Completed Orders", completedDiamondOrders.length, "green"],
    ["Diamond Revenue", `৳${diamondRevenue.toLocaleString()}`, "green"],
    ["Total Registered Users", totalUsers, ""],
    ["Approved Users", approvedUsers, "green"],
    ["Pending Approval", pendingUsers, "amber"],
    ["Active Subscribers", activeSubs, "cyan"],
    ["Expired Subscribers", expiredSubs, "red"],
    ["Suspended Users", suspendedUsers, "red"],
    ["Legacy Payments", totalPayments, ""],
    ["Pending Legacy Pay", pendingPayments.length, "amber"],
    ["Legacy Revenue", `৳${totalRevenue.toLocaleString()}`, "green"]
  ];

  $("kpi-grid").innerHTML = kpis.map(([label, val, cls]) =>
    `<div class="kpi-card"><div class="kpi-label">${esc(label)}</div><div class="kpi-value ${cls}">${esc(val)}</div></div>`
  ).join("");

  diamondModule.renderOverviewOrders();

  $("overview-pending-payments").innerHTML = pendingPayments.length === 0
    ? `<p class="muted">No pending payment verification requests.</p>`
    : `<table><thead><tr><th>User</th><th>Plan</th><th>Method</th><th>TrxID</th><th>Amount</th><th>Action</th></tr></thead><tbody>` +
      pendingPayments.slice(0, 8).map((p) => `<tr>
        <td><strong>${esc(p.userName)}</strong><br><span class="muted">${esc(p.userEmail)}</span></td>
        <td>${esc(p.planName)}</td>
        <td>${esc(p.method)}</td>
        <td><code>${esc(p.transactionId)}</code></td>
        <td>৳${esc(p.amountBdt)}</td>
        <td class="actions-row">
          <button class="btn btn-success btn-sm" onclick="window.__approvePayment('${esc(p.id)}')">Approve</button>
          <button class="btn btn-danger btn-sm" onclick="window.__rejectPayment('${esc(p.id)}')">Reject</button>
        </td>
      </tr>`).join("") + `</tbody></table>`;

  const expiring = state.users
    .filter((u) => toDate(u.subscriptionExpiryAt))
    .sort((a, b) => toDate(a.subscriptionExpiryAt) - toDate(b.subscriptionExpiryAt))
    .slice(0, 10);
  $("overview-expiry-report").innerHTML = expiring.length === 0
    ? `<p class="muted">No subscription expiry records yet.</p>`
    : `<table><thead><tr><th>User</th><th>Plan</th><th>Expires</th><th>Remaining</th><th>Status</th></tr></thead><tbody>` +
      expiring.map((u) => {
        const exp = toDate(u.subscriptionExpiryAt);
        const days = Math.ceil((exp.getTime() - now) / 86400000);
        return `<tr>
          <td>${esc(u.fullName)}<br><span class="muted">${esc(u.email)}</span></td>
          <td>${esc(u.activePlanName || "—")}</td>
          <td>${fmtDate(u.subscriptionExpiryAt)}</td>
          <td>${days > 0 ? `${days} days` : "Expired"}</td>
          <td>${pill(days > 0 ? "ACTIVE" : "EXPIRED", days > 0 ? "active" : "expired")}</td>
        </tr>`;
      }).join("") + `</tbody></table>`;
}

// ---- USERS ----
$("user-search").addEventListener("input", renderUsers);
$("user-status-filter").addEventListener("change", renderUsers);

function renderUsers() {
  const q = $("user-search").value.trim().toLowerCase();
  const sf = $("user-status-filter").value;
  const rows = state.users
    .filter((u) => sf === "ALL" || u.status === sf)
    .filter((u) => !q || `${u.fullName} ${u.email} ${u.mobileNumber}`.toLowerCase().includes(q))
    .sort((a, b) => (toDate(b.createdAt)?.getTime() || 0) - (toDate(a.createdAt)?.getTime() || 0));

  $("users-table").innerHTML = rows.length === 0
    ? `<p class="muted">No matching users found.</p>`
    : `<table><thead><tr><th>Member</th><th>Mobile</th><th>Status</th><th>Plan / Expiry</th><th>Last Login</th><th>Actions</th></tr></thead><tbody>` +
      rows.map((u) => `<tr>
        <td><strong>${esc(u.fullName)}</strong><br><span class="muted">${esc(u.email)}</span></td>
        <td>${esc(u.mobileNumber || "—")}</td>
        <td>${pill(u.status, u.status)}</td>
        <td>${esc(u.activePlanName || "None")}<br><span class="muted">${fmtDate(u.subscriptionExpiryAt)}</span></td>
        <td>${fmtDate(u.lastLoginAt)}</td>
        <td class="actions-row">
          <button class="btn btn-outline btn-sm" onclick="window.__inspectUser('${esc(u.id)}')">Details</button>
          <button class="btn btn-success btn-sm" onclick="window.__setUserStatus('${esc(u.id)}','APPROVED')">Approve</button>
          <button class="btn btn-amber btn-sm" onclick="window.__setUserStatus('${esc(u.id)}','SUSPENDED')">Suspend</button>
          <button class="btn btn-outline btn-sm" onclick="window.__extendUser('${esc(u.id)}',30)">+30d</button>
        </td>
      </tr>`).join("") + `</tbody></table>`;
}

window.__inspectUser = (uid) => {
  const u = state.users.find((x) => x.id === uid);
  if (!u) return;
  const userPays = state.payments.filter((p) => p.userId === uid);
  openModal(`User: ${u.fullName}`, `
    <p><strong>Gmail:</strong> ${esc(u.email)}<br>
    <strong>Mobile:</strong> ${esc(u.mobileNumber || "—")}<br>
    <strong>Status:</strong> ${pill(u.status, u.status)}<br>
    <strong>Reason:</strong> ${esc(u.statusReason || "—")}<br>
    <strong>Plan:</strong> ${esc(u.activePlanName || "None")} (${esc(u.subscriptionStatus)})<br>
    <strong>Expiry:</strong> ${fmtDate(u.subscriptionExpiryAt)}<br>
    <strong>Device:</strong> ${esc(u.lastDeviceModel || "—")} (${esc(u.lastAndroidVersion || "—")})<br>
    <strong>App Version:</strong> ${esc(u.lastAppVersion || "—")}<br>
    <strong>Created:</strong> ${fmtDate(u.createdAt)}</p>
    <div class="actions-row" style="margin:14px 0;">
      <button class="btn btn-success btn-sm" onclick="window.__setUserStatus('${esc(uid)}','APPROVED')">Approve / Reactivate</button>
      <button class="btn btn-danger btn-sm" onclick="window.__setUserStatus('${esc(uid)}','REJECTED')">Reject</button>
      <button class="btn btn-amber btn-sm" onclick="window.__setUserStatus('${esc(uid)}','SUSPENDED')">Suspend</button>
      <button class="btn btn-outline btn-sm" onclick="window.__extendUser('${esc(uid)}',30)">+30 Days</button>
      <button class="btn btn-outline btn-sm" onclick="window.__extendUser('${esc(uid)}',90)">+90 Days</button>
      <button class="btn btn-danger btn-sm" onclick="window.__deleteUser('${esc(uid)}')">Delete User</button>
    </div>
    <h4>Payment History (${userPays.length})</h4>
    ${userPays.length === 0 ? `<p class="muted">No payments submitted.</p>` :
      `<table><thead><tr><th>Plan</th><th>Method</th><th>TrxID</th><th>Amt</th><th>Status</th></tr></thead><tbody>` +
      userPays.map((p) => `<tr><td>${esc(p.planName)}</td><td>${esc(p.method)}</td><td><code>${esc(p.transactionId)}</code></td><td>৳${esc(p.amountBdt)}</td><td>${pill(p.status, p.status)}</td></tr>`).join("") +
      `</tbody></table>`}
  `);
};

window.__setUserStatus = async (uid, status) => {
  const reason = status === "REJECTED" || status === "SUSPENDED"
    ? (prompt(`Reason for ${status}:`, "") ?? "")
    : "";
  try {
    await updateDoc(doc(db, "users", uid), {
      status,
      statusReason: reason.slice(0, 300),
      updatedAt: serverTimestamp()
    });
    await logAdminAction(`USER_${status}`, "users", uid, `Status set to ${status}. ${reason}`);
    toast(`User status updated to ${status}`);
  } catch (e) {
    toast(`Error: ${e.message}`);
  }
};

window.__extendUser = async (uid, days) => {
  const u = state.users.find((x) => x.id === uid);
  if (!u) return;
  const custom = prompt(`Add how many days for ${u.fullName}?`, String(days));
  const addDays = parseInt(custom, 10);
  if (!addDays || addDays < 1) return;
  const base = toDate(u.subscriptionExpiryAt);
  const startDate = base && base.getTime() > Date.now() ? base : new Date();
  const newExpiry = new Date(startDate.getTime() + addDays * 86400000);
  try {
    const batch = writeBatch(db);
    batch.update(doc(db, "users", uid), {
      status: "APPROVED",
      statusReason: "",
      activePlanId: u.activePlanId || "manual",
      activePlanName: u.activePlanName || `Manual (${addDays}d)`,
      subscriptionStartAt: u.subscriptionStartAt || serverTimestamp(),
      subscriptionExpiryAt: Timestamp.fromDate(newExpiry),
      subscriptionStatus: "ACTIVE",
      updatedAt: serverTimestamp()
    });
    const subRef = doc(collection(db, "subscriptions"));
    batch.set(subRef, {
      userId: uid,
      userName: u.fullName || "Member",
      userEmail: u.email || "",
      planId: u.activePlanId || "manual",
      planName: u.activePlanName || `Manual Extension (${addDays}d)`,
      paymentId: "",
      amountBdt: 0,
      paymentStatus: "MANUAL",
      status: "ACTIVE",
      startAt: Timestamp.fromDate(new Date()),
      expiryAt: Timestamp.fromDate(newExpiry),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    await batch.commit();
    await logAdminAction("EXTEND_SUBSCRIPTION", "users", uid, `Extended by ${addDays} days until ${newExpiry.toISOString()}`);
    toast(`Extended subscription by ${addDays} days.`);
  } catch (e) {
    toast(`Error: ${e.message}`);
  }
};

window.__deleteUser = async (uid) => {
  if (!confirm("Permanently delete this user document? This cannot be undone.")) return;
  try {
    await deleteDoc(doc(db, "users", uid));
    await logAdminAction("DELETE_USER", "users", uid, "User document deleted by admin");
    $("modal-overlay").classList.add("hidden");
    toast("User deleted.");
  } catch (e) {
    toast(`Error: ${e.message}`);
  }
};

// ---- LIVE MONITORING ----
function renderLive() {
  const winSecs = Math.round(getHeartbeatWindowMs() / 1000);
  $("heartbeat-window-label").textContent = `Online window: last ${winSecs}s`;
  const onlineUsers = state.users.filter((u) => isUserOnline(u));
  const offlineUsers = state.users.filter((u) => !isUserOnline(u));
  const activeSessions = state.sessions.filter((s) => s.active && toDate(s.lastHeartbeatAt) && Date.now() - toDate(s.lastHeartbeatAt).getTime() <= getHeartbeatWindowMs());

  $("live-kpis").innerHTML = [
    ["Currently Online", onlineUsers.length, "green"],
    ["Offline / Disconnected", offlineUsers.length, "red"],
    ["Active Sessions", activeSessions.length, "cyan"]
  ].map(([l, v, c]) => `<div class="kpi-card"><div class="kpi-label">${esc(l)}</div><div class="kpi-value ${c}">${v}</div></div>`).join("");

  $("live-users-table").innerHTML = state.users.length === 0
    ? `<p class="muted">No users registered yet.</p>`
    : `<table><thead><tr><th>Member</th><th>Presence</th><th>Last Heartbeat</th><th>Device</th><th>App Ver</th><th>Subscription</th></tr></thead><tbody>` +
      [...state.users].sort((a, b) => (toDate(b.lastHeartbeatAt)?.getTime() || 0) - (toDate(a.lastHeartbeatAt)?.getTime() || 0))
      .map((u) => {
        const online = isUserOnline(u);
        return `<tr>
          <td><strong>${esc(u.fullName)}</strong><br><span class="muted">${esc(u.email)}</span></td>
          <td>${pill(online ? "ONLINE" : "OFFLINE", online ? "online" : "offline")}</td>
          <td>${fmtDate(u.lastHeartbeatAt)}</td>
          <td>${esc(u.lastDeviceModel || "—")}<br><span class="muted">${esc(u.lastAndroidVersion || "")}</span></td>
          <td><code>${esc(u.lastAppVersion || "—")}</code></td>
          <td>${pill(isSubActive(u) ? "ACTIVE" : u.subscriptionStatus, isSubActive(u) ? "active" : u.subscriptionStatus)}</td>
        </tr>`;
      }).join("") + `</tbody></table>`;

  $("sessions-table").innerHTML = state.sessions.length === 0
    ? `<p class="muted">No login sessions recorded yet.</p>`
    : `<table><thead><tr><th>User</th><th>Device</th><th>App</th><th>Started</th><th>Last Heartbeat</th><th>Active</th></tr></thead><tbody>` +
      [...state.sessions].sort((a, b) => (toDate(b.lastHeartbeatAt)?.getTime() || 0) - (toDate(a.lastHeartbeatAt)?.getTime() || 0))
      .slice(0, 30)
      .map((s) => `<tr>
        <td>${esc(s.userName)}<br><span class="muted">${esc(s.userEmail)}</span></td>
        <td>${esc(s.deviceModel)}</td>
        <td><code>${esc(s.appVersion)}</code></td>
        <td>${fmtDate(s.startedAt)}</td>
        <td>${fmtDate(s.lastHeartbeatAt)}</td>
        <td>${pill(s.active ? "ACTIVE" : "ENDED", s.active ? "online" : "offline")}</td>
      </tr>`).join("") + `</tbody></table>`;
}

// ---- PAYMENTS ----
$("payment-status-filter").addEventListener("change", renderPayments);
$("payment-search").addEventListener("input", renderPayments);

function renderPayments() {
  const sf = $("payment-status-filter").value;
  const q = $("payment-search").value.trim().toLowerCase();
  const rows = state.payments
    .filter((p) => sf === "ALL" || p.status === sf)
    .filter((p) => !q || `${p.transactionId} ${p.senderNumber} ${p.userEmail} ${p.userName}`.toLowerCase().includes(q))
    .sort((a, b) => (toDate(b.createdAt)?.getTime() || 0) - (toDate(a.createdAt)?.getTime() || 0));

  $("payments-table").innerHTML = rows.length === 0
    ? `<p class="muted">No payment submissions match this filter.</p>`
    : `<table><thead><tr><th>User</th><th>Plan</th><th>Method / Sender</th><th>TrxID</th><th>Amount</th><th>Status</th><th>Actions</th></tr></thead><tbody>` +
      rows.map((p) => `<tr>
        <td><strong>${esc(p.userName)}</strong><br><span class="muted">${esc(p.userEmail)}</span></td>
        <td>${esc(p.planName)}<br><span class="muted">${esc(p.durationDays)} days</span></td>
        <td>${esc(p.method)}<br><span class="muted">${esc(p.senderNumber)}</span></td>
        <td><code>${esc(p.transactionId)}</code></td>
        <td><strong>৳${esc(p.amountBdt)}</strong></td>
        <td>${pill(p.status, p.status)}${p.adminNote ? `<br><span class="muted">${esc(p.adminNote)}</span>` : ""}</td>
        <td class="actions-row">
          ${p.status === "PENDING" ? `
            <button class="btn btn-success btn-sm" onclick="window.__approvePayment('${esc(p.id)}')">Approve</button>
            <button class="btn btn-danger btn-sm" onclick="window.__rejectPayment('${esc(p.id)}')">Reject</button>
          ` : `<span class="muted">By ${esc(p.reviewedBy || "Admin")}</span>`}
        </td>
      </tr>`).join("") + `</tbody></table>`;
}

window.__approvePayment = async (paymentId) => {
  const p = state.payments.find((x) => x.id === paymentId);
  if (!p) return;
  const note = prompt("Internal / confirmation note (optional):", "Verified via mobile banking statement") ?? "";
  const u = state.users.find((x) => x.id === p.userId);
  const existingExp = u ? toDate(u.subscriptionExpiryAt) : null;
  const baseDate = existingExp && existingExp.getTime() > Date.now() ? existingExp : new Date();
  const durationDays = Number(p.durationDays || 30);
  const expiryDate = new Date(baseDate.getTime() + durationDays * 86400000);

  try {
    const batch = writeBatch(db);
    batch.update(doc(db, "payments", paymentId), {
      status: "APPROVED",
      adminNote: note.slice(0, 500),
      reviewedBy: state.user.email || "admin",
      reviewedAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    if (u) {
      batch.update(doc(db, "users", p.userId), {
        status: "APPROVED",
        statusReason: "",
        activePlanId: p.planId,
        activePlanName: p.planName,
        subscriptionStartAt: existingExp && existingExp.getTime() > Date.now() ? u.subscriptionStartAt : serverTimestamp(),
        subscriptionExpiryAt: Timestamp.fromDate(expiryDate),
        subscriptionStatus: "ACTIVE",
        updatedAt: serverTimestamp()
      });
    }
    const subRef = doc(collection(db, "subscriptions"));
    batch.set(subRef, {
      userId: p.userId,
      userName: p.userName || "",
      userEmail: p.userEmail || "",
      planId: p.planId,
      planName: p.planName,
      paymentId: p.id,
      amountBdt: Number(p.amountBdt || 0),
      paymentStatus: "PAID",
      status: "ACTIVE",
      startAt: Timestamp.fromDate(baseDate),
      expiryAt: Timestamp.fromDate(expiryDate),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    await batch.commit();
    await logAdminAction("APPROVE_PAYMENT", "payments", paymentId, `Approved ৳${p.amountBdt} (${p.transactionId}) for ${p.userEmail}`);
    toast("Payment approved & subscription activated!");
  } catch (e) {
    toast(`Approval failed: ${e.message}`);
  }
};

window.__rejectPayment = async (paymentId) => {
  const p = state.payments.find((x) => x.id === paymentId);
  if (!p) return;
  const note = prompt("Reason for rejecting this payment:", "Transaction ID not found / amount mismatch");
  if (note === null) return;
  try {
    const batch = writeBatch(db);
    batch.update(doc(db, "payments", paymentId), {
      status: "REJECTED",
      adminNote: note.slice(0, 500),
      reviewedBy: state.user.email || "admin",
      reviewedAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    const u = state.users.find((x) => x.id === p.userId);
    if (u && u.status === "PAYMENT_PENDING") {
      batch.update(doc(db, "users", p.userId), {
        status: "REJECTED",
        statusReason: note.slice(0, 300),
        subscriptionStatus: "NONE",
        updatedAt: serverTimestamp()
      });
    }
    await batch.commit();
    await logAdminAction("REJECT_PAYMENT", "payments", paymentId, `Rejected ${p.transactionId}: ${note}`);
    toast("Payment rejected.");
  } catch (e) {
    toast(`Reject failed: ${e.message}`);
  }
};

// ---- PLANS ----
$("plan-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const id = $("plan-id").value || safeId(`plan_${$("plan-name").value.toLowerCase()}_${Date.now()}`);
  const features = $("plan-features").value.split(",").map((s) => s.trim()).filter(Boolean).slice(0, 10);
  const existing = state.plans.find((x) => x.id === id);
  const payload = {
    name: $("plan-name").value.trim(),
    durationDays: Number($("plan-days").value),
    priceBdt: Number($("plan-price").value),
    currency: "BDT",
    description: $("plan-desc").value.trim(),
    features,
    active: $("plan-active").checked,
    sortOrder: Number($("plan-sort").value || 0),
    updatedAt: serverTimestamp()
  };
  try {
    if (existing) await updateDoc(doc(db, "subscription_plans", id), payload);
    else await setDoc(doc(db, "subscription_plans", id), { ...payload, createdAt: serverTimestamp() });
    await logAdminAction("SAVE_PLAN", "subscription_plans", id, payload.name);
    $("plan-form").reset();
    $("plan-id").value = "";
    toast("Plan saved.");
  } catch (err) { toast(`Error: ${err.message}`); }
});
$("btn-plan-reset").addEventListener("click", () => { $("plan-form").reset(); $("plan-id").value = ""; });

function renderPlans() {
  const rows = [...state.plans].sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
  $("plans-table").innerHTML = rows.length === 0
    ? `<p class="muted">No plans configured. Click "Initialize Defaults" in the header to create Monthly, 3 Months, 6 Months, and Yearly plans.</p>`
    : `<table><thead><tr><th>Name</th><th>Duration</th><th>Price</th><th>Active</th><th>Actions</th></tr></thead><tbody>` +
      rows.map((p) => `<tr>
        <td><strong>${esc(p.name)}</strong><br><span class="muted">${esc(p.description)}</span></td>
        <td>${p.durationDays} days</td>
        <td><strong>৳${p.priceBdt}</strong></td>
        <td>${pill(p.active ? "ACTIVE" : "HIDDEN", p.active ? "active" : "offline")}</td>
        <td class="actions-row">
          <button class="btn btn-outline btn-sm" onclick="window.__editPlan('${esc(p.id)}')">Edit</button>
          <button class="btn btn-danger btn-sm" onclick="window.__deletePlan('${esc(p.id)}')">Delete</button>
        </td>
      </tr>`).join("") + `</tbody></table>`;
}
window.__editPlan = (id) => {
  const p = state.plans.find((x) => x.id === id);
  if (!p) return;
  $("plan-id").value = p.id;
  $("plan-name").value = p.name;
  $("plan-days").value = p.durationDays;
  $("plan-price").value = p.priceBdt;
  $("plan-sort").value = p.sortOrder || 0;
  $("plan-desc").value = p.description || "";
  $("plan-features").value = (p.features || []).join(", ");
  $("plan-active").checked = Boolean(p.active);
};
window.__deletePlan = async (id) => {
  if (!confirm("Delete this subscription plan?")) return;
  await deleteDoc(doc(db, "subscription_plans", id));
  await logAdminAction("DELETE_PLAN", "subscription_plans", id, "Deleted plan");
  toast("Plan deleted.");
};

// ---- PAYMENT METHODS ----
$("method-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const provider = $("method-provider").value;
  const id = $("method-id").value || provider.toLowerCase();
  const existing = state.methods.find((x) => x.id === id);
  const sortMap = { BKASH: 1, NAGAD: 2, ROCKET: 3 };
  const payload = {
    provider,
    label: $("method-label").value.trim(),
    accountNumber: $("method-number").value.trim(),
    accountType: $("method-type").value.trim() || "Personal",
    instructions: $("method-instructions").value.trim(),
    active: $("method-active").checked,
    sortOrder: sortMap[provider] || 10,
    updatedAt: serverTimestamp()
  };
  try {
    if (existing) await updateDoc(doc(db, "payment_methods", id), payload);
    else await setDoc(doc(db, "payment_methods", id), { ...payload, createdAt: serverTimestamp() });
    await logAdminAction("SAVE_PAYMENT_METHOD", "payment_methods", id, `${provider} ${payload.accountNumber}`);
    $("method-form").reset();
    $("method-id").value = "";
    toast("Payment method saved.");
  } catch (err) { toast(`Error: ${err.message}`); }
});
$("btn-method-reset").addEventListener("click", () => { $("method-form").reset(); $("method-id").value = ""; });

function renderMethods() {
  const rows = [...state.methods].sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
  $("methods-table").innerHTML = rows.length === 0
    ? `<p class="muted">No payment methods configured yet.</p>`
    : `<table><thead><tr><th>Provider</th><th>Number</th><th>Type</th><th>Active</th><th>Actions</th></tr></thead><tbody>` +
      rows.map((m) => `<tr>
        <td><strong>${esc(m.label)}</strong> (${esc(m.provider)})</td>
        <td><code>${esc(m.accountNumber)}</code></td>
        <td>${esc(m.accountType)}</td>
        <td>${pill(m.active ? "ACTIVE" : "OFF", m.active ? "active" : "offline")}</td>
        <td class="actions-row">
          <button class="btn btn-outline btn-sm" onclick="window.__editMethod('${esc(m.id)}')">Edit</button>
          <button class="btn btn-danger btn-sm" onclick="window.__deleteMethod('${esc(m.id)}')">Delete</button>
        </td>
      </tr>`).join("") + `</tbody></table>`;
}
window.__editMethod = (id) => {
  const m = state.methods.find((x) => x.id === id);
  if (!m) return;
  $("method-id").value = m.id;
  $("method-provider").value = m.provider;
  $("method-label").value = m.label;
  $("method-number").value = m.accountNumber;
  $("method-type").value = m.accountType;
  $("method-instructions").value = m.instructions || "";
  $("method-active").checked = Boolean(m.active);
};
window.__deleteMethod = async (id) => {
  if (!confirm("Delete this payment method?")) return;
  await deleteDoc(doc(db, "payment_methods", id));
  toast("Deleted.");
};

// ---- ANNOUNCEMENTS ----
$("announcement-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    const ref = await addDoc(collection(db, "announcements"), {
      title: $("ann-title").value.trim(),
      message: $("ann-message").value.trim(),
      severity: $("ann-severity").value,
      active: $("ann-active").checked,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    await logAdminAction("CREATE_ANNOUNCEMENT", "announcements", ref.id, $("ann-title").value.trim());
    $("announcement-form").reset();
    toast("Announcement published!");
  } catch (err) { toast(`Error: ${err.message}`); }
});

function renderAnnouncements() {
  $("announcements-table").innerHTML = state.announcements.length === 0
    ? `<p class="muted">No announcements yet.</p>`
    : `<table><thead><tr><th>Title</th><th>Severity</th><th>Active</th><th>Actions</th></tr></thead><tbody>` +
      state.announcements.map((a) => `<tr>
        <td><strong>${esc(a.title)}</strong><br><span class="muted">${esc(a.message)}</span></td>
        <td>${pill(a.severity, a.severity)}</td>
        <td>${pill(a.active ? "LIVE" : "HIDDEN", a.active ? "active" : "offline")}</td>
        <td class="actions-row">
          <button class="btn btn-outline btn-sm" onclick="window.__toggleAnn('${esc(a.id)}',${!a.active})">${a.active ? "Hide" : "Show"}</button>
          <button class="btn btn-danger btn-sm" onclick="window.__deleteAnn('${esc(a.id)}')">Delete</button>
        </td>
      </tr>`).join("") + `</tbody></table>`;
}
window.__toggleAnn = async (id, active) => {
  await updateDoc(doc(db, "announcements", id), { active, updatedAt: serverTimestamp() });
};
window.__deleteAnn = async (id) => {
  await deleteDoc(doc(db, "announcements", id));
  toast("Announcement removed.");
};

// ---- SETTINGS, ADMINS & LOGS ----
function populateSettingsForm() {
  const s = state.settings;
  if (!s) return;
  $("set-app-name").value = s.appName || "SOHAN DIAMOND STORE";
  $("set-owner-name").value = s.ownerName || "MD SOHAN MONDOL";
  $("set-support").value = s.supportContact || "";
  $("set-heartbeat").value = s.heartbeatWindowSeconds || 120;
  $("set-min-ver").value = s.minAppVersionCode || 1;
  $("set-latest-ver").value = s.latestAppVersionCode || 1;
  $("set-latest-name").value = s.latestAppVersionName || "1.0";
  $("set-update-url").value = s.updateDownloadUrl || "";
  $("set-pay-inst").value = s.paymentInstructions || "";
  $("set-maint-msg").value = s.maintenanceMessage || "";
  $("set-maint-mode").checked = Boolean(s.maintenanceMode);
}

$("settings-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    await setDoc(doc(db, "app_settings", "global"), buildGlobalSettingsPayload(state.settings, {
      appName: $("set-app-name").value.trim(),
      ownerName: $("set-owner-name").value.trim(),
      supportContact: $("set-support").value.trim(),
      maintenanceMode: $("set-maint-mode").checked,
      maintenanceMessage: $("set-maint-msg").value.trim(),
      minAppVersionCode: Number($("set-min-ver").value || 1),
      latestAppVersionCode: Number($("set-latest-ver").value || 1),
      latestAppVersionName: $("set-latest-name").value.trim() || "1.0",
      updateDownloadUrl: $("set-update-url").value.trim(),
      heartbeatWindowSeconds: Number($("set-heartbeat").value || 120),
      paymentInstructions: $("set-pay-inst").value.trim()
    }));
    await logAdminAction("UPDATE_SETTINGS", "app_settings", "global", "Updated global system settings");
    toast("Settings saved!");
  } catch (err) { toast(`Error: ${err.message}`); }
});

$("admin-user-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const uid = $("adm-uid").value.trim();
  try {
    await setDoc(doc(db, "admin_users", uid), {
      email: $("adm-email").value.trim(),
      displayName: $("adm-name").value.trim(),
      role: $("adm-role").value,
      active: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    await logAdminAction("ADD_ADMIN", "admin_users", uid, $("adm-email").value.trim());
    $("admin-user-form").reset();
    toast("Admin account authorized!");
  } catch (err) { toast(`Owner-only action failed: ${err.message}`); }
});

function renderAdmins() {
  $("admins-table").innerHTML = state.admins.length === 0
    ? `<p class="muted">Primary owner (${esc(OWNER_EMAIL)}) is active via verified email rule.</p>`
    : `<table><thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Active</th><th>Actions</th></tr></thead><tbody>` +
      state.admins.map((a) => `<tr>
        <td>${esc(a.displayName)}</td>
        <td>${esc(a.email)}</td>
        <td>${pill(a.role, "info")}</td>
        <td>${pill(a.active ? "ACTIVE" : "OFF", a.active ? "active" : "offline")}</td>
        <td><button class="btn btn-danger btn-sm" onclick="window.__removeAdmin('${esc(a.id)}')">Remove</button></td>
      </tr>`).join("") + `</tbody></table>`;
}
window.__removeAdmin = async (id) => {
  if (!confirm("Revoke admin access?")) return;
  try {
    await deleteDoc(doc(db, "admin_users", id));
    await logAdminAction("REMOVE_ADMIN", "admin_users", id, "Revoked admin access");
    toast("Admin removed.");
  } catch (err) { toast(`Error: ${err.message}`); }
};

function renderLogs() {
  const rows = [...state.logs].sort((a, b) => (toDate(b.createdAt)?.getTime() || 0) - (toDate(a.createdAt)?.getTime() || 0)).slice(0, 60);
  $("logs-table").innerHTML = rows.length === 0
    ? `<p class="muted">No admin activity logged yet.</p>`
    : `<table><thead><tr><th>Time</th><th>Admin</th><th>Action</th><th>Target</th><th>Details</th></tr></thead><tbody>` +
      rows.map((l) => `<tr>
        <td>${fmtDate(l.createdAt)}</td>
        <td>${esc(l.adminEmail)}</td>
        <td><code>${esc(l.action)}</code></td>
        <td>${esc(l.targetType)}/${esc(l.targetId)}</td>
        <td>${esc(l.details)}</td>
      </tr>`).join("") + `</tbody></table>`;
}

// One-click initializer for brand-new database
$("btn-seed-defaults").addEventListener("click", async () => {
  if (!confirm("Initialize default Subscription Plans (Monthly/3M/6M/Yearly), bKash/Nagad/Rocket placeholders, and global App Settings?")) return;
  try {
    const batch = writeBatch(db);
    const defaultPlans = [
      ["plan_monthly", "Monthly", 30, 300, 1, "30 days full Virtual Space companion access."],
      ["plan_3months", "3 Months", 90, 800, 2, "90 days access with savings for active hosts."],
      ["plan_6months", "6 Months", 180, 1500, 3, "180 days premium multi-account management."],
      ["plan_yearly", "Yearly", 365, 2800, 4, "Best value full-year subscription access."]
    ];
    for (const [id, name, days, price, sort, desc] of defaultPlans) {
      batch.set(doc(db, "subscription_plans", id), {
        name, durationDays: days, priceBdt: price, currency: "BDT", description: desc,
        features: ["BIGO LIVE & Lite Launcher", "Dual Apps & Work Profile Setup", "Custom Account Shortcuts", "Priority Owner Support"],
        active: true, sortOrder: sort, createdAt: serverTimestamp(), updatedAt: serverTimestamp()
      });
    }
    const defaultMethods = [
      ["bkash", "BKASH", "bKash Personal", "01700000000", "Send Money to this Personal number, then submit TrxID in the app.", 1],
      ["nagad", "NAGAD", "Nagad Personal", "01800000000", "Send Money to this Personal number, then submit TrxID in the app.", 2],
      ["rocket", "ROCKET", "Rocket Personal", "01900000000", "Send Money to this Personal number, then submit TrxID in the app.", 3]
    ];
    for (const [id, provider, label, num, inst, sort] of defaultMethods) {
      batch.set(doc(db, "payment_methods", id), {
        provider, label, accountNumber: num, accountType: "Personal", instructions: inst,
        active: true, sortOrder: sort, createdAt: serverTimestamp(), updatedAt: serverTimestamp()
      });
    }
    batch.set(doc(db, "app_settings", "global"), buildGlobalSettingsPayload(state.settings, {
      appName: "SOHAN DIAMOND STORE",
      ownerName: "MD SOHAN MONDOL",
      supportContact: "WhatsApp: 01410590555",
      paymentInstructions: "Update placeholder payment numbers in Payment Methods before onboarding customers."
    }));
    await batch.commit();
    await logAdminAction("INIT_DEFAULTS", "system", "global", "Initialized default plans, payment methods, and Sohan Diamond Store settings");
    toast("Defaults initialized! Please update your real bKash/Nagad/Rocket numbers in Payment Methods.");
  } catch (err) {
    toast(`Failed: ${err.message}`);
  }
});
