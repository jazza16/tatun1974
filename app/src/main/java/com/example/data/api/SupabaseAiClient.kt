package com.example.data.api

import android.util.Log
import com.example.BuildConfig
import com.example.data.fcm.SupabaseFcmPushClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.Locale

data class WaCorrectionItem(
    val from: String,
    val to: String
)

data class WaExtractedLocation(
    val district: String,
    val village: String,
    val impact: String
)

data class WaExtractedCasualties(
    val dead: Int? = null,
    val injured: Int? = null,
    val missing: Int? = null
)

data class WaExtractedIncidentReport(
    val incidentType: String,
    val draftTitle: String,
    val districts: List<String> = emptyList(),
    val locations: List<WaExtractedLocation> = emptyList(),
    val chronology: String = "",
    val casualties: WaExtractedCasualties = WaExtractedCasualties(),
    val impactSummary: String = "",
    val urgentNeeds: String = "",
    val efforts: List<String> = emptyList(),
    val currentCondition: String = "",
    val bpbdActivities: List<String> = emptyList(),
    val assignedTeams: List<String> = emptyList(),
    val sources: List<String> = emptyList()
)

data class EkstrakLaporanWaResult(
    val reportType: String,
    val title: String,
    val reportDateTime: String?,
    val reports: List<WaExtractedIncidentReport>,
    val corrections: List<WaCorrectionItem>,
    val warnings: List<String>,
    val uncertainFields: List<String>,
    val normalizedSummary: String,
    val provider: String,
    val model: String,
    val rawOutputJson: String
)

/**
 * Klien HTTP additive untuk memanggil Supabase Edge Function `ai-proxy`
 * dengan task `ekstrak_laporan_bencana_wa`.
 *
 * ATURAN KEAMANAN:
 * - Menggunakan `HttpURLConnection` + `org.json` bawaan Android tanpa dependency Gradle baru.
 * - Timeout 15 detik koneksi / 30 detik baca, selalu di `Dispatchers.IO`.
 * - Log tag `"SupabaseAi"` TIDAK pernah mencatat input mentah, token, maupun secret.
 */
object SupabaseAiClient {

    private const val TAG = "SupabaseAi"
    private const val TASK_EKSTRAK_WA = "ekstrak_laporan_bencana_wa"
    private const val HEADER_SECRET = "x-sipagar-secret"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val MAX_INPUT_CHARS = 12_000

    suspend fun ekstrakLaporanBencanaWa(
        input: String,
        supabaseUrlOverride: String? = null,
        edgeSecretOverride: String? = null
    ): Result<EkstrakLaporanWaResult> = withContext(Dispatchers.IO) {
        val cleanInput = input.trim().take(MAX_INPUT_CHARS)
        if (cleanInput.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Teks laporan WA kosong."))
        }

        val cleanSecret = (edgeSecretOverride ?: BuildConfig.EDGE_FCM_SECRET)
            .trim()
            .trim('"', '\'')
        if (!SupabaseFcmPushClient.isSecretConfigured(cleanSecret)) {
            Log.w(TAG, "Permintaan ai-proxy dibatalkan: secret backend belum dikonfigurasi.")
            return@withContext Result.failure(
                IllegalStateException("EDGE_FCM_SECRET belum diatur di Secrets panel AI Studio.")
            )
        }

        val cleanUrl = (supabaseUrlOverride ?: SupabaseClient.getEffectiveSupabaseUrl())
            .trim()
            .trim('"', '\'')
            .trimEnd('/')
        if (!SupabaseFcmPushClient.isSupabaseUrlValid(cleanUrl)) {
            Log.w(TAG, "Permintaan ai-proxy dibatalkan: SUPABASE_URL belum valid.")
            return@withContext Result.failure(
                IllegalStateException("SUPABASE_URL belum diatur atau tidak valid.")
            )
        }

        val endpoint = "$cleanUrl/functions/v1/ai-proxy"
        val payload = JSONObject().apply {
            put("task", TASK_EKSTRAK_WA)
            put("input", cleanInput)
        }

        var conn: HttpURLConnection? = null
        try {
            val url = URL(endpoint)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doInput = true
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty(HEADER_SECRET, cleanSecret)
            }

            conn.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bodyResp = stream?.let { inputStream ->
                BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()

            if (code !in 200..299) {
                Log.w(TAG, "ai-proxy mengembalikan HTTP $code untuk task=$TASK_EKSTRAK_WA.")
                return@withContext Result.failure(
                    IllegalStateException("ai-proxy gagal (HTTP $code).")
                )
            }

            val parsed = parseProxyEnvelope(bodyResp)
            Log.i(
                TAG,
                "ai-proxy HTTP $code task=$TASK_EKSTRAK_WA provider=${parsed.provider} reports=${parsed.reports.size}"
            )
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Log.w(TAG, "ai-proxy timeout pada task=$TASK_EKSTRAK_WA.")
            Result.failure(IllegalStateException("Koneksi ai-proxy timeout (15s/30s).", e))
        } catch (e: UnknownHostException) {
            Log.w(TAG, "ai-proxy gagal menghubungi host Supabase.")
            Result.failure(IllegalStateException("Server Supabase tidak dapat dijangkau (offline/DNS).", e))
        } catch (e: Exception) {
            Log.w(TAG, "ai-proxy gagal: ${e.javaClass.simpleName}")
            Result.failure(IllegalStateException(e.message ?: e.javaClass.simpleName, e))
        } finally {
            conn?.disconnect()
        }
    }

    internal fun parseProxyEnvelope(rawBody: String): EkstrakLaporanWaResult {
        val root = JSONObject(rawBody)
        if (!root.optBoolean("ok", true)) {
            val err = root.optString("error").ifBlank { "Respons ok=false dari ai-proxy." }
            throw IllegalStateException(err)
        }
        val provider = root.optString("provider", "gemini")
        val model = root.optString("model", "")
        val outputObj = when (val rawOutput = root.opt("output")) {
            is JSONObject -> rawOutput
            is String -> {
                val stripped = stripCodeFences(rawOutput)
                JSONObject(stripped)
            }
            else -> throw IllegalStateException("Field output kosong atau tidak valid dari ai-proxy.")
        }

        val reportType = outputObj.optString("reportType", "LAPORAN_KEJADIAN_BENCANA_RESMI")
        val title = outputObj.optString("title", "Laporan Kejadian Bencana Resmi")
        val reportDateTime = outputObj.optString("reportDateTime").trim().takeIf {
            it.isNotEmpty() && !it.equals("null", ignoreCase = true)
        }

        val corrections = parseCorrections(outputObj.optJSONArray("corrections"))
        val warnings = parseStringList(outputObj.optJSONArray("warnings"))
        val uncertainFields = parseStringList(outputObj.optJSONArray("uncertainFields"))
        val normalizedSummary = outputObj.optString("normalizedSummary", "").trim()

        val reportsArray = outputObj.optJSONArray("reports") ?: JSONArray()
        val parsedReports = ArrayList<WaExtractedIncidentReport>(reportsArray.length())
        for (i in 0 until reportsArray.length()) {
            val itemObj = reportsArray.optJSONObject(i) ?: continue
            parsedReports.add(parseIncidentReportItem(itemObj, i, reportsArray.length()))
        }
        if (parsedReports.isEmpty()) {
            throw IllegalStateException("ai-proxy mengembalikan reports[] kosong.")
        }

        return EkstrakLaporanWaResult(
            reportType = reportType,
            title = title,
            reportDateTime = reportDateTime,
            reports = parsedReports,
            corrections = corrections,
            warnings = warnings,
            uncertainFields = uncertainFields,
            normalizedSummary = normalizedSummary,
            provider = provider,
            model = model,
            rawOutputJson = outputObj.toString()
        )
    }

    /**
     * Membangun JSON terstandar untuk satu item `reports[]` sehingga dapat disimpan di kolom
     * `parsedJson` pada Room entity `ai_report_drafts` dan dipratinjau mandiri.
     */
    fun buildSingleDraftEnvelopeJson(
        envelope: EkstrakLaporanWaResult,
        reportIndex: Int
    ): String {
        val report = envelope.reports[reportIndex]
        val fullOutput = runCatching { JSONObject(envelope.rawOutputJson) }.getOrElse { JSONObject() }
        val allReports = fullOutput.optJSONArray("reports")
        val singleItemObj = allReports?.optJSONObject(reportIndex) ?: reportToJson(report)

        return JSONObject().apply {
            put("reportType", envelope.reportType)
            put("title", envelope.title)
            put("draftTitle", report.draftTitle)
            put("reportDateTime", envelope.reportDateTime ?: JSONObject.NULL)
            put("report", singleItemObj)
            put("corrections", JSONArray().apply {
                envelope.corrections.forEach { corr ->
                    put(JSONObject().apply {
                        put("from", corr.from)
                        put("to", corr.to)
                    })
                }
            })
            put("warnings", JSONArray(envelope.warnings))
            put("uncertainFields", JSONArray(envelope.uncertainFields))
            put("normalizedSummary", envelope.normalizedSummary)
            put("provider", envelope.provider)
            put("model", envelope.model)
        }.toString()
    }

    /**
     * Mem-parsing `parsedJson` milik satu baris `ai_report_drafts` kembali ke model terstruktur
     * untuk ditampilkan pada Layar Preview Jarvis.
     */
    fun parseStoredDraftEnvelope(parsedJson: String): EkstrakLaporanWaResult? {
        if (parsedJson.isBlank()) return null
        return runCatching {
            val obj = JSONObject(parsedJson)
            val singleObj = obj.optJSONObject("report")
                ?: obj.optJSONArray("reports")?.optJSONObject(0)
                ?: return@runCatching null
            val item = parseIncidentReportItem(singleObj, 0, 1).let { base ->
                val explicitDraftTitle = obj.optString("draftTitle").trim()
                if (explicitDraftTitle.isNotBlank()) base.copy(draftTitle = explicitDraftTitle) else base
            }
            EkstrakLaporanWaResult(
                reportType = obj.optString("reportType", "LAPORAN_KEJADIAN_BENCANA_RESMI"),
                title = obj.optString("title", item.draftTitle),
                reportDateTime = obj.optString("reportDateTime").trim().takeIf {
                    it.isNotEmpty() && !it.equals("null", ignoreCase = true)
                },
                reports = listOf(item),
                corrections = parseCorrections(obj.optJSONArray("corrections")),
                warnings = parseStringList(obj.optJSONArray("warnings")),
                uncertainFields = parseStringList(obj.optJSONArray("uncertainFields")),
                normalizedSummary = obj.optString("normalizedSummary", ""),
                provider = obj.optString("provider", "gemini"),
                model = obj.optString("model", ""),
                rawOutputJson = parsedJson
            )
        }.getOrNull()
    }

    fun reportToJson(item: WaExtractedIncidentReport): JSONObject = JSONObject().apply {
        put("incidentType", item.incidentType)
        put("draftTitle", item.draftTitle)
        put("districts", JSONArray(item.districts))
        put("locations", JSONArray().apply {
            item.locations.forEach { loc ->
                put(JSONObject().apply {
                    put("district", loc.district)
                    put("village", loc.village)
                    put("impact", loc.impact)
                })
            }
        })
        put("chronology", item.chronology)
        put("casualties", JSONObject().apply {
            put("dead", item.casualties.dead ?: JSONObject.NULL)
            put("injured", item.casualties.injured ?: JSONObject.NULL)
            put("missing", item.casualties.missing ?: JSONObject.NULL)
        })
        put("impactSummary", item.impactSummary)
        put("urgentNeeds", item.urgentNeeds)
        put("efforts", JSONArray(item.efforts))
        put("currentCondition", item.currentCondition)
        put("bpbdActivities", JSONArray(item.bpbdActivities))
        put("assignedTeams", JSONArray(item.assignedTeams))
        put("sources", JSONArray(item.sources))
    }

    private fun parseIncidentReportItem(
        obj: JSONObject,
        index: Int,
        totalCount: Int
    ): WaExtractedIncidentReport {
        val incidentType = optCleanString(obj, "incidentType").ifBlank { "Kejadian Bencana" }
        val districts = parseStringList(obj.optJSONArray("districts"))
        val locArr = obj.optJSONArray("locations") ?: JSONArray()
        val locations = ArrayList<WaExtractedLocation>(locArr.length())
        for (j in 0 until locArr.length()) {
            val lObj = locArr.optJSONObject(j) ?: continue
            locations.add(
                WaExtractedLocation(
                    district = optCleanString(lObj, "district"),
                    village = optCleanString(lObj, "village"),
                    impact = optCleanString(lObj, "impact")
                )
            )
        }
        val casObj = obj.optJSONObject("casualties")
        val casualties = WaExtractedCasualties(
            dead = optNullableInt(casObj, "dead"),
            injured = optNullableInt(casObj, "injured"),
            missing = optNullableInt(casObj, "missing")
        )
        val chronology = optCleanString(obj, "chronology")
        val impactSummary = optCleanString(obj, "impactSummary")
        val urgentNeeds = optCleanString(obj, "urgentNeeds")
        val efforts = parseStringList(obj.optJSONArray("efforts"))
        val currentCondition = optCleanString(obj, "currentCondition")
        val bpbdActivities = parseStringList(obj.optJSONArray("bpbdActivities"))
        val assignedTeams = parseStringList(obj.optJSONArray("assignedTeams"))
        val sources = parseStringList(obj.optJSONArray("sources"))

        val explicitDraftTitle = optCleanString(obj, "draftTitle")
        val resolvedTitle = explicitDraftTitle.ifBlank {
            buildDraftTitleForReport(
                incidentType = incidentType,
                districtsCount = districts.size,
                locationsCount = locations.size,
                totalCount = totalCount,
                index = index
            )
        }

        return WaExtractedIncidentReport(
            incidentType = incidentType,
            draftTitle = resolvedTitle,
            districts = districts,
            locations = locations,
            chronology = chronology,
            casualties = casualties,
            impactSummary = impactSummary,
            urgentNeeds = urgentNeeds,
            efforts = efforts,
            currentCondition = currentCondition,
            bpbdActivities = bpbdActivities,
            assignedTeams = assignedTeams,
            sources = sources
        )
    }

    internal fun buildDraftTitleForReport(
        incidentType: String,
        districtsCount: Int,
        locationsCount: Int,
        totalCount: Int,
        index: Int
    ): String {
        val cleanType = incidentType.trim().ifBlank { "Kejadian #${index + 1}" }
        val lower = cleanType.lowercase(Locale.ROOT)
        return when {
            lower.contains("banjir") && (districtsCount > 1 || locationsCount > 1 || lower.contains("agregat")) ->
                "Laporan Banjir (Agregat)"
            lower.contains("perahu") || lower.contains("kapal") ->
                "Laporan Perahu Karam"
            cleanType.startsWith("Laporan ", ignoreCase = true) -> cleanType
            totalCount > 1 -> "Laporan $cleanType"
            else -> "Laporan $cleanType"
        }
    }

    private fun parseCorrections(arr: JSONArray?): List<WaCorrectionItem> {
        if (arr == null) return emptyList()
        val out = ArrayList<WaCorrectionItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val from = optCleanString(o, "from")
            val to = optCleanString(o, "to")
            if (from.isNotBlank() && to.isNotBlank()) {
                out.add(WaCorrectionItem(from = from, to = to))
            }
        }
        return out
    }

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val value = arr.optString(i).trim()
            if (value.isNotBlank() && !value.equals("null", ignoreCase = true)) {
                out.add(value)
            }
        }
        return out
    }

    private fun optCleanString(obj: JSONObject?, key: String): String {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return ""
        val raw = obj.optString(key, "").trim()
        return if (raw.equals("null", ignoreCase = true)) "" else raw
    }

    private fun optNullableInt(obj: JSONObject?, key: String): Int? {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null
        val anyVal = obj.opt(key) ?: return null
        return when (anyVal) {
            is Number -> anyVal.toInt()
            is String -> anyVal.trim().toIntOrNull()
            else -> null
        }
    }

    private fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }
}
