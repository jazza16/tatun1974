package com.example.util

import java.util.Locale

/**
 * Status hasil verifikasi struktur NIK 16 Digit berbasis kode wilayah Kemendagri
 * khusus Kabupaten Mukomuko (17.06.01 – 17.06.15) beserta pengaman KTP luar daerah.
 */
enum class NikRegionStatus {
    INCOMPLETE,
    VALID_MUKOMUKO,
    VALID_OUTSIDE_MUKOMUKO,
    INVALID_STRUCTURE
}

/**
 * Hasil bedah & validasi NIK 16 digit (offline Kemendagri + jalur siap-sambung API PKS Disdukcapil).
 */
data class NikValidationResult(
    val rawNik: String,
    val status: NikRegionStatus,
    val regionCode6: String = "",
    val provinceCode: String = "",
    val provinceName: String = "",
    val regencyCode: String = "",
    val districtCode: String = "",
    val mukomukoDistrictName: String? = null,
    val gender: String? = null,
    val birthDateLabel: String? = null,
    val regionSummaryLabel: String = "",
    val errorMessage: String? = null,
    val verificationSource: String = "Validasi Struktur Kemendagri (Offline)"
) {
    val isValidStructure: Boolean
        get() = status == NikRegionStatus.VALID_MUKOMUKO || status == NikRegionStatus.VALID_OUTSIDE_MUKOMUKO

    val isMukomukoResident: Boolean
        get() = status == NikRegionStatus.VALID_MUKOMUKO
}

/**
 * Antarmuka siap-integrasi (API-Ready Abstraction Layer) untuk sinkronisasi resmi
 * hak akses data kependudukan (PKS Disdukcapil Kab. Mukomuko / Ditjen Dukcapil Kemendagri).
 *
 * Saat PKS & endpoint resmi Disdukcapil tersedia, implementasi real-time dapat dihubungkan
 * ke antarmuka ini tanpa merombak modul Distribusi Posko & Logistik.
 */
interface DukcapilVerificationGateway {
    val isOnlinePksConnected: Boolean
    val gatewayLabel: String
    fun verifyNikStructure(nik: String): NikValidationResult
}

/**
 * Validator NIK Kemendagri 16 Digit untuk 15 Kecamatan resmi Kabupaten Mukomuko (170601–170615)
 * beserta deteksi provinsi/wilayah KTP luar daerah dan validasi tanggal lahir + jenis kelamin.
 */
object MukomukoNikValidator : DukcapilVerificationGateway {

    const val MUKOMUKO_PREFIX_4 = "1706"
    const val BENGKULU_PROVINCE_CODE = "17"

    override val isOnlinePksConnected: Boolean = false
    override val gatewayLabel: String = "Validasi Kemendagri 170601–170615 (Siap API PKS Disdukcapil)"

    /**
     * Peta resmi 15 Kecamatan Kabupaten Mukomuko (Provinsi Bengkulu) berdasarkan kode Kemendagri.
     */
    val MUKOMUKO_DISTRICTS: Map<String, String> = linkedMapOf(
        "170601" to "Lubuk Pinang",
        "170602" to "Kota Mukomuko",
        "170603" to "Teras Terunjam",
        "170604" to "Pondok Suguh",
        "170605" to "Ipuh",
        "170606" to "Malin Deman",
        "170607" to "Air Rami",
        "170608" to "Teramang Jaya",
        "170609" to "Selagan Raya",
        "170610" to "Penarik",
        "170611" to "XIV Koto",
        "170612" to "V Koto",
        "170613" to "Air Manjunto",
        "170614" to "Air Dikit",
        "170615" to "Sungai Rumbai"
    )

    /**
     * Peta resmi kode 38 Provinsi Indonesia (Kemendagri) untuk identifikasi KTP luar Kab. Mukomuko.
     */
    private val INDONESIA_PROVINCES: Map<String, String> = mapOf(
        "11" to "Aceh",
        "12" to "Sumatera Utara",
        "13" to "Sumatera Barat",
        "14" to "Riau",
        "15" to "Jambi",
        "16" to "Sumatera Selatan",
        "17" to "Bengkulu",
        "18" to "Lampung",
        "19" to "Kep. Bangka Belitung",
        "21" to "Kepulauan Riau",
        "31" to "DKI Jakarta",
        "32" to "Jawa Barat",
        "33" to "Jawa Tengah",
        "34" to "DI Yogyakarta",
        "35" to "Jawa Timur",
        "36" to "Banten",
        "51" to "Bali",
        "52" to "Nusa Tenggara Barat",
        "53" to "Nusa Tenggara Timur",
        "61" to "Kalimantan Barat",
        "62" to "Kalimantan Tengah",
        "63" to "Kalimantan Selatan",
        "64" to "Kalimantan Timur",
        "65" to "Kalimantan Utara",
        "71" to "Sulawesi Utara",
        "72" to "Sulawesi Tengah",
        "73" to "Sulawesi Selatan",
        "74" to "Sulawesi Tenggara",
        "75" to "Gorontalo",
        "76" to "Sulawesi Barat",
        "81" to "Maluku",
        "82" to "Maluku Utara",
        "91" to "Papua",
        "92" to "Papua Barat",
        "93" to "Papua Selatan",
        "94" to "Papua Tengah",
        "95" to "Papua Pegunungan",
        "96" to "Papua Barat Daya"
    )

    private val BENGKULU_REGENCIES: Map<String, String> = mapOf(
        "1701" to "Kab. Bengkulu Selatan",
        "1702" to "Kab. Rejang Lebong",
        "1703" to "Kab. Bengkulu Utara",
        "1704" to "Kab. Kaur",
        "1705" to "Kab. Seluma",
        "1706" to "Kab. Mukomuko",
        "1707" to "Kab. Lebong",
        "1708" to "Kab. Kepahiang",
        "1709" to "Kab. Bengkulu Tengah",
        "1771" to "Kota Bengkulu"
    )

    private val MONTH_NAMES_SHORT = arrayOf(
        "", "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    override fun verifyNikStructure(nik: String): NikValidationResult {
        val clean = nik.trim()
        if (clean.isEmpty()) {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INCOMPLETE
            )
        }
        if (!clean.all { it.isDigit() }) {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INVALID_STRUCTURE,
                errorMessage = "NIK hanya boleh berisi angka 0–9 tanpa spasi atau huruf."
            )
        }
        if (clean.length < 16) {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INCOMPLETE
            )
        }
        if (clean.length > 16) {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INVALID_STRUCTURE,
                errorMessage = "NIK harus tepat 16 digit angka standar Dukcapil."
            )
        }

        // Tolak angka berulang fiktif (mis. 0000000000000000 / 1111111111111111)
        if (clean.toSet().size == 1) {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INVALID_STRUCTURE,
                errorMessage = "NIK tidak valid: pola angka berulang terdeteksi (fiktif)."
            )
        }

        val provCode = clean.substring(0, 2)
        val regCode4 = clean.substring(0, 4)
        val regSuffix = clean.substring(2, 4)
        val kecSuffix = clean.substring(4, 6)
        val regionCode6 = clean.substring(0, 6)
        val ddRaw = clean.substring(6, 8).toIntOrNull() ?: 0
        val mmRaw = clean.substring(8, 10).toIntOrNull() ?: 0
        val yyStr = clean.substring(10, 12)
        val serialStr = clean.substring(12, 16)

        val provinceName = INDONESIA_PROVINCES[provCode]
            ?: return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INVALID_STRUCTURE,
                regionCode6 = regionCode6,
                provinceCode = provCode,
                errorMessage = "Kode Provinsi '$provCode' tidak terdaftar dalam standar wilayah Kemendagri RI."
            )

        if (regSuffix == "00") {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INVALID_STRUCTURE,
                regionCode6 = regionCode6,
                provinceCode = provCode,
                provinceName = provinceName,
                errorMessage = "Kode Kabupaten/Kota ('$regSuffix') tidak valid."
            )
        }

        if (kecSuffix == "00") {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INVALID_STRUCTURE,
                regionCode6 = regionCode6,
                provinceCode = provCode,
                provinceName = provinceName,
                errorMessage = "Kode Kecamatan ('$kecSuffix') tidak valid."
            )
        }

        // Validasi khusus bila diawali 1706 (Kab. Mukomuko): kode kecamatan WAJIB 01 s.d. 15
        val isMukomukoPrefix = regCode4 == MUKOMUKO_PREFIX_4
        val mukomukoDistrict = if (isMukomukoPrefix) MUKOMUKO_DISTRICTS[regionCode6] else null
        if (isMukomukoPrefix && mukomukoDistrict == null) {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INVALID_STRUCTURE,
                regionCode6 = regionCode6,
                provinceCode = provCode,
                provinceName = provinceName,
                regencyCode = regSuffix,
                districtCode = kecSuffix,
                errorMessage = "Kode Kecamatan Mukomuko '$regionCode6' tidak terdaftar. Kode resmi Kab. Mukomuko hanya 170601 s.d. 170615 (15 Kecamatan)."
            )
        }

        // Validasi Bulan Lahir (digit 9–10: 01..12)
        if (mmRaw !in 1..12) {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INVALID_STRUCTURE,
                regionCode6 = regionCode6,
                provinceCode = provCode,
                provinceName = provinceName,
                mukomukoDistrictName = mukomukoDistrict,
                errorMessage = "Struktur bulan lahir pada NIK (digit 9–10: '${clean.substring(8, 10)}') tidak valid. Harus 01–12."
            )
        }

        // Validasi Tanggal Lahir & Jenis Kelamin (digit 7–8: 01..31 Laki-laki, 41..71 Perempuan)
        val isFemale = ddRaw in 41..71
        val actualDay = if (isFemale) ddRaw - 40 else ddRaw
        val maxDayInMonth = when (mmRaw) {
            2 -> 29
            4, 6, 9, 11 -> 30
            else -> 31
        }
        if (actualDay !in 1..maxDayInMonth) {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INVALID_STRUCTURE,
                regionCode6 = regionCode6,
                provinceCode = provCode,
                provinceName = provinceName,
                mukomukoDistrictName = mukomukoDistrict,
                errorMessage = "Struktur tanggal lahir pada NIK (digit 7–8: '${clean.substring(6, 8)}') tidak valid untuk bulan ${MONTH_NAMES_SHORT[mmRaw]}."
            )
        }

        // Validasi Nomor Urut Registrasi (digit 13–16: 0001..9999)
        if (serialStr == "0000") {
            return NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.INVALID_STRUCTURE,
                regionCode6 = regionCode6,
                provinceCode = provCode,
                provinceName = provinceName,
                mukomukoDistrictName = mukomukoDistrict,
                errorMessage = "Nomor urut NIK (4 digit terakhir '0000') tidak valid menurut standar Dukcapil."
            )
        }

        val gender = if (isFemale) "Perempuan" else "Laki-laki"
        val birthDateLabel = String.format(
            Locale.ROOT,
            "%02d %s '%s",
            actualDay,
            MONTH_NAMES_SHORT[mmRaw],
            yyStr
        )

        return if (isMukomukoPrefix && mukomukoDistrict != null) {
            NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.VALID_MUKOMUKO,
                regionCode6 = regionCode6,
                provinceCode = provCode,
                provinceName = provinceName,
                regencyCode = regSuffix,
                districtCode = kecSuffix,
                mukomukoDistrictName = mukomukoDistrict,
                gender = gender,
                birthDateLabel = birthDateLabel,
                regionSummaryLabel = "Kec. $mukomukoDistrict, Kab. Mukomuko ($regionCode6)",
                verificationSource = "Kode Wilayah Kemendagri 170601–170615"
            )
        } else {
            val outsideOrigin = if (provCode == BENGKULU_PROVINCE_CODE) {
                val bengkuluRegency = BENGKULU_REGENCIES[regCode4] ?: "Kab/Kota Kode $regCode4"
                "Luar Mukomuko • $bengkuluRegency, Prov. Bengkulu ($regionCode6)"
            } else {
                "Luar Mukomuko • Prov. $provinceName (Kode $regionCode6)"
            }
            NikValidationResult(
                rawNik = clean,
                status = NikRegionStatus.VALID_OUTSIDE_MUKOMUKO,
                regionCode6 = regionCode6,
                provinceCode = provCode,
                provinceName = provinceName,
                regencyCode = regSuffix,
                districtCode = kecSuffix,
                mukomukoDistrictName = null,
                gender = gender,
                birthDateLabel = birthDateLabel,
                regionSummaryLabel = outsideOrigin,
                verificationSource = "Deteksi Wilayah KTP Luar Daerah ($regionCode6)"
            )
        }
    }

    /**
     * Mengembalikan nama kecamatan resmi berdasarkan 6 digit kode wilayah Mukomuko (170601–170615).
     */
    fun getMukomukoDistrictName(regionCode6: String): String? = MUKOMUKO_DISTRICTS[regionCode6]

    /**
     * Pilihan resmi verifikator domisili untuk pengecualian kemanusiaan KTP non-1706 (UU 24/2007).
     */
    val NON_MUKOMUKO_VERIFIER_OPTIONS: List<String> = listOf(
        "Verifikasi Kepala Desa / Lurah Setempat",
        "Surat Keterangan Domisili RT/RW Mukomuko",
        "Korban Terdampak / Pengungsi Lintas Wilayah (UU 24/2007)"
    )
}
