package com.dailysoft.appsafe.data.repository

import com.dailysoft.appsafe.data.local.AppSafeDao
import com.dailysoft.appsafe.data.local.BlockedAppEntity
import com.dailysoft.appsafe.data.local.LockedAppEntity
import com.dailysoft.appsafe.data.security.SecurePreferences
import com.dailysoft.appsafe.data.security.SecurityUtils
import com.dailysoft.appsafe.domain.model.AppIdentity
import com.dailysoft.appsafe.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppSafeRepository @Inject constructor(
    private val securePreferences: SecurePreferences,
    private val appSafeDao: AppSafeDao
) {
    private val lockedPackagesCache = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val blockedPackagesCache = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    init {
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            refreshCaches()
        }
    }

    suspend fun refreshCaches() = withContext(Dispatchers.IO) {
        val lockedList = appSafeDao.getAllLockedAppsSync()
        val blockedList = appSafeDao.getAllBlockedAppsSync()

        lockedPackagesCache.clear()
        lockedList.forEach { if (it.isLocked) lockedPackagesCache.add(it.packageName) }

        blockedPackagesCache.clear()
        blockedList.forEach { if (it.isBlocked) blockedPackagesCache.add(it.packageName) }
    }

    fun isAppBlockedFast(packageName: String): Boolean {
        return blockedPackagesCache.contains(packageName)
    }

    fun isAppLockedFast(packageName: String): Boolean {
        if (lockedPackagesCache.contains(packageName)) return true
        if (isSettingsPackage(packageName) && lockedPackagesCache.contains("com.android.settings")) return true
        return false
    }

    // --- Onboarding Complete State ---
    fun isOnboardingComplete(): Boolean = securePreferences.isOnboardingComplete()

    fun setOnboardingComplete(complete: Boolean) = securePreferences.setOnboardingComplete(complete)

    // --- Master & Common PIN Management ---
    fun isMasterPinSet(): Boolean = securePreferences.isMasterPinSet()

    fun setMasterPin(rawPin: String) = securePreferences.setMasterPin(rawPin)

    fun verifyMasterPin(rawPin: String): Boolean = securePreferences.verifyMasterPin(rawPin)

    fun isCommonPinSet(): Boolean = securePreferences.isCommonPinSet()

    fun setCommonPin(rawPin: String) = securePreferences.setCommonPin(rawPin)

    fun verifyCommonPin(rawPin: String): Boolean = securePreferences.verifyCommonPin(rawPin)

    // --- Biometric Preferences ---
    fun isBiometricForAppSafeEnabled(): Boolean = securePreferences.isBiometricForAppSafeEnabled()

    fun setBiometricForAppSafeEnabled(enabled: Boolean) =
        securePreferences.setBiometricForAppSafeEnabled(enabled)

    fun isBiometricForLockedAppsEnabled(): Boolean =
        securePreferences.isBiometricForLockedAppsEnabled()

    fun setBiometricForLockedAppsEnabled(enabled: Boolean) =
        securePreferences.setBiometricForLockedAppsEnabled(enabled)

    // --- Relock Timeout ---
    fun getRelockTimeoutMillis(): Long = securePreferences.getRelockTimeoutMillis()

    fun setRelockTimeoutMillis(timeoutMs: Long) =
        securePreferences.setRelockTimeoutMillis(timeoutMs)

    // --- Dedicated PIN Hint Preference ---
    fun isDedicatedPinHintEnabled(): Boolean = securePreferences.isDedicatedPinHintEnabled()

    fun setDedicatedPinHintEnabled(enabled: Boolean) =
        securePreferences.setDedicatedPinHintEnabled(enabled)

    // --- Lock Background Artwork Preference ---
    fun isLockBackgroundArtworkEnabled(): Boolean = securePreferences.isLockBackgroundArtworkEnabled()

    fun setLockBackgroundArtworkEnabled(enabled: Boolean) =
        securePreferences.setLockBackgroundArtworkEnabled(enabled)

    // --- Face Unlock Preference ---
    fun isFaceUnlockEnabled(): Boolean = securePreferences.isFaceUnlockEnabled()

    fun setFaceUnlockEnabled(enabled: Boolean) = securePreferences.setFaceUnlockEnabled(enabled)

    // --- Recents Blur Preference ---
    fun isRecentsBlurEnabled(): Boolean = securePreferences.isRecentsBlurEnabled()

    fun setRecentsBlurEnabled(enabled: Boolean) = securePreferences.setRecentsBlurEnabled(enabled)

    // --- App Theme Preference ---
    fun getThemeMode(): ThemeMode = securePreferences.getThemeMode()

    fun setThemeMode(mode: ThemeMode) = securePreferences.setThemeMode(mode)

    // --- Retry & Lockout Operations ---
    fun getFailedAttempts(key: String): Int = securePreferences.getFailedAttempts(key)

    fun incrementFailedAttempts(key: String): Int = securePreferences.incrementFailedAttempts(key)

    fun setLockoutTimestamp(key: String, timestamp: Long) = securePreferences.setLockoutTimestamp(key, timestamp)

    fun resetFailedAttempts(key: String) = securePreferences.resetFailedAttempts(key)

    fun resetFailedAttempts(identity: AppIdentity) = securePreferences.resetFailedAttempts("${identity.packageName}_${identity.userId}")

    fun isLockedOut(key: String): Boolean = securePreferences.isLockedOut(key)

    fun isLockedOut(identity: AppIdentity): Boolean = isLockedOut("${identity.packageName}_${identity.userId}")

    fun getRemainingLockoutMillis(key: String): Long = securePreferences.getRemainingLockoutMillis(key)

    fun getRemainingLockoutMillis(identity: AppIdentity): Long = getRemainingLockoutMillis("${identity.packageName}_${identity.userId}")

    // --- Locked App DAO Operations ---
    suspend fun isAppLocked(identity: AppIdentity): Boolean = withContext(Dispatchers.IO) {
        if (isAppLockedFast(identity.packageName)) return@withContext true
        val lockedApp = getLockedApp(identity)
        if (lockedApp?.isLocked == true) return@withContext true

        // Alias check for Settings & App Info variant packages across all OEMs
        if (isSettingsPackage(identity.packageName)) {
            val defaultSettingsIdentity = AppIdentity("com.android.settings", identity.userId)
            val defaultSettingsLocked = getLockedApp(defaultSettingsIdentity)
            if (defaultSettingsLocked?.isLocked == true) return@withContext true
        }

        false
    }

    private fun isSettingsPackage(pkg: String): Boolean {
        val p = pkg.lowercase()
        return p == "com.android.settings" ||
                p == "com.google.android.settings.intelligence" ||
                p == "com.samsung.android.settings" ||
                p == "com.miui.securitycenter" ||
                p == "com.coloros.safecenter" ||
                p == "com.vivo.permissionmanager" ||
                p.contains("settings")
    }

    suspend fun getLockedApp(identity: AppIdentity): LockedAppEntity? = withContext(Dispatchers.IO) {
        appSafeDao.getLockedApp(identity.packageName, identity.userId)
            ?: appSafeDao.getLockedAppByPackage(identity.packageName)
    }

    suspend fun getLockedAppSync(identity: AppIdentity): LockedAppEntity? = getLockedApp(identity)

    fun getAllLockedApps(): Flow<List<LockedAppEntity>> {
        return appSafeDao.getAllLockedApps()
    }

    suspend fun getAllLockedAppsSync(): List<LockedAppEntity> = withContext(Dispatchers.IO) {
        appSafeDao.getAllLockedAppsSync()
    }

    suspend fun toggleLockStatus(identity: AppIdentity, isLocked: Boolean) {
        if (isLocked) {
            lockedPackagesCache.add(identity.packageName)
        } else {
            lockedPackagesCache.remove(identity.packageName)
        }
        val existing = getLockedApp(identity)
        if (existing != null) {
            appSafeDao.insertOrUpdate(existing.copy(isLocked = isLocked, updatedAt = System.currentTimeMillis()))
        } else if (isLocked) {
            appSafeDao.insertOrUpdate(
                LockedAppEntity(
                    packageName = identity.packageName,
                    userId = identity.userId,
                    isLocked = true
                )
            )
        }
    }

    suspend fun setCustomPinForApp(identity: AppIdentity, rawPin: String?, hint: String? = null) {
        lockedPackagesCache.add(identity.packageName)
        val existing = getLockedApp(identity) ?: LockedAppEntity(
            packageName = identity.packageName,
            userId = identity.userId,
            isLocked = true
        )

        val cleanHint = hint?.trim()?.ifEmpty { null }

        if (rawPin.isNullOrEmpty()) {
            appSafeDao.insertOrUpdate(
                existing.copy(
                    customPinHash = null,
                    customPinSalt = null,
                    passwordHint = cleanHint,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.hashCredential(rawPin, salt)
            appSafeDao.insertOrUpdate(
                existing.copy(
                    customPinHash = hash,
                    customPinSalt = salt,
                    passwordHint = cleanHint,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun removeLock(identity: AppIdentity) {
        lockedPackagesCache.remove(identity.packageName)
        appSafeDao.delete(identity.packageName, identity.userId)
    }

    fun isMasterPinUnblockOnAppBlockPageEnabled(): Boolean = securePreferences.isMasterPinUnblockOnAppBlockPageEnabled()

    fun setMasterPinUnblockOnAppBlockPageEnabled(enabled: Boolean) = securePreferences.setMasterPinUnblockOnAppBlockPageEnabled(enabled)

    suspend fun isAppBlocked(identity: AppIdentity): Boolean = withContext(Dispatchers.IO) {
        if (isAppBlockedFast(identity.packageName)) return@withContext true
        val blockedEntity = appSafeDao.getBlockedApp(identity.packageName, identity.userId)
            ?: appSafeDao.getBlockedAppByPackage(identity.packageName)
        blockedEntity?.isBlocked == true
    }

    suspend fun getBlockedApp(identity: AppIdentity): BlockedAppEntity? = withContext(Dispatchers.IO) {
        appSafeDao.getBlockedApp(identity.packageName, identity.userId)
    }

    fun getAllBlockedApps(): Flow<List<BlockedAppEntity>> {
        return appSafeDao.getAllBlockedApps()
    }

    suspend fun getAllBlockedAppsSync(): List<BlockedAppEntity> = withContext(Dispatchers.IO) {
        appSafeDao.getAllBlockedAppsSync()
    }

    suspend fun toggleBlockStatus(identity: AppIdentity, isBlocked: Boolean) {
        if (isBlocked) {
            blockedPackagesCache.add(identity.packageName)
            appSafeDao.insertOrUpdateBlocked(
                BlockedAppEntity(
                    packageName = identity.packageName,
                    userId = identity.userId,
                    isBlocked = true
                )
            )
        } else {
            blockedPackagesCache.remove(identity.packageName)
            appSafeDao.deleteBlocked(identity.packageName, identity.userId)
        }
    }

    suspend fun blockPackage(packageName: String, userId: Int = 0) {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isNotEmpty()) {
            blockedPackagesCache.add(cleanPkg)
            appSafeDao.insertOrUpdateBlocked(
                BlockedAppEntity(
                    packageName = cleanPkg,
                    userId = userId,
                    isBlocked = true
                )
            )
        }
    }

    suspend fun unblockPackage(packageName: String, userId: Int = 0) {
        val cleanPkg = packageName.trim()
        blockedPackagesCache.remove(cleanPkg)
        appSafeDao.deleteBlocked(cleanPkg, userId)
    }
}