package com.dailysoft.appsafe

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.dailysoft.appsafe.R
import com.dailysoft.appsafe.data.security.SecurityUtils
import com.dailysoft.appsafe.ui.MainViewModel
import com.dailysoft.appsafe.ui.about.AboutScreen
import com.dailysoft.appsafe.ui.block.AppBlockScreen
import com.dailysoft.appsafe.ui.dashboard.DashboardScreen
import com.dailysoft.appsafe.ui.home.HomeScreen
import com.dailysoft.appsafe.ui.lockscreen.LockScreen
import com.dailysoft.appsafe.ui.onboarding.OnboardingScreen
import com.dailysoft.appsafe.ui.settings.SettingsScreen
import com.dailysoft.appsafe.ui.theme.AppSafeTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                viewModel.clearAuthentication()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkStatus()
    }

    override fun onStop() {
        super.onStop()
        // Revoke in-memory authentication when backgrounded or locked, while preserving config changes
        if (!isChangingConfigurations) {
            viewModel.clearAuthentication()
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was not registered
        }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        // PRIVACY & SCREENSHOT LEAK SHIELD: Enforce FLAG_SECURE
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        enableEdgeToEdge()

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()

            AppSafeTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val isMasterPinSet by viewModel.isMasterPinSet.collectAsState()
                    val isCommonPinSet by viewModel.isCommonPinSet.collectAsState()
                    val isOnboardingComplete by viewModel.isOnboardingComplete.collectAsState()
                    val isAuthenticated by viewModel.isAuthenticated.collectAsState()
                    val installedApps by viewModel.installedApps.collectAsState()

                    val isBiometricAppSafeEnabled by viewModel.isBiometricAppSafeEnabled.collectAsState()
                    val isBiometricLockedAppsEnabled by viewModel.isBiometricLockedAppsEnabled.collectAsState()
                    val isFaceUnlockEnabled by viewModel.isFaceUnlockEnabled.collectAsState()
                    val isRecentsBlurEnabled by viewModel.isRecentsBlurEnabled.collectAsState()
                    val isDedicatedPinHintEnabled by viewModel.isDedicatedPinHintEnabled.collectAsState()
                    val isLockBackgroundArtworkEnabled by viewModel.isLockBackgroundArtworkEnabled.collectAsState()
                    val relockTimeoutMs by viewModel.relockTimeoutMs.collectAsState()

                    val isMasterPinUnblockOnAppBlockPageEnabled by viewModel.isMasterPinUnblockOnAppBlockPageEnabled.collectAsState()

                    var currentScreen by remember { mutableStateOf(Screen.HOME) }
                    var authErrorMessage by remember { mutableStateOf<String?>(null) }
                    var isMasterLockedOut by remember { mutableStateOf(viewModel.isMasterLockedOut()) }
                    var remainingMasterLockoutMillis by remember { mutableLongStateOf(0L) }

                    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                    val scope = rememberCoroutineScope()

                    LaunchedEffect(isAuthenticated) {
                        if (!isAuthenticated) {
                            isMasterLockedOut = viewModel.isMasterLockedOut()
                            remainingMasterLockoutMillis = if (isMasterLockedOut) {
                                viewModel.getRemainingMasterLockoutMillis()
                            } else {
                                0L
                            }
                            authErrorMessage = null
                        }
                    }

                    LaunchedEffect(isMasterLockedOut) {
                        while (isMasterLockedOut) {
                            val remaining = viewModel.getRemainingMasterLockoutMillis()
                            remainingMasterLockoutMillis = remaining
                            if (remaining <= 0L) {
                                isMasterLockedOut = false
                                authErrorMessage = null
                                break
                            }
                            kotlinx.coroutines.delay(1000L)
                        }
                    }

                    if (!isOnboardingComplete) {
                        OnboardingScreen(
                            isMasterPinSet = isMasterPinSet,
                            isCommonPinSet = isCommonPinSet,
                            onSaveMasterPin = { pin -> viewModel.saveMasterPin(pin) },
                            onSaveCommonPin = { pin -> viewModel.saveCommonPin(pin) },
                            onCompleteSetup = { viewModel.completeOnboarding() }
                        )
                    } else if (!isAuthenticated) {
                        val lockoutMsg = stringResource(R.string.auth_error_lockout_active)
                        val retriesMsgFormat = stringResource(R.string.auth_error_incorrect_master_pin_retries)

                        LaunchedEffect(Unit) {
                            if (isBiometricAppSafeEnabled && !isMasterLockedOut) {
                                showMasterBiometricPrompt()
                            }
                        }

                        LockScreen(
                            title = stringResource(R.string.gatekeeper_title),
                            subtitle = stringResource(R.string.gatekeeper_subtitle),
                            isBiometricAvailable = isBiometricAppSafeEnabled,
                            isFaceUnlockEnabled = isFaceUnlockEnabled,
                            hasDedicatedPin = false,
                            showDedicatedPinHint = isDedicatedPinHintEnabled,
                            showBackgroundArtwork = isLockBackgroundArtworkEnabled,
                            isLockedOut = isMasterLockedOut,
                            remainingLockoutMillis = remainingMasterLockoutMillis,
                            isMasterGatekeeper = true,
                            onPinSubmitted = { pin ->
                                if (!isMasterLockedOut) {
                                    val ok = viewModel.verifyMasterPin(pin)
                                    if (ok) {
                                        viewModel.resetMasterLockout()
                                        authErrorMessage = null
                                    } else {
                                        val attempts = viewModel.incrementMasterFailedAttempts()
                                        if (attempts >= 4) {
                                            viewModel.setMasterLockoutTimestamp(System.currentTimeMillis())
                                            isMasterLockedOut = true
                                            remainingMasterLockoutMillis = viewModel.getRemainingMasterLockoutMillis()
                                            authErrorMessage = lockoutMsg
                                        } else {
                                            val retriesLeft = 4 - attempts
                                            authErrorMessage = String.format(retriesMsgFormat, retriesLeft)
                                        }
                                    }
                                }
                            },
                            onBiometricRequested = { showMasterBiometricPrompt() },
                            onCancelOrBack = { finish() },
                            errorMessage = authErrorMessage
                        )
                    } else {
                        ModalNavigationDrawer(
                            drawerState = drawerState,
                            drawerContent = {
                                ModalDrawerSheet {
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_launcher_full),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.app_name),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = stringResource(R.string.drawer_subtitle),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                                    NavigationDrawerItem(
                                        label = { Text(stringResource(R.string.nav_home)) },
                                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                                        selected = currentScreen == Screen.HOME,
                                        onClick = {
                                            currentScreen = Screen.HOME
                                            scope.launch { drawerState.close() }
                                        },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                    NavigationDrawerItem(
                                        label = { Text(stringResource(R.string.nav_app_lock)) },
                                        icon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                        selected = currentScreen == Screen.APP_LOCK,
                                        onClick = {
                                            currentScreen = Screen.APP_LOCK
                                            scope.launch { drawerState.close() }
                                        },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                    NavigationDrawerItem(
                                        label = { Text(stringResource(R.string.nav_app_block)) },
                                        icon = { Icon(Icons.Default.Block, contentDescription = null) },
                                        selected = currentScreen == Screen.APP_BLOCK,
                                        onClick = {
                                            currentScreen = Screen.APP_BLOCK
                                            scope.launch { drawerState.close() }
                                        },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                    NavigationDrawerItem(
                                        label = { Text(stringResource(R.string.nav_settings)) },
                                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                        selected = currentScreen == Screen.SETTINGS,
                                        onClick = {
                                            currentScreen = Screen.SETTINGS
                                            scope.launch { drawerState.close() }
                                        },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                    NavigationDrawerItem(
                                        label = { Text(stringResource(R.string.nav_about)) },
                                        icon = { Icon(Icons.Default.Info, contentDescription = null) },
                                        selected = currentScreen == Screen.ABOUT,
                                        onClick = {
                                            currentScreen = Screen.ABOUT
                                            scope.launch { drawerState.close() }
                                        },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                            }
                        ) {
                            when (currentScreen) {
                                Screen.HOME -> {
                                    HomeScreen(
                                        installedApps = installedApps,
                                        isMasterLockedOut = isMasterLockedOut,
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onNavigateToAppLock = { currentScreen = Screen.APP_LOCK },
                                        onNavigateToAppBlock = { currentScreen = Screen.APP_BLOCK }
                                    )
                                }
                                Screen.APP_LOCK -> {
                                    DashboardScreen(
                                        installedApps = installedApps,
                                        isMasterLockedOut = isMasterLockedOut,
                                        onToggleLock = { identity, isLocked ->
                                            viewModel.toggleLockStatus(identity, isLocked)
                                        },
                                        onSetCustomPin = { identity, customPin, hint ->
                                            viewModel.setCustomPin(identity, customPin, hint)
                                        },
                                        onResetLockout = { identity ->
                                            viewModel.resetAppLockout(identity)
                                        },
                                        onResetMasterLockout = {
                                            viewModel.resetMasterLockout()
                                            isMasterLockedOut = false
                                            authErrorMessage = null
                                        },
                                        onRefreshApps = { viewModel.refreshApps() },
                                        onOpenDrawer = { scope.launch { drawerState.open() } }
                                    )
                                }
                                Screen.APP_BLOCK -> {
                                    AppBlockScreen(
                                        installedApps = installedApps,
                                        onToggleBlockStatus = { identity, isBlocked ->
                                            viewModel.toggleBlockStatus(identity, isBlocked)
                                        },
                                        onBlockCustomPackage = { pkg -> viewModel.blockCustomPackage(pkg) },
                                        onUnblockPackage = { pkg -> viewModel.unblockPackage(pkg) },
                                        onRefreshApps = { viewModel.refreshApps() },
                                        onOpenDrawer = { scope.launch { drawerState.open() } }
                                    )
                                }
                                Screen.SETTINGS -> {
                                    SettingsScreen(
                                        themeMode = themeMode,
                                        onSelectThemeMode = { viewModel.setThemeMode(it) },
                                        isBiometricAppSafeEnabled = isBiometricAppSafeEnabled,
                                        onToggleBiometricAppSafe = { viewModel.setBiometricAppSafe(it) },
                                        isBiometricLockedAppsEnabled = isBiometricLockedAppsEnabled,
                                        onToggleBiometricLockedApps = { viewModel.setBiometricLockedApps(it) },
                                        isFaceUnlockEnabled = isFaceUnlockEnabled,
                                        onToggleFaceUnlock = { viewModel.setFaceUnlockEnabled(it) },
                                        isRecentsBlurEnabled = isRecentsBlurEnabled,
                                        onToggleRecentsBlur = { viewModel.setRecentsBlurEnabled(it) },
                                        isDedicatedPinHintEnabled = isDedicatedPinHintEnabled,
                                        onToggleDedicatedPinHint = { viewModel.setDedicatedPinHintEnabled(it) },
                                        isLockBackgroundArtworkEnabled = isLockBackgroundArtworkEnabled,
                                        onToggleLockBackgroundArtwork = { viewModel.setLockBackgroundArtworkEnabled(it) },
                                        isMasterPinUnblockOnAppBlockPageEnabled = isMasterPinUnblockOnAppBlockPageEnabled,
                                        onToggleMasterPinUnblockOnAppBlockPage = { viewModel.setMasterPinUnblockOnAppBlockPageEnabled(it) },
                                        relockTimeoutMs = relockTimeoutMs,
                                        onSelectRelockTimeout = { viewModel.setRelockTimeout(it) },
                                        onChangeMasterPin = { viewModel.updateMasterPin(it) },
                                        onChangeCommonPin = { viewModel.updateCommonPin(it) },
                                        onOpenDrawer = { scope.launch { drawerState.open() } }
                                    )
                                }
                                Screen.ABOUT -> {
                                    AboutScreen(
                                        onOpenDrawer = { scope.launch { drawerState.open() } }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showMasterBiometricPrompt() {
        if (viewModel.isMasterLockedOut()) return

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
            Toast.makeText(this, "Strong biometric key unavailable. Please use your Master PIN.", Toast.LENGTH_SHORT).show()
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val promptInfoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.biometric_prompt_master_title))
            .setSubtitle(getString(R.string.biometric_prompt_subtitle))
            .setNegativeButtonText(getString(R.string.biometric_prompt_negative))
            .setAllowedAuthenticators(authenticators)

        val promptInfo = promptInfoBuilder.build()

        val biometricPrompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                if (!SecurityUtils.verifyBiometricCrypto(result.cryptoObject?.cipher)) {
                    Toast.makeText(this@MainActivity, "Biometric verification failed. Please use your Master PIN.", Toast.LENGTH_SHORT).show()
                    return
                }
                viewModel.resetMasterLockout()
                viewModel.setAuthenticated(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode == BiometricPrompt.ERROR_LOCKOUT || errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT) {
                    Toast.makeText(this@MainActivity, errString, Toast.LENGTH_SHORT).show()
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
}

enum class Screen {
    HOME, APP_LOCK, APP_BLOCK, SETTINGS, ABOUT
}