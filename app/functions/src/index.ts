import * as functions from "firebase-functions";
import * as admin from "firebase-admin";

admin.initializeApp();
const firestore = admin.firestore();
const storage = admin.storage();

/**
 * Scheduled Cloud Function: Automated Weekly/Monthly Firestore Export to Cloud Storage.
 * Runs every Sunday at 02:00 AM WIB (UTC+7).
 */
export const scheduledFirestoreBackup = functions.pubsub
  .schedule("0 2 * * 0")
  .timeZone("Asia/Jakarta")
  .onRun(async (context) => {
    const bucketName = process.env.BACKUP_BUCKET_NAME || "gs://sipagar-kita-backups.appspot.com";
    const timestamp = new Date().toISOString().replace(/[:.]/g, "-");
    const outputUri = `${bucketName}/firestore-backups/${timestamp}`;

    const client = new admin.firestore.v1.FirestoreAdminClient();
    const databaseName = client.databasePath(
      admin.instance().options.projectId || "sipagar-kita-mukomuko",
      "(default)"
    );

    try {
      console.log(`Starting scheduled Firestore export to ${outputUri}...`);
      const [response] = await client.exportDocuments({
        name: databaseName,
        outputUriPrefix: outputUri,
        collectionIds: [
          "donations",
          "rehab_progress",
          "opd_tasks",
          "citizen_disaster_reports",
          "shelter_health_daily",
          "trc_assets",
          "public_transparency_summaries"
        ],
      });
      console.log(`Firestore backup successfully initiated. Operation: ${response.name}`);
      return null;
    } catch (error) {
      console.error("Error executing scheduled Firestore backup:", error);
      throw error;
    }
  });

/**
 * Scheduled Cloud Function: Optional data archiving / cleanup for audit/temporary logs older than 1 year.
 * Runs on the 1st day of every month at 03:00 AM WIB.
 */
export const scheduledDataRetentionCleanup = functions.pubsub
  .schedule("0 3 1 * *")
  .timeZone("Asia/Jakarta")
  .onRun(async (context) => {
    const oneYearAgoMillis = Date.now() - 365L * 24L * 60L * 60L * 1000L;
    const batch = firestore.batch();

    try {
      const oldLogs = await firestore
        .collection("trc_asset_logs")
        .where("timestamp", "<", oneYearAgoMillis)
        .limit(500)
        .get();

      if (oldLogs.empty) {
        console.log("No old logs found for retention cleanup.");
        return null;
      }

      oldLogs.docs.forEach((doc) => {
        batch.delete(doc.ref);
      });

      await batch.commit();
      console.log(`Successfully cleaned up ${oldLogs.size} old log documents (>1 year).`);
      return null;
    } catch (error) {
      console.error("Error during data retention cleanup:", error);
      throw error;
    }
  });
