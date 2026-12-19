package com.dailysoft.appsafe.domain.model

/**
 * Composite key representing an application identity strictly by packageName and userId.
 * Used to disambiguate cloned apps, dual apps, and work profiles with identical display names.
 */
data class AppIdentity(
    val packageName: String,
    val userId: Int
)