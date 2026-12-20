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

test("Unauthenticated users cannot read or write profiles or backups", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      autoBackupEnabled: false,
      defaultQuality: 75,
      defaultPageSize: "A4",
      preferredLanguage: "en",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, and read own profile with valid Kotlin payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Mustakim",
      autoBackupEnabled: true,
      defaultQuality: 80,
      defaultPageSize: "A4",
      preferredLanguage: "bn",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(profileRef.get());
  await assertSucceeds(
    profileRef.update({
      preferredLanguage: "hi",
      defaultQuality: 65,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    profileRef.update({
      defaultQuality: 70,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can manage own backup metadata and list backups cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const backupsCol = aliceDb.collection("users").doc(ALICE_UID).collection("backups");

  // Empty list query succeeds
  await assertSucceeds(backupsCol.get());

  // Valid create mirroring BackupRepository.kt payload (no @DocumentId `id` field)
  await assertSucceeds(
    backupsCol.doc("bak_001").set({
      userId: ALICE_UID,
      fileName: "Invoice_2026.pdf",
      originalSizeBytes: 245760,
      pageCount: 4,
      sha256Hash: "e3b0c44298fc1c149afbf4c8996fb924",
      status: "SYNCED",
      toolAction: "COMPRESS",
      notes: "Compressed to 240 KB",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(backupsCol.get());
  await assertSucceeds(
    backupsCol.doc("bak_001").update({
      status: "RESTORED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject unexpected id field on create
  await assertFails(
    backupsCol.doc("bak_002").set({
      id: "bak_002",
      userId: ALICE_UID,
      fileName: "Bad.pdf",
      originalSizeBytes: 1000,
      pageCount: 1,
      sha256Hash: "12345678abcd",
      status: "SYNCED",
      toolAction: "MERGE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid status enum
  await assertFails(
    backupsCol.doc("bak_001").update({
      status: "HACKED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const bobDb = ctx.firestore();
    await bobDb.collection("users").doc(BOB_UID).collection("backups").doc("bob_bak").set({
      userId: BOB_UID,
      fileName: "Secret.pdf",
      originalSizeBytes: 50000,
      pageCount: 2,
      sha256Hash: "abcdef1234567890",
      status: "SYNCED",
      toolAction: "PROTECT",
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("backups").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("backups").doc("bob_bak").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("backups").doc("bob_bak").delete()
  );
});
