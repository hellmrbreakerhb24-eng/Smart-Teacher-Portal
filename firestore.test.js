const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "principal_owner_1";
const DEVICE2_UID = "teacher_dev2_2";
const INTRUDER_UID = "intruder_eve_3";
const MASTER_ID = "AB12CD";
const CLASS_ID = "CLS-MATH01";
const NOTICE_ID = "NTC-EXAM01";
const COMPLAINT_ID = "CMP-LAB01";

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

test("Unauthenticated user: denied across users, masterProfiles, classes, notices, and complaints", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
  await assertFails(unauthDb.collection("masterProfiles").doc(MASTER_ID).get());
  await assertFails(
    unauthDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("notices")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );
  await assertFails(
    unauthDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("complaints")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );
});

test("UserAccount & MasterProfile: role/email/displayName creation, pairing request & approval", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const dev2Db = testEnv.authenticatedContext(DEVICE2_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  const ts = pastTime(10000);

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      activeMasterId: MASTER_ID,
      deviceId: "DEV-ABC123",
      role: "principal",
      displayName: "Dr. Sharma",
      email: "principal@school.edu",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(intruderDb.collection("users").doc(OWNER_UID).get());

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
    dev2Db.collection("masterProfiles").doc(MASTER_ID).update({
      pendingRequesterUid: DEVICE2_UID,
      pendingDeviceLabel: "DEV-SECOND1",
      pendingStatus: "pending",
      updatedAt: pastTime(2000),
    })
  );

  await assertFails(
    dev2Db.collection("masterProfiles").doc(MASTER_ID).update({
      approvedUids: [OWNER_UID, DEVICE2_UID],
      updatedAt: pastTime(1000),
    })
  );

  await assertSucceeds(
    ownerDb.collection("masterProfiles").doc(MASTER_ID).update({
      approvedUids: [OWNER_UID, DEVICE2_UID],
      pendingStatus: "approved",
      updatedAt: pastTime(1000),
    })
  );
});

test("Classes, Notices, and Complaints subcollections: CRUD + filtered list parity + intruder denial", async () => {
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

  // Class CRUD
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
        attendance: { "2026-12-01": { "1700000001": "Present" } },
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Notice CRUD (only principal or teacher authorRole)
  await assertSucceeds(
    ownerDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("notices")
      .doc(NOTICE_ID)
      .set({
        masterId: MASTER_ID,
        ownerId: OWNER_UID,
        memberUids: [OWNER_UID],
        authorUid: OWNER_UID,
        authorName: "Dr. Sharma",
        authorRole: "principal",
        title: "Mid-Term Schedule Published",
        body: "Exams begin next Monday at 9:00 AM.",
        category: "Exam",
        pinned: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Student role cannot create a Notice
  await assertFails(
    ownerDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("notices")
      .doc("NTC-BAD01")
      .set({
        masterId: MASTER_ID,
        ownerId: OWNER_UID,
        memberUids: [OWNER_UID],
        authorUid: OWNER_UID,
        authorName: "Student A",
        authorRole: "student",
        title: "No class",
        body: "Fake",
        category: "General",
        pinned: false,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Complaint CRUD + Principal Reply
  await assertSucceeds(
    ownerDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("complaints")
      .doc(COMPLAINT_ID)
      .set({
        masterId: MASTER_ID,
        ownerId: OWNER_UID,
        memberUids: [OWNER_UID],
        senderUid: OWNER_UID,
        senderName: "Aarav Sharma",
        senderRole: "student",
        category: "Facilities",
        subject: "Projector flickering in Room 104",
        description: "The ceiling projector turns off during Physics class.",
        urgency: 4,
        anonymous: false,
        status: "Pending",
        principalReply: "",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    ownerDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("complaints")
      .doc(COMPLAINT_ID)
      .update({
        status: "Resolved",
        principalReply: "IT technician replaced the HDMI cable today.",
        repliedAt: pastTime(1000),
        updatedAt: pastTime(1000),
      })
  );

  await assertSucceeds(
    ownerDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("notices")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );

  await assertSucceeds(
    ownerDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("complaints")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );

  // Intruder denied
  await assertFails(
    intruderDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("notices")
      .doc(NOTICE_ID)
      .get()
  );
  await assertFails(
    intruderDb
      .collection("masterProfiles")
      .doc(MASTER_ID)
      .collection("complaints")
      .doc(COMPLAINT_ID)
      .get()
  );
});
