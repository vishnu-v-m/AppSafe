package com.dailysoft.appsafe.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.dailysoft.appsafe.R
import com.dailysoft.appsafe.data.repository.AppSafeRepository
import com.dailysoft.appsafe.domain.model.AppIdentity
import com.dailysoft.appsafe.domain.session.SessionManager
import com.dailysoft.appsafe.domain.usecase.CheckForegroundAppUseCase
import com.dailysoft.appsafe.ui.lockscreen.LockOverlayActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AppSafeMonitorService : Service() {

    @Inject
    lateinit var checkForegroundAppUseCase: CheckForegroundAppUseCase

    @Inject
    lateinit var repository: AppSafeRepository

    @Inject
    lateinit var sessionManager: SessionManager

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var lastForegroundPackage: String? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundServiceNotification()
        executePostBootCatchUpSweep()
        startMonitoringLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundServiceNotification() {
        val channelId = "appsafe_monitor_channel"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_content))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    /**
     * Executes post-boot catch-up sweep to check if any locked application launched
     * before App Safe finished starting during cold boot.
     */
    private fun executePostBootCatchUpSweep() {
        serviceScope.launch {
            val currentPkg = getForegroundPackageFromUsageStats()
            if (currentPkg != null && currentPkg != packageName) {
                val identity = AppIdentity(currentPkg, 0)
                if (checkForegroundAppUseCase.shouldIntercept(identity)) {
                    triggerLockOverlay(currentPkg, 0)
                }
            }
        }
    }

    /**
     * Continuous background polling loop querying UsageStatsManager.
     */
    private fun startMonitoringLoop() {
        serviceScope.launch {
            while (isActive) {
                val currentPkg = getForegroundPackageFromUsageStats()
                if (currentPkg != null && currentPkg != packageName && currentPkg != lastForegroundPackage) {
                    lastForegroundPackage = currentPkg
                    val relockTimeout = repository.getRelockTimeoutMillis()
                    sessionManager.onForegroundPackageChanged(currentPkg, relockTimeout)
                    val identity = AppIdentity(currentPkg, 0)
                    if (repository.isAppBlocked(identity)) {
                        WindowOverlayManager.showPrivacyShield(this@AppSafeMonitorService, currentPkg)
                        triggerLockOverlay(currentPkg, 0, isBlocked = true)
                    } else if (checkForegroundAppUseCase.shouldIntercept(identity)) {
                        triggerLockOverlay(currentPkg, 0)
                    }
                }
                delay(200)
            }
        }
    }

    private fun getForegroundPackageFromUsageStats(): String? {
        val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val endTime = System.currentTimeMillis()
        val startTime = endTime - 3000

        val usageEvents = usageStatsManager.queryEvents(startTime, endTime)
        var lastPkg: String? = null
        val event = UsageEvents.Event()

        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            ) {
                lastPkg = event.packageName
            }
        }
        return lastPkg
    }

    private fun triggerLockOverlay(packageName: String, userId: Int, isBlocked: Boolean = false) {
        val intent = Intent(this, LockOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(LockOverlayActivity.EXTRA_PACKAGE_NAME, packageName)
            putExtra(LockOverlayActivity.EXTRA_USER_ID, userId)
            putExtra(LockOverlayActivity.EXTRA_IS_BLOCKED, isBlocked)
        }
        startActivity(intent)
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
    }
}