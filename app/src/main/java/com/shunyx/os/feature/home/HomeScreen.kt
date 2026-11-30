package com.shunyx.os.feature.home

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.core.utilities.SystemFormatters
import com.shunyx.os.domain.model.BatteryChargeState
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.NetworkConnectivityState
import com.shunyx.os.domain.model.SystemStatusSnapshot
import com.shunyx.os.domain.model.WifiStatus
import com.shunyx.os.navigation.Screen
import com.shunyx.os.ui.components.CyberAppIcon
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberDivider
import com.shunyx.os.ui.components.CyberProgressBar
import com.shunyx.os.ui.components.CyberStatusBadge
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.SectionHeader
import com.shunyx.os.ui.components.StatusIndicator
import com.shunyx.os.ui.components.SystemMetricCard
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigate: (String) -> Unit,
    onLaunchApp: (ManagedApp) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ShunyxTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val active = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            isStarted = active
            if (event == Lifecycle.Event.ON_START) {
                viewModel.refreshDynamicMetrics()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    var currentDate by remember { mutableStateOf(LocalDate.now()) }
    val batterySaver = uiState.preferences.batterySaverProfileEnabled

    // Lifecycle-aware clock tick; uses minute intervals in SHUNYX Battery Saver profile.
    LaunchedEffect(isStarted, batterySaver) {
        if (!isStarted) return@LaunchedEffect
        while (isActive) {
            currentTime = LocalTime.now()
            currentDate = LocalDate.now()
            val nowMs = System.currentTimeMillis()
            val delayMs = if (batterySaver) {
                (60_000L - (nowMs % 60_000L)).coerceIn(1_000L, 60_000L)
            } else {
                (1000L - (nowMs % 1000L)).coerceIn(100L, 1000L)
            }
            delay(delayMs)
        }
    }

    val systemIs24Hour = DateFormat.is24HourFormat(context)
    val use24Hour = SystemFormatters.resolveUse24Hour(
        mode = uiState.preferences.clockFormatMode,
        systemIs24Hour = systemIs24Hour
    )
    val formattedHeroTime = SystemFormatters.formatClockTime(
        currentTime,
        use24Hour,
        includeSeconds = !batterySaver
    )
    val formattedHeaderTime = SystemFormatters.formatClockTime(currentTime, use24Hour, includeSeconds = false)
    val formattedDate = SystemFormatters.formatClockDate(currentDate)

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "SHUNYX OS",
            subtitle = "CYBER CORE // v1.0.0",
            showEmblem = true,
            trailingContent = {
                Column(horizontalAlignment = Alignment.End) {
                    StatusIndicator(
                        label = "SYSTEM ONLINE",
                        dotColor = colors.cyberGreen
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$formattedDate • $formattedHeaderTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ClockHeroCard(
                    formattedTime = formattedHeroTime,
                    formattedDate = formattedDate,
                    formatLabel = if (use24Hour) "24H CLOCK" else "12H CLOCK"
                )
            }

            item {
                SectionHeader(
                    title = "SYSTEM STATUS",
                    trailing = if (uiState.status.isLoading) "SYNCING..." else "LIVE TELEMETRY"
                )
            }

            item {
                StatusCardsGrid(status = uiState.status)
            }

            item {
                SectionHeader(
                    title = "SYSTEM TELEMETRY",
                    trailing = "HONEST API READOUT"
                )
            }

            item {
                SystemTelemetryCard(status = uiState.status)
            }

            item {
                SectionHeader(
                    title = "IMPORTED APPS",
                    trailing = "${uiState.managedApps.size} MANAGED"
                )
            }

            item {
                if (uiState.managedApps.isEmpty()) {
                    CyberCard(
                        onClick = { onNavigate(Screen.Apps.route) },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Text(
                            text = "No apps imported into SHUNYX yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap to open Application Control Center or run 'import <app>' in Terminal.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.cyberGreen
                        )
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.managedApps, key = { it.packageName }) { app ->
                            CyberCard(
                                onClick = { onLaunchApp(app) },
                                borderColor = if (!app.isInstalled) {
                                    colors.error.copy(alpha = 0.6f)
                                } else if (app.isProtected) {
                                    colors.cyberGreenDim
                                } else {
                                    colors.border
                                },
                                contentPadding = PaddingValues(12.dp),
                                modifier = Modifier.width(154.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CyberAppIcon(
                                        appName = app.appName,
                                        iconDrawable = viewModel.getAppIcon(app.packageName),
                                        size = 36.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                CyberStatusBadge(
                                    label = when {
                                        !app.isInstalled -> "UNAVAILABLE"
                                        app.isProtected -> "LOCKED"
                                        else -> "OPEN"
                                    },
                                    color = when {
                                        !app.isInstalled -> colors.error
                                        app.isProtected -> colors.cyberGreen
                                        else -> colors.textSecondary
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "QUICK ACCESS",
                    trailing = "CORE MODULES"
                )
            }

            item {
                QuickActionsSection(onNavigate = onNavigate)
            }
        }
    }
}

@Composable
private fun ClockHeroCard(
    formattedTime: String,
    formattedDate: String,
    formatLabel: String
) {
    val colors = ShunyxTheme.colors
    CyberCard(
        emphasized = true,
        borderColor = colors.cyberGreenDim,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SHUNYX // CYBER CORE",
                style = MaterialTheme.typography.labelMedium,
                color = colors.cyberGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatLabel,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = formattedTime,
            style = MaterialTheme.typography.displayLarge,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = formattedDate,
            style = MaterialTheme.typography.titleMedium,
            color = colors.cyberGreen,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))
        CyberDivider()
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "CONTROL YOUR DIGITAL WORLD.",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatusCardsGrid(status: SystemStatusSnapshot) {
    val colors = ShunyxTheme.colors
    val battery = status.battery
    val network = status.network
    val device = status.device

    val batteryValue = if (battery.isAvailable && battery.levelPercent != null) {
        "${battery.levelPercent}%"
    } else {
        "UNAVAILABLE"
    }
    val batteryAccent = when {
        !battery.isAvailable -> colors.warning
        battery.chargeState == BatteryChargeState.CHARGING ||
            battery.chargeState == BatteryChargeState.FULL -> colors.cyberGreen
        (battery.levelPercent ?: 100) <= 20 -> colors.error
        else -> colors.textPrimary
    }
    val batterySub = if (battery.isAvailable) {
        "${battery.chargeState.label} • ${battery.plugType.label}"
    } else {
        battery.statusNote
    }
    val batteryMeta = battery.temperatureCelsius?.let {
        String.format(Locale.ENGLISH, "HEALTH: %s • %.1f°C", battery.health.label, it)
    } ?: if (battery.isAvailable) "HEALTH: ${battery.health.label}" else null

    val networkAccent = when (network.connectivityState) {
        NetworkConnectivityState.ONLINE -> colors.cyberGreen
        NetworkConnectivityState.CONNECTED_UNVALIDATED -> colors.warning
        NetworkConnectivityState.OFFLINE,
        NetworkConnectivityState.PERMISSION_UNAVAILABLE -> colors.error
        NetworkConnectivityState.UNKNOWN -> colors.textSecondary
    }

    val wifiAccent = when (network.wifiStatus) {
        WifiStatus.CONNECTED -> colors.cyberGreen
        WifiStatus.DISCONNECTED -> colors.textSecondary
        WifiStatus.PERMISSION_UNAVAILABLE -> colors.error
        WifiStatus.UNAVAILABLE -> colors.warning
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SystemMetricCard(
                title = "BATTERY",
                primaryValue = batteryValue,
                secondaryValue = batterySub,
                tertiaryValue = batteryMeta,
                icon = if (battery.chargeState == BatteryChargeState.CHARGING) {
                    Icons.Outlined.BatteryChargingFull
                } else {
                    Icons.Outlined.BatteryStd
                },
                accentColor = batteryAccent,
                progress = battery.levelPercent?.let { it / 100f },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            SystemMetricCard(
                title = "NETWORK",
                primaryValue = network.connectivityState.label,
                secondaryValue = network.transportType.label,
                tertiaryValue = network.ipDisplayLabel,
                icon = Icons.Outlined.CellTower,
                accentColor = networkAccent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SystemMetricCard(
                title = "WI-FI",
                primaryValue = network.wifiStatus.label,
                secondaryValue = if (network.wifiStatus == WifiStatus.CONNECTED) {
                    network.ipDisplayLabel
                } else {
                    "NO ACTIVE WI-FI LINK"
                },
                tertiaryValue = "SSID HIDDEN (NO GPS)",
                icon = if (network.wifiStatus == WifiStatus.CONNECTED) {
                    Icons.Outlined.Wifi
                } else {
                    Icons.Outlined.WifiOff
                },
                accentColor = wifiAccent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            SystemMetricCard(
                title = "DEVICE",
                primaryValue = "Android ${device.androidRelease}",
                secondaryValue = "${device.manufacturer} ${device.model}".trim(),
                tertiaryValue = "UP: ${SystemFormatters.formatUptime(device.uptimeMillis)}",
                icon = Icons.Outlined.PhoneAndroid,
                accentColor = colors.cyberGreen,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun SystemTelemetryCard(status: SystemStatusSnapshot) {
    val colors = ShunyxTheme.colors
    val memory = status.memory
    val storage = status.storage
    val cpu = status.cpu

    CyberCard(contentPadding = PaddingValues(14.dp)) {
        // Memory
        val memPercent = SystemFormatters.formatPercent(memory.usedBytes, memory.totalBytes)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Memory,
                    contentDescription = "Memory status",
                    tint = colors.cyberGreen
                )
                Text(
                    text = "MEMORY (RAM)",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (memory.isAvailable && memPercent != null) "$memPercent%" else memory.statusLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (memory.isAvailable) colors.cyberGreen else colors.warning
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (memory.isAvailable && memory.usedBytes != null && memory.totalBytes != null) {
            CyberProgressBar(
                progress = memory.usedBytes.toFloat() / memory.totalBytes.toFloat().coerceAtLeast(1f),
                fillColor = if (memory.isLowMemory) colors.warning else colors.cyberGreen
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${SystemFormatters.formatBytes(memory.usedBytes)} / ${SystemFormatters.formatBytes(memory.totalBytes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        } else {
            Text(
                text = "MEMORY API STATUS: ${memory.statusLabel}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.warning
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        CyberDivider()
        Spacer(modifier = Modifier.height(12.dp))

        // Storage
        val storagePercent = SystemFormatters.formatPercent(storage.usedBytes, storage.totalBytes)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "INTERNAL STORAGE",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (storage.isAvailable && storagePercent != null) "$storagePercent%" else storage.statusLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (storage.isAvailable) colors.cyberGreen else colors.warning
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (storage.isAvailable && storage.usedBytes != null && storage.totalBytes != null) {
            CyberProgressBar(
                progress = storage.usedBytes.toFloat() / storage.totalBytes.toFloat().coerceAtLeast(1f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${SystemFormatters.formatBytes(storage.usedBytes)} / ${SystemFormatters.formatBytes(storage.totalBytes)}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        } else {
            Text(
                text = "STORAGE API STATUS: ${storage.statusLabel}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.warning
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        CyberDivider()
        Spacer(modifier = Modifier.height(12.dp))

        // Honest CPU indicator (never fabricated!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CPU TELEMETRY",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary
            )
            Text(
                text = cpu.architecture,
                style = MaterialTheme.typography.labelSmall,
                color = colors.cyberGreen
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = cpu.telemetryStatus,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun QuickActionsSection(onNavigate: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CyberButton(
                text = "CYBER HUD",
                icon = Icons.Outlined.MonitorHeart,
                filled = true,
                onClick = { onNavigate(Screen.CyberHud.route) },
                modifier = Modifier.weight(1f)
            )
            CyberButton(
                text = "CONTROLS",
                icon = Icons.Outlined.Tune,
                onClick = { onNavigate(Screen.ControlCenter.route) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CyberButton(
                text = "TERMINAL",
                icon = Icons.Outlined.Terminal,
                onClick = { onNavigate(Screen.Terminal.route) },
                modifier = Modifier.weight(1f)
            )
            CyberButton(
                text = "APPS",
                icon = Icons.Outlined.Apps,
                onClick = { onNavigate(Screen.Apps.route) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CyberButton(
                text = "SETTINGS",
                icon = Icons.Outlined.Settings,
                onClick = { onNavigate(Screen.Settings.route) },
                modifier = Modifier.weight(1f)
            )
            CyberButton(
                text = "ABOUT",
                icon = Icons.Outlined.Info,
                onClick = { onNavigate(Screen.About.route) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
