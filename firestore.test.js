const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "teacher_owner_1";
const DEVICE2_UID = "teacher_dev2_2";
const INTRUDER_UID = "intruder_eve_3";
const MASTER_ID = "AB12CD";
const CLASS_ID = "CLS-MATH01";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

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

test("Unauthenticated user: denied across users, masterProfiles, and classes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
  await assertFails(unauthDb.collection("masterProfiles").doc(MASTER_ID).get());
  await assertFails(
    unauthDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("classes")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );
});

test("UserAccount & MasterProfile: owner CRUD, pairing request & approval flow", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const dev2Db = testEnv.authenticatedContext(DEVICE2_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  const ts = pastTime(10000);

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      activeMasterId: MASTER_ID,
      deviceId: "DEV-ABC123",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(intruderDb.collection("users").doc(OWNER_UID).get());

  // Not-yet-created master profile lookup succeeds for signed-in users
  await assertSucceeds(ownerDb.collection("masterProfiles").doc(MASTER_ID).get());

  await assertSucceeds(
    ownerDb.collection("masterProfiles").doc(MASTER_ID).set({
      masterId: MASTER_ID,
      ownerId: OWNER_UID,
      approvedUids: [OWNER_UID],
      pendingStatus: "none",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Device 2 can submit a pending pairing request (only pending fields allowed)
  await assertSucceeds(
    dev2Db.collection("masterProfiles").doc(MASTER_ID).update({
      pendingRequesterUid: DEVICE2_UID,
      pendingDeviceLabel: "DEV-SECOND1",
      pendingStatus: "pending",
      updatedAt: pastTime(2000),
    })
  );

  // Device 2 CANNOT self-approve by mutating approvedUids
  await assertFails(
    dev2Db.collection("masterProfiles").doc(MASTER_ID).update({
      approvedUids: [OWNER_UID, DEVICE2_UID],
      updatedAt: pastTime(1000),
    })
  );

  // Owner approves Device 2
  await assertSucceeds(
    ownerDb.collection("masterProfiles").doc(MASTER_ID).update({
      approvedUids: [OWNER_UID, DEVICE2_UID],
      pendingStatus: "approved",
      updatedAt: pastTime(1000),
    })
  );
});

test("Classes subcollection: approved member CRUD, filtered list query parity, intruder denied", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  const ts = pastTime(10000);

  await assertSucceeds(
    ownerDb.collection("masterProfiles").doc(MASTER_ID).set({
      masterId: MASTER_ID,
      ownerId: OWNER_UID,
      approvedUids: [OWNER_UID],
      pendingStatus: "none",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("classes")
      .doc(CLASS_ID)
      .set({
        masterId: MASTER_ID,
        ownerId: OWNER_UID,
        memberUids: [OWNER_UID],
        name: "Period 1 - Math",
        sortOrder: 1,
        students: [
          {
            id: "1700000001",
            rollNo: "1",
            name: "Aarav Sharma",
            marks: [{ id: 101, subject: "Algebra", obtained: 92, max: 100 }],
          },
        ],
        attendance: {
          "2026-12-01": { "1700000001": "Present" },
        },
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Update students & attendance
  await assertSucceeds(
    ownerDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("classes")
      .doc(CLASS_ID)
      .update({
        name: "Period 1 - Mathematics",
        attendance: {
          "2026-12-01": { "1700000001": "Late" },
        },
        updatedAt: pastTime(1000),
      })
  );

  // Filtered query succeeds for owner
  await assertSucceeds(
    ownerDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("classes")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );

  // Intruder cannot read class doc or run unfiltered query
  await assertFails(
    intruderDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("classes")
      .doc(CLASS_ID)
      .get()
  );
  await assertFails(
    intruderDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("classes")
      .get()
  );
});
