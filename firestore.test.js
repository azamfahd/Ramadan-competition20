const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1";
const OWNER_EMAIL = "azamalhamady26@gmail.com";
const SECONDARY_OWNER_UID = "owner_uid_2";
const SECONDARY_OWNER_EMAIL = "azamfahd25@gmail.com";
const ALICE_UID = "alice_123";
const ALICE_EMAIL = "alice@example.com";
const BOB_UID = "bob_456";
const BOB_EMAIL = "bob@example.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPendingPayload(uid, email, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "المستخدم التجريبي",
    email,
    organizationName: "مسابقة رمضان",
    note: "أرجو التفعيل",
    requestedRole: "MANAGER",
    approvedRole: "NONE",
    requestedPlan: "ONE_MONTH",
    requestedDays: 30,
    approvedDays: 0,
    status: "PENDING",
    rejectionReason: "",
    usedTrial: false,
    deviceSignatureKey: "RQ-AAAA-BBBB-CCCC-DDDD-1111",
    boundDeviceKey: "",
    deviceModel: "Samsung Galaxy S24",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validTrialPayload(uid, email, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  const expires = new Date(Date.now() + 3 * 86400000 - 5000);
  return {
    userId: uid,
    displayName: "مستخدم التجربة",
    email,
    organizationName: "مسابقة الحي",
    note: "تجربة مجانية",
    requestedRole: "MANAGER",
    approvedRole: "MANAGER",
    requestedPlan: "TRIAL_3_DAYS",
    requestedDays: 3,
    approvedDays: 3,
    status: "APPROVED",
    rejectionReason: "",
    usedTrial: true,
    deviceSignatureKey: "RQ-TRIAL-1111-2222-3333",
    boundDeviceKey: "RQ-TRIAL-1111-2222-3333",
    deviceModel: "Pixel 8",
    createdAt: now,
    updatedAt: now,
    activatedAt: now,
    expiresAt: expires,
    ...overrides,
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

test("Unauthenticated user cannot read, list, or write activations or admins", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("activations").get());
  await assertFails(unauthDb.collection("activations").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("activations").doc(ALICE_UID).set(validPendingPayload(ALICE_UID, ALICE_EMAIL))
  );
  await assertFails(unauthDb.collection("admins").doc(OWNER_UID).get());
});

test("User can create own PENDING activation request and read own doc, but cannot list all or read another user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("activations").doc(ALICE_UID).set(validPendingPayload(ALICE_UID, ALICE_EMAIL))
  );
  await assertSucceeds(aliceDb.collection("activations").doc(ALICE_UID).get());

  // Cross-user read & collection list denied
  await assertFails(bobDb.collection("activations").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("activations").get());
  await assertFails(bobDb.collection("activations").get());

  // Mixed-case Google token email vs lowercased Kotlin payload email is permitted
  await assertSucceeds(
    testEnv.authenticatedContext("mixed_case_uid", {
      email: "MixedCaseUser@Gmail.com",
      email_verified: true,
    }).firestore().collection("activations").doc("mixed_case_uid").set(
      validPendingPayload("mixed_case_uid", "mixedcaseuser@gmail.com")
    )
  );
});

test("Privilege escalation & shadow fields are rejected on create and update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();

  // Cannot self-approve non-trial plan on create
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).set(
      validPendingPayload(ALICE_UID, ALICE_EMAIL, {
        status: "APPROVED",
        approvedRole: "MANAGER",
        approvedDays: 365,
      })
    )
  );

  // Cannot include @DocumentId `id` or ghost field
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).set(
      validPendingPayload(ALICE_UID, ALICE_EMAIL, { id: ALICE_UID })
    )
  );
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).set(
      validPendingPayload(ALICE_UID, ALICE_EMAIL, { isVerified: true })
    )
  );

  // Valid create succeeds
  await assertSucceeds(
    aliceDb.collection("activations").doc(ALICE_UID).set(validPendingPayload(ALICE_UID, ALICE_EMAIL))
  );

  // Cannot self-approve via update
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).update({
      status: "APPROVED",
      approvedRole: "OWNER",
      approvedDays: 999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot tamper with createdAt
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Spoofed unverified owner email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("attacker_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  const spoofSecondaryDb = testEnv.authenticatedContext("attacker_uid_2", {
    email: SECONDARY_OWNER_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofDb.collection("activations").get());
  await assertFails(spoofSecondaryDb.collection("activations").get());
});

test("Secondary owner account azamfahd25@gmail.com has full owner access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const secondaryOwnerDb = testEnv.authenticatedContext(SECONDARY_OWNER_UID, {
    email: "AzamFahd25@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("activations").doc(ALICE_UID).set(validPendingPayload(ALICE_UID, ALICE_EMAIL))
  );
  await assertSucceeds(secondaryOwnerDb.collection("activations").get());
  await assertSucceeds(
    secondaryOwnerDb.collection("activations").doc(ALICE_UID).update({
      approvedRole: "MANAGER",
      approvedDays: 30,
      status: "APPROVED",
      rejectionReason: "",
      activatedAt: new Date(Date.now() - 1000),
      expiresAt: new Date(Date.now() + 30 * 86400000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Verified owner can list requests, approve with expiry, reject, suspend, and manage roles", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("activations").doc(ALICE_UID).set(validPendingPayload(ALICE_UID, ALICE_EMAIL))
  );

  // Owner lists all activations & pending count (matches Kotlin ActivationRepository queries)
  await assertSucceeds(ownerDb.collection("activations").orderBy("updatedAt", "desc").get());
  await assertSucceeds(ownerDb.collection("activations").where("status", "==", "PENDING").get());

  // Owner approves for 180 days as TEAM_LEADER and locks to device key
  const now = new Date(Date.now() - 1000);
  const expires = new Date(Date.now() + 180 * 86400000);
  await assertSucceeds(
    ownerDb.collection("activations").doc(ALICE_UID).update({
      approvedRole: "TEAM_LEADER",
      approvedDays: 180,
      status: "APPROVED",
      rejectionReason: "",
      boundDeviceKey: "RQ-AAAA-BBBB-CCCC-DDDD-1111",
      activatedAt: now,
      expiresAt: expires,
      updatedAt: now,
    })
  );

  // Active user cannot overwrite boundDeviceKey or hijack onto a second device
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).update({
      boundDeviceKey: "RQ-ATTACKER-DEVICE-9999",
      deviceSignatureKey: "RQ-ATTACKER-DEVICE-9999",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Active user cannot reset own APPROVED request while still valid
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).update({
      requestedRole: "MANAGER",
      status: "PENDING",
      approvedRole: "NONE",
      approvedDays: 0,
      rejectionReason: "",
      deviceSignatureKey: "RQ-AAAA-BBBB-CCCC-DDDD-1111",
      boundDeviceKey: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner unlocks Alice's device binding -> Alice can claim her new device ONCE
  await assertSucceeds(
    ownerDb.collection("activations").doc(ALICE_UID).update({
      boundDeviceKey: "",
      updatedAt: new Date(Date.now() - 450),
    })
  );
  await assertSucceeds(
    aliceDb.collection("activations").doc(ALICE_UID).update({
      boundDeviceKey: "RQ-NEW-PHONE-5555-6666",
      deviceSignatureKey: "RQ-NEW-PHONE-5555-6666",
      deviceModel: "Galaxy S25",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Once locked again, Alice cannot rebind to another device
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).update({
      boundDeviceKey: "RQ-THIRD-PHONE-7777",
      deviceSignatureKey: "RQ-THIRD-PHONE-7777",
      updatedAt: new Date(Date.now() - 350),
    })
  );

  // Owner suspends Alice
  await assertSucceeds(
    ownerDb.collection("activations").doc(ALICE_UID).update({
      status: "SUSPENDED",
      rejectionReason: "انتهت الصلاحية",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Suspended user cannot self-resubmit
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).update({
      status: "PENDING",
      approvedRole: "NONE",
      approvedDays: 0,
      rejectionReason: "",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Rejected or expired user can resubmit activation request", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("activations").doc(ALICE_UID).set(validPendingPayload(ALICE_UID, ALICE_EMAIL))
  );
  await assertSucceeds(
    ownerDb.collection("activations").doc(ALICE_UID).update({
      status: "REJECTED",
      rejectionReason: "يرجى توضيح اسم المسابقة",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("activations").doc(ALICE_UID).update({
      displayName: "عمر المعدل",
      organizationName: "مسابقة الحي",
      note: "تم التوضيح",
      requestedRole: "CONTESTANT",
      requestedPlan: "ONE_YEAR",
      requestedDays: 365,
      approvedRole: "NONE",
      approvedDays: 0,
      status: "PENDING",
      rejectionReason: "",
      deviceSignatureKey: "RQ-AAAA-BBBB-CCCC-DDDD-1111",
      boundDeviceKey: "",
      deviceModel: "Samsung Galaxy S24",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("3-day free trial: allows one-time 3-day self-activation, blocks OWNER role, blocks duration tampering, and blocks second trial after expiry", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  // Reject OWNER self-trial
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).set(
      validTrialPayload(ALICE_UID, ALICE_EMAIL, {
        approvedRole: "OWNER",
      })
    )
  );

  // Reject trial longer than 73h
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).set(
      validTrialPayload(ALICE_UID, ALICE_EMAIL, {
        expiresAt: new Date(Date.now() + 10 * 86400000),
      })
    )
  );

  // Reject trial claiming approvedDays != 3
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).set(
      validTrialPayload(ALICE_UID, ALICE_EMAIL, {
        approvedDays: 30,
      })
    )
  );

  // Reject self-trial attempting mismatched boundDeviceKey
  await assertFails(
    aliceDb.collection("activations").doc(ALICE_UID).set(
      validTrialPayload(ALICE_UID, ALICE_EMAIL, {
        boundDeviceKey: "",
      })
    )
  );

  // Valid 3-day free trial creation succeeds
  await assertSucceeds(
    aliceDb.collection("activations").doc(ALICE_UID).set(validTrialPayload(ALICE_UID, ALICE_EMAIL))
  );

  // Bob creates a PENDING request first, then upgrades to his one-time 3-day trial
  await assertSucceeds(
    bobDb.collection("activations").doc(BOB_UID).set(validPendingPayload(BOB_UID, BOB_EMAIL))
  );
  await assertSucceeds(
    bobDb.collection("activations").doc(BOB_UID).update({
      displayName: "بوب التجريبي",
      organizationName: "مسابقة المسجد",
      note: "بدء التجربة",
      requestedRole: "TEAM_LEADER",
      approvedRole: "TEAM_LEADER",
      requestedPlan: "TRIAL_3_DAYS",
      requestedDays: 3,
      approvedDays: 3,
      status: "APPROVED",
      rejectionReason: "",
      usedTrial: true,
      deviceSignatureKey: "RQ-BOB-DEVICE-1234",
      boundDeviceKey: "RQ-BOB-DEVICE-1234",
      deviceModel: "Xiaomi 14",
      activatedAt: new Date(Date.now() - 1000),
      expiresAt: new Date(Date.now() + 3 * 86400000 - 5000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Simulate Bob's trial expiring via security context with admin bypass
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("activations").doc(BOB_UID).update({
      expiresAt: new Date(Date.now() - 60000),
    });
  });

  // Bob CANNOT reset usedTrial back to false while submitting renewal
  await assertFails(
    bobDb.collection("activations").doc(BOB_UID).update({
      displayName: "بوب",
      organizationName: "مسابقة المسجد",
      note: "تجديد",
      requestedRole: "TEAM_LEADER",
      requestedPlan: "ONE_MONTH",
      requestedDays: 30,
      approvedRole: "NONE",
      approvedDays: 0,
      status: "PENDING",
      rejectionReason: "",
      usedTrial: false,
      deviceSignatureKey: "RQ-BOB-DEVICE-1234",
      boundDeviceKey: "",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Bob CAN submit a normal PENDING renewal request (which preserves usedTrial: true)
  await assertSucceeds(
    bobDb.collection("activations").doc(BOB_UID).update({
      displayName: "بوب",
      organizationName: "مسابقة المسجد",
      note: "تجديد شهر",
      requestedRole: "TEAM_LEADER",
      requestedPlan: "ONE_MONTH",
      requestedDays: 30,
      approvedRole: "NONE",
      approvedDays: 0,
      status: "PENDING",
      rejectionReason: "",
      deviceSignatureKey: "RQ-BOB-DEVICE-1234",
      boundDeviceKey: "",
      deviceModel: "Xiaomi 14",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Now Bob has status PENDING AND usedTrial == true -> cannot start a second 3-day trial!
  await assertFails(
    bobDb.collection("activations").doc(BOB_UID).update({
      requestedPlan: "TRIAL_3_DAYS",
      requestedDays: 3,
      approvedDays: 3,
      approvedRole: "TEAM_LEADER",
      status: "APPROVED",
      usedTrial: true,
      deviceSignatureKey: "RQ-BOB-DEVICE-1234",
      boundDeviceKey: "RQ-BOB-DEVICE-1234",
      activatedAt: new Date(Date.now() - 100),
      expiresAt: new Date(Date.now() + 3 * 86400000 - 5000),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Owner approves Bob's renewal request and locks to Bob's device
  await assertSucceeds(
    ownerDb.collection("activations").doc(BOB_UID).update({
      approvedRole: "TEAM_LEADER",
      approvedDays: 30,
      status: "APPROVED",
      rejectionReason: "",
      boundDeviceKey: "RQ-BOB-DEVICE-1234",
      activatedAt: new Date(Date.now() - 50),
      expiresAt: new Date(Date.now() + 30 * 86400000),
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Device activation request without Google Sign-In: allows strictly validated PENDING create/get, denies self-approval, allows owner approval and later optional email linking", async () => {
  const devKey = "RQ-DEV1-2222-3333-4444";
  const devDocId = `device_${devKey}`;
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();

  // Unauthenticated client cannot self-approve a device doc
  await assertFails(
    unauthDb.collection("activations").doc(devDocId).set(
      validPendingPayload(devDocId, `${devDocId.toLowerCase()}@ramadanquiz.local`, {
        deviceSignatureKey: devKey,
        status: "APPROVED",
        approvedRole: "MANAGER",
        approvedDays: 30,
      })
    )
  );

  // Unauthenticated client cannot spoof mismatched docId vs deviceSignatureKey
  await assertFails(
    unauthDb.collection("activations").doc(devDocId).set(
      validPendingPayload(devDocId, `${devDocId.toLowerCase()}@ramadanquiz.local`, {
        deviceSignatureKey: "RQ-OTHER-KEY-9999",
      })
    )
  );

  // Valid unauthenticated device activation request succeeds and can be fetched by exact docId
  await assertSucceeds(
    unauthDb.collection("activations").doc(devDocId).set(
      validPendingPayload(devDocId, `${devDocId.toLowerCase()}@ramadanquiz.local`, {
        deviceSignatureKey: devKey,
      })
    )
  );
  await assertSucceeds(unauthDb.collection("activations").doc(devDocId).get());

  // Unauthenticated user still cannot list activations collection
  await assertFails(unauthDb.collection("activations").get());

  // Owner sees and approves the device request
  await assertSucceeds(ownerDb.collection("activations").get());
  await assertSucceeds(
    ownerDb.collection("activations").doc(devDocId).update({
      approvedRole: "MANAGER",
      approvedDays: 365,
      status: "APPROVED",
      rejectionReason: "",
      boundDeviceKey: devKey,
      activatedAt: new Date(Date.now() - 1000),
      expiresAt: new Date(Date.now() + 365 * 86400000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Later in Settings, verified Google user can link ONLY their own verified email to an unlinked device doc
  await assertSucceeds(
    aliceDb.collection("activations").doc(devDocId).update({
      email: ALICE_EMAIL,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Another user cannot hijack or overwrite the already-linked email on that device doc
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();
  await assertFails(
    bobDb.collection("activations").doc(devDocId).update({
      email: BOB_EMAIL,
      updatedAt: new Date(Date.now() - 450),
    })
  );

  // Cannot hijack role or days while linking email
  await assertFails(
    aliceDb.collection("activations").doc(devDocId).update({
      email: ALICE_EMAIL,
      approvedRole: "OWNER",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

function validBackupMetadataPayload(uid, email, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    email,
    competitionName: "المسابقة الرمضانية",
    organizerName: "عزام",
    hijriYear: "1447هـ",
    deviceModel: "Pixel 8",
    teamsCount: 2,
    contestantsCount: 14,
    questionsCount: 120,
    daysCount: 30,
    answersCount: 45,
    sliceCount: 2,
    schemaVersion: 1,
    settings: {
      themeMode: "SYSTEM",
      isDarkTheme: false,
      contestantCount: 14,
      soundEnabled: true,
      defaultTimerSeconds: 30,
      competitionName: "المسابقة الرمضانية",
      organizerName: "عزام",
      hijriYear: "1447هـ",
    },
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validBackupSlicePayload(uid, tableName = "teams", sliceIndex = 0, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    tableName,
    sliceIndex,
    items: [
      { id: 1, name: "فريق النور", color: "#1B5E20", totalPoints: 25 },
      { id: 2, name: "فريق الفجر", color: "#0D47A1", totalPoints: 20 },
    ],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Cloud backup: strictly isolated per userId, supports create/update/list/delete and rejects cross-user, unauth, and ghost fields", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();

  const aliceBackupDoc = aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("latest");
  const aliceSliceDoc = aliceBackupDoc.collection("slices").doc("slice_0");

  // Unauthenticated reads/writes denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("backups").doc("latest").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("backups").doc("latest").set(
      validBackupMetadataPayload(ALICE_UID, ALICE_EMAIL)
    )
  );

  // Alice creates her backup metadata + slice
  await assertSucceeds(aliceBackupDoc.set(validBackupMetadataPayload(ALICE_UID, ALICE_EMAIL)));
  await assertSucceeds(aliceSliceDoc.set(validBackupSlicePayload(ALICE_UID, "teams", 0)));

  // Alice can read & list her own backups and slices
  await assertSucceeds(aliceBackupDoc.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertSucceeds(aliceBackupDoc.collection("slices").get());

  // Alice can update her own backup & slice while preserving createdAt
  await assertSucceeds(
    aliceBackupDoc.update({
      questionsCount: 150,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    aliceSliceDoc.update({
      items: [{ id: 1, name: "فريق النور", color: "#1B5E20", totalPoints: 30 }],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Bob cannot read, list, create, update, or delete Alice's cloud backup or slices
  const bobReadingAlice = bobDb.collection("users").doc(ALICE_UID).collection("backups").doc("latest");
  await assertFails(bobReadingAlice.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(bobReadingAlice.collection("slices").get());
  await assertFails(bobReadingAlice.collection("slices").doc("slice_0").get());
  await assertFails(bobReadingAlice.update({ questionsCount: 0, updatedAt: new Date(Date.now() - 100) }));
  await assertFails(bobReadingAlice.delete());

  // Ghost field and invalid tableName rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("other").set(
      validBackupMetadataPayload(ALICE_UID, ALICE_EMAIL, { isVerified: true })
    )
  );
  await assertFails(
    aliceBackupDoc.collection("slices").doc("bad_slice").set(
      validBackupSlicePayload(ALICE_UID, "unknown_table", 1)
    )
  );

  // Alice can delete her own slice
  await assertSucceeds(aliceSliceDoc.delete());
});

// ---------------------------------------------------------------------------
// Competition Rooms, Live Broadcast State, Committee Members & Actions
// ---------------------------------------------------------------------------

function validRoomPayload(roomId, managerUid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    roomId,
    managerUid,
    managerName: "مدير المسابقة",
    competitionName: "المسابقة الرمضانية",
    organizerName: "اللجنة المنظمة",
    broadcastToken: "AbCdEfGh12345678",
    cloudBroadcastUrl: `https://ramadanquiz-watch.web.app/watch?room=${roomId}&token=AbCdEfGh12345678`,
    lanBroadcastUrl: "http://192.168.1.10:8080/tv",
    isLive: false,
    status: "ACTIVE",
    suspensionReason: "",
    allowCommitteeJoin: true,
    committeeCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLiveStatePayload(roomId, managerUid, overrides = {}) {
  return {
    roomId,
    managerUid,
    competitionName: "المسابقة الرمضانية",
    organizerName: "اللجنة المنظمة",
    isLive: true,
    dayId: 1,
    sectionNumber: 1,
    sectionName: "الفقرة الجماعية",
    questionText: "ما هي أطول سورة في القرآن الكريم؟",
    questionType: "DIRECT",
    options: ["البقرة", "آل عمران", "النساء", "المائدة"],
    requiredLetter: "",
    surahHint: "",
    showAnswer: false,
    revealedAnswer: "",
    timerSecondsLeft: 30,
    timerRunning: true,
    activeTeamName: "فريق النور",
    buzzerWinnerName: "",
    teams: [
      { id: 1, name: "فريق النور", color: "#0B5D41", totalPoints: 10 },
      { id: 2, name: "فريق الهدى", color: "#14273D", totalPoints: 8 },
    ],
    updatedAt: new Date(Date.now() - 1000),
    ...overrides,
  };
}

const SAMPLE_PIN_HASH = "a".repeat(64);
const WRONG_PIN_HASH = "b".repeat(64);

function validCommitteeMemberPayload(roomId, memberId, managerUid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    memberId,
    roomId,
    managerUid,
    displayName: "خالد المحكم",
    normalizedName: "خالد المحكم",
    pinSalt: "SaltValue1234567",
    pinHash: SAMPLE_PIN_HASH,
    isActive: true,
    permissions: {
      canManageSession: true,
      canSwitchQuestions: true,
      canControlTimer: true,
      canRecordScores: true,
      canRevealAnswer: false,
    },
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validCommitteeActionPayload(roomId, actionId, memberId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    actionId,
    roomId,
    memberId,
    memberName: "خالد المحكم",
    pinProof: SAMPLE_PIN_HASH,
    type: "SCORE_ADJUST",
    targetTeamName: "فريق النور",
    pointsDelta: 5,
    note: "",
    status: "PENDING",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

async function seedApprovedManager(ownerDb, uid, email = ALICE_EMAIL) {
  const now = new Date(Date.now() - 5000);
  await assertSucceeds(
    ownerDb.collection("activations").doc(uid).set({
      userId: uid,
      displayName: "مدير معتمد",
      email,
      organizationName: "مسجد النور",
      note: "",
      requestedRole: "MANAGER",
      approvedRole: "MANAGER",
      requestedPlan: "ONE_MONTH",
      requestedDays: 30,
      approvedDays: 30,
      status: "APPROVED",
      rejectionReason: "",
      deviceSignatureKey: "RQ-TEST-0001-0002",
      boundDeviceKey: "RQ-TEST-0001-0002",
      createdAt: now,
      updatedAt: now,
      activatedAt: now,
      expiresAt: new Date(Date.now() + 86400 * 1000 * 10),
    })
  );
}

test("Competition room lifecycle, public get without list, and owner suspension guard", async () => {
  const roomId = "RQ-7K4M-9X2P";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: BOB_EMAIL, email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();

  await seedApprovedManager(ownerDb, ALICE_UID);

  await assertSucceeds(aliceDb.collection("competition_rooms").doc(roomId).set(validRoomPayload(roomId, ALICE_UID)));
  await assertSucceeds(anonDb.collection("competition_rooms").doc(roomId).get());
  await assertFails(anonDb.collection("competition_rooms").get());
  await assertFails(bobDb.collection("competition_rooms").get());
  await assertFails(
    bobDb.collection("competition_rooms").doc(roomId).update({
      isLive: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("competition_rooms").doc(roomId).update({
      isLive: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(ownerDb.collection("competition_rooms").get());
  await assertSucceeds(
    ownerDb.collection("competition_rooms").doc(roomId).update({
      status: "SUSPENDED",
      isLive: false,
      allowCommitteeJoin: false,
      suspensionReason: "مخالفة",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("competition_rooms").doc(roomId).update({
      status: "ACTIVE",
      isLive: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Live broadcast state hides unrevealed answers and denies anonymous writes", async () => {
  const roomId = "RQ-8L5N-3Y4Q";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();

  await seedApprovedManager(ownerDb, ALICE_UID);

  await assertSucceeds(aliceDb.collection("competition_rooms").doc(roomId).set(validRoomPayload(roomId, ALICE_UID)));
  await assertFails(
    aliceDb.collection("competition_rooms").doc(roomId).collection("live_state").doc("current")
      .set(validLiveStatePayload(roomId, ALICE_UID, { showAnswer: false, revealedAnswer: "البقرة" }))
  );
  await assertSucceeds(
    aliceDb.collection("competition_rooms").doc(roomId).collection("live_state").doc("current")
      .set(validLiveStatePayload(roomId, ALICE_UID, { showAnswer: false, revealedAnswer: "" }))
  );
  await assertSucceeds(anonDb.collection("competition_rooms").doc(roomId).collection("live_state").doc("current").get());
  await assertFails(
    anonDb.collection("competition_rooms").doc(roomId).collection("live_state").doc("current")
      .set(validLiveStatePayload(roomId, ALICE_UID))
  );
});

test("Committee members cannot be listed publicly and actions require valid PIN proof", async () => {
  const roomId = "RQ-9M6P-4Z5R";
  const memberId = "cm_1234567890abcdef12345678";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();

  await seedApprovedManager(ownerDb, ALICE_UID);

  await assertSucceeds(aliceDb.collection("competition_rooms").doc(roomId).set(validRoomPayload(roomId, ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("competition_rooms").doc(roomId).collection("committee_members").doc(memberId)
      .set(validCommitteeMemberPayload(roomId, memberId, ALICE_UID))
  );
  await assertFails(anonDb.collection("competition_rooms").doc(roomId).collection("committee_members").get());
  await assertSucceeds(anonDb.collection("competition_rooms").doc(roomId).collection("committee_members").doc(memberId).get());
  await assertFails(
    anonDb.collection("competition_rooms").doc(roomId).collection("committee_actions").doc("act_bad1")
      .set(validCommitteeActionPayload(roomId, "act_bad1", memberId, { pinProof: WRONG_PIN_HASH }))
  );
  await assertSucceeds(
    anonDb.collection("competition_rooms").doc(roomId).collection("committee_actions").doc("act_good1")
      .set(validCommitteeActionPayload(roomId, "act_good1", memberId))
  );
  await assertSucceeds(
    aliceDb.collection("competition_rooms").doc(roomId).collection("committee_actions").doc("act_good1")
      .update({ status: "APPLIED", updatedAt: new Date(Date.now() - 100) })
  );
  // Spoofed memberName with valid PIN proof must be rejected
  await assertFails(
    anonDb.collection("competition_rooms").doc(roomId).collection("committee_actions").doc("act_spoof")
      .set(validCommitteeActionPayload(roomId, "act_spoof", memberId, { memberName: "مدير مزيف" }))
  );
});

test("Suspended Google-UID manager loses room, live_state, committee writes and disabled committee blocks actions", async () => {
  const roomId = "RQ-3H7K-2M4N";
  const memberId = "cm_abcdef1234567890abcdef12";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();

  // Unapproved Google user cannot create a room
  await assertFails(aliceDb.collection("competition_rooms").doc(roomId).set(validRoomPayload(roomId, ALICE_UID)));

  // Approve Alice as MANAGER
  await seedApprovedManager(ownerDb, ALICE_UID);
  await assertSucceeds(aliceDb.collection("competition_rooms").doc(roomId).set(validRoomPayload(roomId, ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("competition_rooms").doc(roomId).collection("committee_members").doc(memberId)
      .set(validCommitteeMemberPayload(roomId, memberId, ALICE_UID))
  );

  // Disabling allowCommitteeJoin blocks committee actions immediately
  await assertSucceeds(
    ownerDb.collection("competition_rooms").doc(roomId).update({
      allowCommitteeJoin: false,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    anonDb.collection("competition_rooms").doc(roomId).collection("committee_actions").doc("act_blocked1")
      .set(validCommitteeActionPayload(roomId, "act_blocked1", memberId))
  );

  // Suspending Alice's activation immediately blocks her room, live_state, and committee_members writes
  await assertSucceeds(
    ownerDb.collection("activations").doc(ALICE_UID).update({
      status: "SUSPENDED",
      rejectionReason: "إيقاف إداري",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("competition_rooms").doc(roomId).update({
      isLive: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("competition_rooms").doc(roomId).collection("live_state").doc("current")
      .set(validLiveStatePayload(roomId, ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("competition_rooms").doc(roomId).collection("committee_members").doc(memberId)
      .update({ isActive: false, updatedAt: new Date(Date.now() - 100) })
  );
  // Owner bypass still works to suspend/audit the room
  await assertSucceeds(
    ownerDb.collection("competition_rooms").doc(roomId).update({
      status: "SUSPENDED",
      isLive: false,
      allowCommitteeJoin: false,
      suspensionReason: "إيقاف صلاحية المدير",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Unapproved device IDs cannot create rooms and suspended rooms block live state writes", async () => {
  const roomId = "RQ-5T2W-8N9C";
  const fakeDeviceUid = "device_RQ-FAKE-0000-0000";
  const approvedDeviceUid = "device_RQ-APPR-1111-2222";
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  // Unapproved device ID rejected
  await assertFails(
    anonDb.collection("competition_rooms").doc(roomId).set(validRoomPayload(roomId, fakeDeviceUid))
  );

  // Seed an approved manager activation record by owner
  const now = new Date(Date.now() - 3000);
  await assertSucceeds(
    ownerDb.collection("activations").doc(approvedDeviceUid).set({
      userId: approvedDeviceUid,
      displayName: "مدير معتمد",
      email: "mgr@example.com",
      organizationName: "مسجد النور",
      note: "",
      requestedRole: "MANAGER",
      approvedRole: "MANAGER",
      requestedPlan: "ONE_MONTH",
      requestedDays: 30,
      approvedDays: 30,
      status: "APPROVED",
      rejectionReason: "",
      deviceSignatureKey: "RQ-APPR-1111-2222",
      boundDeviceKey: "RQ-APPR-1111-2222",
      createdAt: now,
      updatedAt: now,
      activatedAt: now,
      expiresAt: new Date(Date.now() + 86400 * 1000 * 10),
    })
  );

  // Approved device manager can create room and push live state
  await assertSucceeds(
    anonDb.collection("competition_rooms").doc(roomId).set(validRoomPayload(roomId, approvedDeviceUid))
  );
  // Device manager cannot overwrite broadcastToken on update
  await assertFails(
    anonDb.collection("competition_rooms").doc(roomId).update({
      broadcastToken: "HijackedToken999",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Owner suspends room -> live_state updates are blocked
  await assertSucceeds(
    ownerDb.collection("competition_rooms").doc(roomId).update({
      status: "SUSPENDED",
      isLive: false,
      allowCommitteeJoin: false,
      suspensionReason: "إيقاف مؤقت",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    anonDb.collection("competition_rooms").doc(roomId).collection("live_state").doc("current")
      .set(validLiveStatePayload(roomId, approvedDeviceUid))
  );
});



