package com.dailysoft.appsafe.domain.session

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.dailysoft.appsafe.domain.model.AppIdentity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages active authenticated app sessions in volatile RAM.
 * Automatically wipes all session approvals on Intent.ACTION_SCREEN_OFF or timeout.
 */
@Singleton
class SessionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val activeSessions = ConcurrentHashMap<AppIdentity, Long>()
    private var activeForegroundPackage: String? = null

    init {
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        context.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                    clearAllSessions()
                }
            }
        }, filter)
    }

    /**
     * Updates active foreground package and handles immediate relock eviction on package switch.
     */
    fun onForegroundPackageChanged(newPackageName: String, relockTimeoutMs: Long) {
        val prevPackage = activeForegroundPackage
        activeForegroundPackage = newPackageName

        if (prevPackage != null && prevPackage != newPackageName) {
            if (relockTimeoutMs <= 0L) {
                // Immediate relock mode: clear active session for previous package when switching away
                activeSessions.keys().asSequence()
                    .filter { it.packageName == prevPackage }
                    .forEach { activeSessions.remove(it) }
            }
        }
    }

    /**
     * Checks if a target app is currently authenticated within the relock timeout window.
     */
    fun isSessionAuthenticated(identity: AppIdentity, relockTimeoutMs: Long): Boolean {
        val authTime = activeSessions[identity] ?: return false
        val now = System.currentTimeMillis()

        if (relockTimeoutMs <= 0L) {
            // Immediate mode: session remains valid for the active app until switching away or screen off
            return true
        }

        if (now - authTime > relockTimeoutMs) {
            activeSessions.remove(identity)
            return false
        }

        return true
    }

    /**
     * Records successful authentication timestamp for the given app.
     */
    fun recordAuthentication(identity: AppIdentity) {
        activeSessions[identity] = System.currentTimeMillis()
    }

    /**
     * Clears authentication session for a specific app.
     */
    fun clearSession(identity: AppIdentity) {
        activeSessions.remove(identity)
    }

    /**
     * Clears all volatile RAM session records.
     */
    fun clearAllSessions() {
        activeSessions.clear()
    }
}