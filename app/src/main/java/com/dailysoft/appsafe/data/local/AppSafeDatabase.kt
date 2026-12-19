package com.dailysoft.appsafe.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * SQLCipher Encrypted Room Database for App Safe locked package storage.
 */
@Database(
    entities = [LockedAppEntity::class, BlockedAppEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class AppSafeDatabase : RoomDatabase() {
    abstract fun appSafeDao(): AppSafeDao
}