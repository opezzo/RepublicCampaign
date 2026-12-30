const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_commander";
const BOB_UID = "bob_commander";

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

test("Unauthenticated users are denied reads and writes across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("units").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("missions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("intel").get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      callsign: "CC-2224",
      credits: 500,
      salvage: 100,
      totalBattles: 0,
      victories: 0,
      orbitalWingRank: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create and partially update CommanderProfile; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      callsign: "Commander Cody",
      credits: 400,
      salvage: 50,
      totalBattles: 0,
      victories: 0,
      orbitalWingRank: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      credits: 650,
      totalBattles: 1,
      victories: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      credits: 999,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject cross-user read and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      credits: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can manage UnitProgression subcollection; invalid bounds and @DocumentId key fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const validUnit = {
    templateId: "arc_fordo",
    category: "SQUAD",
    level: 1,
    xp: 0,
    trainedWisdom: 0,
    trainedConstitution: 0,
    trainedStrength: 0,
    trainedCharisma: 0,
    equippedWeaponId: "wpn_dc17_dual",
    equippedArmorId: "arm_phase1_arc",
    equippedChipId: "chp_tactical_link",
    weaponRank: 1,
    armorRank: 1,
    chipRank: 1,
    selectedActiveId: "act_arc_barrage",
    selectedPassiveId: "pas_muunilinst_vet",
    activeRank: 1,
    passiveRank: 1,
    ultimateRank: 1,
    battlesFought: 0,
    deployedSlot: 0,
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_arc_fordo").set(validUnit)
  );

  // List subcollection succeeds for owner (including empty/populated)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("units").get());

  // Update training & XP
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_arc_fordo").update({
      level: 3,
      xp: 450,
      trainedStrength: 4,
      trainedWisdom: 2,
      battlesFought: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject level > 100
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_arc_fordo").update({
      level: 101,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject extra @DocumentId 'id' field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_invalid_id").set({
      id: "unit_invalid_id",
      ...validUnit,
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("units").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_arc_fordo").update({
      level: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can manage MissionProgress and CommanderIntel subcollections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("missions").doc("m_muunilinst_1").set({
      missionId: "m_muunilinst_1",
      completed: true,
      stars: 3,
      bestTimeSec: 58,
      clears: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("intel").doc("cmd_tactical_k2").set({
      commanderId: "cmd_tactical_k2",
      encounters: 1,
      defeats: 1,
      captured: true,
      intelConfidence: 85,
      intelFreshness: 95,
      lastTactic: "FLANK_PINCER",
      assignedRecon: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("missions").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("intel").get());

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("missions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("intel").get());
});
