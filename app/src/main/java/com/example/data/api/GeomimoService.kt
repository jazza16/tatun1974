package com.example.data.api

import kotlinx.coroutines.delay

/**
 * Representasi koordinat awal dan ujung vektor panah arah sebaran angin/asap pada peta.
 */
data class GeomimoWindVector(
    val originLat: Double,
    val originLon: Double,
    val tipLat: Double,
    val tipLon: Double
)

/**
 * Kontrak data standar hasil prediksi Karhutla GEOMIMO BRIN.
 * UI hanya bergantung pada data class ini sehingga sumber data (Simulasi vs API resmi BRIN)
 * dapat ditukar tanpa menyentuh kode Jetpack Compose.
 */
data class GeomimoResponse(
    val statusRisiko: String,
    val titikPanas: Int,
    val arahAngin: String,
    val estimasiSebaran: String,
    val isSimulated: Boolean = true,
    val bannerLabel: String = "AI PREDICTION ACTIVE: Data Simulasi BRIN",
    val sumberData: String = "Sumber: FIRMS, BMKG, & Prediksi AI GEOMIMO (Simulasi)",
    val spreadPlumePoints: List<Pair<Double, Double>> = DEFAULT_MUKOMUKO_PLUME_POINTS,
    val windVectors: List<GeomimoWindVector> = DEFAULT_MUKOMUKO_WIND_VECTORS
) {
    companion object {
        val DEFAULT_MUKOMUKO_PLUME_POINTS: List<Pair<Double, Double>> = listOf(
            -2.875 to 101.470,
            -2.835 to 101.515,
            -2.720 to 101.395,
            -2.680 to 101.320,
            -2.745 to 101.290,
            -2.850 to 101.400
        )

        val DEFAULT_MUKOMUKO_WIND_VECTORS: List<GeomimoWindVector> = listOf(
            -2.905 to 101.525,
            -2.845 to 101.495,
            -2.795 to 101.445,
            -2.745 to 101.395,
            -2.695 to 101.345,
            -2.855 to 101.385
        ).map { (lat, lon) ->
            GeomimoWindVector(
                originLat = lat,
                originLon = lon,
                tipLat = lat + 0.075,
                tipLon = lon - 0.075
            )
        }
    }
}

/**
 * Abstraction Layer / Soket Layanan Data Prediksi AI GEOMIMO BRIN.
 * Mengatur sakelar tunggal antara mode data simulasi (dummy) dan integrasi API resmi BRIN.
 */
class GeomimoService(
    private val useDummyData: Boolean = true
) {

    /**
     * Mengambil data prediksi risiko dan sebaran asap/angin Karhutla GEOMIMO BRIN.
     * Cukup ubah `useDummyData` ke `false` dan aktifkan blok Retrofit/OkHttp saat API resmi BRIN tersedia.
     */
    suspend fun fetchGeomimoData(): GeomimoResponse {
        val useDummyData = this.useDummyData

        if (useDummyData) {
            delay(2000L)
            return GeomimoResponse(
                statusRisiko = "TINGGI",
                titikPanas = 18,
                arahAngin = "Barat Laut (12 km/jam)",
                estimasiSebaran = "450 Hektar",
                isSimulated = true
            )
        }

        // =========================================================================
        // KERANGKA INTEGRASI API RESMI GEOMIMO BRIN (Retrofit / OkHttp)
        // Aktifkan blok di bawah saat endpoint produksi & kredensial BRIN tersedia:
        // =========================================================================
        /*
        val okHttpClient = okhttp3.OkHttpClient.Builder()
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .build()

        val retrofit = retrofit2.Retrofit.Builder()
            .baseUrl("https://geomimo.brin.go.id/api/v1/")
            .client(okHttpClient)
            .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
            .build()

        // interface BrinGeomimoApi {
        //     @retrofit2.http.GET("karhutla/prediction")
        //     suspend fun getMukomukoPrediction(
        //         @retrofit2.http.Query("kabupaten") kabupaten: String = "Mukomuko"
        //     ): GeomimoResponse
        // }
        //
        // val api = retrofit.create(BrinGeomimoApi::class.java)
        // return api.getMukomukoPrediction().copy(
        //     isSimulated = false,
        //     bannerLabel = "AI PREDICTION ACTIVE: Data Resmi GEOMIMO BRIN",
        //     sumberData = "Sumber: FIRMS, BMKG, & Prediksi AI GEOMIMO BRIN"
        // )
        */

        throw IllegalStateException(
            "Koneksi API produksi GEOMIMO BRIN belum diaktifkan. Set useDummyData = true untuk mode simulasi."
        )
    }
}
