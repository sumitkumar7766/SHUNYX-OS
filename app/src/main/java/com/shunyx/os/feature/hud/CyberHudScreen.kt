package com.shunyx.os.feature.hud

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.SettingsInputComponent
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wifi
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.BuildConfig
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.core.utilities.SystemFormatters
import com.shunyx.os.domain.model.BatteryStatus
import com.shunyx.os.domain.model.FlashlightState
import com.shunyx.os.domain.model.NetworkConnectivityState
import com.shunyx.os.domain.model.SystemSettingsTarget
import com.shunyx.os.domain.model.SystemStatusSnapshot
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberDivider
import com.shunyx.os.ui.components.CyberProgressBar
import com.shunyx.os.ui.components.CyberStatusBadge
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.SectionHeader
import com.shunyx.os.ui.components.StatusIndicator
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun CyberHudScreen(
    viewModel: CyberHudViewModel,
    onOpenControlCenter: () -> Unit,
    onOpenSystemStatus: () -> Unit,
    onOpenNotifications: () -> Unit,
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
            isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            if (event == Lifecycle.Event.ON_START || event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTelemetry()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    var currentDate by remember { mutableStateOf(LocalDate.now()) }

    LaunchedEffect(isStarted) {
        if (!isStarted) return@LaunchedEffect
        while (isActive) {
            currentTime = LocalTime.now()
            currentDate = LocalDate.now()
            val delayMs = (1000L - (System.currentTimeMillis() % 1000L)).coerceIn(100L, 1000L)
            delay(delayMs)
        }
    }

    val use24Hour = SystemFormatters.resolveUse24Hour(
        mode = uiState.preferences.clockFormatMode,
        systemIs24Hour = DateFormat.is24HourFormat(context)
    )
    val status = uiState.status
    val netState = status.network.connectivityState
    val hudStatusLabel = when (netState) {
        NetworkConnectivityState.ONLINE -> "SYSTEM ONLINE"
        NetworkConnectivityState.CONNECTED_UNVALIDATED -> "LIMITED"
        NetworkConnectivityState.OFFLINE -> "OFFLINE"
        else -> "ACTIVE"
    }
    val hudStatusColor = when (netState) {
        NetworkConnectivityState.ONLINE -> colors.cyberGreen
        NetworkConnectivityState.CONNECTED_UNVALIDATED -> colors.warning
        NetworkConnectivityState.OFFLINE -> colors.error
        else -> colors.cyberGreen
    }

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "SHUNYX // CYBER HUD",
            subtitle = "SYSTEM MONITOR",
            trailingContent = {
                StatusIndicator(label = hudStatusLabel, dotColor = hudStatusColor)
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            uiState.actionFeedback?.let { msg ->
                item {
                    CyberCard(
                        onClick = viewModel::dismissFeedback,
                        borderColor = colors.cyberGreenDim,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.cyberGreen
                        )
                    }
                }
            }

            item {
                CyberCard(
                    emphasized = true,
                    borderColor = colors.cyberGreenDim,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = SystemFormatters.formatClockTime(currentTime, use24Hour, true),
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = SystemFormatters.formatClockDate(currentDate),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.cyberGreen
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${status.device.manufacturer} ${status.device.model}".trim(),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Android ${status.device.androidRelease} • v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            item {
                BatteryCoreCard(battery = status.battery)
            }

            item {
                NetworkCoreCard(status = status)
            }

            item {
                DeviceAndStorageCoreCard(status = status)
            }

            item {
                SectionHeader(title = "HUD CONTROLS", trailing = "REAL ACTIONS")
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CyberButton(
                            text = "CONTROLS",
                            icon = Icons.Outlined.Tune,
                            filled = true,
                            onClick = onOpenControlCenter,
                            modifier = Modifier.weight(1f)
                        )
                        CyberButton(
                            text = "SYS DETAIL",
                            icon = Icons.Outlined.SettingsInputComponent,
                            onClick = onOpenSystemStatus,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CyberButton(
                            text = "WI-FI",
                            icon = Icons.Outlined.Wifi,
                            onClick = { viewModel.openSettingsTarget(SystemSettingsTarget.WIFI) },
                            modifier = Modifier.weight(1f)
                        )
                        CyberButton(
                            text = "BLUETOOTH",
                            icon = Icons.Outlined.Bluetooth,
                            onClick = { viewModel.openSettingsTarget(SystemSettingsTarget.BLUETOOTH) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val torchOn = uiState.controls.flashlightState == FlashlightState.ON
                        CyberButton(
                            text = if (torchOn) "TORCH: ON" else "FLASHLIGHT",
                            icon = Icons.Outlined.FlashlightOn,
                            accentColor = if (torchOn) colors.warning else colors.cyberGreen,
                            onClick = viewModel::toggleFlashlight,
                            modifier = Modifier.weight(1f)
                        )
                        CyberButton(
                            text = "ALERTS",
                            icon = Icons.Outlined.Notifications,
                            onClick = onOpenNotifications,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryCoreCard(battery: BatteryStatus) {
    val colors = ShunyxTheme.colors
    val pct = battery.levelPercent ?: 0
    val sweep = (pct.coerceIn(0, 100) / 100f) * 360f
    val ringColor = when {
        !battery.isAvailable -> colors.warning
        pct <= 20 -> colors.error
        else -> colors.cyberGreen
    }

    CyberCard(contentPadding = PaddingValues(14.dp)) {
        Text("BATTERY CORE", style = MaterialTheme.typography.labelLarge, color = colors.cyberGreen)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(78.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = colors.cyberGreenMuted,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                    )
                    if (battery.isAvailable) {
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                Text(
                    text = if (battery.isAvailable) "$pct%" else "N/A",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("STATE   : ${battery.chargeState.label}", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Text("POWER   : ${battery.plugType.label}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                Text("HEALTH  : ${battery.health.label}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                val temp = battery.temperatureCelsius?.let { String.format(Locale.ENGLISH, "%.1f°C", it) } ?: "UNAVAILABLE"
                val volt = battery.voltageMillivolts?.let { "${it}mV" } ?: "UNAVAILABLE"
                Text("TEMP/V  : $temp • $volt", style = MaterialTheme.typography.labelSmall, color = colors.cyberGreen)
            }
        }
    }
}

@Composable
private fun NetworkCoreCard(status: SystemStatusSnapshot) {
    val colors = ShunyxTheme.colors
    val net = status.network
    CyberCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("NETWORK CORE", style = MaterialTheme.typography.labelLarge, color = colors.cyberGreen)
            if (net.isVpnActive) {
                CyberStatusBadge("VPN ACTIVE", colors.warning)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("STATUS : ${net.connectivityState.label}", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
        Text("TYPE   : ${net.transportType.label}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Text("WI-FI  : ${net.wifiStatus.label}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Text("IP     : ${net.ipDisplayLabel}", style = MaterialTheme.typography.bodyMedium, color = colors.cyberGreen)
        Text("SSID   : ${net.ssid ?: "RESTRICTED (NO LOCATION)"}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
    }
}

@Composable
private fun DeviceAndStorageCoreCard(status: SystemStatusSnapshot) {
    val colors = ShunyxTheme.colors
    val d = status.device
    val m = status.memory
    val s = status.storage

    CyberCard(contentPadding = PaddingValues(14.dp)) {
        Text("DEVICE, MEMORY & STORAGE", style = MaterialTheme.typography.labelLarge, color = colors.cyberGreen)
        Spacer(modifier = Modifier.height(8.dp))
        Text("UPTIME  : ${SystemFormatters.formatUptime(d.uptimeMillis)}", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
        val res = if (d.screenWidthPx > 0) "${d.screenWidthPx}x${d.screenHeightPx} (${d.densityDpi}dpi)" else "UNAVAILABLE"
        Text("DISPLAY : $res • ${d.architecture}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)

        Spacer(modifier = Modifier.height(10.dp))
        CyberDivider()
        Spacer(modifier = Modifier.height(10.dp))

        val memPct = SystemFormatters.formatPercent(m.usedBytes, m.totalBytes)
        Text(
            text = if (m.isAvailable && memPct != null) {
                "MEMORY  : ${SystemFormatters.formatBytes(m.usedBytes)} / ${SystemFormatters.formatBytes(m.totalBytes)} ($memPct%)"
            } else {
                "MEMORY  : ${m.statusLabel}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary
        )
        if (m.isAvailable && m.usedBytes != null && m.totalBytes != null) {
            Spacer(modifier = Modifier.height(4.dp))
            CyberProgressBar(progress = m.usedBytes.toFloat() / m.totalBytes.toFloat().coerceAtLeast(1f))
        }

        Spacer(modifier = Modifier.height(10.dp))
        val stoPct = SystemFormatters.formatPercent(s.usedBytes, s.totalBytes)
        Text(
            text = if (s.isAvailable && stoPct != null) {
                "STORAGE : ${SystemFormatters.formatBytes(s.usedBytes)} / ${SystemFormatters.formatBytes(s.totalBytes)} ($stoPct%)"
            } else {
                "STORAGE : ${s.statusLabel}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary
        )
        if (s.isAvailable && s.usedBytes != null && s.totalBytes != null) {
            Spacer(modifier = Modifier.height(4.dp))
            CyberProgressBar(progress = s.usedBytes.toFloat() / s.totalBytes.toFloat().coerceAtLeast(1f))
        }
    }
}
