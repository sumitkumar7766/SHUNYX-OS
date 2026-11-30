package com.shunyx.os.feature.settings

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.BuildConfig
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.model.ClockFormatMode
import com.shunyx.os.domain.model.TerminalFontSize
import com.shunyx.os.ui.components.CommandField
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberConfirmationDialog
import com.shunyx.os.ui.components.CyberDivider
import com.shunyx.os.ui.components.CyberPinGateDialog
import com.shunyx.os.ui.components.CyberPinSetupDialog
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.SectionHeader
import com.shunyx.os.ui.components.StatusIndicator
import com.shunyx.os.ui.components.rememberCyberHapticAction

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAbout: () -> Unit,
    onOpenBulkImport: () -> Unit,
    onOpenAliasManager: () -> Unit,
    onClearTerminalHistory: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSecurityDashboard: () -> Unit,
    onOpenRecoveryCenter: () -> Unit,
    onOpenPerformanceEngine: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val security = uiState.securitySettings
    val colors = ShunyxTheme.colors
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "SETTINGS",
            subtitle = "CYBER CORE // PHASE 02",
            trailingContent = {
                StatusIndicator(
                    label = "PERSISTED",
                    dotColor = colors.cyberGreen
                )
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            uiState.statusMessage?.let { msg ->
                item {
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
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = viewModel::dismissStatusMessage,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Dismiss message",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "DEFAULT LAUNCHER", trailing = "HOME ROLE")
            }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "Set SHUNYX OS as your mobile device's default home launcher.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberButton(
                        text = "SET AS DEFAULT LAUNCHER",
                        onClick = {
                            val opened = runCatching {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val roleManager = context.getSystemService(RoleManager::class.java)
                                    if (roleManager != null &&
                                        roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                                        !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
                                    ) {
                                        context.startActivity(
                                            roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                        true
                                    } else {
                                        false
                                    }
                                } else {
                                    false
                                }
                            }.getOrDefault(false)

                            if (!opened) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_HOME_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                SectionHeader(title = "APP SECURITY", trailing = "KEYSTORE + PBKDF2")
            }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    InfoRow(
                        label = "MASTER SECURITY PIN",
                        value = if (security.masterPinConfigured) "CONFIGURED" else "NOT CONFIGURED"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberButton(
                        text = if (security.masterPinConfigured) "CHANGE MASTER PIN" else "CONFIGURE MASTER PIN",
                        icon = Icons.Outlined.Lock,
                        filled = !security.masterPinConfigured,
                        onClick = viewModel::openMasterPinFlow,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CyberButton(
                            text = "SECURITY ENGINE",
                            onClick = onOpenSecurityDashboard,
                            modifier = Modifier.weight(1f)
                        )
                        CyberButton(
                            text = "RECOVERY",
                            accentColor = colors.warning,
                            onClick = onOpenRecoveryCenter,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    var identityDraft by remember(prefs.operatorIdentityName) {
                        mutableStateOf(prefs.operatorIdentityName)
                    }
                    Text(
                        text = "Operator Identity Name",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "If set, locked apps ask 'What is your name?' before the PIN keypad.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CommandField(
                            value = identityDraft,
                            onValueChange = { identityDraft = it },
                            placeholder = "Enter your name...",
                            fieldDescription = "Operator identity name",
                            modifier = Modifier.weight(1f)
                        )
                        CyberButton(
                            text = "SAVE",
                            onClick = { viewModel.setOperatorIdentityName(identityDraft) }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    InfoRow(
                        label = "LOCKOUT POLICY",
                        value = "${security.policy.maxAttemptsBeforeCooldown} ATTEMPTS -> ${security.policy.baseCooldownSeconds}s..${security.policy.maxCooldownSeconds}s"
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Session Timeout",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SegmentedSelector(
                        options = listOf(30, 120, 300),
                        selectedOption = security.policy.sessionTimeoutSeconds,
                        labelOf = { "${it}s" },
                        onSelect = viewModel::setSessionTimeoutSeconds
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Scope: SHUNYX PIN gates protect launches initiated inside SHUNYX. Standard Android launchers, Recents, or Settings remain governed by Android OS until Phase 4+ device policies.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }

            item {
                SectionHeader(title = "APP MANAGEMENT", trailing = "${uiState.importedCount} IMPORTED")
            }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    InfoRow("IMPORTED APPS", "${uiState.importedCount} (${uiState.protectedCount} PROTECTED)")
                    Spacer(modifier = Modifier.height(6.dp))
                    InfoRow("CUSTOM ALIASES", "${uiState.aliasCount} ACTIVE")
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CyberButton(
                            text = "IMPORT ALL",
                            icon = Icons.Outlined.Download,
                            onClick = onOpenBulkImport,
                            modifier = Modifier.weight(1f)
                        )
                        CyberButton(
                            text = "ALIASES",
                            onClick = onOpenAliasManager,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    CyberButton(
                        text = "CLEAR MANAGED APP LIST",
                        icon = Icons.Outlined.DeleteSweep,
                        accentColor = colors.error,
                        onClick = viewModel::requestClearManagedApps,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                SectionHeader(title = "TERMINAL", trailing = "COMMAND ENGINE")
            }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    SwitchPreferenceRow(
                        title = "Command History",
                        subtitle = "Keep previous command outputs in terminal scrollback",
                        checked = prefs.terminalHistoryEnabled,
                        onCheckedChange = viewModel::setTerminalHistoryEnabled
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(10.dp))
                    SwitchPreferenceRow(
                        title = "Command Suggestions",
                        subtitle = "Show quick command and alias chips above input",
                        checked = prefs.terminalSuggestionsEnabled,
                        onCheckedChange = viewModel::setTerminalSuggestionsEnabled
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberButton(
                        text = "CLEAR TERMINAL HISTORY",
                        onClick = onClearTerminalHistory,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                SectionHeader(title = "GENERAL & MATRIX", trailing = "DATASTORE")
            }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    InfoRow(
                        label = "SHUNYX OS VERSION",
                        value = "v${BuildConfig.VERSION_NAME} • CYBER CORE"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    SwitchPreferenceRow(
                        title = "Matrix Effects",
                        subtitle = "Subtle cyber rain on dark background (auto-pauses in background)",
                        checked = prefs.matrixEnabled,
                        onCheckedChange = viewModel::setMatrixEnabled
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Clock Format",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SegmentedSelector(
                        options = ClockFormatMode.entries,
                        selectedOption = prefs.clockFormatMode,
                        labelOf = { it.label },
                        onSelect = viewModel::setClockFormatMode
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    var identityDraft by remember(prefs.operatorIdentityName) {
                        mutableStateOf(prefs.operatorIdentityName)
                    }
                    Text(
                        text = "Operator Identity Name",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "If set, locked apps ask 'What is your name?' before the PIN keypad.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CommandField(
                            value = identityDraft,
                            onValueChange = { identityDraft = it },
                            placeholder = "Enter your name...",
                            fieldDescription = "Operator identity name",
                            modifier = Modifier.weight(1f)
                        )
                        CyberButton(
                            text = "SAVE",
                            onClick = { viewModel.setOperatorIdentityName(identityDraft) }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    SwitchPreferenceRow(
                        title = "Haptic Feedback",
                        subtitle = "Subtle tactile confirmation on buttons and keypads",
                        checked = prefs.hapticFeedbackEnabled,
                        onCheckedChange = viewModel::setHapticFeedbackEnabled
                    )
                }
            }

            item {
                SectionHeader(title = "INTERFACE", trailing = "THEME & TYPE")
            }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    InfoRow("THEME PROFILE", "CYBER GREEN (#00FF41)")
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Terminal Output Size",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SegmentedSelector(
                        options = TerminalFontSize.entries,
                        selectedOption = prefs.terminalFontSize,
                        labelOf = { it.label },
                        onSelect = viewModel::setTerminalFontSize
                    )
                }
            }

            item {
                SectionHeader(title = "SYSTEM CONTROL & HUD", trailing = "PHASE 3 ACTIVE")
            }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    SwitchPreferenceRow(
                        title = "Immersive Display Mode",
                        subtitle = "Hides Android status/nav bars while in SHUNYX (swipe edge or toggle here to restore)",
                        checked = prefs.immersiveModeEnabled,
                        onCheckedChange = viewModel::setImmersiveModeEnabled
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CyberButton(
                            text = "CONTROL CENTER",
                            icon = Icons.Outlined.Tune,
                            onClick = onOpenControlCenter,
                            modifier = Modifier.weight(1f)
                        )
                        CyberButton(
                            text = "NOTIFICATIONS",
                            onClick = onOpenNotifications,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    CyberButton(
                        text = "PERFORMANCE & BATTERY ENGINE",
                        onClick = onOpenPerformanceEngine,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                CyberCard(
                    onClick = onOpenAbout,
                    borderColor = colors.cyberGreenDim,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = colors.cyberGreen)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("About SHUNYX OS", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text("Build details, security posture & roadmap", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Open About screen", tint = colors.cyberGreen)
                    }
                }
            }
        }
    }

    when (val modal = uiState.modalState) {
        SettingsModalState.None -> Unit
        is SettingsModalState.SetupMasterPin -> {
            CyberPinSetupDialog(
                title = "CONFIGURE MASTER PIN",
                subtitle = "Protects app unlocking, removal, and security configuration.",
                errorMessage = modal.error,
                onConfirmPinSetup = viewModel::confirmSetupMasterPin,
                onDismiss = viewModel::dismissModal
            )
        }
        is SettingsModalState.ChangeMasterPin -> {
            if (!modal.currentVerified) {
                CyberPinGateDialog(
                    targetTitle = "CURRENT MASTER PIN",
                    subtitle = "VERIFY CURRENT MASTER PIN TO CONTINUE",
                    authResult = modal.authResult,
                    onSubmitPin = viewModel::verifyCurrentMasterPin,
                    onDismiss = viewModel::dismissModal
                )
            } else {
                CyberPinSetupDialog(
                    title = "NEW MASTER PIN",
                    subtitle = "Enter and confirm your new Master Security PIN.",
                    errorMessage = modal.setupError,
                    onConfirmPinSetup = { newPin, confirm ->
                        viewModel.confirmNewMasterPin(modal.currentPinTemp, newPin, confirm)
                    },
                    onDismiss = viewModel::dismissModal
                )
            }
        }
        is SettingsModalState.MasterAuthForClearApps -> {
            CyberPinGateDialog(
                targetTitle = "CLEAR MANAGED APPS",
                subtitle = "MASTER PIN REQUIRED",
                authResult = modal.authResult,
                onSubmitPin = viewModel::verifyMasterAndClearManagedApps,
                onDismiss = viewModel::dismissModal
            )
        }
        SettingsModalState.ConfirmClearApps -> {
            CyberConfirmationDialog(
                title = "CLEAR MANAGED APP LIST",
                message = "Remove all imported apps, aliases, and SHUNYX PIN configs? Installed Android apps will NOT be uninstalled.",
                confirmLabel = "CLEAR ALL",
                accentColor = colors.error,
                onConfirm = viewModel::confirmClearManagedApps,
                onDismiss = viewModel::dismissModal
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = ShunyxTheme.colors
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(0.45f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = colors.cyberGreen,
            modifier = Modifier.weight(0.55f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SwitchPreferenceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ShunyxTheme.colors
    val context = LocalContext.current
    val triggerHaptic = rememberCyberHapticAction()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(role = Role.Switch) {
                triggerHaptic()
                onCheckedChange(!checked)
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = { newValue ->
                triggerHaptic()
                onCheckedChange(newValue)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.backgroundPrimary,
                checkedTrackColor = colors.cyberGreen,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.backgroundSecondary,
                uncheckedBorderColor = colors.border
            )
        )
    }
}

@Composable
private fun <T> SegmentedSelector(
    options: List<T>,
    selectedOption: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val colors = ShunyxTheme.colors
    val context = LocalContext.current
    val triggerHaptic = rememberCyberHapticAction()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selectedOption
            val label = labelOf(option)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) colors.cyberGreenMuted else colors.backgroundSecondary)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) colors.cyberGreen else colors.border,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable(role = Role.RadioButton) {
                        triggerHaptic()
                        onSelect(option)
                    }
                    .semantics {
                        this.selected = isSelected
                        contentDescription = label
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) colors.cyberGreen else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
