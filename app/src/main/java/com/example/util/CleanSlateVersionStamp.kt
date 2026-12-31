package com.example.util

import com.example.BuildConfig
import com.google.firebase.storage.StorageMetadata

/**
 * Helper additive untuk menyisipkan metadata `appVersionCode` pada seluruh
 * payload tulis operasional Cloud Firestore & custom metadata Firebase Storage
 * guna memenuhi Permanent Version Guard (`appVersionCode >= 37`).
 */
object CleanSlateVersionStamp {
    const val FIELD_APP_VERSION_CODE = "appVersionCode"
    const val MIN_OPERATIONAL_VERSION_CODE = 37

    fun currentVersionCode(): Int = BuildConfig.VERSION_CODE

    fun withVersionCode(payload: Map<String, Any?>): HashMap<String, Any?> {
        return HashMap<String, Any?>(payload.size + 1).apply {
            putAll(payload)
            put(FIELD_APP_VERSION_CODE, BuildConfig.VERSION_CODE)
        }
    }

    fun withVersionCodeNonNull(payload: Map<String, Any>): HashMap<String, Any> {
        return HashMap<String, Any>(payload.size + 1).apply {
            putAll(payload)
            put(FIELD_APP_VERSION_CODE, BuildConfig.VERSION_CODE)
        }
    }

    fun StorageMetadata.Builder.withAppVersionCode(): StorageMetadata.Builder {
        return setCustomMetadata(FIELD_APP_VERSION_CODE, BuildConfig.VERSION_CODE.toString())
    }
}
