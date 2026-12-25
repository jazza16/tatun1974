package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import com.example.data.local.DistribusiLogistikEntity
import com.example.data.local.LaporanHarianEntity
import com.example.data.local.LogKomunikasiEntity
import com.example.data.repository.DocumentSettingsRepository
import com.example.model.DocumentSettings
import com.example.model.WeatherFullReport
import com.example.ui.components.MonthlyDisasterSummary
import com.example.ui.components.PieSliceData
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

object PdfGenerator {

    private const val PAGE_WIDTH = ReportExporter.A4_PAGE_WIDTH
    private const val PAGE_HEIGHT = ReportExporter.A4_PAGE_HEIGHT
    private const val PAGE_MARGIN = ReportExporter.STANDARD_MARGIN // Standar margin A4 (36pt / ~1.27 cm)

    private val pdfScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /**
     * Mengekstrak nama kecamatan/wilayah secara konsisten untuk kunci dokumen TTE Laporan Harian.
     */
    fun extractDistrictKeyForTte(lokasiRaw: String, explicitDistrict: String = ""): String {
        val explicit = explicitDistrict.trim()
        if (explicit.isNotBlank()) return explicit
        val cleanLokasi = lokasiRaw.trim()
        if (cleanLokasi.isBlank()) return "Mukomuko"
        val kecMatch = Regex("""(?i)\b(?:kecamatan|kec\.?)\s+([^,;\n]+)""").find(cleanLokasi)
        val extracted = kecMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return extracted.ifBlank { cleanLokasi.take(32) }
    }

    /**
     * Membentuk `documentKey` stabil dan seragam untuk seluruh jalur Form Laporan Harian
     * (`FormTab4Fragment`, `FormLaporanHarianScreen`, dan `PdfGenerator`).
     */
    fun buildLaporanTteDocumentKey(
        laporan: LaporanHarianEntity,
        explicitDistrict: String = ""
    ): String {
        val datePart = laporan.tanggalLaporan.trim()
            .ifBlank { laporan.tanggalKejadian.trim() }
            .ifBlank { laporan.tanggalSurat.trim() }
            .ifBlank { "HARIAN" }
        val typePart = laporan.jenisBencana.trim().ifBlank { "BENCANA" }
        val districtPart = extractDistrictKeyForTte(laporan.lokasi, explicitDistrict)
        return com.example.model.TteDocumentCategory.buildStableKey(
            com.example.model.TteDocumentCategory.LAPORAN_HARIAN,
            "${datePart}_${typePart}_${districtPart}"
        )
    }

    /**
     * Menghasilkan nomor dokumen resmi Laporan Harian Pusdalops sesuai Permendagri No. 1/2023,
     * Permendagri No. 83/2022 (`300.2.12.1`) & Peraturan BNPB No. 7/2020 (seragam dengan Dokumen J1–J4).
     */
    fun resolveOfficialDailyReportNumber(
        context: Context,
        laporan: LaporanHarianEntity,
        explicitDistrict: String = ""
    ): String {
        val docKey = buildLaporanTteDocumentKey(laporan, explicitDistrict)
        return com.example.model.OfficialDocumentNumbering.resolveSequentialOfficialNumber(
            context = context,
            classification = com.example.model.ArchiveClassification.LAPORAN_HARIAN,
            subTag = "LAP-HARIAN",
            documentKey = docKey
        )
    }

    /**
     * Menyusun spesifikasi pengajuan TTE (`TteDocumentDraftSpec`) standar untuk Laporan Harian.
     * Draf PDF yang dikirim ke Firebase Storage selalu bersih tanpa QR (QR baru tertempel setelah
     * disetujui Pejabat via 2FA Biometrik/PIN).
     */
    fun buildLaporanTteDraftSpec(
        context: Context,
        laporan: LaporanHarianEntity,
        listLog: List<LogKomunikasiEntity>,
        listLogistik: List<DistribusiLogistikEntity> = emptyList(),
        explicitDistrict: String = ""
    ): com.example.model.TteDocumentDraftSpec {
        val dateLabel = laporan.tanggalLaporan.trim()
            .ifBlank { laporan.tanggalKejadian.trim() }
            .ifBlank { laporan.tanggalSurat.trim() }
            .ifBlank {
                java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date())
            }
        val cleanDateCode = dateLabel.replace(Regex("[^A-Za-z0-9]"), "")
            .ifBlank { "HARIAN" }
        val disasterLabel = laporan.jenisBencana.trim().ifBlank { "Laporan Situasi Harian" }
        val districtLabel = extractDistrictKeyForTte(laporan.lokasi, explicitDistrict)
        val locationLabel = laporan.lokasi.trim().ifBlank { "Kec. $districtLabel, Kab. Mukomuko" }
        val incidentDateLabel = laporan.tanggalKejadian.trim().ifBlank { dateLabel }
        val docKey = buildLaporanTteDocumentKey(laporan, explicitDistrict)

        val settings = DocumentSettingsRepository.getCachedOrDefaultSettings(context)
        val signatories = DocumentSettingsRepository.resolveSignatories(context, settings)
        val supervisorSig = signatories[DocumentSettings.SLOT_SUPERVISOR]
        val operatorIdentity = resolveOperatorIdentityForLaporan(context, laporan, settings)
        val operatorNip = operatorIdentity.nip
        val operatorFullName = operatorIdentity.fullName

        fun validSignatoryName(raw: String?, fallback: String): String {
            val clean = raw?.trim().orEmpty()
            return if (clean.isBlank() || clean == "-") fallback else clean
        }

        val supervisorRoleLabel = listOfNotNull(
            supervisorSig?.roleLine1?.takeIf { it.isNotBlank() },
            supervisorSig?.roleLine2?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank { "Supervisor Pusdalops-PB BPBD Mukomuko" }

        // Perka BNPB No. 15 Tahun 2012 Lampiran hal. 39-41:
        // Penanda tangan Form Laporan Harian Pusdalops terdiri dari 2 pejabat: Operator dan Supervisor.
        val autoSignatories = listOf(
            com.example.model.TteSignatoryTarget(
                slotKey = DocumentSettings.SLOT_OPERATOR,
                roleLabel = "Operator Pusdalops-PB",
                fullName = operatorFullName,
                nip = operatorNip,
                role = "Operator Pusdalops-PB"
            ),
            com.example.model.TteSignatoryTarget(
                slotKey = DocumentSettings.SLOT_SUPERVISOR,
                roleLabel = supervisorRoleLabel,
                fullName = validSignatoryName(supervisorSig?.formattedName, "DESTRI GANDALIA, S.STP, M.A.P"),
                nip = com.example.model.SignatureRequestRecord.normalizeNip(supervisorSig?.nipLine.orEmpty())
                    .ifBlank { "198812242010102001" },
                role = "Supervisor BPBD"
            )
        )

        return com.example.model.TteDocumentDraftSpec(
            documentKey = docKey,
            category = com.example.model.TteDocumentCategory.LAPORAN_HARIAN,
            nomorSurat = resolveOfficialDailyReportNumber(context, laporan, explicitDistrict),
            docTitle = "Laporan Harian • $disasterLabel (Kec. $districtLabel)",
            perihal = "Laporan Harian Pusdalops-PB Kejadian $disasterLabel di $locationLabel ($incidentDateLabel)",
            pengirimTujuan = "Kepala Pelaksana BPBD & Pimpinan Daerah Kab. Mukomuko",
            tanggal = dateLabel,
            signatoryTargets = autoSignatories,
            generateDraftPdfFile = {
                val pdfBytes = generateLaporanPdfBytes(
                    context = context,
                    laporan = laporan,
                    listLog = listLog,
                    listLogistik = listLogistik,
                    includeApprovedTte = false
                )
                com.example.model.TteDocumentCategory.writeDraftPdfBytesToTempFile(
                    context = context,
                    safeFileName = "Draft_Laporan_Harian_$cleanDateCode.pdf",
                    pdfBytes = pdfBytes
                )
            }
        )
    }

    internal data class ResolvedLaporanOperator(
        val fullName: String,
        val nip: String,
        val nipLine: String
    )

    /**
     * Memastikan identitas Operator Pusdalops-PB konsisten antara blok PDF Halaman 1,
     * metadata Halaman 2, dan target pengajuan `[SLOT:OPERATOR_PUSDALOPS]`.
     * Bila laporan dibuat/disimpan pada sesi pimpinan (Manajer/Koord. Admin/Pengawas)
     * sehingga NIP bentrok dengan slot pimpinan, otomatis dipetakan ke Operator piket default
     * agar tidak terjadi mismatch nama vs penerima TTE.
     */
    internal fun resolveOperatorIdentityForLaporan(
        context: Context,
        laporan: LaporanHarianEntity,
        settings: DocumentSettings
    ): ResolvedLaporanOperator {
        val signatories = DocumentSettingsRepository.resolveSignatories(context, settings)
        val koordSig = signatories[DocumentSettings.SLOT_KOORD_ADMIN]
        val manajerSig = signatories[DocumentSettings.SLOT_MANAJER_PUSDALOPS]
        val supervisorSig = signatories[DocumentSettings.SLOT_SUPERVISOR]
        val pengawasSig = signatories[DocumentSettings.SLOT_PENGAWAS]

        val officerAuth = com.example.data.local.OfficerAuthManager(context)
        val activeRole = officerAuth.getOfficerRole().trim()
        val isActiveNonOperatorTier = com.example.security.UserRole.isManajer(activeRole) ||
            com.example.security.UserRole.isPengawas(activeRole) ||
            com.example.security.UserRole.isKoordAdministrasi(activeRole) ||
            officerAuth.isAdministratorSessionActive()
        val defaultOperatorName = "YUDHA SOFRIANTO, S.A.P."
        val defaultOperatorNip = "199807202025061002"

        val candidateOperatorName = laporan.operatorName.trim().ifBlank {
            if (isActiveNonOperatorTier) defaultOperatorName
            else officerAuth.getOfficerName().ifBlank { defaultOperatorName }
        }
        val resolvedOperator = DocumentSettingsRepository.resolveOfficerIdentity(
            context = context,
            rawName = candidateOperatorName,
            settings = settings
        )
        val rawOperatorNip = com.example.model.SignatureRequestRecord.normalizeNip(resolvedOperator.nipLine)
            .ifBlank {
                if (isActiveNonOperatorTier) defaultOperatorNip
                else com.example.model.SignatureRequestRecord.normalizeNip(officerAuth.getOfficerBadgeId())
            }
        val manajerNip = com.example.model.SignatureRequestRecord.normalizeNip(manajerSig?.nipLine.orEmpty())
            .ifBlank { "197401282006041006" }
        val supervisorNip = com.example.model.SignatureRequestRecord.normalizeNip(supervisorSig?.nipLine.orEmpty())
            .ifBlank { "198812242010102001" }
        val koordNip = com.example.model.SignatureRequestRecord.normalizeNip(koordSig?.nipLine.orEmpty())
            .ifBlank { "197903122006041007" }
        val pengawasNip = com.example.model.SignatureRequestRecord.normalizeNip(pengawasSig?.nipLine.orEmpty())
            .ifBlank { "197906072006041011" }
        val isColliding = rawOperatorNip.isBlank() ||
            rawOperatorNip.equals(manajerNip, ignoreCase = true) ||
            rawOperatorNip.equals(supervisorNip, ignoreCase = true) ||
            rawOperatorNip.equals(koordNip, ignoreCase = true) ||
            rawOperatorNip.equals(pengawasNip, ignoreCase = true)

        val finalNip = if (isColliding) defaultOperatorNip else rawOperatorNip
        val finalName = if (isColliding) {
            defaultOperatorName
        } else {
            resolvedOperator.formattedName.trim().takeIf { it.isNotBlank() && it != "-" } ?: defaultOperatorName
        }
        return ResolvedLaporanOperator(
            fullName = finalName,
            nip = finalNip,
            nipLine = "NIP. $finalNip"
        )
    }

    internal fun findApprovedTteRecordsForLaporan(
        context: Context,
        laporan: LaporanHarianEntity
    ): List<com.example.model.SignatureRequestRecord> {
        val repo = runCatching {
            com.example.data.repository.TteApprovalRepository.getInstance(context)
        }.getOrNull() ?: return emptyList()

        val candidateKeys = LinkedHashSet<String>()
        candidateKeys.add(buildLaporanTteDocumentKey(laporan))

        // Kompatibilitas kunci alternatif jika tanggalKejadian / tanggalSurat digunakan saat pengajuan
        val typePart = laporan.jenisBencana.trim().ifBlank { "BENCANA" }
        val districtPart = extractDistrictKeyForTte(laporan.lokasi)
        listOf(laporan.tanggalLaporan, laporan.tanggalKejadian, laporan.tanggalSurat)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { d ->
                candidateKeys.add(
                    com.example.model.TteDocumentCategory.buildStableKey(
                        com.example.model.TteDocumentCategory.LAPORAN_HARIAN,
                        "${d}_${typePart}_${districtPart}"
                    )
                )
            }

        return repo.allRequests.value.filter { rec ->
            rec.isApproved &&
                rec.docId.isNotBlank() &&
                candidateKeys.any { key -> rec.mailId.equals(key, ignoreCase = true) }
        }
    }

    internal fun resolveSignatorySlotForTte(
        record: com.example.model.SignatureRequestRecord,
        koordAdmin: com.example.model.ResolvedSignatory?,
        manajerPusdalops: com.example.model.ResolvedSignatory?,
        pengawasKalaksa: com.example.model.ResolvedSignatory?,
        operatorNip: String? = null,
        supervisorPusdalops: com.example.model.ResolvedSignatory? = null
    ): String {
        val combinedMeta = listOf(
            record.targetSignatoryJabatan,
            record.targetSignatoryRole,
            record.perihal,
            record.targetSignatoryName
        ).joinToString(" ").lowercase(java.util.Locale.ROOT)

        // Prioritas 1: Tag slot eksplisit atau kata kunci jabatan spesifik pada pengajuan multi-penandatangan
        when {
            combinedMeta.contains("[slot:${DocumentSettings.SLOT_OPERATOR}]") ||
                record.targetSignatoryJabatan.contains("operator", ignoreCase = true) ||
                record.targetSignatoryRole.equals("Operator Pusdalops-PB", ignoreCase = true) ->
                return DocumentSettings.SLOT_OPERATOR

            combinedMeta.contains("[slot:${DocumentSettings.SLOT_SUPERVISOR}]") ||
                combinedMeta.contains("[slot:supervisor]") ||
                record.targetSignatoryJabatan.contains("supervisor", ignoreCase = true) ||
                record.targetSignatoryRole.contains("supervisor", ignoreCase = true) ->
                return DocumentSettings.SLOT_SUPERVISOR

            combinedMeta.contains("[slot:${DocumentSettings.SLOT_KOORD_ADMIN}]") ||
                record.targetSignatoryJabatan.contains("koord", ignoreCase = true) ||
                record.targetSignatoryJabatan.contains("administrasi", ignoreCase = true) ||
                record.targetSignatoryRole.contains("koord", ignoreCase = true) ->
                return DocumentSettings.SLOT_KOORD_ADMIN

            combinedMeta.contains("[slot:${DocumentSettings.SLOT_MANAJER_PUSDALOPS}]") ||
                record.targetSignatoryJabatan.contains("manajer", ignoreCase = true) ||
                record.targetSignatoryRole.contains("manajer", ignoreCase = true) ->
                return DocumentSettings.SLOT_MANAJER_PUSDALOPS

            combinedMeta.contains("[slot:${DocumentSettings.SLOT_PENGAWAS}]") ||
                record.targetSignatoryJabatan.contains("kepala pelaksana", ignoreCase = true) ||
                record.targetSignatoryJabatan.contains("pengawas", ignoreCase = true) ||
                record.targetSignatoryJabatan.contains("kalak", ignoreCase = true) ->
                return DocumentSettings.SLOT_PENGAWAS
        }

        // Prioritas 2: Cocokkan NIP pejabat
        val targetNip = com.example.model.SignatureRequestRecord.normalizeNip(record.targetSignatory)
        fun slotNip(sig: com.example.model.ResolvedSignatory?): String {
            return com.example.model.SignatureRequestRecord.normalizeNip(sig?.nipLine.orEmpty())
        }
        val opNip = com.example.model.SignatureRequestRecord.normalizeNip(operatorNip.orEmpty())
        if (targetNip.isNotBlank()) {
            if (slotNip(supervisorPusdalops) == targetNip) return DocumentSettings.SLOT_SUPERVISOR
            if (slotNip(koordAdmin) == targetNip) return DocumentSettings.SLOT_KOORD_ADMIN
            if (slotNip(manajerPusdalops) == targetNip) return DocumentSettings.SLOT_MANAJER_PUSDALOPS
            if (slotNip(pengawasKalaksa) == targetNip) return DocumentSettings.SLOT_PENGAWAS
            if (opNip.isNotBlank() && opNip == targetNip) return DocumentSettings.SLOT_OPERATOR
        }

        fun matchesName(sig: com.example.model.ResolvedSignatory?): Boolean {
            val cleanSigName = sig?.formattedName.orEmpty()
                .substringBefore(",")
                .trim()
                .lowercase(java.util.Locale.ROOT)
            return cleanSigName.length >= 4 && combinedMeta.contains(cleanSigName)
        }

        return when {
            matchesName(supervisorPusdalops) || combinedMeta.contains("supervisor") || combinedMeta.contains("destri") ->
                DocumentSettings.SLOT_SUPERVISOR
            matchesName(koordAdmin) || combinedMeta.contains("koord") || combinedMeta.contains("administrasi") ->
                DocumentSettings.SLOT_KOORD_ADMIN
            matchesName(manajerPusdalops) || combinedMeta.contains("manajer") ->
                DocumentSettings.SLOT_MANAJER_PUSDALOPS
            matchesName(pengawasKalaksa) || combinedMeta.contains("kalak") || combinedMeta.contains("kepala pelaksana") || combinedMeta.contains("pengawas") ->
                DocumentSettings.SLOT_PENGAWAS
            else -> DocumentSettings.SLOT_SUPERVISOR
        }
    }

    /**
     * Membentuk URL OpenStreetMap Static Map berdasarkan Latitude dan Longitude kejadian.
     */
    fun buildOsmStaticMapUrl(lat: String, lng: String): String {
        return "https://staticmap.openstreetmap.de/staticmap.php?center=$lat,$lng&zoom=16&size=600x400&maptype=mapnik&markers=$lat,$lng,red-pushpin"
    }

    /**
     * Mengekstrak pasangan (Latitude, Longitude) dari string koordinat laporan.
     */
    private fun extractLatLng(koordinatRaw: String): Pair<String, String>? {
        val source = koordinatRaw.ifBlank { "-2.5830, 101.1240" }
        val matches = Regex("[-+]?\\d+(?:\\.\\d+)?").findAll(source).map { it.value }.toList()
        return if (matches.size >= 2) {
            Pair(matches[0], matches[1])
        } else {
            null
        }
    }

    /**
     * Mengunduh gambar peta satelit/jalan dari server tile resmi (Esri World Imagery / OpenStreetMap)
     * di background thread (Dispatchers.IO) dan menggabungkannya dengan pin merah lokasi kejadian.
     */
    suspend fun downloadStaticMapBitmap(lat: String, lng: String): Bitmap? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(6000L) {
            try {
                val latD = lat.toDoubleOrNull() ?: -2.5830
                val lngD = lng.toDoubleOrNull() ?: 101.1240
                val zoom = 15
                val n = (1 shl zoom).toDouble()
                val latRad = Math.toRadians(latD.coerceIn(-85.0, 85.0))
                val exactX = ((lngD + 180.0) / 360.0) * n
                val exactY = ((1.0 - kotlin.math.ln(kotlin.math.tan(latRad) + 1.0 / kotlin.math.cos(latRad)) / Math.PI) / 2.0) * n
                val centerTileX = exactX.toInt()
                val centerTileY = exactY.toInt()

                fun fetchTile(urlStr: String): Bitmap? {
                    var conn: HttpURLConnection? = null
                    return try {
                        conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = 2800
                            readTimeout = 2800
                            doInput = true
                            setRequestProperty(
                                "User-Agent",
                                "SIPAGAR-KITA-BPBD-Mukomuko/1.0.1 (Android; Pusdalops-PB)"
                            )
                        }
                        conn.connect()
                        if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                            val bytes = conn.inputStream.use { it.readBytes() }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        } else null
                    } catch (_: Exception) {
                        null
                    } finally {
                        try {
                            conn?.disconnect()
                        } catch (_: Exception) {
                        }
                    }
                }

                // Unduh tile satelit Esri World Imagery atau fallback ke tile OpenStreetMap resmi
                val centerTile = fetchTile(
                    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$zoom/$centerTileY/$centerTileX"
                ) ?: fetchTile(
                    "https://tile.openstreetmap.org/$zoom/$centerTileX/$centerTileY.png"
                )

                if (centerTile != null && centerTile.width > 1 && centerTile.height > 1) {
                    val outW = 480
                    val outH = 240
                    val composite = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    val c = Canvas(composite)
                    val srcRect = android.graphics.Rect(0, 32, centerTile.width, (centerTile.height - 32).coerceAtLeast(64))
                    val dstRect = RectF(0f, 0f, outW.toFloat(), outH.toFloat())
                    c.drawBitmap(centerTile, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
                    drawMapPinAndOverlay(c, outW.toFloat(), outH.toFloat(), lat, lng)
                    composite
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun drawMapPinAndOverlay(
        canvas: Canvas,
        w: Float,
        h: Float,
        lat: String,
        lng: String
    ) {
        val cx = w / 2f
        val cy = h / 2f

        // Lingkaran radius 100m
        val radiusFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 239, 68, 68)
            style = Paint.Style.FILL
        }
        val radiusStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 38, 38)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawCircle(cx, cy, 34f, radiusFill)
        canvas.drawCircle(cx, cy, 34f, radiusStroke)

        // Pin titik lokasi bencana
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 38, 38)
            style = Paint.Style.FILL
        }
        val pinBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawCircle(cx, cy, 9f, pinPaint)
        canvas.drawCircle(cx, cy, 9f, pinBorder)

        // Badge koordinat di sudut bawah
        val badgeRect = RectF(8f, h - 28f, w - 8f, h - 6f)
        canvas.drawRoundRect(
            badgeRect,
            6f,
            6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 255, 255, 255) }
        )
        canvas.drawRoundRect(
            badgeRect,
            6f,
            6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
        )
        val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("CITRA SATELIT GIS • KOORDINAT: $lat, $lng", w / 2f, h - 13f, coordPaint)
    }

    /**
     * Menghasilkan citra peta satelit/topografi GIS lokal beresolusi tinggi apabila perangkat sedang offline
     * sehingga bagian 'Layer Gambar Citra Satelit' di PDF selalu tergambar penuh dan tidak pernah kosong.
     */
    private fun generateSatelliteMapBitmapFallback(
        context: Context,
        lat: String,
        lng: String,
        lokasiLabel: String
    ): Bitmap {
        val w = 480
        val h = 240
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // Coba muat tekstur citra lanskap/satelit lokal Mukomuko sebagai base layer
        val baseWallpaper = try {
            BitmapFactory.decodeResource(context.resources, com.example.R.drawable.mukomuko_hero)
                ?: BitmapFactory.decodeResource(context.resources, com.example.R.drawable.img_mukomuko_wallpaper)
        } catch (_: Exception) {
            null
        }

        if (baseWallpaper != null) {
            c.drawBitmap(
                baseWallpaper,
                null,
                RectF(0f, 0f, w.toFloat(), h.toFloat()),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            c.drawRect(
                0f,
                0f,
                w.toFloat(),
                h.toFloat(),
                Paint().apply { color = Color.argb(85, 15, 45, 30) }
            )
        } else {
            c.drawColor(Color.rgb(22, 58, 42))
        }

        // Gambar grid koordinat GIS satelit
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(70, 148, 163, 184)
            strokeWidth = 1f
        }
        for (gx in 0..w step 48) {
            c.drawLine(gx.toFloat(), 0f, gx.toFloat(), h.toFloat(), gridPaint)
        }
        for (gy in 0..h step 40) {
            c.drawLine(0f, gy.toFloat(), w.toFloat(), gy.toFloat(), gridPaint)
        }

        // Kompas Utara (N) di kanan atas
        val compassCx = w - 26f
        val compassCy = 26f
        c.drawCircle(
            compassCx,
            compassCy,
            15f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 255, 255, 255) }
        )
        c.drawText(
            "N▲",
            compassCx,
            compassCy + 4f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )

        // Label wilayah di kiri atas
        val topLabelRect = RectF(8f, 8f, w - 52f, 28f)
        c.drawRoundRect(
            topLabelRect,
            5f,
            5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 255, 255, 255) }
        )
        c.drawText(
            lokasiLabel.take(48),
            14f,
            22f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )

        drawMapPinAndOverlay(c, w.toFloat(), h.toFloat(), lat, lng)
        return bmp
    }

    /**
     * Menghasilkan data PDF Laporan Harian secara Data-Driven (Dispatchers.IO):
     * 1. Membaca konfigurasi terbaru (`GET /document-settings` / Firestore / cache lokal).
     * 2. Jika Remote Template PDF aktif dan backend tersedia, mengunduh file PDF yang telah
     *    di-render oleh server (`GET /reports/{reportId}/pdf` atau `POST /reports/render-pdf`).
     * 3. Fallback Lokal (offline / backend belum dikonfigurasi): merender PDF 4 halaman di perangkat
     *    berdasarkan konfigurasi JSON `DocumentSettings` + auto-shrink teks otomatis.
     */
    suspend fun generateLaporanPdfBytes(
        context: Context,
        laporan: LaporanHarianEntity,
        listLog: List<LogKomunikasiEntity>,
        listLogistik: List<DistribusiLogistikEntity> = emptyList(),
        overrideSettings: DocumentSettings? = null,
        includeApprovedTte: Boolean = true
    ): ByteArray = withContext(Dispatchers.IO) {
        val isSandbox = com.example.training.SandboxTrainingManager.isSandboxModeActive() ||
            laporan.lokasi.contains("[SIMULASI", ignoreCase = true)
        if (isSandbox) {
            com.example.training.SandboxTrainingManager.markTrainingStepCompleted(
                com.example.training.SandboxTrainingManager.STEP_4_PRINT_PDF
            )
        }
        val settings = (overrideSettings ?: DocumentSettingsRepository.fetchDocumentSettings(context)).clamped()
        val approvedTteRecords = if (includeApprovedTte) {
            findApprovedTteRecordsForLaporan(context, laporan)
        } else {
            emptyList()
        }
        val sameDayAttachments = InstitutionalDailyReportAttachmentHelper
            .loadSameDayInstitutionalSuratForLaporan(context, laporan)
        val fieldDocAttachments = com.example.data.fielddoc.FieldDocPdfAppendixHelper
            .loadAttachedDocs(context, laporan)

        // 1. Remote Template PDF: minta PDF siap cetak dari Backend lebih dulu
        // (kecuali saat Mode Latihan Sandbox, TTE QR resmi sudah disetujui, atau ada lampiran surat Pemdes/Lurah/Camat hari yang sama)
        if (!isSandbox && approvedTteRecords.isEmpty() && sameDayAttachments.isEmpty() && fieldDocAttachments.isEmpty()) {
            val remoteResult = DocumentSettingsRepository.fetchRemotePdfIfAvailable(
                context = context,
                laporan = laporan,
                listLog = listLog,
                listLogistik = listLogistik,
                settings = settings
            )
            if (remoteResult != null && DocumentSettingsRepository.isValidPdfBytes(remoteResult.pdfBytes)) {
                return@withContext remoteResult.pdfBytes
            }
        }

        // 2. Fallback Lokal berbasis konfigurasi JSON `DocumentSettings`
        val latLng = extractLatLng(laporan.koordinat)
        val latStr = latLng?.first ?: "-2.5830"
        val lngStr = latLng?.second ?: "101.1240"
        val mapBitmap = downloadStaticMapBitmap(latStr, lngStr)
            ?: generateSatelliteMapBitmapFallback(
                context = context,
                lat = latStr,
                lng = lngStr,
                lokasiLabel = laporan.lokasiBencana.ifBlank { "Wilayah Kabupaten Mukomuko" }
            )
        val evidencePhotoBitmap = resolveCitizenReportPhotoForPdf(context, laporan)
        val trcProofPhotoBitmap = resolveTrcProofPhotoForPdf(context, laporan)
        val renderedInstitutionalAttachments = if (sameDayAttachments.isNotEmpty()) {
            InstitutionalDailyReportAttachmentHelper.resolveRenderableAttachmentsForPdf(
                context = context,
                items = sameDayAttachments
            )
        } else {
            emptyList()
        }
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val (monthlyData, pieSlices) = ReportExporter.buildDefaultMonthlyAnalyticsForAttachment(
            context = context,
            selectedYear = currentYear
        )
        val allDistrictsSummary = ReportExporter.buildDefaultDistrictsForecastForAttachment(context)
        try {
            buildTwoPagePdfBytes(
                context = context,
                laporan = laporan,
                listLog = listLog,
                listLogistik = listLogistik,
                mapBitmap = mapBitmap,
                evidencePhotoBitmap = evidencePhotoBitmap,
                trcProofPhotoBitmap = trcProofPhotoBitmap,
                monthlyData = monthlyData,
                pieSlices = pieSlices,
                selectedYear = currentYear,
                allDistrictsSummary = allDistrictsSummary,
                settings = settings,
                approvedTteRecords = approvedTteRecords,
                institutionalAttachments = renderedInstitutionalAttachments,
                fieldDocAttachments = fieldDocAttachments
            )
        } finally {
            renderedInstitutionalAttachments.forEach { resolved ->
                resolved.pageBitmaps.forEach { bmp ->
                    runCatching {
                        if (!bmp.isRecycled) bmp.recycle()
                    }
                }
            }
        }
    }

    private suspend fun resolveCitizenReportPhotoForPdf(
        context: Context,
        laporan: LaporanHarianEntity
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val candidates = LinkedHashSet<String>()

            laporan.fotoDokumentasiUri.trim().takeIf { it.isNotBlank() }?.let { candidates.add(it) }
            ImageUtils.lastSelectedCitizenReportPhotoUri?.trim()?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }

            val sumberLower = laporan.sumberInformasi.trim().lowercase()
            val lokasiLower = laporan.lokasiBencana.trim().lowercase()
            val jenisLower = laporan.jenisBencana.trim().lowercase()
            val coordClean = laporan.koordinat.trim()

            if (com.example.training.SandboxTrainingManager.isSandboxModeActive()) {
                val sandboxList = com.example.training.SandboxTrainingManager.sandboxReports.value
                sandboxList.filter { r ->
                    !r.photoUri.isNullOrBlank() && (
                        (sumberLower.isNotBlank() && r.reporterName.isNotBlank() && sumberLower.contains(r.reporterName.lowercase())) ||
                            (lokasiLower.isNotBlank() && r.village.isNotBlank() && lokasiLower.contains(r.village.lowercase())) ||
                            (jenisLower.isNotBlank() && r.disasterType.equals(laporan.jenisBencana, ignoreCase = true))
                        )
                }.forEach { r ->
                    r.photoUri?.trim()?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
                }
                if (candidates.isEmpty()) {
                    sandboxList.firstOrNull { !it.photoUri.isNullOrBlank() }
                        ?.photoUri?.trim()?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
                }
            }

            val db = runCatching { com.example.data.local.AppDatabase.getInstance(context) }.getOrNull()

            // Cari kecocokan dari tabel citizen_disaster_reports (termasuk inline data URI cache)
            val allCitizenReports = runCatching {
                db?.weatherDao()?.getAllCitizenDisasterReportsSync().orEmpty()
            }.getOrDefault(emptyList())

            fun matchesCitizenReport(r: com.example.data.local.CitizenDisasterReportEntity): Boolean {
                val reporterMatch = sumberLower.isNotBlank() && r.reporterName.isNotBlank() &&
                    sumberLower.contains(r.reporterName.trim().lowercase())
                val phoneMatch = sumberLower.isNotBlank() && r.reporterPhone.isNotBlank() &&
                    sumberLower.contains(r.reporterPhone.trim().lowercase())
                val villageMatch = lokasiLower.isNotBlank() && r.village.isNotBlank() &&
                    lokasiLower.contains(r.village.trim().lowercase())
                val districtMatch = lokasiLower.isNotBlank() && r.district.isNotBlank() &&
                    lokasiLower.contains(r.district.trim().lowercase())
                val typeMatch = jenisLower.isNotBlank() && r.disasterType.isNotBlank() &&
                    (r.disasterType.equals(laporan.jenisBencana, ignoreCase = true) ||
                        jenisLower.contains(r.disasterType.trim().lowercase()) ||
                        r.disasterType.trim().lowercase().contains(jenisLower))
                return reporterMatch || phoneMatch || villageMatch || (districtMatch && typeMatch) || typeMatch
            }

            allCitizenReports.filter { matchesCitizenReport(it) }.forEach { r ->
                r.photoUri?.trim()?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
                ImageUtils.getInlineDataUriForReport(r.id)?.trim()?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
            }

            // Cari kecocokan dari tabel laporan_warga
            val allLaporanWarga = runCatching {
                db?.laporanWargaDao()?.getAllLaporanWargaSync().orEmpty()
            }.getOrDefault(emptyList())

            allLaporanWarga.filter { r ->
                !r.fotoUri.isNullOrBlank() && (
                    (sumberLower.isNotBlank() && r.namaPelapor.isNotBlank() && sumberLower.contains(r.namaPelapor.trim().lowercase())) ||
                        (lokasiLower.isNotBlank() && r.desa.isNotBlank() && lokasiLower.contains(r.desa.trim().lowercase())) ||
                        (coordClean.isNotBlank() && r.koordinat.trim() == coordClean) ||
                        (jenisLower.isNotBlank() && r.jenisBencana.isNotBlank() &&
                            (r.jenisBencana.equals(laporan.jenisBencana, ignoreCase = true) ||
                                jenisLower.contains(r.jenisBencana.trim().lowercase())))
                    )
            }.forEach { r ->
                r.fotoUri?.trim()?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
            }

            // Fallback tambahan jika laporan berasal dari warga tetapi pencarian teks berbeda tipis
            if (candidates.isEmpty() && sumberLower.contains("warga")) {
                allCitizenReports.firstOrNull { !it.photoUri.isNullOrBlank() }
                    ?.photoUri?.trim()?.let { candidates.add(it) }
                allLaporanWarga.firstOrNull { !it.fotoUri.isNullOrBlank() }
                    ?.fotoUri?.trim()?.let { candidates.add(it) }
            }

            for (candidateUri in candidates) {
                val decoded = loadPhotoBitmapFromAnySource(context, candidateUri)
                if (decoded != null && !decoded.isRecycled && decoded.width > 1 && decoded.height > 1) {
                    return@withContext decoded
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Mencari dan mendekode Foto Bukti Tindak Lanjut Petugas TRC (Proof of Work) secara terpisah
     * dari Foto Laporan Warga (Halaman 1), untuk ditampilkan pada kolom khusus Bagian V Halaman 2.
     */
    private suspend fun resolveTrcProofPhotoForPdf(
        context: Context,
        laporan: LaporanHarianEntity
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val candidates = LinkedHashSet<String>()

            laporan.fotoBuktiTrcUri.trim().takeIf { it.isNotBlank() }?.let { candidates.add(it) }
            ImageUtils.lastSelectedTrcProofPhotoUri?.trim()?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }

            val sumberLower = laporan.sumberInformasi.trim().lowercase()
            val lokasiLower = laporan.lokasiBencana.trim().lowercase()
            val jenisLower = laporan.jenisBencana.trim().lowercase()

            if (com.example.training.SandboxTrainingManager.isSandboxModeActive()) {
                val sandboxList = com.example.training.SandboxTrainingManager.sandboxReports.value
                sandboxList.filter { r ->
                    !r.proofPhotoUri.isNullOrBlank() && (
                        (sumberLower.isNotBlank() && r.reporterName.isNotBlank() && sumberLower.contains(r.reporterName.lowercase())) ||
                            (lokasiLower.isNotBlank() && r.village.isNotBlank() && lokasiLower.contains(r.village.lowercase())) ||
                            (jenisLower.isNotBlank() && r.disasterType.equals(laporan.jenisBencana, ignoreCase = true))
                        )
                }.forEach { r ->
                    r.proofPhotoUri?.trim()?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
                }
            }

            if (candidates.isEmpty()) {
                val db = runCatching { com.example.data.local.AppDatabase.getInstance(context) }.getOrNull()
                val allCitizenReports = runCatching {
                    db?.weatherDao()?.getAllCitizenDisasterReportsSync().orEmpty()
                }.getOrDefault(emptyList())

                allCitizenReports.filter { r ->
                    val reporterMatch = sumberLower.isNotBlank() && r.reporterName.isNotBlank() &&
                        sumberLower.contains(r.reporterName.trim().lowercase())
                    val phoneMatch = sumberLower.isNotBlank() && r.reporterPhone.isNotBlank() &&
                        sumberLower.contains(r.reporterPhone.trim().lowercase())
                    val villageMatch = lokasiLower.isNotBlank() && r.village.isNotBlank() &&
                        lokasiLower.contains(r.village.trim().lowercase())
                    val districtMatch = lokasiLower.isNotBlank() && r.district.isNotBlank() &&
                        lokasiLower.contains(r.district.trim().lowercase())
                    val typeMatch = jenisLower.isNotBlank() && r.disasterType.isNotBlank() &&
                        (r.disasterType.equals(laporan.jenisBencana, ignoreCase = true) ||
                            jenisLower.contains(r.disasterType.trim().lowercase()) ||
                            r.disasterType.trim().lowercase().contains(jenisLower))
                    reporterMatch || phoneMatch || villageMatch || (districtMatch && typeMatch)
                }.forEach { r ->
                    r.proofPhotoUri?.trim()?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
                    ImageUtils.getInlineDataUriForReport("${r.id}_TRC_PROOF")?.trim()?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
                }
            }

            for (candidate in candidates) {
                val bmp = loadPhotoBitmapFromAnySource(context, candidate)
                if (bmp != null) return@withContext bmp
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun loadPhotoBitmapFromAnySource(context: Context, uri: String): Bitmap? {
        val trimmed = uri.trim()
        if (trimmed.isBlank()) return null

        // 1. Jalur utama Supabase / Cache / Data URI
        com.example.data.api.SupabaseClient.downloadReportPhotoBitmap(trimmed)?.let { return it }

        // 2. Jalur lokal (Data URI, file://, content://, android.resource://, base64)
        ImageUtils.decodePhotoSourceToBitmap(trimmed, context)?.let { return it }

        // 3. Fallback HTTP/HTTPS langsung (Firebase Storage / public image URL)
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            return withTimeoutOrNull(4500L) {
                var conn: HttpURLConnection? = null
                try {
                    conn = (URL(trimmed).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 3500
                        readTimeout = 3500
                        instanceFollowRedirects = true
                        doInput = true
                    }
                    conn.connect()
                    if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                        val bytes = conn.inputStream.use { it.readBytes() }
                        if (bytes.isNotEmpty()) {
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        } else null
                    } else null
                } catch (_: Exception) {
                    null
                } finally {
                    try {
                        conn?.disconnect()
                    } catch (_: Exception) {
                    }
                }
            }
        }
        return null
    }

    /**
     * Menggambar foto dokumentasi ke dalam kotak tujuan secara proporsional (fit-center)
     * agar gambar tidak tertarik/distorsi dan watermark GPS di bagian bawah tetap terbaca utuh.
     */
    private fun drawBitmapFitCenter(
        canvas: Canvas,
        bitmap: Bitmap,
        targetRect: RectF,
        bitmapPaint: Paint
    ) {
        val bgMattePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            style = Paint.Style.FILL
        }
        canvas.drawRect(targetRect, bgMattePaint)

        val srcW = bitmap.width.toFloat().coerceAtLeast(1f)
        val srcH = bitmap.height.toFloat().coerceAtLeast(1f)
        val dstW = targetRect.width().coerceAtLeast(1f)
        val dstH = targetRect.height().coerceAtLeast(1f)

        val scale = minOf(dstW / srcW, dstH / srcH)
        val drawW = srcW * scale
        val drawH = srcH * scale
        val left = targetRect.left + (dstW - drawW) / 2f
        val top = targetRect.top + (dstH - drawH) / 2f
        val destRect = RectF(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(bitmap, null, destRect, bitmapPaint)
    }

    /**
     * Menulis ByteArray PDF ke URI hasil pilihan pengguna (Storage Access Framework)
     * menggunakan contentResolver.openOutputStream(uri).
     */
    fun writePdfBytesToUri(context: Context, uri: android.net.Uri, pdfBytes: ByteArray): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(pdfBytes)
                outputStream.flush()
            } ?: return false
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Mencetak Laporan Harian Pusdalops ke PDF secara Data-Driven (Remote Template PDF lebih dulu,
     * dengan fallback lokal berbasis `GET /document-settings` & Auto-Shrink Text).
     */
    fun cetakLaporanKePdf(
        context: Context,
        laporan: LaporanHarianEntity,
        listLog: List<LogKomunikasiEntity>,
        listLogistik: List<DistribusiLogistikEntity> = emptyList()
    ) {
        val hostActivity = DisplayScaleLockHelper.findActivity(context)
        val uiContext = hostActivity ?: context
        pdfScope.launch {
            try {
                // 1. Ambil PDF dari server template atau susun secara lokal menggunakan DocumentSettings
                val pdfBytes = generateLaporanPdfBytes(
                    context = uiContext,
                    laporan = laporan,
                    listLog = listLog,
                    listLogistik = listLogistik
                )
                val detectedPages = withContext(Dispatchers.IO) {
                    detectPdfPageCount(uiContext, pdfBytes)
                }

                // 2. Tampilkan dialog cetak / simpan PDF di Main Thread menggunakan PrintDocumentAdapter native
                val sanitizedDate = laporan.tanggalKejadian
                    .replace("/", "-")
                    .replace(" ", "_")
                    .ifBlank { "Harian" }
                val jobName = "Laporan_Harian_Pusdalops_$sanitizedDate"
                printPdfBytesWithSystemDialog(
                    context = uiContext,
                    jobName = jobName,
                    pdfBytes = pdfBytes,
                    precomputedPageCount = detectedPages
                )
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        uiContext.applicationContext,
                        "Gagal menyiapkan dokumen PDF: ${e.localizedMessage ?: "Kesalahan tidak diketahui"}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    /**
     * Menampilkan dialog cetak fisik sistem Android (`PrintManager`, ISO A4 300 DPI)
     * untuk berkas PDF mentah apa pun (Sampul Bulanan, Laporan Harian, atau Bundel Audit Lengkap),
     * dengan fallback otomatis membuka pembaca/berbagi PDF apabila layanan cetak tidak tersedia.
     */
    suspend fun printPdfBytesWithSystemDialog(
        context: Context,
        jobName: String,
        pdfBytes: ByteArray,
        precomputedPageCount: Int? = null
    ) {
        val hostActivity = DisplayScaleLockHelper.findActivity(context)
        val uiContext = hostActivity ?: context
        val detectedPages = precomputedPageCount ?: withContext(Dispatchers.IO) {
            detectPdfPageCount(uiContext, pdfBytes)
        }
        val cleanJobName = jobName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "Dokumen_BPBD" }

        withContext(Dispatchers.Main) {
            val activeActivity = hostActivity?.takeUnless { it.isFinishing || it.isDestroyed }
            val printManager = activeActivity?.getSystemService(Context.PRINT_SERVICE) as? PrintManager

            var printStarted = false
            if (printManager != null) {
                val printAttributes = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setResolution(PrintAttributes.Resolution("pdf", "PDF", 300, 300))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()

                printStarted = try {
                    printManager.print(
                        cleanJobName,
                        PdfPrintCenteringHelper.createCenteredPrintAdapter(
                            context = activeActivity,
                            jobName = cleanJobName,
                            pdfBytes = pdfBytes,
                            pageCount = detectedPages,
                            errorMessage = "Gagal menulis dokumen PDF"
                        ),
                        printAttributes
                    )
                    true
                } catch (_: Throwable) {
                    false
                }
            }

            if (!printStarted) {
                openOrSharePdfFallback(
                    context = activeActivity ?: uiContext.applicationContext,
                    jobName = cleanJobName,
                    pdfBytes = pdfBytes
                )
            }
        }
    }

    suspend fun openOrSharePdfFallback(
        context: Context,
        jobName: String,
        pdfBytes: ByteArray
    ) {
        val pdfFile = withContext(Dispatchers.IO) {
            val exportDir = File(context.cacheDir, "exported_reports").apply {
                if (!exists()) mkdirs()
            }
            val safeName = jobName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            File(exportDir, "$safeName.pdf").also { file ->
                FileOutputStream(file).use { out ->
                    out.write(pdfBytes)
                    out.flush()
                }
            }
        }

        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )

        val viewIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedViewer = try {
            if (viewIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(viewIntent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }

        if (!openedViewer) {
            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                putExtra(android.content.Intent.EXTRA_SUBJECT, jobName)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = android.content.Intent.createChooser(
                shareIntent,
                "Buka / Cetak / Bagikan Laporan PDF"
            ).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }

        Toast.makeText(
            context.applicationContext,
            "Dialog cetak langsung tidak tersedia; PDF dibuka melalui aplikasi pembaca/berbagi.",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun detectPdfPageCount(context: Context, pdfBytes: ByteArray): Int {
        var tempFile: File? = null
        return try {
            tempFile = File.createTempFile("bpbd_pdf_count_", ".pdf", context.cacheDir)
            FileOutputStream(tempFile).use { it.write(pdfBytes) }
            ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount.coerceAtLeast(1)
                }
            }
        } catch (_: Exception) {
            PrintDocumentInfo.PAGE_COUNT_UNKNOWN
        } finally {
            try {
                tempFile?.delete()
            } catch (_: Exception) {}
        }
    }

    private fun buildTwoPagePdfBytes(
        context: Context,
        laporan: LaporanHarianEntity,
        listLog: List<LogKomunikasiEntity>,
        listLogistik: List<DistribusiLogistikEntity>,
        mapBitmap: Bitmap?,
        evidencePhotoBitmap: Bitmap? = null,
        trcProofPhotoBitmap: Bitmap? = null,
        monthlyData: List<MonthlyDisasterSummary> = emptyList(),
        pieSlices: List<PieSliceData> = emptyList(),
        selectedYear: Int = Calendar.getInstance().get(Calendar.YEAR),
        allDistrictsSummary: List<WeatherFullReport> = emptyList(),
        settings: DocumentSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context),
        approvedTteRecords: List<com.example.model.SignatureRequestRecord> = emptyList(),
        institutionalAttachments: List<InstitutionalDailyReportAttachmentHelper.ResolvedAttachmentRenderPages> = emptyList(),
        fieldDocAttachments: List<com.example.data.fielddoc.FieldDocumentationEntity> = emptyList()
    ): ByteArray {
        return try {
            val pdfDocument = PdfDocument()
            var activePage: PdfDocument.Page? = null
            val allAnchors = mutableListOf<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>()
            try {
                var pageNum = 1
                // ==================== HALAMAN 1 (DENGAN KOP SURAT) ====================
                // Foto Capture Koordinat Satelit (kiri) & Foto Bukti GPS Laporan Warga (kanan) tetap utuh & tidak tergencet
                val page1Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create()
                val page1 = pdfDocument.startPage(page1Info)
                activePage = page1
                drawPage1(
                    context = context,
                    canvas = page1.canvas,
                    laporan = laporan,
                    listLog = listLog,
                    mapBitmap = mapBitmap,
                    evidencePhotoBitmap = evidencePhotoBitmap,
                    settings = settings,
                    approvedTteRecords = approvedTteRecords,
                    onOperatorSlotAnchor = { allAnchors.add(it) }
                )
                pdfDocument.finishPage(page1)
                activePage = null

                // ==================== HALAMAN 2 (TANPA KOP SURAT: LOGISTIK + PROOF OF WORK TRC + TTD) ====================
                val page2Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create()
                val page2 = pdfDocument.startPage(page2Info)
                activePage = page2
                val signatureDrawnOnPage2 = drawPage2(
                    context = context,
                    canvas = page2.canvas,
                    laporan = laporan,
                    listLogistik = listLogistik,
                    trcProofPhotoBitmap = trcProofPhotoBitmap,
                    settings = settings,
                    approvedTteRecords = approvedTteRecords,
                    onPyramidAnchors = { allAnchors.addAll(it) }
                )
                pdfDocument.finishPage(page2)
                activePage = null

                // Jika tabel logistik sangat panjang sehingga blok tanda tangan tidak muat rapi di bawah Bagian V,
                // buat halaman lanjutan khusus blok tanda tangan agar tidak pernah bertumpuk atau tergencet.
                if (!signatureDrawnOnPage2) {
                    val sigPageZeroBased = pageNum - 1
                    val sigPageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create()
                    val sigPage = pdfDocument.startPage(sigPageInfo)
                    activePage = sigPage
                    val sigTopY = ReportExporter.drawKopSuratResmi(
                        context = context,
                        canvas = sigPage.canvas,
                        pageWidth = PAGE_WIDTH,
                        margin = PAGE_MARGIN,
                        pageNumber = 2,
                        documentSettings = settings
                    ) + 28f
                    allAnchors.addAll(
                        TteSignaturePlacementStandard.buildDailyReportSupervisorAnchors(
                            pageIndex = sigPageZeroBased,
                            pageWidth = PAGE_WIDTH,
                            startY = sigTopY,
                            margin = PAGE_MARGIN
                        )
                    )
                    drawBlokTandaTanganSupervisor(
                        context = context,
                        canvas = sigPage.canvas,
                        pageWidth = PAGE_WIDTH,
                        startY = sigTopY,
                        margin = PAGE_MARGIN,
                        settings = settings,
                        approvedTteRecords = approvedTteRecords
                    )
                    drawPageFooter(sigPage.canvas, settings)
                    pdfDocument.finishPage(sigPage)
                    activePage = null
                }

                val signatoriesForAttachments = DocumentSettingsRepository.resolveSignatories(context, settings)
                val supervisorAttachmentSig = signatoriesForAttachments[DocumentSettings.SLOT_SUPERVISOR]
                val approvedSupervisorTte = approvedTteRecords.firstOrNull { rec ->
                    rec.isApproved && rec.docId.isNotBlank() &&
                        resolveSignatorySlotForTte(
                            record = rec,
                            koordAdmin = signatoriesForAttachments[DocumentSettings.SLOT_KOORD_ADMIN],
                            manajerPusdalops = signatoriesForAttachments[DocumentSettings.SLOT_MANAJER_PUSDALOPS],
                            pengawasKalaksa = signatoriesForAttachments[DocumentSettings.SLOT_PENGAWAS],
                            supervisorPusdalops = supervisorAttachmentSig
                        ).let { slot ->
                            slot == DocumentSettings.SLOT_SUPERVISOR ||
                                slot == DocumentSettings.SLOT_MANAJER_PUSDALOPS
                        }
                }
                val supervisorDisplayName = supervisorAttachmentSig?.formattedName?.trim()
                    ?.takeIf { it.isNotBlank() && it != "-" }
                    ?: "DESTRI GANDALIA, S.STP, M.A.P"
                val supervisorCleanNip = com.example.model.SignatureRequestRecord
                    .normalizeNip(supervisorAttachmentSig?.nipLine.orEmpty())
                    .ifBlank { "198812242010102001" }
                val supervisorAttachmentRoleTitle = listOfNotNull(
                    supervisorAttachmentSig?.roleLine1?.takeIf { it.isNotBlank() },
                    supervisorAttachmentSig?.roleLine2?.takeIf { it.isNotBlank() }
                ).joinToString(" ").ifBlank { "Supervisor Pusdalops-PB BPBD Mukomuko" }
                val supervisorAttachmentOfficerOverride = com.example.data.repository.ResolvedDocumentOfficer(
                    formattedName = supervisorDisplayName,
                    nip = supervisorCleanNip,
                    nipLine = "NIP. $supervisorCleanNip",
                    role = "Supervisor BPBD"
                )

                // ==================== HALAMAN 3 (LAMPIRAN STATISTIK BENCANA BULANAN) ====================
                if (monthlyData.isNotEmpty()) {
                    val page3Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create()
                    val page3 = pdfDocument.startPage(page3Info)
                    activePage = page3
                    ReportExporter.drawMonthlyDisasterAnalyticsPage(
                        context = context,
                        canvas = page3.canvas,
                        monthlyData = monthlyData,
                        pieSlices = pieSlices,
                        selectedYear = selectedYear,
                        scopeLabel = "15 Kecamatan Kab. Mukomuko",
                        documentSettings = settings,
                        pageIndex = pageNum - 2,
                        onSlotAnchors = { allAnchors.addAll(it) },
                        embeddedApprovedTte = approvedSupervisorTte,
                        defaultSignatoryRoleTitle = supervisorAttachmentRoleTitle,
                        signatoryOfficerOverride = supervisorAttachmentOfficerOverride
                    )
                    pdfDocument.finishPage(page3)
                    activePage = null
                }

                // ==================== HALAMAN 4 (LAMPIRAN PRAKIRAAN CUACA BMKG 15 KECAMATAN) ====================
                val page4Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create()
                val page4 = pdfDocument.startPage(page4Info)
                activePage = page4
                ReportExporter.drawBmkgForecastPageToCanvas(
                    context = context,
                    canvas = page4.canvas,
                    pageWidth = PAGE_WIDTH,
                    pageHeight = PAGE_HEIGHT,
                    allDistrictsSummary = allDistrictsSummary,
                    documentSettings = settings,
                    pageIndex = pageNum - 2,
                    onSlotAnchors = { allAnchors.addAll(it) },
                    embeddedApprovedTte = approvedSupervisorTte,
                    defaultSignatoryRoleTitle = supervisorAttachmentRoleTitle,
                    signatoryOfficerOverride = supervisorAttachmentOfficerOverride
                )
                pdfDocument.finishPage(page4)
                activePage = null

                // ==================== HALAMAN 5+ (LAMPIRAN OTOMATIS DOKUMEN PEMDES / LURAH / CAMAT) ====================
                if (institutionalAttachments.isNotEmpty()) {
                    pageNum = drawInstitutionalSuratAppendixPages(
                        pdfDocument = pdfDocument,
                        startPageNum = pageNum,
                        laporan = laporan,
                        attachments = institutionalAttachments,
                        settings = settings,
                        setActivePage = { activePage = it }
                    )
                }

                // ==================== HALAMAN LAMPIRAN DOKUMENTASI LAPANGAN (WATERMARK + SHA-256) ====================
                if (fieldDocAttachments.isNotEmpty()) {
                    pageNum = com.example.data.fielddoc.FieldDocPdfAppendixHelper.drawAppendixPages(
                        pdfDocument = pdfDocument,
                        context = context,
                        startPageNum = pageNum,
                        docs = fieldDocAttachments,
                        settings = settings,
                        setActivePage = { activePage = it }
                    )
                }

                val outputStream = ByteArrayOutputStream()
                pdfDocument.writeTo(outputStream)
                val rawBytes = outputStream.toByteArray()
                if (rawBytes.size > 64) {
                    TteSignaturePlacementStandard.appendAnchorsToPdfBytes(rawBytes, allAnchors)
                } else {
                    buildMinimalValidPdfFallback(laporan)
                }
            } finally {
                try {
                    activePage?.let { pdfDocument.finishPage(it) }
                } catch (_: Throwable) {}
                try {
                    pdfDocument.close()
                } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {
            buildMinimalValidPdfFallback(laporan)
        }
    }

    private fun drawInstitutionalSuratAppendixPages(
        pdfDocument: PdfDocument,
        startPageNum: Int,
        laporan: LaporanHarianEntity,
        attachments: List<InstitutionalDailyReportAttachmentHelper.ResolvedAttachmentRenderPages>,
        settings: DocumentSettings,
        setActivePage: (PdfDocument.Page?) -> Unit
    ): Int {
        var pageNum = startPageNum
        val margin = PAGE_MARGIN
        val contentWidth = PAGE_WIDTH - (margin * 2f)
        val reportDateLabel = laporan.tanggalLaporan.trim()
            .ifBlank { laporan.tanggalKejadian.trim() }
            .ifBlank { laporan.tanggalSurat.trim() }
            .ifBlank { "-" }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 118, 110)
            style = Paint.Style.FILL
        }
        val tableHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(204, 251, 241)
            style = Paint.Style.FILL
        }
        val rowAltBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val whiteFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val titlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 11.2f
            }
        )
        val subtitleWhitePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(226, 232, 240)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textSize = 8.4f
            }
        )
        val infoNotePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textSize = 8.2f
            }
        )
        val colHeaderPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(19, 78, 74)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 7.8f
            }
        )
        val cellTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 7.5f
            },
            letterSpacingEm = 0.01f
        )

        // 1. Halaman Rekap Daftar Lampiran Otomatis
        val colNoW = 24f
        val colSenderW = contentWidth * 0.25f
        val colNomorW = contentWidth * 0.21f
        val colPerihalW = contentWidth * 0.27f
        val colDocW = contentWidth - colNoW - colSenderW - colNomorW - colPerihalW

        fun startIndexPage(canvas: Canvas, isContinuation: Boolean): Float {
            var y = margin
            val bannerH = 44f
            canvas.drawRect(margin, y, margin + contentWidth, y + bannerH, headerBgPaint)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = if (isContinuation) {
                    "LAMPIRAN OTOMATIS DOKUMEN PEMDES / LURAH / CAMAT (LANJUTAN)"
                } else {
                    "LAMPIRAN OTOMATIS DOKUMEN RESMI PEMDES / LURAH / CAMAT"
                },
                x = margin + 10f,
                y = y + 18f,
                maxWidth = contentWidth - 20f,
                basePaint = titlePaint,
                initialFontSize = 11.2f,
                minFontSize = 8.2f
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Lampiran Laporan Harian Tanggal $reportDateLabel • Total ${attachments.size} Dokumen Masuk Hari yang Sama (Bebas SLA 25 Menit)",
                x = margin + 10f,
                y = y + 33f,
                maxWidth = contentWidth - 20f,
                basePaint = subtitleWhitePaint,
                initialFontSize = 8.4f,
                minFontSize = 6.8f
            )
            y += bannerH + 10f

            if (!isContinuation) {
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = "Sesuai arahan pimpinan, dokumen resmi dari Pemerintah Desa, Kelurahan (Lurah), dan Kecamatan (Camat) otomatis dilampirkan pada hari disampaikan.",
                    x = margin,
                    y = y + 9f,
                    maxWidth = contentWidth,
                    basePaint = infoNotePaint,
                    initialFontSize = 8.2f,
                    minFontSize = 6.8f
                )
                y += 18f
            }

            val thH = 20f
            canvas.drawRect(margin, y, margin + contentWidth, y + thH, tableHeaderBgPaint)
            canvas.drawRect(margin, y, margin + contentWidth, y + thH, borderPaint)
            var cx = margin
            val headers = listOf(
                "NO" to colNoW,
                "PENGIRIM / INSTANSI" to colSenderW,
                "NO. & TGL SURAT" to colNomorW,
                "PERIHAL / KEJADIAN" to colPerihalW,
                "BERKAS & WAKTU MASUK" to colDocW
            )
            headers.forEachIndexed { idx, (label, w) ->
                if (idx > 0) canvas.drawLine(cx, y, cx, y + thH, borderPaint)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = label,
                    x = cx + 4f,
                    y = y + 13f,
                    maxWidth = w - 8f,
                    basePaint = colHeaderPaint,
                    initialFontSize = 7.6f,
                    minFontSize = 6.0f
                )
                cx += w
            }
            return y + thH
        }

        var indexPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create())
        setActivePage(indexPage)
        var y = startIndexPage(indexPage.canvas, isContinuation = false)
        val maxBodyY = PAGE_HEIGHT - 44f

        attachments.forEachIndexed { idx, resolved ->
            val item = resolved.item
            val noText = "${idx + 1}"
            val senderText = "${item.senderSummary}\n(${item.jenisPelaporLabel})"
            val nomorText = "No: ${item.nomorSurat}\nTgl: ${item.tanggalSuratLabel}"
            val perihalText = item.perihalSurat
            val renderStatus = if (resolved.pageBitmaps.isNotEmpty()) {
                "Dilampirkan (${resolved.pageBitmaps.size} hal.)"
            } else {
                "Tautan / Menunggu sinkron"
            }
            val docText = "${item.fileName}\n${item.submittedDateFormatted}\n$renderStatus"

            fun buildCellLayout(text: String, colW: Float): StaticLayout {
                val safeW = (colW - 8f).toInt().coerceAtLeast(24)
                val normalized = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(text)
                return StaticLayout.Builder
                    .obtain(normalized, 0, normalized.length, cellTextPaint, safeW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(1.2f, 1.05f)
                    .setIncludePad(false)
                    .setMaxLines(4)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build()
            }

            val lNo = buildCellLayout(noText, colNoW)
            val lSender = buildCellLayout(senderText, colSenderW)
            val lNomor = buildCellLayout(nomorText, colNomorW)
            val lPerihal = buildCellLayout(perihalText, colPerihalW)
            val lDoc = buildCellLayout(docText, colDocW)
            val rowH = maxOf(lNo.height, lSender.height, lNomor.height, lPerihal.height, lDoc.height).toFloat() + 10f

            if (y + rowH > maxBodyY) {
                drawPageFooter(indexPage.canvas, settings)
                pdfDocument.finishPage(indexPage)
                setActivePage(null)

                indexPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create())
                setActivePage(indexPage)
                y = startIndexPage(indexPage.canvas, isContinuation = true)
            }

            val rowBg = if (idx % 2 == 1) rowAltBgPaint else whiteFillPaint
            indexPage.canvas.drawRect(margin, y, margin + contentWidth, y + rowH, rowBg)
            indexPage.canvas.drawRect(margin, y, margin + contentWidth, y + rowH, borderPaint)

            val cols = listOf(
                lNo to colNoW,
                lSender to colSenderW,
                lNomor to colNomorW,
                lPerihal to colPerihalW,
                lDoc to colDocW
            )
            var cx = margin
            cols.forEachIndexed { colIdx, (layout, w) ->
                if (colIdx > 0) indexPage.canvas.drawLine(cx, y, cx, y + rowH, borderPaint)
                indexPage.canvas.save()
                indexPage.canvas.translate(cx + 4f, y + 5f)
                layout.draw(indexPage.canvas)
                indexPage.canvas.restore()
                cx += w
            }
            y += rowH
        }

        drawPageFooter(indexPage.canvas, settings)
        pdfDocument.finishPage(indexPage)
        setActivePage(null)

        // 2. Halaman Konten Asli Setiap Dokumen (Foto JPG/PNG & Halaman PDF)
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            isDither = true
        }
        val whiteMattePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val metaCardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(240, 253, 250)
            style = Paint.Style.FILL
        }
        val metaTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 118, 110)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 9.5f
            }
        )
        val metaLinePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textSize = 8.0f
            }
        )

        attachments.forEachIndexed { docIdx, resolved ->
            val item = resolved.item
            val totalDocPages = resolved.pageBitmaps.size
            resolved.pageBitmaps.forEachIndexed { bmpIdx, bmp ->
                if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return@forEachIndexed
                val attPage = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum++).create()
                )
                setActivePage(attPage)
                val canvas = attPage.canvas

                val metaTop = margin
                val metaH = 54f
                canvas.drawRect(margin, metaTop, margin + contentWidth, metaTop + metaH, metaCardBgPaint)
                canvas.drawRect(margin, metaTop, margin + contentWidth, metaTop + metaH, borderPaint)

                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = "LAMPIRAN DOKUMEN #${docIdx + 1} (${bmpIdx + 1}/$totalDocPages) — ${item.senderSummary}",
                    x = margin + 8f,
                    y = metaTop + 15f,
                    maxWidth = contentWidth - 16f,
                    basePaint = metaTitlePaint,
                    initialFontSize = 9.5f,
                    minFontSize = 7.4f
                )
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = "No. Surat: ${item.nomorSurat} • Tgl Surat: ${item.tanggalSuratLabel} • Perihal: ${item.perihalSurat}",
                    x = margin + 8f,
                    y = metaTop + 30f,
                    maxWidth = contentWidth - 16f,
                    basePaint = metaLinePaint,
                    initialFontSize = 8.0f,
                    minFontSize = 6.5f
                )
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = "Berkas: ${item.fileName} • Disampaikan: ${item.submittedDateFormatted} (Tanggal Laporan: $reportDateLabel)",
                    x = margin + 8f,
                    y = metaTop + 44f,
                    maxWidth = contentWidth - 16f,
                    basePaint = metaLinePaint,
                    initialFontSize = 7.8f,
                    minFontSize = 6.4f
                )

                val docRect = RectF(
                    margin,
                    metaTop + metaH + 8f,
                    margin + contentWidth,
                    PAGE_HEIGHT - 38f
                )
                canvas.drawRect(docRect, whiteMattePaint)
                val innerRect = RectF(
                    docRect.left + 4f,
                    docRect.top + 4f,
                    docRect.right - 4f,
                    docRect.bottom - 4f
                )
                val srcW = bmp.width.toFloat().coerceAtLeast(1f)
                val srcH = bmp.height.toFloat().coerceAtLeast(1f)
                val dstW = innerRect.width().coerceAtLeast(1f)
                val dstH = innerRect.height().coerceAtLeast(1f)
                val scale = minOf(dstW / srcW, dstH / srcH)
                val drawW = srcW * scale
                val drawH = srcH * scale
                val left = innerRect.left + (dstW - drawW) / 2f
                val top = innerRect.top + (dstH - drawH) / 2f
                canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), bitmapPaint)
                canvas.drawRect(docRect, borderPaint)

                drawPageFooter(canvas, settings)
                pdfDocument.finishPage(attPage)
                setActivePage(null)
            }
        }
        return pageNum
    }

    private fun buildMinimalValidPdfFallback(laporan: LaporanHarianEntity): ByteArray {
        val isSandbox = com.example.training.SandboxTrainingManager.isSandboxModeActive() ||
            laporan.lokasi.contains("[SIMULASI", ignoreCase = true)
        val watermarkLine = if (isSandbox) {
            com.example.training.SandboxTrainingManager.WATERMARK_HEADER_TEXT
        } else {
            "DOKUMEN RESMI PUSDALOPS-PB BPBD KABUPATEN MUKOMUKO"
        }
        val content = buildString {
            append("%PDF-1.4\n")
            append("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n")
            append("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n")
            append("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >> endobj\n")
            val textStream = "BT /F1 11 Tf 36 800 Td (${DocumentSettings.DEFAULT_KOP_LINE_1}) Tj 0 -14 Td (${DocumentSettings.DEFAULT_KOP_LINE_2}) Tj 0 -12 Td (${DocumentSettings.DEFAULT_KOP_LINE_3}) Tj 0 -12 Td (${DocumentSettings.DEFAULT_KOP_ADDRESS}) Tj 0 -20 Td ($watermarkLine - ${laporan.jenisBencana} - ${laporan.lokasi}) Tj ET"
            append("4 0 obj << /Length ${textStream.length} >> stream\n$textStream\nendstream endobj\n")
            append("trailer << /Root 1 0 R >>\n")
            append("%%EOF\n")
        }
        return content.toByteArray(Charsets.UTF_8)
    }

    internal fun drawPage1(
        context: Context,
        canvas: Canvas,
        laporan: LaporanHarianEntity,
        listLog: List<LogKomunikasiEntity>,
        mapBitmap: Bitmap?,
        evidencePhotoBitmap: Bitmap? = null,
        settings: DocumentSettings,
        approvedTteRecords: List<com.example.model.SignatureRequestRecord> = emptyList(),
        onOperatorSlotAnchor: ((TteSignaturePlacementStandard.StandardSignatureSlotAnchor) -> Unit)? = null
    ) {
        val margin = PAGE_MARGIN
        val contentWidth = PAGE_WIDTH - (margin * 2f)

        val koordinatTampil = laporan.koordinat.ifBlank { "-2.5830, 101.1240" }
        val lokasiTampil = laporan.lokasiBencana.ifBlank { "Wilayah Kabupaten Mukomuko" }
        val rawCuaca = laporan.cuacaSaatKejadian.trim().ifBlank { laporan.kondisiCuaca.trim() }
        val cuacaTerformat = if (
            rawCuaca.isBlank() ||
            rawCuaca == "-" ||
            rawCuaca.equals("Data cuaca tidak tersedia", ignoreCase = true)
        ) {
            "Data cuaca tidak tersedia"
        } else {
            rawCuaca.removePrefix("Kondisi Cuaca:").trim()
        }

        // 1. Kop Surat Resmi (HANYA di Halaman 1, teks header dari DocumentSettings)
        var y = ReportExporter.drawKopSuratResmi(
            context = context,
            canvas = canvas,
            pageWidth = PAGE_WIDTH,
            margin = margin,
            pageNumber = 1,
            documentSettings = settings
        )

        // 2. Judul Laporan, Nomor Resmi (Permendagri 1/2023 & 83/2022) & Paragraf Pengantar
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val docNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val officialReportNumber = approvedTteRecords
            .firstOrNull { it.nomorSurat.isNotBlank() }
            ?.nomorSurat
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: resolveOfficialDailyReportNumber(context, laporan)

        y += 4f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "LAPORAN HARIAN PUSDALOPS",
            x = PAGE_WIDTH / 2f,
            y = y,
            maxWidth = contentWidth,
            basePaint = titlePaint,
            initialFontSize = 11.5f,
            minFontSize = 8.5f
        )
        y += 10.5f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Nomor : $officialReportNumber",
            x = PAGE_WIDTH / 2f,
            y = y,
            maxWidth = contentWidth,
            basePaint = docNumberPaint,
            initialFontSize = 8.6f,
            minFontSize = 6.8f
        )
        y += 8.5f

        val introText =
            "Dilaporkan kejadian alam dan bencana di Kabupaten Mukomuko pukul 08.00 WIB sampai dengan pukul 08.00 WIB, yang diperoleh Pusdalops-PB BPBD Kabupaten Mukomuko sebagai berikut :"
        val bodyTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.2f
        }
        val introLayout = StaticLayout.Builder
            .obtain(introText, 0, introText.length, bodyTextPaint, contentWidth.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.05f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(margin, y)
        introLayout.draw(canvas)
        canvas.restore()
        y += introLayout.height + 7f

        // 3. Bagian I: Kejadian Bencana
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("I. Kejadian Bencana", margin, y + 8f, sectionTitlePaint)
        y += 12f

        val infoRows = listOf(
            "Jenis Bencana" to laporan.jenisBencana.ifBlank { "-" },
            "Tanggal / Waktu" to "${laporan.tanggalKejadian.ifBlank { "-" }} / ${laporan.waktuKejadian.ifBlank { "-" }}",
            "Lokasi Kejadian" to lokasiTampil,
            "Kondisi Cuaca" to "Kondisi Cuaca: $cuacaTerformat",
            "Koordinat" to koordinatTampil,
            "Kedalaman" to laporan.kedalaman.ifBlank { "-" },
            "Cakupan Dampak" to laporan.cakupanDampak.ifBlank { "-" },
            "Upaya Dilakukan" to laporan.upayaDilakukan.ifBlank { "-" },
            "Kondisi Mutakhir" to laporan.kondisiMutakhir.ifBlank { "-" },
            "Korban" to "Luka: ${laporan.korbanLuka} Org, Meninggal: ${laporan.korbanMeninggal} Org",
            "Kerusakan" to laporan.kerusakan.ifBlank { "-" },
            "Penyebab" to laporan.penyebab.ifBlank { "-" },
            "Sumber Informasi" to laporan.sumberInformasi.ifBlank { "-" }
        )

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = settings.bodyFontSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = settings.bodyFontSize
        }

        val labelColWidth = contentWidth * 0.28f
        val valueColWidth = contentWidth - labelColWidth
        val valueInnerWidth = (valueColWidth - 10f).toInt().coerceAtLeast(40)

        for ((label, rawValue) in infoRows) {
            if (label == "Cakupan Dampak") {
                val structuredLines = CakupanDampakFormatter.toPdfLines(
                    rawCakupanDampak = rawValue,
                    fallbackLokasi = lokasiTampil
                )
                val blockLayouts = structuredLines.map { lineText ->
                    val safeLine = lineText.trim().ifEmpty { "-" }
                    StaticLayout.Builder
                        .obtain(safeLine, 0, safeLine.length, valuePaint, valueInnerWidth)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(0.8f, 1.04f)
                        .setIncludePad(false)
                        .build()
                }
                val itemGap = 3.5f
                val totalTextHeight = blockLayouts.sumOf { it.height }.toFloat() +
                    (if (blockLayouts.size > 1) itemGap * (blockLayouts.size - 1) else 0f)
                val rowHeight = max(16.5f, totalTextHeight + 7f)

                canvas.drawRect(margin, y, margin + labelColWidth, y + rowHeight, borderPaint)
                canvas.drawRect(margin + labelColWidth, y, margin + contentWidth, y + rowHeight, borderPaint)

                canvas.drawText(label, margin + 5f, y + 10.5f, labelPaint)
                var blockY = y + 3.5f
                blockLayouts.forEachIndexed { idx, layout ->
                    canvas.save()
                    canvas.translate(margin + labelColWidth + 5f, blockY)
                    layout.draw(canvas)
                    canvas.restore()
                    blockY += layout.height + if (idx < blockLayouts.lastIndex) itemGap else 0f
                }

                y += rowHeight
            } else {
                val cleanValue = rawValue.replace("\r\n", " ").replace("\r", " ").replace("\n", " ").trim().ifEmpty { "-" }
                val allowExtendedLines = label == "Lokasi Kejadian" ||
                    label == "Upaya Dilakukan" ||
                    label == "Kondisi Mutakhir" ||
                    label == "Kerusakan" ||
                    label == "Penyebab" ||
                    label == "Sumber Informasi"
                val maxAllowedLines = if (allowExtendedLines) 5 else 3
                var fittedFontSize = valuePaint.textSize
                val minTableFont = settings.minFontSize.coerceAtLeast(6.0f)
                var valLayout: StaticLayout
                while (true) {
                    val trialPaint = TextPaint(valuePaint).apply { textSize = fittedFontSize }
                    valLayout = StaticLayout.Builder
                        .obtain(cleanValue, 0, cleanValue.length, trialPaint, valueInnerWidth)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(0.5f, 1.03f)
                        .setIncludePad(false)
                        .build()
                    if (valLayout.lineCount <= maxAllowedLines || fittedFontSize <= minTableFont) {
                        break
                    }
                    fittedFontSize = (fittedFontSize - 0.35f).coerceAtLeast(minTableFont)
                }
                val rowHeight = max(14.5f, valLayout.height + 6f)

                canvas.drawRect(margin, y, margin + labelColWidth, y + rowHeight, borderPaint)
                canvas.drawRect(margin + labelColWidth, y, margin + contentWidth, y + rowHeight, borderPaint)

                canvas.drawText(label, margin + 5f, y + 10f, labelPaint)
                canvas.save()
                canvas.translate(margin + labelColWidth + 5f, y + 3f)
                valLayout.draw(canvas)
                canvas.restore()

                y += rowHeight
            }
        }

        // 4. Bagian II: Peta Lokasi Kejadian & Foto Bukti GPS Laporan Warga (Selalu 2 Kolom Bersebelahan)
        val hasEvidencePhoto = evidencePhotoBitmap != null && !evidencePhotoBitmap.isRecycled &&
            evidencePhotoBitmap.width > 1 && evidencePhotoBitmap.height > 1
        y += 6f
        canvas.drawText(
            "II. Peta Lokasi Kejadian & Foto Bukti Dokumentasi Lapangan (GPS)",
            margin,
            y + 8f,
            sectionTitlePaint
        )
        y += 11f

        // Jaga keseimbangan vertikal Halaman 1 agar Bagian III & Tanda Tangan Operator (ukuran proporsional SPT) selalu muat rapi di A4
        val reservedForSection3AndFooter = 212f
        val availableForMapContainer = (PAGE_HEIGHT - reservedForSection3AndFooter - y)
        val mapContainerHeight = availableForMapContainer.coerceIn(106f, 136f)
        val mapContainerRect = RectF(margin, y, margin + contentWidth, y + mapContainerHeight)
        val mapContainerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val mapContainerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        canvas.drawRoundRect(mapContainerRect, 4f, 4f, mapContainerBgPaint)
        canvas.drawRoundRect(mapContainerRect, 4f, 4f, mapContainerBorderPaint)

        val thinFramePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
        }
        val whiteFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val resolvedMapBitmap = if (mapBitmap != null && !mapBitmap.isRecycled && mapBitmap.width > 1 && mapBitmap.height > 1) {
            mapBitmap
        } else {
            val fallbackLatLng = extractLatLng(koordinatTampil)
            generateSatelliteMapBitmapFallback(
                context = context,
                lat = fallbackLatLng?.first ?: "-2.5830",
                lng = fallbackLatLng?.second ?: "101.1240",
                lokasiLabel = lokasiTampil
            )
        }

        val colGap = 12f
        val innerPadH = 8f
        val pairColWidth = (contentWidth - (innerPadH * 2f) - colGap) / 2f
        val frameHeight = (mapContainerHeight - 26f).coerceAtLeast(80f)
        val frameTop = y + 6f

        val leftMapRect = RectF(
            margin + innerPadH,
            frameTop,
            margin + innerPadH + pairColWidth,
            frameTop + frameHeight
        )
        val rightPhotoLeft = leftMapRect.right + colGap
        val rightPhotoRect = RectF(
            rightPhotoLeft,
            frameTop,
            rightPhotoLeft + pairColWidth,
            frameTop + frameHeight
        )

        // Kolom Kiri: Peta Lokasi Kejadian (Citra Satelit & GIS)
        canvas.drawRect(leftMapRect, whiteFillPaint)
        val innerMapRect = RectF(
            leftMapRect.left + 1.5f,
            leftMapRect.top + 1.5f,
            leftMapRect.right - 1.5f,
            leftMapRect.bottom - 1.5f
        )
        canvas.drawBitmap(resolvedMapBitmap, null, innerMapRect, bitmapPaint)
        canvas.drawRect(leftMapRect, thinFramePaint)
        canvas.drawText(
            "Peta Lokasi Kejadian (Citra Satelit & GIS)",
            leftMapRect.centerX(),
            leftMapRect.bottom + 12f,
            captionPaint
        )

        // Kolom Kanan: Foto GPS Bukti Laporan dari Warga (bersebelahan dengan Peta)
        canvas.drawRect(rightPhotoRect, whiteFillPaint)
        val innerPhotoRect = RectF(
            rightPhotoRect.left + 1.5f,
            rightPhotoRect.top + 1.5f,
            rightPhotoRect.right - 1.5f,
            rightPhotoRect.bottom - 1.5f
        )
        if (hasEvidencePhoto && evidencePhotoBitmap != null) {
            drawBitmapFitCenter(canvas, evidencePhotoBitmap, innerPhotoRect, bitmapPaint)
        } else {
            val placeholderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }
            val placeholderTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val placeholderSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 7.2f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawRect(innerPhotoRect, placeholderBg)
            canvas.drawText(
                "FOTO BUKTI GPS LAPORAN WARGA",
                innerPhotoRect.centerX(),
                innerPhotoRect.centerY() - 6f,
                placeholderTitle
            )
            canvas.drawText(
                "Belum ada foto bukti GPS warga terlampir",
                innerPhotoRect.centerX(),
                innerPhotoRect.centerY() + 7f,
                placeholderSub
            )
            canvas.drawText(
                "Koordinat: $koordinatTampil",
                innerPhotoRect.centerX(),
                innerPhotoRect.centerY() + 19f,
                placeholderSub
            )
        }
        canvas.drawRect(rightPhotoRect, thinFramePaint)
        canvas.drawText(
            "Foto Bukti Laporan Warga (Terverifikasi GPS)",
            rightPhotoRect.centerX(),
            rightPhotoRect.bottom + 12f,
            captionPaint
        )

        y += mapContainerHeight + 5f

        // 5. Bagian III: Komunikasi Pelaporan ke BPBD / BNPB
        canvas.drawText("III. Komunikasi Pelaporan ke BPBD / BNPB", margin, y + 8f, sectionTitlePaint)
        y += 12f

        val logColWeights = floatArrayOf(0.15f, 0.25f, 0.25f, 0.35f)
        val logHeaders = arrayOf("WAKTU", "DARI (STATION ID)", "TUJUAN (STATION ID)", "SUBJEK / PESAN")
        val tableHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            style = Paint.Style.FILL
        }
        val tableHeaderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val logHeaderHeight = 16f
        var colX = margin
        for (i in logHeaders.indices) {
            val colW = contentWidth * logColWeights[i]
            canvas.drawRect(colX, y, colX + colW, y + logHeaderHeight, tableHeaderBgPaint)
            canvas.drawRect(colX, y, colX + colW, y + logHeaderHeight, borderPaint)
            canvas.drawText(logHeaders[i], colX + colW / 2f, y + 11f, tableHeaderTextPaint)
            colX += colW
        }
        y += logHeaderHeight

        val desiredOperatorRowH = 122f
        val maxLogBottomY = PAGE_HEIGHT - 32f - desiredOperatorRowH - 2f

        if (listLog.isEmpty()) {
            val emptyRowH = 18f
            canvas.drawRect(margin, y, margin + contentWidth, y + emptyRowH, borderPaint)
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.0f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Tidak ada catatan komunikasi", PAGE_WIDTH / 2f, y + 12f, emptyPaint)
            y += emptyRowH
        } else {
            val maxLogRows = listLog.take(4)
            for (log in maxLogRows) {
                val cells = arrayOf(
                    log.waktu.ifBlank { "-" },
                    log.stationIdFrom.ifBlank { "-" },
                    log.stationIdTo.ifBlank { "-" },
                    log.subjek.ifBlank { "-" }
                )
                val cellLayouts = Array(cells.size) { i ->
                    val colW = contentWidth * logColWeights[i]
                    StaticLayout.Builder
                        .obtain(cells[i], 0, cells[i].length, valuePaint, (colW - 8f).toInt().coerceAtLeast(24))
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setIncludePad(false)
                        .build()
                }
                val rowH = max(15.5f, (cellLayouts.maxOfOrNull { it.height } ?: 10) + 5f)
                if (y + rowH > maxLogBottomY) break
                var cellX = margin
                for (i in cells.indices) {
                    val colW = contentWidth * logColWeights[i]
                    canvas.drawRect(cellX, y, cellX + colW, y + rowH, borderPaint)
                    canvas.save()
                    canvas.translate(cellX + 4f, y + (rowH - cellLayouts[i].height) / 2f)
                    cellLayouts[i].draw(canvas)
                    canvas.restore()
                    cellX += colW
                }
                y += rowH
            }
        }

        // Baris Paling Bawah Bagian III: Kolom Identitas & Tanda Tangan Operator Pusdalops
        // Ukuran & proporsi kolom tanda tangan disamakan persis dengan SPT Tindak Lanjut Laporan Warga (tinggi 122 pt, QR 54 pt)
        val availableSigH = PAGE_HEIGHT - 30f - y
        val operatorRowH = minOf(desiredOperatorRowH, availableSigH).coerceAtLeast(96f)
        if (y + operatorRowH <= PAGE_HEIGHT - 26f) {
            val leftInfoW = contentWidth * 0.52f
            val rightSigW = contentWidth - leftInfoW
            canvas.drawRect(margin, y, margin + leftInfoW, y + operatorRowH, borderPaint)
            canvas.drawRect(margin + leftInfoW, y, margin + contentWidth, y + operatorRowH, borderPaint)

            val resolvedOperator = resolveOperatorIdentityForLaporan(context, laporan, settings)
            val resolvedStation = laporan.stationId.ifBlank { "PUSDALOPS-MM-01" }

            val infoTopPad = 20f
            val infoBottomPad = 14f
            val infoLineStep = ((operatorRowH - infoTopPad - infoBottomPad) / 3f).coerceIn(18f, 26f)
            val line1Y = y + infoTopPad
            val line2Y = line1Y + infoLineStep
            val line3Y = line2Y + infoLineStep
            val line4Y = (line3Y + infoLineStep).coerceAtMost(y + operatorRowH - 10f)

            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Stasiun Pelapor : $resolvedStation",
                x = margin + 6f,
                y = line1Y,
                maxWidth = leftInfoW - 12f,
                basePaint = labelPaint,
                initialFontSize = settings.bodyFontSize,
                minFontSize = settings.minFontSize
            )
            val isOfficialSession = DocumentSettingsRepository.isOfficialOfficerSessionActive(context)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = ReportExporter.resolveOfficerMetaTextForMode(
                    context = context,
                    officialText = "Petugas / Operator : ${resolvedOperator.fullName} (${resolvedOperator.nipLine})",
                    publicModeText = "Akses Publik : Mode Warga • Pusdalops-PB BPBD Kab. Mukomuko"
                ),
                x = margin + 6f,
                y = line2Y,
                maxWidth = leftInfoW - 12f,
                basePaint = valuePaint,
                initialFontSize = settings.bodyFontSize,
                minFontSize = settings.minFontSize
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Tanggal Surat / Terima : ${laporan.tanggalSurat.ifBlank { "-" }} / ${laporan.tanggalTerima.ifBlank { "-" }}",
                x = margin + 6f,
                y = line3Y,
                maxWidth = leftInfoW - 12f,
                basePaint = valuePaint,
                initialFontSize = settings.bodyFontSize,
                minFontSize = settings.minFontSize
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Status Berita : Terverifikasi Pusdalops-PB BPBD Kab. Mukomuko",
                x = margin + 6f,
                y = line4Y,
                maxWidth = leftInfoW - 12f,
                basePaint = valuePaint,
                initialFontSize = settings.bodyFontSize,
                minFontSize = settings.minFontSize
            )

            // Kolom Tanda Tangan Operator Pusdalops dengan proporsi standar SPT Tindak Lanjut Laporan Warga
            val sigCenterX = margin + leftInfoW + (rightSigW / 2f)
            val sigMaxTextW = (rightSigW - 16f).coerceAtLeast(120f)
            val sptRoleBoldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    textSize = 9.0f
                }
            )
            val sptRoleSubPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                    textSize = 8.6f
                }
            )
            val sptNamePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    isUnderlineText = true
                    textAlign = Paint.Align.CENTER
                    textSize = 9.4f
                }
            )
            val sptNipPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                    textSize = 8.8f
                }
            )
            val sptQrCaptionPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    textSize = 6.8f
                }
            )

            val role1Y = y + 14f
            val role2Y = y + 25.5f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Operator Pusdalops",
                x = sigCenterX,
                y = role1Y,
                maxWidth = sigMaxTextW,
                basePaint = sptRoleBoldPaint,
                initialFontSize = 9.0f,
                minFontSize = 6.8f
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Pusdalops-PB BPBD Mukomuko",
                x = sigCenterX,
                y = role2Y,
                maxWidth = sigMaxTextW,
                basePaint = sptRoleSubPaint,
                initialFontSize = 8.6f,
                minFontSize = 6.5f
            )

            val signatoriesForPage1 = DocumentSettingsRepository.resolveSignatories(context, settings)
            val koordSig = signatoriesForPage1[DocumentSettings.SLOT_KOORD_ADMIN]
            val manajerSig = signatoriesForPage1[DocumentSettings.SLOT_MANAJER_PUSDALOPS]
            val supervisorSig = signatoriesForPage1[DocumentSettings.SLOT_SUPERVISOR]
            val pengawasSig = signatoriesForPage1[DocumentSettings.SLOT_PENGAWAS]
            val cleanOpNip = resolvedOperator.nip
            val approvedOpTte = approvedTteRecords.firstOrNull { rec ->
                rec.isApproved && rec.docId.isNotBlank() &&
                    resolveSignatorySlotForTte(
                        record = rec,
                        koordAdmin = koordSig,
                        manajerPusdalops = manajerSig,
                        pengawasKalaksa = pengawasSig,
                        operatorNip = resolvedOperator.nipLine,
                        supervisorPusdalops = supervisorSig
                    ) == DocumentSettings.SLOT_OPERATOR
            } ?: approvedTteRecords.firstOrNull { rec ->
                rec.isApproved && rec.docId.isNotBlank() && (
                    (cleanOpNip.isNotBlank() &&
                        com.example.model.SignatureRequestRecord.normalizeNip(rec.targetSignatory) == cleanOpNip &&
                        !rec.targetSignatoryJabatan.contains("supervisor", ignoreCase = true) &&
                        !rec.targetSignatoryJabatan.contains("manajer", ignoreCase = true) &&
                        !rec.targetSignatoryJabatan.contains("koord", ignoreCase = true) &&
                        !rec.targetSignatoryJabatan.contains("kepala pelaksana", ignoreCase = true))
                    )
            }

            val nipBaselineY = y + operatorRowH - 6.5f
            val nameBaselineY = nipBaselineY - 12.0f
            val topBound = role2Y + 4f
            val bottomBound = nameBaselineY - 10f
            onOperatorSlotAnchor?.invoke(
                TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                    slotTag = TteSignaturePlacementStandard.SLOT_PAGE1_OPERATOR,
                    pageIndex = 0,
                    centerXPt = sigCenterX,
                    topPt = topBound,
                    bottomPt = bottomBound,
                    maxWidthPt = sigMaxTextW,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
                )
            )
            if (isOfficialSession && approvedOpTte != null) {
                TteSignaturePlacementStandard.drawQrCenteredInBounds(
                    canvas = canvas,
                    centerXPt = sigCenterX,
                    topPt = topBound,
                    bottomPt = bottomBound,
                    maxWidthPt = sigMaxTextW,
                    verifyUrl = QrCodeGenerator.buildVerifyUrl(approvedOpTte.docId),
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
                )
            }

            if (isOfficialSession) {
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = resolvedOperator.fullName,
                    x = sigCenterX,
                    y = nameBaselineY,
                    maxWidth = sigMaxTextW,
                    basePaint = sptNamePaint,
                    initialFontSize = 9.4f,
                    minFontSize = 6.8f
                )
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = resolvedOperator.nipLine,
                    x = sigCenterX,
                    y = nipBaselineY,
                    maxWidth = sigMaxTextW,
                    basePaint = sptNipPaint,
                    initialFontSize = 8.8f,
                    minFontSize = 6.5f
                )
            } else {
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = "Dokumen Informasi Publik",
                    x = sigCenterX,
                    y = nameBaselineY,
                    maxWidth = sigMaxTextW,
                    basePaint = sptRoleBoldPaint,
                    initialFontSize = 8.4f,
                    minFontSize = 6.5f
                )
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = "Diunduh melalui Mode Warga",
                    x = sigCenterX,
                    y = nipBaselineY,
                    maxWidth = sigMaxTextW,
                    basePaint = sptNipPaint,
                    initialFontSize = 7.8f,
                    minFontSize = 6.2f
                )
            }
            y += operatorRowH
        }

        drawPageFooter(canvas, settings)
    }

    internal fun drawPage2(
        context: Context,
        canvas: Canvas,
        laporan: LaporanHarianEntity,
        listLogistik: List<DistribusiLogistikEntity>,
        trcProofPhotoBitmap: Bitmap?,
        settings: DocumentSettings,
        approvedTteRecords: List<com.example.model.SignatureRequestRecord> = emptyList(),
        onPyramidAnchors: ((List<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>) -> Unit)? = null
    ): Boolean {
        val margin = PAGE_MARGIN
        val contentWidth = PAGE_WIDTH - (margin * 2f)

        // Halaman 2 dimulai langsung dari konten TANPA Kop Surat
        var y = ReportExporter.drawKopSuratResmi(
            context = context,
            canvas = canvas,
            pageWidth = PAGE_WIDTH,
            margin = margin,
            pageNumber = 2,
            documentSettings = settings
        )

        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.5f
        }

        y += 8f
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "IV. Distribusi Logistik / Aset Bantuan", margin, y, sectionTitlePaint)
        y += 14f
        PdfTextAutoShrinkHelper.drawPdfText(
            canvas,
            "Daftar penyaluran logistik darurat dan aset bantuan penanggulangan bencana pada kejadian ini:",
            margin,
            y,
            subtitlePaint
        )
        y += 10f

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val tableHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            style = Paint.Style.FILL
        }
        val tableHeaderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cellTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.2f
            },
            letterSpacingEm = 0.03f
        )
        val cellCenterPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.2f
                textAlign = Paint.Align.CENTER
            },
            letterSpacingEm = 0.03f
        )

        val logistikWeights = floatArrayOf(0.08f, 0.32f, 0.14f, 0.16f, 0.30f)
        val logistikHeaders = arrayOf("NO", "NAMA BARANG / ASET BANTUAN", "JUMLAH", "SATUAN", "KETERANGAN")
        val headerHeight = 20f

        var colX = margin
        for (i in logistikHeaders.indices) {
            val colW = contentWidth * logistikWeights[i]
            canvas.drawRect(colX, y, colX + colW, y + headerHeight, tableHeaderBgPaint)
            canvas.drawRect(colX, y, colX + colW, y + headerHeight, borderPaint)
            PdfTextAutoShrinkHelper.drawPdfText(canvas, logistikHeaders[i], colX + colW / 2f, y + 13f, tableHeaderTextPaint)
            colX += colW
        }
        y += headerHeight

        if (listLogistik.isEmpty()) {
            val emptyRowH = 22f
            canvas.drawRect(margin, y, margin + contentWidth, y + emptyRowH, borderPaint)
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.5f
                textAlign = Paint.Align.CENTER
            }
            PdfTextAutoShrinkHelper.drawPdfText(
                canvas,
                "Belum ada distribusi logistik / aset bantuan yang dicatat",
                PAGE_WIDTH / 2f,
                y + 14f,
                emptyPaint
            )
            y += emptyRowH
        } else {
            listLogistik.forEachIndexed { index, item ->
                val w0 = contentWidth * logistikWeights[0]
                val w1 = contentWidth * logistikWeights[1]
                val w2 = contentWidth * logistikWeights[2]
                val w3 = contentWidth * logistikWeights[3]
                val w4 = contentWidth * logistikWeights[4]
                val nama = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(item.namaBarang.ifBlank { "-" })
                val ket = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(item.keterangan.ifBlank { "-" })
                val namaLayout = StaticLayout.Builder
                    .obtain(nama, 0, nama.length, cellTextPaint, (w1 - 10f).toInt().coerceAtLeast(30))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setIncludePad(false)
                    .build()
                val ketLayout = StaticLayout.Builder
                    .obtain(ket, 0, ket.length, cellTextPaint, (w4 - 10f).toInt().coerceAtLeast(30))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setIncludePad(false)
                    .build()
                val rowH = max(19f, max(namaLayout.height, ketLayout.height) + 6f)
                if (y + rowH > PAGE_HEIGHT - 240f) return@forEachIndexed
                var cellX = margin
                val textCenterBaseline = y + (rowH / 2f) + 3f

                // Kolom 1: NO
                canvas.drawRect(cellX, y, cellX + w0, y + rowH, borderPaint)
                PdfTextAutoShrinkHelper.drawPdfText(canvas, "${index + 1}", cellX + w0 / 2f, textCenterBaseline, cellCenterPaint)
                cellX += w0

                // Kolom 2: NAMA BARANG
                canvas.drawRect(cellX, y, cellX + w1, y + rowH, borderPaint)
                canvas.save()
                canvas.translate(cellX + 5f, y + (rowH - namaLayout.height) / 2f)
                namaLayout.draw(canvas)
                canvas.restore()
                cellX += w1

                // Kolom 3: JUMLAH
                canvas.drawRect(cellX, y, cellX + w2, y + rowH, borderPaint)
                PdfTextAutoShrinkHelper.drawPdfText(canvas, item.jumlah.ifBlank { "0" }, cellX + w2 / 2f, textCenterBaseline, cellCenterPaint)
                cellX += w2

                // Kolom 4: SATUAN
                canvas.drawRect(cellX, y, cellX + w3, y + rowH, borderPaint)
                PdfTextAutoShrinkHelper.drawPdfText(canvas, item.satuan.ifBlank { "-" }, cellX + w3 / 2f, textCenterBaseline, cellCenterPaint)
                cellX += w3

                // Kolom 5: KETERANGAN
                canvas.drawRect(cellX, y, cellX + w4, y + rowH, borderPaint)
                canvas.save()
                canvas.translate(cellX + 5f, y + (rowH - ketLayout.height) / 2f)
                ketLayout.draw(canvas)
                canvas.restore()

                y += rowH
            }
        }

        // ==================== BAGIAN V: KOLOM KHUSUS PROOF OF WORK TRC & CATATAN LAPANGAN ====================
        // Ditempatkan terpisah di Halaman 2 agar Foto Capture Koordinat Satelit & Foto GPS Warga di Halaman 1
        // tidak tergencet atau mengecil, serta memberikan ruang proporsional bagi dokumentasi penanganan TRC.
        y += 18f
        PdfTextAutoShrinkHelper.drawPdfText(
            canvas,
            "V. Dokumentasi Bukti Tindak Lanjut Lapangan (Proof of Work TRC) & Catatan Petugas",
            margin,
            y,
            sectionTitlePaint
        )
        y += 13f
        PdfTextAutoShrinkHelper.drawPdfText(
            canvas,
            "Dokumentasi penanganan lapangan Tim Reaksi Cepat (TRC) BPBD Kab. Mukomuko beserta catatan tindak lanjut petugas:",
            margin,
            y,
            subtitlePaint
        )
        y += 9f

        val proofColW = contentWidth * 0.48f
        val notesColW = contentWidth - proofColW
        val proofHeaderH = 18f
        val proofBodyH = 166f
        val proofBoxTop = y
        val proofBoxBottom = proofBoxTop + proofHeaderH + proofBodyH

        // Header Kolom Kiri (Foto Proof of Work TRC)
        val proofLeftHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(209, 250, 229)
            style = Paint.Style.FILL
        }
        val proofLeftHeaderText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawRect(margin, proofBoxTop, margin + proofColW, proofBoxTop + proofHeaderH, proofLeftHeaderBg)
        canvas.drawRect(margin, proofBoxTop, margin + proofColW, proofBoxTop + proofHeaderH, borderPaint)
        PdfTextAutoShrinkHelper.drawPdfText(
            canvas,
            "FOTO BUKTI TINDAK LANJUT TRC (PROOF OF WORK)",
            margin + proofColW / 2f,
            proofBoxTop + 12f,
            proofLeftHeaderText
        )

        // Header Kolom Kanan (Catatan Tindak Lanjut Petugas di Lapangan)
        canvas.drawRect(margin + proofColW, proofBoxTop, margin + contentWidth, proofBoxTop + proofHeaderH, tableHeaderBgPaint)
        canvas.drawRect(margin + proofColW, proofBoxTop, margin + contentWidth, proofBoxTop + proofHeaderH, borderPaint)
        PdfTextAutoShrinkHelper.drawPdfText(
            canvas,
            "CATATAN TINDAK LANJUT PETUGAS DI LAPANGAN",
            margin + proofColW + notesColW / 2f,
            proofBoxTop + 12f,
            tableHeaderTextPaint
        )

        // Kotak Isi Kiri: Foto Proof of Work (fit-center agar rasio foto & watermark GPS TRC tetap utuh)
        val bodyTop = proofBoxTop + proofHeaderH
        canvas.drawRect(margin, bodyTop, margin + proofColW, proofBoxBottom, borderPaint)
        val photoPad = 6f
        val photoCaptionH = 15f
        val photoTargetRect = RectF(
            margin + photoPad,
            bodyTop + photoPad,
            margin + proofColW - photoPad,
            proofBoxBottom - photoCaptionH
        )
        if (trcProofPhotoBitmap != null) {
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            drawBitmapFitCenter(canvas, trcProofPhotoBitmap, photoTargetRect, bitmapPaint)
            canvas.drawRect(photoTargetRect, borderPaint)
        } else {
            val placeholderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }
            val placeholderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.0f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawRect(photoTargetRect, placeholderBg)
            canvas.drawRect(photoTargetRect, borderPaint)
            PdfTextAutoShrinkHelper.drawPdfText(
                canvas,
                "Belum ada foto Proof of Work TRC terlampir",
                photoTargetRect.centerX(),
                photoTargetRect.centerY() + 3f,
                placeholderTextPaint
            )
        }
        val proofCaptionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            textAlign = Paint.Align.CENTER
        }
        PdfTextAutoShrinkHelper.drawPdfText(
            canvas,
            "Bukti Penanganan Lapangan TRC BPBD Kab. Mukomuko",
            margin + proofColW / 2f,
            proofBoxBottom - 4.5f,
            proofCaptionPaint
        )

        // Kotak Isi Kanan: Catatan Tindak Lanjut Petugas di Lapangan + Metadata Verifikasi
        val notesLeft = margin + proofColW
        canvas.drawRect(notesLeft, bodyTop, margin + contentWidth, proofBoxBottom, borderPaint)

        val metaFooterH = 28f
        val notesTextAreaHeight = proofBodyH - metaFooterH - 12f
        val rawFollowUpNotes = laporan.catatanTindakLanjutTrc.trim().ifBlank {
            if (trcProofPhotoBitmap != null) {
                "Tim Reaksi Cepat (TRC) BPBD Kab. Mukomuko telah melaksanakan tindak lanjut dan dokumentasi bukti penanganan langsung di lokasi kejadian."
            } else {
                "Belum ada catatan tindak lanjut khusus dari petugas di lapangan."
            }
        }
        val normalizedFollowUpNotes = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(rawFollowUpNotes)
        val notesAvailWidth = (notesColW - 14f).toInt().coerceAtLeast(60)
        var notesFontSize = 8.4f
        var notesLayout: StaticLayout
        while (true) {
            val notesBodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = notesFontSize
                },
                letterSpacingEm = 0.02f
            )
            notesLayout = StaticLayout.Builder
                .obtain(
                    normalizedFollowUpNotes,
                    0,
                    normalizedFollowUpNotes.length,
                    notesBodyPaint,
                    notesAvailWidth
                )
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2.0f, 1.0f)
                .setIncludePad(false)
                .build()
            if (notesLayout.height <= notesTextAreaHeight || notesFontSize <= 5.6f) {
                break
            }
            notesFontSize = (notesFontSize - 0.35f).coerceAtLeast(5.6f)
        }

        canvas.save()
        canvas.clipRect(notesLeft + 6f, bodyTop + 6f, margin + contentWidth - 6f, bodyTop + 6f + notesTextAreaHeight)
        canvas.translate(notesLeft + 7f, bodyTop + 7f)
        notesLayout.draw(canvas)
        canvas.restore()

        // Strip Metadata Bawah di Kolom Catatan Tindak Lanjut
        val metaTopY = proofBoxBottom - metaFooterH
        val metaBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        canvas.drawRect(notesLeft + 0.5f, metaTopY, margin + contentWidth - 0.5f, proofBoxBottom - 0.5f, metaBgPaint)
        canvas.drawLine(notesLeft, metaTopY, margin + contentWidth, metaTopY, borderPaint)

        val resolvedOp = resolveOperatorIdentityForLaporan(context, laporan, settings)
        val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.2f
        }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Dicatat Operator: ${resolvedOp.fullName} (${resolvedOp.nipLine})",
            x = notesLeft + 7f,
            y = metaTopY + 11f,
            maxWidth = notesColW - 14f,
            basePaint = metaLabelPaint,
            initialFontSize = 7.4f,
            minFontSize = 6.2f
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Titik Kejadian: ${laporan.koordinat.ifBlank { "-" }} • Status: Terdokumentasi",
            x = notesLeft + 7f,
            y = metaTopY + 22f,
            maxWidth = notesColW - 14f,
            basePaint = metaSubPaint,
            initialFontSize = 7.2f,
            minFontSize = 6.0f
        )

        y = proofBoxBottom

        // ==================== BAGIAN VI: SUMBER DATA RESMI & KALIBRASI TELEMETRI ====================
        // Dicetak apabila laporan memuat data resmi (CAP BMKG, Anomali 30 Hari, TMA Sungai,
        // Gempa Lokal Kab. Mukomuko, atau Status Kalibrasi Lapangan).
        val hasOfficialTelemetryData =
            laporan.referensiCapBmkg.isNotBlank() ||
                laporan.ringkasanAnomali30Hari.isNotBlank() ||
                laporan.ringkasanTmaSungai.isNotBlank() ||
                laporan.referensiGempaBmkg.isNotBlank() ||
                laporan.statusKalibrasiData.isNotBlank()

        if (hasOfficialTelemetryData && (y + 92f) <= (PAGE_HEIGHT - 44f)) {
            y += 14f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "VI. Sumber Data Resmi & Kalibrasi Telemetri (CAP BMKG • Anomali • TMA • Gempa Lokal Mukomuko)",
                x = margin,
                y = y,
                maxWidth = contentWidth,
                basePaint = sectionTitlePaint,
                initialFontSize = 9.2f,
                minFontSize = 7.4f
            )
            y += 7f

            val labelColW = contentWidth * 0.27f
            val valueColW = contentWidth - labelColW
            val telemetryHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(219, 234, 254)
                style = Paint.Style.FILL
            }
            val telemetryLabelBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }
            val telemetryHeaderText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 7.3f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val telemetryLabelText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 7.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val telemetryValuePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 7.2f
                },
                letterSpacingEm = 0.01f
            )

            val syncLabel = laporan.waktuSinkronDataResmi.trim().ifBlank { "-" }
            val telemetryRows = listOf(
                "CAP XML BMKG" to laporan.referensiCapBmkg.trim().ifBlank {
                    OfficialDailyTelemetryFormatter.NIHIL_CAP_BMKG
                },
                "Anomali 30 Hari" to laporan.ringkasanAnomali30Hari.trim().ifBlank {
                    OfficialDailyTelemetryFormatter.NIHIL_ANOMALI_30_HARI
                },
                "TMA Sungai Nyata" to laporan.ringkasanTmaSungai.trim().ifBlank {
                    OfficialDailyTelemetryFormatter.NIHIL_TMA_SUNGAI
                },
                "Gempa Lokal Mukomuko" to laporan.referensiGempaBmkg.trim().ifBlank {
                    OfficialDailyTelemetryFormatter.NIHIL_GEMPA_MUKOMUKO
                },
                "Kalibrasi & Sync" to "${laporan.statusKalibrasiData.trim().ifBlank { "-" }} (Sinkron: $syncLabel)"
            )

            val headerH = 14f
            canvas.drawRect(margin, y, margin + contentWidth, y + headerH, telemetryHeaderBg)
            canvas.drawRect(margin, y, margin + contentWidth, y + headerH, borderPaint)
            canvas.drawLine(margin + labelColW, y, margin + labelColW, y + headerH, borderPaint)
            PdfTextAutoShrinkHelper.drawPdfText(canvas, "SUMBER TELEMETRI", margin + 6f, y + 9.8f, telemetryHeaderText)
            PdfTextAutoShrinkHelper.drawPdfText(canvas, "DATA RESMI TERVALIDASI & CATATAN KALIBRASI", margin + labelColW + 6f, y + 9.8f, telemetryHeaderText)
            y += headerH

            val maxSectionBottomY = PAGE_HEIGHT - 44f
            val valueAvailW = (valueColW - 12f).toInt().coerceAtLeast(80)
            for ((rowLabel, rowValue) in telemetryRows) {
                val normalizedVal = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(rowValue)
                val valLayout = StaticLayout.Builder
                    .obtain(normalizedVal, 0, normalizedVal.length, telemetryValuePaint, valueAvailW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(1.0f, 1.08f)
                    .setIncludePad(false)
                    .setMaxLines(2)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build()
                val rowH = (valLayout.height + 7f).coerceIn(15f, 25f)
                if (y + rowH > maxSectionBottomY) break

                canvas.drawRect(margin, y, margin + labelColW, y + rowH, telemetryLabelBg)
                canvas.drawRect(margin, y, margin + labelColW, y + rowH, borderPaint)
                canvas.drawRect(margin + labelColW, y, margin + contentWidth, y + rowH, borderPaint)

                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = rowLabel,
                    x = margin + 6f,
                    y = y + 10.5f,
                    maxWidth = labelColW - 10f,
                    basePaint = telemetryLabelText,
                    initialFontSize = 7.2f,
                    minFontSize = 6.0f
                )

                canvas.save()
                canvas.translate(margin + labelColW + 6f, y + 3.5f)
                valLayout.draw(canvas)
                canvas.restore()

                y += rowH
            }
        }

        // Blok Tanda Tangan Pejabat (Perka BNPB No. 15 Tahun 2012 — Hanya 2 Pejabat:
        // 1. Operator Pusdalops pada Halaman 1; 2. Supervisor pada kolom kanan Halaman 2
        // di posisi blok TTE kolom kanan yang sudah ada).
        val sigStartY = y + 16f
        val estimatedSigBottomY = sigStartY + TteSignaturePlacementStandard.RESERVE_HEIGHT_SINGLE_STANDARD
        val canFitSignatureOnPage2 = estimatedSigBottomY <= PAGE_HEIGHT - 36f
        if (canFitSignatureOnPage2) {
            onPyramidAnchors?.invoke(
                TteSignaturePlacementStandard.buildDailyReportSupervisorAnchors(
                    pageIndex = 1,
                    pageWidth = PAGE_WIDTH,
                    startY = sigStartY,
                    margin = margin
                )
            )
            drawBlokTandaTanganSupervisor(
                context = context,
                canvas = canvas,
                pageWidth = PAGE_WIDTH,
                startY = sigStartY,
                margin = margin,
                settings = settings,
                approvedTteRecords = approvedTteRecords
            )
        }

        drawPageFooter(canvas, settings)
        return canFitSignatureOnPage2
    }

    /**
     * Menggambar Blok Tanda Tangan Supervisor Pusdalops-PB pada kolom kanan Halaman 2
     * sesuai Perka BNPB No. 15 Tahun 2012 (Lampiran hal. 39-41: hanya Operator & Supervisor),
     * mempertahankan posisi geometris blok TTE kolom kanan (`rightColCenterX`) yang sudah ada.
     */
    private fun drawBlokTandaTanganSupervisor(
        context: Context,
        canvas: Canvas,
        pageWidth: Int,
        startY: Float,
        margin: Float,
        settings: DocumentSettings,
        approvedTteRecords: List<com.example.model.SignatureRequestRecord> = emptyList()
    ) {
        val isOfficialSession = DocumentSettingsRepository.isOfficialOfficerSessionActive(context)
        val signatories = DocumentSettingsRepository.resolveSignatories(context, settings)
        val koordAdmin = signatories[DocumentSettings.SLOT_KOORD_ADMIN]
        val manajerPusdalops = signatories[DocumentSettings.SLOT_MANAJER_PUSDALOPS]
        val supervisorPusdalops = signatories[DocumentSettings.SLOT_SUPERVISOR]
        val pengawasKalaksa = signatories[DocumentSettings.SLOT_PENGAWAS]

        val approvedBySlot = HashMap<String, com.example.model.SignatureRequestRecord>()
        if (isOfficialSession) {
            approvedTteRecords.forEach { rec ->
                if (rec.isApproved && rec.docId.isNotBlank()) {
                    val slot = resolveSignatorySlotForTte(
                        record = rec,
                        koordAdmin = koordAdmin,
                        manajerPusdalops = manajerPusdalops,
                        pengawasKalaksa = pengawasKalaksa,
                        supervisorPusdalops = supervisorPusdalops
                    )
                    if (slot != DocumentSettings.SLOT_OPERATOR) {
                        approvedBySlot.putIfAbsent(slot, rec)
                    }
                }
            }
        }

        val resolvedSupervisor = supervisorPusdalops?.let { sig ->
            val cleanName = sig.formattedName.trim()
                .takeIf { it.isNotBlank() && it != "-" }
                ?: "DESTRI GANDALIA, S.STP, M.A.P"
            val cleanNip = com.example.model.SignatureRequestRecord.normalizeNip(sig.nipLine)
                .ifBlank { "198812242010102001" }
            sig.copy(
                roleLine1 = sig.roleLine1.ifBlank { "Supervisor Pusdalops-PB" },
                roleLine2 = sig.roleLine2.ifBlank { "BPBD Mukomuko" },
                formattedName = cleanName,
                nip = cleanNip,
                nipLine = "NIP. $cleanNip"
            )
        } ?: com.example.model.ResolvedSignatory(
            slotKey = DocumentSettings.SLOT_SUPERVISOR,
            roleLine1 = "Supervisor Pusdalops-PB",
            roleLine2 = "BPBD Mukomuko",
            formattedName = "DESTRI GANDALIA, S.STP, M.A.P",
            nip = "198812242010102001",
            nipLine = "NIP. 198812242010102001"
        )

        val contentWidth = pageWidth - (margin * 2f)
        val colWidth = contentWidth / 3f
        val sideBoxMaxW = (colWidth + 24f).coerceIn(180f, 214f)
        val rightColCenterX = pageWidth - margin - (colWidth * 0.55f)

        val roleFontSize = 9.0f
        val nameFontSize = 9.4f
        val nipFontSize = 8.8f

        val rolePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textSize = roleFontSize
                textAlign = Paint.Align.CENTER
            }
        )
        val roleBoldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = roleFontSize
                textAlign = Paint.Align.CENTER
            }
        )
        val namePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = nameFontSize
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isUnderlineText = true
                textAlign = Paint.Align.CENTER
            }
        )
        val nipPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textSize = nipFontSize
                textAlign = Paint.Align.CENTER
            }
        )

        val topY = startY
        val approvedTte = approvedBySlot[DocumentSettings.SLOT_SUPERVISOR]
            ?: approvedBySlot[DocumentSettings.SLOT_MANAJER_PUSDALOPS]

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = resolvedSupervisor.roleLine1,
            x = rightColCenterX,
            y = topY,
            maxWidth = sideBoxMaxW,
            basePaint = roleBoldPaint,
            initialFontSize = roleFontSize,
            minFontSize = 6.8f
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = resolvedSupervisor.roleLine2,
            x = rightColCenterX,
            y = topY + 12.5f,
            maxWidth = sideBoxMaxW,
            basePaint = rolePaint,
            initialFontSize = roleFontSize,
            minFontSize = 6.8f
        )

        if (isOfficialSession && approvedTte != null && approvedTte.isApproved && approvedTte.docId.isNotBlank()) {
            val verifyUrl = QrCodeGenerator.buildVerifyUrl(approvedTte.docId)
            val qrSizePt = 58f
            val qrLeft = rightColCenterX - (qrSizePt / 2f)
            val qrTop = topY + 23f
            QrCodeGenerator.drawQrVectorOnCanvas(
                canvas = canvas,
                content = verifyUrl,
                left = qrLeft,
                top = qrTop,
                sizePt = qrSizePt
            )
        }

        if (isOfficialSession) {
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = resolvedSupervisor.formattedName,
                x = rightColCenterX,
                y = topY + 97.5f,
                maxWidth = sideBoxMaxW,
                basePaint = namePaint,
                initialFontSize = nameFontSize,
                minFontSize = 6.8f
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = resolvedSupervisor.nipLine,
                x = rightColCenterX,
                y = topY + 110.0f,
                maxWidth = sideBoxMaxW,
                basePaint = nipPaint,
                initialFontSize = nipFontSize,
                minFontSize = 6.5f
            )
        }
    }

    private fun drawPageFooter(canvas: Canvas, settings: DocumentSettings) {
        ReportExporter.drawFooterAtribusiResmi(
            canvas = canvas,
            pageWidth = PAGE_WIDTH,
            pageHeight = PAGE_HEIGHT,
            margin = PAGE_MARGIN,
            documentSettings = settings
        )
    }
}
