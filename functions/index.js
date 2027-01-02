const functions = require("firebase-functions");
const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");
const { GoogleAuth } = require("google-auth-library");
const crypto = require("crypto");
const zlib = require("zlib");

admin.initializeApp();

const EXPECTED_PACKAGE_NAME = "com.aistudio.cuacamukomuko.wmzq";
const MAX_TOKEN_AGE_MS = 5 * 60 * 1000; // Maksimal 5 menit
const COLLECTION_SECURITY_SESSIONS = "device_security_sessions";
const COLLECTION_NONCE_STORE = "play_integrity_nonces";

const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961";
const BACKUP_STORAGE_BUCKET =
  process.env.BACKUP_STORAGE_BUCKET || "jazzakallah.firebasestorage.app";
const COLLECTION_APP_SETTINGS = "app_settings";
const DOC_BACKUP_SCHEDULE = "backup_schedule";
const COLLECTION_SCHEDULED_BACKUP_LOGS = "scheduled_backup_logs";
const BACKUP_REGION = "asia-southeast2";
const BACKUP_TIMEZONE = "Asia/Jakarta";

const SIPAGAR_BACKUP_COLLECTIONS = [
  "admin_access_audit_logs",
  "app_settings",
  "audit_logs",
  "blocked_citizen_reporters",
  "bpbd_volunteers",
  "citizen_disaster_reports",
  "community_drill_logs",
  "community_reports",
  "dapur_umum_logs",
  "database_backups",
  "destana_assessments",
  "device_heartbeats",
  "device_login_activities",
  "device_security_failures",
  "device_security_sessions",
  "dibi_export_audit_logs",
  "digital_signatures",
  "disability_aid_needs",
  "donations",
  "emergency_budget_expenses",
  "emergency_budget_plans",
  "emergency_status_cycle_logs",
  "eoffice_archives",
  "ews_reading_history",
  "ews_sensors",
  "external_bko_logs",
  "external_cluster_accounts",
  "external_cluster_tasks",
  "fcm_audit_logs",
  "fcm_notification_requests",
  "fcm_tokens",
  "field_doc_audit_logs",
  "field_doc_report_links",
  "field_documentations",
  "gbv_protection_reports",
  "huntap_relocation_units",
  "huntara_units",
  "incident_commands",
  "incoming_mails",
  "jitupasna_damage",
  "jitupasna_damage_records",
  "jitupasna_loss",
  "jitupasna_loss_records",
  "ksb_spab_units",
  "laporan_harian",
  "livelihood_assets",
  "livestock_feed_distributions",
  "livestock_shelters",
  "mesh_chat_messages",
  "missing_person_rfl_dvi_records",
  "network_pings",
  "officer_credentials",
  "officer_sessions",
  "officers",
  "outgoing_mails",
  "patient_referrals",
  "preparedness_education_messages",
  "psychosocial_logs",
  "pusdalops_shifts",
  "r3p_program_items",
  "road_block_reports",
  "sar_search_grids",
  "scheduled_backup_logs",
  "shelter_health_daily",
  "shelter_medicine_stock",
  "shift_audit_logs",
  "shift_checklists",
  "signature_requests",
  "sla_delegation_mandates",
  "sla_delegation_standby",
  "tactical_mesh_relay_packets",
  "trc_asset_logs",
  "trc_assets",
  "trc_mesh_messages",
  "users",
  "vulnerable_evac_priorities",
  "wash_posko_daily",
];

let cachedNamedDb = null;

function getNamedFirestore() {
  if (!cachedNamedDb) {
    cachedNamedDb = getFirestore(admin.app(), FIRESTORE_DATABASE_ID);
  }
  return cachedNamedDb;
}

/**
 * 1. Endpoint Penanganan Nonce:
 * Menghasilkan nonce kriptografis acak (URL-safe Base64) untuk dikirim ke aplikasi Android.
 */
exports.generateIntegrityNonce = functions.region(BACKUP_REGION).https.onRequest(async (req, res) => {
  try {
    if (req.method !== "POST" && req.method !== "GET") {
      return res.status(405).json({ error: "Method Not Allowed" });
    }

    const nip = (req.body && req.body.nip) || req.query.nip || "ANONYMOUS";
    const deviceId = (req.body && req.body.deviceId) || req.query.deviceId || "UNKNOWN";

    // Generate 32-byte random cryptographic nonce (URL-safe Base64 tanpa padding)
    const randomPart = crypto.randomBytes(24).toString("base64url");
    const rawPayload = `${nip}:${deviceId}:${Date.now()}:${randomPart}`;
    const nonce = crypto.createHash("sha256").update(rawPayload).digest("base64url");
    const now = Date.now();

    await getNamedFirestore().collection(COLLECTION_NONCE_STORE).doc(nonce).set({
      nonce,
      nip,
      deviceId,
      createdAt: now,
      expiresAt: now + MAX_TOKEN_AGE_MS,
      used: false,
    });

    return res.status(200).json({
      nonce,
      expiresAt: now + MAX_TOKEN_AGE_MS,
    });
  } catch (error) {
    console.error("Error generating nonce:", error);
    return res.status(500).json({ error: "Gagal membuat nonce keamanan." });
  }
});

/**
 * 2. Cloud Function verifyIntegrityToken:
 * Menerima token & nonce dari aplikasi, memanggil playintegrity.googleapis.com untuk mendekripsi token,
 * memvalidasi klaim Play Integrity Classic, dan menyimpan sesi ke koleksi 'device_security_sessions'.
 */
exports.verifyIntegrityToken = functions.region(BACKUP_REGION).https.onRequest(async (req, res) => {
  try {
    if (req.method !== "POST") {
      return res.status(405).json({ error: "Method Not Allowed" });
    }

    const {
      integrityToken,
      nonce,
      nip,
      officerName = "",
      officerRole = "",
      deviceId = "",
      deviceModel = "",
      osVersion = "",
      sdkInt = 0,
    } = req.body || {};

    if (!integrityToken || !nonce || !nip) {
      return res.status(400).json({
        isAuthorized: false,
        message: "Parameter integrityToken, nonce, dan nip wajib diisi.",
      });
    }

    // Dekripsi token melalui Google Play Integrity API (playintegrity.googleapis.com)
    const auth = new GoogleAuth({
      scopes: ["https://www.googleapis.com/auth/playintegrity"],
    });
    const client = await auth.getClient();
    const url = `https://playintegrity.googleapis.com/v1/${EXPECTED_PACKAGE_NAME}:decodeIntegrityToken`;

    const apiResponse = await client.request({
      url,
      method: "POST",
      data: { integrityToken },
    });

    const payload = apiResponse.data && apiResponse.data.tokenPayloadExternal;
    if (!payload) {
      return res.status(403).json({
        isAuthorized: false,
        message: "Payload token Play Integrity kosong atau gagal didekripsi.",
      });
    }

    const { requestDetails, appIntegrity, deviceIntegrity } = payload;

    // Validasi 1: Pastikan requestPackageName sesuai
    if (!requestDetails || requestDetails.requestPackageName !== EXPECTED_PACKAGE_NAME) {
      return res.status(403).json({
        isAuthorized: false,
        message: `Package name tidak sesuai: ${requestDetails?.requestPackageName}`,
      });
    }

    // Validasi 2: Pastikan nonce cocok & validasi One-Time Nonce di Firestore (Anti-Replay Attack)
    if (requestDetails.nonce !== nonce) {
      return res.status(403).json({
        isAuthorized: false,
        message: "Nonce pada token tidak cocok dengan nonce yang dikirim.",
      });
    }

    const nonceRef = getNamedFirestore().collection(COLLECTION_NONCE_STORE).doc(nonce);
    const nonceSnap = await nonceRef.get();
    if (!nonceSnap.exists) {
      return res.status(403).json({
        isAuthorized: false,
        message: "Nonce tidak terdaftar atau tidak diterbitkan oleh server resmi.",
      });
    }

    const nonceData = nonceSnap.data();
    const now = Date.now();
    if (nonceData.used === true || now > Number(nonceData.expiresAt || 0)) {
      return res.status(403).json({
        isAuthorized: false,
        message: "Nonce sudah pernah digunakan (Replay Attack terdeteksi) atau telah kedaluwarsa.",
      });
    }
    if (nonceData.nip !== nip) {
      return res.status(403).json({
        isAuthorized: false,
        message: "Nonce tidak sesuai dengan NIP petugas yang melakukan permintaan.",
      });
    }

    // Tandai nonce sebagai sudah terpakai (One-Time Token)
    await nonceRef.update({ used: true, usedAt: now });

    // Validasi 3: Pastikan timestampMillis tidak lebih dari 5 menit
    const tokenTimestamp = Number(requestDetails.timestampMillis || 0);
    if (!tokenTimestamp || Math.abs(now - tokenTimestamp) > MAX_TOKEN_AGE_MS) {
      return res.status(403).json({
        isAuthorized: false,
        message: "Token Play Integrity telah kedaluwarsa (lebih dari 5 menit).",
      });
    }

    // Validasi 4: Pastikan appRecognitionVerdict bernilai PLAY_RECOGNIZED
    const appVerdict = appIntegrity && appIntegrity.appRecognitionVerdict;
    if (appVerdict !== "PLAY_RECOGNIZED") {
      return res.status(403).json({
        isAuthorized: false,
        message: `Aplikasi tidak dikenali resmi oleh Google Play (verdict: ${appVerdict}).`,
      });
    }

    // Validasi 5: Pastikan deviceRecognitionVerdict mengandung MEETS_DEVICE_INTEGRITY
    const deviceVerdicts = (deviceIntegrity && deviceIntegrity.deviceRecognitionVerdict) || [];
    if (!deviceVerdicts.includes("MEETS_DEVICE_INTEGRITY")) {
      return res.status(403).json({
        isAuthorized: false,
        message: `Perangkat tidak memenuhi syarat MEETS_DEVICE_INTEGRITY (${deviceVerdicts.join(", ")}).`,
      });
    }

    // 3. Penyimpanan Sesi ke Firestore di koleksi 'device_security_sessions'
    const verdictString = deviceVerdicts.join(",");
    const sessionData = {
      sessionId: crypto.randomUUID(),
      nip,
      officerNip: nip,
      officerName,
      officerRole,
      deviceId,
      deviceModel,
      osVersion,
      sdkInt,
      verdict: verdictString,
      deviceVerdict: appVerdict,
      classicNonce: nonce,
      integrityToken,
      tokenHash: integrityToken.substring(0, 32),
      isVerified: true,
      accessGranted: true,
      targetModule: "RUANG_KERJA",
      timestamp: now,
    };

    await getNamedFirestore().collection(COLLECTION_SECURITY_SESSIONS).doc(nip).set(sessionData, { merge: true });

    return res.status(200).json({
      isAuthorized: true,
      message: "Token Play Integrity terverifikasi valid dan sesi disimpan.",
      session: sessionData,
    });
  } catch (error) {
    console.error("Play Integrity verification failed:", error);
    return res.status(500).json({
      isAuthorized: false,
      message: `Gagal memverifikasi token Play Integrity: ${error.message}`,
    });
  }
});

/**
 * Helper: Mengembalikan timestamp format ISO aman nama folder GCS (UTC+7 Jakarta).
 */
function buildJakartaStamp(nowMs) {
  const jakartaDate = new Date(nowMs + 7 * 60 * 60 * 1000);
  const yyyy = jakartaDate.getUTCFullYear();
  const mm = String(jakartaDate.getUTCMonth() + 1).padStart(2, "0");
  const dd = String(jakartaDate.getUTCDate()).padStart(2, "0");
  const hh = String(jakartaDate.getUTCHours()).padStart(2, "0");
  const min = String(jakartaDate.getUTCMinutes()).padStart(2, "0");
  const ss = String(jakartaDate.getUTCSeconds()).padStart(2, "0");
  return {
    monthFolder: `${yyyy}-${mm}`,
    stamp: `${yyyy}${mm}${dd}_${hh}${min}${ss}_WIB`,
  };
}

/**
 * Helper: Membuat arsip JSON terkompresi (.json.gz) dari seluruh koleksi operasional SIPAGAR
 * pada Cloud Storage bucket apabila Firestore Managed Export IAM tidak aktif atau mode snapshot diminta.
 */
async function exportCollectionsJsonGzipToStorage(namedDb, bucketName, storagePath, frequency, nowMs) {
  const collectionsPayload = {};
  let totalDocs = 0;

  for (const colName of SIPAGAR_BACKUP_COLLECTIONS) {
    try {
      const snap = await namedDb.collection(colName).get();
      const docs = [];
      snap.forEach((docSnap) => {
        docs.push({
          id: docSnap.id,
          data: docSnap.data(),
        });
      });
      collectionsPayload[colName] = docs;
      totalDocs += docs.length;
    } catch (colErr) {
      console.warn(`Lewati koleksi ${colName} saat snapshot JSON:`, colErr && colErr.message);
      collectionsPayload[colName] = [];
    }
  }

  const archiveBundle = {
    schema: "SIPAGAR_KITA_FIRESTORE_BACKUP_V1",
    databaseId: FIRESTORE_DATABASE_ID,
    frequency,
    exportedAtMs: nowMs,
    exportedAtIso: new Date(nowMs).toISOString(),
    totalDocuments: totalDocs,
    collections: collectionsPayload,
  };

  const jsonBuffer = Buffer.from(JSON.stringify(archiveBundle), "utf8");
  const gzipBuffer = zlib.gzipSync(jsonBuffer, { level: 9 });

  const bucket = admin.storage().bucket(bucketName);
  const file = bucket.file(storagePath);
  await file.save(gzipBuffer, {
    resumable: false,
    contentType: "application/gzip",
    metadata: {
      cacheControl: "private, max-age=0, no-transform",
      metadata: {
        databaseId: FIRESTORE_DATABASE_ID,
        frequency,
        totalDocuments: String(totalDocs),
        generatedBy: "sipagar-cloud-function",
      },
    },
  });

  return {
    totalDocs,
    sizeBytes: gzipBuffer.length,
    gsUri: `gs://${bucketName}/${storagePath}`,
  };
}

/**
 * Pipeline Ekspor Terjadwal Firestore -> Cloud Storage (Managed Export v1 + Fallback JSON.GZ):
 * 1. Memeriksa konfigurasi `app_settings/backup_schedule` (apakah jadwal mingguan/bulanan aktif).
 * 2. Menjalankan Firestore Admin API `projects.databases.exportDocuments` pada database bernama.
 * 3. Menyimpan cadangan arsip JSON.GZ terkompresi di Cloud Storage jika Managed Export gagal/diminta.
 * 4. Mencatat log eksekusi ke `scheduled_backup_logs` & memperbarui metadata `app_settings/backup_schedule`.
 */
async function executeFirestoreBackupToCloudStorage({
  frequency = "WEEKLY",
  triggeredByUid = "CLOUD_SCHEDULER",
  officerName = "Cloud Scheduler Otomatis",
  officerNip = "SYSTEM-CRON",
  forceRun = false,
}) {
  const namedDb = getNamedFirestore();
  const scheduleRef = namedDb.collection(COLLECTION_APP_SETTINGS).doc(DOC_BACKUP_SCHEDULE);
  const scheduleSnap = await scheduleRef.get().catch(() => null);
  const scheduleData = scheduleSnap && scheduleSnap.exists ? scheduleSnap.data() || {} : {};

  const upperFreq = ["WEEKLY", "MONTHLY", "MANUAL"].includes(frequency) ? frequency : "WEEKLY";
  if (!forceRun) {
    if (upperFreq === "WEEKLY" && scheduleData.weeklyEnabled === false) {
      console.log("Backup mingguan dinonaktifkan pada app_settings/backup_schedule. Dilewati.");
      return { status: "SKIPPED", reason: "weeklyEnabled=false" };
    }
    if (upperFreq === "MONTHLY" && scheduleData.monthlyEnabled === false) {
      console.log("Backup bulanan dinonaktifkan pada app_settings/backup_schedule. Dilewati.");
      return { status: "SKIPPED", reason: "monthlyEnabled=false" };
    }
  }

  const projectId =
    process.env.GCLOUD_PROJECT ||
    process.env.GCP_PROJECT ||
    (admin.app().options && admin.app().options.projectId) ||
    "jazzakallah";
  const bucketName =
    (typeof scheduleData.bucketName === "string" && scheduleData.bucketName.trim()) ||
    BACKUP_STORAGE_BUCKET;

  const nowMs = Date.now();
  const { monthFolder, stamp } = buildJakartaStamp(nowMs);
  const freqLower = upperFreq.toLowerCase();
  const backupId = `cf_backup_${freqLower}_${stamp}`;
  const managedExportPrefix = `gs://${bucketName}/scheduled_firestore_backups/${freqLower}/${monthFolder}/${backupId}`;
  const jsonGzipPath = `scheduled_firestore_backups/${freqLower}/${monthFolder}/${backupId}.json.gz`;

  let exportMode = "CLOUD_FUNCTION_MANAGED_EXPORT";
  let status = "SUCCESS";
  let storagePath = `scheduled_firestore_backups/${freqLower}/${monthFolder}/${backupId}`;
  let documentCount = 0;
  let sizeBytes = 0;
  let detail = "";

  try {
    // Tahap 1: Firestore Official Managed Export API (`exportDocuments`)
    const auth = new GoogleAuth({
      scopes: [
        "https://www.googleapis.com/auth/datastore",
        "https://www.googleapis.com/auth/cloud-platform",
      ],
    });
    const client = await auth.getClient();
    const databaseName = `projects/${projectId}/databases/${FIRESTORE_DATABASE_ID}`;
    const exportUrl = `https://firestore.googleapis.com/v1/${databaseName}:exportDocuments`;

    const exportResp = await client.request({
      url: exportUrl,
      method: "POST",
      data: {
        outputUriPrefix: managedExportPrefix,
        collectionIds: SIPAGAR_BACKUP_COLLECTIONS,
      },
    });

    const opName = (exportResp.data && exportResp.data.name) || "";
    detail = `Firestore Managed Export dimulai ke ${managedExportPrefix} (operation: ${opName}).`;
    console.log(detail);
  } catch (managedErr) {
    // Tahap 2: Fallback otomatis ke JSON.GZ langsung ke Cloud Storage bucket
    console.warn(
      "Firestore Managed Export tidak tersedia/ditolak IAM, menjalankan arsip JSON.GZ:",
      managedErr && managedErr.message
    );
    exportMode = "CLOUD_FUNCTION_JSON_SNAPSHOT";
    storagePath = jsonGzipPath;
    try {
      const jsonResult = await exportCollectionsJsonGzipToStorage(
        namedDb,
        bucketName,
        jsonGzipPath,
        upperFreq,
        nowMs
      );
      documentCount = jsonResult.totalDocs;
      sizeBytes = jsonResult.sizeBytes;
      detail = `Arsip JSON.GZ tersimpan di ${jsonResult.gsUri} (${totalDocsLabel(documentCount)}, ${sizeBytes} byte).`;
    } catch (storageErr) {
      status = "FAILED";
      detail = `Ekspor gagal: ${managedErr && managedErr.message} | Storage fallback: ${
        storageErr && storageErr.message
      }`.slice(0, 950);
    }
  }

  // Catat log eksekusi dan perbarui status jadwal di Firestore named DB
  const logPayload = {
    backupId,
    ownerUid: triggeredByUid,
    frequency: upperFreq,
    mode: exportMode,
    status,
    databaseId: FIRESTORE_DATABASE_ID,
    bucketName,
    storagePath,
    officerName: officerName.slice(0, 140),
    officerNip: officerNip.slice(0, 64),
    documentCount,
    sizeBytes,
    createdAt: nowMs,
    detail: detail.slice(0, 950),
  };

  await namedDb.collection(COLLECTION_SCHEDULED_BACKUP_LOGS).doc(backupId).set(logPayload);

  const scheduleUpdate = {
    bucketName,
    databaseId: FIRESTORE_DATABASE_ID,
    weeklyEnabled: scheduleData.weeklyEnabled !== undefined ? Boolean(scheduleData.weeklyEnabled) : true,
    monthlyEnabled: scheduleData.monthlyEnabled !== undefined ? Boolean(scheduleData.monthlyEnabled) : true,
    clientAutoSyncEnabled:
      scheduleData.clientAutoSyncEnabled !== undefined ? Boolean(scheduleData.clientAutoSyncEnabled) : true,
    lastServerExportAt: nowMs,
    lastBackupStatus: status,
    lastBackupUri: `gs://${bucketName}/${storagePath}`,
    lastBackupDetail: detail.slice(0, 500),
    updatedByUid: triggeredByUid,
    updatedByName: officerName.slice(0, 140),
    updatedAt: nowMs,
  };
  if (upperFreq === "WEEKLY") {
    scheduleUpdate.lastWeeklyBackupAt = nowMs;
  } else if (upperFreq === "MONTHLY") {
    scheduleUpdate.lastMonthlyBackupAt = nowMs;
  }

  await scheduleRef.set(scheduleUpdate, { merge: true });

  return {
    backupId,
    status,
    mode: exportMode,
    bucketUri: `gs://${bucketName}/${storagePath}`,
    documentCount,
    sizeBytes,
    detail,
  };
}

function totalDocsLabel(count) {
  return `${count} dokumen`;
}

/**
 * 3. Scheduled Cloud Function (Mingguan):
 * Berjalan otomatis setiap hari Minggu pukul 02:00 WIB untuk mengekspor Firestore ke Cloud Storage.
 */
exports.scheduledWeeklyFirestoreBackup = functions
  .region(BACKUP_REGION)
  .pubsub.schedule("0 2 * * 0")
  .timeZone(BACKUP_TIMEZONE)
  .onRun(async () => {
    const result = await executeFirestoreBackupToCloudStorage({
      frequency: "WEEKLY",
      triggeredByUid: "CLOUD_SCHEDULER",
      officerName: "Cloud Scheduler Mingguan",
      officerNip: "CRON-WEEKLY-WIB",
    });
    console.log("scheduledWeeklyFirestoreBackup result:", JSON.stringify(result));
    return null;
  });

/**
 * 4. Scheduled Cloud Function (Bulanan):
 * Berjalan otomatis setiap tanggal 1 pukul 03:00 WIB untuk arsip bulanan Firestore ke Cloud Storage.
 */
exports.scheduledMonthlyFirestoreBackup = functions
  .region(BACKUP_REGION)
  .pubsub.schedule("0 3 1 * *")
  .timeZone(BACKUP_TIMEZONE)
  .onRun(async () => {
    const result = await executeFirestoreBackupToCloudStorage({
      frequency: "MONTHLY",
      triggeredByUid: "CLOUD_SCHEDULER",
      officerName: "Cloud Scheduler Bulanan",
      officerNip: "CRON-MONTHLY-WIB",
    });
    console.log("scheduledMonthlyFirestoreBackup result:", JSON.stringify(result));
    return null;
  });

/**
 * 5. Callable Cloud Function (On-Demand Admin):
 * Memungkinkan Admin Tier 1 menguji atau menjalankan ekspor Firestore -> Cloud Storage kapan saja.
 */
exports.triggerScheduledFirestoreBackup = functions
  .region(BACKUP_REGION)
  .https.onCall(async (data, context) => {
    if (!context.auth || !context.auth.uid) {
      throw new functions.https.HttpsError(
        "unauthenticated",
        "Autentikasi Google diperlukan untuk memicu backup Cloud Function."
      );
    }

    const freq = (data && data.frequency) || "MANUAL";
    const officerName =
      (data && data.officerName) ||
      (context.auth.token && context.auth.token.name) ||
      "Admin Pusdalops";
    const officerNip = (data && data.officerNip) || "ADMIN-TRIGGER";

    return await executeFirestoreBackupToCloudStorage({
      frequency: String(freq).toUpperCase(),
      triggeredByUid: context.auth.uid,
      officerName: String(officerName),
      officerNip: String(officerNip),
      forceRun: true,
    });
  });

function timingSafePinMatch(candidatePin, expectedPin) {
  const a = crypto.createHash("sha256").update(String(candidatePin)).digest();
  const b = crypto.createHash("sha256").update(String(expectedPin)).digest();
  return crypto.timingSafeEqual(a, b);
}

/**
 * 6. Callable Cloud Function (Server-Side Master Admin PIN Verification):
 * Memverifikasi PIN Master Admin terhadap `app_settings/admin_config` di server
 * (Admin SDK, timing-safe, rate-limited, + audit log) tanpa mengirim nilai `masterPin` ke klien.
 */
exports.verifyAdminMasterPin = functions
  .region(BACKUP_REGION)
  .https.onCall(async (data, context) => {
    if (!context.auth || !context.auth.uid) {
      throw new functions.https.HttpsError(
        "unauthenticated",
        "Autentikasi Google diperlukan untuk verifikasi Master Admin."
      );
    }

    const payload = data && typeof data === "object" ? data : {};
    const password = typeof payload.password === "string" ? payload.password.trim() : "";
    if (!password || password.length > 128) {
      throw new functions.https.HttpsError(
        "invalid-argument",
        "Masukkan PIN Master Admin yang valid."
      );
    }

    const uid = context.auth.uid;
    const officerNip = String(payload.officerNip || "UNKNOWN_NIP").trim().slice(0, 64) || "UNKNOWN_NIP";
    const officerName = String(payload.officerName || "Petugas Pusdalops").trim().slice(0, 150) || "Petugas Pusdalops";
    const officerRole = String(payload.officerRole || "Petugas").trim().slice(0, 80) || "Petugas";
    const actionTitle = String(payload.actionTitle || "Otorisasi Administrator").trim().slice(0, 120) || "Otorisasi Administrator";
    const deviceModel = String(payload.deviceModel || "Android Mobile").trim().slice(0, 120) || "Android Mobile";

    const namedDb = getNamedFirestore();
    const now = Date.now();
    const rateRef = namedDb.collection("admin_pin_rate_limits").doc(uid);
    const rateSnap = await rateRef.get().catch(() => null);
    const rateData = rateSnap && rateSnap.exists ? rateSnap.data() || {} : {};
    const lockedUntilMs = Number(rateData.lockedUntilMs || 0);
    if (lockedUntilMs > now) {
      const waitSec = Math.max(1, Math.ceil((lockedUntilMs - now) / 1000));
      throw new functions.https.HttpsError(
        "resource-exhausted",
        `Terlalu banyak percobaan PIN salah. Coba lagi dalam ${waitSec} detik.`
      );
    }

    if (officerNip && officerNip !== "ADMIN" && officerNip !== "UNKNOWN_NIP") {
      const officerSnap = await namedDb.collection("officers").doc(officerNip).get().catch(() => null);
      if (officerSnap && officerSnap.exists && officerSnap.data()?.isDeleted === true) {
        throw new functions.https.HttpsError(
          "permission-denied",
          "Akun petugas sudah dinonaktifkan."
        );
      }
    }

    const configSnap = await namedDb.collection(COLLECTION_APP_SETTINGS).doc("admin_config").get();
    if (!configSnap.exists) {
      throw new functions.https.HttpsError(
        "failed-precondition",
        "Dokumen konfigurasi 'app_settings/admin_config' tidak ditemukan di server Firestore."
      );
    }

    const masterPin = String(configSnap.data()?.masterPin || "").trim();
    if (!masterPin) {
      throw new functions.https.HttpsError(
        "failed-precondition",
        "Field 'masterPin' kosong atau belum diatur di 'app_settings/admin_config'."
      );
    }

    const isMatch = timingSafePinMatch(password, masterPin);
    await namedDb.collection("admin_access_audit_logs").add({
      officerNip,
      officerName,
      officerRole,
      actionCode: isMatch ? "ADMIN_ACCESS_GRANTED" : "ADMIN_ACCESS_DENIED",
      actionTitle,
      success: isMatch,
      detail: isMatch
        ? "Verifikasi server Cloud Function (verifyAdminMasterPin) berhasil • TTL 10 mnt"
        : "PIN salah saat verifikasi server Cloud Function (verifyAdminMasterPin)",
      timestamp: now,
      deviceModel,
      appVersionCode: 37,
      appVersionName: "2.3.0",
    }).catch(() => {});

    if (!isMatch) {
      const nextFailures = Number(rateData.failedAttempts || 0) + 1;
      const shouldLock = nextFailures >= 5;
      await rateRef.set({
        failedAttempts: shouldLock ? 0 : nextFailures,
        lockedUntilMs: shouldLock ? now + 5 * 60 * 1000 : 0,
        updatedAt: now,
      }, { merge: true }).catch(() => {});
      throw new functions.https.HttpsError(
        "permission-denied",
        "PIN salah. Pastikan PIN Master Admin sesuai dengan pengaturan database."
      );
    }

    await rateRef.set({ failedAttempts: 0, lockedUntilMs: 0, updatedAt: now }, { merge: true }).catch(() => {});
    const accessToken = `tmp_cf_${crypto.randomBytes(16).toString("hex")}`;
    return {
      authorized: true,
      accessToken,
      expiresInSeconds: 600,
      scope: "KELOLA_PERSONIL_ADMIN",
      message: "Verifikasi PIN Admin server berhasil. Token sementara aktif 10 menit.",
    };
  });

// Ekspor Cloud Functions FCM (SOS, Laporan Warga, SLA, Delegasi Mandat, Peringatan Dini, GBV, Checklist)
Object.assign(exports, require("./fcm_notifications"));


