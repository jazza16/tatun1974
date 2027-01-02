const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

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

// 1. Default deny catch-all and unauthenticated rejection on protected collections
test("Unauthenticated caller cannot read or write protected officer collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauth.collection("citizen_disaster_reports").get());
  await assertFails(unauth.collection("officer_credentials").get());
  await assertFails(unauth.collection("device_security_sessions").get());
  await assertFails(unauth.collection("unknown_collection").doc("doc1").set({ foo: "bar" }));
});

// 2. Citizen disaster reports: cross-device officer read & status update + schema validation
test("Citizen disaster reports allow cross-device officer read and status update while enforcing schema", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  const validReport = {
    id: "LAP-2026-001",
    authorUid: "PUBLIC_CITIZEN_MUKOMUKO",
    disasterType: "Banjir",
    district: "Kota Mukomuko",
    status: "Diproses",
    timestamp: Date.now(),
    updatedAt: Date.now(),
  };

  // Unauthenticated citizen can create a disaster report
  await assertSucceeds(unauth.collection("citizen_disaster_reports").doc("LAP-2026-001").set(validReport));

  // Unfiltered list succeeds so officer devices (Google-signed-in or NIP-only) can read all incoming citizen reports
  await assertSucceeds(alice.collection("citizen_disaster_reports").get());
  await assertSucceeds(bob.collection("citizen_disaster_reports").get());
  await assertSucceeds(unauth.collection("citizen_disaster_reports").get());

  // Active officer (Bob or NIP-only officer) can read and update status + notes + active officer attribution
  await assertSucceeds(bob.collection("citizen_disaster_reports").doc("LAP-2026-001").get());
  await assertSucceeds(
    bob.collection("citizen_disaster_reports").doc("LAP-2026-001").update({
      status: "Divalidasi",
      additionalNotes: "Tim TRC sudah meluncur ke lokasi banjir.",
      handledByOfficerName: "YUDHA SOFRIANTO, S.A.P.",
      handledByOfficerNip: "199807202025061002",
      handledByOfficerRole: "Operator Pusdalops",
      updatedAt: Date.now(),
    })
  );
  await assertSucceeds(
    unauth.collection("citizen_disaster_reports").doc("LAP-2026-001").update({
      status: "Selesai",
      handledByOfficerName: "MANAJER PUSDALOPS",
      handledByOfficerNip: "197906072006041011",
      handledByOfficerRole: "Manajer Pusdalops-PB",
      updatedAt: Date.now(),
    })
  );

  // Mutating immutable authorUid on update must be rejected
  await assertFails(
    bob.collection("citizen_disaster_reports").doc("LAP-2026-001").update({
      authorUid: BOB_UID,
      updatedAt: Date.now(),
    })
  );

  // Non-owner cannot delete report
  await assertFails(bob.collection("citizen_disaster_reports").doc("LAP-2026-001").delete());

  // Ghost field shadow update rejected
  await assertFails(
    alice.collection("citizen_disaster_reports").doc("LAP-2026-001").set(
      { ...validReport, ghostAdminFlag: true },
      { merge: true }
    )
  );

  // Firebase Storage HTTPS download URL in fotoUrl, fotoLampiran & photoUri succeeds on create & officer read
  const storageUrl = "https://firebasestorage.googleapis.com/v0/b/jazzakallah.firebasestorage.app/o/citizen_reports%2FLAP-2026-STORAGE.jpg?alt=media";
  await assertSucceeds(
    unauth.collection("citizen_disaster_reports").doc("LAP-2026-STORAGE").set({
      ...validReport,
      id: "LAP-2026-STORAGE",
      fotoUrl: storageUrl,
      fotoLampiran: storageUrl,
      photoUri: storageUrl,
    })
  );
  await assertSucceeds(
    bob.collection("citizen_disaster_reports").doc("LAP-2026-STORAGE").get()
  );

  // Inline compressed JPEG Data URI photo evidence (e.g. 20 KB Base64) succeeds on create & officer read
  const sampleDataUri = "data:image/jpeg;base64," + "A".repeat(20000);
  await assertSucceeds(
    unauth.collection("citizen_disaster_reports").doc("LAP-2026-PHOTO-OK").set({
      ...validReport,
      id: "LAP-2026-PHOTO-OK",
      fotoUrl: sampleDataUri,
      photoUri: sampleDataUri,
    })
  );
  await assertSucceeds(
    bob.collection("citizen_disaster_reports").doc("LAP-2026-PHOTO-OK").get()
  );

  // Oversized fotoUrl / photoUri (> 400000 chars) must be rejected to protect Firestore 1 MiB document budget
  const oversizedDataUri = "data:image/jpeg;base64," + "A".repeat(400100);
  await assertFails(
    unauth.collection("citizen_disaster_reports").doc("LAP-2026-PHOTO-BIG").set({
      ...validReport,
      id: "LAP-2026-PHOTO-BIG",
      fotoUrl: oversizedDataUri,
      photoUri: oversizedDataUri,
    })
  );

  // Legacy dummy report missing id & authorUid (and carrying legacy extra field) can be synced via merge backfill
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("citizen_disaster_reports").doc("LAP-MMK-20261025-001").set({
      disasterType: "Gelombang Pasang / Rob",
      district: "Ipuh",
      status: "Divalidasi",
      legacyExtraField: true,
    });
  });
  await assertSucceeds(
    bob.collection("citizen_disaster_reports").doc("LAP-MMK-20261025-001").set(
      {
        id: "LAP-MMK-20261025-001",
        authorUid: BOB_UID,
        disasterType: "Gelombang Pasang / Rob",
        district: "Ipuh",
        status: "Divalidasi",
        photoUri: "android.resource://com.example/drawable/citizen_report_coastal_surge",
        fotoUrl: "android.resource://com.example/drawable/citizen_report_coastal_surge",
        updatedAt: Date.now(),
      },
      { merge: true }
    )
  );
  // Once authorUid is set, another caller still cannot overwrite authorUid
  await assertFails(
    unauth.collection("citizen_disaster_reports").doc("LAP-MMK-20261025-001").set(
      {
        id: "LAP-MMK-20261025-001",
        authorUid: "PUBLIC_CITIZEN_MUKOMUKO",
        disasterType: "Gelombang Pasang / Rob",
        district: "Ipuh",
        status: "Divalidasi",
        updatedAt: Date.now(),
      },
      { merge: true }
    )
  );
  // Yet full mutable-fields update preserving existing authorUid succeeds
  await assertSucceeds(
    unauth.collection("citizen_disaster_reports").doc("LAP-MMK-20261025-001").update({
      disasterType: "Gelombang Pasang / Rob",
      district: "Ipuh",
      status: "Divalidasi",
      updatedAt: Date.now(),
    })
  );
});

// 3. Officer credentials: single-doc NIP lookup allowed for Cloud PIN verification, block list, plaintext initialSecurePin & cross-user overwrite
test("Officer credentials allow single-doc NIP lookup while blocking list, plaintext initialSecurePin, and cross-user tampering", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  const validCred = {
    nip: "197906072006041011",
    ownerUid: ALICE_UID,
    fullName: "Petugas Resmi",
    pinHash: "pbkdf2$10000$" + "a".repeat(64),
    salt: "0123456789abcdef0123456789abcdef",
    isCustomPinSet: true,
    isPinChanged: true,
    initialSecurePin: "",
    updatedAt: Date.now(),
  };

  await assertSucceeds(alice.collection("officer_credentials").doc("197906072006041011").set(validCred));

  // Single-document lookup by exact NIP succeeds for fresh-install Cloud PIN verification
  await assertSucceeds(unauth.collection("officer_credentials").doc("197906072006041011").get());
  // Collection listing remains strictly denied for unauthenticated callers
  await assertFails(unauth.collection("officer_credentials").get());

  // Self-service first-time officer activation & PIN update (unauthenticated device with ownerUid = officer_nip_{nip})
  const selfNip = "199807202025061002";
  const selfCred = {
    nip: selfNip,
    ownerUid: `officer_nip_${selfNip}`,
    fullName: "YUDHA SOFRIANTO,S.A.P",
    pinHash: "pbkdf2$10000$" + "c".repeat(64),
    salt: "fedcba9876543210fedcba9876543210",
    isCustomPinSet: false,
    isPinChanged: false,
    initialSecurePin: "",
    updatedAt: Date.now(),
  };
  await assertSucceeds(unauth.collection("officer_credentials").doc(selfNip).set(selfCred));
  await assertSucceeds(
    unauth.collection("officer_credentials").doc(selfNip).set(
      {
        ...selfCred,
        pinHash: "pbkdf2$10000$" + "d".repeat(64),
        isCustomPinSet: true,
        isPinChanged: true,
        updatedAt: Date.now(),
      },
      { merge: true }
    )
  );
  // Regression guard: once upgraded to custom PIN, self-service officer_nip_{nip} owner CANNOT downgrade back to isCustomPinSet: false
  await assertFails(
    unauth.collection("officer_credentials").doc(selfNip).set(
      {
        ...selfCred,
        pinHash: "pbkdf2$10000$" + "0".repeat(64),
        isCustomPinSet: false,
        isPinChanged: false,
        updatedAt: Date.now(),
      },
      { merge: true }
    )
  );

  // Reject non-empty initialSecurePin
  await assertFails(
    alice.collection("officer_credentials").doc("197906072006041012").set({
      ...validCred,
      nip: "197906072006041012",
      initialSecurePin: "041012",
    })
  );

  // Login metadata update (lastLoginAt / lastLoginDevice) preserving ownerUid & pinHash succeeds
  await assertSucceeds(
    unauth.collection("officer_credentials").doc("197906072006041011").set(
      {
        ...validCred,
        lastLoginAt: Date.now(),
        lastLoginDevice: "Pixel Test Device",
        updatedAt: Date.now(),
      },
      { merge: true }
    )
  );

  // First-time activation of an admin-seeded HITATUN ARAZAK record with empty pinHash/salt succeeds while preserving ownerUid
  const hitatunNip = "197401282006041006";
  // Seed unhashed record via rules-bypass and verify unauthenticated first-time hash activation works
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("officer_credentials").doc(hitatunNip).set({
      nip: hitatunNip,
      ownerUid: ALICE_UID,
      fullName: "HITATUN ARAZAK",
      pinHash: "",
      salt: "",
      isCustomPinSet: false,
      isPinChanged: false,
      initialSecurePin: "",
      updatedAt: Date.now(),
    });
  });
  await assertSucceeds(
    unauth.collection("officer_credentials").doc(hitatunNip).set(
      {
        nip: hitatunNip,
        ownerUid: ALICE_UID,
        fullName: "HITATUN ARAZAK",
        pinHash: "pbkdf2$10000$" + "e".repeat(64),
        salt: "11223344556677889900aabbccddeeff",
        isCustomPinSet: false,
        isPinChanged: false,
        initialSecurePin: "",
        lastLoginAt: Date.now(),
        updatedAt: Date.now(),
      },
      { merge: true }
    )
  );

  // Already-hashed record CANNOT be unilaterally overwritten/reset to another hash while staying isCustomPinSet: false
  await assertFails(
    unauth.collection("officer_credentials").doc(hitatunNip).set({
      nip: hitatunNip,
      ownerUid: ALICE_UID,
      fullName: "HITATUN ARAZAK",
      role: "Manajer Pusdalops-PB",
      unit: "Pusdalops BPBD Kab. Mukomuko",
      shift: "Manajerial 24 Jam",
      phone: "",
      pinHash: "pbkdf2$10000$" + "f".repeat(64),
      salt: "ffeeddccbbaa00998877665544332211",
      isCustomPinSet: false,
      isPinChanged: false,
      initialSecurePin: "",
      lastLoginAt: 0,
      lastLoginDevice: "",
      updatedAt: Date.now(),
    })
  );

  // Officer can upgrade an uncustomized Admin-seeded record to a personal custom PIN (preserving ownerUid)
  await assertSucceeds(
    unauth.collection("officer_credentials").doc(hitatunNip).set({
      nip: hitatunNip,
      ownerUid: ALICE_UID,
      fullName: "HITATUN ARAZAK",
      role: "Manajer Pusdalops-PB",
      unit: "Pusdalops BPBD Kab. Mukomuko",
      shift: "Manajerial 24 Jam",
      phone: "",
      pinHash: "pbkdf2$10000$" + "9".repeat(64),
      salt: "11223344556677889900aabbccddeeff",
      isCustomPinSet: true,
      isPinChanged: true,
      initialSecurePin: "",
      lastLoginAt: Date.now(),
      lastLoginDevice: "Pixel Officer Device",
      updatedAt: Date.now(),
    })
  );

  // CRITICAL ANTI-REVERT: Once isCustomPinSet == true, unauthenticated client/reinstall MUST NOT downgrade back to default!
  await assertFails(
    unauth.collection("officer_credentials").doc(hitatunNip).set({
      nip: hitatunNip,
      ownerUid: ALICE_UID,
      fullName: "HITATUN ARAZAK",
      role: "Manajer Pusdalops-PB",
      unit: "Pusdalops BPBD Kab. Mukomuko",
      shift: "Manajerial 24 Jam",
      phone: "",
      pinHash: "pbkdf2$10000$" + "0".repeat(64),
      salt: "ffeeddccbbaa00998877665544332211",
      isCustomPinSet: false,
      isPinChanged: false,
      initialSecurePin: "",
      lastLoginAt: 0,
      lastLoginDevice: "",
      updatedAt: Date.now(),
    })
  );

  // Legacy custom-PIN doc (created before isPinChanged field existed) can still sync lastLoginAt/lastLoginDevice
  // and backfill isPinChanged: true without PERMISSION_DENIED, while still blocking any downgrade of isCustomPinSet.
  const legacyCustomNip = "198501012010011005";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("officer_credentials").doc(legacyCustomNip).set({
      nip: legacyCustomNip,
      ownerUid: ALICE_UID,
      fullName: "PETUGAS LEGACY CUSTOM",
      role: "Operator Pusdalops",
      unit: "Pusdalops BPBD Kab. Mukomuko",
      shift: "Shift Siaga 24 Jam",
      phone: "",
      pinHash: "pbkdf2$10000$" + "c".repeat(64),
      salt: "0123456789abcdef0123456789abcdef",
      isCustomPinSet: true,
      initialSecurePin: "",
      lastLoginAt: 0,
      lastLoginDevice: "",
      updatedAt: Date.now(),
    });
  });
  await assertSucceeds(
    unauth.collection("officer_credentials").doc(legacyCustomNip).set(
      {
        nip: legacyCustomNip,
        ownerUid: ALICE_UID,
        fullName: "PETUGAS LEGACY CUSTOM",
        role: "Operator Pusdalops",
        unit: "Pusdalops BPBD Kab. Mukomuko",
        shift: "Shift Siaga 24 Jam",
        phone: "",
        pinHash: "pbkdf2$10000$" + "c".repeat(64),
        salt: "0123456789abcdef0123456789abcdef",
        isCustomPinSet: true,
        isPinChanged: true,
        initialSecurePin: "",
        lastLoginAt: Date.now(),
        lastLoginDevice: "Officer Phone",
        updatedAt: Date.now(),
      },
      { merge: true }
    )
  );
  await assertFails(
    unauth.collection("officer_credentials").doc(legacyCustomNip).set(
      {
        nip: legacyCustomNip,
        ownerUid: ALICE_UID,
        fullName: "PETUGAS LEGACY CUSTOM",
        pinHash: "pbkdf2$10000$" + "c".repeat(64),
        salt: "0123456789abcdef0123456789abcdef",
        isCustomPinSet: false,
        isPinChanged: false,
        updatedAt: Date.now(),
      },
      { merge: true }
    )
  );

  // Even signed-in owner (Alice) CANNOT downgrade an already-custom PIN doc back to isCustomPinSet: false
  await assertFails(
    alice.collection("officer_credentials").doc("197906072006041011").update({
      pinHash: "pbkdf2$10000$" + "0".repeat(64),
      isCustomPinSet: false,
      isPinChanged: false,
      updatedAt: Date.now(),
    })
  );

  // Partial login-metadata and profile-metadata updates (matching updateCredentialLoginMetadata & updateCredentialProfileMetadataSuspend) succeed without touching pinHash/salt/isCustomPinSet
  await assertSucceeds(
    unauth.collection("officer_credentials").doc("197906072006041011").update({
      role: "Operator Pusdalops",
      lastLoginAt: Date.now(),
      lastLoginDevice: "Safe Partial Device",
      updatedAt: Date.now(),
      isPinChanged: true,
    })
  );
  await assertSucceeds(
    alice.collection("officer_credentials").doc("197906072006041011").update({
      fullName: "Petugas Resmi Terverifikasi",
      phone: "08120000117",
      updatedAt: Date.now(),
    })
  );

  // Bob cannot overwrite Alice's Google-owned credential (neither changing ownerUid nor tampering pinHash), and nobody can delete it
  await assertFails(
    bob.collection("officer_credentials").doc("197906072006041011").set({
      ...validCred,
      ownerUid: BOB_UID,
      pinHash: "pbkdf2$10000$" + "b".repeat(64),
    })
  );
  await assertFails(
    bob.collection("officer_credentials").doc("197906072006041011").update({
      pinHash: "pbkdf2$10000$" + "b".repeat(64),
      salt: "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
      isCustomPinSet: true,
      isPinChanged: true,
      updatedAt: Date.now(),
    })
  );
  await assertFails(alice.collection("officer_credentials").doc("197906072006041011").delete());
});

// 4. Device security sessions, login activities & failures (Play Integrity audit)
test("Device security sessions, login activities & append-only failures enforce schema and delete ownership", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("device_security_sessions").doc("197906072006041011").set({
      sessionId: "sess-001",
      ownerUid: ALICE_UID,
      officerNip: "197906072006041011",
      officerName: "PETUGAS CONTOH",
      officerRole: "Operator Pusdalops",
      integrityToken: "classic-token-payload-12345",
      tokenHash: "classic-token-payload",
      tokenLength: 27,
      tokenSource: "PLAY_INTEGRITY_CLASSIC",
      classicNonce: "nonce-abc-123",
      verdict: "MEETS_STRONG_INTEGRITY",
      deviceVerdict: "HARDWARE_BACKED_EVALUATION",
      deviceId: "android-hw-id-01",
      deviceModel: "Google Pixel 8",
      deviceBrand: "google",
      deviceManufacturer: "Google",
      deviceHardware: "shiba",
      deviceFingerprintHash: "a1b2c3d4e5f6",
      isEmulator: false,
      osVersion: "Android 14 (API 34)",
      sdkInt: 34,
      appVersion: "1.0.0",
      loginMethod: "PIN_CLOUD",
      loginStatus: "SUCCESS",
      loginAction: "LOGIN_SUCCESSFUL_CLOUD_VERIFIED",
      loginCount: 2,
      lastActivityDetail: "Login PIN Cloud terverifikasi",
      isVerified: true,
      accessGranted: true,
      adminVerified: true,
      adminVerifiedBy: "Admin Pusdalops",
      adminVerifiedAt: Date.now(),
      adminVerificationNote: "Hardware terverifikasi asli",
      targetModule: "RUANG_KERJA",
      timestamp: Date.now(),
    })
  );
  // Single-doc get allowed for Ruang Kerja verification; unauthenticated collection list blocked
  await assertSucceeds(unauth.collection("device_security_sessions").doc("197906072006041011").get());
  await assertFails(unauth.collection("device_security_sessions").get());
  // Authenticated admin can list all sessions
  await assertSucceeds(bob.collection("device_security_sessions").get());
  // Admin can update verification & access permission fields
  await assertSucceeds(
    bob.collection("device_security_sessions").doc("197906072006041011").update({
      adminVerified: true,
      adminVerifiedBy: "Admin Bob",
      adminVerifiedAt: Date.now(),
      accessGranted: false,
      loginStatus: "REVOKED",
    })
  );
  // Non-owner cannot delete session, owner can delete
  await assertFails(
    bob.collection("device_security_sessions").doc("197906072006041011").delete()
  );
  await assertSucceeds(
    alice.collection("device_security_sessions").doc("197906072006041011").delete()
  );

  // Append-only device_login_activities: officer can append with signed-in UID or officer_nip_{nip}
  const activityPayload = {
    activityId: "act_001",
    ownerUid: ALICE_UID,
    sessionId: "sess-001",
    officerNip: "197906072006041011",
    officerName: "PETUGAS CONTOH",
    officerRole: "Operator Pusdalops",
    loginMethod: "PIN_CLOUD",
    loginStatus: "SUCCESS",
    action: "LOGIN_SUCCESSFUL_CLOUD_VERIFIED",
    verdict: "MEETS_STRONG_INTEGRITY",
    deviceVerdict: "HARDWARE_BACKED_EVALUATION",
    tokenSource: "PLAY_INTEGRITY_CLASSIC",
    tokenHash: "classic-token-hash",
    tokenLength: 120,
    classicNonce: "nonce-abc-123",
    deviceId: "android-hw-id-01",
    deviceModel: "Google Pixel 8",
    deviceBrand: "google",
    deviceHardware: "shiba",
    deviceFingerprintHash: "a1b2c3d4e5f6",
    osVersion: "Android 14 (API 34)",
    sdkInt: 34,
    isEmulator: false,
    appVersion: "1.0.0",
    accessGranted: true,
    detail: "Login berhasil",
    timestamp: Date.now(),
  };
  await assertSucceeds(alice.collection("device_login_activities").doc("act_001").set(activityPayload));
  // Unauthenticated NIP-only officer login can append activity with matching officer_nip_{nip} ownerUid
  await assertSucceeds(
    unauth.collection("device_login_activities").doc("act_002").set({
      ...activityPayload,
      activityId: "act_002",
      ownerUid: "officer_nip_197906072006041011",
      loginMethod: "BIOMETRIK",
    })
  );
  // Admin Security Panel (with or without Google Sign-In) can read & list login activities
  await assertSucceeds(unauth.collection("device_login_activities").get());
  await assertSucceeds(unauth.collection("device_login_activities").doc("act_001").get());
  // Authenticated admin can also read & list all login activities
  await assertSucceeds(bob.collection("device_login_activities").get());
  // Append-only: nobody can update an existing activity
  await assertFails(alice.collection("device_login_activities").doc("act_001").update({ loginStatus: "TAMPERED" }));
  // Non-owner cannot delete; owner can delete
  await assertFails(bob.collection("device_login_activities").doc("act_001").delete());
  await assertSucceeds(alice.collection("device_login_activities").doc("act_001").delete());
  // Ghost field rejected on device_login_activities
  await assertFails(
    alice.collection("device_login_activities").doc("act_ghost").set({
      ...activityPayload,
      activityId: "act_ghost",
      ghostField: "bad",
    })
  );

  // Append-only audit log
  await assertSucceeds(
    alice.collection("device_security_failures").doc("fail-001").set({
      failureId: "fail-001",
      ownerUid: ALICE_UID,
      officerNip: "197906072006041011",
      reason: "Play Integrity failed",
      timestamp: Date.now(),
    })
  );
  await assertFails(
    alice.collection("device_security_failures").doc("fail-001").update({ reason: "tampered" })
  );
  await assertFails(alice.collection("device_security_failures").doc("fail-001").delete());
});

// 5. Heartbeats, Pings, Officers, Backups & ID poisoning
test("Heartbeats, pings, officers, and ID poisoning checks", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    alice.collection("device_heartbeats").doc("dev_01").set({
      deviceId: "dev_01",
      ownerUid: ALICE_UID,
      status: "ONLINE",
      lastSeen: Date.now(),
    })
  );
  await assertSucceeds(
    alice.collection("network_pings").doc("dev_01").set({
      deviceId: "dev_01",
      ownerUid: ALICE_UID,
      pingTimestamp: Date.now(),
    })
  );
  // Reject ghost field on network_pings
  await assertFails(
    alice.collection("network_pings").doc("dev_02").set({
      deviceId: "dev_02",
      ownerUid: ALICE_UID,
      pingTimestamp: Date.now(),
      injectedAdmin: true,
    })
  );

  // Path ID poisoning (>128 chars or invalid chars)
  await assertFails(
    alice.collection("officers").doc("bad id with spaces!").set({
      ownerUid: ALICE_UID,
      fullName: "X",
      nip: "123",
      role: "Operator",
    })
  );
});

// 6. Hardened rules: app_settings, bpbd_volunteers, officers anti-hijack, officer_sessions, admin audit logs & safe URIs
test("Hardened rules block unauthenticated config tampering, anonymous deletes, ghost fields, NIK mismatches, and unsafe URIs", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // A. app_settings: arbitrary doc blocked, unauthenticated supabase_storage_config write blocked, non-supabase URL blocked
  await assertFails(unauth.collection("app_settings").doc("secret_backdoor").get());
  await assertSucceeds(unauth.collection("app_settings").doc("document_settings").get());
  await assertFails(
    unauth.collection("app_settings").doc("supabase_storage_config").set({
      supabaseUrl: "https://evil-attacker.supabase.co",
      supabaseKey: "attacker_fake_key_123456",
      bucketName: "citizen_reports",
      updatedAt: Date.now(),
    })
  );
  await assertFails(
    alice.collection("app_settings").doc("supabase_storage_config").set({
      supabaseUrl: "http://not-https-evil.com",
      supabaseKey: "valid_length_key_123456",
      bucketName: "citizen_reports",
      updatedAt: Date.now(),
    })
  );
  await assertSucceeds(
    alice.collection("app_settings").doc("supabase_storage_config").set({
      supabaseUrl: "https://mukomukobpbd.supabase.co",
      supabaseKey: "sb_publishable_valid_key_123456",
      bucketName: "citizen_reports",
      updatedAt: Date.now(),
    })
  );

  // A2. app_settings/usage_guide: public get allowed, unauthenticated write blocked, ghost field blocked, signed-in valid write allowed
  const validUsageGuidePayload = {
    guideVersion: "v1.3.0-live.2",
    releaseTitle: "Panduan Penggunaan SIPAGAR KITA",
    updatedAtLabel: "27 November 2026",
    updatedBy: "Admin Pusdalops BPBD",
    updatedAt: Date.now(),
    citizenSummary: "Panduan ringkas untuk warga Mukomuko tanpa login.",
    officerSummary: "Panduan ringkas untuk petugas Pusdalops dan TRC.",
    citizenSteps: [
      {
        stepNumber: 1,
        title: "Pantau Cuaca",
        description: "Pilih kecamatan di beranda untuk memantau cuaca.",
        moduleTag: "Beranda"
      }
    ],
    officerSteps: [
      {
        stepNumber: 1,
        title: "Login Petugas",
        description: "Masuk memakai NIP dan PIN Cloud.",
        moduleTag: "Autentikasi"
      }
    ]
  };
  await assertSucceeds(unauth.collection("app_settings").doc("usage_guide").get());
  await assertFails(unauth.collection("app_settings").doc("usage_guide").set(validUsageGuidePayload));
  await assertFails(
    alice.collection("app_settings").doc("usage_guide").set({
      ...validUsageGuidePayload,
      unexpectedAdminFlag: true
    })
  );
  await assertSucceeds(alice.collection("app_settings").doc("usage_guide").set(validUsageGuidePayload));

  // B. bpbd_volunteers: 16-digit NIK PK enforced, ghost fields blocked, immutable registeredAt/nik, unsafe URI blocked
  const validVolunteer = {
    nik: "1706011408910099",
    id: "REL-MMK-00099",
    fullName: "Budi Santoso",
    phoneNumber: "081234567890",
    organization: "PMI Mukomuko",
    skillsCsv: "SAR|Medis",
    homeDistrict: "Kota Mukomuko",
    assignedDistrict: "",
    assignedPoskoName: "",
    assignedShift: "",
    status: "Pending",
    isActive: true,
    needsAssistance: false,
    assistanceNote: "",
    selfiePhotoUri: "https://mukomukobpbd.supabase.co/storage/v1/object/public/selfie.jpg",
    certificatePhotoUri: null,
    waktu_checkin: null,
    waktu_checkout: null,
    suratTugasNumber: "",
    suratTugasPdfPath: null,
    registeredAt: 1700000000000,
    updatedAt: 1700000000000,
    verifiedByOfficer: "",
    isSyncedToCloud: true,
  };
  await assertSucceeds(
    unauth.collection("bpbd_volunteers").doc("1706011408910099").set(validVolunteer)
  );
  // Reject doc ID != nik or invalid NIK length
  await assertFails(
    unauth.collection("bpbd_volunteers").doc("1706011408910000").set(validVolunteer)
  );
  await assertFails(
    unauth.collection("bpbd_volunteers").doc("12345").set({ ...validVolunteer, nik: "12345" })
  );
  // Reject ghost field
  await assertFails(
    unauth.collection("bpbd_volunteers").doc("1706011408910088").set({
      ...validVolunteer,
      nik: "1706011408910088",
      ghostAdmin: true,
    })
  );
  // Reject javascript: URI
  await assertFails(
    unauth.collection("bpbd_volunteers").doc("1706011408910077").set({
      ...validVolunteer,
      nik: "1706011408910077",
      selfiePhotoUri: "javascript:alert(1)",
    })
  );
  // Reject tampering with registeredAt on update; allow valid status update
  await assertFails(
    alice.collection("bpbd_volunteers").doc("1706011408910099").update({
      registeredAt: 1800000000000,
      updatedAt: Date.now(),
    })
  );
  await assertSucceeds(
    alice.collection("bpbd_volunteers").doc("1706011408910099").update({
      status: "Verified",
      verifiedByOfficer: "Admin Pusdalops",
      updatedAt: Date.now(),
    })
  );

  // C. officers: unauthenticated caller cannot delete or hijack Google-owned officer doc
  await assertSucceeds(
    alice.collection("officers").doc("198001012005011001").set({
      id: "officer_198001012005011001",
      ownerUid: ALICE_UID,
      fullName: "Petugas Google",
      nip: "198001012005011001",
      role: "Operator Pusdalops",
      updatedAt: Date.now(),
    })
  );
  await assertFails(
    unauth.collection("officers").doc("198001012005011001").delete()
  );
  await assertFails(
    unauth.collection("officers").doc("198001012005011001").set(
      {
        ownerUid: "officer_nip_198001012005011001",
        fullName: "Dibajak",
        nip: "198001012005011001",
        role: "Manajer",
        updatedAt: Date.now(),
      },
      { merge: true }
    )
  );

  // D. officer_sessions: NIP-only session still works normally, ghost fields & unauth delete of Google session blocked
  await assertSucceeds(
    unauth.collection("officer_sessions").doc("199807202025061002").set({
      sessionId: "sess-nip-1",
      ownerUid: "199807202025061002",
      nip: "199807202025061002",
      officerNip: "199807202025061002",
      officerName: "YUDHA SOFRIANTO",
      device_name: "Samsung Galaxy A55",
      os_version: "Android 14",
      login_time: Date.now(),
      is_active: true,
      accessGranted: true,
      timestamp: Date.now(),
    })
  );
  await assertSucceeds(
    unauth.collection("officer_sessions").doc("199807202025061002").get()
  );
  await assertFails(
    unauth.collection("officer_sessions").doc("199807202025061002").set({
      nip: "199807202025061002",
      device_name: "Pixel",
      os_version: "Android 14",
      login_time: Date.now(),
      is_active: true,
      extraInjectedField: "hack",
    })
  );
  await assertSucceeds(
    alice.collection("officer_sessions").doc("197906072006041011").set({
      ownerUid: ALICE_UID,
      nip: "197906072006041011",
      device_name: "Pixel 8",
      os_version: "Android 14",
      login_time: Date.now(),
      is_active: true,
      accessGranted: true,
      timestamp: Date.now(),
    })
  );
  await assertFails(
    unauth.collection("officer_sessions").doc("197906072006041011").delete()
  );
  await assertSucceeds(
    alice.collection("officer_sessions").doc("197906072006041011").delete()
  );

  // E. admin_access_audit_logs: rejects missing/invalid schema, accepts valid audit log, blocks update
  await assertFails(
    alice.collection("admin_access_audit_logs").doc("log_bad").set({ random: "data" })
  );
  await assertSucceeds(
    alice.collection("admin_access_audit_logs").doc("log_ok").set({
      officerNip: "197906072006041011",
      officerName: "Manajer Pusdalops",
      officerRole: "Manajer Pusdalops-PB",
      actionCode: "ADMIN_GRANTED",
      actionTitle: "Kelola Personil",
      success: true,
      detail: "Verifikasi berhasil",
      timestamp: Date.now(),
      deviceModel: "Pixel 8",
    })
  );
  await assertFails(
    alice.collection("admin_access_audit_logs").doc("log_ok").update({ success: false })
  );

  // F. device_heartbeats & network_pings: stranger cannot delete another user's telemetry
  await assertSucceeds(
    alice.collection("device_heartbeats").doc("dev_alice").set({
      deviceId: "dev_alice",
      ownerUid: ALICE_UID,
      status: "ONLINE",
      lastSeen: Date.now(),
    })
  );
  await assertFails(bob.collection("device_heartbeats").doc("dev_alice").delete());
  await assertFails(unauth.collection("device_heartbeats").doc("dev_alice").delete());

  // G. citizen_disaster_reports: unsafe javascript: URI & timestamp tampering blocked
  await assertFails(
    unauth.collection("citizen_disaster_reports").doc("LAP-BAD-URI").set({
      id: "LAP-BAD-URI",
      authorUid: "PUBLIC_CITIZEN_MUKOMUKO",
      disasterType: "Banjir",
      district: "Kota Mukomuko",
      status: "Diproses",
      fotoUrl: "javascript:alert(1)",
      timestamp: 1700000000000,
      updatedAt: 1700000000000,
    })
  );
});

// 8. Incident Command System (incident_commands): Dynamic IC appointment & RBAC protection of IC and SK fields
test("Incident commands enforce schema and restrict IC & Nomor SK editing to Manajer or Pusdalops account holders", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();

  const validCommandByManajer = {
    id: "ics_active_mukomuko",
    incidentName: "Banjir Bandang & Longsor Mukomuko",
    location: "Kec. Kota Mukomuko & Air Dikit",
    status: "Tanggap Darurat",
    icName: "CHOIRUL HUDA",
    icTitleAgency: "Bupati Mukomuko / Komandan Tanggap Darurat",
    skNumber: "188.45/312/KPTS/BPBD/2026",
    skDate: "2026-11-29",
    sectionOperationsOfficer: "HITATUN ARAZAK (Manajer Pusdalops-PB • NIP. 197401282006041006)",
    sectionPlanningOfficer: "DESTRI GANDALIA, S.STP, M.A.P (Supervisor BPBD • NIP. 198812242010102001)",
    sectionLogisticsOfficer: "AHMAD HIDAYAT SYAH (Staf Logistik/TRC • NIP. 197302182006041005)",
    sectionAdminOfficer: "AAN FITRADINATA, SE (Koord. Administrasi • NIP. 197903122006041007)",
    poskoUtamaName: "Pos Komando Utama Penanganan Darurat Bencana Kab. Mukomuko",
    poskoUtamaLocation: "Kantor BPBD Kab. Mukomuko",
    poskoLapanganSummary: "Pos Lapangan Kec. Kota Mukomuko & Air Dikit",
    deputyCommander: "RURI IRWANDI, ST, MT (Pengawas BPBD • NIP. 197906072006041011)",
    commandStaffSafety: "DESTRI GANDALIA, S.STP, M.A.P (Supervisor BPBD • NIP. 198812242010102001)",
    commandStaffHumas: "YUDHA SOFRIANTO, S.A.P. (Operator Pusdalops • NIP. 199807202025061002)",
    commandStaffLiaison: "AAN FITRADINATA, SE (Koord. Administrasi • NIP. 197903122006041007)",
    skSkpdbNumber: "300.2.6/001-SKPDB/BPBD-MMK/XII/2026",
    skpdbActivatedAt: "2026-11-29",
    skSkpdbActiveDurationDays: 14,
    casualtiesSummary: "110 Pengungsi • 0 MD • 2 LB • 5 LR",
    volunteersSummary: "18 Relawan Aktif di 5 Posko",
    logisticsSummary: "61 Rumah Terdampak • 4 Kebutuhan Mendesak",
    icInstructions: [
      {
        id: "INS-01",
        timestampWib: "29 Nov 2026, 08:30 WIB",
        icName: "CHOIRUL HUDA",
        icTitleAgency: "Bupati Mukomuko",
        instructionText: "Kerahkan seluruh tim TRC dan alat berat lintas sektor ke titik longsor Air Dikit.",
        priority: "KOMANDO UTAMA",
      },
    ],
    updatedByName: "HITATUN ARAZAK",
    updatedByNip: "197401282006041006",
    updatedByRole: "Manajer Pusdalops-PB",
    updatedAt: Date.now(),
  };

  // Non-Manajer / Non-Pusdalops role (e.g. Staf TRC / Relawan) cannot create initial IC & SK appointment
  await assertFails(
    unauth.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      updatedByRole: "Staf Logistik & TRC",
    })
  );

  // Manajer Pusdalops-PB can create the incident_commands document
  await assertSucceeds(
    alice.collection("incident_commands").doc("ics_active_mukomuko").set(validCommandByManajer)
  );

  // Pusdalops / IC / SKPDB role can update IC, Nomor SK, & SK Aktivasi SKPDB
  await assertSucceeds(
    unauth.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      icName: "AKBP Yana Supriatna, S.I.K., M.Si.",
      icTitleAgency: "Kapolres Mukomuko",
      skNumber: "188.45/319/KPTS/BUPATI-MMK/2026",
      skDate: "2026-11-30",
      updatedByName: "YUDHA SOFRIANTO, S.A.P.",
      updatedByNip: "199807202025061002",
      updatedByRole: "SKPDB",
      updatedAt: Date.now(),
    })
  );

  // Non-authorized role (TRC) CANNOT change IC/SK, status, or skSkpdbNumber
  await assertFails(
    unauth.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      icName: "Petugas TRC Tanpa SK",
      icTitleAgency: "Anggota TRC",
      skNumber: "SK-PALSU-001",
      skDate: "2026-11-30",
      updatedByRole: "Tim Reaksi Cepat (TRC)",
      updatedAt: Date.now(),
    })
  );
  await assertFails(
    unauth.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      status: "Kondusif",
      updatedByRole: "Tim Reaksi Cepat (TRC)",
      updatedAt: Date.now(),
    })
  );
  await assertFails(
    unauth.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      skSkpdbNumber: "300.2.6/PALSU/2026",
      updatedByRole: "Tim Reaksi Cepat (TRC)",
      updatedAt: Date.now(),
    })
  );

  // Warga / Relawan cannot write to incident_commands
  await assertFails(
    unauth.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      updatedByRole: "Warga",
      updatedAt: Date.now(),
    })
  );

  // Blank section officer is rejected by mandatory SKPDB schema
  await assertFails(
    alice.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      sectionOperationsOfficer: "",
      updatedAt: Date.now(),
    })
  );

  // Invalid status outside ['Kondusif', 'Siaga', 'Tanggap Darurat', 'Pemulihan'] is rejected
  await assertFails(
    alice.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      status: "Status Tidak Valid",
    })
  );

  // Authorized role (Manajer / SKPDB) can attach an official SK Setda PDF (<= 5 MB, HTTPS)
  const withSetdaSk = {
    ...validCommandByManajer,
    skSkpdbSource: "SETDA",
    uploadedSkSetdaUrl: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/e_office_mails%2Fsk_skpdb_setda%2Fsk_setda.pdf?alt=media",
    uploadedSkSetdaFileName: "SK_Bupati_SKPDB_Setda_2026.pdf",
    uploadedSkSetdaMimeType: "application/pdf",
    uploadedSkSetdaSizeBytes: 512000,
    uploadedSkSetdaUploadedBy: "HITATUN ARAZAK",
    uploadedSkSetdaUploadedAt: Date.now(),
    updatedAt: Date.now(),
  };
  await assertSucceeds(
    alice.collection("incident_commands").doc("ics_active_mukomuko").set(withSetdaSk)
  );

  // Operational officer (TRC) CAN update logisticsSummary when IC/SK/Setda SK fields remain unchanged
  await assertSucceeds(
    unauth.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...withSetdaSk,
      logisticsSummary: "65 Rumah Terdampak • 4 Kebutuhan Mendesak",
      updatedByName: "AHMAD HIDAYAT SYAH",
      updatedByRole: "Tim Reaksi Cepat (TRC)",
      updatedAt: Date.now(),
    })
  );

  // Non-authorized operational role (TRC) CANNOT alter uploaded SK Setda fields
  await assertFails(
    unauth.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...withSetdaSk,
      uploadedSkSetdaUrl: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/e_office_mails%2Fsk_skpdb_setda%2Fpalsu.pdf?alt=media",
      uploadedSkSetdaFileName: "SK_Palsu.pdf",
      updatedByRole: "Tim Reaksi Cepat (TRC)",
      updatedAt: Date.now(),
    })
  );

  // Non-HTTPS URL or oversized (> 5 MB) or invalid MIME type for uploaded SK Setda is rejected
  await assertFails(
    alice.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      skSkpdbSource: "SETDA",
      uploadedSkSetdaUrl: "javascript:alert(1)",
      uploadedSkSetdaFileName: "bad.pdf",
      uploadedSkSetdaMimeType: "application/pdf",
      uploadedSkSetdaSizeBytes: 10000,
      updatedAt: Date.now(),
    })
  );
  await assertFails(
    alice.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      skSkpdbSource: "SETDA",
      uploadedSkSetdaUrl: "https://example.com/sk.pdf",
      uploadedSkSetdaFileName: "huge.pdf",
      uploadedSkSetdaMimeType: "application/pdf",
      uploadedSkSetdaSizeBytes: 6000000,
      updatedAt: Date.now(),
    })
  );
  await assertFails(
    alice.collection("incident_commands").doc("ics_active_mukomuko").set({
      ...validCommandByManajer,
      skSkpdbSource: "SETDA",
      uploadedSkSetdaUrl: "https://example.com/sk.exe",
      uploadedSkSetdaFileName: "sk.exe",
      uploadedSkSetdaMimeType: "application/x-msdownload",
      uploadedSkSetdaSizeBytes: 50000,
      updatedAt: Date.now(),
    })
  );
});

// 9. Kesekretariatan (E-Office): incoming_mails & outgoing_mails schema, RBAC Disposisi, Selesai, and Delete protection
test("E-Office incoming_mails and outgoing_mails enforce schema, Disposisi RBAC, Selesai workflow, and prohibit deletion", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const createdTs = new Date(Date.now() - 5000);

  const validIncomingMail = {
    id: "IN_TEST_001",
    nomor_surat: "005/120/SETDA/2026",
    tanggal: "2026-12-02",
    pengirim_tujuan: "Sekretariat Daerah Kab. Mukomuko",
    perihal: "Undangan Rapat Koordinasi Siaga Bencana",
    file_url: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/e_office_mails%2Fincoming%2Fscan.pdf?alt=media",
    file_name: "scan.pdf",
    file_mime_type: "application/pdf",
    status: "Baru",
    created_at: createdTs,
    created_by: "YUDHA SOFRIANTO (NIP. 199807202025061002)",
    created_by_nip: "199807202025061002",
    created_by_role: "Operator Pusdalops-PB",
    updated_at: Date.now(),
    updated_by_role: "Operator Pusdalops-PB",
  };

  // Unauthenticated public MUST NOT read or create confidential incoming_mails
  await assertFails(
    unauth.collection("incoming_mails").doc("IN_TEST_001").set(validIncomingMail)
  );
  await assertFails(
    unauth.collection("incoming_mails").get()
  );

  // Creating incoming_mails with status other than 'Baru' must fail even when authenticated
  await assertFails(
    alice.collection("incoming_mails").doc("IN_TEST_001").set({
      ...validIncomingMail,
      status: "Didisposisi",
    })
  );

  // Creating incoming_mails with non-officer role ('Warga') or unsafe file_url must fail
  await assertFails(
    alice.collection("incoming_mails").doc("IN_TEST_001").set({
      ...validIncomingMail,
      created_by_role: "Warga",
    })
  );
  await assertFails(
    alice.collection("incoming_mails").doc("IN_TEST_001").set({
      ...validIncomingMail,
      file_url: "javascript:alert(1)",
    })
  );

  // Authenticated Operator / Koord. Administrasi can create & read Surat Masuk with status 'Baru'
  await assertSucceeds(
    alice.collection("incoming_mails").doc("IN_TEST_001").set(validIncomingMail)
  );
  await assertSucceeds(
    alice.collection("incoming_mails").doc("IN_TEST_001").get()
  );
  // Public unauthenticated read of existing incoming_mails MUST fail
  await assertFails(
    unauth.collection("incoming_mails").doc("IN_TEST_001").get()
  );

  // Koord. Administrasi or Operator CANNOT issue Disposisi
  await assertFails(
    alice.collection("incoming_mails").doc("IN_TEST_001").update({
      status: "Didisposisi",
      disposisi_penerima_nama: "YUDHA SOFRIANTO, S.A.P.",
      disposisi_penerima_nip: "199807202025061002",
      disposisi_penerima_role: "Operator Pusdalops-PB",
      disposisi_instruksi: "Coba disposisi ilegal dari Koord. Administrasi",
      disposisi_by: "KOORD ADM",
      disposisi_by_nip: "198204152009011004",
      disposisi_by_role: "Koord. Administrasi",
      disposisi_at: Date.now(),
      updated_at: Date.now(),
      updated_by_role: "Koord. Administrasi",
    })
  );

  // Authenticated Manajer / Sekretaris / Kalak CAN issue Disposisi (status -> 'Didisposisi')
  await assertSucceeds(
    alice.collection("incoming_mails").doc("IN_TEST_001").update({
      status: "Didisposisi",
      disposisi_penerima_nama: "YUDHA SOFRIANTO, S.A.P.",
      disposisi_penerima_nip: "199807202025061002",
      disposisi_penerima_role: "Operator Pusdalops-PB",
      disposisi_instruksi: "Hadir mewakili BPBD dan laporkan notulensi rapat.",
      disposisi_by: "HITATUN ARAZAK (NIP. 197401282006041006)",
      disposisi_by_nip: "197401282006041006",
      disposisi_by_role: "Manajer Pusdalops-PB",
      disposisi_at: Date.now(),
      updated_at: Date.now(),
      updated_by_role: "Manajer Pusdalops-PB",
    })
  );

  // Authenticated Koord. Administrasi / Operator CAN mark Didisposisi mail as 'Selesai'
  await assertSucceeds(
    alice.collection("incoming_mails").doc("IN_TEST_001").update({
      status: "Selesai",
      selesai_by: "KOORD ADMINISTRASI (NIP. 198204152009011004)",
      selesai_by_nip: "198204152009011004",
      selesai_by_role: "Koord. Administrasi",
      selesai_catatan: "Rapat telah dihadiri dan notulensi diarsipkan.",
      selesai_at: Date.now(),
      updated_at: Date.now(),
      updated_by_role: "Koord. Administrasi",
    })
  );

  // Nobody (including Operator / Koord. Administrasi) can delete incoming_mails
  await assertFails(unauth.collection("incoming_mails").doc("IN_TEST_001").delete());
  await assertFails(alice.collection("incoming_mails").doc("IN_TEST_001").delete());

  // Outgoing mail creation, auth-only read, and delete prohibition
  const validOutgoingMail = {
    id: "OUT_TEST_001",
    nomor_surat: "360/001/BPBD-MMK/XII/2026",
    tanggal: "2026-12-02",
    pengirim_tujuan: "Bupati Mukomuko",
    perihal: "Laporan Kesiapsiagaan Bencana Hidrometeorologi",
    file_url: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/e_office_mails%2Foutgoing%2Fttd.pdf?alt=media",
    file_name: "ttd.pdf",
    file_mime_type: "application/pdf",
    is_auto_number: true,
    status: "Selesai",
    created_at: createdTs,
    created_by: "YUDHA SOFRIANTO (NIP. 199807202025061002)",
    created_by_nip: "199807202025061002",
    created_by_role: "Koord. Administrasi",
    updated_at: Date.now(),
    updated_by_role: "Koord. Administrasi",
    selesai_by: "YUDHA SOFRIANTO (NIP. 199807202025061002)",
    selesai_by_nip: "199807202025061002",
    selesai_by_role: "Koord. Administrasi",
    selesai_catatan: "",
    selesai_at: Date.now(),
    tte_doc_id: "550e8400-e29b-41d4-a716-446655440000",
    tte_verify_url: "https://sipagar-kita.web.app/verify/550e8400-e29b-41d4-a716-446655440000",
  };

  // Unauthenticated public cannot create or read outgoing_mails
  await assertFails(
    unauth.collection("outgoing_mails").doc("OUT_TEST_001").set(validOutgoingMail)
  );
  await assertSucceeds(
    alice.collection("outgoing_mails").doc("OUT_TEST_001").set(validOutgoingMail)
  );
  await assertSucceeds(
    alice.collection("outgoing_mails").doc("OUT_TEST_001").get()
  );
  await assertFails(
    unauth.collection("outgoing_mails").doc("OUT_TEST_001").get()
  );
  await assertFails(
    unauth.collection("outgoing_mails").get()
  );
  await assertFails(alice.collection("outgoing_mails").doc("OUT_TEST_001").delete());
  await assertFails(unauth.collection("outgoing_mails").doc("OUT_TEST_001").delete());
});

// 10. Tanda Tangan Elektronik (TTE) QR Code (`digital_signatures`): authenticated VALID create, public single-doc get (no login), blocked unauth list, tampering & delete block, Manager-only revocation
test("Digital signatures require auth for writes, allow public single-doc QR verification without login, block unauth list, and restrict REVOKED to Managers", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const createdTs = new Date(Date.now() - 5000);
  const docId = "550e8400-e29b-41d4-a716-446655440000";

  const validSignature = {
    doc_id: docId,
    nama_pejabat: "RURI IRWANDI, ST, MT",
    jabatan: "Kepala Pelaksana BPBD Kabupaten Mukomuko",
    tanggal_ttd: "02 Des 2026, 13:00 WIB",
    status: "VALID",
    tte_level: "TTE_INTERNAL_BPBD_MUKOMUKO",
    nip_pejabat: "197906072006041011",
    nomor_surat: "360/001/BPBD-MMK/XII/2026",
    jenis_dokumen: "Surat Keluar",
    perihal: "Laporan Kesiapsiagaan Bencana Hidrometeorologi",
    mail_id: "OUT_TEST_001",
    verify_url: `https://sipagar-kita.web.app/verify/${docId}`,
    created_by: "YUDHA SOFRIANTO (NIP. 199807202025061002)",
    created_by_role: "Operator Pusdalops-PB",
    created_at: createdTs,
  };

  // Unauthenticated client cannot forge a digital_signatures record
  await assertFails(
    unauth.collection("digital_signatures").doc(docId).set(validSignature)
  );

  // Creating with REVOKED status or non-officer role ('Warga') or mismatched doc_id must fail
  await assertFails(
    alice.collection("digital_signatures").doc(docId).set({
      ...validSignature,
      status: "REVOKED",
    })
  );
  await assertFails(
    alice.collection("digital_signatures").doc(docId).set({
      ...validSignature,
      created_by_role: "Warga",
    })
  );
  await assertFails(
    alice.collection("digital_signatures").doc("other-id-1234").set(validSignature)
  );

  // Authenticated valid creation succeeds
  await assertSucceeds(
    alice.collection("digital_signatures").doc(docId).set(validSignature)
  );

  // Anyone scanning the QR code (Polisi / BNPB / publik tanpa login) can verify the exact doc_id
  await assertSucceeds(
    unauth.collection("digital_signatures").doc(docId).get()
  );
  // Bulk unauthenticated collection listing MUST fail to prevent scraping
  await assertFails(
    unauth.collection("digital_signatures").get()
  );
  // Authenticated officer can list digital_signatures
  await assertSucceeds(
    alice.collection("digital_signatures").get()
  );

  // Operator CANNOT revoke or alter signature metadata
  await assertFails(
    alice.collection("digital_signatures").doc(docId).update({
      status: "REVOKED",
      revoked_by: "YUDHA SOFRIANTO (NIP. 199807202025061002)",
      revoked_by_nip: "199807202025061002",
      revoked_by_role: "Operator Pusdalops-PB",
      revoked_reason: "Coba batalkan dari akun operator",
      revoked_at: Date.now(),
    })
  );
  // Revoking without valid reason (< 3 chars) or altering immutable fields MUST fail
  await assertFails(
    alice.collection("digital_signatures").doc(docId).update({
      status: "REVOKED",
      revoked_by: "HITATUN ARAZAK",
      revoked_by_role: "Manajer Pusdalops-PB",
      revoked_reason: "x",
      revoked_at: Date.now(),
    })
  );
  await assertFails(
    alice.collection("digital_signatures").doc(docId).update({
      nama_pejabat: "Pejabat Palsu",
      status: "REVOKED",
      revoked_by: "HITATUN ARAZAK",
      revoked_by_role: "Manajer Pusdalops-PB",
      revoked_reason: "Revisi nomor surat",
      revoked_at: Date.now(),
    })
  );

  // Authenticated Manajer / Kalak CAN revoke an existing VALID signature while preserving immutable signer & creator fields
  await assertSucceeds(
    alice.collection("digital_signatures").doc(docId).update({
      status: "REVOKED",
      revoked_by: "HITATUN ARAZAK (NIP. 197401282006041006)",
      revoked_by_nip: "197401282006041006",
      revoked_by_role: "Manajer Pusdalops-PB",
      revoked_reason: "Surat ditarik karena ada revisi nomor dan lampiran.",
      revoked_at: Date.now(),
    })
  );

  // Public QR scan still succeeds after revocation so verifiers see RED "DOKUMEN TELAH DIBATALKAN"
  const revokedSnap = await assertSucceeds(
    unauth.collection("digital_signatures").doc(docId).get()
  );
  if (revokedSnap.data().status !== "REVOKED") {
    throw new Error("Expected public get to return REVOKED status");
  }

  // Nobody can delete a digital signature audit record
  await assertFails(alice.collection("digital_signatures").doc(docId).delete());
  await assertFails(unauth.collection("digital_signatures").doc(docId).delete());
});

// 11. TTE Approval Workflow (`signature_requests` & `outgoing_mails` tte_status transitions — authenticated-only, including Manager-only REVOKED)
test("Signature requests enforce auth-only access, PENDING creation, signatory role gating, 2FA proof on APPROVED, reason on REJECTED, Manager-only REVOKED, and no deletes", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const createdTs = new Date(Date.now() - 5000);
  const docUuid = "770e8400-e29b-41d4-a716-446655440999";

  // 1. Draft outgoing mail created by authenticated officer without QR (status Baru)
  await assertSucceeds(
    alice.collection("outgoing_mails").doc("OUT_DRAFT_001").set({
      id: "OUT_DRAFT_001",
      nomor_surat: "360/010/BPBD-MMK/XII/2026",
      tanggal: "2026-12-02",
      pengirim_tujuan: "Camat Kota Mukomuko",
      perihal: "Draf Surat Tugas Pemantauan Banjir",
      file_url: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/draft.pdf?alt=media",
      file_name: "draft.pdf",
      file_mime_type: "application/pdf",
      is_auto_number: true,
      status: "Baru",
      created_at: createdTs,
      created_by: "YUDHA SOFRIANTO (NIP. 199807202025061002)",
      created_by_nip: "199807202025061002",
      created_by_role: "Operator Pusdalops-PB",
      updated_at: Date.now(),
      updated_by_role: "Operator Pusdalops-PB",
    })
  );

  const validRequest = {
    id: "TTE_REQ_TEST_001",
    doc_id: docUuid,
    doc_title: "360/010/BPBD-MMK/XII/2026 • Draf Surat Tugas Pemantauan Banjir",
    pdf_url: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/draft.pdf?alt=media",
    requested_by: "199807202025061002",
    target_signatory: "197401282006041006",
    status: "PENDING",
    timestamp: Date.now(),
    mail_id: "OUT_DRAFT_001",
    mail_type: "OUTGOING",
    nomor_surat: "360/010/BPBD-MMK/XII/2026",
    perihal: "Draf Surat Tugas Pemantauan Banjir",
    pengirim_tujuan: "Camat Kota Mukomuko",
    tanggal: "2026-12-02",
    requested_by_name: "YUDHA SOFRIANTO",
    requested_by_role: "Operator Pusdalops-PB",
    target_signatory_name: "HITATUN ARAZAK",
    target_signatory_jabatan: "Manajer Pusdalops-PB BPBD Kabupaten Mukomuko",
    target_signatory_role: "Manajer Pusdalops-PB",
    signed_pdf_url: "",
    verify_url: `https://sipagar-kita.web.app/verify/${docUuid}`,
    rejection_reason: "",
    auth_factor: "",
    approved_at: 0,
    rejected_at: 0,
    created_at: createdTs,
  };

  // Unauthenticated client cannot submit or read signature_requests
  await assertFails(
    unauth.collection("signature_requests").doc("TTE_REQ_TEST_001").set(validRequest)
  );
  await assertFails(
    unauth.collection("signature_requests").get()
  );

  // Creating with APPROVED directly or targeting non-officer ('Warga') must FAIL
  await assertFails(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_001").set({
      ...validRequest,
      status: "APPROVED",
    })
  );
  await assertFails(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_001").set({
      ...validRequest,
      target_signatory_role: "Warga",
    })
  );

  // Authenticated valid PENDING submission succeeds
  await assertSucceeds(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_001").set(validRequest)
  );
  await assertSucceeds(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_001").get()
  );
  // Public unauthenticated read of signature_requests MUST fail
  await assertFails(
    unauth.collection("signature_requests").doc("TTE_REQ_TEST_001").get()
  );

  // Syncing outgoing mail tte_status -> PENDING while status remains 'Baru' succeeds for signed-in officer
  await assertSucceeds(
    alice.collection("outgoing_mails").doc("OUT_DRAFT_001").update({
      tte_status: "PENDING",
      tte_request_id: "TTE_REQ_TEST_001",
      tte_target_signatory: "197401282006041006",
      tte_target_signatory_name: "HITATUN ARAZAK",
      tte_rejection_reason: "",
      updated_at: Date.now(),
      updated_by_role: "Operator Pusdalops-PB",
    })
  );

  // Approving without 2FA auth_factor MUST fail
  await assertFails(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_001").update({
      status: "APPROVED",
      signed_pdf_url: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/signed_qr.pdf?alt=media",
      auth_factor: "",
      approved_at: Date.now(),
      timestamp: Date.now(),
    })
  );

  // Approving with BIOMETRIC 2FA + signed_pdf_url succeeds
  await assertSucceeds(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_001").update({
      status: "APPROVED",
      signed_pdf_url: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/signed_qr.pdf?alt=media",
      auth_factor: "BIOMETRIC",
      approved_at: Date.now(),
      timestamp: Date.now(),
    })
  );

  // Updating outgoing_mails with stamped signed PDF URL & APPROVED succeeds
  await assertSucceeds(
    alice.collection("outgoing_mails").doc("OUT_DRAFT_001").update({
      file_url: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/signed_qr.pdf?alt=media",
      file_name: "TTE_Signed_360.pdf",
      file_mime_type: "application/pdf",
      status: "Selesai",
      selesai_by: "HITATUN ARAZAK (NIP. 197401282006041006)",
      selesai_by_nip: "197401282006041006",
      selesai_by_role: "Manajer Pusdalops-PB",
      selesai_catatan: "Disetujui & TTE QR (BIOMETRIC)",
      selesai_at: Date.now(),
      tte_doc_id: docUuid,
      tte_verify_url: `https://sipagar-kita.web.app/verify/${docUuid}`,
      tte_status: "APPROVED",
      tte_request_id: "TTE_REQ_TEST_001",
      tte_target_signatory: "197401282006041006",
      tte_target_signatory_name: "HITATUN ARAZAK",
      tte_rejection_reason: "",
      updated_at: Date.now(),
      updated_by_role: "Manajer Pusdalops-PB",
    })
  );

  // Re-mutating an already APPROVED request to REJECTED MUST fail
  await assertFails(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_001").update({
      status: "REJECTED",
      rejection_reason: "Coba ubah setelah disetujui",
      rejected_at: Date.now(),
      timestamp: Date.now(),
    })
  );

  // Operator CANNOT revoke an APPROVED signature_request or outgoing_mail
  await assertFails(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_001").update({
      status: "REVOKED",
      revoked_by: "YUDHA SOFRIANTO",
      revoked_by_role: "Operator Pusdalops-PB",
      revoked_reason: "Coba revoke oleh operator",
      revoked_at: Date.now(),
      timestamp: Date.now(),
    })
  );
  await assertFails(
    alice.collection("outgoing_mails").doc("OUT_DRAFT_001").update({
      tte_status: "REVOKED",
      tte_rejection_reason: "Coba revoke oleh operator",
      updated_at: Date.now(),
      updated_by_role: "Operator Pusdalops-PB",
    })
  );

  // Manajer CAN revoke an APPROVED signature_request and sync outgoing_mail tte_status -> REVOKED
  await assertSucceeds(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_001").update({
      status: "REVOKED",
      revoked_by: "HITATUN ARAZAK (NIP. 197401282006041006)",
      revoked_by_role: "Manajer Pusdalops-PB",
      revoked_reason: "Surat ditarik resmi oleh pimpinan karena revisi substansi.",
      revoked_at: Date.now(),
      timestamp: Date.now(),
    })
  );
  await assertSucceeds(
    alice.collection("outgoing_mails").doc("OUT_DRAFT_001").update({
      tte_status: "REVOKED",
      tte_rejection_reason: "Surat ditarik resmi oleh pimpinan karena revisi substansi.",
      updated_at: Date.now(),
      updated_by_role: "Manajer Pusdalops-PB",
    })
  );

  // Rejection flow on a second request requires rejection_reason >= 3 chars
  await assertSucceeds(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_002").set({
      ...validRequest,
      id: "TTE_REQ_TEST_002",
    })
  );
  await assertFails(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_002").update({
      status: "REJECTED",
      rejection_reason: "x",
      rejected_at: Date.now(),
      timestamp: Date.now(),
    })
  );
  await assertSucceeds(
    alice.collection("signature_requests").doc("TTE_REQ_TEST_002").update({
      status: "REJECTED",
      rejection_reason: "Redaksi tujuan surat perlu disesuaikan.",
      rejected_at: Date.now(),
      timestamp: Date.now(),
    })
  );

  // Nobody can delete signature_requests
  await assertFails(alice.collection("signature_requests").doc("TTE_REQ_TEST_001").delete());
  await assertFails(unauth.collection("signature_requests").doc("TTE_REQ_TEST_001").delete());
});

test("Citizen disaster reports: HOAX status marking, reporterDeviceId & blocked_citizen_reporters rules", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();
  const reportId = "rep_hoax_test_001";
  const deviceHash = "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2";
  const blockDocId = `device_${deviceHash}`;

  // 1. Citizen creates report with hashed reporterDeviceId
  await assertSucceeds(
    unauth.collection("citizen_disaster_reports").doc(reportId).set({
      id: reportId,
      authorUid: "citizen_public_device",
      disasterType: "Banjir",
      incidentTime: "09/12/2026 20:00 WIB",
      incidentLocation: "Desa Contoh",
      district: "Kota Mukomuko",
      village: "Koto Jaya",
      latitude: -2.58,
      longitude: 101.12,
      casualtiesDead: 0,
      casualtiesInjured: 0,
      casualtiesMissing: 0,
      reporterName: "Pelapor Uji",
      reporterPhone: "081234567890",
      reporterDeviceId: deviceHash,
      additionalNotes: "Laporan awal uji coba",
      timestamp: now,
      updatedAt: now,
      status: "Diproses",
    })
  );

  // 2. Officer marks report as HOAX with NIP audit trail and structured note
  await assertSucceeds(
    alice.collection("citizen_disaster_reports").doc(reportId).update({
      status: "HOAX",
      additionalNotes: "[HOAX • 09/12/2026 20:05 WIB] Alasan: Foto tidak sesuai lokasi | Verifikator: YUDHA SOFRIANTO (Operator Pusdalops-PB, NIP 199001012020121001) | Tindak Lanjut: Perangkat/Pelapor DIBLOKIR",
      updatedAt: now + 5000,
      handledByOfficerName: "YUDHA SOFRIANTO",
      handledByOfficerNip: "199001012020121001",
      handledByOfficerRole: "Operator Pusdalops-PB",
    })
  );

  // 2b. Full report sync update with reporterDeviceId & photoUri succeeds cleanly within expression budget
  await assertSucceeds(
    alice.collection("citizen_disaster_reports").doc(reportId).set({
      id: reportId,
      authorUid: "citizen_public_device",
      disasterType: "Banjir",
      incidentTime: "09/12/2026 20:00 WIB",
      incidentLocation: "Desa Contoh Updated",
      district: "Kota Mukomuko",
      village: "Koto Jaya",
      latitude: -2.58,
      longitude: 101.12,
      casualtiesDead: 0,
      casualtiesInjured: 0,
      casualtiesMissing: 0,
      photoUri: "https://example.com/bukti.jpg",
      reporterName: "Pelapor Uji",
      reporterPhone: "081234567890",
      reporterDeviceId: deviceHash,
      additionalNotes: "[HOAX • 09/12/2026 20:05 WIB] Alasan: Foto tidak sesuai lokasi",
      timestamp: now,
      updatedAt: now + 5500,
      status: "HOAX",
      handledByOfficerName: "YUDHA SOFRIANTO",
      handledByOfficerNip: "199001012020121001",
      handledByOfficerRole: "Operator Pusdalops-PB",
    })
  );

  // 3. Invalid status MUST fail
  await assertFails(
    alice.collection("citizen_disaster_reports").doc(reportId).update({
      status: "INVALID_HOAX_STATE",
      updatedAt: now + 6000,
    })
  );

  // 4. Officer records hashed device block in blocked_citizen_reporters
  const validBlock = {
    blockId: blockDocId,
    targetHash: deviceHash,
    targetType: "DEVICE",
    reportId: reportId,
    reason: "Laporan fiktif / foto tidak sesuai lokasi kejadian",
    blockedByOfficerName: "YUDHA SOFRIANTO",
    blockedByOfficerNip: "199001012020121001",
    blockedByOfficerRole: "Operator Pusdalops-PB",
    isActive: true,
    blockedAt: now + 5000,
  };
  await assertSucceeds(
    alice.collection("blocked_citizen_reporters").doc(blockDocId).set(validBlock)
  );

  // 5. Exact hashed-ID lookup succeeds for citizen pre-submission check
  await assertSucceeds(
    unauth.collection("blocked_citizen_reporters").doc(blockDocId).get()
  );

  // 6. Collection list is blocked for unauthenticated callers (prevents enumeration)
  await assertFails(
    unauth.collection("blocked_citizen_reporters").get()
  );

  // 7. Authenticated officer can list blocked_citizen_reporters
  await assertSucceeds(
    alice.collection("blocked_citizen_reporters").get()
  );

  // 8. Invalid targetType or too-short reason MUST fail
  await assertFails(
    alice.collection("blocked_citizen_reporters").doc("invalid_target_001").set({
      ...validBlock,
      blockId: "invalid_target_001",
      targetType: "RAW_NIK",
    })
  );
  await assertFails(
    alice.collection("blocked_citizen_reporters").doc("device_shortreason01").set({
      ...validBlock,
      blockId: "device_shortreason01",
      reason: "ab",
    })
  );

  // 9. Deletion of block records is permanently disallowed (audit integrity)
  await assertFails(alice.collection("blocked_citizen_reporters").doc(blockDocId).delete());
  await assertFails(unauth.collection("blocked_citizen_reporters").doc(blockDocId).delete());
});

// 14. Preparedness Education Messages (preparedness_education_messages): Public citizen read, Pusdalops officer RBAC write/toggle/delete
test("Preparedness education messages allow public citizen reads and enforce Pusdalops officer RBAC & schema validation", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();
  const msgId = "edu_cloud_mukomuko_001";

  const validMessage = {
    id: msgId,
    title: "Early Warning harus menghasilkan Early Action",
    body: "Peringatan yang berhasil bukan sekadar peringatan yang dikirim, melainkan yang diterima, dipahami, dipercaya dan ditindaklanjuti. Tujuan akhirnya adalah menyelamatkan jiwa.",
    category: "EARLY_ACTION",
    actionTip: "Bagikan peringatan resmi BPBD kepada keluarga dan siapkan jalur evakuasi sekarang.",
    isActive: true,
    createdByName: "HITATUN ARAZAK",
    createdByNip: "197401282006041006",
    createdByRole: "Manajer Pusdalops-PB",
    createdAt: now,
    updatedAt: now,
  };

  // 1. Warga / Relawan roles MUST be rejected
  await assertFails(
    unauth.collection("preparedness_education_messages").doc(msgId).set({
      ...validMessage,
      createdByRole: "Warga",
    })
  );
  await assertFails(
    unauth.collection("preparedness_education_messages").doc(msgId).set({
      ...validMessage,
      createdByRole: "Relawan",
    })
  );

  // 2. Too-short title, too-short body, or invalid category MUST fail
  await assertFails(
    alice.collection("preparedness_education_messages").doc(msgId).set({
      ...validMessage,
      title: "Hai",
    })
  );
  await assertFails(
    alice.collection("preparedness_education_messages").doc(msgId).set({
      ...validMessage,
      body: "Terlalu pendek",
    })
  );
  await assertFails(
    alice.collection("preparedness_education_messages").doc(msgId).set({
      ...validMessage,
      category: "INVALID_TOPIC",
    })
  );

  // 3. Pusdalops / BPBD officer can publish valid preparedness message to Cloud
  await assertSucceeds(
    alice.collection("preparedness_education_messages").doc(msgId).set(validMessage)
  );

  // 4. Unauthenticated citizens can read the Cloud preparedness messages
  await assertSucceeds(
    unauth.collection("preparedness_education_messages").doc(msgId).get()
  );
  await assertSucceeds(
    unauth.collection("preparedness_education_messages").get()
  );

  // 5. Unauthenticated update MUST fail; authenticated officer can toggle isActive without modifying immutable author metadata
  await assertFails(
    unauth.collection("preparedness_education_messages").doc(msgId).set({
      ...validMessage,
      isActive: false,
      updatedAt: now + 5000,
    })
  );
  await assertSucceeds(
    alice.collection("preparedness_education_messages").doc(msgId).set({
      ...validMessage,
      isActive: false,
      updatedAt: now + 5000,
    })
  );

  // 6. Tampering with immutable creator metadata on update MUST fail
  await assertFails(
    alice.collection("preparedness_education_messages").doc(msgId).set({
      ...validMessage,
      createdByName: "Penyamaran",
      updatedAt: now + 6000,
    })
  );

  // 7. Unauthenticated delete MUST fail; authenticated officer delete succeeds
  await assertFails(
    unauth.collection("preparedness_education_messages").doc(msgId).delete()
  );
  await assertSucceeds(
    alice.collection("preparedness_education_messages").doc(msgId).delete()
  );
});

// 15. Scheduled Automatic Firestore Backup Schedule & Audit Logs
test("Scheduled backup config and audit logs enforce authentication, schema validation, and strict ownership", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = Date.now();

  const validSchedule = {
    weeklyEnabled: true,
    monthlyEnabled: true,
    clientAutoSyncEnabled: true,
    bucketName: "jazzakallah.firebasestorage.app",
    databaseId: "ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961",
    lastWeeklyBackupAt: now - 3600000,
    lastMonthlyBackupAt: 0,
    lastServerExportAt: 0,
    lastBackupStatus: "SUCCESS",
    lastBackupUri: "gs://jazzakallah.firebasestorage.app/scheduled_backups/weekly/2026-12/bk_1.json.gz",
    lastBackupDetail: "Ekspor berhasil",
    updatedByUid: ALICE_UID,
    updatedByName: "HITATUN ARAZAK",
    updatedAt: now,
  };

  // Unauthenticated cannot read or write backup_schedule
  await assertFails(unauth.collection("app_settings").doc("backup_schedule").get());
  await assertFails(unauth.collection("app_settings").doc("backup_schedule").set(validSchedule));

  // Spoofed updatedByUid or ghost field must fail
  await assertFails(
    bob.collection("app_settings").doc("backup_schedule").set(validSchedule)
  );
  await assertFails(
    alice.collection("app_settings").doc("backup_schedule").set({
      ...validSchedule,
      extraHackField: true,
    })
  );

  // Valid signed-in admin save & read succeeds
  await assertSucceeds(
    alice.collection("app_settings").doc("backup_schedule").set(validSchedule)
  );
  await assertSucceeds(alice.collection("app_settings").doc("backup_schedule").get());

  // Audit logs: scheduled_backup_logs/{logId}
  const logId = "bk_weekly_20261216_020000";
  const validLog = {
    backupId: logId,
    ownerUid: ALICE_UID,
    frequency: "WEEKLY",
    mode: "CLIENT_WORKMANAGER_STORAGE",
    status: "SUCCESS",
    databaseId: "ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961",
    bucketName: "jazzakallah.firebasestorage.app",
    storagePath: "scheduled_backups/weekly/2026-12/bk_weekly_20261216_020000.json.gz",
    officerName: "HITATUN ARAZAK",
    officerNip: "197401282006041006",
    documentCount: 42,
    sizeBytes: 12800,
    createdAt: now,
    detail: "Arsip 42 dokumen berhasil diunggah.",
  };

  // Unauthenticated and UID-spoofed creates fail
  await assertFails(unauth.collection("scheduled_backup_logs").doc(logId).set(validLog));
  await assertFails(bob.collection("scheduled_backup_logs").doc(logId).set(validLog));
  await assertFails(
    alice.collection("scheduled_backup_logs").doc(logId).set({
      ...validLog,
      frequency: "HOURLY", // Invalid enum
    })
  );

  // Owner create succeeds
  await assertSucceeds(alice.collection("scheduled_backup_logs").doc(logId).set(validLog));

  // Owner filtered query succeeds; unfiltered query and cross-user read fail
  await assertSucceeds(
    alice.collection("scheduled_backup_logs").where("ownerUid", "==", ALICE_UID).get()
  );
  await assertFails(alice.collection("scheduled_backup_logs").get());
  await assertFails(bob.collection("scheduled_backup_logs").doc(logId).get());

  // Append-only: update and delete must fail
  await assertFails(
    alice.collection("scheduled_backup_logs").doc(logId).update({ status: "FAILED" })
  );
  await assertFails(alice.collection("scheduled_backup_logs").doc(logId).delete());
});

// 16. Donations & CSR Ledger (donations): Strict auth, Officer RBAC, Schema Validation, & Immutable Receipts
test("Donations collection enforces authentication, officer RBAC, schema validation, and immutable receipts", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();
  const donationId = "don_1797000000_ab12cd34";

  const validDonation = {
    donationId: donationId,
    donorName: "PT Agro Mukomuko",
    donorOrg: "CSR Perkebunan Sawit",
    type: "UANG",
    amountOrQty: 25000000,
    unit: "IDR",
    receivedAt: now,
    receivedByNip: "197302182006041005",
    receivedByRole: "Petugas Lapangan TRC / Logistik",
    targetIncidentId: "ics_active_mukomuko",
    receiptNo: "BTT-MMK/202612/0001",
    notes: "Bantuan tanggap darurat banjir Kec. Air Dikit",
    syncStatus: "SENT_CLOUD",
  };

  // Unauthenticated reads and writes MUST fail
  await assertFails(unauth.collection("donations").doc(donationId).get());
  await assertFails(unauth.collection("donations").doc(donationId).set(validDonation));

  // Non-authorized roles (Warga / Relawan) MUST fail
  await assertFails(
    alice.collection("donations").doc(donationId).set({
      ...validDonation,
      receivedByRole: "Warga",
    })
  );
  await assertFails(
    alice.collection("donations").doc(donationId).set({
      ...validDonation,
      receivedByRole: "Relawan Kebencanaan",
    })
  );

  // Ghost fields and invalid donation type / negative amount MUST fail
  await assertFails(
    alice.collection("donations").doc(donationId).set({
      ...validDonation,
      ghostField: "hacked",
    })
  );
  await assertFails(
    alice.collection("donations").doc(donationId).set({
      ...validDonation,
      type: "CRYPTO",
    })
  );
  await assertFails(
    alice.collection("donations").doc(donationId).set({
      ...validDonation,
      amountOrQty: 0,
    })
  );

  // Valid authorized officer (Manajer/Operator/Logistik/TRC/Koord. Administrasi) create succeeds
  await assertSucceeds(
    alice.collection("donations").doc(donationId).set(validDonation, { merge: true })
  );
  await assertSucceeds(alice.collection("donations").doc(donationId).get());

  // Idempotent SetOptions.merge() update with same receiptNo succeeds (e.g., Koord. Administrasi updates notes)
  await assertSucceeds(
    alice.collection("donations").doc(donationId).set(
      {
        ...validDonation,
        receivedByRole: "Koord. Administrasi",
        notes: "Telah diterima dan diverifikasi gudang posko.",
      },
      { merge: true }
    )
  );

  // Tampering receiptNo on existing donation MUST fail
  await assertFails(
    alice.collection("donations").doc(donationId).set(
      {
        ...validDonation,
        receiptNo: "BTT-PALSU/9999",
      },
      { merge: true }
    )
  );

  // Delete is permanently forbidden to preserve CSR financial audit trail
  await assertFails(alice.collection("donations").doc(donationId).delete());
});

// 29. Destana (20 Indikator), KSB/SPAB & Gladi Evakuasi RBAC + Schema Tests
test("Destana, KSB/SPAB, and community drill rules enforce auth, role RBAC, and score bounds", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();

  const validDestana = {
    assessmentId: "DST-001",
    villageName: "Air Dikit",
    district: "Air Dikit",
    totalScore: 42,
    tierCode: "MADYA",
    volunteerCount: 20,
    femaleVolunteerCount: 8,
    recordedByRole: "Operator Pusdalops",
  };
  await assertFails(unauth.collection("destana_assessments").doc("DST-001").set(validDestana));
  await assertFails(alice.collection("destana_assessments").doc("DST-001").set({ ...validDestana, recordedByRole: "Warga" }));
  await assertFails(alice.collection("destana_assessments").doc("DST-001").set({ ...validDestana, totalScore: 19 }));
  await assertFails(alice.collection("destana_assessments").doc("DST-001").set({ ...validDestana, femaleVolunteerCount: 25 }));
  await assertSucceeds(alice.collection("destana_assessments").doc("DST-001").set(validDestana));
  await assertFails(alice.collection("destana_assessments").doc("DST-001").delete());

  const validUnit = {
    unitId: "SPB-001",
    programTypeCode: "SPAB",
    unitName: "SMAN 1 Mukomuko",
    activeMembersCount: 30,
    femaleMembersCount: 15,
    recordedByRole: "Fasilitator Destana",
  };
  await assertFails(alice.collection("ksb_spab_units").doc("SPB-001").set({ ...validUnit, programTypeCode: "INVALID" }));
  await assertSucceeds(alice.collection("ksb_spab_units").doc("SPB-001").set(validUnit));
  await assertFails(alice.collection("ksb_spab_units").doc("SPB-001").delete());

  const validDrill = {
    drillId: "GLD-001",
    programTypeCode: "DESTANA",
    locationName: "Air Dikit",
    statusCode: "SELESAI_TERVERIFIKASI",
    participantsCount: 120,
    evacuationMinutes: 11,
    recordedByRole: "Koord. Kesiapsiagaan",
  };
  await assertFails(alice.collection("community_drill_logs").doc("GLD-001").set({ ...validDrill, statusCode: "WRONG" }));
  await assertSucceeds(alice.collection("community_drill_logs").doc("GLD-001").set(validDrill));
  await assertFails(alice.collection("community_drill_logs").doc("GLD-001").delete());
});

// 30. Dapur Umum & WASH Posko (dapur_umum_logs, wash_posko_daily) Schema & Audit Trail Tests
test("Dapur Umum and WASH rules require authentication, validate non-negative fields and MCK enum, and block delete", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();

  const validDapur = {
    logId: "DPR-001",
    poskoId: "POSKO_01",
    tanggal: now,
    porsiPagi: 120,
    porsiSiang: 120,
    porsiMalam: 110,
    porsiBayiMpasi: 15,
    porsiIbuMenyusui: 8,
    porsiLansia: 12,
    bahanBakuHarian: "Beras 80 kg, Telur 10 papan",
    petugasNip: "197401282006041006",
    petugasName: "HITATUN ARAZAK",
    timestamp: now,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("dapur_umum_logs").doc("DPR-001").set(validDapur));
  await assertFails(alice.collection("dapur_umum_logs").doc("DPR-001").set({ ...validDapur, porsiPagi: -5 }));
  await assertFails(alice.collection("dapur_umum_logs").doc("DPR-001").set({ ...validDapur, ghostField: true }));
  await assertSucceeds(alice.collection("dapur_umum_logs").doc("DPR-001").set(validDapur, { merge: true }));
  await assertFails(alice.collection("dapur_umum_logs").doc("DPR-001").delete());

  const validWash = {
    washId: "WSH-001",
    poskoId: "POSKO_01",
    tanggal: now,
    totalPengungsi: 60,
    jumlahJamban: 4,
    jambanBerfungsi: 3,
    airBersihLiterPerHari: 1200.5,
    bilikAmanPerempuan: 2,
    bilikAmanAnak: 1,
    tempatSampahTerpisah: true,
    pengelolaanLimbahMedis: false,
    kondisiMck: "BAIK",
    petugasNip: "197401282006041006",
    petugasName: "HITATUN ARAZAK",
    timestamp: now,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("wash_posko_daily").doc("WSH-001").set(validWash));
  await assertFails(alice.collection("wash_posko_daily").doc("WSH-001").set({ ...validWash, jambanBerfungsi: 10 }));
  await assertFails(alice.collection("wash_posko_daily").doc("WSH-001").set({ ...validWash, kondisiMck: "INVALID" }));
  await assertSucceeds(alice.collection("wash_posko_daily").doc("WSH-001").set(validWash, { merge: true }));
  await assertFails(alice.collection("wash_posko_daily").doc("WSH-001").delete());
});

// 31. Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana (vulnerable_evac_priorities) UU PDP & RBAC Tests
test("Vulnerable evac priority rules enforce auth, RBAC, UU PDP consent, score/age/coord bounds, createdAt immutability, and block delete", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();

  const validRecord = {
    recordId: "VRN-001",
    fullName: "Budi Santoso",
    maskedName: "B*** S***",
    ageYears: 76,
    categoryCode: "ALAT_MEDIS_KRITIS",
    district: "Kota Mukomuko",
    villageName: "Bandar Ratu",
    addressDetail: "RT 03 RW 01 dekat Mushola Al-Ikhlas",
    latitude: -2.578,
    longitude: 101.124,
    hazardZoneCode: "ZONA_MERAH",
    roadAccessCode: "TERISOLASI_PERAHU",
    needsMedicalDevice: true,
    needsAmbulanceOrStretcher: true,
    needsWheelchair: false,
    needsSpecialEscort: true,
    needsRubberBoat: true,
    livesAloneNoCaregiver: true,
    medicalNotes: "Tabung oksigen portabel",
    caregiverName: "Siti Aminah",
    caregiverPhone: "081234567890",
    dataSourceCode: "PUSKESMAS",
    priorityScore: 95,
    priorityTierCode: "P1_MERAH",
    evacStatusCode: "SIAGA_PRA_BENCANA",
    pdpConsentConfirmed: true,
    lastVerifiedAt: now,
    recordedByName: "Petugas TRC",
    recordedByRole: "Koord. TRC",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("vulnerable_evac_priorities").doc("VRN-001").set(validRecord));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").set({ ...validRecord, recordedByRole: "Warga" }));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").set({ ...validRecord, recordedByRole: "Tamu" }));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").set({ ...validRecord, pdpConsentConfirmed: false }));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").set({ ...validRecord, ageYears: 150 }));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").set({ ...validRecord, priorityScore: 101 }));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").set({ ...validRecord, priorityTierCode: "P9_UNKNOWN" }));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").set({ ...validRecord, evacStatusCode: "INVALID_STATUS" }));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").set({ ...validRecord, latitude: 120 }));
  await assertSucceeds(alice.collection("vulnerable_evac_priorities").doc("VRN-001").set({ ...validRecord, recordedByNip: "197302182006041005" }));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").update({ createdAt: now + 1000, evacStatusCode: "TEREVAKUASI_AMAN" }));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").update({ recordedByNip: 12345, updatedAt: now + 1500 }));
  await assertSucceeds(alice.collection("vulnerable_evac_priorities").doc("VRN-001").update({ evacStatusCode: "TEREVAKUASI_AMAN", recordedByNip: "197302182006041005", updatedAt: now + 2000 }));
  await assertFails(alice.collection("vulnerable_evac_priorities").doc("VRN-001").delete());
});

// 32. RKB BTT/DSP State & TTE Approval Audit Metadata Tests
test("Emergency budget plans validate status enum including DITOLAK and optional TTE approval fields", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();

  const validPlan = {
    planId: "RKB-001",
    incidentId: "ics_active_mukomuko",
    fundingSource: "BTT_APBD",
    planTitle: "RKB Operasi Tanggap Darurat Air Dikit",
    skStatusRef: "SK-BUPATI-01/2026",
    disbursementChannel: "TU",
    totalPaguRupiah: 250000000,
    status: "DRAFT_RKB",
    createdByName: "HITATUN ARAZAK",
    createdByNip: "197401282006041006",
    createdByRole: "Manajer Pusdalops-PB",
    approvedByName: "",
    approvedByNip: "",
    approvedAt: 0,
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(unauth.collection("emergency_budget_plans").doc("RKB-001").set(validPlan));
  await assertSucceeds(alice.collection("emergency_budget_plans").doc("RKB-001").set(validPlan));
  await assertSucceeds(
    alice.collection("emergency_budget_plans").doc("RKB-001").update({
      status: "DIAJUKAN",
      updatedAt: now + 1000,
    })
  );
  await assertSucceeds(
    alice.collection("emergency_budget_plans").doc("RKB-001").update({
      status: "DITOLAK",
      approvedByName: "KALAK BPBD",
      approvedByNip: "197001011999031001",
      approvedAt: now + 2000,
      updatedAt: now + 2000,
    })
  );
  await assertFails(
    alice.collection("emergency_budget_plans").doc("RKB-001").update({
      status: "DISETUJUI",
      approvedAt: "invalid-timestamp",
      updatedAt: now + 3000,
    })
  );
  await assertFails(alice.collection("emergency_budget_plans").doc("RKB-001").delete());
});

// 33. JITUPASNA 5 Sektor Penuh (jitupasna_damage_records & jitupasna_loss_records) Rules Tests
test("JITUPASNA damage and loss rules enforce auth, RBAC, 5-sector enums, state machine, createdAt immutability, and block delete", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();

  const validDamage = {
    damageId: "JTP-DMG-001",
    incidentId: "INC-MM-ACTIVE",
    sectorCode: "INFRASTRUKTUR",
    subSector: "Jembatan Air Dikit",
    damageLevelCode: "RUSAK_BERAT",
    district: "Air Dikit",
    locationDetail: "Desa Air Dikit Jembatan Lintas",
    volume: 1.0,
    unitLabel: "Unit",
    unitCostRupiah: 450000000,
    damageValueRupiah: 450000000,
    recoveryNeedRupiah: 500000000,
    photoUri: "",
    statusCode: "TERDATA",
    notes: "Oprit jembatan tergerus banjir",
    recordedByName: "Petugas TRC",
    recordedByNip: "197302182006041005",
    recordedByRole: "Koord. TRC",
    verifiedByName: "",
    verifiedByNip: "",
    assessmentDateIso: "2026-12-19",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("jitupasna_damage_records").doc("JTP-DMG-001").set(validDamage));
  await assertFails(alice.collection("jitupasna_damage_records").doc("JTP-DMG-001").set({ ...validDamage, recordedByRole: "Warga" }));
  await assertFails(alice.collection("jitupasna_damage_records").doc("JTP-DMG-001").set({ ...validDamage, sectorCode: "UNKNOWN_SECTOR" }));
  await assertFails(alice.collection("jitupasna_damage_records").doc("JTP-DMG-001").set({ ...validDamage, statusCode: "TERVERIFIKASI_DALA", verifiedByName: "" }));
  await assertSucceeds(alice.collection("jitupasna_damage_records").doc("JTP-DMG-001").set(validDamage));
  await assertFails(alice.collection("jitupasna_damage_records").doc("JTP-DMG-001").update({ createdAt: now + 1000, statusCode: "TERVERIFIKASI_DALA", verifiedByName: "KALAK BPBD" }));
  // Tidak boleh melompat langsung dari TERDATA ke MASUK_R3P tanpa TERVERIFIKASI_DALA
  await assertFails(alice.collection("jitupasna_damage_records").doc("JTP-DMG-001").update({ statusCode: "MASUK_R3P", verifiedByName: "KALAK BPBD", updatedAt: now + 1500 }));
  await assertSucceeds(alice.collection("jitupasna_damage_records").doc("JTP-DMG-001").update({ statusCode: "TERVERIFIKASI_DALA", verifiedByName: "HITATUN ARAZAK", verifiedByNip: "197401282006041006", updatedAt: now + 2000 }));
  await assertSucceeds(alice.collection("jitupasna_damage_records").doc("JTP-DMG-001").update({ statusCode: "MASUK_R3P", verifiedByName: "KALAK BPBD", verifiedByNip: "197001011999031001", updatedAt: now + 3000 }));
  await assertFails(alice.collection("jitupasna_damage_records").doc("JTP-DMG-001").delete());

  const validLoss = {
    lossId: "JTP-LSS-001",
    incidentId: "INC-MM-ACTIVE",
    sectorCode: "EKONOMI_PRODUKTIF",
    lossType: "Nelayan gagal melaut akibat gelombang ekstrem",
    district: "Teramang Jaya",
    affectedUnitsOrHouseholds: 45,
    durationDays: 10,
    dailyLossRupiah: 200000,
    lossValueRupiah: 90000000,
    statusCode: "TERDATA",
    notes: "Pendataan TPI Pasar Bantal",
    recordedByName: "Petugas DALA",
    recordedByNip: "197401282006041006",
    recordedByRole: "Manajer Pusdalops-PB",
    verifiedByName: "",
    verifiedByNip: "",
    assessmentDateIso: "2026-12-19",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("jitupasna_loss_records").doc("JTP-LSS-001").set(validLoss));
  await assertFails(alice.collection("jitupasna_loss_records").doc("JTP-LSS-001").set({ ...validLoss, durationDays: 0 }));
  await assertFails(alice.collection("jitupasna_loss_records").doc("JTP-LSS-001").set({ ...validLoss, recordedByRole: "Tamu" }));
  await assertSucceeds(alice.collection("jitupasna_loss_records").doc("JTP-LSS-001").set(validLoss));
  await assertSucceeds(alice.collection("jitupasna_loss_records").doc("JTP-LSS-001").update({ statusCode: "TERVERIFIKASI_DALA", verifiedByName: "HITATUN ARAZAK", verifiedByNip: "197401282006041006", updatedAt: now + 1000 }));
  await assertFails(alice.collection("jitupasna_loss_records").doc("JTP-LSS-001").delete());
});

// 34. Dokumen R3P Multi-Pendanaan (r3p_program_items) & Pemantauan Huntap (huntap_relocation_units) Rules Tests
test("R3P multi-funding and Huntap relocation rules enforce auth, RBAC, enums, bounds, state machine, createdAt immutability, and block delete", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();

  const validProgram = {
    programId: "R3P-PRG-001",
    incidentId: "INC-MM-ACTIVE",
    sourceJitupasnaId: "JTP-DMG-001",
    sectorCode: "INFRASTRUKTUR",
    activityTitle: "Rekonstruksi Jembatan Air Dikit Multi-Tahun",
    fundingSourceCode: "APBN_HIBAH_RR",
    fiscalYear: 2026,
    targetDistrict: "Air Dikit",
    budgetPaguRupiah: 500000000,
    realizationRupiah: 0,
    physicalProgressPercent: 0,
    statusCode: "USULAN_R3P",
    picAgency: "Dinas PUPR",
    notes: "Pengajuan Dana Hibah RR BNPB",
    recordedByName: "Petugas DALA",
    recordedByNip: "197401282006041006",
    recordedByRole: "Manajer Pusdalops-PB",
    approvedByName: "",
    approvedByNip: "",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("r3p_program_items").doc("R3P-PRG-001").set(validProgram));
  await assertFails(alice.collection("r3p_program_items").doc("R3P-PRG-001").set({ ...validProgram, recordedByRole: "Warga" }));
  await assertFails(alice.collection("r3p_program_items").doc("R3P-PRG-001").set({ ...validProgram, fundingSourceCode: "DANA_GAIB" }));
  await assertFails(alice.collection("r3p_program_items").doc("R3P-PRG-001").set({ ...validProgram, fiscalYear: 2019 }));
  await assertFails(alice.collection("r3p_program_items").doc("R3P-PRG-001").set({ ...validProgram, statusCode: "TERVALIDASI_BAPPEDA", approvedByName: "" }));
  await assertSucceeds(alice.collection("r3p_program_items").doc("R3P-PRG-001").set(validProgram));

  // createdAt immutable & tidak boleh lompat langsung ke SELESAI
  await assertFails(alice.collection("r3p_program_items").doc("R3P-PRG-001").update({ createdAt: now + 1000, statusCode: "TERVALIDASI_BAPPEDA", approvedByName: "KALAK BPBD" }));
  await assertFails(alice.collection("r3p_program_items").doc("R3P-PRG-001").update({ statusCode: "SELESAI", approvedByName: "KALAK BPBD", updatedAt: now + 1500 }));
  await assertSucceeds(alice.collection("r3p_program_items").doc("R3P-PRG-001").update({ statusCode: "TERVALIDASI_BAPPEDA", approvedByName: "KALAK BPBD", approvedByNip: "197001011999031001", updatedAt: now + 2000 }));
  await assertSucceeds(alice.collection("r3p_program_items").doc("R3P-PRG-001").update({ statusCode: "PELAKSANAAN", realizationRupiah: 250000000, physicalProgressPercent: 50, approvedByName: "KALAK BPBD", updatedAt: now + 3000 }));
  await assertSucceeds(alice.collection("r3p_program_items").doc("R3P-PRG-001").update({ statusCode: "SELESAI", realizationRupiah: 500000000, physicalProgressPercent: 100, approvedByName: "KALAK BPBD", updatedAt: now + 4000 }));
  await assertFails(alice.collection("r3p_program_items").doc("R3P-PRG-001").delete());

  const validHuntap = {
    huntapId: "HNT-001",
    incidentId: "INC-MM-ACTIVE",
    siteName: "Tapak Relokasi Huntap Bukit Makmur",
    district: "Kota Mukomuko",
    originHazardZone: "KRB Zona Merah Tsunami",
    isRelocationSafeKrb: true,
    targetUnits: 40,
    completedUnits: 12,
    stageCode: "BANGUNAN_STRUKTUR",
    progressPercent: 65,
    hasCleanWaterPsu: true,
    hasElectricityAccess: true,
    hasDisabilityRamp: true,
    photoUri: "",
    notes: "Sesuai Perda RTRW 12/2025",
    recordedByName: "Petugas Perkim",
    recordedByNip: "197302182006041005",
    recordedByRole: "Koord. TRC",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("huntap_relocation_units").doc("HNT-001").set(validHuntap));
  await assertFails(alice.collection("huntap_relocation_units").doc("HNT-001").set({ ...validHuntap, recordedByRole: "Masyarakat" }));
  await assertFails(alice.collection("huntap_relocation_units").doc("HNT-001").set({ ...validHuntap, completedUnits: 50 }));
  await assertFails(alice.collection("huntap_relocation_units").doc("HNT-001").set({ ...validHuntap, stageCode: "TAHAP_ILEGAL" }));
  await assertSucceeds(alice.collection("huntap_relocation_units").doc("HNT-001").set(validHuntap));
  await assertFails(alice.collection("huntap_relocation_units").doc("HNT-001").update({ createdAt: now + 1000, stageCode: "SERAH_TERIMA" }));
  await assertSucceeds(alice.collection("huntap_relocation_units").doc("HNT-001").update({ stageCode: "SERAH_TERIMA", completedUnits: 40, progressPercent: 100, updatedAt: now + 2000 }));
  await assertFails(alice.collection("huntap_relocation_units").doc("HNT-001").delete());
});

// 35. Telemetri Sensor EWS (ews_sensors & ews_reading_history) Rules Tests
test("EWS telemetry sensors and append-only reading history enforce auth, RBAC, threshold order, bounds, and immutability", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();

  const validSensor = {
    sensorId: "EWS-MANJUNTO-01",
    sensorName: "AWLR Bendung Air Manjunto (BWS)",
    district: "Lubuk Pinang",
    riverOrStation: "DAS Air Manjunto",
    sensorTypeCode: "WATER_LEVEL_AWLR",
    currentValue: 175.5,
    unitLabel: "cm",
    waspadaThreshold: 150.0,
    siagaThreshold: 200.0,
    awasThreshold: 250.0,
    statusCode: "WASPADA",
    batteryPct: 92,
    latitude: -2.4510,
    longitude: 101.1520,
    isSimulation: false,
    dataSource: "TMA_BWS_AWLR",
    linkedTmaStationId: "manjunto_weir",
    recordedByName: "Ahmad Hidayat Syah",
    recordedByNip: "197302182006041005",
    recordedByRole: "Koord. TRC",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("ews_sensors").doc("EWS-MANJUNTO-01").set(validSensor));
  await assertFails(alice.collection("ews_sensors").doc("EWS-MANJUNTO-01").set({ ...validSensor, recordedByRole: "Warga" }));
  await assertFails(alice.collection("ews_sensors").doc("EWS-MANJUNTO-01").set({ ...validSensor, siagaThreshold: 140.0 }));
  await assertFails(alice.collection("ews_sensors").doc("EWS-MANJUNTO-01").set({ ...validSensor, batteryPct: 120 }));
  await assertFails(alice.collection("ews_sensors").doc("EWS-MANJUNTO-01").set({ ...validSensor, statusCode: "DARURAT_PALSU" }));
  await assertSucceeds(alice.collection("ews_sensors").doc("EWS-MANJUNTO-01").set(validSensor));
  await assertFails(alice.collection("ews_sensors").doc("EWS-MANJUNTO-01").update({ createdAt: now + 1000, currentValue: 210.0, statusCode: "SIAGA" }));
  await assertSucceeds(alice.collection("ews_sensors").doc("EWS-MANJUNTO-01").update({ currentValue: 215.0, statusCode: "SIAGA", updatedAt: now + 2000 }));
  await assertFails(alice.collection("ews_sensors").doc("EWS-MANJUNTO-01").delete());

  const validReading = {
    readingId: "EWS-RD-001",
    sensorId: "EWS-MANJUNTO-01",
    sensorName: "AWLR Bendung Air Manjunto (BWS)",
    district: "Lubuk Pinang",
    sensorTypeCode: "WATER_LEVEL_AWLR",
    readingValue: 215.0,
    unitLabel: "cm",
    statusCode: "SIAGA",
    isSimulation: false,
    dataSource: "TMA_BWS_AWLR",
    notes: "Elevasi sungai naik akibat hujan hulu",
    recordedByName: "Ahmad Hidayat Syah",
    recordedByNip: "197302182006041005",
    recordedByRole: "Koord. TRC",
    recordedAt: now + 2000,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("ews_reading_history").doc("EWS-RD-001").set(validReading));
  await assertFails(alice.collection("ews_reading_history").doc("EWS-RD-001").set({ ...validReading, recordedByRole: "Tamu" }));
  await assertFails(alice.collection("ews_reading_history").doc("EWS-RD-001").set({ ...validReading, readingValue: -5.0 }));
  await assertSucceeds(alice.collection("ews_reading_history").doc("EWS-RD-001").set(validReading));
  await assertFails(alice.collection("ews_reading_history").doc("EWS-RD-001").update({ readingValue: 100.0 }));
  await assertFails(alice.collection("ews_reading_history").doc("EWS-RD-001").delete());
});

// 36. Routing Evakuasi Dinamis (road_block_reports) & Peta Sektor/Grid SAR (sar_search_grids) Rules Tests
test("Road block reports and SAR search grids enforce auth, RBAC, enum/bounds validation, createdAt immutability, and no deletion", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();

  const validBlock = {
    blockId: "BLK-SELAGAN-01",
    routeRefId: "RT-01",
    title: "Genangan Jembatan Selagan Kota Mukomuko",
    district: "Kota Mukomuko",
    obstacleTypeCode: "FLOOD",
    statusCode: "ACTIVE_BLOCKED",
    latitude: -2.5765,
    longitude: 101.1190,
    severityNote: "Luapan sungai 60 cm menutup oprit jembatan",
    bypassRecommendation: "Alihkan via Jalan Poros Air Manjunto",
    isSimulation: false,
    reportedByName: "Ahmad Hidayat Syah",
    reportedByNip: "197302182006041005",
    reportedByRole: "Koord. TRC",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("road_block_reports").doc("BLK-SELAGAN-01").set(validBlock));
  await assertFails(alice.collection("road_block_reports").doc("BLK-SELAGAN-01").set({ ...validBlock, reportedByRole: "Warga" }));
  await assertFails(alice.collection("road_block_reports").doc("BLK-SELAGAN-01").set({ ...validBlock, obstacleTypeCode: "TIDAK_VALID" }));
  await assertFails(alice.collection("road_block_reports").doc("BLK-SELAGAN-01").set({ ...validBlock, latitude: 120.0 }));
  await assertSucceeds(alice.collection("road_block_reports").doc("BLK-SELAGAN-01").set(validBlock));
  await assertFails(alice.collection("road_block_reports").doc("BLK-SELAGAN-01").update({ createdAt: now + 1000, statusCode: "CLEARED" }));
  await assertSucceeds(alice.collection("road_block_reports").doc("BLK-SELAGAN-01").update({ statusCode: "CLEARED", updatedAt: now + 2000 }));
  await assertFails(alice.collection("road_block_reports").doc("BLK-SELAGAN-01").delete());

  const validGrid = {
    gridId: "SAR-A1-MMK",
    gridCode: "A-1",
    incidentId: "OPS-AKTIF",
    sectorName: "Sektor Pesisir Pantai Indah",
    district: "Kota Mukomuko",
    priorityCode: "P1_KRITIS",
    statusCode: "SEARCHING",
    assignedUnit: "Basarnas + TRC BPBD",
    centerLat: -2.5750,
    centerLon: 101.1140,
    halfSpanLatDeg: 0.015,
    halfSpanLonDeg: 0.017,
    victimFoundCount: 0,
    notes: "Penyisiran perahu karet",
    isSimulation: false,
    recordedByName: "Ahmad Hidayat Syah",
    recordedByNip: "197302182006041005",
    recordedByRole: "Basarnas Mukomuko",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };

  await assertFails(unauth.collection("sar_search_grids").doc("SAR-A1-MMK").set(validGrid));
  await assertFails(alice.collection("sar_search_grids").doc("SAR-A1-MMK").set({ ...validGrid, recordedByRole: "Masyarakat" }));
  await assertFails(alice.collection("sar_search_grids").doc("SAR-A1-MMK").set({ ...validGrid, victimFoundCount: -1 }));
  await assertFails(alice.collection("sar_search_grids").doc("SAR-A1-MMK").set({ ...validGrid, statusCode: "STATUS_ILEGAL" }));
  await assertSucceeds(alice.collection("sar_search_grids").doc("SAR-A1-MMK").set(validGrid));
  await assertFails(alice.collection("sar_search_grids").doc("SAR-A1-MMK").update({ createdAt: now + 1000, statusCode: "CLEARED_NEGATIVE" }));
  await assertSucceeds(alice.collection("sar_search_grids").doc("SAR-A1-MMK").update({ statusCode: "VICTIM_FOUND", victimFoundCount: 2, updatedAt: now + 2000 }));
  await assertFails(alice.collection("sar_search_grids").doc("SAR-A1-MMK").delete());
});

// 37. Modul #14 (Akun Eksternal/Disposisi/BKO), Modul #15 (Multi-Hop Mesh & Drone Relay), Modul #16 (Audit Ekspor DIBI)
test("External cluster portal, multi-hop mesh relay, and DIBI export audit logs enforce auth, RBAC, enum/bounds validation, append-only archives, and no deletion", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();

  // Section 35a: external_cluster_accounts
  const validExtAcc = {
    accountId: "EXT-ACC-TEST-01",
    agencyName: "Basarnas Pos SAR Mukomuko",
    externalRoleCode: "EKSTERNAL_BASARNAS",
    clusterScope: "SAR_BASARNAS",
    liaisonName: "Petugas Penghubung SAR",
    liaisonBadgeMasked: "****1024",
    phoneMasked: "****8821",
    skApprovalRef: "",
    approvalStatus: "PENDING",
    approvedByNip: "",
    approvedByName: "",
    isSimulation: false,
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };
  await assertFails(unauth.collection("external_cluster_accounts").doc("EXT-ACC-TEST-01").set(validExtAcc));
  await assertFails(alice.collection("external_cluster_accounts").doc("EXT-ACC-TEST-01").set({ ...validExtAcc, approvalStatus: "APPROVED" }));
  await assertFails(alice.collection("external_cluster_accounts").doc("EXT-ACC-TEST-01").set({ ...validExtAcc, externalRoleCode: "ROLE_ILEGAL" }));
  await assertSucceeds(alice.collection("external_cluster_accounts").doc("EXT-ACC-TEST-01").set(validExtAcc));
  await assertFails(alice.collection("external_cluster_accounts").doc("EXT-ACC-TEST-01").update({ approvalStatus: "APPROVED", approvedByName: "", updatedAt: now + 1000 }));
  await assertFails(alice.collection("external_cluster_accounts").doc("EXT-ACC-TEST-01").update({ createdAt: now + 1000, approvalStatus: "APPROVED", approvedByName: "Kalaksa BPBD" }));
  await assertSucceeds(alice.collection("external_cluster_accounts").doc("EXT-ACC-TEST-01").update({ approvalStatus: "APPROVED", approvedByName: "Kalaksa BPBD", skApprovalRef: "SK/001/2026", updatedAt: now + 1000 }));
  await assertFails(alice.collection("external_cluster_accounts").doc("EXT-ACC-TEST-01").delete());

  // Section 35b: external_cluster_tasks
  const validExtTask = {
    taskId: "EXT-TSK-TEST-01",
    incidentId: "OPS-AKTIF",
    sourceCoordinationId: "",
    title: "Penyisiran Grid SAR A-1",
    description: "Konfirmasi tim perahu karet di titik kumpul",
    clusterScope: "SAR_BASARNAS",
    assignedAgency: "Basarnas",
    priority: "DARURAT",
    statusCode: "ASSIGNED",
    progressNote: "",
    bkoPersonnelCount: 6,
    spmtNumber: "SPMT/SAR/01",
    isSimulation: false,
    updatedByName: "Ahmad Hidayat Syah",
    updatedByNip: "197302182006041005",
    updatedByRole: "Operator Pusdalops",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };
  await assertFails(unauth.collection("external_cluster_tasks").doc("EXT-TSK-TEST-01").set(validExtTask));
  await assertFails(alice.collection("external_cluster_tasks").doc("EXT-TSK-TEST-01").set({ ...validExtTask, updatedByRole: "Warga" }));
  await assertFails(alice.collection("external_cluster_tasks").doc("EXT-TSK-TEST-01").set({ ...validExtTask, bkoPersonnelCount: 9999 }));
  await assertSucceeds(alice.collection("external_cluster_tasks").doc("EXT-TSK-TEST-01").set(validExtTask));
  await assertSucceeds(alice.collection("external_cluster_tasks").doc("EXT-TSK-TEST-01").update({ statusCode: "IN_PROGRESS", updatedByRole: "EKSTERNAL_BASARNAS", updatedAt: now + 1000 }));
  await assertFails(alice.collection("external_cluster_tasks").doc("EXT-TSK-TEST-01").delete());

  // Section 35c: external_bko_logs (append-only)
  const validBko = {
    bkoId: "EXT-BKO-TEST-01",
    incidentId: "OPS-AKTIF",
    agencyName: "Kodim 0428/Mukomuko",
    externalRoleCode: "EKSTERNAL_TNI_POLRI",
    spmtNumber: "BKO/0428/2026",
    personnelCount: 12,
    commanderNameMasked: "D*** P***",
    deploymentSector: "Posko Utama",
    statusCode: "ACTIVE_BKO",
    startDateIso: "2026-12-19",
    endDateIso: "",
    isSimulation: false,
    recordedByName: "Ahmad Hidayat Syah",
    recordedByNip: "197302182006041005",
    recordedByRole: "Operator Pusdalops",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };
  await assertFails(unauth.collection("external_bko_logs").doc("EXT-BKO-TEST-01").set(validBko));
  await assertFails(alice.collection("external_bko_logs").doc("EXT-BKO-TEST-01").set({ ...validBko, personnelCount: 0 }));
  await assertFails(alice.collection("external_bko_logs").doc("EXT-BKO-TEST-01").set({ ...validBko, recordedByRole: "Tamu" }));
  await assertSucceeds(alice.collection("external_bko_logs").doc("EXT-BKO-TEST-01").set(validBko));
  await assertFails(alice.collection("external_bko_logs").doc("EXT-BKO-TEST-01").update({ personnelCount: 20 }));
  await assertFails(alice.collection("external_bko_logs").doc("EXT-BKO-TEST-01").delete());

  // Section 36: tactical_mesh_relay_packets
  const validRelayPkt = {
    packetId: "MESH-TEST-01",
    originNodeId: "TRC-01",
    originNodeType: "TRC_HP",
    viaNodeId: "TRC-01",
    hopCount: 0,
    ttl: 5,
    seenByCsv: "TRC-01",
    priorityCode: "SOS_CRITICAL",
    payloadType: "SOS_BEACON",
    summaryText: "SOS tim TRC butuh evakuasi perahu karet.",
    lat: -2.5833,
    lon: 101.1167,
    batteryPct: 80,
    rssiDbm: -68,
    isDroneBridgeReady: false,
    isSimulation: false,
    recordedByName: "Ahmad Hidayat Syah",
    recordedByNip: "197302182006041005",
    recordedByRole: "TRC",
    createdAt: now,
    updatedAt: now,
    syncStatus: "SENT_CLOUD",
  };
  await assertFails(unauth.collection("tactical_mesh_relay_packets").doc("MESH-TEST-01").set(validRelayPkt));
  await assertFails(alice.collection("tactical_mesh_relay_packets").doc("MESH-TEST-01").set({ ...validRelayPkt, recordedByRole: "Warga" }));
  await assertFails(alice.collection("tactical_mesh_relay_packets").doc("MESH-TEST-01").set({ ...validRelayPkt, ttl: 12 }));
  await assertFails(alice.collection("tactical_mesh_relay_packets").doc("MESH-TEST-01").set({ ...validRelayPkt, hopCount: 6 }));
  await assertSucceeds(alice.collection("tactical_mesh_relay_packets").doc("MESH-TEST-01").set(validRelayPkt));
  await assertFails(alice.collection("tactical_mesh_relay_packets").doc("MESH-TEST-01").update({ hopCount: 6, updatedAt: now + 1000 }));
  await assertSucceeds(alice.collection("tactical_mesh_relay_packets").doc("MESH-TEST-01").update({ hopCount: 1, viaNodeId: "DRONE-01", seenByCsv: "TRC-01,DRONE-01", updatedAt: now + 1000 }));
  await assertFails(alice.collection("tactical_mesh_relay_packets").doc("MESH-TEST-01").update({ hopCount: 0, updatedAt: now + 2000 }));
  await assertFails(alice.collection("tactical_mesh_relay_packets").doc("MESH-TEST-01").delete());

  // Section 37: dibi_export_audit_logs (append-only)
  const validDibiAudit = {
    exportId: "DIBI-TEST-01",
    incidentId: "OPS-AKTIF",
    mapperVersion: "DIBI-1.0",
    formatCode: "JSON_SATUDATA",
    kemendagriCode: "17.06.01",
    districtName: "Kota Mukomuko",
    hazardCode: "101",
    recordSummaryNonPii: "Shelter:1 • RFL:0/0 • Dmg:2 • Loss:1 • R3P:1",
    sha256Checksum: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
    fileSizeBytes: 1024,
    exportedByName: "Ahmad Hidayat Syah",
    exportedByNip: "197302182006041005",
    exportedByRole: "Operator Pusdalops",
    exportedAt: now,
    syncStatus: "SENT_CLOUD",
  };
  await assertFails(unauth.collection("dibi_export_audit_logs").doc("DIBI-TEST-01").set(validDibiAudit));
  await assertFails(alice.collection("dibi_export_audit_logs").doc("DIBI-TEST-01").set({ ...validDibiAudit, exportedByRole: "Warga" }));
  await assertFails(alice.collection("dibi_export_audit_logs").doc("DIBI-TEST-01").set({ ...validDibiAudit, formatCode: "PDF_INVALID" }));
  await assertSucceeds(alice.collection("dibi_export_audit_logs").doc("DIBI-TEST-01").set(validDibiAudit));
  await assertFails(alice.collection("dibi_export_audit_logs").doc("DIBI-TEST-01").update({ fileSizeBytes: 2048 }));
  await assertFails(alice.collection("dibi_export_audit_logs").doc("DIBI-TEST-01").delete());
});

// 18. Laporan Harian Pusdalops v2.3.0 Multi-Signatory QR TTE (Operator & Admin Audit + Digital Signatures with CleanSlateVersionStamp)
test("Laporan Harian multi-signatory QR TTE submission (Officer & Admin Audit) and approval succeed with appVersionCode 37", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = Date.now();
  const createdTs = new Date(now - 5000);
  const slot1DocId = "880e8400-e29b-41d4-a716-446655440101";
  const slot2DocId = "880e8400-e29b-41d4-a716-446655440102";
  const adminSlotDocId = "880e8400-e29b-41d4-a716-446655440103";

  const baseLaporanSlot1 = {
    id: "TTE_REQ_LAP_SLOT1",
    doc_id: slot1DocId,
    doc_title: "Laporan Harian • Banjir (Kec. Kota Mukomuko) • TTD #1/2 (Operator Pusdalops-PB)",
    pdf_url: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/draft_lap.pdf?alt=media",
    requested_by: "200201252025211014",
    target_signatory: "200201252025211014",
    status: "PENDING",
    timestamp: now,
    mail_id: "LAPORAN_HARIAN_2026_12_29_KOTA_MUKOMUKO",
    mail_type: "LAPORAN_HARIAN",
    nomor_surat: "300.2.3/099/PUSDALOPS-MMK/XII/2026",
    perihal: "Laporan Harian Pusdalops-PB Kejadian Banjir di Kec. Kota Mukomuko",
    pengirim_tujuan: "Kepala Pelaksana BPBD & Pimpinan Daerah Kab. Mukomuko",
    tanggal: "29 Desember 2026",
    requested_by_name: "MUHAMMAD RIGAN JASWARI",
    requested_by_role: "Operator Pusdalops-PB",
    target_signatory_name: "MUHAMMAD RIGAN JASWARI",
    target_signatory_jabatan: "Operator Pusdalops-PB [SLOT:OPERATOR]",
    target_signatory_role: "Operator Pusdalops-PB",
    signed_pdf_url: "",
    verify_url: `https://sipagar-kita.web.app/verify/${slot1DocId}`,
    rejection_reason: "",
    auth_factor: "",
    approved_at: 0,
    rejected_at: 0,
    created_at: createdTs,
    appVersionCode: 37,
    appVersionName: "2.3.0",
  };

  const baseLaporanSlot2 = {
    ...baseLaporanSlot1,
    id: "TTE_REQ_LAP_SLOT2",
    doc_id: slot2DocId,
    doc_title: "Laporan Harian • Banjir (Kec. Kota Mukomuko) • TTD #2/2 (Supervisor Pusdalops-PB BPBD Mukomuko)",
    target_signatory: "198812242010102001",
    timestamp: now + 1,
    target_signatory_name: "DESTRI GANDALIA, S.STP, M.A.P",
    target_signatory_jabatan: "Supervisor Pusdalops-PB BPBD Mukomuko [SLOT:SUPERVISOR]",
    target_signatory_role: "Supervisor BPBD",
    verify_url: `https://sipagar-kita.web.app/verify/${slot2DocId}`,
  };

  // Unauthenticated submission must fail
  await assertFails(unauth.collection("signature_requests").doc("TTE_REQ_LAP_SLOT1").set(baseLaporanSlot1));

  // Authenticated Operator submits 2-signatory Laporan Harian requests with v2.3.0 version stamp
  await assertSucceeds(alice.collection("signature_requests").doc("TTE_REQ_LAP_SLOT1").set(baseLaporanSlot1));
  await assertSucceeds(alice.collection("signature_requests").doc("TTE_REQ_LAP_SLOT2").set(baseLaporanSlot2));

  // Authenticated Admin Audit submits Laporan Harian request with ADMIN_AUDIT & Administrator (Audit)
  await assertSucceeds(
    bob.collection("signature_requests").doc("TTE_REQ_LAP_ADMIN").set({
      ...baseLaporanSlot2,
      id: "TTE_REQ_LAP_ADMIN",
      doc_id: adminSlotDocId,
      requested_by: "ADMIN_AUDIT",
      requested_by_name: "Administrator Pusdalops-PB",
      requested_by_role: "Administrator (Audit)",
      verify_url: `https://sipagar-kita.web.app/verify/${adminSlotDocId}`,
      timestamp: now + 2,
    })
  );

  // Operator registers digital_signatures with v2.3.0 version stamp & approves Slot 1 request
  await assertSucceeds(
    alice.collection("digital_signatures").doc(slot1DocId).set({
      doc_id: slot1DocId,
      nama_pejabat: "MUHAMMAD RIGAN JASWARI",
      jabatan: "Operator Pusdalops-PB [SLOT:OPERATOR]",
      tanggal_ttd: "01 Jan 2027, 21:56 WIB",
      status: "VALID",
      nip_pejabat: "200201252025211014",
      nomor_surat: "300.2.3/099/PUSDALOPS-MMK/XII/2026",
      jenis_dokumen: "Laporan Harian Pusdalops-PB",
      perihal: "Laporan Harian Pusdalops-PB Kejadian Banjir di Kec. Kota Mukomuko",
      mail_id: "LAPORAN_HARIAN_2026_12_29_KOTA_MUKOMUKO",
      verify_url: `https://sipagar-kita.web.app/verify/${slot1DocId}`,
      tte_level: "TTE Internal BPBD Kabupaten Mukomuko",
      created_by: "MUHAMMAD RIGAN JASWARI (NIP. 200201252025211014)",
      created_by_role: "Operator Pusdalops-PB",
      created_at: createdTs,
      appVersionCode: 37,
      appVersionName: "2.3.0",
    })
  );

  await assertSucceeds(
    alice.collection("signature_requests").doc("TTE_REQ_LAP_SLOT1").set(
      {
        status: "APPROVED",
        signed_pdf_url: "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/signed_slot1.pdf?alt=media",
        verify_url: `https://sipagar-kita.web.app/verify/${slot1DocId}`,
        auth_factor: "BIOMETRIC",
        approved_at: now + 5000,
        timestamp: now + 5000,
        appVersionCode: 37,
        appVersionName: "2.3.0",
      },
      { merge: true }
    )
  );
});

// 25. Post-rollback audit: laporan_harian, audit_logs, wa_capture_policy, disabled clean_slate_epoch, write-once citizen surat relay
test("Post-rollback audit rules: laporan_harian, audit_logs, wa_capture_policy, clean_slate_epoch, citizen surat relay", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = Date.now();

  // Seed an admin officer doc for wa_capture_policy write verification
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("officers").doc(ALICE_UID).set({
      ownerUid: ALICE_UID,
      fullName: "Admin BPBD",
      nip: "197401282006041006",
      role: "Manajer Pusdalops-PB",
    });
  });

  // A. laporan_harian: unauth denied, invalid schema denied, officer create/update ok, delete denied
  const validLaporan = {
    laporanId: 101,
    aiDraftId: 7,
    tanggalLaporan: "01 Januari 2027",
    jenisBencana: "Banjir",
    tanggalKejadian: "01 Januari 2027",
    waktuKejadian: "08:00 WIB",
    lokasi: "Koto Jaya",
    kecamatan: "Kota Mukomuko",
    koordinat: "-2.58, 101.12",
    cakupanDampak: "10 KK terdampak",
    korbanLuka: 0,
    korbanMeninggal: 0,
    kerusakan: "10 rumah terendam",
    upayaDilakukan: "Asesmen cepat TRC",
    kondisiMutakhir: "Air mulai surut",
    sumberInformasi: "Laporan WA Grup Resmi",
    operatorName: "Operator Pusdalops",
    stationId: "POSKO_1",
    updatedAt: now,
    appVersionCode: 37,
    appVersionName: "2.3.0",
  };
  await assertFails(unauth.collection("laporan_harian").doc("LAP_HARIAN_101_POSKO_1").set(validLaporan));
  await assertFails(alice.collection("laporan_harian").doc("LAP_HARIAN_101_POSKO_1").set({ ...validLaporan, extraField: true }));
  await assertSucceeds(alice.collection("laporan_harian").doc("LAP_HARIAN_101_POSKO_1").set(validLaporan, { merge: true }));
  await assertSucceeds(alice.collection("laporan_harian").doc("LAP_HARIAN_101_POSKO_1").get());
  await assertFails(alice.collection("laporan_harian").doc("LAP_HARIAN_101_POSKO_1").delete());

  // B. audit_logs (SOP In-App): unauth denied, invalid action/source denied, append-only create ok, update/delete denied
  const logId = "SOP_ACK_SOP_BANJIR_1700000000000_123";
  const validSopLog = {
    id: logId,
    nip: "197401282006041006",
    action: "SOP_ACK",
    sopId: "SOP_BANJIR",
    versi: "v2",
    konteks: "ACK",
    timestamp: now,
    source: "SOP_IN_APP",
    deviceModel: "Pixel 7",
    appVersionCode: 37,
    appVersionName: "2.3.0",
  };
  await assertFails(unauth.collection("audit_logs").doc(logId).set(validSopLog));
  await assertFails(alice.collection("audit_logs").doc(logId).set({ ...validSopLog, action: "DELETE_ALL" }));
  await assertFails(alice.collection("audit_logs").doc(logId).set({ ...validSopLog, source: "OTHER" }));
  await assertSucceeds(alice.collection("audit_logs").doc(logId).set(validSopLog, { merge: true }));
  await assertFails(alice.collection("audit_logs").doc(logId).update({ konteks: "TAMPER" }));
  await assertFails(alice.collection("audit_logs").doc(logId).delete());

  // C. app_settings/wa_capture_policy: unauth read denied, admin write ok, signed-in read ok
  await assertFails(unauth.collection("app_settings").doc("wa_capture_policy").get());
  await assertSucceeds(
    alice.collection("app_settings").doc("wa_capture_policy").set({
      enabled: false,
      allowedPackages: ["com.whatsapp", "com.whatsapp.w4b"],
      allowedGroups: ["SIPAGAR-LAPORAN-BENCANA"],
    })
  );
  await assertSucceeds(alice.collection("app_settings").doc("wa_capture_policy").get());

  // C2. app_settings/admin_config: unauth & non-admin denied, verified admin read/write ok;
  // admin_pin_rate_limits & admin_access_tokens denied to all clients
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("officers").doc(BOB_UID).set({
      ownerUid: BOB_UID,
      fullName: "Operator Biasa",
      nip: "199001012020011005",
      role: "Operator Pusdalops",
    });
    await ctx.firestore().collection("app_settings").doc("admin_config").set({
      pinHash: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
      salt: "sipagar_salt_2027",
      algorithm: "SHA-256",
      updatedAt: now,
    });
  });
  await assertFails(unauth.collection("app_settings").doc("admin_config").get());
  await assertFails(bob.collection("app_settings").doc("admin_config").get());
  await assertFails(
    bob.collection("app_settings").doc("admin_config").set({ pinHash: "evil", updatedAt: now + 1 })
  );
  await assertSucceeds(alice.collection("app_settings").doc("admin_config").get());
  await assertSucceeds(
    alice.collection("app_settings").doc("admin_config").set({
      pinHash: "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210",
      salt: "sipagar_salt_2027_v2",
      algorithm: "SHA-256",
      updatedAt: now + 2,
    })
  );
  await assertFails(alice.collection("admin_pin_rate_limits").doc(ALICE_UID).get());
  await assertFails(
    alice.collection("admin_pin_rate_limits").doc(ALICE_UID).set({ failedCount: 0 })
  );
  await assertFails(alice.collection("admin_access_tokens").doc(ALICE_UID).get());
  await assertFails(
    alice.collection("admin_access_tokens").doc(ALICE_UID).set({ tokenHash: "forged" })
  );

  // D. app_settings/clean_slate_epoch: disabled post-rollback
  await assertFails(alice.collection("app_settings").doc("clean_slate_epoch").get());
  await assertFails(
    alice.collection("app_settings").doc("clean_slate_epoch").set({ epoch: 2, updatedAt: now })
  );

  // E. citizen_disaster_reports: unauth write-once dokumenSurat relay succeeds when unset, overwrite denied
  const repId = "LAP_SURAT_RELAY_001";
  await assertSucceeds(
    unauth.collection("citizen_disaster_reports").doc(repId).set({
      id: repId,
      authorUid: "citizen_public_device",
      disasterType: "Banjir",
      district: "Kota Mukomuko",
      status: "Diproses",
      timestamp: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    unauth.collection("citizen_disaster_reports").doc(repId).set(
      {
        dokumenSuratUrl: "https://firebasestorage.googleapis.com/v0/b/jazzakallah.firebasestorage.app/o/surat.pdf?alt=media",
        dokumenSuratNama: "surat_banjir.pdf",
        dokumenSuratSize: 20480,
        dokumenSuratMime: "application/pdf",
        updatedAt: now + 1000,
        appVersionCode: 37,
        appVersionName: "2.3.0",
      },
      { merge: true }
    )
  );
  await assertFails(
    unauth.collection("citizen_disaster_reports").doc(repId).set(
      {
        dokumenSuratUrl: "https://firebasestorage.googleapis.com/v0/b/evil.firebasestorage.app/o/fake.pdf?alt=media",
        updatedAt: now + 2000,
      },
      { merge: true }
    )
  );
});











