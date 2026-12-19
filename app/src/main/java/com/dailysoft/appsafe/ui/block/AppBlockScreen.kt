package com.dailysoft.appsafe.ui.block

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.dailysoft.appsafe.R
import com.dailysoft.appsafe.domain.model.AppIdentity
import com.dailysoft.appsafe.domain.model.InstalledAppInfo

enum class BlockFilterMode { ALL, BLOCKED, UNBLOCKED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBlockScreen(
    installedApps: List<InstalledAppInfo>,
    onToggleBlockStatus: (AppIdentity, Boolean) -> Unit,
    onBlockCustomPackage: (String) -> Unit,
    onUnblockPackage: (String) -> Unit,
    onRefreshApps: () -> Unit = {},
    onOpenDrawer: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(BlockFilterMode.ALL) }
    var showAddBlockDialog by remember { mutableStateOf(false) }

    val filteredApps = remember(installedApps, searchQuery, selectedFilter) {
        installedApps.filter { app ->
            val matchesSearch = app.label.contains(searchQuery, ignoreCase = true) ||
                    app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                BlockFilterMode.ALL -> true
                BlockFilterMode.BLOCKED -> app.isBlocked
                BlockFilterMode.UNBLOCKED -> !app.isBlocked
            }
            matchesSearch && matchesFilter
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_block_title)) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Default.Menu, contentDescription = "Open Navigation Menu")
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshApps) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = stringResource(R.string.btn_refresh_app_list))
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddBlockDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.btn_block_custom_package)) },
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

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
                    .padding(vertical = 4.dp)
            )

            // Rounded Filter Tabs (Scrollable - No Square Fill Background)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp)
            ) {
                RoundedBlockFilterTab(
                    selected = selectedFilter == BlockFilterMode.ALL,
                    onClick = { selectedFilter = BlockFilterMode.ALL },
                    label = stringResource(R.string.tab_all),
                    count = installedApps.size
                )
                RoundedBlockFilterTab(
                    selected = selectedFilter == BlockFilterMode.BLOCKED,
                    onClick = { selectedFilter = BlockFilterMode.BLOCKED },
                    label = stringResource(R.string.tab_blocked),
                    count = installedApps.count { it.isBlocked },
                    isErrorTheme = true
                )
                RoundedBlockFilterTab(
                    selected = selectedFilter == BlockFilterMode.UNBLOCKED,
                    onClick = { selectedFilter = BlockFilterMode.UNBLOCKED },
                    label = stringResource(R.string.tab_unblocked),
                    count = installedApps.count { !it.isBlocked }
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
                        text = when (selectedFilter) {
                            BlockFilterMode.BLOCKED -> stringResource(R.string.no_apps_currently_blocked)
                            BlockFilterMode.UNBLOCKED -> stringResource(R.string.all_apps_currently_blocked)
                            BlockFilterMode.ALL -> stringResource(R.string.no_apps_found)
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
                    items(filteredApps, key = { "${it.packageName}_${it.userId}" }) { app ->
                        AppBlockItemRow(
                            app = app,
                            onToggleBlock = { isBlocked -> onToggleBlockStatus(app.identity, isBlocked) }
                        )
                    }
                }
            }
        }
    }

    if (showAddBlockDialog) {
        AddBlockAppDialog(
            onDismiss = { showAddBlockDialog = false },
            onConfirmCustomPackage = { pkg ->
                onBlockCustomPackage(pkg)
                showAddBlockDialog = false
            }
        )
    }
}

@Composable
private fun RoundedBlockFilterTab(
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
private fun AppBlockItemRow(
    app: InstalledAppInfo,
    onToggleBlock: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (app.isBlocked) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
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
            if (app.icon != null) {
                val iconBitmap = remember(app.icon) {
                    app.icon.toBitmap().asImageBitmap()
                }
                Image(
                    bitmap = iconBitmap,
                    contentDescription = app.label,
                    modifier = Modifier.size(48.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = if (app.isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (app.isWorkProfile) {
                        Spacer(modifier = Modifier.width(6.dp))
                        SuggestionChip(
                            onClick = {},
                            label = { Text(stringResource(R.string.badge_work), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(24.dp)
                        )
                    } else if (app.isCloned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        SuggestionChip(
                            onClick = {},
                            label = { Text(stringResource(R.string.badge_clone), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(24.dp)
                        )
                    }
                }
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (app.isBlocked) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.badge_application_blocked),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Block Switch Toggle
            Switch(
                checked = app.isBlocked,
                onCheckedChange = onToggleBlock
            )
        }
    }
}

@Composable
private fun AddBlockAppDialog(
    onDismiss: () -> Unit,
    onConfirmCustomPackage: (String) -> Unit
) {
    var customPackageInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_block_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.custom_package_desc),
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = customPackageInput,
                    onValueChange = { customPackageInput = it },
                    label = { Text(stringResource(R.string.package_name_label)) },
                    placeholder = { Text(stringResource(R.string.package_name_placeholder)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (customPackageInput.isNotEmpty()) {
                            onConfirmCustomPackage(customPackageInput)
                        }
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (customPackageInput.isNotEmpty()) {
                        onConfirmCustomPackage(customPackageInput)
                    }
                },
                enabled = customPackageInput.isNotEmpty()
            ) {
                Text(stringResource(R.string.btn_block_package))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel))
            }
        }
    )
}