const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_sohan";
const OWNER_EMAIL = "singer.sohanbd@gmail.com";
const ALICE_UID = "alice_user";
const BOB_UID = "bob_user";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

const validUserPayload = (uid, email = "alice@gmail.com") => ({
  uid,
  fullName: "Alice Rahman",
  email,
  mobileNumber: "",
  status: "PENDING",
  statusReason: "",
  profileComplete: false,
  activePlanId: "",
  activePlanName: "",
  subscriptionStatus: "NONE",
  lastDeviceModel: "Samsung SM-A546E",
  lastAndroidVersion: "Android 14",
  lastAppVersion: "1.0",
  lastLoginAt: new Date(Date.now() - 1000),
  lastHeartbeatAt: new Date(Date.now() - 1000),
  createdAt: new Date(Date.now() - 2000),
  updatedAt: new Date(Date.now() - 1000),
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("subscription_plans").get());
  await assertFails(unauth.collection("payments").get());
});

test("User can create PENDING profile but cannot self-approve or list other users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertFails(aliceDb.collection("users").get()); // PII protection
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({
    status: "APPROVED",
    subscriptionStatus: "ACTIVE",
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("User can complete registration and submit PENDING payment only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).update({
    fullName: "Alice Rahman",
    mobileNumber: "01712345678",
    profileComplete: true,
    updatedAt: new Date(Date.now() - 500),
  }));

  await assertSucceeds(aliceDb.collection("payments").doc("pay_1").set({
    userId: ALICE_UID,
    userName: "Alice Rahman",
    userEmail: "alice@gmail.com",
    planId: "plan_monthly",
    planName: "Monthly",
    durationDays: 30,
    method: "BKASH",
    transactionId: "BL94X2K8QP",
    senderNumber: "01712345678",
    amountBdt: 300,
    status: "PENDING",
    adminNote: "",
    reviewedBy: "",
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Self-approval must fail
  await assertFails(aliceDb.collection("payments").doc("pay_1").update({
    status: "APPROVED",
    reviewedBy: ALICE_UID,
    updatedAt: new Date(Date.now() - 500),
  }));

  // Filtered own query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("payments").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("payments").get());
});

test("Cross-user isolation blocks Bob from reading Alice's user doc or shortcuts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("shortcuts").doc("sc_1").set({
    label: "BIGO Second",
    mode: "DUAL_APP",
    packageName: "sg.bigo.live",
    note: "Secondary host",
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shortcuts").get());
});

test("Verified owner can manage users, payments, and plans; unverified spoofed email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: OWNER_EMAIL, email_verified: false }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await assertFails(spoofDb.collection("users").get());
  await assertSucceeds(ownerDb.collection("users").get());
  await assertSucceeds(ownerDb.collection("subscription_plans").doc("plan_monthly").set({
    name: "Monthly",
    durationDays: 30,
    priceBdt: 300,
    currency: "BDT",
    description: "30 day access",
    features: ["BIGO Launcher"],
    active: true,
    sortOrder: 1,
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));
});

test("User can get non-existent own user_devices doc and create/update it, while Bob is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();
  const deviceId = `${ALICE_UID}_sdk_gphone64_arm64`;

  // Existence check before first write must succeed for owner-prefixed ID
  await assertSucceeds(aliceDb.collection("user_devices").doc(deviceId).get());
  // Bob cannot probe or read Alice's device doc ID
  await assertFails(bobDb.collection("user_devices").doc(deviceId).get());

  await assertSucceeds(aliceDb.collection("user_devices").doc(deviceId).set({
    userId: ALICE_UID,
    deviceModel: "Google sdk_gphone64_arm64",
    manufacturer: "Google",
    androidVersion: "16",
    sdkInt: 36,
    appVersion: "1.0",
    workProfileSupported: true,
    dualAppBrand: "Google",
    bigoInstalled: false,
    bigoLiteInstalled: false,
    lastSeenAt: new Date(Date.now() - 1000),
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));

  await assertFails(bobDb.collection("user_devices").doc(deviceId).get());
});

test("Only admin can create user notifications; owner can read, mark read, and delete while Bob is denied", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();
  const notifPath = aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1");

  // Regular user cannot create a notification
  await assertFails(notifPath.set({
    title: "Fake Alert",
    message: "Spoofed notification",
    category: "INFO",
    read: false,
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Admin can send notification to Alice
  await assertSucceeds(ownerDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
    title: "Payment Approved",
    message: "Your subscription is now active.",
    category: "PAYMENT",
    read: false,
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Cross-user read is blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").get());

  // Alice can read and toggle read status only
  await assertSucceeds(notifPath.get());
  await assertFails(notifPath.update({ title: "Tampered", updatedAt: new Date(Date.now() - 500) }));
  await assertSucceeds(notifPath.update({ read: true, updatedAt: new Date(Date.now() - 500) }));
  await assertSucceeds(notifPath.delete());
});

test("Diamond packages are readable by signed-in users but writable only by admins", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();

  const pkg = {
    name: "100 Diamonds",
    diamondQuantity: 100,
    botxCustomerPriceBdt: 252,
    useIndividualMargin: false,
    individualMarginBdt: 0,
    finalSellingPriceBdt: 272,
    botxProductCode: "BIGO_100",
    active: true,
    sortOrder: 1,
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  };

  await assertFails(aliceDb.collection("diamond_packages").doc("pkg_100").set(pkg));
  await assertSucceeds(ownerDb.collection("diamond_packages").doc("pkg_100").set(pkg));
  await assertSucceeds(aliceDb.collection("diamond_packages").doc("pkg_100").get());
});

test("Diamond orders enforce immutable snapshots, prevent self-approval, and block double completion", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();

  const order = {
    userId: ALICE_UID,
    userName: "Alice",
    userEmail: "alice@gmail.com",
    packageId: "pkg_100",
    packageName: "100 Diamonds",
    diamondQuantity: 100,
    baseCustomerPriceBdt: 252,
    marginBdt: 20,
    finalPriceBdt: 272,
    bigoId: "123456789",
    bigoAccountName: "",
    bigoVerificationStatus: "UNVERIFIED_API_PENDING",
    paymentMethod: "BKASH",
    transactionId: "BLX123456",
    senderNumber: "01712345678",
    paidAmountBdt: 272,
    status: "PAYMENT_SUBMITTED",
    adminNote: "",
    rejectionReason: "",
    reviewedBy: "",
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  };

  // Client cannot forge VERIFIED account name or mismatched price math
  await assertFails(aliceDb.collection("diamond_orders").doc("ord_bad").set({ ...order, bigoVerificationStatus: "VERIFIED", bigoAccountName: "Fake" }));
  await assertFails(aliceDb.collection("diamond_orders").doc("ord_bad2").set({ ...order, finalPriceBdt: 100 }));

  // Valid order creation succeeds
  await assertSucceeds(aliceDb.collection("diamond_orders").doc("ord_1").set(order));
  // Cross-user read denied
  await assertFails(bobDb.collection("diamond_orders").doc("ord_1").get());
  // Self-approval denied
  await assertFails(aliceDb.collection("diamond_orders").doc("ord_1").update({ status: "COMPLETED", updatedAt: new Date(Date.now() - 500) }));

  // Admin cannot alter immutable price snapshot
  await assertFails(ownerDb.collection("diamond_orders").doc("ord_1").update({ finalPriceBdt: 999, updatedAt: new Date(Date.now() - 500) }));

  // Admin completes order once
  await assertSucceeds(ownerDb.collection("diamond_orders").doc("ord_1").update({
    status: "COMPLETED",
    adminNote: "Sent manually",
    reviewedBy: OWNER_EMAIL,
    reviewedAt: new Date(Date.now() - 500),
    completedAt: new Date(Date.now() - 500),
    updatedAt: new Date(Date.now() - 500),
  }));

  // Duplicate approval/mutation on COMPLETED order is rejected
  await assertFails(ownerDb.collection("diamond_orders").doc("ord_1").update({
    status: "COMPLETED",
    updatedAt: new Date(Date.now() - 400),
  }));
});

