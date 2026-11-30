package com.shunyx.os.feature.settings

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shunyx.os.BuildConfig
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.model.DeviceStatus
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberDivider
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.SectionHeader
import com.shunyx.os.ui.components.ShunyxEmblem
import com.shunyx.os.ui.components.StatusIndicator

@Composable
fun AboutScreen(
    device: DeviceStatus,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "ABOUT",
            subtitle = "SHUNYX // CYBER CORE",
            onBackClick = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CyberCard(
                    emphasized = true,
                    borderColor = colors.cyberGreenDim,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ShunyxEmblem(modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "SHUNYX OS",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.cyberGreen
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (CYBER CORE)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "CONTROL YOUR DIGITAL WORLD.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            item {
                SectionHeader(title = "ENVIRONMENT", trailing = "VERIFIED")
            }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    AboutSpecRow("Platform", "Android ${device.androidRelease} (SDK ${device.sdkInt})")
                    CyberDivider(modifier = Modifier.height(1.dp))
                    AboutSpecRow("Device", "${device.manufacturer} ${device.model}".trim())
                    CyberDivider(modifier = Modifier.height(1.dp))
                    AboutSpecRow("Architecture", device.architecture)
                    CyberDivider(modifier = Modifier.height(1.dp))
                    AboutSpecRow("Command Engine", "Controlled Local Parser (No OS Shell)")
                    CyberDivider(modifier = Modifier.height(1.dp))
                    AboutSpecRow("Network Posture", "Zero external uploads / Zero tracking")
                }
            }

            item {
                SectionHeader(title = "PHASE ROADMAP", trailing = "PHASES 1–5")
            }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    RoadmapRow("Phase 1", "Cyber Core, Theme, Telemetry, Terminal", "ACTIVE", true)
                    Spacer(modifier = Modifier.height(8.dp))
                    RoadmapRow("Phase 2", "App Import, Custom Commands & App Lock", "ACTIVE", true)
                    Spacer(modifier = Modifier.height(8.dp))
                    RoadmapRow("Phase 3", "Cyber HUD, Control Center & Notifications", "ACTIVE", true)
                    Spacer(modifier = Modifier.height(8.dp))
                    RoadmapRow("Phase 4", "Security Engine, Recovery & Battery Saver", "ACTIVE", true)
                    Spacer(modifier = Modifier.height(8.dp))
                    RoadmapRow("Phase 5", "QA, Compatibility & Release Handover", "ACTIVE", true)
                }
            }
        }
    }
}

@Composable
private fun AboutSpecRow(label: String, value: String) {
    val colors = ShunyxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
private fun RoadmapRow(
    phase: String,
    summary: String,
    status: String,
    active: Boolean
) {
    val colors = ShunyxTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = phase,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) colors.cyberGreen else colors.textPrimary
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
        StatusIndicator(
            label = status,
            dotColor = if (active) colors.cyberGreen else colors.warning
        )
    }
}
