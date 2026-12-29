const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");

const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961";
const FUNCTIONS_REGION = "asia-southeast2";
const TIMEZONE_WIB = "Asia/Jakarta";
const SEVEN_DAYS_MS = 7 * 24 * 60 * 60 * 1000;
const MULTICAST_BATCH_LIMIT = 500;

const INVALID_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
  "messaging/invalid-argument",
]);

let cachedNamedDb = null;

function getDb() {
  if (!cachedNamedDb) {
    cachedNamedDb = getFirestore(admin.app(), FIRESTORE_DATABASE_ID);
  }
  return cachedNamedDb;
}

/**
 * Mengambil token FCM aktif (isActive == true dan lastSeenAt <= 7 hari terakhir).
 * Mengembalikan array { ref, token, officerNip, officerRole }.
 */
async function queryActiveFcmTokens(db, filterFn) {
  const cutoffMs = Date.now() - SEVEN_DAYS_MS;
  const snap = await db
    .collection("fcm_tokens")
    .where("isActive", "==", true)
    .where("lastSeenAt", ">=", cutoffMs)
    .get();

  const results = [];
  const seenTokens = new Set();

  snap.forEach((docSnap) => {
    const data = docSnap.data() || {};
    const fcmToken = typeof data.fcmToken === "string" ? data.fcmToken.trim() : "";
    if (!fcmToken || seenTokens.has(fcmToken)) return;

    if (typeof filterFn === "function" && !filterFn(data)) {
      return;
    }

    seenTokens.add(fcmToken);
    results.push({
      ref: docSnap.ref,
      token: fcmToken,
      officerNip: String(data.officerNip || ""),
      officerRole: String(data.officerRole || ""),
    });
  });

  return results;
}

function roleMatchesAny(roleStr, keywords) {
  const lower = String(roleStr || "").toLowerCase();
  return keywords.some((kw) => lower.includes(kw));
}

/**
 * Mengirim pesan multicast via admin.messaging().sendEachForMulticast(...)
 * dalam batch maksimal 500 token, dan menonaktifkan token invalid (`isActive: false`) di Firestore.
 */
async function sendMulticastAndPrune(tokenEntries, payload) {
  if (!tokenEntries || tokenEntries.length === 0) {
    return { sentCount: 0, failureCount: 0, deactivatedCount: 0 };
  }

  let sentCount = 0;
  let failureCount = 0;
  let deactivatedCount = 0;

  for (let i = 0; i < tokenEntries.length; i += MULTICAST_BATCH_LIMIT) {
    const batch = tokenEntries.slice(i, i + MULTICAST_BATCH_LIMIT);
    const tokens = batch.map((item) => item.token);

    const response = await admin.messaging().sendEachForMulticast({
      tokens,
      notification: payload.notification,
      data: payload.data,
      android: payload.android,
    });

    sentCount += response.successCount || 0;
    failureCount += response.failureCount || 0;

    const deactivatePromises = [];
    response.responses.forEach((res, idx) => {
      if (!res.success) {
        const errCode = (res.error && res.error.code) || "";
        if (
          INVALID_TOKEN_CODES.has(errCode) ||
          errCode.includes("registration-token-not-registered") ||
          errCode.includes("invalid-argument") ||
          errCode.includes("invalid-registration-token")
        ) {
          deactivatePromises.push(
            batch[idx].ref
              .update({ isActive: false, updatedAt: Date.now() })
              .catch((updErr) => {
                console.warn(
                  `Gagal menonaktifkan token invalid (${batch[idx].ref.id}):`,
                  updErr && updErr.message
                );
              })
          );
          deactivatedCount += 1;
        }
      }
    });

    if (deactivatePromises.length > 0) {
      await Promise.all(deactivatePromises);
    }
  }

  return { sentCount, failureCount, deactivatedCount };
}

/**
 * 1. sendSosNotification — Trigger Firestore onCreate di koleksi `sos_alerts`.
 *    Target: petugas Pusdalops yang sedang memiliki shift AKTIF (fallback ke Pusdalops/Operator/Manajer/Kalaksa).
 */
exports.sendSosNotification = onDocumentCreated(
  {
    document: "sos_alerts/{sosId}",
    database: FIRESTORE_DATABASE_ID,
    region: FUNCTIONS_REGION,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return null;

    const sosId = event.params.sosId;
    const sos = snap.data() || {};
    const db = getDb();

    // Cari petugas yang sedang shift AKTIF di `pusdalops_shifts`
    const activeShiftSnap = await db
      .collection("pusdalops_shifts")
      .where("status", "==", "AKTIF")
      .get();

    const activeNips = new Set();
    activeShiftSnap.forEach((docSnap) => {
      const nip = docSnap.get("petugasNip");
      if (typeof nip === "string" && nip.trim()) {
        activeNips.add(nip.trim());
      }
    });

    const tokens = await queryActiveFcmTokens(db, (data) => {
      const isTargetRole = roleMatchesAny(data.officerRole, [
        "pusdalops",
        "operator",
        "manajer",
        "manager",
        "kalaksa",
        "jaga",
        "piket",
      ]);
      if (activeNips.size > 0) {
        return isTargetRole && activeNips.has(String(data.officerNip || "").trim());
      }
      return isTargetRole;
    });

    const nama =
      sos.senderName ||
      sos.user_name ||
      sos.reporterName ||
      sos.namaPelapor ||
      sos.nama ||
      "Warga";
    const lokasi =
      sos.lokasi ||
      sos.lokasiText ||
      sos.incidentLocation ||
      sos.district ||
      sos.kecamatan ||
      "Lokasi tidak tersedia";
    const kondisi = sos.status || sos.kondisi || "Darurat";

    const result = await sendMulticastAndPrune(tokens, {
      notification: {
        title: `🚨 SOS DARURAT — ${nama}`,
        body: `${kondisi} di ${lokasi}. Segera buka aplikasi untuk respons.`,
      },
      data: {
        type: "SOS",
        priority: "HIGH",
        deepLink: `sipagar://sos/${sosId}`,
        sosId: String(sosId),
        incidentId: String(sosId),
      },
      android: {
        priority: "high",
        notification: {
          channelId: "sos_critical",
          sound: "default",
          priority: "max",
          visibility: "public",
          defaultVibrateTimings: true,
          defaultSound: true,
          tag: `sos_${sosId}`,
        },
      },
    });

    console.log("sendSosNotification:", { sosId, ...result });
    return result;
  }
);

/**
 * 2. sendLaporanMasukNotification — Trigger Firestore onCreate di `citizen_disaster_reports`.
 *    Target: petugas Pusdalops role Operator / Manajer.
 */
exports.sendLaporanMasukNotification = onDocumentCreated(
  {
    document: "citizen_disaster_reports/{reportId}",
    database: FIRESTORE_DATABASE_ID,
    region: FUNCTIONS_REGION,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return null;

    const reportId = event.params.reportId;
    const report = snap.data() || {};

    // Skip jika laporan dari petugas sendiri / sistem
    if (report.isOfficerReport === true || report.source === "SYSTEM") {
      console.log("Skip sendLaporanMasukNotification — laporan dari petugas / sistem", { reportId });
      return null;
    }

    const db = getDb();
    const tokens = await queryActiveFcmTokens(db, (data) =>
      roleMatchesAny(data.officerRole, ["operator", "manajer", "manager", "pusdalops"])
    );

    const jenis = report.jenisBencana || report.jenis || report.disasterType || "Bencana";
    const pelapor = report.namaPelapor || report.reporterName || "Warga";
    const lokasi = report.kecamatan || report.district || "Lokasi";

    const result = await sendMulticastAndPrune(tokens, {
      notification: {
        title: `📩 Laporan Warga — ${jenis}`,
        body: `Dari ${pelapor} di ${lokasi}. Segera verifikasi.`,
      },
      data: {
        type: "LAPORAN_WARGA",
        priority: "HIGH",
        deepLink: `sipagar://laporan/${reportId}`,
        reportId: String(reportId),
        incidentId: String(report.incidentId || reportId),
      },
      android: {
        priority: "high",
        notification: {
          channelId: "laporan_masuk",
          sound: "default",
          priority: "max",
          visibility: "public",
          defaultVibrateTimings: true,
          defaultSound: true,
          tag: `laporan_${reportId}`,
        },
      },
    });

    console.log("sendLaporanMasukNotification:", { reportId, ...result });
    return result;
  }
);

/**
 * 3. sendSlaOverdueNotification — Scheduled setiap 5 menit.
 *    Cek laporan `citizen_disaster_reports` dengan slaExceededAt != null && kalaksaReason == null.
 *    Mengirim batch ringkasan notifikasi ke Kalaksa + Manajer + mencatat audit log.
 */
exports.sendSlaOverdueNotification = onSchedule(
  {
    schedule: "every 5 minutes",
    timeZone: TIMEZONE_WIB,
    region: FUNCTIONS_REGION,
    timeoutSeconds: 120,
  },
  async () => {
    const db = getDb();

    const [camelSnap, snakeSnap] = await Promise.all([
      db.collection("citizen_disaster_reports").where("slaExceededAt", "!=", null).limit(50).get(),
      db.collection("citizen_disaster_reports").where("sla_exceeded_at", "!=", null).limit(50).get().catch(() => null),
    ]);

    const overdueDocs = new Map();
    const collectIfUnanswered = (docSnap) => {
      if (overdueDocs.size >= 50) return;
      const data = docSnap.data() || {};
      const reason = data.kalaksaReason || data.kalaksa_reason || "";
      const alreadyNotified = Boolean(data.slaPushNotifiedAt);
      if (!String(reason).trim() && !alreadyNotified) {
        overdueDocs.set(docSnap.id, docSnap);
      }
    };

    camelSnap.forEach(collectIfUnanswered);
    if (snakeSnap) snakeSnap.forEach(collectIfUnanswered);

    if (overdueDocs.size === 0) {
      console.log("✅ Tidak ada laporan SLA overdue baru");
      return null;
    }

    const tokens = await queryActiveFcmTokens(db, (data) =>
      roleMatchesAny(data.officerRole, ["kalaksa", "pengawas", "manajer", "manager", "kepala"])
    );

    if (tokens.length === 0) {
      console.log("❌ Tidak ada token aktif untuk Kalaksa/Manajer");
      return null;
    }

    const reportIds = Array.from(overdueDocs.keys());
    const firstDoc = overdueDocs.get(reportIds[0]);
    const firstReport = (firstDoc && firstDoc.data()) || {};
    const jumlah = reportIds.length;
    const lokasi = firstReport.kecamatan || firstReport.district || "Lokasi";
    const jenisPertama = firstReport.jenisBencana || firstReport.jenis || firstReport.disasterType || "Bencana";
    const judulBody =
      jumlah === 1
        ? `Laporan ${jenisPertama} menunggu tanggapan`
        : `${jumlah} laporan menunggu tanggapan Kalaksa`;

    const result = await sendMulticastAndPrune(tokens, {
      notification: {
        title: "⏰ SLA 25 Menit Terlampaui",
        body: `${judulBody} — ${lokasi}. Segera tanggapi atau aktifkan Delegasi Mandat.`,
      },
      data: {
        type: "SLA_OVERDUE",
        priority: "HIGH",
        deepLink: `sipagar://sla/${reportIds[0]}`,
        reportId: String(reportIds[0]),
        incidentId: String(reportIds[0]),
        reportIds: JSON.stringify(reportIds),
      },
      android: {
        priority: "high",
        notification: {
          channelId: "sla_overdue",
          sound: "default",
          priority: "max",
          visibility: "public",
          defaultVibrateTimings: true,
          defaultSound: true,
          tag: "sla_overdue_batch",
        },
      },
    });

    const now = Date.now();
    await Promise.all([
      ...Array.from(overdueDocs.values()).map((docSnap) =>
        docSnap.ref.set({ slaPushNotifiedAt: now }, { merge: true }).catch(() => {})
      ),
      db.collection("audit_logs").add({
        action: "SLA_OVERDUE_NOTIFIED",
        jumlahLaporan: jumlah,
        reportIds,
        timestamp: FieldValue.serverTimestamp(),
        source: "CLOUD_FUNCTION",
      }).catch(() => {}),
    ]);

    console.log("sendSlaOverdueNotification:", { jumlah, reportIds, ...result });
    return result;
  }
);

/**
 * 4. sendDelegasiMandatNotification — Trigger Firestore onCreate di `sla_delegation_mandates` dengan status ACTIVE.
 *    Target: petugas penerima mandat (`delegateNip`).
 */
exports.sendDelegasiMandatNotification = onDocumentCreated(
  {
    document: "sla_delegation_mandates/{mandateId}",
    database: FIRESTORE_DATABASE_ID,
    region: FUNCTIONS_REGION,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return null;

    const mandateId = event.params.mandateId;
    const mandate = snap.data() || {};
    const status = String(mandate.status || "").trim().toUpperCase();
    if (status !== "ACTIVE" && status !== "AKTIF") {
      return null;
    }

    const delegateNip = String(mandate.delegateNip || mandate.penerimaNip || "").trim();
    if (!delegateNip) {
      return null;
    }

    const db = getDb();
    const tokens = await queryActiveFcmTokens(
      db,
      (data) => String(data.officerNip || "").trim() === delegateNip
    );

    const kalaksaName = mandate.kalaksaName || mandate.delegatorName || "Kalaksa BPBD";
    const endEpoch = Number(mandate.expiresAt || mandate.berlakuSampai || 0);
    const endLabel =
      mandate.berlakuSampaiLabel ||
      (endEpoch > 0
        ? new Date(endEpoch + 7 * 60 * 60 * 1000).toISOString().slice(11, 16) + " WIB"
        : "akhir mandat");

    const result = await sendMulticastAndPrune(tokens, {
      notification: {
        title: "Anda Menerima Delegasi Mandat",
        body: `Dari ${kalaksaName} — berlaku sampai ${endLabel}`,
      },
      data: {
        type: "DELEGASI_AKTIF",
        priority: "NORMAL",
        deepLink: `sipagar://delegasi/${mandateId}`,
        incidentId: String(mandateId),
      },
      android: {
        priority: "normal",
        notification: {
          channelId: "delegasi_aktif",
          sound: "default",
          tag: `delegasi_${mandateId}`,
        },
      },
    });

    console.log("sendDelegasiMandatNotification:", { mandateId, delegateNip, ...result });
    return result;
  }
);

/**
 * 5. sendPeringatanDiniNotification — Callable function dari Admin Console / trigger EWS.
 *    Target: petugas di wilayah terdampak (TRC + Pusdalops + Manajer).
 */
exports.sendPeringatanDiniNotification = onCall(
  { region: FUNCTIONS_REGION },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError(
        "unauthenticated",
        "Autentikasi diperlukan untuk mengirim notifikasi peringatan dini."
      );
    }

    const payload = request.data || {};
    const level = String(payload.level || "SIAGA").trim();
    const jenis = String(payload.jenis || "Peringatan Dini").trim();
    const wilayah = String(payload.wilayah || "Kabupaten Mukomuko").trim();
    const alertId = String(payload.alertId || `ews_${Date.now()}`).trim();

    const db = getDb();
    const tokens = await queryActiveFcmTokens(db, (data) =>
      roleMatchesAny(data.officerRole, [
        "trc",
        "lapangan",
        "pusdalops",
        "operator",
        "manajer",
        "manager",
        "kalaksa",
      ])
    );

    const result = await sendMulticastAndPrune(tokens, {
      notification: {
        title: `Peringatan Dini ${level}`,
        body: `${jenis} — ${wilayah}. Segera siagakan tim.`,
      },
      data: {
        type: "PERINGATAN_DINI",
        priority: "HIGH",
        deepLink: `sipagar://ews/${alertId}`,
        incidentId: alertId,
      },
      android: {
        priority: "high",
        notification: {
          channelId: "peringatan_dini",
          sound: "default",
          tag: `ews_${alertId}`,
        },
      },
    });

    console.log("sendPeringatanDiniNotification:", { alertId, level, wilayah, ...result });
    return { ok: true, alertId, ...result };
  }
);

/**
 * 6. sendGbvDaruratNotification — Trigger Firestore onCreate di `gbv_protection_reports` kategori darurat.
 *    Target: HANYA petugas GBV berwenang (role terbatas), channel senyap `gbv_darurat`.
 */
exports.sendGbvDaruratNotification = onDocumentCreated(
  {
    document: "gbv_protection_reports/{reportId}",
    database: FIRESTORE_DATABASE_ID,
    region: FUNCTIONS_REGION,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return null;

    const reportId = event.params.reportId;
    const report = snap.data() || {};
    const isMinor = report.isMinorUnder18 === true;
    const categoryText = [
      report.category,
      report.immediateSafetyAction,
      report.incidentSummary,
      report.caseStatus,
      // Fallback field legacy bila masih ada dokumen lama
      report.kategori,
      report.urgency,
      report.tingkatUrgensi,
      report.prioritas,
    ]
      .filter(Boolean)
      .join(" ")
      .toUpperCase();

    const isUrgentMatch =
      isMinor ||
      !categoryText ||
      categoryText.includes("DARURAT") ||
      categoryText.includes("URGENT") ||
      categoryText.includes("KRITIS") ||
      categoryText.includes("KEKERASAN") ||
      categoryText.includes("TPKS") ||
      categoryText.includes("GBV") ||
      categoryText.includes("ANCAMAN") ||
      categoryText.includes("SEGERA") ||
      categoryText.includes("EVAKUASI");

    if (!isUrgentMatch) {
      return null;
    }

    const db = getDb();
    const tokens = await queryActiveFcmTokens(db, (data) =>
      roleMatchesAny(data.officerRole, [
        "gbv",
        "perlindungan",
        "pppa",
        "kalaksa",
        "manajer",
        "superadmin",
      ])
    );

    const result = await sendMulticastAndPrune(tokens, {
      notification: {
        title: "Kasus GBV Darurat",
        body: "Laporan masuk — butuh respons ≤1 jam",
      },
      data: {
        type: "GBV_DARURAT",
        priority: "HIGH",
        deepLink: `sipagar://gbv/${reportId}`,
        incidentId: String(reportId),
      },
      android: {
        priority: "high",
        notification: {
          channelId: "gbv_darurat",
          // Channel senyap demi keamanan penyintas (tanpa suara)
          tag: `gbv_${reportId}`,
        },
      },
    });

    console.log("sendGbvDaruratNotification:", { reportId, ...result });
    return result;
  }
);

/**
 * 7. processFcmNotificationRequest — Memproses antrean notifikasi sisi klien (`fcm_notification_requests`),
 *    misalnya alert `CHECKLIST_FAILED` menuju Kalaksa + Manajer.
 */
exports.processFcmNotificationRequest = onDocumentCreated(
  {
    document: "fcm_notification_requests/{reqId}",
    database: FIRESTORE_DATABASE_ID,
    region: FUNCTIONS_REGION,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return null;

    const reqId = event.params.reqId;
    const req = snap.data() || {};
    const db = getDb();

    const targetRoles = Array.isArray(req.targetRoles) && req.targetRoles.length > 0
      ? req.targetRoles.map((r) => String(r).toLowerCase())
      : ["kalaksa", "manajer"];

    const tokens = await queryActiveFcmTokens(db, (data) =>
      roleMatchesAny(data.officerRole, targetRoles)
    );

    const type = String(req.type || "CHECKLIST_FAILED");
    const channelId = String(req.channelId || "checklist_failed");
    const result = await sendMulticastAndPrune(tokens, {
      notification: {
        title: String(req.title || "Checklist Kesiapan Gagal"),
        body: String(req.body || "Terdapat temuan gagal pada checklist kesiapan."),
      },
      data: {
        type,
        priority: String(req.priority || "NORMAL"),
        deepLink: String(req.deepLink || `sipagar://checklist/${req.shiftId || reqId}`),
        incidentId: String(req.shiftId || reqId),
      },
      android: {
        priority: String(req.priority || "NORMAL").toUpperCase() === "HIGH" ? "high" : "normal",
        notification: {
          channelId,
          sound: "default",
          tag: `req_${reqId}`,
        },
      },
    });

    await snap.ref.delete().catch(() => {});
    console.log("processFcmNotificationRequest:", { reqId, type, ...result });
    return result;
  }
);

/**
 * 8. sendTestFcmNotification — Endpoint HTTP untuk mengirim pesan uji FCM ke token tertentu
 *    (memerlukan header `Authorization: Bearer <Firebase ID Token>`).
 */
exports.sendTestFcmNotification = onRequest(
  { region: FUNCTIONS_REGION },
  async (req, res) => {
    try {
      if (req.method !== "POST") {
        return res.status(405).json({ ok: false, error: "Method Not Allowed" });
      }

      const authHeader = req.headers.authorization || "";
      const idToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
      if (!idToken) {
        return res.status(401).json({ ok: false, error: "Bearer ID token diperlukan." });
      }
      await admin.auth().verifyIdToken(idToken);

      const body = req.body || {};
      const fcmToken = String(body.fcmToken || "").trim();
      const type = String(body.type || "SOS").trim().toUpperCase();
      const title = String(body.title || "Test SOS").trim();
      const msgBody = String(body.body || "Test dari Console / Aplikasi").trim();

      if (!fcmToken) {
        return res.status(400).json({ ok: false, error: "Parameter fcmToken wajib diisi." });
      }

      const channelMap = {
        SOS: "sos_critical",
        LAPORAN_WARGA: "laporan_masuk",
        SLA_OVERDUE: "sla_overdue",
        PERINGATAN_DINI: "peringatan_dini",
        DELEGASI_AKTIF: "delegasi_aktif",
        SHIFT_REMINDER: "shift_reminder",
        CHECKLIST_FAILED: "checklist_failed",
        GBV_DARURAT: "gbv_darurat",
      };
      const channelId = channelMap[type] || "laporan_masuk";
      const isSilent = channelId === "gbv_darurat";
      const isHigh = ["SOS", "LAPORAN_WARGA", "SLA_OVERDUE", "PERINGATAN_DINI", "GBV_DARURAT"].includes(type);

      const androidNotif = {
        channelId,
        tag: `test_${type.toLowerCase()}`,
      };
      if (!isSilent) {
        androidNotif.sound = "default";
      }

      const messageId = await admin.messaging().send({
        token: fcmToken,
        notification: {
          title,
          body: msgBody,
        },
        data: {
          type,
          priority: isHigh ? "HIGH" : "NORMAL",
          deepLink: `sipagar://${type.toLowerCase()}/test`,
          incidentId: "TEST-001",
        },
        android: {
          priority: isHigh ? "high" : "normal",
          notification: androidNotif,
        },
      });

      return res.status(200).json({ ok: true, messageId, channelId, type });
    } catch (error) {
      console.error("sendTestFcmNotification error:", error);
      return res.status(500).json({ ok: false, error: error && error.message ? error.message : "Gagal mengirim test FCM." });
    }
  }
);
