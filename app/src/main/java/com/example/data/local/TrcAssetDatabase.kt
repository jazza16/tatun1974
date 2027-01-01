package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TrcAssetEntity::class, TrcAssetLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class TrcAssetDatabase : RoomDatabase() {

    abstract fun trcAssetDao(): TrcAssetDao

    companion object {
        private const val DATABASE_NAME = "trc_assets.db"

        @Volatile
        private var INSTANCE: TrcAssetDatabase? = null

        fun getInstance(context: Context): TrcAssetDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrcAssetDatabase::class.java,
                    DATABASE_NAME
                )
                    .apply {
                        if (com.example.BuildConfig.DEBUG) {
                            fallbackToDestructiveMigration(true)
                        }
                    }
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun resetAndDeleteDatabase(context: Context) {
            synchronized(this) {
                try {
                    INSTANCE?.close()
                } catch (_: Exception) {
                }
                INSTANCE = null
                try {
                    context.applicationContext.deleteDatabase(DATABASE_NAME)
                } catch (_: Exception) {
                }
            }
        }
    }
}
