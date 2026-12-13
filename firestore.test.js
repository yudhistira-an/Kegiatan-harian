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

test("Unauthenticated user: cannot read or write tasks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Rapat Pagi",
      description: "Sinkronisasi tim",
      category: "RAPAT",
      priority: "TINGGI",
      completed: false,
      reminderEnabled: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid create, toggle, edit, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1");

  await assertSucceeds(
    docRef.set({
      userId: ALICE_UID,
      title: "Siapkan laporan mingguan",
      description: "Rekap penjualan Q4",
      category: "LAPORAN",
      priority: "TINGGI",
      completed: false,
      reminderEnabled: true,
      reminderTimeMillis: Date.now() + 3600000,
      dueDateMillis: Date.now() + 7200000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Toggle completed action
  await assertSucceeds(
    docRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Full edit action
  await assertSucceeds(
    docRef.update({
      title: "Kirim laporan mingguan ke manajer",
      description: "Lampiran PDF sudah dicek",
      category: "KOORDINASI",
      priority: "SEDANG",
      completed: false,
      reminderEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List subcollection query
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get());

  // Delete own task
  await assertSucceeds(docRef.delete());
});

test("Security bounds: reject cross-user access, shadow fields, immutable createdAt, invalid enums, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const aliceTaskRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1");

  await assertSucceeds(
    aliceTaskRef.set({
      userId: ALICE_UID,
      title: "Agenda rapat",
      description: "",
      category: "RAPAT",
      priority: "SEDANG",
      completed: false,
      reminderEnabled: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read/write denied
  const bobRefToAlice = bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1");
  await assertFails(bobRefToAlice.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobRefToAlice.update({ completed: true, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobRefToAlice.delete());

  // Shadow field (@DocumentId `id` or ghost field) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      title: "Invalid ID field",
      description: "",
      category: "LAINNYA",
      priority: "RENDAH",
      completed: false,
      reminderEnabled: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceTaskRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid enum rejected
  await assertFails(
    aliceTaskRef.update({
      category: "INVALID_CAT",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceTaskRef.update({
      completed: true,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
