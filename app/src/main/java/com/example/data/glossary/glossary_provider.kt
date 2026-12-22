package com.example.data.glossary

/**
 * Akses baca, pencarian, dan penyaringan lokal untuk [GlossaryRegistry].
 */
object GlossaryProvider {

    /**
     * 5 istilah populer untuk penautan otomatis inline di dalam SOP langkah/larangan.
     * Diurutkan dari frasa terpanjang ke terpendek agar pencocokan tidak terpotong.
     */
    val popularInlineTerms: List<Pair<String, String>> = listOf(
        "Triase 4 Warna" to "TRIASE_4_WARNA",
        "Delegasi Mandat" to "DELEGASI_MANDAT",
        "ACK" to "ACK",
        "SLA" to "SLA",
        "GBV" to "GBV"
    )

    fun get(id: String): GlossaryEntry? =
        GlossaryRegistry.all[id.trim().uppercase()]

    fun all(): Collection<GlossaryEntry> =
        GlossaryRegistry.all.values

    fun search(query: String): List<GlossaryEntry> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return all().sortedBy { it.istilah.lowercase() }
        val q = trimmed.lowercase()
        return all()
            .filter { entry ->
                entry.istilah.lowercase().contains(q) ||
                    entry.definisiSingkat.lowercase().contains(q) ||
                    entry.definisiPanjang.lowercase().contains(q) ||
                    entry.id.lowercase().contains(q) ||
                    (entry.acuan?.lowercase()?.contains(q) == true) ||
                    (entry.contoh?.lowercase()?.contains(q) == true)
            }
            .sortedBy { entry ->
                val exactPrefix = if (entry.istilah.lowercase().startsWith(q)) 0 else 1
                "$exactPrefix-${entry.istilah.lowercase()}"
            }
    }

    fun byKategori(kategori: String): List<GlossaryEntry> {
        if (kategori.equals(GlossaryKategori.SEMUA, ignoreCase = true) || kategori.isBlank()) {
            return all().sortedBy { it.istilah.lowercase() }
        }
        return all()
            .filter { it.kategori.equals(kategori, ignoreCase = true) }
            .sortedBy { it.istilah.lowercase() }
    }

    fun byAudiens(audiens: String): List<GlossaryEntry> {
        if (audiens.equals(GlossaryAudiens.SEMUA, ignoreCase = true) || audiens.isBlank()) {
            return all().sortedBy { it.istilah.lowercase() }
        }
        return all()
            .filter { entry -> entry.audiens.any { it.equals(audiens, ignoreCase = true) } }
            .sortedBy { it.istilah.lowercase() }
    }

    /**
     * Filter gabungan untuk [com.example.ui.glossary.GlossaryScreen].
     */
    fun filter(
        query: String = "",
        kategori: String = GlossaryKategori.SEMUA,
        audiens: String = GlossaryAudiens.SEMUA
    ): List<GlossaryEntry> {
        val byQuery = search(query)
        return byQuery.filter { entry ->
            val matchKategori = kategori.equals(GlossaryKategori.SEMUA, ignoreCase = true) ||
                kategori.isBlank() ||
                entry.kategori.equals(kategori, ignoreCase = true)
            val matchAudiens = audiens.equals(GlossaryAudiens.SEMUA, ignoreCase = true) ||
                audiens.isBlank() ||
                entry.audiens.any { it.equals(audiens, ignoreCase = true) }
            matchKategori && matchAudiens
        }
    }

    fun terkait(id: String): List<GlossaryEntry> {
        val entry = get(id) ?: return emptyList()
        return entry.terkait.mapNotNull { relatedId -> get(relatedId) }
    }
}
