package com.example.data.local

/**
 * Konstanta kategori aset peralatan & kendaraan operasional TRC BPBD.
 */
object TrcAssetCategory {
    const val PERAHU_KARET = "PERAHU_KARET"
    const val GENSET = "GENSET"
    const val POMPA_AIR = "POMPA_AIR"
    const val CHAINSAW = "CHAINSAW"
    const val KENDARAAN = "KENDARAAN"
    const val KOMUNIKASI = "KOMUNIKASI"
    const val LAINNYA = "LAINNYA"
}

/**
 * Konstanta status kesiapan operasional aset TRC.
 */
object TrcAssetStatus {
    const val READY = "READY"
    const val IN_USE = "IN_USE"
    const val MAINTENANCE = "MAINTENANCE"
    const val DAMAGED = "DAMAGED"
}

/**
 * Konstanta jenis riwayat log aset TRC.
 */
object TrcAssetLogType {
    const val SERVICE = "SERVICE"
    const val CHECKOUT = "CHECKOUT"
    const val CHECKIN = "CHECKIN"
    const val INSPECTION = "INSPECTION"
    const val REPAIR = "REPAIR"
}

/**
 * Konstanta status sinkronisasi lokal Room ke Cloud Firestore.
 */
object TrcAssetSyncStatus {
    const val PENDING_RELAY = "PENDING_RELAY"
    const val SENT_CLOUD = "SENT_CLOUD"
}
