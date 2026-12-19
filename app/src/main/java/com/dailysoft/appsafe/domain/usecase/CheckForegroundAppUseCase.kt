package com.dailysoft.appsafe.domain.usecase

import android.content.Context
import com.dailysoft.appsafe.data.repository.AppSafeRepository
import com.dailysoft.appsafe.domain.model.AppIdentity
import com.dailysoft.appsafe.domain.session.SessionManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class CheckForegroundAppUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: AppSafeRepository,
    private val sessionManager: SessionManager
) {

    private val selfPackageName: String = context.packageName

    /**
     * Determines whether the given foreground application should be intercepted with a LockOverlay.
     */
    suspend fun shouldIntercept(identity: AppIdentity): Boolean = withContext(Dispatchers.IO) {
        // Self-Exclusion rule: Never lock com.dailysoft.appsafe
        if (identity.packageName == selfPackageName) {
            return@withContext false
        }

        // System launchers and system UI packages should not be locked
        if (isSystemLauncherOrUi(identity.packageName)) {
            return@withContext false
        }

        val lockedApp = repository.getLockedApp(identity)
        if (lockedApp == null || !lockedApp.isLocked) {
            return@withContext false
        }

        val relockTimeout = repository.getRelockTimeoutMillis()
        if (sessionManager.isSessionAuthenticated(identity, relockTimeout)) {
            return@withContext false
        }

        true
    }

    private fun isSystemLauncherOrUi(packageName: String): Boolean {
        return packageName == "com.android.systemui" ||
                packageName == "com.google.android.apps.nexuslauncher" ||
                packageName == "com.android.launcher3"
    }
}