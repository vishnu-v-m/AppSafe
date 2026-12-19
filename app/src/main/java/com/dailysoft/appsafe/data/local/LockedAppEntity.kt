package com.dailysoft.appsafe.data.local

import androidx.room.Entity

/**
 * Room Entity representing a locked package indexed strictly by composite primary key (packageName, userId).
 */
@Entity(
    tableName = "locked_apps",
    primaryKeys = ["packageName", "userId"]
)
data class LockedAppEntity(
    val packageName: String,
    val userId: Int,
    val isLocked: Boolean = true,
    val customPinHash: String? = null,
    val customPinSalt: String? = null,
    val passwordHint: String? = null,
    val biometricEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)