package com.shunyx.os.domain.model

enum class BatteryChargeState(val label: String) {
    CHARGING("CHARGING"),
    DISCHARGING("DISCHARGING"),
    FULL("FULL"),
    NOT_CHARGING("NOT CHARGING"),
    UNKNOWN("UNKNOWN")
}

enum class BatteryPlugType(val label: String) {
    AC("AC"),
    USB("USB"),
    WIRELESS("WIRELESS"),
    NONE("BATTERY"),
    UNKNOWN("UNKNOWN")
}

enum class BatteryHealthStatus(val label: String) {
    GOOD("GOOD"),
    OVERHEAT("OVERHEAT"),
    DEAD("DEAD"),
    OVER_VOLTAGE("OVER VOLTAGE"),
    COLD("COLD"),
    UNSPECIFIED_FAILURE("FAILURE"),
    UNKNOWN("UNKNOWN")
}

data class BatteryStatus(
    val isAvailable: Boolean = false,
    val levelPercent: Int? = null,
    val chargeState: BatteryChargeState = BatteryChargeState.UNKNOWN,
    val plugType: BatteryPlugType = BatteryPlugType.UNKNOWN,
    val health: BatteryHealthStatus = BatteryHealthStatus.UNKNOWN,
    val temperatureCelsius: Float? = null,
    val voltageMillivolts: Int? = null,
    val statusNote: String = "UNAVAILABLE"
)

enum class NetworkConnectivityState(val label: String) {
    ONLINE("ONLINE"),
    CONNECTED_UNVALIDATED("CONNECTED (NO INTERNET)"),
    OFFLINE("OFFLINE"),
    PERMISSION_UNAVAILABLE("PERMISSION UNAVAILABLE"),
    UNKNOWN("UNKNOWN")
}

enum class NetworkTransportType(val label: String) {
    WIFI("WI-FI"),
    CELLULAR("MOBILE DATA"),
    ETHERNET("ETHERNET"),
    VPN("VPN"),
    OTHER("OTHER"),
    NONE("NONE"),
    UNKNOWN("UNKNOWN")
}

enum class WifiStatus(val label: String) {
    CONNECTED("CONNECTED"),
    DISCONNECTED("DISCONNECTED"),
    PERMISSION_UNAVAILABLE("PERMISSION UNAVAILABLE"),
    UNAVAILABLE("UNAVAILABLE")
}

data class NetworkStatus(
    val connectivityState: NetworkConnectivityState = NetworkConnectivityState.UNKNOWN,
    val transportType: NetworkTransportType = NetworkTransportType.UNKNOWN,
    val wifiStatus: WifiStatus = WifiStatus.UNAVAILABLE,
    val localIpAddress: String? = null,
    val isVpnActive: Boolean = false,
    val ssid: String? = null
) {
    val ipDisplayLabel: String
        get() = localIpAddress ?: "IP UNAVAILABLE"
}

data class MemoryStatus(
    val isAvailable: Boolean = false,
    val usedBytes: Long? = null,
    val totalBytes: Long? = null,
    val isLowMemory: Boolean = false,
    val statusLabel: String = "MONITORING NOT AVAILABLE"
)

data class StorageStatus(
    val isAvailable: Boolean = false,
    val usedBytes: Long? = null,
    val totalBytes: Long? = null,
    val statusLabel: String = "MONITORING NOT AVAILABLE"
)

data class CpuStatus(
    val coreCount: Int = 0,
    val architecture: String = "UNKNOWN",
    val telemetryStatus: String = "MONITORING NOT AVAILABLE"
)

data class DeviceStatus(
    val manufacturer: String = "UNKNOWN",
    val model: String = "UNKNOWN",
    val androidRelease: String = "UNKNOWN",
    val sdkInt: Int = 0,
    val architecture: String = "UNKNOWN",
    val uptimeMillis: Long? = null,
    val screenWidthPx: Int = 0,
    val screenHeightPx: Int = 0,
    val densityDpi: Int = 0
)

data class SystemStatusSnapshot(
    val isLoading: Boolean = true,
    val battery: BatteryStatus = BatteryStatus(),
    val network: NetworkStatus = NetworkStatus(),
    val memory: MemoryStatus = MemoryStatus(),
    val storage: StorageStatus = StorageStatus(),
    val cpu: CpuStatus = CpuStatus(),
    val device: DeviceStatus = DeviceStatus(),
    val errorMessage: String? = null
)
