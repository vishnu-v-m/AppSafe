package com.dailysoft.appsafe.ui.onboarding

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import com.dailysoft.appsafe.service.AppSafeDeviceAdminReceiver
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    isMasterPinSet: Boolean,
    isCommonPinSet: Boolean,
    onSaveMasterPin: (String) -> Unit,
    onSaveCommonPin: (String) -> Unit,
    onCompleteSetup: () -> Unit
) {
    var step by remember {
        mutableStateOf(
            when {
                !isMasterPinSet -> 1
                !isCommonPinSet -> 2
                else -> 3
            }
        )
    }

    var masterPin by remember { mutableStateOf("") }
    var confirmMasterPin by remember { mutableStateOf("") }
    var masterPinVisible by remember { mutableStateOf(false) }
    var confirmMasterPinVisible by remember { mutableStateOf(false) }
    var masterPinError by remember { mutableStateOf<String?>(null) }

    var commonPin by remember { mutableStateOf("") }
    var confirmCommonPin by remember { mutableStateOf("") }
    var commonPinVisible by remember { mutableStateOf(false) }
    var confirmCommonPinVisible by remember { mutableStateOf(false) }
    var commonPinError by remember { mutableStateOf<String?>(null) }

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

    val isAccessibilityGranted = remember(refreshTrigger) { isAccessibilityEnabled(context) }
    val isUsageGranted = remember(refreshTrigger) { isUsageAccessGranted(context) }
    val isOverlayGranted = remember(refreshTrigger) { Settings.canDrawOverlays(context) }
    val isDeviceAdminGranted = remember(refreshTrigger) { isDeviceAdminEnabled(context) }

    val pinMismatchStr = stringResource(R.string.pin_length_mismatch_error)

    val submitMasterStep = {
        if (masterPin.length in 4..6 && masterPin == confirmMasterPin) {
            onSaveMasterPin(masterPin)
            step = 2
        } else {
            masterPinError = pinMismatchStr
        }
    }

    val submitCommonStep = {
        if (commonPin.length in 4..6 && commonPin == confirmCommonPin) {
            onSaveCommonPin(commonPin)
            step = 3
        } else {
            commonPinError = pinMismatchStr
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.onboarding_title)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            when (step) {
                1 -> {
                    // Step 1: Set Master PIN
                    Text(
                        text = stringResource(R.string.onboarding_step1_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.onboarding_step1_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    OutlinedTextField(
                        value = masterPin,
                        onValueChange = { masterPin = it; masterPinError = null },
                        label = { Text(stringResource(R.string.master_pin_label)) },
                        visualTransformation = if (masterPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
                        trailingIcon = {
                            IconButton(onClick = { masterPinVisible = !masterPinVisible }) {
                                Icon(
                                    imageVector = if (masterPinVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (masterPinVisible) stringResource(R.string.content_desc_hide_pin) else stringResource(R.string.content_desc_show_pin)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = confirmMasterPin,
                        onValueChange = { confirmMasterPin = it; masterPinError = null },
                        label = { Text(stringResource(R.string.confirm_master_pin_label)) },
                        visualTransformation = if (confirmMasterPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitMasterStep() }),
                        trailingIcon = {
                            IconButton(onClick = { confirmMasterPinVisible = !confirmMasterPinVisible }) {
                                Icon(
                                    imageVector = if (confirmMasterPinVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (confirmMasterPinVisible) stringResource(R.string.content_desc_hide_pin) else stringResource(R.string.content_desc_show_pin)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (masterPinError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = masterPinError!!, color = MaterialTheme.colorScheme.error)
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                    Button(
                        onClick = submitMasterStep,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.btn_next_common_pin))
                    }
                }

                2 -> {
                    // Step 2: Set Common App PIN
                    Text(
                        text = stringResource(R.string.onboarding_step2_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.onboarding_step2_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    OutlinedTextField(
                        value = commonPin,
                        onValueChange = { commonPin = it; commonPinError = null },
                        label = { Text(stringResource(R.string.common_pin_label)) },
                        visualTransformation = if (commonPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
                        trailingIcon = {
                            IconButton(onClick = { commonPinVisible = !commonPinVisible }) {
                                Icon(
                                    imageVector = if (commonPinVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (commonPinVisible) stringResource(R.string.content_desc_hide_pin) else stringResource(R.string.content_desc_show_pin)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = confirmCommonPin,
                        onValueChange = { confirmCommonPin = it; commonPinError = null },
                        label = { Text(stringResource(R.string.confirm_common_pin_label)) },
                        visualTransformation = if (confirmCommonPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitCommonStep() }),
                        trailingIcon = {
                            IconButton(onClick = { confirmCommonPinVisible = !confirmCommonPinVisible }) {
                                Icon(
                                    imageVector = if (confirmCommonPinVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (confirmCommonPinVisible) stringResource(R.string.content_desc_hide_pin) else stringResource(R.string.content_desc_show_pin)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (commonPinError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = commonPinError!!, color = MaterialTheme.colorScheme.error)
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(onClick = { step = 1 }) { Text(stringResource(R.string.btn_back)) }
                        Button(
                            onClick = submitCommonStep
                        ) { Text(stringResource(R.string.btn_next_permissions)) }
                    }
                }

                3 -> {
                    // Step 3: Permission Setup Wizard
                    Text(
                        text = stringResource(R.string.onboarding_step3_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.onboarding_step3_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    PermissionItem(
                        title = stringResource(R.string.perm_accessibility_title),
                        description = stringResource(R.string.perm_accessibility_desc),
                        granted = isAccessibilityGranted,
                        onRequest = {
                            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            context.startActivity(intent)
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    PermissionItem(
                        title = stringResource(R.string.perm_usage_title),
                        description = stringResource(R.string.perm_usage_desc),
                        granted = isUsageGranted,
                        onRequest = {
                            val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                            context.startActivity(intent)
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    PermissionItem(
                        title = stringResource(R.string.perm_overlay_title),
                        description = stringResource(R.string.perm_overlay_desc),
                        granted = isOverlayGranted,
                        onRequest = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    val explanationMsg = stringResource(R.string.device_admin_explanation)
                    PermissionItem(
                        title = stringResource(R.string.device_admin_title),
                        description = explanationMsg,
                        granted = isDeviceAdminGranted,
                        onRequest = {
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
                    )

                    Spacer(modifier = Modifier.height(32.dp))
                    Button(
                        onClick = onCompleteSetup,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.btn_complete_setup))
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionItem(
    title: String,
    description: String,
    granted: Boolean,
    onRequest: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (granted) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontWeight = FontWeight.Bold)
                Text(text = description, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (granted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = stringResource(R.string.status_granted),
                    tint = MaterialTheme.colorScheme.primary
                )
            } else {
                Button(onClick = onRequest) {
                    Text(stringResource(R.string.btn_grant))
                }
            }
        }
    }
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabledServices.contains(context.packageName)
}

private fun isUsageAccessGranted(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = appOps.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        Process.myUid(),
        context.packageName
    )
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun isDeviceAdminEnabled(context: Context): Boolean {
    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val adminComponent = ComponentName(context, AppSafeDeviceAdminReceiver::class.java)
    return dpm.isAdminActive(adminComponent)
}