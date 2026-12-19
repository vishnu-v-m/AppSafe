package com.dailysoft.appsafe.ui.settings

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dailysoft.appsafe.R
import com.dailysoft.appsafe.service.AppSafeDeviceAdminReceiver
import com.dailysoft.appsafe.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
    isBiometricAppSafeEnabled: Boolean,
    onToggleBiometricAppSafe: (Boolean) -> Unit,
    isBiometricLockedAppsEnabled: Boolean,
    onToggleBiometricLockedApps: (Boolean) -> Unit,
    isFaceUnlockEnabled: Boolean,
    onToggleFaceUnlock: (Boolean) -> Unit,
    isRecentsBlurEnabled: Boolean,
    onToggleRecentsBlur: (Boolean) -> Unit,
    isDedicatedPinHintEnabled: Boolean,
    onToggleDedicatedPinHint: (Boolean) -> Unit,
    isLockBackgroundArtworkEnabled: Boolean,
    onToggleLockBackgroundArtwork: (Boolean) -> Unit,
    isMasterPinUnblockOnAppBlockPageEnabled: Boolean,
    onToggleMasterPinUnblockOnAppBlockPage: (Boolean) -> Unit,
    relockTimeoutMs: Long,
    onSelectRelockTimeout: (Long) -> Unit,
    onChangeMasterPin: (String) -> Unit,
    onChangeCommonPin: (String) -> Unit,
    onOpenDrawer: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTrigger by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isDeviceAdminActive = remember(refreshTrigger) { isDeviceAdminEnabled(context) }

    var showChangeMasterDialog by remember { mutableStateOf(false) }
    var showChangeCommonDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Default.Menu, contentDescription = "Open Navigation Menu")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section: Credential Management
            Text(stringResource(R.string.section_credentials), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    TextButton(onClick = { showChangeMasterDialog = true }) {
                        Text(stringResource(R.string.btn_change_master_pin))
                    }
                    HorizontalDivider()
                    TextButton(onClick = { showChangeCommonDialog = true }) {
                        Text(stringResource(R.string.btn_change_common_pin))
                    }
                }
            }

            // Section: Biometric Settings
            Text(stringResource(R.string.section_biometric), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.biometric_appsafe_label))
                        Switch(
                            checked = isBiometricAppSafeEnabled,
                            onCheckedChange = onToggleBiometricAppSafe
                        )
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.biometric_locked_apps_label))
                        Switch(
                            checked = isBiometricLockedAppsEnabled,
                            onCheckedChange = onToggleBiometricLockedApps
                        )
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.face_unlock_label))
                            Text(
                                stringResource(R.string.face_unlock_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isFaceUnlockEnabled,
                            onCheckedChange = onToggleFaceUnlock
                        )
                    }
                }
            }

            // Section: App Theme & Appearance
            Text(stringResource(R.string.section_theme), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.theme_select_label), style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = themeMode == ThemeMode.SYSTEM,
                            onClick = { onSelectThemeMode(ThemeMode.SYSTEM) },
                            label = { Text(stringResource(R.string.theme_system)) },
                            shape = CircleShape
                        )
                        FilterChip(
                            selected = themeMode == ThemeMode.LIGHT,
                            onClick = { onSelectThemeMode(ThemeMode.LIGHT) },
                            label = { Text(stringResource(R.string.theme_light)) },
                            shape = CircleShape
                        )
                        FilterChip(
                            selected = themeMode == ThemeMode.DARK,
                            onClick = { onSelectThemeMode(ThemeMode.DARK) },
                            label = { Text(stringResource(R.string.theme_dark)) },
                            shape = CircleShape
                        )
                        FilterChip(
                            selected = themeMode == ThemeMode.PITCH_BLACK,
                            onClick = { onSelectThemeMode(ThemeMode.PITCH_BLACK) },
                            label = { Text(stringResource(R.string.theme_pitch_black)) },
                            shape = CircleShape
                        )
                    }
                }
            }

            // Section: Lock Screen Customization & Hints
            Text(stringResource(R.string.section_lock_customization), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                            Text(stringResource(R.string.hint_badge_label))
                            Text(
                                stringResource(R.string.hint_badge_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isDedicatedPinHintEnabled,
                            onCheckedChange = onToggleDedicatedPinHint
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                            Text(stringResource(R.string.artwork_label))
                            Text(
                                stringResource(R.string.artwork_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isLockBackgroundArtworkEnabled,
                            onCheckedChange = onToggleLockBackgroundArtwork
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                            Text(stringResource(R.string.recents_shield_label))
                            Text(
                                stringResource(R.string.recents_shield_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isRecentsBlurEnabled,
                            onCheckedChange = onToggleRecentsBlur
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                            Text(stringResource(R.string.master_pin_block_page_label))
                            Text(
                                stringResource(R.string.master_pin_block_page_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isMasterPinUnblockOnAppBlockPageEnabled,
                            onCheckedChange = onToggleMasterPinUnblockOnAppBlockPage
                        )
                    }
                }
            }

            // Section: Relock Timeout
            Text(stringResource(R.string.section_relock), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.relock_timeout_label), style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = relockTimeoutMs == 0L,
                            onClick = { onSelectRelockTimeout(0L) },
                            label = { Text(stringResource(R.string.relock_immediate)) },
                            shape = CircleShape
                        )
                        FilterChip(
                            selected = relockTimeoutMs == 60_000L,
                            onClick = { onSelectRelockTimeout(60_000L) },
                            label = { Text(stringResource(R.string.relock_1min)) },
                            shape = CircleShape
                        )
                        FilterChip(
                            selected = relockTimeoutMs == 300_000L,
                            onClick = { onSelectRelockTimeout(300_000L) },
                            label = { Text(stringResource(R.string.relock_5min)) },
                            shape = CircleShape
                        )
                    }
                }
            }

            // Section: Anti-Tamper & Uninstall Protection
            Text(stringResource(R.string.section_anti_tamper), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(stringResource(R.string.device_admin_title))
                            Text(
                                text = if (isDeviceAdminActive) stringResource(R.string.status_active) else stringResource(R.string.status_disabled),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDeviceAdminActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                        val explanationMsg = stringResource(R.string.device_admin_explanation)
                        Button(
                            onClick = {
                                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                    putExtra(
                                        DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                                        ComponentName(context, AppSafeDeviceAdminReceiver::class.java)
                                    )
                                    putExtra(
                                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                        explanationMsg
                                    )
                                }
                                context.startActivity(intent)
                            }
                        ) {
                            Text(if (isDeviceAdminActive) stringResource(R.string.btn_manage) else stringResource(R.string.btn_enable))
                        }
                    }
                }
            }
        }
    }

    if (showChangeMasterDialog) {
        ChangePinDialog(
            title = stringResource(R.string.dialog_change_master_pin_title),
            onDismiss = { showChangeMasterDialog = false },
            onConfirm = { pin -> onChangeMasterPin(pin); showChangeMasterDialog = false }
        )
    }

    if (showChangeCommonDialog) {
        ChangePinDialog(
            title = stringResource(R.string.dialog_change_common_pin_title),
            onDismiss = { showChangeCommonDialog = false },
            onConfirm = { pin -> onChangeCommonPin(pin); showChangeCommonDialog = false }
        )
    }
}

@Composable
private fun ChangePinDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pinText by remember { mutableStateOf("") }
    var confirmPinText by remember { mutableStateOf("") }
    var pinVisible by remember { mutableStateOf(false) }
    var confirmPinVisible by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val pinMismatchStr = stringResource(R.string.pin_mismatch_error)
    val submit = {
        if (pinText.length in 4..6 && pinText == confirmPinText) {
            onConfirm(pinText)
        } else {
            errorMsg = pinMismatchStr
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pinText,
                    onValueChange = { pinText = it; errorMsg = null },
                    label = { Text(stringResource(R.string.new_pin_label)) },
                    visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
                    trailingIcon = {
                        IconButton(onClick = { pinVisible = !pinVisible }) {
                            Icon(
                                imageVector = if (pinVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (pinVisible) stringResource(R.string.content_desc_hide_pin) else stringResource(R.string.content_desc_show_pin)
                            )
                        }
                    }
                )
                OutlinedTextField(
                    value = confirmPinText,
                    onValueChange = { confirmPinText = it; errorMsg = null },
                    label = { Text(stringResource(R.string.confirm_pin_label)) },
                    visualTransformation = if (confirmPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    trailingIcon = {
                        IconButton(onClick = { confirmPinVisible = !confirmPinVisible }) {
                            Icon(
                                imageVector = if (confirmPinVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (confirmPinVisible) stringResource(R.string.content_desc_hide_pin) else stringResource(R.string.content_desc_show_pin)
                            )
                        }
                    }
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = submit) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
        }
    )
}

private fun isDeviceAdminEnabled(context: Context): Boolean {
    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val adminComponent = ComponentName(context, AppSafeDeviceAdminReceiver::class.java)
    return dpm.isAdminActive(adminComponent)
}