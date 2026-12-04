const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/goals`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/settings/preferences`).set({
      userId: ALICE_UID,
      currency: "MXN",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: Bob cannot read, write, or delete Alice's data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_1`).set({
      userId: ALICE_UID,
      type: "g",
      category: "Comida",
      amount: 250.5,
      date: "2026-12-03",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/transactions/tx_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/transactions/tx_1`).update({
      amount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/transactions/tx_1`).delete());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/transactions/tx_bob`).set({
      userId: BOB_UID,
      type: "g",
      category: "Comida",
      amount: 100,
      date: "2026-12-03",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Transactions: Kotlin-mirrored create, optional note, partial update, and security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_1`).set({
      userId: ALICE_UID,
      type: "g",
      category: "Comida",
      amount: 420.75,
      date: "2026-12-03",
      note: "Súper semanal",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_1`).update({
      amount: 450.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field (Shadow Update)
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_2`).set({
      id: "tx_2",
      userId: ALICE_UID,
      type: "i",
      category: "Sueldo",
      amount: 5000,
      date: "2026-12-03",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_1`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid amount or future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_bad_amt`).set({
      userId: ALICE_UID,
      type: "g",
      category: "Comida",
      amount: 0,
      date: "2026-12-03",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_future`).set({
      userId: ALICE_UID,
      type: "g",
      category: "Comida",
      amount: 50,
      date: "2026-12-03",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );
});

test("UserSettings & CategoryBudget: valid writes succeed, invalid currency or negative limit fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/settings/preferences`).set({
      userId: ALICE_UID,
      currency: "USD",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/settings/preferences`).update({
      currency: "EUR",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/settings/preferences`).update({
      currency: "BTC",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/budgets/week_comida`).set({
      userId: ALICE_UID,
      category: "Comida",
      granularity: "WEEK",
      limit: 1200,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/budgets/week_comida`).update({
      category: "Comida",
      granularity: "WEEK",
      limit: 1500,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/budgets/year_comida`).set({
      userId: ALICE_UID,
      category: "Comida",
      granularity: "YEAR",
      limit: 5000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/budgets/ropa`).set({
      userId: ALICE_UID,
      category: "Ropa",
      granularity: "MONTH",
      limit: -10,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("SavingsGoals & GoalEntries: parent existence check and deposits/withdrawals work", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Orphaned goalEntry must fail
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/goalEntries/entry_orphan`).set({
      userId: ALICE_UID,
      goalId: "missing_goal",
      date: "2026-12-03",
      amount: 500,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create goal then entry
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/goals/goal_1`).set({
      userId: ALICE_UID,
      name: "Fondo de emergencia",
      target: 15000,
      dueDate: "2027-06-01",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/goalEntries/entry_1`).set({
      userId: ALICE_UID,
      goalId: "goal_1",
      date: "2026-12-03",
      amount: 1200,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Withdrawal (negative amount) succeeds, zero amount fails
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/goalEntries/entry_2`).set({
      userId: ALICE_UID,
      goalId: "goal_1",
      date: "2026-12-03",
      amount: -200,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/goalEntries/entry_zero`).set({
      userId: ALICE_UID,
      goalId: "goal_1",
      date: "2026-12-03",
      amount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});
