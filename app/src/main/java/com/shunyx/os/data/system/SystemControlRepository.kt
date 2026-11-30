package com.shunyx.os.data.system

import android.Manifest
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.shunyx.os.domain.model.AirplaneModeState
import com.shunyx.os.domain.model.BatterySaverState
import com.shunyx.os.domain.model.BluetoothControlState
import com.shunyx.os.domain.model.BrightnessScope
import com.shunyx.os.domain.model.BrightnessState
import com.shunyx.os.domain.model.DndState
import com.shunyx.os.domain.model.FlashlightState
import com.shunyx.os.domain.model.SystemActionResult
import com.shunyx.os.domain.model.SystemControlSnapshot
import com.shunyx.os.domain.model.SystemPermissionType
import com.shunyx.os.domain.model.SystemSettingsTarget
import com.shunyx.os.domain.model.VolumeState
import com.shunyx.os.domain.model.WifiControlState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

interface SystemControlRepository {
    val controlFlow: StateFlow<SystemControlSnapshot>
    fun refreshControls()
    fun toggleFlashlight(): SystemActionResult
    fun setSystemBrightness(value0To255: Int): SystemActionResult
    fun setMediaVolumePercent(percent: Int): SystemActionResult
    fun setMediaVolumeRaw(level: Int): SystemActionResult
    fun toggleDnd(): SystemActionResult
    fun openSettingsTarget(target: SystemSettingsTarget): SystemActionResult
}

class AndroidSystemControlRepository(
    context: Context,
    scope: CoroutineScope,
    private val isNotificationAccessGrantedProvider: () -> Boolean
) : SystemControlRepository {

    private val appContext = context.applicationContext
    private val refreshTick = MutableStateFlow(0L)

    private val cameraManager: CameraManager? =
        appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val torchCameraId: String? by lazy {
        findTorchCameraId()
    }

    private val flashlightFlow: Flow<FlashlightState> = callbackFlow {
        val cm = cameraManager
        val camId = torchCameraId
        if (cm == null || camId == null) {
            trySend(FlashlightState.UNSUPPORTED)
            awaitClose { }
            return@callbackFlow
        }

        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == camId) {
                    trySend(if (enabled) FlashlightState.ON else FlashlightState.OFF)
                }
            }

            override fun onTorchModeUnavailable(cameraId: String) {
                if (cameraId == camId) {
                    trySend(FlashlightState.IN_USE)
                }
            }
        }

        trySend(FlashlightState.OFF)
        val registered = runCatching {
            cm.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
            true
        }.getOrDefault(false)

        awaitClose {
            if (registered) {
                runCatching { cm.unregisterTorchCallback(callback) }
            }
        }
    }

    override val controlFlow: StateFlow<SystemControlSnapshot> =
        combine(flashlightFlow, refreshTick) { torch, _ ->
            SystemControlSnapshot(
                wifiState = readWifiState(),
                bluetoothState = readBluetoothState(),
                airplaneMode = readAirplaneMode(),
                flashlightState = torch,
                dndState = readDndState(),
                batterySaverState = readBatterySaverState(),
                brightness = readBrightnessState(),
                volume = readVolumeState(),
                notificationAccessGranted = isNotificationAccessGrantedProvider()
            )
        }.stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = SystemControlSnapshot()
        )

    override fun refreshControls() {
        refreshTick.value = System.nanoTime()
    }

    override fun toggleFlashlight(): SystemActionResult {
        val cm = cameraManager
        val camId = torchCameraId
        if (cm == null || camId == null) {
            return SystemActionResult.Unsupported("FLASHLIGHT UNAVAILABLE")
        }
        val targetOn = controlFlow.value.flashlightState != FlashlightState.ON
        return try {
            cm.setTorchMode(camId, targetOn)
            refreshControls()
            SystemActionResult.Success(if (targetOn) "FLASHLIGHT ON" else "FLASHLIGHT OFF")
        } catch (e: CameraAccessException) {
            when (e.reason) {
                CameraAccessException.CAMERA_IN_USE,
                CameraAccessException.MAX_CAMERAS_IN_USE ->
                    SystemActionResult.Failed("CAMERA IN USE BY ANOTHER APP")
                else -> SystemActionResult.Failed("FLASHLIGHT HARDWARE ERROR")
            }
        } catch (_: SecurityException) {
            SystemActionResult.Failed("ACCESS DENIED BY OS")
        } catch (_: Exception) {
            SystemActionResult.Failed("ACTION FAILED")
        }
    }

    override fun setSystemBrightness(value0To255: Int): SystemActionResult {
        if (!Settings.System.canWrite(appContext)) {
            return SystemActionResult.PermissionRequired(
                permissionType = SystemPermissionType.WRITE_SETTINGS,
                message = "MODIFY SYSTEM SETTINGS PERMISSION REQUIRED FOR SYSTEM-WIDE BRIGHTNESS"
            )
        }
        val clamped = value0To255.coerceIn(1, 255)
        return try {
            Settings.System.putInt(
                appContext.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                appContext.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                clamped
            )
            refreshControls()
            val pct = ((clamped / 255f) * 100f).toInt().coerceIn(0, 100)
            SystemActionResult.Success("SYSTEM BRIGHTNESS SET TO $pct%")
        } catch (_: SecurityException) {
            SystemActionResult.PermissionRequired(
                permissionType = SystemPermissionType.WRITE_SETTINGS,
                message = "WRITE_SETTINGS PERMISSION REQUIRED"
            )
        } catch (_: Exception) {
            SystemActionResult.Failed("UNABLE TO UPDATE SYSTEM BRIGHTNESS")
        }
    }

    override fun setMediaVolumePercent(percent: Int): SystemActionResult {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return SystemActionResult.Unsupported("AUDIO SERVICE UNAVAILABLE")
        val max = runCatching { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)
        if (max <= 0) return SystemActionResult.Unsupported("VOLUME CONTROL NOT SUPPORTED")
        val targetLevel = ((percent.coerceIn(0, 100) / 100f) * max).toInt().coerceIn(0, max)
        return setMediaVolumeRaw(targetLevel)
    }

    override fun setMediaVolumeRaw(level: Int): SystemActionResult {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return SystemActionResult.Unsupported("AUDIO SERVICE UNAVAILABLE")
        val max = runCatching { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)
        if (max <= 0) return SystemActionResult.Unsupported("VOLUME CONTROL NOT SUPPORTED")
        val clamped = level.coerceIn(0, max)
        return try {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
            refreshControls()
            val pct = ((clamped.toFloat() / max) * 100f).toInt().coerceIn(0, 100)
            SystemActionResult.Success("MEDIA VOLUME SET TO $pct%")
        } catch (_: SecurityException) {
            SystemActionResult.SystemRestricted(
                message = "VOLUME CHANGE RESTRICTED BY DND POLICY",
                settingsTarget = SystemSettingsTarget.DND_ACCESS
            )
        } catch (_: Exception) {
            SystemActionResult.Failed("UNABLE TO UPDATE MEDIA VOLUME")
        }
    }

    override fun toggleDnd(): SystemActionResult {
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return SystemActionResult.Unsupported("NOTIFICATION SERVICE UNAVAILABLE")

        if (!nm.isNotificationPolicyAccessGranted) {
            return SystemActionResult.PermissionRequired(
                permissionType = SystemPermissionType.DND_POLICY_ACCESS,
                message = "DO NOT DISTURB ACCESS REQUIRED"
            )
        }

        val current = nm.currentInterruptionFilter
        val targetFilter = if (current == NotificationManager.INTERRUPTION_FILTER_ALL) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }

        return try {
            nm.setInterruptionFilter(targetFilter)
            refreshControls()
            val label = if (targetFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                "DND DISABLED"
            } else {
                "DND ENABLED (PRIORITY)"
            }
            SystemActionResult.Success(label)
        } catch (_: SecurityException) {
            SystemActionResult.PermissionRequired(
                permissionType = SystemPermissionType.DND_POLICY_ACCESS,
                message = "DND POLICY ACCESS REQUIRED"
            )
        } catch (_: Exception) {
            SystemActionResult.Failed("UNABLE TO UPDATE DND STATE")
        }
    }

    override fun openSettingsTarget(target: SystemSettingsTarget): SystemActionResult {
        val candidates: List<Intent> = when (target) {
            SystemSettingsTarget.WIFI -> buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(Intent(Settings.Panel.ACTION_WIFI))
                }
                add(Intent(Settings.ACTION_WIFI_SETTINGS))
                add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                add(Intent(Settings.ACTION_SETTINGS))
            }
            SystemSettingsTarget.NETWORK_PANEL -> buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                }
                add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                add(Intent(Settings.ACTION_SETTINGS))
            }
            SystemSettingsTarget.BLUETOOTH -> listOf(
                Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            SystemSettingsTarget.AIRPLANE_MODE -> listOf(
                Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS),
                Intent(Settings.ACTION_WIRELESS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            SystemSettingsTarget.WRITE_SETTINGS -> listOf(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                    data = Uri.parse("package:${appContext.packageName}")
                },
                Intent(Settings.ACTION_DISPLAY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            SystemSettingsTarget.DND_ACCESS -> listOf(
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            SystemSettingsTarget.NOTIFICATION_LISTENER -> listOf(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            SystemSettingsTarget.BATTERY_SAVER -> listOf(
                Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
                Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
                Intent(Settings.ACTION_SETTINGS)
            )
            SystemSettingsTarget.GENERAL_SETTINGS -> listOf(
                Intent(Settings.ACTION_SETTINGS)
            )
        }

        val pm = appContext.packageManager
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(pm) != null) {
                val launched = runCatching {
                    appContext.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (launched) {
                    return SystemActionResult.Success("OPENED SYSTEM PANEL")
                }
            }
        }
        return SystemActionResult.Failed("SYSTEM PANEL UNAVAILABLE")
    }

    private fun findTorchCameraId(): String? {
        val cm = cameraManager ?: return null
        return runCatching {
            val ids = cm.cameraIdList
            // Prefer rear camera with flash
            ids.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: ids.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    private fun readWifiState(): WifiControlState {
        return try {
            val wm = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return WifiControlState.UNKNOWN
            if (wm.isWifiEnabled) WifiControlState.ENABLED else WifiControlState.DISABLED
        } catch (_: SecurityException) {
            WifiControlState.RESTRICTED
        } catch (_: Exception) {
            WifiControlState.UNKNOWN
        }
    }

    private fun readBluetoothState(): BluetoothControlState {
        val bm = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?: return BluetoothControlState.UNSUPPORTED
        val adapter = bm.adapter ?: return BluetoothControlState.UNSUPPORTED

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return BluetoothControlState.PERMISSION_REQUIRED
            }
        }

        return try {
            if (adapter.isEnabled) BluetoothControlState.ENABLED else BluetoothControlState.DISABLED
        } catch (_: SecurityException) {
            BluetoothControlState.PERMISSION_REQUIRED
        } catch (_: Exception) {
            BluetoothControlState.UNKNOWN
        }
    }

    private fun readAirplaneMode(): AirplaneModeState {
        return runCatching {
            val on = Settings.Global.getInt(
                appContext.contentResolver,
                Settings.Global.AIRPLANE_MODE_ON,
                0
            ) != 0
            if (on) AirplaneModeState.ON else AirplaneModeState.OFF
        }.getOrDefault(AirplaneModeState.UNKNOWN)
    }

    private fun readBatterySaverState(): BatterySaverState {
        return runCatching {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                ?: return BatterySaverState.UNKNOWN
            if (pm.isPowerSaveMode) BatterySaverState.ON else BatterySaverState.OFF
        }.getOrDefault(BatterySaverState.UNKNOWN)
    }

    private fun readDndState(): DndState {
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return DndState.UNSUPPORTED
        if (!nm.isNotificationPolicyAccessGranted) {
            return DndState.PERMISSION_REQUIRED
        }
        return when (nm.currentInterruptionFilter) {
            NotificationManager.INTERRUPTION_FILTER_ALL -> DndState.OFF
            NotificationManager.INTERRUPTION_FILTER_PRIORITY -> DndState.PRIORITY
            NotificationManager.INTERRUPTION_FILTER_NONE -> DndState.TOTAL_SILENCE
            NotificationManager.INTERRUPTION_FILTER_ALARMS -> DndState.ALARMS_ONLY
            else -> DndState.OFF
        }
    }

    private fun readBrightnessState(): BrightnessState {
        val canWrite = runCatching { Settings.System.canWrite(appContext) }.getOrDefault(false)
        val current = runCatching {
            Settings.System.getInt(
                appContext.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                128
            ).coerceIn(0, 255)
        }.getOrDefault(128)
        return BrightnessState(
            currentValue = current,
            maxValue = 255,
            hasWriteSettingsPermission = canWrite,
            scope = if (canWrite) BrightnessScope.SYSTEM_WIDE else BrightnessScope.APP_WINDOW
        )
    }

    private fun readVolumeState(): VolumeState {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return VolumeState()
        return runCatching {
            val mediaMax = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val mediaCurrent = audio.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, mediaMax)
            val muted = audio.isStreamMute(AudioManager.STREAM_MUSIC)
            val ringMax = audio.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1)
            val ringCurrent = audio.getStreamVolume(AudioManager.STREAM_RING).coerceIn(0, ringMax)
            VolumeState(
                mediaCurrent = mediaCurrent,
                mediaMax = mediaMax,
                isMuted = muted || mediaCurrent == 0,
                ringCurrent = ringCurrent,
                ringMax = ringMax
            )
        }.getOrDefault(VolumeState())
    }
}
