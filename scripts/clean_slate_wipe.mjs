#!/usr/bin/env node
/**
 * SIPAGAR KITA — Standalone Admin Clean Slate Wipe Script (Pra-Launching 1 Januari 2027)
 *
 * KEAMANAN:
 * - JANGAN PERNAH menanam Service Account atau kredensial admin di dalam APK!
 * - Jalankan HANYA dari komputer admin/CI menggunakan Application Default Credentials
 *   atau variabel lingkungan `GOOGLE_APPLICATION_CREDENTIALS`.
 * - Default mode: DRY-RUN (hanya menampilkan hitungan, tidak menghapus apa pun).
 *   Tambahkan flag `--execute` untuk menjalankan penghapusan nyata setelah Backup & Write Freeze.
 *
 * TARGET:
 * - Firestore Database : ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961
 *   (Database `(default)` TIDAK PERNAH disentuh.)
 * - Firebase Storage   : jazzakallah.firebasestorage.app
 * - Supabase Storage   : opsional via env SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, SUPABASE_BUCKET
 *
 * Contoh penggunaan:
 *   export GOOGLE_APPLICATION_CREDENTIALS="/path/to/service-account.json"
 *   node scripts/clean_slate_wipe.mjs            # Dry-run
 *   node scripts/clean_slate_wipe.mjs --execute  # Eksekusi nyata
 */

import process from 'node:process';

const DATABASE_ID = 'ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961';
const STORAGE_BUCKET = 'jazzakallah.firebasestorage.app';
const BATCH_SIZE = 500;
const CLEAN_SLATE_EPOCH = 20270101;
const EXECUTE = process.argv.includes('--execute');

// 6 KOLEKSI WHITELIST — DILARANG KERAS DIHAPUS
const WHITELIST_COLLECTIONS = new Set([
  'officers',
  'officer_credentials',
  'app_settings',
  'ews_sensors',
  'bpbd_volunteers',
  'preparedness_education_messages',
]);

// Seluruh koleksi operasional non-whitelist yang dipindai dari source code & firestore.rules
const KNOWN_OPERATIONAL_COLLECTIONS = [
  'admin_access_audit_logs',
  'blocked_citizen_reporters',
  'citizen_disaster_reports',
  'community_drill_logs',
  'community_reports',
  'dapur_umum_logs',
  'database_backups',
  'databases',
  'destana_assessments',
  'device_heartbeats',
  'device_login_activities',
  'device_security_failures',
  'device_security_sessions',
  'dibi_export_audit_logs',
  'digital_signatures',
  'disability_aid_needs',
  'donations',
  'emergency_budget_expenses',
  'emergency_budget_plans',
  'emergency_status_cycle_logs',
  'eoffice_archives',
  'ews_reading_history',
  'external_bko_logs',
  'external_cluster_accounts',
  'external_cluster_tasks',
  'fcm_audit_logs',
  'fcm_notification_requests',
  'fcm_tokens',
  'field_doc_audit_logs',
  'field_doc_report_links',
  'field_documentations',
  'gbv_protection_reports',
  'huntap_relocation_units',
  'huntara_units',
  'incident_commands',
  'incoming_mails',
  'jitupasna_damage',
  'jitupasna_damage_records',
  'jitupasna_loss',
  'jitupasna_loss_records',
  'ksb_spab_units',
  'livelihood_assets',
  'livestock_feed_distributions',
  'livestock_shelters',
  'mesh_chat_messages',
  'missing_person_rfl_dvi_records',
  'network_pings',
  'officer_sessions',
  'outgoing_mails',
  'patient_referrals',
  'psychosocial_logs',
  'pusdalops_shifts',
  'r3p_program_items',
  'road_block_reports',
  'sar_search_grids',
  'scheduled_backup_logs',
  'shelter_health_dailys',
  'shelter_medicine_stock',
  'shift_audit_logs',
  'shift_checklists',
  'signature_requests',
  'sla_delegation_mandates',
  'sla_delegation_standby',
  'tactical_mesh_relay_packets',
  'trc_asset_logs',
  'trc_assets',
  'trc_mesh_messages',
  'users',
  'vulnerable_evac_priorities',
  'wash_posko_daily',
];

const STORAGE_PREFIXES = [
  'field_docs/',
  'dokumentasi/',
  'surat_laporan/',
  'arsip_eoffice/',
  'e_office_mails/',
];

async function initFirebaseAdmin() {
  const { initializeApp, applicationDefault } = await import('firebase-admin/app');
  const { getFirestore } = await import('firebase-admin/firestore');
  const { getStorage } = await import('firebase-admin/storage');

  const app = initializeApp({
    credential: applicationDefault(),
    storageBucket: STORAGE_BUCKET,
  });

  // WAJIB database bernama aktif — JANGAN pakai (default)
  const db = getFirestore(app, DATABASE_ID);
  const bucket = getStorage(app).bucket(STORAGE_BUCKET);
  return { db, bucket };
}

async function deleteDocumentRecursively(db, docRef) {
  const subCollections = await docRef.listCollections();
  for (const sub of subCollections) {
    await wipeCollectionRecursive(db, sub);
  }
  await docRef.delete();
}

async function wipeCollectionRecursive(db, colRef) {
  let deletedTotal = 0;
  while (true) {
    const snap = await colRef.limit(BATCH_SIZE).get();
    if (snap.empty) break;

    if (!EXECUTE) {
      return snap.size; // Dry-run sampling count
    }

    // Cek subkoleksi pada dokumen; jika ada, hapus rekursif terlebih dahulu
    const batch = db.batch();
    let batchCount = 0;
    for (const doc of snap.docs) {
      const subs = await doc.ref.listCollections();
      if (subs.length > 0) {
        for (const sub of subs) {
          await wipeCollectionRecursive(db, sub);
        }
        await doc.ref.delete();
        deletedTotal += 1;
      } else {
        batch.delete(doc.ref);
        batchCount += 1;
      }
    }
    if (batchCount > 0) {
      await batch.commit();
      deletedTotal += batchCount;
    }
  }
  return deletedTotal;
}

async function resetEmergencyModeAndEpoch(db) {
  const emergencyRef = db.collection('app_settings').doc('emergency_mode');
  const snap = await emergencyRef.get();
  const prevVersion = snap.exists ? Number(snap.get('version') || 0) : 0;

  const payload = {
    mode: 'kondusif',
    updatedAt: Date.now(),
    updatedBy: 'clean_slate_pra_launching_2027',
    updatedByName: 'Clean Slate Pra-Launching 1 Jan 2027',
    version: prevVersion + 1,
  };

  if (!EXECUTE) {
    console.log('[DRY-RUN] app_settings/emergency_mode akan direset ke mode="kondusif" (version -> %d)', payload.version);
    console.log('[DRY-RUN] app_settings/clean_slate_epoch akan disetel epoch=%d', CLEAN_SLATE_EPOCH);
    return;
  }

  // JANGAN hapus dokumen emergency_mode — setel kembali ke kondusif
  await emergencyRef.set(payload, { merge: false });
  console.log('[OK] app_settings/emergency_mode direset ke "kondusif" (v%d)', payload.version);

  await db.collection('app_settings').doc('clean_slate_epoch').set({
    epoch: CLEAN_SLATE_EPOCH,
    updatedAt: Date.now(),
    updatedBy: 'clean_slate_pra_launching_2027',
    reason: 'Clean Slate Pra-Launching 1 Januari 2027 BPBD Kab. Mukomuko',
  }, { merge: true });
  console.log('[OK] app_settings/clean_slate_epoch disetel ke %d', CLEAN_SLATE_EPOCH);
}

async function wipeFirebaseStorage(bucket) {
  console.log('\n=== FIREBASE STORAGE WIPE (%s) ===', STORAGE_BUCKET);
  for (const prefix of STORAGE_PREFIXES) {
    try {
      const [files] = await bucket.getFiles({ prefix });
      console.log('Prefix %s -> %d file', prefix, files.length);
      if (!EXECUTE) continue;
      for (const file of files) {
        try {
          await file.delete();
        } catch (err) {
          console.warn('  [SKIP] Gagal hapus %s: %s', file.name, err?.message || err);
        }
      }
    } catch (err) {
      console.warn('  [WARN] Gagal list prefix %s: %s', prefix, err?.message || err);
    }
  }
}

async function wipeSupabaseStorageOptional() {
  const url = process.env.SUPABASE_URL?.trim().replace(/\/+$/, '');
  const serviceKey = process.env.SUPABASE_SERVICE_ROLE_KEY?.trim();
  const bucketName = process.env.SUPABASE_BUCKET?.trim();

  if (!url || !serviceKey || !bucketName) {
    console.log('\n=== SUPABASE STORAGE ===');
    console.log('[SKIP] Env SUPABASE_URL / SUPABASE_SERVICE_ROLE_KEY / SUPABASE_BUCKET belum disetel.');
    return;
  }

  console.log('\n=== SUPABASE STORAGE WIPE (%s) ===', bucketName);
  const headers = {
    apikey: serviceKey,
    Authorization: `Bearer ${serviceKey}`,
    'Content-Type': 'application/json',
  };

  for (const prefix of STORAGE_PREFIXES.map((p) => p.replace(/\/+$/, ''))) {
    try {
      const listResp = await fetch(`${url}/storage/v1/object/list/${bucketName}`, {
        method: 'POST',
        headers,
        body: JSON.stringify({ prefix, limit: 1000, offset: 0 }),
      });
      if (!listResp.ok) {
        console.warn('  [WARN] List Supabase %s HTTP %d', prefix, listResp.status);
        continue;
      }
      const items = await listResp.json();
      const paths = (items || [])
        .filter((it) => it && it.name && it.id)
        .map((it) => `${prefix}/${it.name}`);
      console.log('Supabase prefix %s -> %d file', prefix, paths.length);
      if (!EXECUTE || paths.length === 0) continue;

      const delResp = await fetch(`${url}/storage/v1/object/${bucketName}`, {
        method: 'DELETE',
        headers,
        body: JSON.stringify({ prefixes: paths }),
      });
      if (!delResp.ok) {
        console.warn('  [WARN] Delete Supabase %s HTTP %d', prefix, delResp.status);
      }
    } catch (err) {
      console.warn('  [WARN] Supabase error %s: %s', prefix, err?.message || err);
    }
  }
}

async function main() {
  console.log('==========================================================');
  console.log('SIPAGAR KITA Clean Slate Wipe | Mode: %s', EXECUTE ? 'EXECUTE' : 'DRY-RUN');
  console.log('Target Firestore DB : %s', DATABASE_ID);
  console.log('Database (default)  : TIDAK DISENTUH');
  console.log('Whitelist KEEP (6)  : %s', [...WHITELIST_COLLECTIONS].join(', '));
  console.log('==========================================================\n');

  const { db, bucket } = await initFirebaseAdmin();

  // Gabungkan daftar koleksi statis dari source code + auto-discover root collections server
  const discovered = (await db.listCollections()).map((c) => c.id);
  const allTargets = new Set([...KNOWN_OPERATIONAL_COLLECTIONS, ...discovered]);

  for (const keepCol of WHITELIST_COLLECTIONS) {
    allTargets.delete(keepCol);
  }

  console.log('=== FIRESTORE NON-WHITELIST WIPE (%d koleksi) ===', allTargets.size);
  for (const colName of [...allTargets].sort()) {
    const colRef = db.collection(colName);
    const count = await wipeCollectionRecursive(db, colRef);
    if (count > 0) {
      console.log('  [%s] %s -> %d dokumen', EXECUTE ? 'WIPED' : 'WOULD_WIPE', colName, count);
    }
  }

  // Verifikasi pasca-wipe: semua non-whitelist wajib 0
  if (EXECUTE) {
    console.log('\n=== VERIFIKASI PASCA-WIPE ===');
    for (const colName of [...allTargets].sort()) {
      const check = await db.collection(colName).limit(1).get();
      if (!check.empty) {
        console.error('  [ERROR] Koleksi %s belum 0!', colName);
        process.exitCode = 1;
      }
    }
    for (const keepCol of WHITELIST_COLLECTIONS) {
      const check = await db.collection(keepCol).limit(1).get();
      console.log('  [KEEP] %s -> ada data: %s', keepCol, !check.empty);
    }
  }

  await resetEmergencyModeAndEpoch(db);
  await wipeFirebaseStorage(bucket);
  await wipeSupabaseStorageOptional();

  console.log('\nSelesai. Mode: %s', EXECUTE ? 'EXECUTE' : 'DRY-RUN');
}

main().catch((err) => {
  console.error('Clean Slate Wipe GAGAL:', err);
  process.exit(1);
});
