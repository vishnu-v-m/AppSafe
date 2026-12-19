package com.dailysoft.appsafe.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.dailysoft.appsafe.R
import com.dailysoft.appsafe.domain.model.AppIdentity
import com.dailysoft.appsafe.domain.model.InstalledAppInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    installedApps: List<InstalledAppInfo>,
    isMasterLockedOut: Boolean = false,
    onToggleLock: (AppIdentity, Boolean) -> Unit,
    onSetCustomPin: (AppIdentity, String?, String?) -> Unit,
    onResetLockout: (AppIdentity) -> Unit,
    onResetMasterLockout: () -> Unit = {},
    onRefreshApps: () -> Unit = {},
    onOpenDrawer: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(FilterMode.ALL) }
    var selectedAppForCustomPin by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val filteredApps = remember(installedApps, searchQuery, selectedFilter) {
        installedApps.filter { app ->
            val matchesSearch = app.label.contains(searchQuery, ignoreCase = true) ||
                    app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                FilterMode.ALL -> true
                FilterMode.LOCKED -> app.isLocked
                FilterMode.UNLOCKED -> !app.isLocked
                FilterMode.LOCKED_OUT -> app.isLockoutActive
            }
            matchesSearch && matchesFilter
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.dashboard_title)) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(imageVector = Icons.Default.Menu, contentDescription = "Open Navigation Menu")
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshApps) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = stringResource(R.string.btn_refresh_app_list))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Master Lockout Warning Banner
            if (isMasterLockedOut) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.dashboard_master_lockout_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = stringResource(R.string.dashboard_master_lockout_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                        Button(
                            onClick = onResetMasterLockout,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text(stringResource(R.string.btn_unlock))
                        }
                    }
                }
            }

            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )

            // Rounded Filter Tabs (Scrollable - No Square Fill Background)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp)
            ) {
                RoundedFilterTab(
                    selected = selectedFilter == FilterMode.ALL,
                    onClick = { selectedFilter = FilterMode.ALL },
                    label = stringResource(R.string.tab_all),
                    count = installedApps.size
                )
                RoundedFilterTab(
                    selected = selectedFilter == FilterMode.LOCKED,
                    onClick = { selectedFilter = FilterMode.LOCKED },
                    label = stringResource(R.string.tab_locked),
                    count = installedApps.count { it.isLocked }
                )
                RoundedFilterTab(
                    selected = selectedFilter == FilterMode.UNLOCKED,
                    onClick = { selectedFilter = FilterMode.UNLOCKED },
                    label = stringResource(R.string.tab_unlocked),
                    count = installedApps.count { !it.isLocked }
                )
                val lockedOutCount = installedApps.count { it.isLockoutActive }
                RoundedFilterTab(
                    selected = selectedFilter == FilterMode.LOCKED_OUT,
                    onClick = { selectedFilter = FilterMode.LOCKED_OUT },
                    label = stringResource(R.string.tab_locked_out),
                    count = lockedOutCount,
                    isErrorTheme = lockedOutCount > 0
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // App List
            if (filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selectedFilter == FilterMode.LOCKED_OUT) {
                            stringResource(R.string.no_apps_locked_out)
                        } else {
                            stringResource(R.string.no_apps_found)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredApps, key = { "${it.packageName}_${it.userId}" }) { appInfo ->
                        AppItemRow(
                            appInfo = appInfo,
                            onToggleLock = { isLocked -> onToggleLock(appInfo.identity, isLocked) },
                            onConfigureCustomPin = { selectedAppForCustomPin = appInfo },
                            onResetLockout = { onResetLockout(appInfo.identity) }
                        )
                    }
                }
            }
        }
    }

    // Custom PIN Configuration Dialog
    if (selectedAppForCustomPin != null) {
        CustomPinDialog(
            appInfo = selectedAppForCustomPin!!,
            onDismiss = { selectedAppForCustomPin = null },
            onSaveCustomPin = { pin, hint ->
                onSetCustomPin(selectedAppForCustomPin!!.identity, pin, hint)
                selectedAppForCustomPin = null
            }
        )
    }
}

enum class FilterMode { ALL, LOCKED, UNLOCKED, LOCKED_OUT }

@Composable
fun RoundedFilterTab(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    isErrorTheme: Boolean = false
) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) {
            if (isErrorTheme) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        contentColor = if (selected) {
            if (isErrorTheme) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = if (!selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        } else null,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
            if (count != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = if (selected) {
                        if (isErrorTheme) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (selected) {
                        if (isErrorTheme) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AppItemRow(
    appInfo: InstalledAppInfo,
    onToggleLock: (Boolean) -> Unit,
    onConfigureCustomPin: () -> Unit,
    onResetLockout: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (appInfo.isLockoutActive) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // App Icon
            if (appInfo.icon != null) {
                val iconBitmap = remember(appInfo.icon) {
                    appInfo.icon.toBitmap().asImageBitmap()
                }
                Image(
                    bitmap = iconBitmap,
                    contentDescription = appInfo.label,
                    modifier = Modifier.size(48.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // App Label & Package Subtitle
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = appInfo.label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (appInfo.isWorkProfile) {
                        Spacer(modifier = Modifier.width(6.dp))
                        SuggestionChip(
                            onClick = {},
                            label = { Text(stringResource(R.string.badge_work), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(24.dp)
                        )
                    } else if (appInfo.isCloned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        SuggestionChip(
                            onClick = {},
                            label = { Text(stringResource(R.string.badge_clone), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(24.dp)
                        )
                    }
                }
                Text(
                    text = appInfo.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (appInfo.isLockoutActive) {
                    val remainingMins = (appInfo.remainingLockoutMillis / 60000L).coerceAtLeast(1L)
                    Text(
                        text = stringResource(R.string.lockout_active_mins, remainingMins),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    if (appInfo.hasCustomPin) {
                        Text(
                            text = stringResource(R.string.dedicated_pin_configured),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (!appInfo.passwordHint.isNullOrEmpty()) {
                        Text(
                            text = stringResource(R.string.hint_prefix, appInfo.passwordHint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Quick Action: Reset Lockout Button (if app is locked out)
            if (appInfo.isLockoutActive) {
                Button(
                    onClick = onResetLockout,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = stringResource(R.string.btn_unlock),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.btn_unlock), style = MaterialTheme.typography.labelMedium)
                }
            }

            // Custom PIN Config Button
            if (appInfo.isLocked && !appInfo.isLockoutActive) {
                IconButton(onClick = onConfigureCustomPin) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = stringResource(R.string.custom_pin_label),
                        tint = if (appInfo.hasCustomPin || !appInfo.passwordHint.isNullOrEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Lock Toggle Switch
            Switch(
                checked = appInfo.isLocked,
                onCheckedChange = onToggleLock
            )
        }
    }
}

@Composable
private fun CustomPinDialog(
    appInfo: InstalledAppInfo,
    onDismiss: () -> Unit,
    onSaveCustomPin: (String?, String?) -> Unit
) {
    var pinText by remember { mutableStateOf("") }
    var hintText by remember { mutableStateOf(appInfo.passwordHint ?: "") }
    var pinVisible by remember { mutableStateOf(false) }

    val submit = {
        onSaveCustomPin(pinText.ifEmpty { null }, hintText.ifEmpty { null })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_pin_dialog_title, appInfo.label)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.custom_pin_dialog_desc, appInfo.label),
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = pinText,
                    onValueChange = { pinText = it },
                    label = { Text(stringResource(R.string.custom_pin_label)) },
                    visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
                    trailingIcon = {
                        IconButton(onClick = { pinVisible = !pinVisible }) {
                            Icon(
                                imageVector = if (pinVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (pinVisible) stringResource(R.string.content_desc_hide_pin) else stringResource(R.string.content_desc_show_pin)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hintText,
                    onValueChange = { hintText = it },
                    label = { Text(stringResource(R.string.password_hint_label)) },
                    placeholder = { Text(stringResource(R.string.password_hint_placeholder)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = submit) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onSaveCustomPin(null, null) }
            ) {
                Text(stringResource(R.string.btn_clear_pin_hint))
            }
        }
    )
}