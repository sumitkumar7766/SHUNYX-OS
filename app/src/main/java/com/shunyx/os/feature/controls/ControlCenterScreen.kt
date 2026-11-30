package com.shunyx.os.feature.controls

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.model.AirplaneModeState
import com.shunyx.os.domain.model.BatterySaverState
import com.shunyx.os.domain.model.BluetoothControlState
import com.shunyx.os.domain.model.DndState
import com.shunyx.os.domain.model.FlashlightState
import com.shunyx.os.domain.model.SystemPermissionType
import com.shunyx.os.domain.model.SystemSettingsTarget
import com.shunyx.os.domain.model.WifiControlState
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberConfirmationDialog
import com.shunyx.os.ui.components.CyberStatusBadge
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.SectionHeader
import com.shunyx.os.ui.components.StatusIndicator

@Composable
fun ControlCenterScreen(
    viewModel: ControlCenterViewModel,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val controls = uiState.controls
    val colors = ShunyxTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val bluetoothPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refresh()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "SHUNYX CONTROL CENTER",
            subtitle = "SYSTEM OPERATIONS",
            trailingContent = {
                StatusIndicator(label = "REAL API", dotColor = colors.cyberGreen)
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            uiState.feedbackMessage?.let { msg ->
                item {
                    CyberCard(
                        onClick = viewModel::dismissFeedback,
                        borderColor = colors.cyberGreenDim,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Text(msg, style = MaterialTheme.typography.labelMedium, color = colors.cyberGreen)
                    }
                }
            }

            item { SectionHeader(title = "QUICK CONTROL TILES", trailing = "HONEST STATE") }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val wifiActive = controls.wifiState == WifiControlState.ENABLED ||
                            controls.wifiState == WifiControlState.CONNECTED
                        CyberControlTile(
                            title = "WI-FI",
                            status = controls.wifiState.label,
                            capabilityNote = "OPENS SYSTEM PANEL",
                            icon = Icons.Outlined.Wifi,
                            active = wifiActive,
                            onClick = { viewModel.openSystemSettings(SystemSettingsTarget.WIFI) },
                            modifier = Modifier.weight(1f)
                        )

                        CyberControlTile(
                            title = "BLUETOOTH",
                            status = controls.bluetoothState.label,
                            capabilityNote = if (controls.bluetoothState == BluetoothControlState.PERMISSION_REQUIRED) {
                                "TAP TO AUTHORIZE"
                            } else {
                                "OPENS BT SETTINGS"
                            },
                            icon = Icons.Outlined.Bluetooth,
                            active = controls.bluetoothState == BluetoothControlState.ENABLED,
                            accentOverride = if (controls.bluetoothState == BluetoothControlState.PERMISSION_REQUIRED) colors.warning else null,
                            onClick = {
                                if (controls.bluetoothState == BluetoothControlState.PERMISSION_REQUIRED &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                                ) {
                                    viewModel.requestPermissionDialog(SystemPermissionType.BLUETOOTH_CONNECT)
                                } else {
                                    viewModel.openSystemSettings(SystemSettingsTarget.BLUETOOTH)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CyberControlTile(
                            title = "FLASHLIGHT",
                            status = controls.flashlightState.label,
                            capabilityNote = if (controls.flashlightState == FlashlightState.UNSUPPORTED) "NO HARDWARE" else "DIRECT TORCH",
                            icon = Icons.Outlined.FlashlightOn,
                            active = controls.flashlightState == FlashlightState.ON,
                            enabled = controls.flashlightState != FlashlightState.UNSUPPORTED,
                            onClick = viewModel::toggleFlashlight,
                            modifier = Modifier.weight(1f)
                        )

                        val dndActive = controls.dndState == DndState.PRIORITY ||
                            controls.dndState == DndState.TOTAL_SILENCE ||
                            controls.dndState == DndState.ALARMS_ONLY
                        CyberControlTile(
                            title = "DO NOT DISTURB",
                            status = controls.dndState.label,
                            capabilityNote = if (controls.dndState == DndState.PERMISSION_REQUIRED) "NEEDS POLICY ACCESS" else "DIRECT TOGGLE",
                            icon = Icons.Outlined.DoNotDisturbOn,
                            active = dndActive,
                            accentOverride = if (controls.dndState == DndState.PERMISSION_REQUIRED) colors.warning else null,
                            onClick = viewModel::toggleDnd,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CyberControlTile(
                            title = "AIRPLANE MODE",
                            status = controls.airplaneMode.label,
                            capabilityNote = "RESTRICTED • SETTINGS",
                            icon = Icons.Outlined.AirplanemodeActive,
                            active = controls.airplaneMode == AirplaneModeState.ON,
                            onClick = { viewModel.openSystemSettings(SystemSettingsTarget.AIRPLANE_MODE) },
                            modifier = Modifier.weight(1f)
                        )

                        CyberControlTile(
                            title = "BATTERY SAVER",
                            status = controls.batterySaverState.label,
                            capabilityNote = "OPENS POWER PANEL",
                            icon = Icons.Outlined.BatterySaver,
                            active = controls.batterySaverState == BatterySaverState.ON,
                            onClick = { viewModel.openSystemSettings(SystemSettingsTarget.BATTERY_SAVER) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CyberControlTile(
                            title = "NETWORK PANEL",
                            status = "CONNECTIVITY",
                            capabilityNote = "SYSTEM PANEL",
                            icon = Icons.Outlined.CellTower,
                            active = false,
                            onClick = { viewModel.openSystemSettings(SystemSettingsTarget.NETWORK_PANEL) },
                            modifier = Modifier.weight(1f)
                        )

                        CyberControlTile(
                            title = "NOTIFICATIONS",
                            status = if (controls.notificationAccessGranted) "CONNECTED" else "DISABLED",
                            capabilityNote = "NOTIFICATION CENTER",
                            icon = Icons.Outlined.Notifications,
                            active = controls.notificationAccessGranted,
                            onClick = onOpenNotifications,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item { SectionHeader(title = "BRIGHTNESS", trailing = controls.brightness.scope.label) }

            item {
                val b = controls.brightness
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.BrightnessHigh, contentDescription = "Brightness", tint = colors.cyberGreen)
                            Text(
                                text = if (b.hasWriteSettingsPermission) {
                                    "SYSTEM BRIGHTNESS: ${b.percent}%"
                                } else {
                                    "SHUNYX WINDOW: ${(uiState.windowBrightnessFraction * 100).toInt()}%"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                        CyberStatusBadge(
                            label = b.scope.label,
                            color = if (b.hasWriteSettingsPermission) colors.cyberGreen else colors.warning
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Slider(
                        value = if (b.hasWriteSettingsPermission) b.currentValue / 255f else uiState.windowBrightnessFraction,
                        onValueChange = { fraction ->
                            if (b.hasWriteSettingsPermission) {
                                viewModel.setSystemBrightness((fraction * 255f).toInt())
                            } else {
                                viewModel.setWindowBrightness(fraction)
                                val activity = context as? Activity
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    lp.screenBrightness = fraction.coerceIn(0.05f, 1.0f)
                                    win.attributes = lp
                                }
                            }
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = colors.cyberGreen,
                            activeTrackColor = colors.cyberGreen,
                            inactiveTrackColor = colors.cyberGreenMuted
                        )
                    )
                    if (!b.hasWriteSettingsPermission) {
                        CyberButton(
                            text = "ENABLE SYSTEM-WIDE BRIGHTNESS",
                            onClick = { viewModel.requestPermissionDialog(SystemPermissionType.WRITE_SETTINGS) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item { SectionHeader(title = "MEDIA VOLUME", trailing = "${controls.volume.mediaPercent}%") }

            item {
                val v = controls.volume
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Media Volume", tint = colors.cyberGreen)
                            Text(
                                text = if (v.isMuted) "MUTED (0/${v.mediaMax})" else "MEDIA: ${v.mediaCurrent}/${v.mediaMax}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                        CyberStatusBadge(
                            label = if (v.isMuted) "MUTED" else "${v.mediaPercent}%",
                            color = if (v.isMuted) colors.warning else colors.cyberGreen
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Slider(
                        value = v.mediaCurrent.toFloat(),
                        valueRange = 0f..v.mediaMax.toFloat().coerceAtLeast(1f),
                        steps = (v.mediaMax - 1).coerceAtLeast(0),
                        onValueChange = { raw -> viewModel.setMediaVolumeRaw(raw.toInt()) },
                        colors = SliderDefaults.colors(
                            thumbColor = colors.cyberGreen,
                            activeTrackColor = colors.cyberGreen,
                            inactiveTrackColor = colors.cyberGreenMuted
                        )
                    )
                }
            }

            item {
                CyberButton(
                    text = "OPEN ANDROID SYSTEM SETTINGS",
                    icon = Icons.Outlined.Settings,
                    onClick = { viewModel.openSystemSettings(SystemSettingsTarget.GENERAL_SETTINGS) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    uiState.pendingPermissionPrompt?.let { permType ->
        val (title, body, confirmText) = when (permType) {
            SystemPermissionType.WRITE_SETTINGS -> Triple(
                "SYSTEM BRIGHTNESS PERMISSION",
                "SHUNYX needs 'Modify system settings' (WRITE_SETTINGS) to adjust device-wide screen brightness.",
                "OPEN SETTINGS"
            )
            SystemPermissionType.DND_POLICY_ACCESS -> Triple(
                "DO NOT DISTURB ACCESS",
                "SHUNYX needs Notification Policy Access to read and toggle Android Do Not Disturb mode.",
                "OPEN SETTINGS"
            )
            SystemPermissionType.BLUETOOTH_CONNECT -> Triple(
                "BLUETOOTH PERMISSION",
                "Android 12+ requires BLUETOOTH_CONNECT permission to read Bluetooth adapter status.",
                "GRANT PERMISSION"
            )
            SystemPermissionType.NOTIFICATION_LISTENER -> Triple(
                "NOTIFICATION ACCESS",
                "SHUNYX requires Notification Access to display live notifications inside the Cyber Notification Center.",
                "OPEN SETTINGS"
            )
        }

        CyberConfirmationDialog(
            title = title,
            message = body,
            confirmLabel = confirmText,
            onConfirm = {
                viewModel.dismissPermissionDialog()
                when (permType) {
                    SystemPermissionType.WRITE_SETTINGS -> viewModel.openSystemSettings(SystemSettingsTarget.WRITE_SETTINGS)
                    SystemPermissionType.DND_POLICY_ACCESS -> viewModel.openSystemSettings(SystemSettingsTarget.DND_ACCESS)
                    SystemPermissionType.NOTIFICATION_LISTENER -> viewModel.openSystemSettings(SystemSettingsTarget.NOTIFICATION_LISTENER)
                    SystemPermissionType.BLUETOOTH_CONNECT -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            bluetoothPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                    }
                }
            },
            onDismiss = viewModel::dismissPermissionDialog
        )
    }
}

@Composable
private fun CyberControlTile(
    title: String,
    status: String,
    capabilityNote: String,
    icon: ImageVector,
    active: Boolean,
    enabled: Boolean = true,
    accentOverride: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    val accent = accentOverride ?: if (active) colors.cyberGreen else colors.textSecondary
    val border = if (active) colors.cyberGreenDim else colors.border

    CyberCard(
        modifier = modifier,
        onClick = if (enabled) onClick else null,
        borderColor = border,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.backgroundSecondary)
                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
            }
            CyberStatusBadge(label = status, color = accent)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) colors.textPrimary else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = capabilityNote,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
