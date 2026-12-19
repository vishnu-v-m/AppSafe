package com.dailysoft.appsafe.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dailysoft.appsafe.data.repository.AppSafeRepository
import com.dailysoft.appsafe.domain.model.AppIdentity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * BroadcastReceiver catching newly installed packages (ACTION_PACKAGE_ADDED / ACTION_PACKAGE_REPLACED).
 * Ensures app lock and block rules persist across app reinstalls.
 */
@AndroidEntryPoint
class PackageInstallReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: AppSafeRepository

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_PACKAGE_ADDED || action == Intent.ACTION_PACKAGE_REPLACED) {
            val packageName = intent.data?.schemeSpecificPart ?: return
            if (packageName == context.packageName) return // Skip self

            CoroutineScope(Dispatchers.IO).launch {
                // If package was previously blocked in DB, ensure blocked status is active
                val identity = AppIdentity(packageName, 0)
                if (repository.isAppBlocked(identity)) {
                    repository.blockPackage(packageName, 0)
                }
            }
        }
    }
}