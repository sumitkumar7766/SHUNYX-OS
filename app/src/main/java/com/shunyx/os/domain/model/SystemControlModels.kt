package com.shunyx.os.domain.model

enum class WifiControlState(val label: String) {
    ENABLED("ENABLED"),
    DISABLED("DISABLED"),
    CONNECTED("CONNECTED"),
    DISCONNECTED("DISCONNECTED"),
    RESTRICTED("RESTRICTED"),
    UNKNOWN("UNKNOWN")
}

enum class BluetoothControlState(val label: String) {
    ENABLED("ENABLED"),
    DISABLED("DISABLED"),
    PERMISSION_REQUIRED("PERMISSION REQUIRED"),
    UNSUPPORTED("UNSUPPORTED"),
    RESTRICTED("RESTRICTED"),
    UNKNOWN("UNKNOWN")
}

enum class AirplaneModeState(val label: String) {
    ON("ON"),
    OFF("OFF"),
    UNKNOWN("UNKNOWN")
}

enum class FlashlightState(val label: String) {
    ON("ON"),
    OFF("OFF"),
    UNSUPPORTED("FLASHLIGHT UNAVAILABLE"),
    IN_USE("CAMERA IN USE"),
    ERROR("ERROR")
}

enum class DndState(val label: String) {
    OFF("OFF"),
    PRIORITY("PRIORITY"),
    TOTAL_SILENCE("SILENT"),
    ALARMS_ONLY("ALARMS"),
    PERMISSION_REQUIRED("PERMISSION REQUIRED"),
    UNSUPPORTED("UNSUPPORTED")
}

enum class BatterySaverState(val label: String) {
    ON("ACTIVE"),
    OFF("OFF"),
    UNKNOWN("UNKNOWN")
}

enum class BrightnessScope(val label: String) {
    SYSTEM_WIDE("SYSTEM-WIDE"),
    APP_WINDOW("SHUNYX WINDOW ONLY")
}

data class BrightnessState(
    val currentValue: Int = 128,
    val maxValue: Int = 255,
    val hasWriteSettingsPermission: Boolean = false,
    val scope: BrightnessScope = BrightnessScope.APP_WINDOW
) {
    val percent: Int
        get() = ((currentValue.toFloat() / maxValue.coerceAtLeast(1)) * 100f)
            .toInt()
            .coerceIn(0, 100)
}

data class VolumeState(
    val mediaCurrent: Int = 0,
    val mediaMax: Int = 15,
    val isMuted: Boolean = false,
    val ringCurrent: Int = 0,
    val ringMax: Int = 7
) {
    val mediaPercent: Int
        get() = if (mediaMax <= 0) 0 else ((mediaCurrent.toFloat() / mediaMax) * 100f).toInt().coerceIn(0, 100)
}

data class SystemControlSnapshot(
    val wifiState: WifiControlState = WifiControlState.UNKNOWN,
    val bluetoothState: BluetoothControlState = BluetoothControlState.UNKNOWN,
    val airplaneMode: AirplaneModeState = AirplaneModeState.UNKNOWN,
    val flashlightState: FlashlightState = FlashlightState.OFF,
    val dndState: DndState = DndState.PERMISSION_REQUIRED,
    val batterySaverState: BatterySaverState = BatterySaverState.UNKNOWN,
    val brightness: BrightnessState = BrightnessState(),
    val volume: VolumeState = VolumeState(),
    val notificationAccessGranted: Boolean = false
)

enum class SystemPermissionType {
    WRITE_SETTINGS,
    DND_POLICY_ACCESS,
    BLUETOOTH_CONNECT,
    NOTIFICATION_LISTENER
}

sealed interface SystemActionResult {
    data class Success(val message: String) : SystemActionResult
    data class Failed(val message: String) : SystemActionResult
    data class PermissionRequired(
        val permissionType: SystemPermissionType,
        val message: String
    ) : SystemActionResult

    data class SystemRestricted(
        val message: String,
        val settingsTarget: SystemSettingsTarget
    ) : SystemActionResult

    data class Unsupported(val message: String) : SystemActionResult
}

enum class SystemSettingsTarget {
    WIFI,
    BLUETOOTH,
    AIRPLANE_MODE,
    NETWORK_PANEL,
    WRITE_SETTINGS,
    DND_ACCESS,
    NOTIFICATION_LISTENER,
    BATTERY_SAVER,
    GENERAL_SETTINGS
}

data class CyberNotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val content: String,
    val postTimeMillis: Long,
    val isClearable: Boolean,
    val isSensitive: Boolean = false
)
