package com.dailysoft.appsafe.domain.usecase

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.dailysoft.appsafe.data.repository.AppSafeRepository
import com.dailysoft.appsafe.domain.model.AppIdentity
import com.dailysoft.appsafe.domain.model.InstalledAppInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

class GetInstalledAppsUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: AppSafeRepository
) {

    private val packageManager: PackageManager = context.packageManager
    private val userManager: UserManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val launcherApps: LauncherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    /**
     * Self-exclusion constant to prevent App Safe from locking itself in its own loop.
     */
    private val selfPackageName: String = context.packageName

    suspend fun execute(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val installedAppsList = mutableListOf<InstalledAppInfo>()
        val userProfiles: List<UserHandle> = try {
            userManager.userProfiles
        } catch (e: Exception) {
            listOf(Process.myUserHandle())
        }

        val allLocked = repository.getAllLockedAppsSync()
        val allBlocked = repository.getAllBlockedAppsSync()

        val lockedAppsSync = allLocked.associateBy { AppIdentity(it.packageName, it.userId) }
        val lockedAppsByPkg = allLocked.associateBy { it.packageName }

        val blockedAppsSync = allBlocked.associateBy { AppIdentity(it.packageName, it.userId) }
        val blockedAppsByPkg = allBlocked.associateBy { it.packageName }

        val myUserHandle = Process.myUserHandle()

        for (userHandle in userProfiles) {
            val userId = getUserHandleIdentifier(userHandle)
            val isWorkProfile = isWorkProfileUser(userHandle, myUserHandle)

            val activityList = try {
                launcherApps.getActivityList(null, userHandle)
            } catch (e: Exception) {
                emptyList()
            }

            for (activity in activityList) {
                val pkgName = activity.applicationInfo.packageName

                // STRICT SELF-EXCLUSION RULE: Skip com.dailysoft.appsafe
                if (pkgName == selfPackageName) {
                    continue
                }

                val label = activity.label.toString()
                val icon = try {
                    activity.getBadgedIcon(0)
                } catch (e: Exception) {
                    activity.applicationInfo.loadIcon(packageManager)
                }

                val identity = AppIdentity(pkgName, userId)
                val lockedEntity = lockedAppsSync[identity] ?: lockedAppsByPkg[pkgName]
                val blockedEntity = blockedAppsSync[identity] ?: blockedAppsByPkg[pkgName]
                val isBlocked = blockedEntity?.isBlocked == true
                val isLockedOut = repository.isLockedOut(identity)
                val remainingLockoutMs = if (isLockedOut) repository.getRemainingLockoutMillis(identity) else 0L

                installedAppsList.add(
                    InstalledAppInfo(
                        label = label,
                        packageName = pkgName,
                        userId = userId,
                        isWorkProfile = isWorkProfile,
                        isCloned = userId != 0 && !isWorkProfile,
                        icon = icon,
                        isLocked = lockedEntity?.isLocked == true,
                        isBlocked = isBlocked,
                        hasCustomPin = !lockedEntity?.customPinHash.isNullOrEmpty(),
                        passwordHint = lockedEntity?.passwordHint,
                        biometricEnabled = lockedEntity?.biometricEnabled ?: true,
                        isLockoutActive = isLockedOut,
                        remainingLockoutMillis = remainingLockoutMs
                    )
                )
            }
        }

        installedAppsList.distinctBy { Pair(it.packageName, it.userId) }
            .sortedBy { it.label.lowercase() }
    }

    fun observeInstalledApps(): Flow<List<InstalledAppInfo>> {
        return repository.getAllLockedApps().map { lockedEntities ->
            val allApps = execute()
            allApps
        }
    }

    private fun getUserHandleIdentifier(userHandle: UserHandle): Int {
        return try {
            val method = UserHandle::class.java.getMethod("getIdentifier")
            (method.invoke(userHandle) as? Int) ?: 0
        } catch (e: Exception) {
            0
        }
    }

    private fun isWorkProfileUser(userHandle: UserHandle, myUserHandle: UserHandle): Boolean {
        if (userHandle == myUserHandle) return false
        return try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                userManager.isManagedProfile
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }
}