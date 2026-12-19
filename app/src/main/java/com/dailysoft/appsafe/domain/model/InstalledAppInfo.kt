package com.dailysoft.appsafe.domain.model

import android.graphics.drawable.Drawable

/**
 * Presentation domain model for installed applications displayed in the App Safe dashboard.
 */
data class InstalledAppInfo(
    val label: String,
    val packageName: String,
    val userId: Int,
    val isWorkProfile: Boolean = false,
    val isCloned: Boolean = false,
    val icon: Drawable? = null,
    val isLocked: Boolean = false,
    val isBlocked: Boolean = false,
    val hasCustomPin: Boolean = false,
    val passwordHint: String? = null,
    val biometricEnabled: Boolean = true,
    val isLockoutActive: Boolean = false,
    val remainingLockoutMillis: Long = 0L
) {
    val identity: AppIdentity get() = AppIdentity(packageName, userId)
}