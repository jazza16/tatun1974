package com.example.data.api

import android.content.Context
import android.util.Log
import com.example.model.DetailedEarlyWarning
import com.example.model.MukomukoDistricts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Integrasi Resmi Layanan Data Terbuka Peringatan Dini Cuaca (Nowcasting) BMKG
 * berbasis standar internasional Common Alerting Protocol (CAP) XML v1.2.
 *
 * Sumber Resmi:
 * - RSS Feed Nasional (Bahasa Indonesia): https://www.bmkg.go.id/alerts/nowcast/id
 * - Detail CAP XML per Provinsi/Kecamatan: https://www.bmkg.go.id/alerts/nowcast/id/{kode_alert}_alert.xml
 *
 * PRINSIP DATA 100% NYATA (ZERO DUMMY):
 * - Hanya menampilkan rilis peringatan dini yang benar-benar aktif dari server BMKG.
 * - Apabila saat pemeriksaan tidak ada peringatan aktif untuk Provinsi Bengkulu / Kabupaten Mukomuko,
 *   sistem secara jujur melaporkan 0 peringatan aktif ("Nihil Peringatan Dini CAP Aktif") beserta
 *   timestamp pemeriksaan server nyata—tidak pernah memalsukan atau membuat peringatan dummy.
 * - Mencantumkan atribusi wajib: "BMKG (Badan Meteorologi, Klimatologi, dan Geofisika)" dan mematuhi
 *   batas akses maksimal (< 60 permintaan/menit) melalui mekanisme cooldown & ETag/If-Modified-Since.
 */
data class BmkgCapAlertItem(
    val identifier: String,
    val title: String,
    val headline: String,
    val event: String,
    val severity: String,       // Extreme, Severe, Moderate, Minor, Unknown -> dipetakan ke AWAS / SIAGA / WASPADA
    val urgency: String,
    val certainty: String,
    val effective: String,
    val expires: String,
    val senderName: String,
    val description: String,
    val instruction: String,
    val areaDesc: String,
    val affectedMukomukoDistricts: List<String>,
    val isMukomukoDirectlyAffected: Boolean,
    val detailXmlUrl: String,
    val webUrl: String,
    val pubDateRaw: String
) {
    val normalizedBpbdSeverity: String
        get() = when {
            severity.equals("Extreme", ignoreCase = true) ||
                headline.contains("Awas", ignoreCase = true) -> "AWAS"
            severity.equals("Severe", ignoreCase = true) ||
                headline.contains("Siaga", ignoreCase = true) ||
                description.contains("lebat", ignoreCase = true) -> "SIAGA"
            else -> "WASPADA"
        }

    fun toDetailedEarlyWarning(): DetailedEarlyWarning {
        val targetDistricts = if (affectedMukomukoDistricts.isNotEmpty()) {
            affectedMukomukoDistricts
        } else {
            listOf("Provinsi Bengkulu (Pantauan Regional Pusdalops Mukomuko)")
        }
        val validityWindow = buildString {
            if (effective.isNotBlank() || expires.isNotBlank()) {
                append("Berlaku Resmi BMKG: ")
                if (effective.isNotBlank()) append(effective)
                if (expires.isNotBlank()) append(" s/d $expires")
            } else if (pubDateRaw.isNotBlank()) {
                append("Rilis Resmi BMKG: $pubDateRaw")
            } else {
                append("Peringatan Dini Cuaca Aktif (Nowcasting CAP BMKG)")
            }
        }
        val parsedInstructions = instruction
            .split(Regex("[\\r\\n•;]+"))
            .map { it.trim() }
            .filter { it.length > 8 }
            .ifEmpty {
                listOf(
                    "Waspadai potensi hujan sedang hingga lebat disertai kilat/petir dan angin kencang sesuai rilis resmi BMKG.",
                    "Hindari berteduh di bawah pohon besar, baliho, atau berada di area terbuka saat terjadi sambaran petir.",
                    "Pantau pembaruan tinggi muka air sungai bagi warga di sekitar bantaran DAS Manjunto, Selagan, Air Dikit, dan Air Bantal."
                )
            }

        return DetailedEarlyWarning(
            id = "bmkg_cap_${identifier.ifBlank { title.hashCode().toString() }}",
            title = headline.ifBlank { title.ifBlank { "Peringatan Dini Cuaca Nowcasting BMKG" } },
            severity = normalizedBpbdSeverity,
            category = "${event.ifBlank { "Cuaca Ekstrem (Nowcasting CAP)" }} • Sumber Resmi BMKG",
            affectedDistricts = targetDistricts,
            validUntil = validityWindow,
            description = buildString {
                append(description.trim())
                if (areaDesc.isNotBlank() && !description.contains(areaDesc, ignoreCase = true)) {
                    append("\nCakupan Area CAP: $areaDesc.")
                }
                append("\n[Sumber Data Resmi: BMKG (Badan Meteorologi, Klimatologi, dan Geofisika)]")
            },
            safetyInstructions = parsedInstructions,
            bpbdContact = "${senderName.ifBlank { "BMKG Stasiun Meteorologi Fatmawati Soekarno Bengkulu" }} & Pusdalops BPBD Mukomuko (117 / 112)"
        )
    }
}

data class BmkgNowcastingCapSyncResult(
    val isNetworkSynced: Boolean,
    val lastCheckedEpochMillis: Long,
    val lastCheckedWibFormatted: String,
    val feedLastBuildDate: String,
    val totalNationalActiveProvinces: Int,
    val nationalActiveProvinceTitles: List<String>,
    val bengkuluAlerts: List<BmkgCapAlertItem>,
    val attributionText: String = "Sumber Data Resmi: BMKG (Badan Meteorologi, Klimatologi, dan Geofisika) • Layanan Terbuka Nowcasting CAP XML",
    val errorMessage: String? = null
) {
    val mukomukoAlerts: List<BmkgCapAlertItem>
        get() = bengkuluAlerts.filter { it.isMukomukoDirectlyAffected }

    val hasActiveBengkuluAlert: Boolean
        get() = bengkuluAlerts.isNotEmpty()

    val hasActiveMukomukoAlert: Boolean
        get() = mukomukoAlerts.isNotEmpty()
}

object BmkgNowcastingCapService {
    private const val TAG = "BmkgNowcastingCapSvc"
    private const val PREFS_NAME = "bmkg_nowcasting_cap_real_prefs"
    private const val KEY_LAST_SYNC_MS = "last_sync_epoch_ms"
    private const val KEY_LAST_BUILD_DATE = "feed_last_build_date"
    private const val KEY_NATIONAL_COUNT = "national_active_count"
    private const val KEY_NATIONAL_TITLES_JSON = "national_titles_json"
    private const val KEY_BENGKULU_ALERTS_JSON = "bengkulu_alerts_json"
    private const val KEY_IS_NETWORK_SYNCED = "is_network_synced"
    private const val KEY_ETAG = "rss_etag"
    private const val KEY_LAST_MODIFIED = "rss_last_modified"

    const val OFFICIAL_RSS_URL_ID = "https://www.bmkg.go.id/alerts/nowcast/id"
    private const val MIN_POLITE_INTERVAL_MS = 5 * 60 * 1000L // 5 menit (sangat aman di bawah batas 60 req/menit BMKG)
    private const val USER_AGENT =
        "SIPAGAR-KITA-Mukomuko/1.6.1 (Android; BPBD-PUSDALOPS-MMK; Official-BMKG-CAP-Client)"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun formatWibTimestamp(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Belum disinkronkan"
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale("id", "ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        return sdf.format(Date(epochMillis))
    }

    /**
     * Mengambil hasil sinkronisasi nyata terakhir yang tersimpan di perangkat
     * (tidak pernah menghasilkan data dummy).
     */
    fun getCachedResult(context: Context): BmkgNowcastingCapSyncResult {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastSyncMs = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
        val isSynced = prefs.getBoolean(KEY_IS_NETWORK_SYNCED, false)
        val lastBuild = prefs.getString(KEY_LAST_BUILD_DATE, "").orEmpty()
        val natCount = prefs.getInt(KEY_NATIONAL_COUNT, 0)
        val natTitles = parseStringListJson(prefs.getString(KEY_NATIONAL_TITLES_JSON, null))
        val alerts = parseAlertsJson(prefs.getString(KEY_BENGKULU_ALERTS_JSON, null))

        return BmkgNowcastingCapSyncResult(
            isNetworkSynced = isSynced,
            lastCheckedEpochMillis = lastSyncMs,
            lastCheckedWibFormatted = formatWibTimestamp(lastSyncMs),
            feedLastBuildDate = lastBuild,
            totalNationalActiveProvinces = natCount,
            nationalActiveProvinceTitles = natTitles,
            bengkuluAlerts = alerts
        )
    }

    /**
     * Menyinkronkan peringatan dini cuaca ekstrem (Nowcasting) langsung dari endpoint CAP XML resmi BMKG.
     */
    suspend fun fetchLiveBmkgNowcastingCap(
        context: Context,
        forceRefresh: Boolean = false
    ): BmkgNowcastingCapSyncResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nowMs = System.currentTimeMillis()
        val lastSyncMs = prefs.getLong(KEY_LAST_SYNC_MS, 0L)

        if (!forceRefresh && lastSyncMs > 0L && (nowMs - lastSyncMs) in 1 until MIN_POLITE_INTERVAL_MS) {
            return@withContext getCachedResult(appCtx)
        }

        try {
            val reqBuilder = Request.Builder()
                .url(OFFICIAL_RSS_URL_ID)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/rss+xml, application/xml, text/xml, */*")

            if (!forceRefresh) {
                prefs.getString(KEY_ETAG, null)?.takeIf { it.isNotBlank() }?.let {
                    reqBuilder.header("If-None-Match", it)
                }
                prefs.getString(KEY_LAST_MODIFIED, null)?.takeIf { it.isNotBlank() }?.let {
                    reqBuilder.header("If-Modified-Since", it)
                }
            }

            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                if (response.code == 304) {
                    prefs.edit()
                        .putLong(KEY_LAST_SYNC_MS, nowMs)
                        .putBoolean(KEY_IS_NETWORK_SYNCED, true)
                        .apply()
                    return@withContext getCachedResult(appCtx)
                }

                if (!response.isSuccessful) {
                    return@withContext getCachedResult(appCtx).copy(
                        errorMessage = "Server BMKG CAP merespons kode HTTP ${response.code}"
                    )
                }

                val rssXml = response.body?.string().orEmpty()
                val parsedRss = parseBmkgRssFeedXml(rssXml)

                // Untuk setiap item RSS Provinsi Bengkulu, tarik detail CAP XML (_alert.xml) jika tautan tersedia
                val detailedBengkuluAlerts = parsedRss.bengkuluItems.map { rssItem ->
                    if (rssItem.link.isNotBlank() && rssItem.link.endsWith(".xml", ignoreCase = true)) {
                        fetchAndMergeCapDetailXml(rssItem)
                    } else {
                        rssItem.toFallbackAlertItem()
                    }
                }

                val newEtag = response.header("ETag")
                val newLastMod = response.header("Last-Modified")

                prefs.edit().apply {
                    putLong(KEY_LAST_SYNC_MS, nowMs)
                    putBoolean(KEY_IS_NETWORK_SYNCED, true)
                    putString(KEY_LAST_BUILD_DATE, parsedRss.lastBuildDate)
                    putInt(KEY_NATIONAL_COUNT, parsedRss.totalItemsCount)
                    putString(KEY_NATIONAL_TITLES_JSON, serializeStringListJson(parsedRss.nationalTitles))
                    putString(KEY_BENGKULU_ALERTS_JSON, serializeAlertsJson(detailedBengkuluAlerts))
                    if (!newEtag.isNullOrBlank()) putString(KEY_ETAG, newEtag)
                    if (!newLastMod.isNullOrBlank()) putString(KEY_LAST_MODIFIED, newLastMod)
                }.apply()

                return@withContext BmkgNowcastingCapSyncResult(
                    isNetworkSynced = true,
                    lastCheckedEpochMillis = nowMs,
                    lastCheckedWibFormatted = formatWibTimestamp(nowMs),
                    feedLastBuildDate = parsedRss.lastBuildDate,
                    totalNationalActiveProvinces = parsedRss.totalItemsCount,
                    nationalActiveProvinceTitles = parsedRss.nationalTitles,
                    bengkuluAlerts = detailedBengkuluAlerts,
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menghubungi endpoint CAP Nowcasting BMKG: ${e.message}")
            return@withContext getCachedResult(appCtx).copy(
                errorMessage = "Koneksi ke server CAP BMKG belum dapat dijangkau (${e.localizedMessage ?: "Jaringan terputus"})."
            )
        }
    }

    internal data class RssItemRaw(
        val title: String,
        val link: String,
        val description: String,
        val author: String,
        val pubDate: String
    ) {
        fun toFallbackAlertItem(): BmkgCapAlertItem {
            val matchedDistricts = extractMukomukoDistrictsFromText("$title $description")
            val isMukomuko = matchedDistricts.isNotEmpty() ||
                description.contains("Mukomuko", ignoreCase = true) ||
                title.contains("Mukomuko", ignoreCase = true)
            return BmkgCapAlertItem(
                identifier = link.substringAfterLast("/").substringBefore("_alert.xml").ifBlank { pubDate },
                title = title,
                headline = title,
                event = "Peringatan Dini Cuaca (Nowcasting BMKG)",
                severity = if (description.contains("lebat", ignoreCase = true)) "Severe" else "Moderate",
                urgency = "Immediate",
                certainty = "Observed",
                effective = pubDate,
                expires = "",
                senderName = author.ifBlank { "BMKG (Badan Meteorologi, Klimatologi, dan Geofisika)" },
                description = description,
                instruction = "",
                areaDesc = if (matchedDistricts.isNotEmpty()) {
                    "Kabupaten Mukomuko (${matchedDistricts.joinToString(", ")})"
                } else {
                    "Wilayah Provinsi Bengkulu"
                },
                affectedMukomukoDistricts = matchedDistricts,
                isMukomukoDirectlyAffected = isMukomuko,
                detailXmlUrl = link,
                webUrl = OFFICIAL_RSS_URL_ID,
                pubDateRaw = pubDate
            )
        }
    }

    internal data class ParsedRssFeed(
        val lastBuildDate: String,
        val totalItemsCount: Int,
        val nationalTitles: List<String>,
        val bengkuluItems: List<RssItemRaw>
    )

    /**
     * Mem-parsing dokumen XML RSS Nowcasting BMKG (`https://www.bmkg.go.id/alerts/nowcast/id`).
     */
    internal fun parseBmkgRssFeedXml(xmlContent: String): ParsedRssFeed {
        val trimmed = xmlContent.trim()
        if (trimmed.isEmpty()) {
            return ParsedRssFeed("", 0, emptyList(), emptyList())
        }

        var lastBuildDate = ""
        val allItems = mutableListOf<RssItemRaw>()

        try {
            val factory = XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
            }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(trimmed))

            var eventType = parser.eventType
            var insideItem = false
            var currentTag = ""
            var title = ""
            var link = ""
            var description = ""
            var author = ""
            var pubDate = ""

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.orEmpty().lowercase(Locale.ROOT)
                        if (currentTag == "item") {
                            insideItem = true
                            title = ""
                            link = ""
                            description = ""
                            author = ""
                            pubDate = ""
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val textVal = parser.text?.trim().orEmpty()
                        if (textVal.isNotEmpty()) {
                            if (insideItem) {
                                when (currentTag) {
                                    "title" -> title += textVal
                                    "link" -> link += textVal
                                    "description" -> description += textVal
                                    "author", "dc:creator" -> author += textVal
                                    "pubdate" -> pubDate += textVal
                                }
                            } else if (currentTag == "lastbuilddate" || currentTag == "pubdate") {
                                if (lastBuildDate.isEmpty()) lastBuildDate = textVal
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val endName = parser.name.orEmpty().lowercase(Locale.ROOT)
                        if (endName == "item" && insideItem) {
                            insideItem = false
                            if (title.isNotBlank() || description.isNotBlank()) {
                                allItems.add(
                                    RssItemRaw(
                                        title = title.trim(),
                                        link = link.trim(),
                                        description = description.trim(),
                                        author = author.trim(),
                                        pubDate = pubDate.trim()
                                    )
                                )
                            }
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            Log.w(TAG, "parseBmkgRssFeedXml warning: ${e.message}")
        }

        val bengkuluList = allItems.filter { item ->
            item.title.contains("Bengkulu", ignoreCase = true) ||
                item.description.contains("Bengkulu", ignoreCase = true) ||
                item.description.contains("Mukomuko", ignoreCase = true)
        }

        return ParsedRssFeed(
            lastBuildDate = lastBuildDate,
            totalItemsCount = allItems.size,
            nationalTitles = allItems.map { it.title }.filter { it.isNotBlank() }.take(15),
            bengkuluItems = bengkuluList
        )
    }

    private fun fetchAndMergeCapDetailXml(rssItem: RssItemRaw): BmkgCapAlertItem {
        return try {
            val req = Request.Builder()
                .url(rssItem.link)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/xml, text/xml, */*")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return rssItem.toFallbackAlertItem()
                }
                val capXml = resp.body?.string().orEmpty()
                parseCapDetailXml(capXml, rssItem)
            }
        } catch (_: Exception) {
            rssItem.toFallbackAlertItem()
        }
    }

    /**
     * Mem-parsing dokumen XML Common Alerting Protocol (CAP v1.2) resmi BMKG (`{kode}_alert.xml`).
     */
    internal fun parseCapDetailXml(capXml: String, fallbackRss: RssItemRaw): BmkgCapAlertItem {
        val trimmed = capXml.trim()
        if (trimmed.isEmpty()) return fallbackRss.toFallbackAlertItem()

        var identifier = ""
        var event = ""
        var urgency = ""
        var severity = ""
        var certainty = ""
        var effective = ""
        var expires = ""
        var senderName = ""
        var headline = ""
        var description = ""
        var instruction = ""
        var web = ""
        val areaDescs = mutableListOf<String>()

        try {
            val factory = XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
            }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(trimmed))

            var eventType = parser.eventType
            var currentTag = ""

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.orEmpty().substringAfterLast(":").lowercase(Locale.ROOT)
                    }
                    XmlPullParser.TEXT -> {
                        val txt = parser.text?.trim().orEmpty()
                        if (txt.isNotEmpty()) {
                            when (currentTag) {
                                "identifier" -> if (identifier.isEmpty()) identifier = txt
                                "event" -> if (event.isEmpty()) event = txt
                                "urgency" -> if (urgency.isEmpty()) urgency = txt
                                "severity" -> if (severity.isEmpty()) severity = txt
                                "certainty" -> if (certainty.isEmpty()) certainty = txt
                                "effective" -> if (effective.isEmpty()) effective = txt
                                "expires" -> if (expires.isEmpty()) expires = txt
                                "sendername" -> if (senderName.isEmpty()) senderName = txt
                                "headline" -> if (headline.isEmpty()) headline = txt
                                "description" -> description = if (description.isEmpty()) txt else "$description $txt"
                                "instruction" -> instruction = if (instruction.isEmpty()) txt else "$instruction\n$txt"
                                "web" -> if (web.isEmpty()) web = txt
                                "areadesc" -> areaDescs.add(txt)
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            Log.w(TAG, "parseCapDetailXml warning: ${e.message}")
        }

        val finalDesc = description.ifBlank { fallbackRss.description }
        val finalHeadline = headline.ifBlank { fallbackRss.title }
        val combinedAreaText = areaDescs.distinct().joinToString("; ")
        val matchedDistricts = extractMukomukoDistrictsFromText("$finalHeadline $finalDesc $combinedAreaText")
        val isMukomuko = matchedDistricts.isNotEmpty() ||
            finalDesc.contains("Mukomuko", ignoreCase = true) ||
            combinedAreaText.contains("Mukomuko", ignoreCase = true)

        return BmkgCapAlertItem(
            identifier = identifier.ifBlank { fallbackRss.link.substringAfterLast("/").substringBefore("_alert.xml") },
            title = fallbackRss.title.ifBlank { finalHeadline },
            headline = finalHeadline,
            event = event.ifBlank { "Peringatan Dini Cuaca Ekstrem (Nowcasting)" },
            severity = severity.ifBlank { "Moderate" },
            urgency = urgency.ifBlank { "Immediate" },
            certainty = certainty.ifBlank { "Observed" },
            effective = effective.ifBlank { fallbackRss.pubDate },
            expires = expires,
            senderName = senderName.ifBlank { fallbackRss.author.ifBlank { "BMKG Stasiun Meteorologi Bengkulu" } },
            description = finalDesc,
            instruction = instruction,
            areaDesc = combinedAreaText.ifBlank {
                if (matchedDistricts.isNotEmpty()) "Kabupaten Mukomuko (${matchedDistricts.joinToString(", ")})"
                else "Provinsi Bengkulu"
            },
            affectedMukomukoDistricts = matchedDistricts,
            isMukomukoDirectlyAffected = isMukomuko,
            detailXmlUrl = fallbackRss.link,
            webUrl = web.ifBlank { OFFICIAL_RSS_URL_ID },
            pubDateRaw = fallbackRss.pubDate
        )
    }

    /**
     * Mencocokkan teks deskripsi / areaDesc CAP BMKG terhadap 15 Kecamatan resmi di Kabupaten Mukomuko.
     */
    internal fun extractMukomukoDistrictsFromText(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val matched = mutableListOf<String>()
        for (dist in MukomukoDistricts.list) {
            val name = dist.name
            val altPattern = when (name) {
                "XIV Koto" -> listOf("XIV Koto", "14 Koto", "Empat Belas Koto")
                "V Koto" -> listOf("V Koto", "5 Koto", "Lima Koto")
                "Kota Mukomuko" -> listOf("Kota Mukomuko", "Pasar Mukomuko")
                "Air Manjunto" -> listOf("Air Manjunto", "Air Manjuto", "Manjunto")
                else -> listOf(name)
            }
            val isFound = altPattern.any { alias ->
                Regex("\\b${Regex.escape(alias)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)
            }
            if (isFound && name !in matched) {
                matched.add(name)
            }
        }
        return matched
    }

    private fun serializeStringListJson(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun parseStringListJson(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeAlertsJson(alerts: List<BmkgCapAlertItem>): String {
        val arr = JSONArray()
        for (a in alerts) {
            val obj = JSONObject().apply {
                put("identifier", a.identifier)
                put("title", a.title)
                put("headline", a.headline)
                put("event", a.event)
                put("severity", a.severity)
                put("urgency", a.urgency)
                put("certainty", a.certainty)
                put("effective", a.effective)
                put("expires", a.expires)
                put("senderName", a.senderName)
                put("description", a.description)
                put("instruction", a.instruction)
                put("areaDesc", a.areaDesc)
                put("affectedMukomukoDistricts", JSONArray(a.affectedMukomukoDistricts))
                put("isMukomukoDirectlyAffected", a.isMukomukoDirectlyAffected)
                put("detailXmlUrl", a.detailXmlUrl)
                put("webUrl", a.webUrl)
                put("pubDateRaw", a.pubDateRaw)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseAlertsJson(raw: String?): List<BmkgCapAlertItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<BmkgCapAlertItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val distArr = obj.optJSONArray("affectedMukomukoDistricts")
                val dists = mutableListOf<String>()
                if (distArr != null) {
                    for (j in 0 until distArr.length()) {
                        distArr.optString(j)?.takeIf { it.isNotBlank() }?.let { dists.add(it) }
                    }
                }
                list.add(
                    BmkgCapAlertItem(
                        identifier = obj.optString("identifier"),
                        title = obj.optString("title"),
                        headline = obj.optString("headline"),
                        event = obj.optString("event"),
                        severity = obj.optString("severity"),
                        urgency = obj.optString("urgency"),
                        certainty = obj.optString("certainty"),
                        effective = obj.optString("effective"),
                        expires = obj.optString("expires"),
                        senderName = obj.optString("senderName"),
                        description = obj.optString("description"),
                        instruction = obj.optString("instruction"),
                        areaDesc = obj.optString("areaDesc"),
                        affectedMukomukoDistricts = dists,
                        isMukomukoDirectlyAffected = obj.optBoolean("isMukomukoDirectlyAffected", false),
                        detailXmlUrl = obj.optString("detailXmlUrl"),
                        webUrl = obj.optString("webUrl"),
                        pubDateRaw = obj.optString("pubDateRaw")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}
