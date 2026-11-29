const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_manager_123";
const BOB_UID = "bob_manager_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validSettingsPayload(uid, ts = pastDate(10000)) {
  return {
    userId: uid,
    companyName: "Cửa Hàng Minh Phát",
    standardWorkDays: 26,
    standardHoursPerDay: 8.0,
    defaultShiftStart: "08:00",
    defaultShiftEnd: "17:00",
    defaultOvertimeRate: 1.5,
    defaultInsurancePercent: 10.5,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validEmployeePayload(uid, ts = pastDate(10000)) {
  return {
    userId: uid,
    employeeCode: "NV001",
    fullName: "Nguyễn Văn An",
    department: "Kinh doanh",
    position: "Nhân viên bán hàng",
    phone: "0909123456",
    salaryType: "MONTHLY",
    baseSalary: 12000000,
    monthlyAllowance: 1000000,
    overtimeMultiplier: 1.5,
    standardWorkDays: 26,
    insurancePercent: 10.5,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAttendancePayload(uid, employeeId, date = "2026-11-28", ts = pastDate(10000)) {
  return {
    userId: uid,
    employeeId,
    date,
    monthKey: date.slice(0, 7),
    status: "PRESENT",
    checkInTime: "08:00",
    checkOutTime: "17:30",
    workUnits: 1.0,
    workedHours: 8.0,
    overtimeHours: 1.5,
    dailyBonus: 0,
    dailyPenalty: 0,
    note: "Hoàn thành tốt ca làm",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPayrollPayload(uid, employeeId, monthKey = "2026-11", ts = pastDate(10000)) {
  return {
    userId: uid,
    employeeId,
    monthKey,
    bonusAmount: 500000,
    deductionAmount: 0,
    advanceAmount: 1000000,
    paid: false,
    note: "Thưởng doanh số tháng 11",
    createdAt: ts,
    updatedAt: ts,
  };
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

// 1. Unauthenticated denial across all collections
test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/settings`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/employees`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/attendance`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/payrollRecords`).get());
  await assertFails(
    unauthDb
      .doc(`users/${ALICE_UID}/employees/emp_1`)
      .set(validEmployeePayload(ALICE_UID))
  );
});

// 2. Settings create, update, and security guards
test("Owner can create and partially update payroll settings; invalid fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const settingsRef = aliceDb.doc(`users/${ALICE_UID}/settings/payroll`);

  await assertSucceeds(settingsRef.set(validSettingsPayload(ALICE_UID)));
  await assertSucceeds(settingsRef.get());

  // Valid partial update
  await assertSucceeds(
    settingsRef.update({
      companyName: "Công Ty TNHH Minh Phát",
      standardWorkDays: 24,
      updatedAt: pastDate(1000),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    settingsRef.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field (shadow update)
  await assertFails(
    settingsRef.update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    settingsRef.update({
      companyName: "Future Corp",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

// 3. Employees CRUD + validation + shadow update + @DocumentId 'id' rejection
test("Owner can manage employees; bad payloads and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const empRef = aliceDb.doc(`users/${ALICE_UID}/employees/emp_001`);

  // Create valid employee
  await assertSucceeds(empRef.set(validEmployeePayload(ALICE_UID)));

  // List employees (matches Kotlin observeEmployees)
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/employees`).get());

  // Cross-user isolation
  await assertFails(bobDb.doc(`users/${ALICE_UID}/employees/emp_001`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/employees`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/employees/emp_001`).update({
      fullName: "Hacked",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/employees/emp_001`).delete());

  // Valid partial toggle active
  await assertSucceeds(
    empRef.update({
      active: false,
      updatedAt: pastDate(1000),
    })
  );

  // Valid full edit (preserving userId & createdAt)
  await assertSucceeds(
    empRef.update({
      fullName: "Nguyễn Văn An (Trưởng nhóm)",
      baseSalary: 15000000,
      active: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject @DocumentId 'id' field in create map
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/employees/emp_bad_id`).set({
      ...validEmployeePayload(ALICE_UID),
      id: "emp_bad_id",
    })
  );

  // Reject invalid salaryType enum or negative salary
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/employees/emp_bad_enum`).set({
      ...validEmployeePayload(ALICE_UID),
      salaryType: "WEEKLY",
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/employees/emp_neg_salary`).set({
      ...validEmployeePayload(ALICE_UID),
      baseSalary: -100,
    })
  );

  // Owner can delete employee
  await assertSucceeds(empRef.delete());
});

// 4. Attendance CRUD + parent existence check + queries
test("Owner can log and query attendance for existing employees; orphan & invalid records fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Orphan attendance create (employee does not exist) MUST fail
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/attendance/missing_emp_2026-11-28`)
      .set(validAttendancePayload(ALICE_UID, "missing_emp"))
  );

  // Create employee first
  await assertSucceeds(
    aliceDb
      .doc(`users/${ALICE_UID}/employees/emp_001`)
      .set(validEmployeePayload(ALICE_UID))
  );

  // Create attendance record (omitting optional fields also works)
  const attRef = aliceDb.doc(`users/${ALICE_UID}/attendance/emp_001_2026-11-28`);
  await assertSucceeds(attRef.set(validAttendancePayload(ALICE_UID, "emp_001")));

  // Create attendance record without optional checkIn/checkOut/note
  const minimalAtt = {
    userId: ALICE_UID,
    employeeId: "emp_001",
    date: "2026-11-27",
    monthKey: "2026-11",
    status: "ABSENT",
    workUnits: 0.0,
    workedHours: 0.0,
    overtimeHours: 0.0,
    dailyBonus: 0,
    dailyPenalty: 0,
    createdAt: pastDate(5000),
    updatedAt: pastDate(5000),
  };
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/attendance/emp_001_2026-11-27`).set(minimalAtt)
  );

  // Partial update on attendance (matches Kotlin updateAttendance)
  await assertSucceeds(
    attRef.update({
      status: "LATE",
      checkInTime: "08:25",
      checkOutTime: "18:00",
      workUnits: 1.0,
      workedHours: 8.0,
      overtimeHours: 1.0,
      dailyPenalty: 50000,
      note: "Đi trễ 25 phút",
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable employeeId or date mutation
  await assertFails(
    attRef.update({
      date: "2026-11-29",
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid status enum
  await assertFails(
    attRef.update({
      status: "UNKNOWN_STATUS",
      updatedAt: pastDate(500),
    })
  );

  // Kotlin repository queries: by monthKey and by date
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/attendance`)
      .where("monthKey", "==", "2026-11")
      .get()
  );
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/attendance`)
      .where("date", "==", "2026-11-28")
      .get()
  );

  // Cross-user cannot query Alice's attendance
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/attendance`)
      .where("monthKey", "==", "2026-11")
      .get()
  );
});

// 5. Payroll Records CRUD + payout status toggle + cross-user denial
test("Owner can save monthly payroll adjustments and mark paid; orphan & bad updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Orphan payroll record MUST fail
  await assertFails(
    aliceDb
      .doc(`users/${ALICE_UID}/payrollRecords/emp_missing_2026-11`)
      .set(validPayrollPayload(ALICE_UID, "emp_missing"))
  );

  // Create employee first
  await assertSucceeds(
    aliceDb
      .doc(`users/${ALICE_UID}/employees/emp_001`)
      .set(validEmployeePayload(ALICE_UID))
  );

  const payRef = aliceDb.doc(`users/${ALICE_UID}/payrollRecords/emp_001_2026-11`);
  await assertSucceeds(payRef.set(validPayrollPayload(ALICE_UID, "emp_001")));

  // Mark paid partial update
  await assertSucceeds(
    payRef.update({
      paid: true,
      paidDate: "2026-11-30",
      updatedAt: pastDate(1000),
    })
  );

  // Edit adjustments partial update
  await assertSucceeds(
    payRef.update({
      bonusAmount: 800000,
      deductionAmount: 100000,
      advanceAmount: 1000000,
      note: "Đã điều chỉnh thưởng dự án",
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field
  await assertFails(
    payRef.update({
      approvedBy: "hacker",
      updatedAt: pastDate(500),
    })
  );

  // Matches Kotlin observePayrollRecordsForMonth
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/payrollRecords`)
      .where("monthKey", "==", "2026-11")
      .get()
  );

  // Cross-user denied
  await assertFails(bobDb.doc(`users/${ALICE_UID}/payrollRecords/emp_001_2026-11`).get());
});
