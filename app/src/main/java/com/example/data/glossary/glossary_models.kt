package com.example.data.glossary

/**
 * Konstanta kategori resmi Glosarium SIPAGAR KITA.
 */
object GlossaryKategori {
    const val SEMUA = "SEMUA"
    const val TEKNIS = "TEKNIS"
    const val KEBENCANAAN = "KEBENCANAAN"
    const val INSTANSI = "INSTANSI"
    const val KEMANUSIAAN = "KEMANUSIAAN"
    const val DATA = "DATA"
    const val HUKUM = "HUKUM"

    val all: List<String> = listOf(
        SEMUA,
        TEKNIS,
        KEBENCANAAN,
        INSTANSI,
        KEMANUSIAAN,
        DATA,
        HUKUM
    )

    fun label(kategori: String): String = when (kategori) {
        SEMUA -> "Semua"
        TEKNIS -> "Teknis"
        KEBENCANAAN -> "Kebencanaan"
        INSTANSI -> "Instansi"
        KEMANUSIAAN -> "Kemanusiaan"
        DATA -> "Data"
        HUKUM -> "Hukum"
        else -> kategori
    }
}

/**
 * Konstanta target audiens Glosarium SIPAGAR KITA.
 */
object GlossaryAudiens {
    const val SEMUA = "SEMUA"
    const val PETUGAS = "PETUGAS"
    const val LINTAS_SEKTOR = "LINTAS_SEKTOR"
    const val MASYARAKAT = "MASYARAKAT"

    val all: List<String> = listOf(
        SEMUA,
        PETUGAS,
        LINTAS_SEKTOR,
        MASYARAKAT
    )

    fun label(audiens: String): String = when (audiens) {
        SEMUA -> "Semua"
        PETUGAS -> "Petugas"
        LINTAS_SEKTOR -> "Lintas Sektor"
        MASYARAKAT -> "Masyarakat"
        else -> audiens
    }
}

/**
 * Model satu entri istilah pada Glosarium SIPAGAR KITA (offline-first, lokal).
 *
 * @property id ID unik UPPER_SNAKE_CASE (contoh: "ACK", "DELEGASI_MANDAT", "TRIASE_4_WARNA").
 * @property istilah Nama istilah yang ditampilkan kepada pengguna.
 * @property definisiSingkat Penjelasan singkat (≤15 kata, bahasa awam).
 * @property definisiPanjang Penjelasan lengkap (2–4 kalimat).
 * @property contoh Contoh penerapan nyata di lingkungan BPBD / SIPAGAR KITA (opsional).
 * @property kategori Salah satu konstanta [GlossaryKategori] selain SEMUA.
 * @property audiens Daftar sasaran pembaca dari [GlossaryAudiens] selain SEMUA.
 * @property acuan Dasar hukum atau standar teknis terkait (opsional).
 * @property terkait Daftar ID [GlossaryEntry] lain yang relevan untuk "Lihat Juga".
 */
data class GlossaryEntry(
    val id: String,
    val istilah: String,
    val definisiSingkat: String,
    val definisiPanjang: String,
    val contoh: String? = null,
    val kategori: String,
    val audiens: List<String>,
    val acuan: String? = null,
    val terkait: List<String> = emptyList()
)
