package com.shunyx.os.data.system

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.shunyx.os.domain.model.BatteryChargeState
import com.shunyx.os.domain.model.BatteryHealthStatus
import com.shunyx.os.domain.model.BatteryPlugType
import com.shunyx.os.domain.model.BatteryStatus
import com.shunyx.os.domain.model.CpuStatus
import com.shunyx.os.domain.model.DeviceStatus
import com.shunyx.os.domain.model.MemoryStatus
import com.shunyx.os.domain.model.NetworkConnectivityState
import com.shunyx.os.domain.model.NetworkStatus
import com.shunyx.os.domain.model.NetworkTransportType
import com.shunyx.os.domain.model.StorageStatus
import com.shunyx.os.domain.model.SystemStatusSnapshot
import com.shunyx.os.domain.model.WifiStatus
import java.net.Inet4Address
import java.net.Inet6Address
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

interface SystemStatusRepository {
    val statusFlow: StateFlow<SystemStatusSnapshot>
    fun refreshDynamicMetrics()
}

class AndroidSystemStatusRepository(
    context: Context,
    scope: CoroutineScope
) : SystemStatusRepository {

    private val appContext = context.applicationContext
    private val refreshTick = MutableStateFlow(0L)

    private val batteryFlow: Flow<BatteryStatus> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(parseBatteryIntent(intent))
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val initialIntent = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }.getOrNull()
        trySend(parseBatteryIntent(initialIntent))

        awaitClose {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }

    private val networkFlow: Flow<NetworkStatus> = callbackFlow {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(
                NetworkStatus(
                    connectivityState = NetworkConnectivityState.UNKNOWN,
                    transportType = NetworkTransportType.UNKNOWN,
                    wifiStatus = WifiStatus.UNAVAILABLE,
                    localIpAddress = null
                )
            )
            awaitClose { }
            return@callbackFlow
        }

        fun emitCurrent() {
            trySend(readCurrentNetworkStatus(cm))
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = emitCurrent()
            override fun onLost(network: Network) = emitCurrent()
            override fun onUnavailable() = emitCurrent()
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = emitCurrent()
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) = emitCurrent()
        }

        emitCurrent()
        val registered = runCatching {
            cm.registerDefaultNetworkCallback(callback)
            true
        }.getOrElse { error ->
            if (error is SecurityException) {
                trySend(
                    NetworkStatus(
                        connectivityState = NetworkConnectivityState.PERMISSION_UNAVAILABLE,
                        transportType = NetworkTransportType.UNKNOWN,
                        wifiStatus = WifiStatus.PERMISSION_UNAVAILABLE,
                        localIpAddress = null
                    )
                )
            }
            false
        }

        awaitClose {
            if (registered) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }

    override val statusFlow: StateFlow<SystemStatusSnapshot> =
        combine(batteryFlow, networkFlow, refreshTick) { battery, network, _ ->
            SystemStatusSnapshot(
                isLoading = false,
                battery = battery,
                network = network,
                memory = readMemoryStatus(),
                storage = readStorageStatus(),
                cpu = readCpuStatus(),
                device = readDeviceStatus(),
                errorMessage = null
            )
        }.stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = SystemStatusSnapshot(
                isLoading = true,
                cpu = readCpuStatus(),
                device = readDeviceStatus()
            )
        )

    override fun refreshDynamicMetrics() {
        refreshTick.value = SystemClock.elapsedRealtimeNanos()
    }

    private fun parseBatteryIntent(intent: Intent?): BatteryStatus {
        if (intent == null) {
            return BatteryStatus(isAvailable = false, statusNote = "BATTERY DATA UNAVAILABLE")
        }
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) {
            ((level.toFloat() / scale.toFloat()) * 100f).toInt().coerceIn(0, 100)
        } else {
            null
        }

        val chargeState = when (intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> BatteryChargeState.CHARGING
            BatteryManager.BATTERY_STATUS_DISCHARGING -> BatteryChargeState.DISCHARGING
            BatteryManager.BATTERY_STATUS_FULL -> BatteryChargeState.FULL
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> BatteryChargeState.NOT_CHARGING
            else -> BatteryChargeState.UNKNOWN
        }

        val plugType = when (intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
            BatteryManager.BATTERY_PLUGGED_AC -> BatteryPlugType.AC
            BatteryManager.BATTERY_PLUGGED_USB -> BatteryPlugType.USB
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> BatteryPlugType.WIRELESS
            0 -> BatteryPlugType.NONE
            else -> BatteryPlugType.UNKNOWN
        }

        val health = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> BatteryHealthStatus.GOOD
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> BatteryHealthStatus.OVERHEAT
            BatteryManager.BATTERY_HEALTH_DEAD -> BatteryHealthStatus.DEAD
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> BatteryHealthStatus.OVER_VOLTAGE
            BatteryManager.BATTERY_HEALTH_COLD -> BatteryHealthStatus.COLD
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> BatteryHealthStatus.UNSPECIFIED_FAILURE
            else -> BatteryHealthStatus.UNKNOWN
        }

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = if (tempTenths != Int.MIN_VALUE && tempTenths > -1000 && tempTenths < 2000) {
            tempTenths / 10f
        } else {
            null
        }
        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1).takeIf { it > 0 }

        return BatteryStatus(
            isAvailable = percent != null,
            levelPercent = percent,
            chargeState = chargeState,
            plugType = plugType,
            health = health,
            temperatureCelsius = tempC,
            voltageMillivolts = voltageMv,
            statusNote = if (percent != null) "OK" else "BATTERY LEVEL UNAVAILABLE"
        )
    }

    private fun readCurrentNetworkStatus(cm: ConnectivityManager): NetworkStatus {
        return try {
            val activeNetwork = cm.activeNetwork
            if (activeNetwork == null) {
                return NetworkStatus(
                    connectivityState = NetworkConnectivityState.OFFLINE,
                    transportType = NetworkTransportType.NONE,
                    wifiStatus = WifiStatus.DISCONNECTED,
                    localIpAddress = null
                )
            }

            val capabilities = cm.getNetworkCapabilities(activeNetwork)
            val linkProperties = cm.getLinkProperties(activeNetwork)

            if (capabilities == null) {
                return NetworkStatus(
                    connectivityState = NetworkConnectivityState.OFFLINE,
                    transportType = NetworkTransportType.NONE,
                    wifiStatus = WifiStatus.DISCONNECTED,
                    localIpAddress = null
                )
            }

            val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

            val connectivityState = when {
                hasInternet && isValidated -> NetworkConnectivityState.ONLINE
                hasInternet -> NetworkConnectivityState.CONNECTED_UNVALIDATED
                else -> NetworkConnectivityState.OFFLINE
            }

            val hasWifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            val isVpn = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            val transport = when {
                hasWifi -> NetworkTransportType.WIFI
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransportType.CELLULAR
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransportType.ETHERNET
                isVpn -> NetworkTransportType.VPN
                else -> NetworkTransportType.OTHER
            }

            val wifiStatus = if (hasWifi) WifiStatus.CONNECTED else WifiStatus.DISCONNECTED
            val ip = extractLocalIp(linkProperties)

            NetworkStatus(
                connectivityState = connectivityState,
                transportType = transport,
                wifiStatus = wifiStatus,
                localIpAddress = ip,
                isVpnActive = isVpn
            )
        } catch (_: SecurityException) {
            NetworkStatus(
                connectivityState = NetworkConnectivityState.PERMISSION_UNAVAILABLE,
                transportType = NetworkTransportType.UNKNOWN,
                wifiStatus = WifiStatus.PERMISSION_UNAVAILABLE,
                localIpAddress = null
            )
        } catch (_: Exception) {
            NetworkStatus(
                connectivityState = NetworkConnectivityState.UNKNOWN,
                transportType = NetworkTransportType.UNKNOWN,
                wifiStatus = WifiStatus.UNAVAILABLE,
                localIpAddress = null
            )
        }
    }

    private fun extractLocalIp(linkProperties: LinkProperties?): String? {
        val addresses = linkProperties?.linkAddresses ?: return null
        val ipv4 = addresses
            .asSequence()
            .mapNotNull { it.address }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && !it.isAnyLocalAddress }
            ?.hostAddress

        if (!ipv4.isNullOrBlank()) return ipv4

        val ipv6 = addresses
            .asSequence()
            .mapNotNull { it.address }
            .filterIsInstance<Inet6Address>()
            .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress && !it.isAnyLocalAddress }
            ?.hostAddress
            ?.substringBefore('%')

        return ipv6?.takeIf { it.isNotBlank() }
    }

    private fun readMemoryStatus(): MemoryStatus {
        return runCatching {
            val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return MemoryStatus(isAvailable = false, statusLabel = "MONITORING NOT AVAILABLE")
            val info = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(info)
            if (info.totalMem <= 0L) {
                MemoryStatus(isAvailable = false, statusLabel = "MONITORING NOT AVAILABLE")
            } else {
                val used = (info.totalMem - info.availMem).coerceAtLeast(0L)
                MemoryStatus(
                    isAvailable = true,
                    usedBytes = used,
                    totalBytes = info.totalMem,
                    isLowMemory = info.lowMemory,
                    statusLabel = if (info.lowMemory) "LOW MEMORY" else "NOMINAL"
                )
            }
        }.getOrElse {
            MemoryStatus(isAvailable = false, statusLabel = "MONITORING NOT AVAILABLE")
        }
    }

    private fun readStorageStatus(): StorageStatus {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val available = stat.availableBytes
            if (total <= 0L) {
                StorageStatus(isAvailable = false, statusLabel = "MONITORING NOT AVAILABLE")
            } else {
                StorageStatus(
                    isAvailable = true,
                    usedBytes = (total - available).coerceAtLeast(0L),
                    totalBytes = total,
                    statusLabel = "NOMINAL"
                )
            }
        }.getOrElse {
            StorageStatus(isAvailable = false, statusLabel = "MONITORING NOT AVAILABLE")
        }
    }

    private fun readCpuStatus(): CpuStatus {
        val cores = runCatching { Runtime.getRuntime().availableProcessors() }.getOrDefault(0)
        val arch = Build.SUPPORTED_ABIS.firstOrNull()?.takeIf { it.isNotBlank() } ?: "UNKNOWN"
        return CpuStatus(
            coreCount = cores,
            architecture = arch,
            telemetryStatus = if (cores > 0) {
                "MONITORING NOT AVAILABLE ($cores CORES)"
            } else {
                "MONITORING NOT AVAILABLE"
            }
        )
    }

    private fun readDeviceStatus(): DeviceStatus {
        val manufacturer = Build.MANUFACTURER
            ?.takeIf { it.isNotBlank() }
            ?.replaceFirstChar { it.titlecase(Locale.ENGLISH) }
            ?: "UNKNOWN"
        val model = Build.MODEL?.takeIf { it.isNotBlank() } ?: "DEVICE"
        val release = Build.VERSION.RELEASE?.takeIf { it.isNotBlank() } ?: "UNKNOWN"
        val arch = Build.SUPPORTED_ABIS.firstOrNull()?.takeIf { it.isNotBlank() } ?: "UNKNOWN"
        val uptime = runCatching { SystemClock.elapsedRealtime() }.getOrNull()
        val dm = runCatching { appContext.resources.displayMetrics }.getOrNull()

        return DeviceStatus(
            manufacturer = manufacturer,
            model = model,
            androidRelease = release,
            sdkInt = Build.VERSION.SDK_INT,
            architecture = arch,
            uptimeMillis = uptime,
            screenWidthPx = dm?.widthPixels ?: 0,
            screenHeightPx = dm?.heightPixels ?: 0,
            densityDpi = dm?.densityDpi ?: 0
        )
    }
}
