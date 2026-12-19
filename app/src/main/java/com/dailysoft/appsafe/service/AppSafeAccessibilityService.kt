package com.dailysoft.appsafe.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.dailysoft.appsafe.data.repository.AppSafeRepository
import com.dailysoft.appsafe.domain.model.AppIdentity
import com.dailysoft.appsafe.domain.session.SessionManager
import com.dailysoft.appsafe.domain.usecase.CheckForegroundAppUseCase
import com.dailysoft.appsafe.ui.lockscreen.LockOverlayActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class AppSafeAccessibilityService : AccessibilityService() {

    @Inject
    lateinit var checkForegroundAppUseCase: CheckForegroundAppUseCase

    @Inject
    lateinit var repository: AppSafeRepository

    @Inject
    lateinit var sessionManager: SessionManager

    private val selfPackageName: String by lazy { packageName }
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var lastLockedPackage: String? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val packageName = getRealForegroundPackage(event) ?: return
        if (packageName == selfPackageName) return

        val eventType = event.eventType
        val relockTimeout = repository.getRelockTimeoutMillis()
        sessionManager.onForegroundPackageChanged(packageName, relockTimeout)

        // Universal Launcher, System UI & Overview detection across all Android OEMs
        val isSystemLauncherOrUi = isSystemLauncherOrUiPackage(packageName)
        val className = event.className?.toString()?.lowercase() ?: ""
        val isOverview = isSystemLauncherOrUi && (
                className.contains("recents") ||
                className.contains("overview") ||
                className.contains("quickstep") ||
                className.contains("taskswitcher") ||
                className.contains("taskview") ||
                className.contains("recentstask") ||
                className.contains("launcher") ||
                className.contains("home") ||
                eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        )

        // Instant Recents & Task Switcher Privacy Shield:
        // The moment focus shifts away from an active locked app to Recents, Launcher, or System UI,
        // instantly revoke session & attach FLAG_SECURE Privacy Shield overlay synchronously to mask the Task Snapshot
        val activeLockedPkg = lastLockedPackage
        if (activeLockedPkg != null && activeLockedPkg != packageName) {
            val isRecentsBlurEnabled = repository.isRecentsBlurEnabled()
            if (isRecentsBlurEnabled || isSystemLauncherOrUi) {
                // 1. Immediately revoke volatile RAM session
                sessionManager.clearSession(AppIdentity(activeLockedPkg, 0))

                // 2. Instantly attach FLAG_SECURE overlay on Main thread before Android captures snapshot
                WindowOverlayManager.showPrivacyShield(this@AppSafeAccessibilityService, activeLockedPkg)

                if (isSystemLauncherOrUi && isOverview) {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    triggerLockOverlay(
                        packageName = activeLockedPkg,
                        userId = 0,
                        requireMasterPin = false
                    )
                }

                lastLockedPackage = null
            }
        }

        if (isSystemLauncherOrUi) return

        val pkgLower = packageName.lowercase()
        val isSettings = pkgLower == "com.android.settings" ||
                pkgLower.contains("settings") ||
                pkgLower.contains("securitycenter") ||
                pkgLower.contains("safecenter")
        val isAppInfoTamper = isSettings && isAppSafeAppInfoSettingsScreen(event)

        serviceScope.launch {
            val userId = 0 // Main user context
            val identity = AppIdentity(packageName, userId)

            // 1. STRICT APP BLOCKING GUARD: Intercept blocked apps
            val isBlocked = repository.isAppBlocked(identity)
            if (isBlocked) {
                performGlobalAction(GLOBAL_ACTION_HOME)
                withContext(Dispatchers.Main) {
                    WindowOverlayManager.showPrivacyShield(this@AppSafeAccessibilityService, packageName)
                    triggerLockOverlay(
                        packageName = packageName,
                        userId = userId,
                        requireMasterPin = true,
                        isBlocked = true
                    )
                }
                return@launch
            }

            // 2. APP LOCK INTERCEPTION GUARD: Intercept locked apps
            val isLockedApp = repository.isAppLocked(identity)
            if (isLockedApp) {
                lastLockedPackage = packageName
                val isAuthenticated = sessionManager.isSessionAuthenticated(identity, relockTimeout)
                if (!isAuthenticated) {
                    withContext(Dispatchers.Main) {
                        WindowOverlayManager.showPrivacyShield(this@AppSafeAccessibilityService, packageName)
                        triggerLockOverlay(
                            packageName = packageName,
                            userId = userId,
                            requireMasterPin = false,
                            isBlocked = false
                        )
                    }
                    return@launch
                } else {
                    if (repository.isRecentsBlurEnabled()) {
                        withContext(Dispatchers.Main) {
                            WindowOverlayManager.showPassthroughSecureShield(this@AppSafeAccessibilityService, packageName)
                        }
                    }
                }
                return@launch
            } else {
                withContext(Dispatchers.Main) {
                    WindowOverlayManager.hidePrivacyShield(this@AppSafeAccessibilityService)
                }
            }

            // 3. Settings Anti-Tamper Guard Interception
            if (isAppInfoTamper) {
                val settingsIdentity = AppIdentity(packageName, 0)
                if (repository.isMasterPinSet() &&
                    !sessionManager.isSessionAuthenticated(settingsIdentity, relockTimeout)
                ) {
                    lastLockedPackage = packageName
                    withContext(Dispatchers.Main) {
                        WindowOverlayManager.showPrivacyShield(this@AppSafeAccessibilityService, packageName)
                        triggerLockOverlay(
                            packageName = packageName,
                            userId = 0,
                            requireMasterPin = true
                        )
                    }
                    return@launch
                }
            }
        }
    }

    override fun onInterrupt() {}

    private fun getRealForegroundPackage(event: AccessibilityEvent): String? {
        val eventPkg = event.packageName?.toString()
        if (!eventPkg.isNullOrEmpty() && eventPkg != selfPackageName && !isSystemLauncherOrUiPackage(eventPkg)) {
            return eventPkg
        }

        val rootPkg = rootInActiveWindow?.packageName?.toString()
        if (!rootPkg.isNullOrEmpty() && rootPkg != selfPackageName && !isSystemLauncherOrUiPackage(rootPkg)) {
            return rootPkg
        }

        return eventPkg
    }

    private fun isSystemLauncherOrUiPackage(pkgName: String): Boolean {
        val p = pkgName.lowercase()
        return p == "com.android.systemui" ||
                p == "android" ||
                p.contains("launcher") ||
                p.contains("home") ||
                p.contains("recents") ||
                p.contains("quickstep") ||
                p.contains("overview") ||
                p.contains("task") ||
                p.contains("nexus")
    }

    /**
     * Inspects Settings events to determine if the user is attempting to uninstall or force-stop App Safe.
     * EXCLUDES Device Admin activation screens.
     */
    private fun isAppSafeAppInfoSettingsScreen(event: AccessibilityEvent): Boolean {
        val rootNode = rootInActiveWindow ?: return false

        // Exclude Device Admin activation dialog / screen
        if (isDeviceAdminActivationScreen(rootNode, event)) {
            return false
        }

        val textList = event.text.map { it.toString().lowercase() }
        val textHasAppSafe = textList.any { it.contains("app safe") || it.contains(selfPackageName) }

        if (textHasAppSafe && (textList.any { it.contains("uninstall") || it.contains("force stop") || it.contains("app info") })) {
            return true
        }

        return searchNodeForAppSafeAppInfo(rootNode)
    }

    private fun isDeviceAdminActivationScreen(node: AccessibilityNodeInfo?, event: AccessibilityEvent): Boolean {
        val textList = event.text.map { it.toString().lowercase() }
        if (textList.any { it.contains("activate") || it.contains("device admin") || it.contains("admin app") }) {
            return true
        }
        return searchNodeForText(node, "activate") || searchNodeForText(node, "device admin")
    }

    private fun searchNodeForText(node: AccessibilityNodeInfo?, target: String): Boolean {
        if (node == null) return false
        val text = node.text?.toString()?.lowercase() ?: ""
        val contentDesc = node.contentDescription?.toString()?.lowercase() ?: ""
        if (text.contains(target) || contentDesc.contains(target)) return true
        for (i in 0 until node.childCount) {
            if (searchNodeForText(node.getChild(i), target)) return true
        }
        return false
    }

    private fun searchNodeForAppSafeAppInfo(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false

        val text = node.text?.toString()?.lowercase() ?: ""
        val contentDesc = node.contentDescription?.toString()?.lowercase() ?: ""

        val mentionsAppSafe = text.contains("app safe") || text.contains(selfPackageName) ||
                contentDesc.contains("app safe") || contentDesc.contains(selfPackageName)

        val mentionsUninstallOrForceStop = text.contains("uninstall") || text.contains("force stop") ||
                text.contains("disable") || contentDesc.contains("uninstall") || contentDesc.contains("force stop")

        if (mentionsAppSafe && mentionsUninstallOrForceStop) {
            return true
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (searchNodeForAppSafeAppInfo(child)) {
                return true
            }
        }

        return false
    }

    private fun triggerLockOverlay(packageName: String, userId: Int, requireMasterPin: Boolean, isBlocked: Boolean = false) {
        val intent = Intent(this, LockOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(LockOverlayActivity.EXTRA_PACKAGE_NAME, packageName)
            putExtra(LockOverlayActivity.EXTRA_USER_ID, userId)
            putExtra(LockOverlayActivity.EXTRA_REQUIRE_MASTER_PIN, requireMasterPin)
            putExtra(LockOverlayActivity.EXTRA_IS_BLOCKED, isBlocked)
        }
        startActivity(intent)
    }
}