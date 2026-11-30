package com.shunyx.os.feature.system

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.core.utilities.SystemFormatters
import com.shunyx.os.feature.hud.CyberHudViewModel
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberDivider
import com.shunyx.os.ui.components.CyberProgressBar
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.SectionHeader
import java.util.Locale

@Composable
fun SystemStatusScreen(
    viewModel: CyberHudViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val status = uiState.status
    val d = status.device
    val b = status.battery
    val n = status.network
    val s = status.storage
    val m = status.memory

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "SYSTEM STATUS",
            subtitle = "DETAILED TELEMETRY",
            onBackClick = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader(title = "DEVICE") }
            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    SpecRow("Manufacturer", d.manufacturer)
                    CyberDivider()
                    SpecRow("Model", d.model)
                    CyberDivider()
                    SpecRow("Android", "${d.androidRelease} (SDK ${d.sdkInt})")
                    CyberDivider()
                    SpecRow("Architecture", d.architecture)
                    CyberDivider()
                    val res = if (d.screenWidthPx > 0) "${d.screenWidthPx} x ${d.screenHeightPx} (${d.densityDpi} dpi)" else "UNAVAILABLE"
                    SpecRow("Display", res)
                    CyberDivider()
                    SpecRow("Uptime", SystemFormatters.formatUptime(d.uptimeMillis))
                }
            }

            item { SectionHeader(title = "BATTERY") }
            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    SpecRow("Level", b.levelPercent?.let { "$it%" } ?: "UNAVAILABLE")
                    CyberDivider()
                    SpecRow("Charging", "${b.chargeState.label} (${b.plugType.label})")
                    CyberDivider()
                    SpecRow("Temperature", b.temperatureCelsius?.let { String.format(Locale.ENGLISH, "%.1f°C", it) } ?: "UNAVAILABLE")
                    CyberDivider()
                    SpecRow("Voltage", b.voltageMillivolts?.let { "${it} mV" } ?: "UNAVAILABLE")
                }
            }

            item { SectionHeader(title = "NETWORK") }
            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    SpecRow("Connection", n.connectivityState.label)
                    CyberDivider()
                    SpecRow("Transport", n.transportType.label)
                    CyberDivider()
                    SpecRow("Local IP", n.ipDisplayLabel)
                    CyberDivider()
                    SpecRow("Wi-Fi", n.wifiStatus.label)
                    CyberDivider()
                    SpecRow("VPN", if (n.isVpnActive) "ACTIVE" else "INACTIVE")
                }
            }

            item { SectionHeader(title = "STORAGE") }
            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    val free = if (s.totalBytes != null && s.usedBytes != null) (s.totalBytes - s.usedBytes).coerceAtLeast(0L) else null
                    SpecRow("Total", SystemFormatters.formatBytes(s.totalBytes))
                    CyberDivider()
                    SpecRow("Used", SystemFormatters.formatBytes(s.usedBytes))
                    CyberDivider()
                    SpecRow("Available", SystemFormatters.formatBytes(free))
                    if (s.isAvailable && s.usedBytes != null && s.totalBytes != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        CyberProgressBar(progress = s.usedBytes.toFloat() / s.totalBytes.toFloat().coerceAtLeast(1f))
                    }
                }
            }

            item { SectionHeader(title = "MEMORY") }
            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    val avail = if (m.totalBytes != null && m.usedBytes != null) (m.totalBytes - m.usedBytes).coerceAtLeast(0L) else null
                    SpecRow("Total RAM", SystemFormatters.formatBytes(m.totalBytes))
                    CyberDivider()
                    SpecRow("Used RAM", SystemFormatters.formatBytes(m.usedBytes))
                    CyberDivider()
                    SpecRow("Available RAM", SystemFormatters.formatBytes(avail))
                    if (m.isAvailable && m.usedBytes != null && m.totalBytes != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        CyberProgressBar(progress = m.usedBytes.toFloat() / m.totalBytes.toFloat().coerceAtLeast(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    val colors = ShunyxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, modifier = Modifier.weight(0.42f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, modifier = Modifier.weight(0.58f))
    }
}
