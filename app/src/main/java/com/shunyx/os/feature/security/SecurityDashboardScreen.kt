package com.shunyx.os.feature.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.core.utilities.SystemFormatters
import com.shunyx.os.domain.model.SecurityEventSeverity
import com.shunyx.os.domain.model.VaultIntegrityStatus
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberDivider
import com.shunyx.os.ui.components.CyberPinGateDialog
import com.shunyx.os.ui.components.CyberStatusBadge
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.SectionHeader
import com.shunyx.os.ui.components.StatusIndicator
import java.time.Instant
import java.time.ZoneId

@Composable
fun SecurityDashboardScreen(
    viewModel: SecurityViewModel,
    onBack: () -> Unit,
    onOpenRecovery: () -> Unit,
    onOpenPerformance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ShunyxTheme.colors

    LaunchedEffect(Unit) {
        viewModel.refreshAudits()
    }

    val protectedCount = uiState.managedApps.count { it.isProtected }
    val unprotectedCount = uiState.managedApps.count { !it.isProtected }
    val policy = uiState.settings.protectionPolicy

    val (shieldLabel, shieldColor) = when {
        !uiState.integrity.isHealthy -> uiState.integrity.status.label to colors.error
        uiState.settings.masterPinConfigured && protectedCount > 0 -> "PROTECTION ACTIVE" to colors.cyberGreen
        uiState.settings.masterPinConfigured -> "SECURE (NO APPS LOCKED)" to colors.cyberGreen
        else -> "MASTER PIN NOT SET" to colors.warning
    }

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "SHUNYX // SECURITY ENGINE",
            subtitle = "SECURITY OVERVIEW",
            onBackClick = onBack,
            trailingContent = {
                IconButton(onClick = viewModel::refreshAudits, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Re-run security audit", tint = colors.cyberGreen)
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            uiState.statusMessage?.let { msg ->
                item {
                    CyberCard(
                        onClick = viewModel::dismissMessage,
                        borderColor = colors.cyberGreenDim,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Text(msg, style = MaterialTheme.typography.labelMedium, color = colors.cyberGreen)
                    }
                }
            }

            item {
                CyberCard(
                    emphasized = true,
                    borderColor = shieldColor.copy(alpha = 0.7f),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Shield, contentDescription = "Security Shield", tint = shieldColor, modifier = Modifier.size(34.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(shieldLabel, style = MaterialTheme.typography.titleLarge, color = shieldColor)
                                Text(
                                    text = "Master PIN: ${if (uiState.settings.masterPinConfigured) "CONFIGURED" else "NOT SET"} • Protected: $protectedCount • Open: $unprotectedCount",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        StatusIndicator(
                            label = if (uiState.integrity.isHealthy) "INTEGRITY OK" else "ISSUE",
                            dotColor = shieldColor
                        )
                    }

                    if (!uiState.integrity.isHealthy) {
                        Spacer(modifier = Modifier.height(10.dp))
                        CyberDivider()
                        Spacer(modifier = Modifier.height(8.dp))
                        uiState.integrity.issues.forEach { issue ->
                            Text("• ${issue.code}: ${issue.message}", style = MaterialTheme.typography.bodyMedium, color = colors.error)
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CyberButton(
                        text = "RECOVERY",
                        icon = Icons.Outlined.HealthAndSafety,
                        accentColor = colors.warning,
                        onClick = onOpenRecovery,
                        modifier = Modifier.weight(1f)
                    )
                    CyberButton(
                        text = "PERFORMANCE",
                        icon = Icons.Outlined.BatterySaver,
                        onClick = onOpenPerformance,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item { SectionHeader(title = "PROTECTION POLICY", trailing = "LEVELS 0–3") }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    PolicyToggleRow(
                        title = "Lock Session on Background",
                        subtitle = "Invalidates Master session when SHUNYX is backgrounded",
                        checked = policy.lockOnBackground,
                        onCheckedChange = { viewModel.updateProtectionPolicy(policy.copy(lockOnBackground = it)) }
                    )
                    CyberDivider(modifier = Modifier.padding(vertical = 8.dp))
                    PolicyToggleRow(
                        title = "Require Fresh Master Auth",
                        subtitle = "Level 3 critical actions ignore cached sessions",
                        checked = policy.requireFreshAuthForCriticalActions,
                        onCheckedChange = { viewModel.updateProtectionPolicy(policy.copy(requireFreshAuthForCriticalActions = it)) }
                    )
                    CyberDivider(modifier = Modifier.padding(vertical = 8.dp))
                    PolicyToggleRow(
                        title = "Security Event Logging",
                        subtitle = "Records sanitized auth & policy events locally (no PINs)",
                        checked = policy.securityEventLoggingEnabled,
                        onCheckedChange = { viewModel.updateProtectionPolicy(policy.copy(securityEventLoggingEnabled = it)) }
                    )
                }
            }

            item { SectionHeader(title = "APPLICATION SECURITY", trailing = "${uiState.managedApps.size} APPS") }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    if (uiState.managedApps.isEmpty()) {
                        Text("No apps imported yet.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    } else {
                        uiState.managedApps.forEachIndexed { idx, app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.appName, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                CyberStatusBadge(
                                    label = if (app.isProtected) "PROTECTED" else "OPEN",
                                    color = if (app.isProtected) colors.cyberGreen else colors.textSecondary
                                )
                            }
                            if (idx != uiState.managedApps.lastIndex) CyberDivider()
                        }
                    }
                }
            }

            item { SectionHeader(title = "PERMISSION AUDIT", trailing = "${uiState.permissions.size} CHECKED") }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    uiState.permissions.forEachIndexed { idx, perm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(perm.name, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                Text("${perm.feature} — ${perm.riskSummary}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                CyberStatusBadge(
                                    label = if (perm.isGranted) "GRANTED" else if (perm.isRequired) "DENIED" else "OPTIONAL",
                                    color = if (perm.isGranted) colors.cyberGreen else colors.warning
                                )
                                if (!perm.isGranted && perm.settingsTarget != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    CyberButton(
                                        text = "SETTINGS",
                                        onClick = { viewModel.openSettingsTarget(perm.settingsTarget) }
                                    )
                                }
                            }
                        }
                        if (idx != uiState.permissions.lastIndex) CyberDivider()
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(title = "SECURITY EVENTS", trailing = "${uiState.events.size}/100", modifier = Modifier.weight(1f))
                    IconButton(onClick = viewModel::requestClearEvents, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear security events", tint = colors.error)
                    }
                }
            }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    if (uiState.events.isEmpty()) {
                        Text("No security events recorded.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    } else {
                        uiState.events.take(20).forEachIndexed { idx, ev ->
                            val sevColor = when (ev.severity) {
                                SecurityEventSeverity.INFO -> colors.cyberGreen
                                SecurityEventSeverity.WARNING -> colors.warning
                                SecurityEventSeverity.CRITICAL -> colors.error
                            }
                            val time = SystemFormatters.formatClockTime(
                                Instant.ofEpochMilli(ev.timestampMillis).atZone(ZoneId.systemDefault()).toLocalTime(),
                                use24Hour = true,
                                includeSeconds = true
                            )
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${ev.type.label} [${ev.resultLabel}]", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = sevColor)
                                    Text(time, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                                Text(
                                    text = listOfNotNull(ev.packageName, ev.description).joinToString(" • "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                            if (idx != uiState.events.take(20).lastIndex) CyberDivider()
                        }
                    }
                }
            }
        }
    }

    if (uiState.modalState is SecurityModalState.AuthToClearEvents) {
        val modal = uiState.modalState as SecurityModalState.AuthToClearEvents
        CyberPinGateDialog(
            targetTitle = "CLEAR SECURITY LOGS",
            subtitle = "MASTER PIN REQUIRED",
            authResult = modal.authResult,
            onSubmitPin = viewModel::confirmClearEvents,
            onDismiss = viewModel::dismissModal
        )
    }
}

@Composable
private fun PolicyToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ShunyxTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.backgroundPrimary,
                checkedTrackColor = colors.cyberGreen
            )
        )
    }
}
