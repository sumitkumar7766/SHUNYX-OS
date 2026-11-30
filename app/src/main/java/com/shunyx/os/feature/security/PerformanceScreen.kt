package com.shunyx.os.feature.security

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.core.utilities.SystemFormatters
import com.shunyx.os.domain.model.MatrixPowerMode
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberDivider
import com.shunyx.os.ui.components.CyberProgressBar
import com.shunyx.os.ui.components.CyberStatusBadge
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.SectionHeader

@Composable
fun PerformanceScreen(
    viewModel: SecurityViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val diag = uiState.diagnostics
    val colors = ShunyxTheme.colors

    LaunchedEffect(Unit) {
        viewModel.refreshAudits()
    }

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "SHUNYX // PERFORMANCE ENGINE",
            subtitle = "BATTERY & DIAGNOSTICS",
            onBackClick = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader(title = "MATRIX POWER MODE", trailing = diag.matrixPowerMode.label) }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "Controls visual intensity and frame rate when SHUNYX is visible. All animations pause automatically when backgrounded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MatrixPowerMode.entries.forEach { mode ->
                            val selected = mode == diag.matrixPowerMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) colors.cyberGreenMuted else colors.backgroundSecondary)
                                    .border(1.dp, if (selected) colors.cyberGreen else colors.border, RoundedCornerShape(8.dp))
                                    .clickable { viewModel.setMatrixPowerMode(mode) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.cyberGreen else colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            item { SectionHeader(title = "SHUNYX BATTERY PROFILE") }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SHUNYX Battery Saver Profile", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(
                                text = "Disables Matrix canvas and switches HUD clock to minute ticks. Separate from Android system Battery Saver.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = diag.batterySaverProfileEnabled,
                            onCheckedChange = viewModel::setBatterySaverProfile,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.backgroundPrimary,
                                checkedTrackColor = colors.cyberGreen
                            )
                        )
                    }
                }
            }

            item { SectionHeader(title = "APP MEMORY & DIAGNOSTICS") }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    val pct = SystemFormatters.formatPercent(diag.appHeapUsedBytes, diag.appHeapMaxBytes) ?: 0
                    Text(
                        text = "APP HEAP: ${SystemFormatters.formatBytes(diag.appHeapUsedBytes)} / ${SystemFormatters.formatBytes(diag.appHeapMaxBytes)} ($pct%)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.cyberGreen
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    CyberProgressBar(progress = diag.appHeapUsedBytes.toFloat() / diag.appHeapMaxBytes.toFloat().coerceAtLeast(1f))
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Background Work : ${diag.backgroundWorkStatus}", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Text("Managed Apps    : ${diag.managedAppCount}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    Text("Security Events : ${diag.securityEventCount} / 100 (bounded)", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    Text("Terminal Cap    : 150 entries max", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            }

            uiState.deviceOwnerReport?.let { dpm ->
                item { SectionHeader(title = "DEVICE OWNER FEASIBILITY", trailing = "PHASE 5 EVALUATION") }
                item {
                    CyberCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Device Owner Status", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            CyberStatusBadge(
                                label = if (dpm.isDeviceOwnerActive) "ACTIVE" else "NOT PROVISIONED",
                                color = if (dpm.isDeviceOwnerActive) colors.cyberGreen else colors.warning
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(dpm.summary, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        Spacer(modifier = Modifier.height(8.dp))
                        dpm.limitations.forEach { lim ->
                            Text("• $lim", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}
