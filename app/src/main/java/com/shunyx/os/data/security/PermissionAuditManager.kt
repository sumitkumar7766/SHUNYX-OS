package com.shunyx.os.data.security

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.shunyx.os.data.notifications.NotificationRepository
import com.shunyx.os.domain.model.PermissionAuditEntry
import com.shunyx.os.domain.model.SystemSettingsTarget

class PermissionAuditManager(
    context: Context
) {
    private val appContext = context.applicationContext

    fun runAudit(): List<PermissionAuditEntry> = buildList {
        add(
            PermissionAuditEntry(
                name = "ACCESS_NETWORK_STATE",
                feature = "Network HUD & IP Telemetry",
                isGranted = ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.ACCESS_NETWORK_STATE
                ) == PackageManager.PERMISSION_GRANTED,
                isRequired = true,
                riskSummary = "Normal install-time permission; reads connectivity & local link IP only."
            )
        )
        add(
            PermissionAuditEntry(
                name = "ACCESS_WIFI_STATE",
                feature = "Wi-Fi State Indicator",
                isGranted = ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.ACCESS_WIFI_STATE
                ) == PackageManager.PERMISSION_GRANTED,
                isRequired = false,
                riskSummary = "Normal install-time permission; reads Wi-Fi enabled state without GPS."
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(
                PermissionAuditEntry(
                    name = "BLUETOOTH_CONNECT",
                    feature = "Bluetooth Status Tile",
                    isGranted = ContextCompat.checkSelfPermission(
                        appContext,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED,
                    isRequired = false,
                    riskSummary = "Optional runtime permission for reading Bluetooth adapter enabled state.",
                    settingsTarget = SystemSettingsTarget.BLUETOOTH
                )
            )
        }
        add(
            PermissionAuditEntry(
                name = "WRITE_SETTINGS",
                feature = "System-Wide Brightness Slider",
                isGranted = runCatching { Settings.System.canWrite(appContext) }.getOrDefault(false),
                isRequired = false,
                riskSummary = "Special permission; without it, brightness slider only affects SHUNYX window.",
                settingsTarget = SystemSettingsTarget.WRITE_SETTINGS
            )
        )
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        add(
            PermissionAuditEntry(
                name = "ACCESS_NOTIFICATION_POLICY",
                feature = "Do Not Disturb Control",
                isGranted = runCatching { nm?.isNotificationPolicyAccessGranted == true }.getOrDefault(false),
                isRequired = false,
                riskSummary = "Optional special access to read and toggle Do Not Disturb filter.",
                settingsTarget = SystemSettingsTarget.DND_ACCESS
            )
        )
        add(
            PermissionAuditEntry(
                name = "BIND_NOTIFICATION_LISTENER_SERVICE",
                feature = "Cyber Notification Center",
                isGranted = NotificationRepository.isNotificationAccessEnabled(appContext),
                isRequired = false,
                riskSummary = "Optional access to display active notifications in memory; never persisted or uploaded.",
                settingsTarget = SystemSettingsTarget.NOTIFICATION_LISTENER
            )
        )
    }
}
