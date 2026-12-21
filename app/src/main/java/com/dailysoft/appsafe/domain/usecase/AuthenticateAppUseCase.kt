package com.dailysoft.appsafe.domain.usecase

import com.dailysoft.appsafe.data.repository.AppSafeRepository
import com.dailysoft.appsafe.data.security.SecurityUtils
import com.dailysoft.appsafe.domain.model.AppIdentity
import com.dailysoft.appsafe.domain.session.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed class AuthResult {
    object Success : AuthResult()
    object InvalidCredential : AuthResult()
    object CommonPinRejectedForCustomPin : AuthResult()
    object MasterPinNotSet : AuthResult()
    object CommonPinNotSet : AuthResult()
}

class AuthenticateAppUseCase @Inject constructor(
    private val repository: AppSafeRepository,
    private val sessionManager: SessionManager
) {

    /**
     * Authenticates Master PIN required for App Safe app launch, settings modification,
     * or anti-tamper bypass.
     */
    fun authenticateMasterPin(rawPin: String, identity: AppIdentity? = null): AuthResult {
        if (!repository.isMasterPinSet()) {
            return AuthResult.MasterPinNotSet
        }
        return if (repository.verifyMasterPin(rawPin)) {
            if (identity != null) {
                sessionManager.recordAuthentication(identity)
            }
            AuthResult.Success
        } else {
            AuthResult.InvalidCredential
        }
    }

    /**
     * Authenticates unlock access for a specific locked target application.
     * Enforces Strict 3-Tier Hierarchy:
     * If a custom per-app PIN is set, ONLY that custom PIN matches. Common PIN is rejected.
     */
    suspend fun authenticateAppUnlock(identity: AppIdentity, rawPin: String): AuthResult = withContext(Dispatchers.IO) {
        val lockedApp = repository.getLockedApp(identity)
        
        // Per-App PIN Strict Override check
        if (lockedApp != null && !lockedApp.customPinHash.isNullOrEmpty() && !lockedApp.customPinSalt.isNullOrEmpty()) {
            val matchesCustom = SecurityUtils.verifyCredential(rawPin, lockedApp.customPinSalt, lockedApp.customPinHash)
            return@withContext if (matchesCustom) {
                if (SecurityUtils.needsRehash(lockedApp.customPinHash)) {
                    repository.setCustomPinForApp(identity, rawPin, lockedApp.passwordHint)
                }
                sessionManager.recordAuthentication(identity)
                AuthResult.Success
            } else {
                AuthResult.InvalidCredential
            }
        }

        // Common App PIN Fallback
        if (!repository.isCommonPinSet()) {
            return@withContext AuthResult.CommonPinNotSet
        }

        val matchesCommon = repository.verifyCommonPin(rawPin)
        return@withContext if (matchesCommon) {
            sessionManager.recordAuthentication(identity)
            AuthResult.Success
        } else {
            AuthResult.InvalidCredential
        }
    }

    /**
     * Synchronous version for background service window interceptor thread.
     */
    suspend fun authenticateAppUnlockSync(identity: AppIdentity, rawPin: String): AuthResult {
        return authenticateAppUnlock(identity, rawPin)
    }
}