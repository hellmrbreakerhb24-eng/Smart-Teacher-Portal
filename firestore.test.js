const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PRINCIPAL_UID = "principal_uid_1";
const PRINCIPAL_EMAIL = "hellmrbreakerhb24@gmail.com";
const SCHOOL_CODE = "194825";

const TEACHER_UID = "teacher_uid_2";
const TEACHER_EMAIL = "teacher1@gmail.com";
const TEACHER_CODE = "482913";

const STUDENT_UID = "student_uid_3";
const STUDENT_EMAIL = "student1@gmail.com";
const STUDENT_CODE = "739204";

const INTRUDER_UID = "intruder_uid_4";
const INTRUDER_EMAIL = "intruder@gmail.com";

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

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("accessGrants").doc(TEACHER_CODE).get());
  await assertFails(unauthDb.collection("masterProfiles").doc(SCHOOL_CODE).get());
  await assertFails(
    unauthDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("classes")
      .get()
  );
});

test("Hardcoded 3-End Hierarchy: Principal adds Teacher, Teacher adds Student, Email+Code required, and Principal revocation blocks immediately", async () => {
  const principalDb = testEnv
    .authenticatedContext(PRINCIPAL_UID, { email: PRINCIPAL_EMAIL, email_verified: true })
    .firestore();
  const teacherDb = testEnv
    .authenticatedContext(TEACHER_UID, { email: TEACHER_EMAIL, email_verified: true })
    .firestore();
  const studentDb = testEnv
    .authenticatedContext(STUDENT_UID, { email: STUDENT_EMAIL, email_verified: true })
    .firestore();
  const intruderDb = testEnv
    .authenticatedContext(INTRUDER_UID, { email: INTRUDER_EMAIL, email_verified: true })
    .firestore();

  const ts = pastTime(10000);

  // 1. Non-principal cannot bootstrap masterProfile
  await assertFails(
    intruderDb.collection("masterProfiles").doc(SCHOOL_CODE).set({
      masterId: SCHOOL_CODE,
      ownerId: INTRUDER_UID,
      ownerEmail: INTRUDER_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Hardcoded Principal initializes school + own Principal grant & user profile
  await assertSucceeds(
    principalDb.collection("masterProfiles").doc(SCHOOL_CODE).set({
      masterId: SCHOOL_CODE,
      ownerId: PRINCIPAL_UID,
      ownerEmail: PRINCIPAL_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    principalDb.collection("users").doc(PRINCIPAL_UID).set({
      userId: PRINCIPAL_UID,
      activeMasterId: SCHOOL_CODE,
      assignedCode: SCHOOL_CODE,
      deviceId: "DEV-PRINCY1",
      role: "principal",
      displayName: "Principal",
      email: PRINCIPAL_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Principal creates Teacher grant (1 email = 1 6-digit code)
  await assertSucceeds(
    principalDb.collection("accessGrants").doc(TEACHER_CODE).set({
      code: TEACHER_CODE,
      schoolCode: SCHOOL_CODE,
      email: TEACHER_EMAIL,
      displayName: "Prof. Verma",
      role: "teacher",
      rollNo: "",
      classId: "",
      className: "",
      issuedByUid: PRINCIPAL_UID,
      issuedByEmail: PRINCIPAL_EMAIL,
      boundUid: "",
      revoked: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Intruder with wrong Gmail cannot read Teacher's grant even if they know the 6-digit code!
  await assertFails(intruderDb.collection("accessGrants").doc(TEACHER_CODE).get());
  // Intruder cannot forge a user doc claiming Teacher role
  await assertFails(
    intruderDb.collection("users").doc(INTRUDER_UID).set({
      userId: INTRUDER_UID,
      activeMasterId: SCHOOL_CODE,
      assignedCode: TEACHER_CODE,
      deviceId: "DEV-EVE99",
      role: "teacher",
      displayName: "Eve",
      email: INTRUDER_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 4. Matching Teacher Gmail + 6-digit code binds and enters Teacher End
  await assertSucceeds(teacherDb.collection("accessGrants").doc(TEACHER_CODE).get());
  await assertSucceeds(
    teacherDb.collection("accessGrants").doc(TEACHER_CODE).update({
      boundUid: TEACHER_UID,
      updatedAt: pastTime(4000),
    })
  );
  await assertSucceeds(
    teacherDb.collection("users").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      activeMasterId: SCHOOL_CODE,
      assignedCode: TEACHER_CODE,
      deviceId: "DEV-TEACH2",
      role: "teacher",
      displayName: "Prof. Verma",
      email: TEACHER_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Teacher creates class & adds a Student with Student's Gmail + 6-digit Student ID
  await assertSucceeds(
    teacherDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("classes")
      .doc(CLASS_ID)
      .set({
        masterId: SCHOOL_CODE,
        ownerId: PRINCIPAL_UID,
        teacherUid: TEACHER_UID,
        teacherName: "Prof. Verma",
        teacherEmail: TEACHER_EMAIL,
        name: "Physics Grade 12",
        sortOrder: 1,
        students: [
          {
            id: "1700000001",
            rollNo: "1",
            name: "Aarav Sharma",
            email: STUDENT_EMAIL,
            studentCode: STUDENT_CODE,
            marks: [],
          },
        ],
        attendance: {},
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Principal reads all classes & class teachers, but CANNOT edit class roster/student attendance as a teacher
  await assertSucceeds(
    principalDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("classes")
      .get()
  );
  await assertFails(
    principalDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("classes")
      .doc(CLASS_ID)
      .update({ name: "Hijacked", updatedAt: pastTime(4000) })
  );

  // Teacher submits self-attendance -> Principal reads it live, Student cannot read/write it
  const TEACHER_ATT_ID = `2026-12-02_${TEACHER_UID}`;
  await assertSucceeds(
    teacherDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("teacherAttendance")
      .doc(TEACHER_ATT_ID)
      .set({
        masterId: SCHOOL_CODE,
        ownerId: PRINCIPAL_UID,
        teacherUid: TEACHER_UID,
        teacherName: "Prof. Verma",
        teacherEmail: TEACHER_EMAIL,
        teacherCode: TEACHER_CODE,
        isoDate: "2026-12-02",
        status: "Present",
        note: "On campus for 1st period",
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertSucceeds(
    principalDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("teacherAttendance")
      .get()
  );

  await assertSucceeds(
    teacherDb.collection("accessGrants").doc(STUDENT_CODE).set({
      code: STUDENT_CODE,
      schoolCode: SCHOOL_CODE,
      email: STUDENT_EMAIL,
      displayName: "Aarav Sharma",
      role: "student",
      rollNo: "1",
      classId: CLASS_ID,
      className: "Physics Grade 12",
      issuedByUid: TEACHER_UID,
      issuedByEmail: TEACHER_EMAIL,
      boundUid: "",
      revoked: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student CANNOT read teacherAttendance records
  await assertFails(
    studentDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("teacherAttendance")
      .doc(TEACHER_ATT_ID)
      .get()
  );

  // Teacher CANNOT issue another Teacher ID (only Principal can add Teachers)
  await assertFails(
    teacherDb.collection("accessGrants").doc("555666").set({
      code: "555666",
      schoolCode: SCHOOL_CODE,
      email: "rogue@gmail.com",
      displayName: "Rogue",
      role: "teacher",
      rollNo: "",
      classId: "",
      className: "",
      issuedByUid: TEACHER_UID,
      issuedByEmail: TEACHER_EMAIL,
      boundUid: "",
      revoked: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 5. Student signs in with matching Gmail + 6-digit Student ID
  await assertSucceeds(studentDb.collection("accessGrants").doc(STUDENT_CODE).get());
  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      activeMasterId: SCHOOL_CODE,
      assignedCode: STUDENT_CODE,
      deviceId: "DEV-STUD3",
      role: "student",
      displayName: "Aarav Sharma",
      email: STUDENT_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student can read classes & notices, send complaint, CANNOT edit classes or issue notices
  await assertSucceeds(
    studentDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("classes")
      .get()
  );
  await assertFails(
    studentDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("notices")
      .doc(NOTICE_ID)
      .set({
        masterId: SCHOOL_CODE,
        ownerId: PRINCIPAL_UID,
        authorUid: STUDENT_UID,
        authorName: "Aarav Sharma",
        authorRole: "teacher",
        title: "Fake",
        body: "Fake",
        category: "General",
        pinned: false,
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertSucceeds(
    studentDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("complaints")
      .doc(COMPLAINT_ID)
      .set({
        masterId: SCHOOL_CODE,
        ownerId: PRINCIPAL_UID,
        senderUid: STUDENT_UID,
        senderName: "Aarav Sharma",
        senderRole: "student",
        category: "Facilities",
        subject: "Lab Light",
        description: "Tube light flickers.",
        urgency: 3,
        anonymous: false,
        status: "Pending",
        principalReply: "",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Teacher CANNOT update Principal's reply on a complaint
  await assertFails(
    teacherDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("complaints")
      .doc(COMPLAINT_ID)
      .update({
        status: "Resolved",
        principalReply: "Fake reply",
        updatedAt: pastTime(2000),
      })
  );

  // Principal CAN respond to complaint & issue notice
  await assertSucceeds(
    principalDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("complaints")
      .doc(COMPLAINT_ID)
      .update({
        status: "Resolved",
        principalReply: "Fixed today.",
        repliedAt: pastTime(2000),
        updatedAt: pastTime(2000),
      })
  );
  await assertSucceeds(
    teacherDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("notices")
      .doc(NOTICE_ID)
      .set({
        masterId: SCHOOL_CODE,
        ownerId: PRINCIPAL_UID,
        authorUid: TEACHER_UID,
        authorName: "Prof. Verma",
        authorRole: "teacher",
        title: "Lab Tomorrow",
        body: "Bring lab coats.",
        category: "General",
        pinned: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // 6. Principal REVOKES Student ID -> Student is immediately denied everywhere!
  await assertSucceeds(
    principalDb.collection("accessGrants").doc(STUDENT_CODE).update({
      revoked: true,
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    studentDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("classes")
      .get()
  );
  await assertFails(
    studentDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("notices")
      .get()
  );

  // 7. Principal REVOKES Teacher ID -> Teacher is immediately denied everywhere!
  await assertSucceeds(
    principalDb.collection("accessGrants").doc(TEACHER_CODE).update({
      revoked: true,
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    teacherDb
      .collection("masterProfiles")
      .doc(SCHOOL_CODE)
      .collection("classes")
      .get()
  );
});
