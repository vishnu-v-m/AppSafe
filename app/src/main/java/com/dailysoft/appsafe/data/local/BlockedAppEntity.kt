package com.dailysoft.appsafe.data.local

import androidx.room.Entity

/**
 * Room Entity representing a blocked package indexed by composite primary key (packageName, userId).
 * Blocked applications are strictly prohibited from launching or running anywhere on the system.
 */
@Entity(
    tableName = "blocked_apps",
    primaryKeys = ["packageName", "userId"]
)
data class BlockedAppEntity(
    val packageName: String,
    val userId: Int = 0,
    val isBlocked: Boolean = true,
    val reason: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)