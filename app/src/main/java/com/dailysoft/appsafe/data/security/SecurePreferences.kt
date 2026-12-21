package com.dailysoft.appsafe.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.dailysoft.appsafe.ui.theme.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Device-Protected Storage Encrypted Preferences wrapper.
 * Ensures security preferences are available during Direct Boot (`LOCKED_BOOT_COMPLETED`).
 */
@Singleton
class SecurePreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val deviceProtectedContext: Context = context.createDeviceProtectedStorageContext()

    private val masterKey: MasterKey by lazy {
        MasterKey.Builder(deviceProtectedContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    private val prefs: SharedPreferences by lazy {
        try {
            EncryptedSharedPreferences.create(
                deviceProtectedContext,
                PREFS_FILENAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            // Fallback to standard device-protected shared preferences if EncryptedSharedPreferences fails initialization
            deviceProtectedContext.getSharedPreferences(PREFS_FILENAME, Context.MODE_PRIVATE)
        }
    }

    // --- Onboarding Complete State ---
    fun setOnboardingComplete(complete: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, complete).apply()
    }

    fun isOnboardingComplete(): Boolean = prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false)

    // --- Master PIN Management ---
    fun setMasterPin(rawPin: String) {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashCredential(rawPin, salt)
        prefs.edit()
            .putString(KEY_MASTER_HASH, hash)
            .putString(KEY_MASTER_SALT, salt)
            .putBoolean(KEY_MASTER_SET, true)
            .apply()
    }

    fun verifyMasterPin(rawPin: String): Boolean {
        val hash = prefs.getString(KEY_MASTER_HASH, null) ?: return false
        val salt = prefs.getString(KEY_MASTER_SALT, null) ?: return false
        val valid = SecurityUtils.verifyCredential(rawPin, salt, hash)
        if (valid && SecurityUtils.needsRehash(hash)) {
            setMasterPin(rawPin)
        }
        return valid
    }

    fun isMasterPinSet(): Boolean = prefs.getBoolean(KEY_MASTER_SET, false)

    // --- Common App PIN Management ---
    fun setCommonPin(rawPin: String) {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashCredential(rawPin, salt)
        prefs.edit()
            .putString(KEY_COMMON_HASH, hash)
            .putString(KEY_COMMON_SALT, salt)
            .putBoolean(KEY_COMMON_SET, true)
            .apply()
    }

    fun verifyCommonPin(rawPin: String): Boolean {
        val hash = prefs.getString(KEY_COMMON_HASH, null) ?: return false
        val salt = prefs.getString(KEY_COMMON_SALT, null) ?: return false
        val valid = SecurityUtils.verifyCredential(rawPin, salt, hash)
        if (valid && SecurityUtils.needsRehash(hash)) {
            setCommonPin(rawPin)
        }
        return valid
    }

    fun isCommonPinSet(): Boolean = prefs.getBoolean(KEY_COMMON_SET, false)

    // --- Biometric Configuration ---
    fun setBiometricForAppSafeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_APPSAFE, enabled).apply()
    }

    fun isBiometricForAppSafeEnabled(): Boolean = prefs.getBoolean(KEY_BIOMETRIC_APPSAFE, true)

    fun setBiometricForLockedAppsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCKED_APPS, enabled).apply()
    }

    fun isBiometricForLockedAppsEnabled(): Boolean = prefs.getBoolean(KEY_BIOMETRIC_LOCKED_APPS, true)

    // --- Relock Timeout (in milliseconds) ---
    fun setRelockTimeoutMillis(timeoutMs: Long) {
        prefs.edit().putLong(KEY_RELOCK_TIMEOUT, timeoutMs).apply()
    }

    fun getRelockTimeoutMillis(): Long = prefs.getLong(KEY_RELOCK_TIMEOUT, 0L) // Default 0 = Immediate / Screen off

    // --- Dedicated PIN Hint Preference ---
    fun setDedicatedPinHintEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_DEDICATED_PIN_HINT, enabled).apply()
    }

    fun isDedicatedPinHintEnabled(): Boolean = prefs.getBoolean(KEY_SHOW_DEDICATED_PIN_HINT, true)

    // --- Lock Screen Artwork Preference ---
    fun setLockBackgroundArtworkEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_LOCK_BACKGROUND_ARTWORK, enabled).apply()
    }

    fun isLockBackgroundArtworkEnabled(): Boolean = prefs.getBoolean(KEY_SHOW_LOCK_BACKGROUND_ARTWORK, true)

    // --- Face Unlock Preference ---
    fun setFaceUnlockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FACE_UNLOCK_ENABLED, enabled).apply()
    }

    fun isFaceUnlockEnabled(): Boolean = prefs.getBoolean(KEY_FACE_UNLOCK_ENABLED, true)

    // --- Recents Blur / Shield Preference ---
    fun setRecentsBlurEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_RECENTS_BLUR_ENABLED, enabled).apply()
    }

    fun isRecentsBlurEnabled(): Boolean = prefs.getBoolean(KEY_RECENTS_BLUR_ENABLED, true)

    // --- Master PIN Option on App Block Page Preference ---
    fun setMasterPinUnblockOnAppBlockPageEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MASTER_PIN_ON_APP_BLOCK_PAGE, enabled).apply()
    }

    fun isMasterPinUnblockOnAppBlockPageEnabled(): Boolean = prefs.getBoolean(KEY_MASTER_PIN_ON_APP_BLOCK_PAGE, false)

    // --- App Theme Preference ---
    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun getThemeMode(): ThemeMode {
        val name = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        return try {
            ThemeMode.valueOf(name)
        } catch (e: Exception) {
            ThemeMode.SYSTEM
        }
    }

    // --- Retry Limit & 30-Minute Lockout Management ---
    fun getFailedAttempts(key: String): Int = prefs.getInt("failed_attempts_$key", 0)

    fun incrementFailedAttempts(key: String): Int {
        val next = getFailedAttempts(key) + 1
        prefs.edit().putInt("failed_attempts_$key", next).apply()
        return next
    }

    fun getLockoutTimestamp(key: String): Long = prefs.getLong("lockout_timestamp_$key", 0L)

    fun setLockoutTimestamp(key: String, timestamp: Long) {
        prefs.edit().putLong("lockout_timestamp_$key", timestamp).apply()
    }

    fun resetFailedAttempts(key: String) {
        prefs.edit()
            .remove("failed_attempts_$key")
            .remove("lockout_timestamp_$key")
            .apply()
    }

    fun isLockedOut(key: String): Boolean {
        val attempts = getFailedAttempts(key)
        if (attempts < 4) return false
        val timestamp = getLockoutTimestamp(key)
        val elapsed = System.currentTimeMillis() - timestamp
        val lockoutDuration = 30 * 60 * 1000L // 30 minutes
        if (elapsed >= lockoutDuration) {
            resetFailedAttempts(key)
            return false
        }
        return true
    }

    fun getRemainingLockoutMillis(key: String): Long {
        val timestamp = getLockoutTimestamp(key)
        val elapsed = System.currentTimeMillis() - timestamp
        val lockoutDuration = 30 * 60 * 1000L
        return (lockoutDuration - elapsed).coerceAtLeast(0L)
    }

    // --- Database Encryption Key Generation ---
    @Synchronized
    fun getOrCreateDatabasePassphrase(): ByteArray {
        val encryptedPassphrase = prefs.getString(KEY_DB_PASSPHRASE, null)
        if (encryptedPassphrase != null) {
            return SecurityUtils.decryptPassphrase(encryptedPassphrase)
        }

        val rawPassphrase = ByteArray(32)
        SecureRandom().nextBytes(rawPassphrase)
        val encrypted = SecurityUtils.encryptPassphrase(rawPassphrase)
        prefs.edit().putString(KEY_DB_PASSPHRASE, encrypted).apply()
        return rawPassphrase
    }

    companion object {
        private const val PREFS_FILENAME = "appsafe_secure_prefs"

        private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"

        private const val KEY_MASTER_HASH = "master_pin_hash"
        private const val KEY_MASTER_SALT = "master_pin_salt"
        private const val KEY_MASTER_SET = "master_pin_is_set"

        private const val KEY_COMMON_HASH = "common_pin_hash"
        private const val KEY_COMMON_SALT = "common_pin_salt"
        private const val KEY_COMMON_SET = "common_pin_is_set"

        private const val KEY_BIOMETRIC_APPSAFE = "biometric_appsafe"
        private const val KEY_BIOMETRIC_LOCKED_APPS = "biometric_locked_apps"

        private const val KEY_RELOCK_TIMEOUT = "relock_timeout_ms"
        private const val KEY_SHOW_DEDICATED_PIN_HINT = "show_dedicated_pin_hint"
        private const val KEY_SHOW_LOCK_BACKGROUND_ARTWORK = "show_lock_background_artwork"
        private const val KEY_FACE_UNLOCK_ENABLED = "face_unlock_enabled"
        private const val KEY_RECENTS_BLUR_ENABLED = "recents_blur_enabled"
        private const val KEY_MASTER_PIN_ON_APP_BLOCK_PAGE = "master_pin_on_app_block_page"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_DB_PASSPHRASE = "db_encrypted_passphrase"
    }
}