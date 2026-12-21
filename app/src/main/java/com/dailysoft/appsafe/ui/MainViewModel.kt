package com.dailysoft.appsafe.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailysoft.appsafe.data.repository.AppSafeRepository
import com.dailysoft.appsafe.domain.model.AppIdentity
import com.dailysoft.appsafe.domain.model.InstalledAppInfo
import com.dailysoft.appsafe.domain.usecase.GetInstalledAppsUseCase
import com.dailysoft.appsafe.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: AppSafeRepository,
    private val getInstalledAppsUseCase: GetInstalledAppsUseCase
) : ViewModel() {

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isMasterPinSet = MutableStateFlow(false)
    val isMasterPinSet: StateFlow<Boolean> = _isMasterPinSet.asStateFlow()

    private val _isCommonPinSet = MutableStateFlow(false)
    val isCommonPinSet: StateFlow<Boolean> = _isCommonPinSet.asStateFlow()

    private val _isOnboardingComplete = MutableStateFlow(false)
    val isOnboardingComplete: StateFlow<Boolean> = _isOnboardingComplete.asStateFlow()

    private val _isAuthenticated = MutableStateFlow(false)
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _themeMode = MutableStateFlow(repository.getThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _isBiometricAppSafeEnabled = MutableStateFlow(repository.isBiometricForAppSafeEnabled())
    val isBiometricAppSafeEnabled: StateFlow<Boolean> = _isBiometricAppSafeEnabled.asStateFlow()

    private val _isBiometricLockedAppsEnabled = MutableStateFlow(repository.isBiometricForLockedAppsEnabled())
    val isBiometricLockedAppsEnabled: StateFlow<Boolean> = _isBiometricLockedAppsEnabled.asStateFlow()

    private val _isFaceUnlockEnabled = MutableStateFlow(repository.isFaceUnlockEnabled())
    val isFaceUnlockEnabled: StateFlow<Boolean> = _isFaceUnlockEnabled.asStateFlow()

    private val _isRecentsBlurEnabled = MutableStateFlow(repository.isRecentsBlurEnabled())
    val isRecentsBlurEnabled: StateFlow<Boolean> = _isRecentsBlurEnabled.asStateFlow()

    private val _relockTimeoutMs = MutableStateFlow(repository.getRelockTimeoutMillis())
    val relockTimeoutMs: StateFlow<Long> = _relockTimeoutMs.asStateFlow()

    private val _isDedicatedPinHintEnabled = MutableStateFlow(repository.isDedicatedPinHintEnabled())
    val isDedicatedPinHintEnabled: StateFlow<Boolean> = _isDedicatedPinHintEnabled.asStateFlow()

    private val _isLockBackgroundArtworkEnabled = MutableStateFlow(repository.isLockBackgroundArtworkEnabled())
    val isLockBackgroundArtworkEnabled: StateFlow<Boolean> = _isLockBackgroundArtworkEnabled.asStateFlow()

    private val _isMasterPinUnblockOnAppBlockPageEnabled = MutableStateFlow(repository.isMasterPinUnblockOnAppBlockPageEnabled())
    val isMasterPinUnblockOnAppBlockPageEnabled: StateFlow<Boolean> = _isMasterPinUnblockOnAppBlockPageEnabled.asStateFlow()

    init {
        checkStatus()
        loadInstalledApps()
    }

    fun checkStatus() {
        _isMasterPinSet.value = repository.isMasterPinSet()
        _isCommonPinSet.value = repository.isCommonPinSet()
        _isOnboardingComplete.value = repository.isOnboardingComplete()
        _themeMode.value = repository.getThemeMode()
        _isBiometricAppSafeEnabled.value = repository.isBiometricForAppSafeEnabled()
        _isBiometricLockedAppsEnabled.value = repository.isBiometricForLockedAppsEnabled()
        _isFaceUnlockEnabled.value = repository.isFaceUnlockEnabled()
        _isRecentsBlurEnabled.value = repository.isRecentsBlurEnabled()
        _relockTimeoutMs.value = repository.getRelockTimeoutMillis()
        _isDedicatedPinHintEnabled.value = repository.isDedicatedPinHintEnabled()
        _isLockBackgroundArtworkEnabled.value = repository.isLockBackgroundArtworkEnabled()
        _isMasterPinUnblockOnAppBlockPageEnabled.value = repository.isMasterPinUnblockOnAppBlockPageEnabled()
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = getInstalledAppsUseCase.execute()
        }
    }

    fun saveMasterPin(masterPin: String) {
        repository.setMasterPin(masterPin)
        _isMasterPinSet.value = true
    }

    fun saveCommonPin(commonPin: String) {
        repository.setCommonPin(commonPin)
        _isCommonPinSet.value = true
    }

    fun completeOnboarding() {
        repository.setOnboardingComplete(true)
        _isOnboardingComplete.value = true
        _isAuthenticated.value = true
        loadInstalledApps()
    }

    fun setAuthenticated(auth: Boolean) {
        _isAuthenticated.value = auth
    }

    /**
     * Revokes in-memory authentication when App Safe is backgrounded or the device screen turns off.
     */
    fun clearAuthentication() {
        _isAuthenticated.value = false
    }

    fun verifyMasterPin(pin: String): Boolean {
        val matches = repository.verifyMasterPin(pin)
        if (matches) {
            _isAuthenticated.value = true
        }
        return matches
    }

    fun toggleLockStatus(identity: AppIdentity, isLocked: Boolean) {
        viewModelScope.launch {
            repository.toggleLockStatus(identity, isLocked)
            repository.resetFailedAttempts(identity)
            loadInstalledApps()
        }
    }

    fun setCustomPin(identity: AppIdentity, customPin: String?, hint: String? = null) {
        viewModelScope.launch {
            repository.setCustomPinForApp(identity, customPin, hint)
            repository.resetFailedAttempts(identity)
            loadInstalledApps()
        }
    }

    fun resetAppLockout(identity: AppIdentity) {
        repository.resetFailedAttempts(identity)
        loadInstalledApps()
    }

    fun setBiometricAppSafe(enabled: Boolean) {
        repository.setBiometricForAppSafeEnabled(enabled)
        _isBiometricAppSafeEnabled.value = enabled
    }

    fun setBiometricLockedApps(enabled: Boolean) {
        repository.setBiometricForLockedAppsEnabled(enabled)
        _isBiometricLockedAppsEnabled.value = enabled
    }

    fun setRelockTimeout(timeoutMs: Long) {
        repository.setRelockTimeoutMillis(timeoutMs)
        _relockTimeoutMs.value = timeoutMs
    }

    fun setDedicatedPinHintEnabled(enabled: Boolean) {
        repository.setDedicatedPinHintEnabled(enabled)
        _isDedicatedPinHintEnabled.value = enabled
    }

    fun setLockBackgroundArtworkEnabled(enabled: Boolean) {
        repository.setLockBackgroundArtworkEnabled(enabled)
        _isLockBackgroundArtworkEnabled.value = enabled
    }

    fun setFaceUnlockEnabled(enabled: Boolean) {
        repository.setFaceUnlockEnabled(enabled)
        _isFaceUnlockEnabled.value = enabled
    }

    fun setRecentsBlurEnabled(enabled: Boolean) {
        repository.setRecentsBlurEnabled(enabled)
        _isRecentsBlurEnabled.value = enabled
    }

    fun refreshApps() {
        loadInstalledApps()
    }

    fun setMasterPinUnblockOnAppBlockPageEnabled(enabled: Boolean) {
        repository.setMasterPinUnblockOnAppBlockPageEnabled(enabled)
        _isMasterPinUnblockOnAppBlockPageEnabled.value = enabled
    }

    fun toggleBlockStatus(identity: AppIdentity, isBlocked: Boolean) {
        viewModelScope.launch {
            repository.toggleBlockStatus(identity, isBlocked)
            loadInstalledApps()
        }
    }

    fun blockCustomPackage(packageName: String) {
        viewModelScope.launch {
            repository.blockPackage(packageName)
            loadInstalledApps()
        }
    }

    fun unblockPackage(packageName: String) {
        viewModelScope.launch {
            repository.unblockPackage(packageName)
            loadInstalledApps()
        }
    }

    fun updateMasterPin(pin: String) {
        repository.setMasterPin(pin)
        repository.resetFailedAttempts("master_pin")
    }

    fun updateCommonPin(pin: String) {
        repository.setCommonPin(pin)
    }

    fun isMasterLockedOut(): Boolean = repository.isLockedOut("master_pin")

    fun getRemainingMasterLockoutMillis(): Long = repository.getRemainingLockoutMillis("master_pin")

    fun incrementMasterFailedAttempts(): Int = repository.incrementFailedAttempts("master_pin")

    fun setMasterLockoutTimestamp(ts: Long) = repository.setLockoutTimestamp("master_pin", ts)

    fun resetMasterLockout() {
        repository.resetFailedAttempts("master_pin")
        checkStatus()
        loadInstalledApps()
    }

    fun setThemeMode(mode: ThemeMode) {
        repository.setThemeMode(mode)
        _themeMode.value = mode
    }
}