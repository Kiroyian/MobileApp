const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_001";
const BOB_UID = "bob_user_002";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function sampleTransaction(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    title: "Whole Foods Market",
    amount: 64.5,
    type: "EXPENSE",
    category: "Groceries",
    monthKey: "2026-12",
    dayOfMonth: 18,
    dateMillis: now.getTime(),
    notes: "Weekly produce and essentials",
    source: "RECEIPT_SCAN",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function sampleBudget(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    monthKey: "2026-12",
    category: "Groceries",
    limitAmount: 450.0,
    alertPercent: 80,
    alertsEnabled: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function sampleSettings(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    displayName: "Alice",
    currencyCode: "USD",
    overallAlertsEnabled: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("budgets").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1")
      .set(sampleTransaction(ALICE_UID))
  );
});

test("Owner can list empty subcollections and perform valid transaction CRUD", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txCol = aliceDb.collection("users").doc(ALICE_UID).collection("transactions");

  // Empty list query matches repository observeTransactions()
  await assertSucceeds(txCol.orderBy("dateMillis", "desc").get());

  // Valid create (no @DocumentId id field)
  await assertSucceeds(txCol.doc("tx_001").set(sampleTransaction(ALICE_UID)));

  // Valid create without optional notes field
  const noNotes = sampleTransaction(ALICE_UID);
  delete noNotes.notes;
  await assertSucceeds(txCol.doc("tx_002").set(noNotes));

  // Valid partial update (preserves createdAt and userId)
  await assertSucceeds(
    txCol.doc("tx_001").update({
      title: "Trader Joe's",
      amount: 72.15,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid delete
  await assertSucceeds(txCol.doc("tx_002").delete());
});

test("Rejects invalid transaction payloads, shadow fields, future timestamps, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txCol = aliceDb.collection("users").doc(ALICE_UID).collection("transactions");

  // Extra @DocumentId `id` field rejected
  await assertFails(txCol.doc("tx_bad_id").set(sampleTransaction(ALICE_UID, { id: "tx_bad_id" })));

  // Ghost field rejected
  await assertFails(txCol.doc("tx_ghost").set(sampleTransaction(ALICE_UID, { isVerified: true })));

  // Negative amount rejected
  await assertFails(txCol.doc("tx_neg").set(sampleTransaction(ALICE_UID, { amount: -10 })));

  // Future timestamp rejected
  await assertFails(
    txCol.doc("tx_future").set(
      sampleTransaction(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Spoofed userId rejected
  await assertFails(txCol.doc("tx_spoof").set(sampleTransaction(BOB_UID)));

  // Immutable createdAt mutation rejected
  await assertSucceeds(txCol.doc("tx_ok").set(sampleTransaction(ALICE_UID)));
  await assertFails(
    txCol.doc("tx_ok").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_a")
      .set(sampleTransaction(ALICE_UID));
    await adminDb.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-12__OVERALL")
      .set(sampleBudget(ALICE_UID, { category: "OVERALL", limitAmount: 2500 }));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_a").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_a").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("budgets").doc("2026-12__OVERALL").get());
});

test("Owner can manage monthly budgets and user settings with valid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const budgetsCol = aliceDb.collection("users").doc(ALICE_UID).collection("budgets");
  const settingsDoc = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("prefs");

  await assertSucceeds(budgetsCol.doc("2026-12__Groceries").set(sampleBudget(ALICE_UID)));
  await assertSucceeds(
    budgetsCol.doc("2026-12__OVERALL").set(
      sampleBudget(ALICE_UID, { category: "OVERALL", limitAmount: 3000 })
    )
  );
  await assertSucceeds(
    budgetsCol.doc("2026-12__Groceries").update({
      limitAmount: 500,
      alertPercent: 85,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Out-of-bounds alertPercent rejected
  await assertFails(
    budgetsCol.doc("2026-12__Dining").set(sampleBudget(ALICE_UID, { category: "Dining", alertPercent: 20 }))
  );

  // Settings create + update
  await assertSucceeds(settingsDoc.set(sampleSettings(ALICE_UID)));
  await assertSucceeds(
    settingsDoc.update({
      currencyCode: "EUR",
      overallAlertsEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(settingsDoc.update({ currencyCode: "INVALID", updatedAt: new Date(Date.now() - 400) }));
});
