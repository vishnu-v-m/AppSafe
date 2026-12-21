package com.dailysoft.appsafe.ui.lockscreen

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.dailysoft.appsafe.R
import com.dailysoft.appsafe.data.repository.AppSafeRepository
import com.dailysoft.appsafe.data.security.SecurityUtils
import com.dailysoft.appsafe.domain.model.AppIdentity
import com.dailysoft.appsafe.domain.session.SessionManager
import com.dailysoft.appsafe.domain.usecase.AuthResult
import com.dailysoft.appsafe.domain.usecase.AuthenticateAppUseCase
import com.dailysoft.appsafe.service.WindowOverlayManager
import com.dailysoft.appsafe.ui.theme.AppSafeTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class LockOverlayActivity : FragmentActivity() {

    @Inject
    lateinit var authenticateAppUseCase: AuthenticateAppUseCase

    @Inject
    lateinit var repository: AppSafeRepository

    @Inject
    lateinit var sessionManager: SessionManager

    private var targetPackageName: String = ""
    private var targetUserId: Int = 0
    private var requireMasterPin: Boolean = false
    private var isAppBlockedState by mutableStateOf(false)

    private var errorMessage by mutableStateOf<String?>(null)
    private var isLockedOut by mutableStateOf(false)
    private var remainingLockoutMillis by mutableStateOf(0L)

    private val targetKey: String
        get() = if (requireMasterPin || isAppBlockedState) MASTER_PIN_KEY else "${targetPackageName}_${targetUserId}"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        // PRIVACY & SCREENSHOT LEAK SHIELD: Enforce FLAG_SECURE
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        targetPackageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        targetUserId = intent.getIntExtra(EXTRA_USER_ID, 0)
        requireMasterPin = intent.getBooleanExtra(EXTRA_REQUIRE_MASTER_PIN, false)
        val initialIsBlocked = intent.getBooleanExtra(EXTRA_IS_BLOCKED, false)
        isAppBlockedState = initialIsBlocked

        val appLabel = getAppLabel(targetPackageName)
        var hasDedicatedPin by mutableStateOf(false)
        var passwordHint by mutableStateOf<String?>(null)

        CoroutineScope(Dispatchers.Main).launch {
            val identity = AppIdentity(targetPackageName, targetUserId)
            val blocked = repository.isAppBlocked(identity)
            isAppBlockedState = blocked || initialIsBlocked

            // Always enforce lockout state (uses master_pin key when app is blocked or master PIN is required)
            checkLockoutStatus()

            if (!isAppBlockedState) {
                val lockedApp = repository.getLockedApp(identity)
                hasDedicatedPin = !lockedApp?.customPinHash.isNullOrEmpty() && !requireMasterPin
                passwordHint = if (!requireMasterPin) lockedApp?.passwordHint else null

                val isBiometricEnabled = if (requireMasterPin) {
                    repository.isBiometricForAppSafeEnabled()
                } else {
                    repository.isBiometricForLockedAppsEnabled()
                }

                if (isBiometricEnabled && !isLockedOut) {
                    showBiometricPrompt()
                }
            }
        }

        val showDedicatedPinHint = repository.isDedicatedPinHintEnabled()
        val showBackgroundArtwork = repository.isLockBackgroundArtworkEnabled()
        val isFaceUnlockEnabled = repository.isFaceUnlockEnabled()
        val showMasterPinUnblockOption = repository.isMasterPinUnblockOnAppBlockPageEnabled()
        val themeMode = repository.getThemeMode()

        setContent {
            // Ticker loop for remaining lockout countdown
            androidx.compose.runtime.LaunchedEffect(isLockedOut) {
                while (isLockedOut) {
                    val remaining = repository.getRemainingLockoutMillis(targetKey)
                    remainingLockoutMillis = remaining
                    if (remaining <= 0L) {
                        isLockedOut = false
                        errorMessage = null
                        break
                    }
                    kotlinx.coroutines.delay(1000L)
                }
            }

            val titleStr = if (isAppBlockedState) getString(R.string.lock_blocked_title) else if (requireMasterPin) getString(R.string.lock_master_required_title) else appLabel
            val subtitleStr = if (isAppBlockedState) getString(R.string.lock_blocked_subtitle, appLabel) else if (requireMasterPin) getString(R.string.lock_security_interception) else targetPackageName

            val isBiometricEnabled = !isAppBlockedState && (if (requireMasterPin) repository.isBiometricForAppSafeEnabled() else repository.isBiometricForLockedAppsEnabled())

            LaunchedEffect(Unit) {
                if (isBiometricEnabled && !isLockedOut && !isAppBlockedState) {
                    showBiometricPrompt()
                }
            }

            AppSafeTheme(themeMode = themeMode) {
                LockScreen(
                    title = titleStr,
                    subtitle = subtitleStr,
                    isBiometricAvailable = isBiometricEnabled,
                    isFaceUnlockEnabled = isFaceUnlockEnabled && !isAppBlockedState,
                    hasDedicatedPin = hasDedicatedPin,
                    showDedicatedPinHint = showDedicatedPinHint,
                    showBackgroundArtwork = showBackgroundArtwork,
                    passwordHint = passwordHint,
                    isLockedOut = isLockedOut,
                    remainingLockoutMillis = remainingLockoutMillis,
                    isAppBlocked = isAppBlockedState,
                    showMasterPinUnblockOption = showMasterPinUnblockOption,
                    isMasterGatekeeper = requireMasterPin,
                    onPinSubmitted = { pin -> handlePinSubmission(pin) },
                    onBiometricRequested = { if (!isAppBlockedState) showBiometricPrompt() },
                    onCancelOrBack = { routeToHome() },
                    errorMessage = errorMessage
                )
            }
        }
    }

    private fun checkLockoutStatus() {
        val locked = repository.isLockedOut(targetKey)
        isLockedOut = locked
        if (locked) {
            remainingLockoutMillis = repository.getRemainingLockoutMillis(targetKey)
        }
    }

    private fun handlePinSubmission(pin: String) {
        checkLockoutStatus()
        if (isLockedOut) return

        CoroutineScope(Dispatchers.Main).launch {
            val identity = AppIdentity(targetPackageName, targetUserId)
            if (isAppBlockedState) {
                // Verify Master PIN to UNBLOCK the application with full lockout tracking
                val result = authenticateAppUseCase.authenticateMasterPin(pin, identity)
                when (result) {
                    is AuthResult.Success -> {
                        repository.resetFailedAttempts(MASTER_PIN_KEY)
                        repository.unblockPackage(targetPackageName, targetUserId)
                        WindowOverlayManager.hidePrivacyShield(this@LockOverlayActivity)
                        finish()
                    }
                    is AuthResult.InvalidCredential -> {
                        handleFailedAttempt(isMaster = true)
                    }
                    else -> {
                        errorMessage = getString(R.string.auth_error_generic)
                    }
                }
                return@launch
            }

            val result = if (requireMasterPin) {
                authenticateAppUseCase.authenticateMasterPin(pin, identity)
            } else {
                authenticateAppUseCase.authenticateAppUnlock(identity, pin)
            }

            when (result) {
                is AuthResult.Success -> {
                    repository.resetFailedAttempts(targetKey)
                    sessionManager.recordAuthentication(identity)
                    WindowOverlayManager.hidePrivacyShield(this@LockOverlayActivity)
                    finish()
                }
                is AuthResult.InvalidCredential -> {
                    handleFailedAttempt(isMaster = requireMasterPin)
                }
                else -> {
                    errorMessage = getString(R.string.auth_error_generic)
                }
            }
        }
    }

    private fun handleFailedAttempt(isMaster: Boolean) {
        val key = if (isMaster) MASTER_PIN_KEY else targetKey
        val attempts = repository.incrementFailedAttempts(key)
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            repository.setLockoutTimestamp(key, System.currentTimeMillis())
            isLockedOut = true
            remainingLockoutMillis = repository.getRemainingLockoutMillis(key)
            errorMessage = getString(R.string.auth_error_lockout_active)
        } else {
            val retriesLeft = MAX_FAILED_ATTEMPTS - attempts
            errorMessage = if (isMaster) {
                getString(R.string.auth_error_incorrect_master_pin_retries, retriesLeft)
            } else {
                getString(R.string.auth_error_incorrect_pin_retries, retriesLeft)
            }
        }
    }

    private fun showBiometricPrompt() {
        if (isAppBlockedState || isLockedOut) return

        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG
        val biometricManager = BiometricManager.from(this)
        val canAuth = biometricManager.canAuthenticate(authenticators)

        if (canAuth == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE || canAuth == BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE) {
            Toast.makeText(this, "Strong biometric authentication hardware unavailable", Toast.LENGTH_SHORT).show()
            return
        }

        if (canAuth == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
            Toast.makeText(this, "Please set up strong Fingerprint or Face Unlock in Settings", Toast.LENGTH_LONG).show()
            return
        }

        val cryptoObject = try {
            BiometricPrompt.CryptoObject(SecurityUtils.createBiometricCipher())
        } catch (_: Exception) {
            Toast.makeText(this, "Strong biometric key unavailable. Please use your PIN.", Toast.LENGTH_SHORT).show()
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val promptInfoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(if (requireMasterPin) getString(R.string.biometric_prompt_master_title) else getString(R.string.biometric_prompt_app_title))
            .setSubtitle(getString(R.string.biometric_prompt_subtitle))
            .setNegativeButtonText(getString(R.string.biometric_prompt_negative))
            .setAllowedAuthenticators(authenticators)

        val promptInfo = promptInfoBuilder.build()

        val biometricPrompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                if (!SecurityUtils.verifyBiometricCrypto(result.cryptoObject?.cipher)) {
                    Toast.makeText(this@LockOverlayActivity, "Biometric verification failed. Please use your PIN.", Toast.LENGTH_SHORT).show()
                    return
                }
                if (!isAppBlockedState) {
                    sessionManager.recordAuthentication(AppIdentity(targetPackageName, targetUserId))
                    WindowOverlayManager.hidePrivacyShield(this@LockOverlayActivity)
                    finish()
                }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode == BiometricPrompt.ERROR_LOCKOUT || errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT) {
                    Toast.makeText(this@LockOverlayActivity, errString, Toast.LENGTH_SHORT).show()
                }
            }
        })

        try {
            biometricPrompt.authenticate(promptInfo, cryptoObject)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Biometric Prompt error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        routeToHome()
        super.onBackPressed()
    }

    override fun onPause() {
        super.onPause()
        if (!isFinishing) {
            routeToHome()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isFinishing) {
            routeToHome()
        }
    }

    private fun routeToHome() {
        WindowOverlayManager.hidePrivacyShield(this)
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            startActivity(homeIntent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        finish()
    }

    private fun getAppLabel(pkgName: String): String {
        if (pkgName.isEmpty()) return getString(R.string.locked_app_fallback_label)
        return try {
            val info = packageManager.getApplicationInfo(pkgName, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            pkgName
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_USER_ID = "extra_user_id"
        const val EXTRA_REQUIRE_MASTER_PIN = "extra_require_master_pin"
        const val EXTRA_IS_BLOCKED = "extra_is_blocked"
        private const val MASTER_PIN_KEY = "master_pin"
        private const val MAX_FAILED_ATTEMPTS = 4
    }
}