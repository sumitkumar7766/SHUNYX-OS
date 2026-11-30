package com.shunyx.os.feature.apps

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.model.AppAlias
import com.shunyx.os.domain.model.BulkImportResult
import com.shunyx.os.domain.model.InstalledAppInfo
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.PackageVisibilityStatus
import com.shunyx.os.ui.components.BlockSystemKeyboard
import com.shunyx.os.ui.components.CommandField
import com.shunyx.os.ui.components.CyberAppIcon
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberConfirmationDialog
import com.shunyx.os.ui.components.CyberDivider
import com.shunyx.os.ui.components.CyberKeyboard
import com.shunyx.os.ui.components.CyberPinGateDialog
import com.shunyx.os.ui.components.CyberPinSetupDialog
import com.shunyx.os.ui.components.CyberStatusBadge
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.rememberCyberHapticAction

@Composable
fun AppsScreen(
    viewModel: AppsViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ShunyxTheme.colors

    LaunchedEffect(Unit) {
        viewModel.refreshDiscovery(force = false)
    }

    val query = uiState.searchQuery.trim()
    val importedSet = remember(uiState.managedApps) {
        uiState.managedApps.map { it.packageName }.toSet()
    }

    val filteredManaged = remember(uiState.managedApps, uiState.selectedTab, query) {
        uiState.managedApps
            .filter { app ->
                when (uiState.selectedTab) {
                    AppsTab.ALL_IMPORTED -> true
                    AppsTab.PROTECTED -> app.isProtected
                    AppsTab.UNPROTECTED -> !app.isProtected
                    AppsTab.DISCOVER -> false
                }
            }
            .filter { app ->
                query.isEmpty() ||
                    app.appName.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true) ||
                    (app.customAlias?.contains(query, ignoreCase = true) == true)
            }
    }

    val filteredDiscovered = remember(uiState.discoveredApps, query) {
        uiState.discoveredApps.filter { app ->
            query.isEmpty() ||
                app.appName.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "SHUNYX OS",
            subtitle = "APPLICATION CONTROL CENTER",
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.openAliasManager() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Manage aliases",
                            tint = colors.cyberGreen
                        )
                    }
                    IconButton(
                        onClick = { viewModel.refreshDiscovery(force = true) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh installed apps",
                            tint = colors.cyberGreen
                        )
                    }
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatsHeaderRow(uiState = uiState)

            uiState.bannerMessage?.let { msg ->
                CyberCard(
                    borderColor = colors.cyberGreenDim,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.cyberGreen,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = viewModel::dismissBanner,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss notice",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            CommandField(
                value = uiState.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = "Search by name or package...",
                fieldDescription = "Search applications",
                leadingContent = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = colors.cyberGreen
                    )
                },
                trailingContent = if (uiState.searchQuery.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { viewModel.onSearchQueryChange("") },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search",
                                tint = colors.textSecondary
                            )
                        }
                    }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth()
            )

            TabSelectorRow(
                selectedTab = uiState.selectedTab,
                onSelect = viewModel::onSelectTab
            )

            if (uiState.selectedTab == AppsTab.DISCOVER) {
                DiscoverControlsRow(
                    showSystemApps = uiState.showSystemApps,
                    onToggleSystemApps = viewModel::toggleShowSystemApps,
                    onBulkImport = viewModel::openBulkImport
                )
            } else if (uiState.managedApps.isNotEmpty()) {
                CyberButton(
                    text = "LOCK ALL APPS (1-TIME PIN + ID)",
                    onClick = viewModel::openLockAllApps,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                if (uiState.selectedTab == AppsTab.DISCOVER) {
                    if (uiState.visibilityStatus == PackageVisibilityStatus.RESTRICTED_OR_EMPTY &&
                        filteredDiscovered.isEmpty()
                    ) {
                        item {
                            EmptyAppsCard(
                                title = "NO EXTERNAL APPS DISCOVERED",
                                message = uiState.discoveryError
                                    ?: "No launchable applications were returned by Android PackageManager.",
                                actionLabel = "REFRESH",
                                onAction = { viewModel.refreshDiscovery(force = true) }
                            )
                        }
                    } else if (filteredDiscovered.isEmpty()) {
                        item {
                            EmptyAppsCard(
                                title = "NO MATCHING APPS",
                                message = "No installed apps matched \"$query\".",
                                actionLabel = "CLEAR SEARCH",
                                onAction = { viewModel.onSearchQueryChange("") }
                            )
                        }
                    } else {
                        items(filteredDiscovered, key = { it.packageName }) { app ->
                            val isImported = app.packageName in importedSet
                            DiscoveredAppCard(
                                app = app,
                                iconDrawable = viewModel.getAppIcon(app.packageName),
                                isImported = isImported,
                                onImport = { viewModel.openImportFlow(app) }
                            )
                        }
                    }
                } else {
                    if (filteredManaged.isEmpty()) {
                        item {
                            EmptyAppsCard(
                                title = if (query.isNotEmpty()) "NO MATCHING IMPORTED APPS" else "No Apps Imported",
                                message = if (query.isNotEmpty()) {
                                    "No imported apps matched \"$query\"."
                                } else {
                                    "Discover installed apps or run 'import <app>' / 'import all apps' in Terminal."
                                },
                                actionLabel = "DISCOVER APPS",
                                onAction = { viewModel.onSelectTab(AppsTab.DISCOVER) }
                            )
                        }
                    } else {
                        items(filteredManaged, key = { it.packageName }) { app ->
                            ManagedAppCard(
                                app = app,
                                iconDrawable = viewModel.getAppIcon(app.packageName),
                                onLaunch = { viewModel.requestLaunch(app) },
                                onManage = { viewModel.openAppDetails(app) },
                                onToggleLock = {
                                    if (app.isProtected) {
                                        viewModel.requestDisableProtection(app)
                                    } else {
                                        viewModel.requestEnableProtection(app)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsHeaderRow(uiState: AppsUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatPill("IMPORTED", uiState.importedCount.toString(), ShunyxTheme.colors.cyberGreen, Modifier.weight(1f))
        StatPill("LOCKED", uiState.protectedCount.toString(), ShunyxTheme.colors.warning, Modifier.weight(1f))
        StatPill("OPEN", uiState.unprotectedCount.toString(), ShunyxTheme.colors.textPrimary, Modifier.weight(1f))
        StatPill("AVAILABLE", uiState.availableCount.toString(), ShunyxTheme.colors.textSecondary, Modifier.weight(1f))
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
            .padding(vertical = 7.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TabSelectorRow(
    selectedTab: AppsTab,
    onSelect: (AppsTab) -> Unit
) {
    val colors = ShunyxTheme.colors
    val triggerHaptic = rememberCyberHapticAction()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppsTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) colors.cyberGreenMuted else colors.surface)
                    .border(
                        1.dp,
                        if (selected) colors.cyberGreen else colors.border,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable {
                        triggerHaptic()
                        onSelect(tab)
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) colors.cyberGreen else colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun DiscoverControlsRow(
    showSystemApps: Boolean,
    onToggleSystemApps: (Boolean) -> Unit,
    onBulkImport: () -> Unit
) {
    val colors = ShunyxTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "SYSTEM APPS",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Switch(
                checked = showSystemApps,
                onCheckedChange = onToggleSystemApps,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.backgroundPrimary,
                    checkedTrackColor = colors.cyberGreen,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.backgroundSecondary
                )
            )
        }
        CyberButton(
            text = "IMPORT ALL",
            icon = Icons.Outlined.Download,
            onClick = onBulkImport
        )
    }
}

@Composable
private fun ManagedAppCard(
    app: ManagedApp,
    iconDrawable: Drawable?,
    onLaunch: () -> Unit,
    onManage: () -> Unit,
    onToggleLock: () -> Unit
) {
    val colors = ShunyxTheme.colors
    CyberCard(
        onClick = onManage,
        borderColor = if (!app.isInstalled) {
            colors.error.copy(alpha = 0.6f)
        } else if (app.isProtected) {
            colors.cyberGreenDim
        } else {
            colors.border
        },
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CyberAppIcon(
                appName = app.appName,
                iconDrawable = iconDrawable
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!app.isInstalled) {
                        CyberStatusBadge("APP NOT INSTALLED", colors.error)
                    } else if (app.isProtected) {
                        CyberStatusBadge("PROTECTED", colors.cyberGreen)
                    } else {
                        CyberStatusBadge("UNPROTECTED", colors.textSecondary)
                    }
                    app.customAlias?.let { alias ->
                        CyberStatusBadge("ALIAS: $alias", colors.warning)
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = onToggleLock,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = if (app.isProtected) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                    contentDescription = if (app.isProtected) "Unlock ${app.appName}" else "Lock ${app.appName}",
                    tint = if (app.isProtected) colors.cyberGreen else colors.textSecondary
                )
            }
            IconButton(
                onClick = onLaunch,
                enabled = app.isInstalled,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = "Launch ${app.appName}",
                    tint = if (app.isInstalled) colors.cyberGreen else colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun DiscoveredAppCard(
    app: InstalledAppInfo,
    iconDrawable: Drawable?,
    isImported: Boolean,
    onImport: () -> Unit
) {
    val colors = ShunyxTheme.colors
    CyberCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CyberAppIcon(
                appName = app.appName,
                iconDrawable = iconDrawable
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CyberStatusBadge(
                        label = if (isImported) "IMPORTED" else "NOT IMPORTED",
                        color = if (isImported) colors.cyberGreen else colors.textSecondary
                    )
                    if (app.isSystemApp) {
                        CyberStatusBadge("SYSTEM", colors.warning)
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (!isImported) {
                CyberButton(
                    text = "IMPORT",
                    onClick = onImport
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Already imported",
                    tint = colors.cyberGreenDim,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyAppsCard(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = ShunyxTheme.colors
    CyberCard(
        emphasized = true,
        borderColor = colors.cyberGreenDim,
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.Widgets,
                contentDescription = title,
                tint = colors.cyberGreen,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            CyberButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun AppsModalHost(
    uiState: AppsUiState,
    viewModel: AppsViewModel
) {
    val colors = ShunyxTheme.colors
    when (val modal = uiState.modalState) {
        AppsModalState.None -> Unit

        is AppsModalState.ImportPrompt -> {
            Dialog(onDismissRequest = viewModel::dismissModal) {
                CyberCard(
                    emphasized = true,
                    borderColor = colors.cyberGreen,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Text("IMPORT APPLICATION", style = MaterialTheme.typography.titleLarge, color = colors.cyberGreen)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CyberAppIcon(modal.app.appName, viewModel.getAppIcon(modal.app.packageName))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(modal.app.appName, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(modal.app.packageName, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Protect this application with an individual SHUNYX PIN?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    CyberButton(
                        text = "IMPORT WITH PIN PROTECTION",
                        filled = true,
                        onClick = { viewModel.requestProtectedImport(modal.app) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CyberButton(
                        text = "IMPORT WITHOUT PIN",
                        onClick = { viewModel.importUnprotected(modal.app) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        is AppsModalState.ImportPinSetup -> {
            CyberPinSetupDialog(
                title = "PROTECT ${modal.app.appName.uppercase()}",
                subtitle = "Assign an individual PIN before launching through SHUNYX.",
                errorMessage = modal.error,
                onConfirmPinSetup = { pin, confirm ->
                    viewModel.confirmProtectedImport(modal.app, pin, confirm)
                },
                onDismiss = viewModel::dismissModal
            )
        }

        is AppsModalState.SetupMasterPin -> {
            CyberPinSetupDialog(
                title = "MASTER SECURITY PIN",
                subtitle = "Required before enabling app protection or modifying protected apps.",
                errorMessage = modal.error,
                onConfirmPinSetup = { pin, confirm ->
                    viewModel.confirmMasterPinSetup(pin, confirm, modal.pendingAction)
                },
                onDismiss = viewModel::dismissModal
            )
        }

        is AppsModalState.BulkImportConfirm -> {
            Dialog(onDismissRequest = viewModel::dismissModal) {
                CyberCard(
                    emphasized = true,
                    borderColor = colors.cyberGreen,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Text("IMPORT ALL APPS", style = MaterialTheme.typography.titleLarge, color = colors.cyberGreen)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Eligible unimported apps detected: ${modal.eligibleCount}\n\n" +
                            "For security, bulk import never assigns one shared PIN to all apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    CyberButton(
                        text = "IMPORT & CONFIGURE SECURITY",
                        filled = true,
                        onClick = { viewModel.executeBulkImport(openSecurityAfter = true) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CyberButton(
                        text = "IMPORT WITHOUT PROTECTION",
                        onClick = { viewModel.executeBulkImport(openSecurityAfter = false) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CyberButton(
                        text = "CANCEL",
                        onClick = viewModel::dismissModal,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        is AppsModalState.BulkImportSummary -> {
            BulkImportSummaryDialog(
                result = modal.result,
                onDismiss = viewModel::dismissModal
            )
        }

        is AppsModalState.AppDetails -> {
            val latest = uiState.managedApps.find { it.packageName == modal.app.packageName } ?: modal.app
            AppDetailsDialog(
                app = latest,
                iconDrawable = viewModel.getAppIcon(latest.packageName),
                onLaunch = { viewModel.requestLaunch(latest) },
                onToggleProtection = {
                    if (latest.isProtected) {
                        viewModel.requestDisableProtection(latest)
                    } else {
                        viewModel.requestEnableProtection(latest)
                    }
                },
                onChangePin = { viewModel.requestChangePin(latest) },
                onManageAlias = { viewModel.openAliasManager(prefillPackageName = latest.packageName) },
                onRemove = { viewModel.requestRemoveApp(latest) },
                onDismiss = viewModel::dismissModal
            )
        }

        is AppsModalState.PinGateForLaunch -> {
            CyberPinGateDialog(
                targetTitle = modal.app.appName,
                authResult = modal.authResult,
                expectedIdentityName = uiState.operatorIdentityName,
                showRecoveryOption = true,
                onSubmitPin = { pin -> viewModel.submitLaunchPin(modal.app, pin) },
                onRecoverWithMaster = { viewModel.startPinRecoveryFromGate(modal.app) },
                onDismiss = viewModel::dismissModal
            )
        }

        is AppsModalState.EnablePinForApp -> {
            CyberPinSetupDialog(
                title = "LOCK ${modal.app.appName.uppercase()}",
                subtitle = "Create a unique PIN for ${modal.app.appName}.",
                errorMessage = modal.error,
                onConfirmPinSetup = { pin, confirm ->
                    viewModel.confirmEnableProtection(modal.app, pin, confirm)
                },
                onDismiss = viewModel::dismissModal
            )
        }

        is AppsModalState.ChangePinForApp -> {
            if (!modal.masterVerified) {
                CyberPinGateDialog(
                    targetTitle = "MASTER AUTH",
                    subtitle = "MASTER PIN REQUIRED TO CHANGE ${modal.app.appName.uppercase()} PIN",
                    authResult = modal.authResult,
                    onSubmitPin = { masterPin ->
                        viewModel.verifyMasterForChangePin(modal.app, masterPin)
                    },
                    onDismiss = viewModel::dismissModal
                )
            } else {
                CyberPinSetupDialog(
                    title = "NEW PIN: ${modal.app.appName.uppercase()}",
                    subtitle = "Enter and confirm the new security PIN.",
                    errorMessage = modal.setupError,
                    onConfirmPinSetup = { pin, confirm ->
                        viewModel.confirmChangePin(modal.app, pin, confirm)
                    },
                    onDismiss = viewModel::dismissModal
                )
            }
        }

        is AppsModalState.MasterAuthForAction -> {
            CyberPinGateDialog(
                targetTitle = modal.title,
                subtitle = "MASTER SECURITY PIN REQUIRED",
                authResult = modal.authResult,
                onSubmitPin = { masterPin ->
                    viewModel.submitMasterPinForAction(modal.app, modal.actionType, masterPin)
                },
                onDismiss = viewModel::dismissModal
            )
        }

        is AppsModalState.RemoveUnprotectedConfirm -> {
            CyberConfirmationDialog(
                title = "REMOVE ${modal.app.appName.uppercase()}",
                message = "Remove ${modal.app.appName} from SHUNYX managed apps? The Android app will NOT be uninstalled.",
                confirmLabel = "REMOVE",
                accentColor = colors.warning,
                onConfirm = { viewModel.confirmRemoveUnprotected(modal.app) },
                onDismiss = viewModel::dismissModal
            )
        }

        is AppsModalState.AliasManager -> {
            AliasManagerDialog(
                managedApps = uiState.managedApps,
                aliases = uiState.aliases,
                prefillPackage = modal.prefillPackageName,
                prefillAlias = modal.prefillAlias,
                errorMessage = modal.error,
                onCreateAlias = viewModel::createAlias,
                onDeleteAlias = viewModel::deleteAlias,
                onDismiss = viewModel::dismissModal
            )
        }

        is AppsModalState.LockAllApps -> {
            LockAllAppsDialog(
                initialIdentityName = modal.initialIdentityName,
                errorMessage = modal.error,
                onConfirm = { identity, pin, confirmPin ->
                    viewModel.confirmLockAllApps(identity, pin, confirmPin)
                },
                onDismiss = viewModel::dismissModal
            )
        }
    }
}

@Composable
private fun LockAllAppsDialog(
    initialIdentityName: String,
    errorMessage: String?,
    onConfirm: (identityName: String, pin: String, confirmPin: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShunyxTheme.colors
    val typography = MaterialTheme.typography
    var identityName by remember(initialIdentityName) { mutableStateOf(initialIdentityName) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var activeField by remember { mutableIntStateOf(0) }

    Dialog(onDismissRequest = onDismiss) {
        BlockSystemKeyboard {
        CyberCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = colors.cyberGreen
        ) {
            Text(
                text = "LOCK ALL APPS",
                style = typography.titleMedium,
                color = colors.cyberGreen
            )
            Text(
                text = "Set one Identity Proof name and one PIN for all imported apps.",
                style = typography.bodySmall,
                color = colors.textSecondary
            )
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedContainerColor = colors.backgroundPrimary,
                unfocusedContainerColor = colors.backgroundPrimary,
                focusedBorderColor = colors.cyberGreen,
                unfocusedBorderColor = colors.border,
                focusedLabelColor = colors.cyberGreen,
                unfocusedLabelColor = colors.textSecondary,
                cursorColor = colors.cyberGreen
            )
            OutlinedTextField(
                value = identityName,
                onValueChange = { identityName = it },
                label = { Text("Identity Proof (Your Name)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeField = 0 }
            )
            OutlinedTextField(
                value = pin,
                onValueChange = { next ->
                    if (next.all { it.isDigit() } && next.length <= 8) {
                        pin = next
                    }
                },
                label = { Text("Enter PIN (4-8 digits)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeField = 1 }
            )
            OutlinedTextField(
                value = confirmPin,
                onValueChange = { next ->
                    if (next.all { it.isDigit() } && next.length <= 8) {
                        confirmPin = next
                    }
                },
                label = { Text("Confirm PIN") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) activeField = 2 }
            )
            CyberKeyboard(
                onCharacter = { ch ->
                    when (activeField) {
                        0 -> identityName += ch
                        1 -> if (ch.all { it.isDigit() } && pin.length < 8) pin += ch
                        2 -> if (ch.all { it.isDigit() } && confirmPin.length < 8) confirmPin += ch
                    }
                },
                onBackspace = {
                    when (activeField) {
                        0 -> if (identityName.isNotEmpty()) identityName = identityName.dropLast(1)
                        1 -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                        2 -> if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                    }
                },
                onEnter = {
                    if (activeField < 2) {
                        activeField++
                    } else {
                        onConfirm(identityName, pin, confirmPin)
                    }
                }
            )
            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = typography.bodySmall,
                    color = colors.error
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CyberButton(
                    text = "CANCEL",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                CyberButton(
                    text = "LOCK ALL",
                    onClick = { onConfirm(identityName, pin, confirmPin) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        }
    }
}

@Composable
private fun BulkImportSummaryDialog(
    result: BulkImportResult,
    onDismiss: () -> Unit
) {
    val colors = ShunyxTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        CyberCard(
            emphasized = true,
            borderColor = colors.cyberGreen,
            contentPadding = PaddingValues(18.dp)
        ) {
            Text("BULK IMPORT RESULT", style = MaterialTheme.typography.titleLarge, color = colors.cyberGreen)
            Spacer(modifier = Modifier.height(10.dp))
            Text("Total detected   : ${result.totalDetected}", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            Text("Imported         : ${result.importedCount}", style = MaterialTheme.typography.bodyMedium, color = colors.cyberGreen)
            Text("Already imported : ${result.alreadyImportedCount}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Text("Skipped          : ${result.skippedCount}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Text(
                "Failed           : ${result.failedCount}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (result.failedCount > 0) colors.error else colors.textSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))
            CyberButton(
                text = "DONE",
                filled = true,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AppDetailsDialog(
    app: ManagedApp,
    iconDrawable: Drawable?,
    onLaunch: () -> Unit,
    onToggleProtection: () -> Unit,
    onChangePin: () -> Unit,
    onManageAlias: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShunyxTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        CyberCard(
            emphasized = true,
            borderColor = colors.cyberGreenDim,
            contentPadding = PaddingValues(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CyberAppIcon(app.appName, iconDrawable, size = 48.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.appName, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            CyberDivider()
            Spacer(modifier = Modifier.height(10.dp))

            Text("Import Status  : IMPORTED", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            Text("Security       : ${if (app.isProtected) "PIN PROTECTED" else "UNPROTECTED"}", style = MaterialTheme.typography.bodyMedium, color = if (app.isProtected) colors.cyberGreen else colors.textSecondary)
            Text("PIN Status     : ${if (app.isProtected) "CONFIGURED (HASHED)" else "NOT SET"}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Text("Custom Alias   : ${app.customAlias ?: "NONE"}", style = MaterialTheme.typography.bodyMedium, color = colors.warning)
            if (!app.isInstalled) {
                Text("Device State   : APP NOT INSTALLED", style = MaterialTheme.typography.bodyMedium, color = colors.error)
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (app.isInstalled) {
                CyberButton(
                    text = "LAUNCH APP",
                    icon = Icons.Outlined.PlayArrow,
                    filled = true,
                    onClick = onLaunch,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            CyberButton(
                text = if (app.isProtected) "DISABLE PROTECTION" else "ENABLE PROTECTION",
                icon = if (app.isProtected) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                onClick = onToggleProtection,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (app.isProtected) {
                CyberButton(
                    text = "CHANGE PIN",
                    onClick = onChangePin,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            CyberButton(
                text = "MANAGE ALIAS",
                onClick = onManageAlias,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            CyberButton(
                text = "REMOVE FROM SHUNYX",
                icon = Icons.Outlined.Delete,
                accentColor = colors.error,
                onClick = onRemove,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AliasManagerDialog(
    managedApps: List<ManagedApp>,
    aliases: List<AppAlias>,
    prefillPackage: String?,
    prefillAlias: String,
    errorMessage: String?,
    onCreateAlias: (alias: String, packageName: String) -> Unit,
    onDeleteAlias: (alias: String, packageName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShunyxTheme.colors
    var aliasInput by remember(prefillAlias) { mutableStateOf(prefillAlias) }
    var selectedPkg by remember(prefillPackage, managedApps) {
        mutableStateOf(prefillPackage ?: managedApps.firstOrNull()?.packageName.orEmpty())
    }
    val selectedAppName = managedApps.firstOrNull { it.packageName == selectedPkg }?.appName ?: "Select app"

    Dialog(onDismissRequest = onDismiss) {
        CyberCard(
            emphasized = true,
            borderColor = colors.cyberGreenDim,
            contentPadding = PaddingValues(18.dp)
        ) {
            Text("COMMAND ALIASES", style = MaterialTheme.typography.titleLarge, color = colors.cyberGreen)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Create custom shortcuts (e.g. 'wa' -> launch WhatsApp).",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (managedApps.isEmpty()) {
                Text(
                    text = "Import at least one app before creating aliases.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.warning
                )
            } else {
                Text("TARGET APP:", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    managedApps.forEach { app ->
                        val active = app.packageName == selectedPkg
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) colors.cyberGreenMuted else colors.backgroundSecondary)
                                .border(
                                    1.dp,
                                    if (active) colors.cyberGreen else colors.border,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedPkg = app.packageName }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) colors.cyberGreen else colors.textSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                CommandField(
                    value = aliasInput,
                    onValueChange = { aliasInput = it },
                    placeholder = "Alias (e.g. wa, insta)",
                    fieldDescription = "Custom alias input",
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Preview: '${aliasInput.trim().lowercase().ifEmpty { "alias" }}' -> launch $selectedAppName",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.cyberGreen
                )

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.error
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                CyberButton(
                    text = "SAVE ALIAS",
                    filled = true,
                    onClick = { onCreateAlias(aliasInput, selectedPkg) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (aliases.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                CyberDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Text("ACTIVE ALIASES", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                aliases.take(6).forEach { item ->
                    val targetName = managedApps.firstOrNull { it.packageName == item.packageName }?.appName ?: item.packageName
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${item.alias} -> $targetName",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { onDeleteAlias(item.alias, item.packageName) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete alias ${item.alias}",
                                tint = colors.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            CyberButton(
                text = "CLOSE",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
