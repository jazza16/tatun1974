package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.local.AppDatabase
import com.example.data.local.DonationEntity
import com.example.data.local.DonationEntityDao
import com.example.data.local.DonationRecordEntity
import com.example.data.local.DonationSyncStatus
import com.example.data.local.DonationType
import com.example.data.local.OfficerRoles
import com.example.security.UserRole
import com.example.util.QrCodeGenerator
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class DonationIncidentSummary(
    val incidentId: String,
    val totalDonations: Int = 0,
    val totalCashIdr: Double = 0.0,
    val totalGoodsQty: Double = 0.0,
    val totalServiceQty: Double = 0.0,
    val pendingRelayCount: Int = 0,
    val sentCloudCount: Int = 0,
    val distinctOrgCount: Int = 0,
    val unitBreakdown: Map<String, Double> = emptyMap()
)

/**
 * Manajer logika bisnis & RBAC untuk modul Donasi & CSR BPBD Kabupaten Mukomuko.
 * - Validasi akses RBAC ketat (Manajer / Operator / Logistik / TRC / Koord. Administrasi)
 * - Registrasi donasi offline-first Room dengan `syncStatus = PENDING_RELAY`
 * - Generator nomor tanda terima unik (`receiptNo`)
 * - Ringkasan agregat donasi per insiden
 * - Generator PDF tanda terima resmi + Share Intent via FileProvider
 */
class DonationManager(
    private val dao: DonationEntityDao
) {

    fun observeAllDonations(): Flow<List<DonationEntity>> = dao.observeAllDonations()

    fun observeDonationsByIncident(incidentId: String): Flow<List<DonationEntity>> =
        dao.observeDonationsByIncident(incidentId.trim())

    fun observeDistinctIncidentIds(): Flow<List<String>> = dao.observeDistinctIncidentIds()

    suspend fun generateUniqueReceiptNo(receivedAt: Long = System.currentTimeMillis()): String {
        val monthFormat = SimpleDateFormat("yyyyMM", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        val ym = monthFormat.format(Date(receivedAt))
        val basePrefix = "BTT-MMK/$ym/"
        var sequence = dao.countByReceiptPrefix("$basePrefix%") + 1
        var candidate = "$basePrefix${String.format(Locale.US, "%04d", sequence)}"
        var guard = 0
        while (dao.existsByReceiptNo(candidate) && guard < 100) {
            sequence++
            guard++
            candidate = "$basePrefix${String.format(Locale.US, "%04d", sequence)}"
        }
        if (dao.existsByReceiptNo(candidate)) {
            val suffix = UUID.randomUUID().toString().replace("-", "").take(4).uppercase(Locale.US)
            candidate = "$basePrefix${String.format(Locale.US, "%04d", sequence)}-$suffix"
        }
        return candidate
    }

    suspend fun registerDonation(
        donorName: String,
        donorOrg: String,
        type: String,
        amountOrQty: Double,
        unit: String,
        receivedByNip: String,
        receivedByRole: String,
        targetIncidentId: String,
        notes: String = "",
        receivedAt: Long = System.currentTimeMillis(),
        customReceiptNo: String? = null
    ): Result<DonationEntity> {
        if (!hasDonationRbacAccess(receivedByRole)) {
            return Result.failure(
                SecurityException(
                    "Akses ditolak: Role '${receivedByRole.ifBlank { "Tanpa Role" }}' tidak memiliki otoritas registrasi Donasi & CSR."
                )
            )
        }

        val cleanDonorName = donorName.trim()
        val cleanDonorOrg = donorOrg.trim().ifBlank { "Donatur Perseorangan" }
        val cleanType = type.trim().uppercase(Locale.US)
        val cleanUnit = unit.trim().ifBlank {
            if (cleanType == DonationType.UANG) "IDR" else "Paket"
        }
        val cleanNip = receivedByNip.trim()
        val cleanIncident = targetIncidentId.trim()
        val cleanNotes = notes.trim()

        if (cleanDonorName.length < 2) {
            return Result.failure(IllegalArgumentException("Nama donatur wajib diisi (minimal 2 karakter)."))
        }
        if (cleanType !in DonationType.ALL) {
            return Result.failure(IllegalArgumentException("Tipe donasi harus salah satu dari: UANG, BARANG, JASA."))
        }
        if (amountOrQty <= 0.0 || amountOrQty.isNaN() || amountOrQty.isInfinite()) {
            return Result.failure(IllegalArgumentException("Nominal atau jumlah bantuan harus lebih besar dari 0."))
        }
        if (cleanNip.isBlank()) {
            return Result.failure(IllegalArgumentException("NIP / ID petugas penerima wajib tercatat."))
        }
        if (cleanIncident.isBlank()) {
            return Result.failure(IllegalArgumentException("Target Insiden Bencana wajib dipilih atau diisi."))
        }

        val receiptNo = customReceiptNo?.trim()?.takeIf { it.isNotBlank() }
            ?: generateUniqueReceiptNo(receivedAt)
        val donationId = "don_${receivedAt}_${UUID.randomUUID().toString().replace("-", "").take(8)}"

        val entity = DonationEntity(
            donationId = donationId,
            donorName = cleanDonorName,
            donorOrg = cleanDonorOrg,
            type = cleanType,
            amountOrQty = amountOrQty,
            unit = cleanUnit,
            receivedAt = receivedAt,
            receivedByNip = cleanNip,
            targetIncidentId = cleanIncident,
            receiptNo = receiptNo,
            notes = cleanNotes,
            syncStatus = DonationSyncStatus.PENDING_RELAY
        )
        dao.upsertDonation(entity)
        return Result.success(entity)
    }

    companion object {
        @Volatile
        private var instance: DonationManager? = null

        fun getInstance(context: Context): DonationManager {
            return instance ?: synchronized(this) {
                instance ?: DonationManager(
                    AppDatabase.getDatabase(context.applicationContext).donationEntityDao()
                ).also { instance = it }
            }
        }

        /**
         * RBAC ketat sesuai role petugas yang berhak mengelola Donasi & CSR:
         * Manajer, Operator, Logistik, TRC, Koord. Administrasi (+ SuperAdmin/Pengawas/Sekretaris/Kabid/Kalaksa).
         * Menolak Warga, Tamu, Relawan, Demo/Sandbox-only guest, dan role kosong.
         */
        fun hasDonationRbacAccess(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank()) return false

            if (clean.contains("warga", ignoreCase = true) ||
                clean.contains("tamu", ignoreCase = true) ||
                clean.contains("masyarakat", ignoreCase = true) ||
                clean.contains("relawan", ignoreCase = true) ||
                clean.contains("volunteer", ignoreCase = true)
            ) {
                return false
            }

            if (clean.equals(OfficerRoles.SUPER_ADMIN, ignoreCase = true) ||
                UserRole.isManajer(clean) ||
                UserRole.isPengawasOrKoordinator(clean)
            ) {
                return true
            }

            return clean.contains("operator", ignoreCase = true) ||
                clean.contains("logistik", ignoreCase = true) ||
                clean.contains("posko", ignoreCase = true) ||
                clean.contains("trc", ignoreCase = true) ||
                clean.contains("koord", ignoreCase = true) ||
                clean.contains("administrasi", ignoreCase = true) ||
                clean.contains("manajer", ignoreCase = true) ||
                clean.contains("pusdalops", ignoreCase = true)
        }

        fun summarizeByIncident(
            donations: List<DonationEntity>,
            incidentId: String?
        ): DonationIncidentSummary {
            val cleanIncident = incidentId?.trim().orEmpty()
            val scoped = if (cleanIncident.isBlank() || cleanIncident.equals("SEMUA", ignoreCase = true)) {
                donations
            } else {
                donations.filter { it.targetIncidentId.equals(cleanIncident, ignoreCase = true) }
            }

            val unitMap = linkedMapOf<String, Double>()
            var cashTotal = 0.0
            var goodsTotal = 0.0
            var serviceTotal = 0.0
            var pendingCount = 0
            var sentCount = 0
            val orgs = hashSetOf<String>()

            for (item in scoped) {
                when (item.type.uppercase(Locale.US)) {
                    DonationType.UANG -> cashTotal += item.amountOrQty
                    DonationType.BARANG -> goodsTotal += item.amountOrQty
                    DonationType.JASA -> serviceTotal += item.amountOrQty
                }
                if (item.syncStatus == DonationSyncStatus.SENT_CLOUD) {
                    sentCount++
                } else {
                    pendingCount++
                }
                val orgKey = item.donorOrg.trim().lowercase(Locale.US)
                if (orgKey.isNotBlank()) orgs.add(orgKey)

                val unitKey = item.unit.trim().ifBlank { "Unit" }
                unitMap[unitKey] = (unitMap[unitKey] ?: 0.0) + item.amountOrQty
            }

            return DonationIncidentSummary(
                incidentId = if (cleanIncident.isBlank()) "SEMUA" else cleanIncident,
                totalDonations = scoped.size,
                totalCashIdr = cashTotal,
                totalGoodsQty = goodsTotal,
                totalServiceQty = serviceTotal,
                pendingRelayCount = pendingCount,
                sentCloudCount = sentCount,
                distinctOrgCount = orgs.size,
                unitBreakdown = unitMap
            )
        }

        fun summarizeAllIncidents(donations: List<DonationEntity>): List<DonationIncidentSummary> {
            return donations
                .groupBy { it.targetIncidentId.ifBlank { "UMUM" } }
                .entries
                .map { (incidentId, list) -> summarizeByIncident(list, incidentId) }
                .sortedByDescending { it.totalDonations }
        }

        fun formatCurrencyOrQty(type: String, amountOrQty: Double, unit: String): String {
            return if (type.equals(DonationType.UANG, ignoreCase = true) &&
                (unit.equals("IDR", ignoreCase = true) || unit.equals("Rp", ignoreCase = true))
            ) {
                val nf = NumberFormat.getNumberInstance(Locale("id", "ID")).apply {
                    maximumFractionDigits = 0
                }
                "Rp ${nf.format(amountOrQty)}"
            } else {
                val formatted = if (amountOrQty % 1.0 == 0.0) {
                    amountOrQty.toLong().toString()
                } else {
                    String.format(Locale("id", "ID"), "%.2f", amountOrQty)
                }
                "$formatted $unit"
            }
        }

        fun formatWibDateTime(millis: Long): String {
            val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale("id", "ID")).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }
            return fmt.format(Date(millis))
        }

        fun buildTteQrPayload(
            receiptNo: String,
            donationId: String,
            officerNip: String,
            officerName: String
        ): String {
            val cleanReceipt = receiptNo.trim().take(40)
            val cleanDonationId = donationId.trim().take(40)
            val cleanOfficer = officerName.trim().ifBlank { "Petugas Sesi Login BPBD" }.take(50)
            val cleanNip = officerNip.trim().ifBlank { "-" }.take(24)
            return "SIPAGAR-DONASI:$cleanReceipt|ID:$cleanDonationId|NIP:$cleanNip|TTE:$cleanOfficer"
        }

        fun buildReceiptShareSummary(
            donation: DonationEntity,
            officerName: String,
            displayAmountOverride: String? = null
        ): String = buildString {
            val amountLabel = displayAmountOverride?.takeIf { it.isNotBlank() }
                ?: formatCurrencyOrQty(donation.type, donation.amountOrQty, donation.unit)
            appendLine("KWITANSI TANDA TERIMA RESMI DONASI & CSR")
            appendLine("BPBD KABUPATEN MUKOMUKO • SIPAGAR KITA")
            appendLine("No. Kwitansi : ${donation.receiptNo}")
            appendLine("ID Transaksi : ${donation.donationId}")
            appendLine("Insiden      : ${donation.targetIncidentId}")
            appendLine("Donatur      : ${donation.donorName} (${donation.donorOrg})")
            appendLine("Jenis        : ${DonationType.displayLabel(donation.type)}")
            appendLine("Jumlah/Nilai : $amountLabel")
            appendLine("Diterima Tgl : ${formatWibDateTime(donation.receivedAt)}")
            appendLine("TTE Petugas  : ${officerName.ifBlank { "Petugas Sesi Login BPBD" }} (NIP. ${donation.receivedByNip})")
            if (donation.notes.isNotBlank()) {
                appendLine("Catatan      : ${donation.notes}")
            }
            appendLine("Verifikasi   : ${buildTteQrPayload(donation.receiptNo, donation.donationId, donation.receivedByNip, officerName)}")
            appendLine("Status Sync  : ${donation.syncStatus}")
        }

        /**
         * Membuat berkas PDF Kwitansi Tanda Terima Donasi & CSR resmi lengkap dengan TTE Petugas Sesi Login
         * menggunakan Android PdfDocument + QR Code vector, dengan fallback PDF-1.4 murni untuk JVM test.
         */
        fun generateReceiptPdfFile(
            context: Context,
            donation: DonationEntity,
            officerName: String,
            displayAmountOverride: String? = null
        ): Result<File> = runCatching {
            val exportDir = File(context.cacheDir, "exported_reports").apply {
                if (!exists()) mkdirs()
            }
            val safeReceipt = donation.receiptNo.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val outFile = File(exportDir, "Tanda_Terima_Donasi_$safeReceipt.pdf")

            val renderedByNative = runCatching {
                val pdfDoc = PdfDocument()
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(595, 440, 1).create()
                    val page = pdfDoc.startPage(pageInfo)
                    drawReceiptPdfPage(
                        canvas = page.canvas,
                        donation = donation,
                        officerName = officerName,
                        displayAmountOverride = displayAmountOverride
                    )
                    pdfDoc.finishPage(page)
                    FileOutputStream(outFile).use { fos ->
                        pdfDoc.writeTo(fos)
                        fos.flush()
                    }
                    outFile.exists() && outFile.length() > 100L
                } finally {
                    runCatching { pdfDoc.close() }
                }
            }.getOrDefault(false)

            if (!renderedByNative) {
                val fallbackBytes = buildFallbackReceiptPdfBytes(donation, officerName, displayAmountOverride)
                FileOutputStream(outFile).use { fos ->
                    fos.write(fallbackBytes)
                    fos.flush()
                }
            }
            outFile
        }

        fun generateRecordReceiptPdfFile(
            context: Context,
            record: DonationRecordEntity,
            sessionOfficerName: String,
            sessionOfficerNip: String
        ): Result<File> {
            val resolvedName = sessionOfficerName.trim().ifBlank { record.officerName.trim() }
            val resolvedNip = sessionOfficerNip.trim().ifBlank { record.officerNip.trim() }
            val mapped = DonationEntity(
                donationId = record.donationId,
                donorName = record.donorName,
                donorOrg = record.donorCategory,
                type = if (record.itemCategory.contains("UANG", ignoreCase = true)) DonationType.UANG else DonationType.BARANG,
                amountOrQty = 1.0,
                unit = "Paket",
                receivedAt = record.timestamp,
                receivedByNip = resolvedNip,
                targetIncidentId = "BPBD-MMK-CSR",
                receiptNo = record.receiptNumber,
                notes = record.description.orEmpty(),
                syncStatus = record.syncStatus
            )
            return generateReceiptPdfFile(
                context = context,
                donation = mapped,
                officerName = resolvedName,
                displayAmountOverride = record.quantityOrAmount
            )
        }

        fun createShareRecordReceiptIntent(
            context: Context,
            pdfFile: File,
            record: DonationRecordEntity,
            sessionOfficerName: String,
            sessionOfficerNip: String
        ): Intent {
            val resolvedName = sessionOfficerName.trim().ifBlank { record.officerName.trim() }
            val resolvedNip = sessionOfficerNip.trim().ifBlank { record.officerNip.trim() }
            val mapped = DonationEntity(
                donationId = record.donationId,
                donorName = record.donorName,
                donorOrg = record.donorCategory,
                type = if (record.itemCategory.contains("UANG", ignoreCase = true)) DonationType.UANG else DonationType.BARANG,
                amountOrQty = 1.0,
                unit = "Paket",
                receivedAt = record.timestamp,
                receivedByNip = resolvedNip,
                targetIncidentId = "BPBD-MMK-CSR",
                receiptNo = record.receiptNumber,
                notes = record.description.orEmpty(),
                syncStatus = record.syncStatus
            )
            return createShareReceiptIntent(
                context = context,
                pdfFile = pdfFile,
                donation = mapped,
                officerName = resolvedName,
                displayAmountOverride = record.quantityOrAmount
            )
        }

        private fun escapePdfText(raw: String): String = raw
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")
            .replace(Regex("[^\\x20-\\x7E]"), " ")

        private fun buildFallbackReceiptPdfBytes(
            donation: DonationEntity,
            officerName: String,
            displayAmountOverride: String? = null
        ): ByteArray {
            val amountLabel = displayAmountOverride?.takeIf { it.isNotBlank() }
                ?: formatCurrencyOrQty(donation.type, donation.amountOrQty, donation.unit)
            val resolvedOfficer = officerName.ifBlank { "Petugas Sesi Login BPBD" }
            val lines = listOf(
                "PEMERINTAH KABUPATEN MUKOMUKO - BPBD",
                "KWITANSI TANDA TERIMA RESMI DONASI & CSR PENANGGULANGAN BENCANA",
                "No. Kwitansi : ${donation.receiptNo}",
                "Donatur      : ${donation.donorName} (${donation.donorOrg})",
                "Kategori     : ${DonationType.displayLabel(donation.type)}",
                "Jumlah/Nilai : $amountLabel",
                "Insiden      : ${donation.targetIncidentId}",
                "Waktu Terima : ${formatWibDateTime(donation.receivedAt)}",
                "Catatan      : ${donation.notes.ifBlank { "-" }}",
                "TTE Petugas  : Ditandatangani Elektronik oleh $resolvedOfficer (NIP. ${donation.receivedByNip})",
                "QR Verify    : ${buildTteQrPayload(donation.receiptNo, donation.donationId, donation.receivedByNip, resolvedOfficer)}",
                "Sync Status  : ${donation.syncStatus}"
            )
            val streamBody = buildString {
                append("BT\n/F1 11 Tf\n40 400 Td\n22 TL\n")
                lines.forEachIndexed { idx, line ->
                    if (idx > 0) append("T*\n")
                    append("(").append(escapePdfText(line)).append(") Tj\n")
                }
                append("ET\n")
            }

            val obj1 = "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n"
            val obj2 = "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n"
            val obj3 = "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 440] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n"
            val obj4 = "4 0 obj\n<< /Length ${streamBody.toByteArray(Charsets.US_ASCII).size} >>\nstream\n$streamBody\nendstream\nendobj\n"
            val obj5 = "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n"

            val header = "%PDF-1.4\n"
            val offsets = mutableListOf<Int>()
            val out = StringBuilder(header)
            listOf(obj1, obj2, obj3, obj4, obj5).forEach { obj ->
                offsets.add(out.toString().toByteArray(Charsets.US_ASCII).size)
                out.append(obj)
            }
            val xrefOffset = out.toString().toByteArray(Charsets.US_ASCII).size
            out.append("xref\n0 6\n")
            out.append("0000000000 65535 f \n")
            offsets.forEach { off ->
                out.append(String.format(Locale.US, "%010d 00000 n \n", off))
            }
            out.append("trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
            return out.toString().toByteArray(Charsets.US_ASCII)
        }

        fun createShareReceiptIntent(
            context: Context,
            pdfFile: File,
            donation: DonationEntity,
            officerName: String,
            displayAmountOverride: String? = null
        ): Intent {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = android.content.ClipData.newRawUri(
                    "Kwitansi Donasi ${donation.receiptNo}",
                    uri
                )
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Kwitansi Tanda Terima & TTE Donasi - ${donation.receiptNo}"
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    buildReceiptShareSummary(donation, officerName, displayAmountOverride)
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            return Intent.createChooser(shareIntent, "Cetak / Bagikan Kwitansi Tanda Terima Donasi")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        private fun drawReceiptPdfPage(
            canvas: Canvas,
            donation: DonationEntity,
            officerName: String,
            displayAmountOverride: String? = null
        ) {
            val resolvedOfficer = officerName.trim().ifBlank { "Petugas Sesi Login BPBD" }
            val amountLabel = displayAmountOverride?.takeIf { it.isNotBlank() }
                ?: formatCurrencyOrQty(donation.type, donation.amountOrQty, donation.unit)

            val bgPaint = Paint().apply { color = Color.WHITE }
            canvas.drawRect(0f, 0f, 595f, 440f, bgPaint)

            val borderPaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRect(20f, 20f, 575f, 420f, borderPaint)

            val headerBgPaint = Paint().apply { color = Color.parseColor("#0F172A") }
            canvas.drawRect(20f, 20f, 575f, 82f, headerBgPaint)

            val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("PEMERINTAH KABUPATEN MUKOMUKO • BPBD", 36f, 44f, headerTitlePaint)
            canvas.drawText("KWITANSI TANDA TERIMA RESMI DONASI & CSR PENANGGULANGAN BENCANA", 36f, 62f, headerSubPaint)

            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 11f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText("NO. KWITANSI: ${donation.receiptNo}", 36f, 104f, badgePaint)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 10.5f
            }
            val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 12.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            var y = 128f
            val rowGap = 21f

            fun drawRow(label: String, value: String, paint: Paint = valuePaint) {
                canvas.drawText(label, 36f, y, labelPaint)
                canvas.drawText(": ${value.take(56)}", 170f, y, paint)
                y += rowGap
            }

            drawRow("Nama Donatur", donation.donorName)
            drawRow("Instansi / CSR", donation.donorOrg)
            drawRow("Kategori Bantuan", DonationType.displayLabel(donation.type))
            drawRow("Jumlah / Nominal", amountLabel, highlightPaint)
            drawRow("Target Insiden", donation.targetIncidentId)
            drawRow("Tanggal Diterima", formatWibDateTime(donation.receivedAt))
            drawRow("Catatan", donation.notes.ifBlank { "-" })

            val dividerPaint = Paint().apply {
                color = Color.BLACK
                strokeWidth = 1f
            }
            canvas.drawLine(36f, 282f, 559f, 282f, dividerPaint)

            // Blok TTE Petugas Penerima Donasi (Sesi Login Terkunci + QR Verifikasi)
            val tteHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tteAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.5f
            }

            canvas.drawText("ID Dokumen : ${donation.donationId}", 36f, 304f, metaPaint)
            canvas.drawText("Sync Status: ${donation.syncStatus}", 36f, 318f, metaPaint)
            canvas.drawText("Audit Pencatat: Terkunci Sesi Login Petugas", 36f, 332f, metaPaint)
            canvas.drawText("Scan QR untuk verifikasi TTE Kwitansi SIPAGAR KITA", 36f, 346f, tteAccentPaint)

            val qrPayload = buildTteQrPayload(
                receiptNo = donation.receiptNo,
                donationId = donation.donationId,
                officerNip = donation.receivedByNip,
                officerName = resolvedOfficer
            )

            val sigBoxX = 295f
            val sigBoxY = 292f
            val sigBoxRight = 559f
            val sigBoxBottom = 408f
            val tteBoxBorder = Paint().apply {
                color = Color.parseColor("#94A3B8")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRect(sigBoxX, sigBoxY, sigBoxRight, sigBoxBottom, tteBoxBorder)

            // Gambar QR Code TTE di sisi kiri kotak tanda tangan
            val qrSize = 54f
            val qrLeft = sigBoxX + 8f
            val qrTop = sigBoxY + 30f
            runCatching {
                QrCodeGenerator.drawQrVectorOnCanvas(
                    canvas = canvas,
                    content = qrPayload,
                    left = qrLeft,
                    top = qrTop,
                    sizePt = qrSize
                )
            }

            canvas.drawText("Petugas Penerima Donasi (Sesi Login):", sigBoxX + 8f, sigBoxY + 14f, tteHeaderPaint)
            canvas.drawText("Ditandatangani Elektronik (TTE)", sigBoxX + 8f, sigBoxY + 25f, tteAccentPaint)

            val textX = qrLeft + qrSize + 10f
            canvas.drawText("Petugas Aktif:", textX, sigBoxY + 42f, metaPaint)
            canvas.drawText(resolvedOfficer.take(26), textX, sigBoxY + 56f, tteHeaderPaint)
            canvas.drawText("NIP. ${donation.receivedByNip}".take(28), textX, sigBoxY + 70f, labelPaint)
            canvas.drawText(formatWibDateTime(donation.receivedAt), textX, sigBoxY + 84f, metaPaint)
        }
    }
}
