package com.dailysoft.appsafe.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for querying locked application rules.
 */
@Dao
interface AppSafeDao {

    @Query("SELECT * FROM locked_apps WHERE packageName = :packageName AND userId = :userId LIMIT 1")
    suspend fun getLockedApp(packageName: String, userId: Int): LockedAppEntity?

    @Query("SELECT * FROM locked_apps WHERE packageName = :packageName AND userId = :userId LIMIT 1")
    suspend fun getLockedAppSync(packageName: String, userId: Int): LockedAppEntity?

    @Query("SELECT * FROM locked_apps WHERE isLocked = 1")
    fun getAllLockedApps(): Flow<List<LockedAppEntity>>

    @Query("SELECT * FROM locked_apps WHERE isLocked = 1")
    suspend fun getAllLockedAppsSync(): List<LockedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(entity: LockedAppEntity)

    @Query("DELETE FROM locked_apps WHERE packageName = :packageName AND userId = :userId")
    suspend fun delete(packageName: String, userId: Int)

    // --- Blocked Apps DAO Methods ---
    @Query("SELECT * FROM blocked_apps WHERE packageName = :packageName AND userId = :userId LIMIT 1")
    suspend fun getBlockedApp(packageName: String, userId: Int): BlockedAppEntity?

    @Query("SELECT * FROM blocked_apps WHERE packageName = :packageName AND isBlocked = 1 LIMIT 1")
    suspend fun getBlockedAppByPackage(packageName: String): BlockedAppEntity?

    @Query("SELECT * FROM locked_apps WHERE packageName = :packageName AND isLocked = 1 LIMIT 1")
    suspend fun getLockedAppByPackage(packageName: String): LockedAppEntity?

    @Query("SELECT * FROM blocked_apps WHERE isBlocked = 1")
    fun getAllBlockedApps(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_apps WHERE isBlocked = 1")
    suspend fun getAllBlockedAppsSync(): List<BlockedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateBlocked(entity: BlockedAppEntity)

    @Query("DELETE FROM blocked_apps WHERE packageName = :packageName AND userId = :userId")
    suspend fun deleteBlocked(packageName: String, userId: Int)
}