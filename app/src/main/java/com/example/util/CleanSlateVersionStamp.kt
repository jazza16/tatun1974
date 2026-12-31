package com.example.util

import com.example.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Transaction
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.storage.StorageMetadata

/**
 * Helper sentral additive untuk menyisipkan metadata versi aplikasi:
 * - `appVersionCode = BuildConfig.VERSION_CODE`
 * - `appVersionName = BuildConfig.VERSION_NAME`
 * pada seluruh jalur tulis operasional Cloud Firestore & custom metadata Firebase Storage
 * guna memenuhi Permanent Version Guard (`appVersionCode >= 37`).
 *
 * Prinsip keamanan & idempotensi:
 * - 6 koleksi whitelist (`officers`, `officer_credentials`, `app_settings`, `ews_sensors`,
 *   `bpbd_volunteers`, `preparedness_education_messages`) OTOMATIS dilewati.
 * - Jika payload sudah memiliki `appVersionCode` / `appVersionName`, nilainya ditimpa
 *   dengan versi build yang sedang berjalan (idempoten).
 * - Mempertahankan `SetOptions.merge()` / `mergeFields()` dan seluruh field bisnis apa adanya.
 */
object CleanSlateVersionStamp {
    const val FIELD_APP_VERSION_CODE = "appVersionCode"
    const val FIELD_APP_VERSION_NAME = "appVersionName"
    const val MIN_OPERATIONAL_VERSION_CODE = 37

    val WHITELIST_COLLECTIONS: Set<String> = setOf(
        "officers",
        "officer_credentials",
        "app_settings",
        "ews_sensors",
        "bpbd_volunteers",
        "preparedness_education_messages"
    )

    fun isWhitelistedPath(firestorePath: String?): Boolean {
        if (firestorePath.isNullOrBlank()) return false
        val rootCollection = firestorePath.trim().trimStart('/').substringBefore('/')
        return rootCollection in WHITELIST_COLLECTIONS
    }

    fun currentVersionCode(): Int = BuildConfig.VERSION_CODE

    fun currentVersionName(): String = BuildConfig.VERSION_NAME

    fun withVersionCode(payload: Map<String, Any?>): HashMap<String, Any?> {
        return withVersionMetadata(payload)
    }

    fun withVersionCodeNonNull(payload: Map<String, Any>): HashMap<String, Any> {
        return withVersionMetadataNonNull(payload)
    }

    fun withVersionMetadata(payload: Map<String, Any?>): HashMap<String, Any?> {
        return HashMap<String, Any?>(payload.size + 2).apply {
            putAll(payload)
            put(FIELD_APP_VERSION_CODE, BuildConfig.VERSION_CODE)
            put(FIELD_APP_VERSION_NAME, BuildConfig.VERSION_NAME)
        }
    }

    fun withVersionMetadataNonNull(payload: Map<String, Any>): HashMap<String, Any> {
        return HashMap<String, Any>(payload.size + 2).apply {
            putAll(payload)
            put(FIELD_APP_VERSION_CODE, BuildConfig.VERSION_CODE)
            put(FIELD_APP_VERSION_NAME, BuildConfig.VERSION_NAME)
        }
    }

    fun stampIfOperational(path: String?, payload: Map<String, Any?>): Map<String, Any?> {
        return if (isWhitelistedPath(path)) payload else withVersionMetadata(payload)
    }

    fun StorageMetadata.Builder.withAppVersionCode(): StorageMetadata.Builder {
        return setCustomMetadata(FIELD_APP_VERSION_CODE, BuildConfig.VERSION_CODE.toString())
            .setCustomMetadata(FIELD_APP_VERSION_NAME, BuildConfig.VERSION_NAME)
    }
}

/**
 * Ekstensi `DocumentReference.set(...)` dengan penyisipan otomatis `appVersionCode` & `appVersionName`
 * (idempoten; otomatis melewati 6 koleksi whitelist).
 */
fun DocumentReference.setWithVersion(data: Map<String, Any?>): Task<Void> {
    return set(CleanSlateVersionStamp.stampIfOperational(path, data))
}

fun DocumentReference.setMergeWithVersion(data: Map<String, Any?>): Task<Void> {
    return set(CleanSlateVersionStamp.stampIfOperational(path, data), SetOptions.merge())
}

fun DocumentReference.setWithVersion(data: Map<String, Any?>, options: SetOptions): Task<Void> {
    return set(CleanSlateVersionStamp.stampIfOperational(path, data), options)
}

/**
 * Ekstensi `DocumentReference.update(...)` yang selalu menyertakan `appVersionCode` & `appVersionName`
 * agar guard `affectedKeys().hasAny(['appVersionCode'])` terpenuhi (melewati whitelist).
 */
fun DocumentReference.updateWithVersion(data: Map<String, Any?>): Task<Void> {
    return update(CleanSlateVersionStamp.stampIfOperational(path, data))
}

fun DocumentReference.updateWithVersion(
    field: String,
    value: Any?,
    vararg moreFieldsAndValues: Any?
): Task<Void> {
    if (CleanSlateVersionStamp.isWhitelistedPath(path)) {
        return update(field, value, *moreFieldsAndValues)
    }
    val map = HashMap<String, Any?>()
    map[field] = value
    var i = 0
    while (i + 1 < moreFieldsAndValues.size) {
        val key = moreFieldsAndValues[i] as? String
        if (key != null) {
            map[key] = moreFieldsAndValues[i + 1]
        }
        i += 2
    }
    map[CleanSlateVersionStamp.FIELD_APP_VERSION_CODE] = BuildConfig.VERSION_CODE
    map[CleanSlateVersionStamp.FIELD_APP_VERSION_NAME] = BuildConfig.VERSION_NAME
    return update(map)
}

/**
 * Ekstensi `CollectionReference.add(...)` dengan penyisipan otomatis `appVersionCode` & `appVersionName`
 * (idempoten; otomatis melewati 6 koleksi whitelist).
 */
fun CollectionReference.addWithVersion(data: Map<String, Any?>): Task<DocumentReference> {
    return add(CleanSlateVersionStamp.stampIfOperational(path, data))
}

/**
 * Ekstensi `WriteBatch` dengan penyisipan otomatis `appVersionCode` & `appVersionName`.
 */
fun WriteBatch.setWithVersion(ref: DocumentReference, data: Map<String, Any?>): WriteBatch {
    return set(ref, CleanSlateVersionStamp.stampIfOperational(ref.path, data))
}

fun WriteBatch.setMergeWithVersion(ref: DocumentReference, data: Map<String, Any?>): WriteBatch {
    return set(ref, CleanSlateVersionStamp.stampIfOperational(ref.path, data), SetOptions.merge())
}

fun WriteBatch.setWithVersion(
    ref: DocumentReference,
    data: Map<String, Any?>,
    options: SetOptions
): WriteBatch {
    return set(ref, CleanSlateVersionStamp.stampIfOperational(ref.path, data), options)
}

fun WriteBatch.updateWithVersion(ref: DocumentReference, data: Map<String, Any?>): WriteBatch {
    return update(ref, CleanSlateVersionStamp.stampIfOperational(ref.path, data))
}

/**
 * Ekstensi `Transaction` dengan penyisipan otomatis `appVersionCode` & `appVersionName`.
 */
fun Transaction.setWithVersion(ref: DocumentReference, data: Map<String, Any?>): Transaction {
    return set(ref, CleanSlateVersionStamp.stampIfOperational(ref.path, data))
}

fun Transaction.setMergeWithVersion(ref: DocumentReference, data: Map<String, Any?>): Transaction {
    return set(ref, CleanSlateVersionStamp.stampIfOperational(ref.path, data), SetOptions.merge())
}

fun Transaction.setWithVersion(
    ref: DocumentReference,
    data: Map<String, Any?>,
    options: SetOptions
): Transaction {
    return set(ref, CleanSlateVersionStamp.stampIfOperational(ref.path, data), options)
}

fun Transaction.updateWithVersion(ref: DocumentReference, data: Map<String, Any?>): Transaction {
    return update(ref, CleanSlateVersionStamp.stampIfOperational(ref.path, data))
}
