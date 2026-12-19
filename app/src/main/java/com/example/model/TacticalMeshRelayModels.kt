package com.example.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class MeshNodeType(val code: String, val label: String) {
    TRC_HP("TRC_HP", "HP TRC Lapangan"),
    DRONE_RELAY("DRONE_RELAY", "Drone Relay"),
    GATEWAY("GATEWAY", "Posko Gateway");

    companion object {
        fun fromCode(code: String?): MeshNodeType =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: TRC_HP
    }
}

enum class MeshPacketPriority(val code: String, val rank: Int, val label: String) {
    SOS_CRITICAL("SOS_CRITICAL", 0, "SOS KRITIS"),
    URGENT("URGENT", 1, "MENDESAK"),
    NORMAL("NORMAL", 2, "NORMAL");

    companion object {
        fun fromCode(code: String?): MeshPacketPriority =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: NORMAL
    }
}

data class MeshRelayEnvelope(
    val packetId: String,
    val originNodeId: String,
    val originNodeType: MeshNodeType,
    val viaNodeId: String,
    val hopCount: Int,
    val ttl: Int,
    val seenBy: List<String>,
    val priority: MeshPacketPriority,
    val payloadType: String,
    val summaryText: String,
    val lat: Double,
    val lon: Double,
    val batteryPct: Int,
    val rssiDbm: Int,
    val timestamp: Long
)

data class MeshRelayLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String
)

object MeshRelayLegalBasisCatalog {
    val ALL_REGULATIONS: List<MeshRelayLegalBasisEntry> = listOf(
        MeshRelayLegalBasisEntry(
            id = "uu_24_2007_kom",
            regulationNumber = "UU No. 24 Tahun 2007",
            title = "Penanggulangan Bencana",
            keyProvision = "Menjamin kelangsungan informasi dan komunikasi darurat saat jaringan telekomunikasi komersial lumpuh."
        ),
        MeshRelayLegalBasisEntry(
            id = "perka_bnpb_3_2016_kom",
            regulationNumber = "Perka BNPB No. 3 Tahun 2016",
            title = "Sistem Komando Penanganan Darurat Bencana",
            keyProvision = "Menetapkan jalur komunikasi alternatif posko utama dan tim lapangan TRC."
        ),
        MeshRelayLegalBasisEntry(
            id = "uu_36_1999",
            regulationNumber = "UU No. 36 Tahun 1999",
            title = "Telekomunikasi",
            keyProvision = "Operasi komunikasi radio/relay lokal jarak pendek untuk misi kemanusiaan dan tanggap darurat."
        ),
        MeshRelayLegalBasisEntry(
            id = "pm_37_2020_drone",
            regulationNumber = "Permenhub PM No. 37 Tahun 2020",
            title = "Pengoperasian Pesawat Udara Tanpa Awak",
            keyProvision = "Kesiapan soket relay udara drone wajib mematuhi batas ketinggian & koordinasi ruang udara operasi darurat."
        ),
        MeshRelayLegalBasisEntry(
            id = "uu_27_2022_mesh",
            regulationNumber = "UU No. 27 Tahun 2022 (UU PDP)",
            title = "Pelindungan Data Pribadi",
            keyProvision = "Paket relay multi-hop hanya memuat ringkasan taktis non-PII (koordinat, status, dan kode unit) tanpa NIK."
        )
    )
}

/**
 * Mesin forwarding multi-hop murni (additive, TIDAK memodifikasi Mesh frozen core).
 * Mendukung aturan TTL, daftar `seenBy` anti-loop, deduplikasi `packetId`, prioritas SOS,
 * serta kontrak JSON soket Drone Relay.
 */
object TacticalMeshRelayEngine {

    const val DEFAULT_TTL = 4
    const val MAX_TTL = 8

    fun canOperateMeshRelay(role: String?): Boolean {
        val lower = role?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (lower.isBlank() || lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) {
            return false
        }
        return listOf(
            "manajer", "kalak", "kepala pelaksana", "pusdalops", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "operator", "trc", "logistik", "posko", "sar", "basarnas", "relawan"
        ).any { lower.contains(it) }
    }

    fun parseSeenBy(csv: String): List<String> =
        csv.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()

    fun joinSeenBy(nodes: List<String>): String =
        nodes.map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString(",")

    fun shouldForward(envelope: MeshRelayEnvelope, currentNodeId: String): Boolean {
        val cleanNode = currentNodeId.trim()
        if (cleanNode.isBlank()) return false
        if (envelope.hopCount >= envelope.ttl) return false
        if (envelope.ttl !in 1..MAX_TTL) return false
        if (envelope.seenBy.any { it.equals(cleanNode, ignoreCase = true) }) return false
        return true
    }

    fun forwardEnvelope(
        envelope: MeshRelayEnvelope,
        currentNodeId: String,
        currentNodeType: MeshNodeType,
        rssiDbm: Int,
        batteryPct: Int,
        forwardedAtMillis: Long = System.currentTimeMillis()
    ): MeshRelayEnvelope? {
        if (!shouldForward(envelope, currentNodeId)) return null
        val updatedSeen = (envelope.seenBy + currentNodeId.trim()).distinct()
        return envelope.copy(
            viaNodeId = "${currentNodeId.trim()} (${currentNodeType.code})",
            hopCount = envelope.hopCount + 1,
            seenBy = updatedSeen,
            rssiDbm = rssiDbm.coerceIn(-120, 0),
            batteryPct = batteryPct.coerceIn(0, 100),
            timestamp = forwardedAtMillis
        )
    }

    fun dedupeByPacketId(envelopes: List<MeshRelayEnvelope>): List<MeshRelayEnvelope> {
        val map = LinkedHashMap<String, MeshRelayEnvelope>()
        for (env in envelopes) {
            val existing = map[env.packetId]
            if (existing == null || env.hopCount < existing.hopCount) {
                map[env.packetId] = env
            }
        }
        return map.values.toList()
    }

    fun sortByPriority(envelopes: List<MeshRelayEnvelope>): List<MeshRelayEnvelope> =
        envelopes.sortedWith(
            compareBy<MeshRelayEnvelope> { it.priority.rank }
                .thenByDescending { it.timestamp }
        )

    fun formatHopBadge(
        hopCount: Int,
        ttl: Int,
        originNodeId: String,
        viaNodeId: String
    ): String {
        val origin = originNodeId.ifBlank { "-" }
        val via = viaNodeId.ifBlank { origin }
        return "HOP $hopCount/$ttl • $origin • VIA $via"
    }

    fun buildDroneSocketPayloadJson(envelope: MeshRelayEnvelope): String {
        val seenArray = JSONArray()
        envelope.seenBy.forEach { seenArray.put(it) }
        return JSONObject().apply {
            put("protocol", "SIPAGAR-MESH-RELAY/1.0")
            put("packetId", envelope.packetId)
            put("originNodeId", envelope.originNodeId)
            put("originNodeType", envelope.originNodeType.code)
            put("viaNodeId", envelope.viaNodeId)
            put("hopCount", envelope.hopCount)
            put("ttl", envelope.ttl)
            put("seenBy", seenArray)
            put("priority", envelope.priority.code)
            put("payloadType", envelope.payloadType)
            put("summaryText", envelope.summaryText)
            put("lat", envelope.lat)
            put("lon", envelope.lon)
            put("batteryPct", envelope.batteryPct)
            put("rssiDbm", envelope.rssiDbm)
            put("timestamp", envelope.timestamp)
        }.toString()
    }

    fun parseDroneSocketPayloadJson(rawJson: String): Result<MeshRelayEnvelope> = runCatching {
        val json = JSONObject(rawJson)
        val packetId = json.getString("packetId").trim()
        require(packetId.isNotBlank()) { "packetId wajib diisi." }
        val seenArr = json.optJSONArray("seenBy") ?: JSONArray()
        val seenList = buildList {
            for (i in 0 until seenArr.length()) {
                val item = seenArr.optString(i).trim()
                if (item.isNotBlank()) add(item)
            }
        }
        val ttl = json.optInt("ttl", DEFAULT_TTL).coerceIn(1, MAX_TTL)
        val hop = json.optInt("hopCount", 0).coerceIn(0, ttl)
        MeshRelayEnvelope(
            packetId = packetId,
            originNodeId = json.optString("originNodeId", "DRONE-01").trim(),
            originNodeType = MeshNodeType.fromCode(json.optString("originNodeType", MeshNodeType.DRONE_RELAY.code)),
            viaNodeId = json.optString("viaNodeId", "DRONE-01").trim(),
            hopCount = hop,
            ttl = ttl,
            seenBy = if (seenList.isEmpty()) listOf(json.optString("originNodeId", "DRONE-01")) else seenList,
            priority = MeshPacketPriority.fromCode(json.optString("priority", MeshPacketPriority.NORMAL.code)),
            payloadType = json.optString("payloadType", "TELEMETRY").trim(),
            summaryText = json.optString("summaryText", "").trim().take(280),
            lat = json.optDouble("lat", -2.5833),
            lon = json.optDouble("lon", 101.1167),
            batteryPct = json.optInt("batteryPct", 100).coerceIn(0, 100),
            rssiDbm = json.optInt("rssiDbm", -70).coerceIn(-120, 0),
            timestamp = json.optLong("timestamp", System.currentTimeMillis())
        )
    }

    fun validatePacketInput(
        originNodeId: String,
        summaryText: String,
        ttl: Int,
        officerRole: String
    ): Result<Unit> {
        if (!canOperateMeshRelay(officerRole)) {
            return Result.failure(SecurityException("RBAC: Relay mesh taktis khusus petugas TRC/BPBD/SAR."))
        }
        if (originNodeId.trim().length < 2) {
            return Result.failure(IllegalArgumentException("ID Node asal minimal 2 karakter."))
        }
        if (summaryText.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Ringkasan paket taktis minimal 4 karakter."))
        }
        if (ttl !in 1..MAX_TTL) {
            return Result.failure(IllegalArgumentException("TTL wajib antara 1 hingga $MAX_TTL hop."))
        }
        return Result.success(Unit)
    }
}
