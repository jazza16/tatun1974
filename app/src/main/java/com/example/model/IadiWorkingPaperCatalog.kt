package com.example.model

/**
 * Konten terstruktur lengkap untuk dokumen:
 * "WORKING PAPER IADI v1.0 — Indeks Aksi Dini Inklusif (Inclusive Early Action Index)"
 * Nomor Dokumen: WP/IADI/001/2026
 *
 * Hanya diakses melalui sesi login Administrator di SIPAGAR KITA (Dokumen #6 pada panel Admin).
 * Menggunakan istilah "Mandat Delegasi SLA" untuk menyelaraskan penamaan modul aktif v2.1.3.
 */
object IadiWorkingPaperCatalog {

    const val DOCUMENT_CODE = "WP/IADI/001/2026"
    const val SHORT_TITLE = "WORKING PAPER IADI v1.0"
    const val FULL_TITLE =
        "Indeks Aksi Dini Inklusif (Inclusive Early Action Index): Kerangka Pengukuran Baru " +
            "untuk Peringatan Dini yang Inklusif, Responsif Gender, dan Berbasis Standar Kemanusiaan"
    const val VERSION_LABEL = "1.0 (Draft untuk Konsultasi Terbatas)"
    const val DOCUMENT_DATE = "20 Desember 2026"
    const val AUTHOR_LABEL =
        "HITATUN ARAZAK — Arsitek Sistem SIPAGAR KITA, Pusdalops-PB BPBD Kabupaten Mukomuko"
    const val STATUS_LABEL =
        "Working Paper — bukan dokumen kebijakan resmi; disusun untuk diskusi akademik dan konsultasi lintas sektor"
    const val CONTACT_LABEL = "Pusdalops-PB BPBD Kabupaten Mukomuko"
    const val FORMULA_DISPLAY = "IADI = 0,25·D₁ + 0,25·D₂ + 0,20·D₃ + 0,15·D₄ + 0,15·D₅"
    const val KEYWORDS =
        "peringatan dini; aksi dini inklusif; responsif gender; standar kemanusiaan; " +
            "indeks; SIPAGAR KITA; Mukomuko; Sendai Framework; EW4All."

    val metadataRows: List<Pair<String, String>> = listOf(
        "Nomor Dokumen" to DOCUMENT_CODE,
        "Versi" to VERSION_LABEL,
        "Tanggal" to DOCUMENT_DATE,
        "Penyusun" to AUTHOR_LABEL,
        "Status" to STATUS_LABEL,
        "Kontak" to CONTACT_LABEL
    )

    sealed class PaperBlock {
        data class Paragraph(val text: String) : PaperBlock()
        data class SubHeading(val text: String) : PaperBlock()
        data class BulletList(val items: List<String>) : PaperBlock()
        data class KeyQuote(val label: String, val quote: String) : PaperBlock()
        data class FormulaBox(
            val title: String,
            val formula: String,
            val explanation: String
        ) : PaperBlock()

        data class TableBlock(
            val title: String? = null,
            val headers: List<String>,
            val colWeights: List<Float>,
            val rows: List<List<String>>
        ) : PaperBlock()
    }

    data class PaperSection(
        val code: String,
        val title: String,
        val blocks: List<PaperBlock>
    )

    val abstractParagraphs: List<String> = listOf(
        "Sistem peringatan dini di Indonesia umumnya diukur dari kecepatan transmisi dan cakupan " +
            "penyebaran informasi. Pengukuran ini penting, tetapi belum menjawab pertanyaan paling " +
            "mendasar: siapa yang menerima lebih dulu, siapa yang dijemput lebih awal, dan siapa " +
            "yang tidak boleh tertinggal. Working paper ini mengusulkan Indeks Aksi Dini Inklusif " +
            "(IADI) — kerangka pengukuran baru yang terdiri atas 5 dimensi dan 20 sub-indikator " +
            "untuk menilai kualitas aksi respons peringatan dini dari lensa inklusi, responsif " +
            "gender, dan standar kemanusiaan.",
        "IADI disusun dengan merujuk pada Sendai Framework (Target G), UNDRR Early Warning for " +
            "All (EW4All), Sphere Standards 2018, Core Humanitarian Standard, IASC Guidelines on " +
            "Inclusion of Persons with Disabilities (2019), UU No. 24/2007 (khususnya Pasal 48–55), " +
            "UU No. 8/2016, serta UU No. 27/2022. IADI diposisikan sebagai pelengkap, bukan " +
            "pengganti, indikator nasional yang sudah ada seperti Indeks Kapasitas Daerah (IKD) " +
            "dan Indeks Risiko Bencana Indonesia (IRBI).",
        "Working paper ini juga memaparkan bukti empiris awal dari implementasi SIPAGAR KITA di " +
            "Kabupaten Mukomuko, yang menunjukkan bahwa sebagian besar sub-indikator IADI sudah " +
            "dapat diukur dengan data, audit, dan akuntabilitas. Dokumen ini ditutup dengan peta " +
            "jalan 12 bulan menuju adopsi nasional."
    )

    val sections: List<PaperSection> = listOf(
        PaperSection(
            code = "1",
            title = "PENDAHULUAN",
            blocks = listOf(
                PaperBlock.SubHeading("1.1 Latar Belakang"),
                PaperBlock.Paragraph(
                    "Sendai Framework for Disaster Risk Reduction 2015–2030 menempatkan peningkatan " +
                        "cakupan sistem peringatan dini multi-bahaya sebagai salah satu target global " +
                        "(Target G). Di Indonesia, komitmen ini diwujudkan melalui penguatan Pusdalops, " +
                        "sistem peringatan dini BMKG (InaTEWS, CAP XML), sistem informasi risiko BNPB " +
                        "(InaRISK, DIBI), hingga inisiatif Early Warning for All yang dikoordinasikan UNDRR."
                ),
                PaperBlock.Paragraph(
                    "Namun, keberhasilan sistem peringatan dini tidak dapat diukur hanya dari " +
                        "kecepatan transmisi dan jumlah penerima pesan. Sejumlah literatur menunjukkan " +
                        "bahwa peringatan yang sampai tepat waktu tetapi tidak diikuti aksi yang memadai — " +
                        "khususnya bagi kelompok rentan — tetap gagal menyelamatkan nyawa (Basher, 2006; " +
                        "Kelman & Glantz, 2014; UNDRR, 2022). Peringatan dini yang efektif harus " +
                        "berujung pada aksi dini (early action) yang inklusif, responsif gender, dan " +
                        "berbasis standar kemanusiaan."
                ),
                PaperBlock.Paragraph(
                    "Di banyak bencana di Indonesia, kelompok rentan — balita, anak, ibu hamil/menyusui, " +
                        "lansia, dan penyandang disabilitas — tidak terdistribusi merata dalam risiko " +
                        "kematian dan kerugian. Hambatan mobilitas, keterbatasan akses informasi, " +
                        "hambatan bahasa, serta norma sosial yang membatasi pengambilan keputusan sering " +
                        "membuat mereka paling akhir menerima peringatan dan paling akhir dijemput " +
                        "(Wisner et al., 2004; IASC, 2019). UU No. 24 Tahun 2007 Pasal 48–55 secara " +
                        "eksplisit menegaskan hak kelompok rentan atas perlindungan yang lebih besar — " +
                        "namun belum tersedia instrumen pengukuran yang operasional untuk menilai pemenuhan hak tersebut."
                ),
                PaperBlock.SubHeading("1.2 Rumusan Masalah"),
                PaperBlock.BulletList(
                    listOf(
                        "Mengapa indikator peringatan dini yang ada belum memadai untuk mengukur kualitas aksi inklusif-responsif gender?",
                        "Bagaimana merancang kerangka indeks yang mengukur keadilan aksi dini — dari penerimaan peringatan hingga perlindungan martabat di pengungsian?",
                        "Apakah SIPAGAR KITA dapat menjadi bukti empiris awal bahwa indikator tersebut dapat diukur dengan data, audit, dan akuntabilitas?"
                    )
                ),
                PaperBlock.SubHeading("1.3 Tujuan"),
                PaperBlock.BulletList(
                    listOf(
                        "Menyusun Working Paper IADI v1.0 sebagai usulan metodologis.",
                        "Memaparkan bukti empiris awal dari implementasi SIPAGAR KITA di Kabupaten Mukomuko.",
                        "Merumuskan peta jalan adopsi nasional menuju BNPB, Bappenas, BRIN, dan UNDRR."
                    )
                ),
                PaperBlock.SubHeading("1.4 Urgensi"),
                PaperBlock.KeyQuote(
                    label = "Kalimat Kunci Working Paper",
                    quote = "\"Selama ini sistem peringatan dini diukur dari kecepatan transmisi. " +
                        "Kami mengusulkan indikator baru: siapa yang menerima lebih dulu, siapa yang " +
                        "dijemput lebih awal, siapa yang tidak boleh tertinggal. SIPAGAR KITA " +
                        "membuktikan indikator ini bisa diukur — dengan data, dengan audit, dengan akuntabilitas.\""
                ),
                PaperBlock.Paragraph(
                    "Kalimat ini bukan slogan. Ia merangkum pergeseran paradigma: dari " +
                        "transmission-centric menuju equity-centric early action."
                )
            )
        ),
        PaperSection(
            code = "2",
            title = "KAJIAN PUSTAKA DAN KERANGKA TEORI",
            blocks = listOf(
                PaperBlock.SubHeading("2.1 Empat Elemen Peringatan Dini"),
                PaperBlock.Paragraph(
                    "UNISDR (2006) merumuskan sistem peringatan dini yang efektif harus memuat empat elemen yang saling terkait:"
                ),
                PaperBlock.BulletList(
                    listOf(
                        "Pengetahuan risiko (risk knowledge);",
                        "Pemantauan dan peramalan (monitoring and forecasting);",
                        "Diseminasi dan komunikasi (dissemination and communication);",
                        "Kemampuan merespons (response capability)."
                    )
                ),
                PaperBlock.Paragraph(
                    "Kegagalan sistem peringatan dini hampir selalu terjadi pada elemen ketiga dan " +
                        "keempat — bukan pada kualitas sensor (Basher, 2006; Kelman & Glantz, 2014). " +
                        "Di sinilah IADI memberi kontribusi: mengukur kualitas elemen ketiga dan keempat " +
                        "dari lensa keadilan dan kemanusiaan."
                ),
                PaperBlock.SubHeading("2.2 Kerangka Inklusi dan Responsif Gender"),
                PaperBlock.BulletList(
                    listOf(
                        "IASC Guidelines on Inclusion of Persons with Disabilities in Humanitarian Action (2019) menegaskan prinsip \"nothing about us without us\" dan pentingnya identifikasi hambatan spesifik (fisik, sensorik, intelektual, psikososial).",
                        "Gender-responsive disaster risk reduction (UNDRR; IFRC) menekankan perlunya data terpilah, partisipasi setara, dan perlindungan dari GBV.",
                        "Interseksionalitas (Crenshaw, 1989) mengingatkan bahwa kerentanan adalah hasil kombinasi identitas — usia × gender × disabilitas × lokasi × status ekonomi."
                    )
                ),
                PaperBlock.SubHeading("2.3 Standar Kemanusiaan"),
                PaperBlock.BulletList(
                    listOf(
                        "Sphere Standards 2018 — standar minimum: air bersih ≥15 liter/jiwa/hari (idealnya 20), 1 jamban per 20 orang terpisah gender, ruang minimal 3,5 m²/jiwa, layanan kesehatan dalam ≤30 menit.",
                        "Core Humanitarian Standard (CHS) — partisipasi, umpan balik, koordinasi, pembelajaran berkelanjutan.",
                        "Humanitarian principles — kemanusiaan, netralitas, imparsialitas, independensi."
                    )
                ),
                PaperBlock.SubHeading("2.4 Kerangka Hukum Indonesia"),
                PaperBlock.TableBlock(
                    headers = listOf("Regulasi", "Relevansi untuk IADI"),
                    colWeights = listOf(0.38f, 0.62f),
                    rows = listOf(
                        listOf("UU No. 24/2007 Pasal 48–55", "Hak kelompok rentan atas perlindungan yang lebih besar"),
                        listOf("PP No. 21/2008", "Penyelenggaraan penanggulangan bencana"),
                        listOf("UU No. 8/2016", "Hak penyandang disabilitas"),
                        listOf("UU No. 27/2022", "Perlindungan data pribadi (data sensitif tetap dilindungi)"),
                        listOf("Perka BNPB No. 1/2012", "Destana — 20 indikator ketangguhan"),
                        listOf("Perka BNPB No. 3/2016", "Standar Pusdalops & SKPDB"),
                        listOf("Perka BNPB No. 15/2011", "JITUPASNA"),
                        listOf("Peraturan BNPB No. 5/2017", "R3P"),
                        listOf("Perbup Mukomuko No. 16/2024", "Tata naskah dinas di SIPAGAR KITA")
                    )
                ),
                PaperBlock.SubHeading("2.5 Kerangka Global yang Diselaraskan"),
                PaperBlock.BulletList(
                    listOf(
                        "Sendai Framework Target G — target G-1 s.d. G-5: ketersediaan & cakupan MHEWS nasional/lokal, akses informasi.",
                        "UNDRR Early Warning for All (EW4All) — pilar 1 (disaster risk knowledge), 2 (detection/observation), 3 (warning dissemination), 4 (preparedness to respond).",
                        "SDG 13.1 dan 11.5 — dampak bencana.",
                        "SDG 5 dan 10 — kesetaraan gender dan pengurangan ketimpangan."
                    )
                ),
                PaperBlock.SubHeading("2.6 Celah Teoretis"),
                PaperBlock.Paragraph(
                    "Indikator yang ada mengukur ketersediaan, cakupan, dan kecepatan — belum keadilan. " +
                        "Belum ada indikator yang secara operasional mengukur:"
                ),
                PaperBlock.BulletList(
                    listOf(
                        "Equity of reach — apakah warga rentan menerima peringatan lebih dulu atau justru lebih akhir?",
                        "Equity of action — apakah warga rentan dijemput lebih awal?",
                        "Dignity in shelter — apakah martabat terjaga di pengungsian?",
                        "Protection — apakah kelompok rawan kekerasan terlindungi?",
                        "Accountability — apakah kehadiran negara dapat diaudit?"
                    )
                ),
                PaperBlock.Paragraph("IADI mengisi celah teoretis ini.")
            )
        ),
        PaperSection(
            code = "3",
            title = "KRITIK TERHADAP INDIKATOR PERINGATAN DINI SAAT INI",
            blocks = listOf(
                PaperBlock.TableBlock(
                    headers = listOf("Kerangka", "Indikator", "Yang Diukur", "Yang Belum Diukur"),
                    colWeights = listOf(0.24f, 0.22f, 0.27f, 0.27f),
                    rows = listOf(
                        listOf("Sendai Target G", "G-1 s.d. G-5", "Ketersediaan, cakupan, aksesibilitas", "Keadilan distributif aksi"),
                        listOf("IRBI BNPB", "Ancaman, kerentanan, kapasitas", "Risiko", "Kualitas aksi"),
                        listOf("IKD BNPB", "Kapasitas kelembagaan, SDM, sarana", "Kapasitas", "Kualitas respons inklusif"),
                        listOf("Destana (Perka BNPB 1/2012)", "20 indikator", "Ketangguhan desa", "Pengukuran khusus inklusi & gender"),
                        listOf("SDG 13.1.3 / 11.5", "Jumlah korban, terdampak", "Dampak", "Kualitas aksi pencegahan dampak"),
                        listOf("Pusdalops", "Waktu transmisi, coverage", "Kecepatan & cakupan", "Equity of early action")
                    )
                ),
                PaperBlock.SubHeading("Tiga Celah Utama"),
                PaperBlock.BulletList(
                    listOf(
                        "Celah 1 — Transmisi ≠ Aksi. Peringatan yang cepat terkirim tetapi tidak sampai ke lansia, tunarungu, atau warga blank spot adalah peringatan yang gagal secara praktis.",
                        "Celah 2 — Agregat ≠ Keadilan. Data agregat \"95% warga menerima peringatan\" bisa menyembunyikan fakta bahwa 5% yang tersisa adalah warga yang paling rentan.",
                        "Celah 3 — Ada ≠ Terlacak. Sistem yang \"ada\" belum tentu terlacak — tanpa audit trail, kehadiran negara hanya bisa diklaim, tidak dibuktikan."
                    )
                )
            )
        ),
        PaperSection(
            code = "4",
            title = "METODOLOGI PENGEMBANGAN IADI",
            blocks = listOf(
                PaperBlock.SubHeading("4.1 Desain"),
                PaperBlock.Paragraph("IADI dikembangkan melalui lima tahap:"),
                PaperBlock.BulletList(
                    listOf(
                        "Studi dokumen — regulasi, standar internasional, praktik baik.",
                        "Panel ahli — BNPB, BRIN, akademisi, LSM inklusi, Organisasi Penyandang Disabilitas (OPD).",
                        "Pengembangan indikator — penyusunan 5 dimensi × 20 sub-indikator.",
                        "Uji konten — Content Validity Index (CVI), uji keterbacaan.",
                        "Pilot empiris — pengujian dengan data SIPAGAR KITA di Kabupaten Mukomuko."
                    )
                ),
                PaperBlock.SubHeading("4.2 Kerangka IADI: 5 Dimensi, 20 Sub-Indikator"),
                PaperBlock.TableBlock(
                    title = "Dimensi 1 — Reach Equity (Jangkauan Berkeadilan) • Bobot 25%",
                    headers = listOf("Kode", "Indikator", "Satuan", "Target", "Sumber Data"),
                    colWeights = listOf(0.08f, 0.42f, 0.11f, 0.11f, 0.28f),
                    rows = listOf(
                        listOf("1.1", "Rasio waktu terima warga rentan vs warga umum", "rasio", "≤ 1,0", "Log notifikasi & penerimaan"),
                        listOf("1.2", "% warga rentan di zona rawan menerima peringatan ≤15 menit", "%", "≥ 80%", "Log peringatan + data by-name"),
                        listOf("1.3", "Jumlah kanal aksesibel aktif per kecamatan", "jumlah", "≥ 4", "Inventaris kanal"),
                        listOf("1.4", "% desa blank spot dengan jalur alternatif", "%", "≥ 90%", "Peta infrastruktur + data eksperimen")
                    )
                ),
                PaperBlock.TableBlock(
                    title = "Dimensi 2 — Prioritized Rescue (Aksi Prioritas Jemput) • Bobot 25%",
                    headers = listOf("Kode", "Indikator", "Satuan", "Target", "Sumber Data"),
                    colWeights = listOf(0.08f, 0.42f, 0.11f, 0.11f, 0.28f),
                    rows = listOf(
                        listOf("2.1", "% warga rentan terdata by-name by-address di zona rawan", "%", "≥ 70%", "Data Posko/by-name"),
                        listOf("2.2", "Rasio waktu jemput pertama warga rentan vs warga umum", "rasio", "≤ 1,0", "Log TRC"),
                        listOf("2.3", "% warga rentan berhasil dievakuasi sebelum insiden memuncak", "%", "≥ 90%", "Log TRC + waktu puncak"),
                        listOf("2.4", "% shelter dengan jalur evakuasi ramah disabilitas & ibu hamil", "%", "≥ 80%", "Data shelter/facility")
                    )
                ),
                PaperBlock.TableBlock(
                    title = "Dimensi 3 — Dignity in Shelter (Martabat di Posko) • Bobot 20%",
                    headers = listOf("Kode", "Indikator", "Satuan", "Target", "Sumber Data"),
                    colWeights = listOf(0.08f, 0.42f, 0.11f, 0.11f, 0.28f),
                    rows = listOf(
                        listOf("3.1", "% posko memenuhi standar Sphere WASH", "%", "≥ 90%", "Modul Dapur/WASH"),
                        listOf("3.2", "% posko dengan bilik aman terpisah", "%", "≥ 90%", "Data Huntara/GEDSI"),
                        listOf("3.3", "% posko dengan ruang ramah anak aktif", "%", "≥ 70%", "Data Huntara"),
                        listOf("3.4", "% posko menyediakan porsi khusus (MPASI/Ibu Menyusui/Lansia)", "%", "≥ 90%", "Modul Dapur Umum")
                    )
                ),
                PaperBlock.TableBlock(
                    title = "Dimensi 4 — Protection & Psychosocial (Perlindungan & Psikososial) • Bobot 15%",
                    headers = listOf("Kode", "Indikator", "Satuan", "Target", "Sumber Data"),
                    colWeights = listOf(0.08f, 0.42f, 0.11f, 0.11f, 0.28f),
                    rows = listOf(
                        listOf("4.1", "% posko dengan kanal GBV anonim & terlatih", "%", "≥ 80%", "Data GEDSI/GBV"),
                        listOf("4.2", "% relawan TRC/KSB terlatih PFA & inklusi", "%", "≥ 60%", "Data pelatihan relawan"),
                        listOf("4.3", "% kasus GBV tercatat & ditangani sesuai SOP", "%", "100%", "Data GBV"),
                        listOf("4.4", "Waktu respons psikososial pertama di posko", "menit", "≤ 60", "Log psikososial")
                    )
                ),
                PaperBlock.TableBlock(
                    title = "Dimensi 5 — Accountability & Transparency (Akuntabilitas & Transparansi) • Bobot 15%",
                    headers = listOf("Kode", "Indikator", "Satuan", "Target", "Sumber Data"),
                    colWeights = listOf(0.08f, 0.42f, 0.11f, 0.11f, 0.28f),
                    rows = listOf(
                        listOf("5.1", "% laporan warga ditindaklanjuti ≤ SLA (25 menit)", "%", "≥ 95%", "Modul SLA"),
                        listOf("5.2", "Ketersediaan audit trail aksi inklusif", "biner", "100%", "Immutable Audit Trail"),
                        listOf("5.3", "Publikasi agregat transparansi inklusi ke publik", "biner", "100%", "Modul Transparansi Publik"),
                        listOf("5.4", "% mandat delegasi tercatat & tercabut sesuai prosedur", "%", "100%", "Modul Mandat Delegasi SLA")
                    )
                ),
                PaperBlock.SubHeading("4.3 Sistem Skoring dan Pembobotan"),
                PaperBlock.FormulaBox(
                    title = "Rumus Indeks Aksi Dini Inklusif (IADI)",
                    formula = FORMULA_DISPLAY,
                    explanation = "Setiap sub-indikator dinilai 0–100 melalui normalisasi (rasio terhadap " +
                        "target, di-clamp 0–100). Skor dimensi adalah rata-rata terbobot sub-indikator " +
                        "dalam dimensi tersebut."
                ),
                PaperBlock.TableBlock(
                    title = "Kategori Skor IADI",
                    headers = listOf("Kategori", "Rentang Skor", "Interpretasi"),
                    colWeights = listOf(0.24f, 0.18f, 0.58f),
                    rows = listOf(
                        listOf("Emas", "≥ 85", "Aksi dini inklusif-responsif gender berjalan baik & akuntabel"),
                        listOf("Perak", "70–84", "Baik, dengan beberapa celah"),
                        listOf("Perunggu", "55–69", "Cukup, perlu pembenahan terarah"),
                        listOf("Perlu Pembenahan", "< 55", "Ada gap fundamental")
                    )
                ),
                PaperBlock.SubHeading("4.4 Pembenaran Pembobotan"),
                PaperBlock.BulletList(
                    listOf(
                        "Dimensi 1 & 2 (50%) diberi bobot tertinggi karena keduanya adalah inti aksi dini — siapa menerima dan siapa dijemput.",
                        "Dimensi 3 (20%) karena martabat di pengungsian adalah standar kemanusiaan minimum.",
                        "Dimensi 4 & 5 (15% masing-masing) karena perlindungan & akuntabilitas adalah penguat — tanpa keduanya, dimensi 1–3 bisa tidak berkelanjutan.",
                        "Bobot bersifat dapat dikalibrasi berdasarkan uji Delphi dengan panel ahli."
                    )
                ),
                PaperBlock.SubHeading("4.5 Validasi dan Reliabilitas"),
                PaperBlock.BulletList(
                    listOf(
                        "Validasi konten: Content Validity Index (CVI) — ≥ 0,80 pada panel ahli lintas sektor.",
                        "Validasi konstruk: analisis faktor eksploratori (EFA) menggunakan data multi-daerah.",
                        "Reliabilitas: Cronbach's alpha ≥ 0,70 untuk tiap dimensi; uji-retest 2 minggu.",
                        "Sensitivitas: analisis Monte Carlo untuk menguji ketahanan skor terhadap fluktuasi data.",
                        "Triangulasi: data sistem (SIPAGAR KITA) + data lapangan (observasi, wawancara) + data dokumen (laporan resmi)."
                    )
                ),
                PaperBlock.SubHeading("4.6 Etika Penelitian & Perlindungan Data"),
                PaperBlock.BulletList(
                    listOf(
                        "Data by-name by-address tidak dipublikasikan — hanya digunakan untuk perhitungan agregat.",
                        "UU No. 27/2022 (PDP) dipatuhi: persetujuan, minimalisasi data, enkripsi, audit akses.",
                        "Pelibatan OPD (Organisasi Penyandang Disabilitas) dalam desain & evaluasi.",
                        "Informed consent untuk wawancara & studi kasus."
                    )
                ),
                PaperBlock.SubHeading("4.7 Keterbatasan Metodologi"),
                PaperBlock.BulletList(
                    listOf(
                        "Bobot bersifat judgmental — perlu kalibrasi empiris.",
                        "Kualitas data bergantung pada disiplin pencatatan daerah.",
                        "Perbandingan antar-daerah perlu normalisasi konteks (risiko, kapasitas, geografi).",
                        "Indikator belum menangkap kualitas relasional — kepercayaan warga, kualitas komunikasi interpersonal.",
                        "Versi 1.0 adalah draft — perlu revisi melalui konsultasi publik dan uji lapangan luas."
                    )
                )
            )
        ),
        PaperSection(
            code = "5",
            title = "BUKTI EMPIRIS AWAL: SIPAGAR KITA DI KABUPATEN MUKOMUKO",
            blocks = listOf(
                PaperBlock.SubHeading("5.1 Konteks Mukomuko"),
                PaperBlock.BulletList(
                    listOf(
                        "IRBI: 164,32 (Kelas Risiko TINGGI) — 205.602 jiwa terpapar di 15 kecamatan (151 desa/kelurahan), potensi kerugian Rp 6,74 triliun.",
                        "IKD: 0,29 (Kategori RENDAH) — keterbatasan sarpras fisik, armada, dan alat komunikasi jarak jauh.",
                        "Respons: SIPAGAR KITA — Sistem Informasi & Komando Terpadu Kebencanaan, aplikasi Android Native dengan arsitektur offline-first, dual-entry (warga & petugas), dan terintegrasi ke Pusdalops."
                    )
                ),
                PaperBlock.SubHeading("5.2 Kesesuaian Fitur SIPAGAR KITA dengan Sub-Indikator IADI"),
                PaperBlock.TableBlock(
                    headers = listOf("Sub-indikator IADI", "Fitur SIPAGAR KITA", "Status"),
                    colWeights = listOf(0.27f, 0.51f, 0.22f),
                    rows = listOf(
                        listOf("1.1–1.2 waktu terima", "Notifikasi Triase 4 Warna + anti-spam 2 jam + log penerimaan", "Tersedia"),
                        listOf("1.3 kanal aksesibel", "Sirene, TTS, notifikasi visual/getar, mesh offline & Mesh Chat TRC, SMS fallback, log radio", "Tersedia (sebagian)"),
                        listOf("1.4 desa blank spot", "Multi-hop mesh & Mesh Chat TRC + SMS fallback + log radio VHF/HF", "Tersedia"),
                        listOf("2.1–2.2 by-name & jemput", "Modul By-Name By-Address + penugasan TRC prioritas", "Rencana (modul #10)"),
                        listOf("2.3 evakuasi sebelum puncak", "Kaji Cepat + Triase 4 Warna + log TRC", "Tersedia"),
                        listOf("2.4 jalur ramah", "Peta evakuasi + Data Shelter/Facility", "Tersedia"),
                        listOf("3.1–3.4 martabat posko", "Modul Dapur Umum & WASH + Posko", "Dalam implementasi"),
                        listOf("4.1–4.4 GBV & psikososial", "Modul GEDSI/GBV + Psikososial + PFA log", "Rencana (modul #3)"),
                        listOf("5.1 SLA 25 menit", "Modul SLA & Akuntabilitas Kalaksa + Mandat Delegasi SLA", "Dalam implementasi"),
                        listOf("5.2 audit trail", "Immutable Audit Trail", "Tersedia"),
                        listOf("5.3 transparansi", "Modul Transparansi Publik Terkendali", "Tersedia"),
                        listOf("5.4 mandat delegasi", "Modul Mandat Delegasi SLA (Delegasi Tertulis)", "Dalam implementasi")
                    )
                ),
                PaperBlock.SubHeading("5.3 Klaim Kunci"),
                PaperBlock.KeyQuote(
                    label = "Klaim Empiris",
                    quote = "\"SIPAGAR KITA bukan hanya aplikasi pelaporan — ia adalah instrumen pengukuran IADI yang sudah berjalan.\""
                ),
                PaperBlock.Paragraph("Tiga alasan yang mendukung klaim ini:"),
                PaperBlock.BulletList(
                    listOf(
                        "Data tersedia real-time — laporan warga, log TRC, log notifikasi, data posko, data SLA.",
                        "Audit trail immutable — setiap aksi tercatat dengan NIP, waktu, dasar.",
                        "Transparansi terkendali — agregat anonim tersedia untuk publik, data sensitif dilindungi."
                    )
                ),
                PaperBlock.SubHeading("5.4 Pelajaran Awal dari Implementasi"),
                PaperBlock.BulletList(
                    listOf(
                        "318 sesi Sandbox BPBD se-Indonesia — bukti ketertarikan lintas daerah pada kerangka terpadu.",
                        "Rekognisi Direktur Sistem Penanggulangan Bencana BNPB — beliau telah dilaporkan tentang SIPAGAR KITA dan merespons positif, dan menunggu Pemaparan oleh Pengembang Aplikasi pada sesi Zoom Meeting kanal \"NGOPI BENCANA\" waktu pelaksanaan tentatif.",
                        "Uji coba tanpa FC — menunjukkan arsitektur yang stabil di lapangan.",
                        "Replikasi regional — dokumen White-Label Regional Replication telah disusun sebagai cetak biru multi-daerah."
                    )
                )
            )
        ),
        PaperSection(
            code = "6",
            title = "PENYELARASAN DENGAN KERANGKA GLOBAL DAN NASIONAL",
            blocks = listOf(
                PaperBlock.TableBlock(
                    headers = listOf("Kerangka", "Cara IADI Menyelaraskan"),
                    colWeights = listOf(0.34f, 0.66f),
                    rows = listOf(
                        listOf("Sendai Framework Target G", "Usul tambahan sub-indikator G-6: Equity of Early Action — melengkapi G-1 s.d. G-5"),
                        listOf("UNDRR EW4All", "EW4All menekankan \"reach the last mile\" — IADI memberi metrik untuk \"last mile\""),
                        listOf("SDG 13.1 & 11.5", "IADI mengukur kualitas respons, bukan hanya jumlah korban"),
                        listOf("SDG 5 & 10", "Kesetaraan gender & pengurangan ketimpangan"),
                        listOf("IKD BNPB", "Usul \"IKD-Inklusif\" sebagai dimensi baru"),
                        listOf("Destana Perka BNPB 1/2012", "Usul penambahan indikator aksi inklusif dalam 20 indikator"),
                        listOf("UU No. 24/2007 Pasal 48–55", "IADI memberi cara ukur pemenuhan hak kelompok rentan"),
                        listOf("UU No. 8/2016", "IADI memastikan akomodasi disabilitas terukur"),
                        listOf("UU No. 27/2022", "IADI diukur dengan data agregat; data sensitif dilindungi"),
                        listOf("Perka BNPB 3/2016", "IADI mengukur kualitas komando & koordinasi SKPDB"),
                        listOf("Sphere Standards 2018", "Dimensi 3 & 4 mengadopsi standar minimum Sphere"),
                        listOf("CHS 2014", "Dimensi 5 mengadopsi prinsip akuntabilitas & pembelajaran")
                    )
                )
            )
        ),
        PaperSection(
            code = "7",
            title = "PETA JALAN ADOPSI NASIONAL (12 BULAN)",
            blocks = listOf(
                PaperBlock.SubHeading("Kuartal 1 — Konsolidasi Bukti"),
                PaperBlock.BulletList(
                    listOf(
                        "Finalisasi metodologi IADI v1.0.",
                        "Kumpulkan data baseline dari SIPAGAR KITA (Mukomuko).",
                        "Terbitkan Working Paper versi 1 untuk kalangan terbatas."
                    )
                ),
                PaperBlock.SubHeading("Kuartal 2 — Validasi Akademik & BRIN"),
                PaperBlock.BulletList(
                    listOf(
                        "Kolaborasi dengan BRIN/OREI (yang mengembangkan GEOMIMO) atau universitas mitra.",
                        "Seminar terbatas: BNPB, Bappenas, akademisi, LSM inklusi, OPD.",
                        "Revisi metodologi berdasarkan masukan (versi 1.1)."
                    )
                ),
                PaperBlock.SubHeading("Kuartal 3 — Usulan Kebijakan Resmi"),
                PaperBlock.BulletList(
                    listOf(
                        "Policy Brief ke BNPB (Direktorat Sistem Penanggulangan Bencana).",
                        "Proposal indikator ke Bappenas (Direktorat PRB).",
                        "Pilot perluasan: 1–2 kabupaten lain ikut mengukur IADI."
                    )
                ),
                PaperBlock.SubHeading("Kuartal 4 — Publikasi & Kampanye Nasional"),
                PaperBlock.BulletList(
                    listOf(
                        "Publikasi jurnal internasional (misal International Journal of Disaster Risk Reduction).",
                        "Lokakarya nasional: \"IADI: Indikator Baru Peringatan Dini Inklusif\".",
                        "Usulan ke UNDRR (regional Asia-Pasifik) sebagai national contribution to EW4All monitoring.",
                        "Masuk dalam pembahasan revisi Perka BNPB berikutnya."
                    )
                )
            )
        ),
        PaperSection(
            code = "8",
            title = "ANALISIS RISIKO DAN KEBERATAN",
            blocks = listOf(
                PaperBlock.TableBlock(
                    headers = listOf("Keberatan", "Jawaban"),
                    colWeights = listOf(0.36f, 0.64f),
                    rows = listOf(
                        listOf("\"Indikator terlalu banyak, memberatkan daerah.\"", "IADI modular — daerah dapat mulai dari Dimensi 1 (Reach Equity) dahulu. Tidak wajib sekaligus."),
                        listOf("\"Data warga rentan sensitif (PDP).\"", "IADI mengukur agregat — bukan data individu. Detail by-name hanya di level petugas, sesuai UU PDP."),
                        listOf("\"Tidak ada anggaran untuk ini.\"", "IADI mengukur yang sudah dilakukan dengan data yang sudah ada. Tidak butuh anggaran baru, butuh standardisasi pengukuran."),
                        listOf("\"Sudah ada Sendai Framework.\"", "IADI melengkapi Sendai — bukan mengganti. Target G mengukur availability & coverage; IADI mengukur equity of action."),
                        listOf("\"Ini hanya klaim lokal.\"", "SIPAGAR KITA adalah bukti empiris pertama di Indonesia — data dapat diverifikasi BNPB/BRIN."),
                        listOf("\"Nanti jadi ajang lomba antar-daerah.\"", "IADI bukan lomba — tapi alat perbaikan berkelanjutan. Daerah skor rendah dibantu, bukan dihukum."),
                        listOf("\"Ini akan mengganggu birokrasi yang sudah ada.\"", "IADI dirancang melengkapi IKD — cukup tagging pada data yang sudah dilaporkan.")
                    )
                ),
                PaperBlock.SubHeading("Mitigasi Risiko Utama"),
                PaperBlock.BulletList(
                    listOf(
                        "Risiko politik: IADI bisa dibaca sebagai kritik terhadap kinerja daerah lain. Mitigasi: framing sebagai common good, bukan ranking; publikasi bersifat learning-oriented, bukan naming-and-shaming.",
                        "Risiko metodologis: bobot judgmental bisa diperdebatkan. Mitigasi: uji Delphi dan analisis sensitivitas.",
                        "Risiko implementasi: kualitas data daerah bervariasi. Mitigasi: modul pelatihan & pendampingan teknis."
                    )
                )
            )
        ),
        PaperSection(
            code = "9",
            title = "KESIMPULAN DAN REKOMENDASI",
            blocks = listOf(
                PaperBlock.SubHeading("9.1 Kesimpulan"),
                PaperBlock.BulletList(
                    listOf(
                        "Indikator peringatan dini yang ada belum memadai untuk mengukur kualitas aksi inklusif-responsif gender.",
                        "IADI menawarkan kerangka pengukuran baru — 5 dimensi, 20 sub-indikator, skor 0–100 — yang mengukur keadilan aksi dini, bukan hanya kecepatan transmisi.",
                        "SIPAGAR KITA membuktikan bahwa indikator ini dapat diukur — dengan data, audit, dan akuntabilitas.",
                        "IADI dapat diselaraskan dengan kerangka global dan nasional — Sendai, EW4All, SDG, IKD, Destana, UU 24/2007, UU 8/2016, UU 27/2022.",
                        "Adopsi nasional membutuhkan peta jalan 12 bulan — konsolidasi bukti, validasi akademik, usulan kebijakan, publikasi & kampanye."
                    )
                ),
                PaperBlock.SubHeading("9.2 Rekomendasi"),
                PaperBlock.BulletList(
                    listOf(
                        "Pemerintah Kabupaten Mukomuko: Tetapkan SIPAGAR KITA sebagai instrumen resmi melalui Perbup/SK Bupati; tetapkan Mukomuko sebagai pilot pengukuran IADI; laporkan hasil baseline IADI ke BNPB dan Bappenas.",
                        "BNPB: Pertimbangkan IADI sebagai indikator pelengkap dalam penilaian Pusdalops/Destana; bentuk kelompok kerja lintas direktorat untuk validasi metodologi.",
                        "Bappenas: Pertimbangkan IADI dalam kerangka RPJMN 2025–2029 sebagai indikator kualitas aksi dini.",
                        "BRIN: Kolaborasi riset validasi IADI dengan data spasial GEOMIMO dan data aksi SIPAGAR KITA.",
                        "UNDRR: Pertimbangkan IADI sebagai kontribusi Indonesia pada EW4All monitoring.",
                        "Akademisi dan LSM: Uji validitas dan reliabilitas IADI lintas daerah; advokasi inklusi dalam kebijakan peringatan dini."
                    )
                )
            )
        ),
        PaperSection(
            code = "10",
            title = "PENUTUP",
            blocks = listOf(
                PaperBlock.KeyQuote(
                    label = "Kalimat Penutup",
                    quote = "\"Peringatan dini yang inklusif-responsif gender-kemanusiaan bukan hanya soal " +
                        "teknologi. Ia soal siapa yang mendengar lebih dulu, siapa yang dijemput lebih " +
                        "awal, dan siapa yang tidak boleh tertinggal. Inilah wujud kehadiran negara di garda terdepan.\""
                ),
                PaperBlock.Paragraph(
                    "Working Paper IADI v1.0 ini adalah undangan terbuka bagi semua pihak — pemerintah, " +
                        "akademisi, masyarakat sipil, dan komunitas internasional — untuk bersama-sama " +
                        "mengukur keadilan aksi dini, bukan hanya kecepatan pesan."
                )
            )
        )
    )

    val bibliography: List<String> = listOf(
        "Basher, R. (2006). Global early warning systems for natural hazards: systematic and people-centred. Philosophical Transactions of the Royal Society A, 364(1845), 2167–2182.",
        "Core Humanitarian Standard Alliance. (2014). Core Humanitarian Standard on Quality and Accountability (CHS).",
        "Crenshaw, K. (1989). Demarginalizing the intersection of race and sex. University of Chicago Legal Forum, 1989(1), 139–167.",
        "IASC. (2019). Guidelines on Inclusion of Persons with Disabilities in Humanitarian Action. Inter-Agency Standing Committee.",
        "IFRC. (2011). Public Awareness and Public Education for Disaster Risk Reduction: A Guide. International Federation of Red Cross and Red Crescent Societies.",
        "Kelman, I., & Glantz, M. H. (2014). Early warning systems defined. In Reducing Disaster: Early Warning Systems for Climate Change (pp. 89–108). Springer.",
        "Peraturan BNPB No. 5 Tahun 2017 tentang Pedoman Penyusunan Rencana Rehabilitasi dan Rekonstruksi Pascabencana.",
        "Peraturan Bupati Mukomuko No. 16 Tahun 2024 tentang Tata Naskah Dinas.",
        "Peraturan Kepala BNPB No. 1 Tahun 2012 tentang Pedoman Umum Desa/Kelurahan Tangguh Bencana.",
        "Peraturan Kepala BNPB No. 3 Tahun 2016 tentang Pedoman Penyelenggaraan Pusat Pengendalian Operasi Penanggulangan Bencana.",
        "Peraturan Kepala BNPB No. 15 Tahun 2011 tentang Pedoman JITUPASNA.",
        "Sphere Association. (2018). The Sphere Handbook: Humanitarian Charter and Minimum Standards in Humanitarian Response (4th ed.).",
        "UNDRR. (2015). Sendai Framework for Disaster Risk Reduction 2015–2030. United Nations Office for Disaster Risk Reduction.",
        "UNDRR. (2022). Global Status of Multi-Hazard Early Warning Systems: Target G. United Nations Office for Disaster Risk Reduction.",
        "UNDRR. (2023). Early Warnings for All: Executive Action Plan 2023–2027. United Nations Office for Disaster Risk Reduction.",
        "UNISDR. (2006). Developing Early Warning Systems: A Checklist. United Nations International Strategy for Disaster Reduction.",
        "Undang-Undang Republik Indonesia No. 8 Tahun 2016 tentang Penyandang Disabilitas.",
        "Undang-Undang Republik Indonesia No. 24 Tahun 2007 tentang Penanggulangan Bencana.",
        "Undang-Undang Republik Indonesia No. 27 Tahun 2022 tentang Pelindungan Data Pribadi.",
        "Wisner, B., Blaikie, P., Cannon, T., & Davis, I. (2004). At Risk: Natural Hazards, People's Vulnerability and Disasters (2nd ed.). Routledge."
    )

    val appendixAFormRows: List<List<String>> = listOf(
        listOf("1.1", "Rasio waktu terima warga rentan vs umum", "", "", ""),
        listOf("1.2", "% warga rentan ≤15 menit menerima peringatan", "", "", ""),
        listOf("1.3", "Jumlah kanal aksesibel aktif per kecamatan", "", "", ""),
        listOf("1.4", "% desa blank spot dengan jalur alternatif", "", "", ""),
        listOf("2.1", "% warga rentan terdata by-name by-address", "", "", ""),
        listOf("2.2", "Rasio waktu jemput pertama rentan vs umum", "", "", ""),
        listOf("2.3", "% warga rentan dievakuasi sebelum puncak", "", "", ""),
        listOf("2.4", "% shelter ramah disabilitas & ibu hamil", "", "", ""),
        listOf("3.1", "% posko memenuhi standar Sphere WASH", "", "", ""),
        listOf("3.2", "% posko dengan bilik aman terpisah", "", "", ""),
        listOf("3.3", "% posko dengan ruang ramah anak aktif", "", "", ""),
        listOf("3.4", "% posko menyediakan porsi khusus gizi", "", "", ""),
        listOf("4.1", "% posko dengan kanal GBV anonim & terlatih", "", "", ""),
        listOf("4.2", "% relawan TRC/KSB terlatih PFA & inklusi", "", "", ""),
        listOf("4.3", "% kasus GBV tercatat & ditangani sesuai SOP", "", "", ""),
        listOf("4.4", "Waktu respons psikososial pertama (menit)", "", "", ""),
        listOf("5.1", "% laporan warga ditindaklanjuti ≤ SLA 25 mnt", "", "", ""),
        listOf("5.2", "Ketersediaan audit trail aksi inklusif (biner)", "", "", ""),
        listOf("5.3", "Publikasi agregat transparansi inklusi (biner)", "", "", ""),
        listOf("5.4", "% mandat delegasi tercatat & tercabut (SLA)", "", "", "")
    )

    val appendixAScoringNotes: List<String> = listOf(
        "Skor Dimensi 1 (Reach Equity) = rata-rata(1.1–1.4) × 0,25",
        "Skor Dimensi 2 (Prioritized Rescue) = rata-rata(2.1–2.4) × 0,25",
        "Skor Dimensi 3 (Dignity in Shelter) = rata-rata(3.1–3.4) × 0,20",
        "Skor Dimensi 4 (Protection & Psychosocial) = rata-rata(4.1–4.4) × 0,15",
        "Skor Dimensi 5 (Accountability & Transparency) = rata-rata(5.1–5.4) × 0,15",
        "Skor Total IADI = penjumlahan seluruh skor dimensi (rentang 0–100)"
    )

    val glossaryItems: List<Pair<String, String>> = listOf(
        "Aksi dini (early action)" to "tindakan yang dilakukan sebelum atau saat bencana untuk mencegah/mengurangi dampak.",
        "Inklusif" to "menjangkau semua tanpa kecuali.",
        "Responsif gender" to "memperhitungkan perbedaan kebutuhan, peran, akses, dan dampak antara perempuan dan laki-laki.",
        "Interseksionalitas" to "kerentanan hasil kombinasi identitas.",
        "By-name by-address" to "data per nama, per alamat, untuk prioritas pra-bencana.",
        "Sphere Standards" to "standar minimum kemanusiaan internasional.",
        "CHS" to "Core Humanitarian Standard.",
        "PFA" to "Psychological First Aid.",
        "GBV" to "Gender-Based Violence.",
        "GEDSI" to "Gender Equality, Disability, and Social Inclusion.",
        "WASH" to "Water, Sanitation, Hygiene.",
        "MHEWS" to "Multi-Hazard Early Warning System.",
        "EW4All" to "Early Warning for All.",
        "IADI" to "Inclusive Early Action Index.",
        "IKD" to "Indeks Kapasitas Daerah.",
        "IRBI" to "Indeks Risiko Bencana Indonesia.",
        "Destana / KSB / SPAB" to "Desa Tangguh Bencana / Keluarga Siaga Bencana / Satuan Pendidikan Aman Bencana."
    )

    const val CITATION_TEXT =
        "Hitatun Arazak (2026). Working Paper IADI v1.0: Indeks Aksi Dini Inklusif — Kerangka Pengukuran " +
            "Baru untuk Peringatan Dini yang Inklusif, Responsif Gender, dan Berbasis Standar " +
            "Kemanusiaan (WP/IADI/001/2026). Pusdalops-PB BPBD Kabupaten Mukomuko."
}
