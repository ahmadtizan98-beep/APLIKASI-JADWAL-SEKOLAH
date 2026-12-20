const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_alhidayah";
const OTHER_UID = "other_user_456";
const WS_ID = "ws_alhidayah_main";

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

test("Unauthenticated users cannot read or write profiles or workspaces", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ADMIN_UID).get());
  await assertFails(unauthDb.collection("workspaces").doc(WS_ID).get());
  await assertFails(unauthDb.collection("workspaces").where("memberUids", "array-contains", ADMIN_UID).get());
});

test("Bootstrap admin profile creation succeeds; non-admin cannot self-assign ADMIN_UTAMA", async () => {
  const ts = new Date(Date.now() - 1000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "smpislamterpadualhidayah12@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "smpislamterpadualhidayah12@gmail.com",
      displayName: "Admin Al-Hidayah",
      systemRole: "ADMIN_UTAMA",
      activeWorkspaceId: WS_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const spoofDb = testEnv.authenticatedContext(OTHER_UID, {
    email: "smpislamterpadualhidayah12@gmail.com",
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      email: "smpislamterpadualhidayah12@gmail.com",
      displayName: "Spoofer",
      systemRole: "ADMIN_UTAMA",
      activeWorkspaceId: "ws_spoof",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Workspace owner CRUD on teachers, schedules, and auditLogs aligns with Kotlin payloads", async () => {
  const ts = new Date(Date.now() - 2000);
  const ownerDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  await assertSucceeds(
    ownerDb.collection("workspaces").doc(WS_ID).set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID],
      schoolSmpName: "SMP IT Al-Hidayah Mancak",
      schoolSmaName: "SMA Terpadu Al-Hidayah Mancak",
      foundationName: "Yayasan Al-Hidayah Mancak",
      schoolAddress: "Mancak, Serang, Banten",
      academicYear: "2026/2027",
      activeSemester: "GANJIL",
      effectiveDays: ["Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"],
      maxTeacherHoursPerDay: 8,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const teacherRef = ownerDb.collection("workspaces").doc(WS_ID).collection("teachers").doc("tch_1");
  await assertSucceeds(
    teacherRef.set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID],
      name: "Budi Santoso, S.Pd",
      code: "BS",
      unit: "SMP",
      maxHoursPerWeek: 24,
      maxHoursPerDay: 6,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost field / @DocumentId 'id' leakage
  await assertFails(
    ownerDb.collection("workspaces").doc(WS_ID).collection("teachers").doc("tch_bad").set({
      id: "tch_bad",
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID],
      name: "Ghost Field",
      code: "GF",
      unit: "SMP",
      maxHoursPerWeek: 24,
      maxHoursPerDay: 6,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    ownerDb.collection("workspaces").doc(WS_ID).collection("teachers").doc("tch_future").set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID],
      name: "Future Timestamp",
      code: "FT",
      unit: "SMP",
      maxHoursPerWeek: 24,
      maxHoursPerDay: 6,
      active: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid filtered list query matches Kotlin repository
  await assertSucceeds(
    ownerDb.collection("workspaces").doc(WS_ID).collection("teachers")
      .where("memberUids", "array-contains", ADMIN_UID)
      .get()
  );

  // Unfiltered list query is denied
  await assertFails(
    ownerDb.collection("workspaces").doc(WS_ID).collection("teachers").get()
  );

  // Audit log is append-only
  const logRef = ownerDb.collection("workspaces").doc(WS_ID).collection("auditLogs").doc("log_1");
  await assertSucceeds(
    logRef.set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID],
      action: "CREATE",
      entityType: "Teacher",
      entityId: "tch_1",
      summary: "Menambahkan guru Budi Santoso",
      actorName: "Admin Utama",
      actorRole: "ADMIN_UTAMA",
      createdAt: ts,
    })
  );
  await assertFails(logRef.update({ summary: "Tampered" }));
  await assertFails(logRef.delete());
});

test("Cross-user isolation blocks non-members from reading or writing another workspace", async () => {
  const ts = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("workspaces").doc(WS_ID).collection("teachers").doc("tch_1").set({
      ownerId: ADMIN_UID,
      memberUids: [ADMIN_UID],
      name: "Private Teacher",
      code: "PT",
      unit: "SMA",
      maxHoursPerWeek: 20,
      maxHoursPerDay: 6,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  await assertFails(otherDb.collection("workspaces").doc(WS_ID).collection("teachers").doc("tch_1").get());
  await assertFails(
    otherDb.collection("workspaces").doc(WS_ID).collection("teachers").doc("tch_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
