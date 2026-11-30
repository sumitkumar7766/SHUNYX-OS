package com.shunyx.os.domain.command

import com.shunyx.os.domain.model.AppAlias
import com.shunyx.os.domain.model.BatteryChargeState
import com.shunyx.os.domain.model.BatteryHealthStatus
import com.shunyx.os.domain.model.BatteryPlugType
import com.shunyx.os.domain.model.BatteryStatus
import com.shunyx.os.domain.model.CpuStatus
import com.shunyx.os.domain.model.DeviceStatus
import com.shunyx.os.domain.model.EntryTone
import com.shunyx.os.domain.model.InstalledAppInfo
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.MemoryStatus
import com.shunyx.os.domain.model.NetworkConnectivityState
import com.shunyx.os.domain.model.NetworkStatus
import com.shunyx.os.domain.model.NetworkTransportType
import com.shunyx.os.domain.model.StorageStatus
import com.shunyx.os.domain.model.SystemControlSnapshot
import com.shunyx.os.domain.model.SystemSettingsTarget
import com.shunyx.os.domain.model.SystemStatusSnapshot
import com.shunyx.os.domain.model.WifiControlState
import com.shunyx.os.domain.model.WifiStatus
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandEngineTest {

    private val engine = CommandEngine.createDefaultPhase2()

    private val whatsappInstalled = InstalledAppInfo(
        packageName = "com.whatsapp",
        appName = "WhatsApp",
        isSystemApp = false
    )
    private val instagramInstalled = InstalledAppInfo(
        packageName = "com.instagram.android",
        appName = "Instagram",
        isSystemApp = false
    )
    private val whatsappManaged = ManagedApp(
        packageName = "com.whatsapp",
        appName = "WhatsApp",
        importTimestamp = 1000L,
        isImported = true,
        isProtected = true,
        customAlias = "wa",
        isInstalled = true
    )

    private fun sampleSnapshot(ip: String? = "192.168.1.105"): SystemStatusSnapshot = SystemStatusSnapshot(
        isLoading = false,
        battery = BatteryStatus(
            isAvailable = true,
            levelPercent = 89,
            chargeState = BatteryChargeState.CHARGING,
            plugType = BatteryPlugType.AC,
            health = BatteryHealthStatus.GOOD,
            temperatureCelsius = 34.0f,
            statusNote = "OK"
        ),
        network = NetworkStatus(
            connectivityState = if (ip != null) NetworkConnectivityState.ONLINE else NetworkConnectivityState.OFFLINE,
            transportType = if (ip != null) NetworkTransportType.WIFI else NetworkTransportType.NONE,
            wifiStatus = if (ip != null) WifiStatus.CONNECTED else WifiStatus.DISCONNECTED,
            localIpAddress = ip
        ),
        memory = MemoryStatus(
            isAvailable = true,
            usedBytes = 4L * 1024L * 1024L * 1024L,
            totalBytes = 8L * 1024L * 1024L * 1024L,
            statusLabel = "NOMINAL"
        ),
        storage = StorageStatus(
            isAvailable = true,
            usedBytes = 64L * 1024L * 1024L * 1024L,
            totalBytes = 128L * 1024L * 1024L * 1024L,
            statusLabel = "NOMINAL"
        ),
        cpu = CpuStatus(
            coreCount = 8,
            architecture = "arm64-v8a",
            telemetryStatus = "MONITORING NOT AVAILABLE (8 CORES)"
        ),
        device = DeviceStatus(
            manufacturer = "Pixel",
            model = "9 Pro",
            androidRelease = "16",
            sdkInt = 36,
            architecture = "arm64-v8a",
            uptimeMillis = 12_378_000L
        )
    )

    private fun sampleContext(
        managedApps: List<ManagedApp> = listOf(whatsappManaged),
        discoveredApps: List<InstalledAppInfo> = listOf(whatsappInstalled, instagramInstalled),
        aliases: List<AppAlias> = listOf(AppAlias("wa", "com.whatsapp", 1000L))
    ): CommandContext = CommandContext(
        status = sampleSnapshot(),
        nowTime = LocalTime.of(20, 27, 46),
        nowDate = LocalDate.of(2026, 11, 30),
        use24Hour = true,
        zoneId = ZoneId.of("UTC"),
        versionName = "v1.0.0",
        phaseLabel = "CYBER CORE / PHASE 02",
        managedApps = managedApps,
        discoveredApps = discoveredApps,
        aliases = aliases
    )

    @Test
    fun generalCommands_helpClearStatusTimeAboutVersion_work() {
        val help = engine.execute("help", sampleContext()) as CommandResult.Output
        val helpText = help.lines.joinToString("\n") { it.text }
        assertTrue(helpText.contains("import"))
        assertTrue(helpText.contains("launch"))
        assertTrue(helpText.contains("alias"))

        assertEquals(CommandResult.Clear, engine.execute("clear", sampleContext()))

        val status = engine.execute("status", sampleContext()) as CommandResult.Output
        assertTrue(status.lines.any { it.text.contains("Pixel 9 Pro") })

        val time = engine.execute("time", sampleContext()) as CommandResult.Output
        assertTrue(time.lines.any { it.text.contains("20:27:46") })

        val about = engine.execute("about", sampleContext()) as CommandResult.Output
        assertTrue(about.lines.any { it.text.contains("CONTROL YOUR DIGITAL WORLD.") })

        val version = engine.execute("version", sampleContext()) as CommandResult.Output
        assertTrue(version.lines.any { it.text.contains("v1.0.0") })
    }

    @Test
    fun appsCommands_listAvailableSearch_work() {
        val list = engine.execute("apps", sampleContext()) as CommandResult.Output
        assertTrue(list.lines.any { it.text.contains("WhatsApp") })

        val available = engine.execute("apps available", sampleContext()) as CommandResult.Output
        assertTrue(available.lines.any { it.text.contains("Instagram") })

        val search = engine.execute("apps search instagram", sampleContext()) as CommandResult.Output
        assertTrue(search.lines.any { it.text.contains("com.instagram.android") })
    }

    @Test
    fun importCommands_singleBulkAndAlreadyImported_work() {
        val single = engine.execute("import instagram", sampleContext()) as CommandResult.Action
        assertTrue(single.action is TerminalAction.OpenImportSetup)
        assertEquals("com.instagram.android", (single.action as TerminalAction.OpenImportSetup).app.packageName)

        val duplicate = engine.execute("import whatsapp", sampleContext()) as CommandResult.Output
        assertTrue(duplicate.lines.any { it.text.contains("ALREADY IMPORTED") })

        val missingArg = engine.execute("import", sampleContext()) as CommandResult.Output
        assertTrue(missingArg.lines.any { it.text.contains("MISSING ARGUMENT") })

        val bulk = engine.execute("import all apps", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.OpenBulkImport, bulk.action)
    }

    @Test
    fun launchAndAliasCommands_triggerLaunchAction() {
        val launch = engine.execute("  LAUNCH   whatsapp ", sampleContext()) as CommandResult.Action
        assertTrue(launch.action is TerminalAction.LaunchApp)
        assertEquals("com.whatsapp", (launch.action as TerminalAction.LaunchApp).app.packageName)

        val open = engine.execute("open whatsapp", sampleContext()) as CommandResult.Action
        assertTrue(open.action is TerminalAction.LaunchApp)

        val aliasLaunch = engine.execute("wa", sampleContext()) as CommandResult.Action
        assertTrue(aliasLaunch.action is TerminalAction.LaunchApp)
        assertEquals("com.whatsapp", (aliasLaunch.action as TerminalAction.LaunchApp).app.packageName)
    }

    @Test
    fun securityAndManagementCommands_lockUnlockRemovePinInfo_work() {
        val openApp = whatsappManaged.copy(isProtected = false)
        val lock = engine.execute("lock whatsapp", sampleContext(managedApps = listOf(openApp))) as CommandResult.Action
        assertTrue(lock.action is TerminalAction.LockApp)

        val unlock = engine.execute("unlock whatsapp", sampleContext()) as CommandResult.Action
        assertTrue(unlock.action is TerminalAction.UnlockApp)

        val remove = engine.execute("remove whatsapp", sampleContext()) as CommandResult.Action
        assertTrue(remove.action is TerminalAction.RemoveApp)

        val pin = engine.execute("pin whatsapp", sampleContext()) as CommandResult.Action
        assertTrue(pin.action is TerminalAction.ChangeAppPin)

        val info = engine.execute("app info whatsapp", sampleContext()) as CommandResult.Output
        assertTrue(info.lines.any { it.text.contains("com.whatsapp") })
        assertTrue(info.lines.any { it.text.contains("PIN PROTECTED") })
    }

    @Test
    fun aliasCommands_listCreateDeleteHelp_work() {
        val list = engine.execute("alias", sampleContext()) as CommandResult.Output
        assertTrue(list.lines.any { it.text.contains("wa -> WhatsApp") })

        val create = engine.execute("alias create", sampleContext()) as CommandResult.Action
        assertTrue(create.action is TerminalAction.OpenAliasCreator)

        val delete = engine.execute("alias delete wa", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.DeleteAlias("wa"), delete.action)

        val help = engine.execute("alias help", sampleContext()) as CommandResult.Output
        assertTrue(help.lines.any { it.text.contains("ALIAS SYNTAX") })
    }

    @Test
    fun settingsCommands_andUnknownAndLongInputs_workSafely() {
        val settings = engine.execute("settings", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.SETTINGS), settings.action)

        val security = engine.execute("settings security", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.SETTINGS_SECURITY), security.action)

        val matrix = engine.execute("settings matrix", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.ToggleMatrix, matrix.action)

        val unknown = engine.execute("rm -rf /", sampleContext()) as CommandResult.Output
        assertEquals(EntryTone.ERROR, unknown.lines[0].tone)
        assertTrue(unknown.lines[0].text.contains("COMMAND NOT RECOGNIZED"))

        val tooLong = engine.execute("x".repeat(300), sampleContext()) as CommandResult.Output
        assertEquals(EntryTone.ERROR, tooLong.lines[0].tone)
        assertTrue(tooLong.lines[0].text.contains("LIMIT"))
    }

    @Test
    fun phase3HudAndTelemetryCommands_work() {
        val hud = engine.execute("hud", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.CYBER_HUD), hud.action)

        val sys = engine.execute("system", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.SYSTEM_STATUS), sys.action)

        val dev = engine.execute("device", sampleContext()) as CommandResult.Output
        assertTrue(dev.lines.any { it.text.contains("Pixel 9 Pro") })

        val sto = engine.execute("storage", sampleContext()) as CommandResult.Output
        assertTrue(sto.lines.any { it.text.contains("STORAGE CORE") })

        val mem = engine.execute("memory", sampleContext()) as CommandResult.Output
        assertTrue(mem.lines.any { it.text.contains("MEMORY CORE") })

        val home = engine.execute("home", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.HOME), home.action)

        val notifs = engine.execute("notifications", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.NOTIFICATIONS), notifs.action)
    }

    @Test
    fun phase3ControlCommands_workAndValidateArguments() {
        val ctrl = engine.execute("control", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.CONTROL_CENTER), ctrl.action)

        val ctrls = engine.execute("controls", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.CONTROL_CENTER), ctrls.action)

        val wifiInfo = engine.execute("wifi", sampleContext()) as CommandResult.Output
        assertTrue(wifiInfo.lines.any { it.text.contains("WIFI STATUS") })

        val wifiSettings = engine.execute("wifi settings", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.OpenSystemSettings(SystemSettingsTarget.WIFI), wifiSettings.action)

        val btSettings = engine.execute("bluetooth settings", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.OpenSystemSettings(SystemSettingsTarget.BLUETOOTH), btSettings.action)

        val brightInfo = engine.execute("brightness", sampleContext()) as CommandResult.Output
        assertTrue(brightInfo.lines.any { it.text.contains("BRIGHTNESS CONTROL") })

        val brightSet = engine.execute("brightness 50", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.SetBrightnessPercent(50), brightSet.action)

        val brightBad = engine.execute("brightness 999", sampleContext()) as CommandResult.Output
        assertEquals(EntryTone.ERROR, brightBad.lines[0].tone)

        val volSet = engine.execute("volume 60", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.SetVolumePercent(60), volSet.action)

        val volBad = engine.execute("volume -5", sampleContext()) as CommandResult.Output
        assertEquals(EntryTone.ERROR, volBad.lines[0].tone)

        val torch = engine.execute("torch", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.ToggleFlashlight, torch.action)

        val dnd = engine.execute("dnd", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.ToggleDnd, dnd.action)

        val airplane = engine.execute("airplane", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.OpenSystemSettings(SystemSettingsTarget.AIRPLANE_MODE), airplane.action)
    }

    @Test
    fun phase4SecurityAndPerformanceCommands_work() {
        val sec = engine.execute("security", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.SECURITY_DASHBOARD), sec.action)

        val rec = engine.execute("recovery", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.RECOVERY_CENTER), rec.action)

        val emerg = engine.execute("emergency", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.RECOVERY_CENTER), emerg.action)

        val perf = engine.execute("perf", sampleContext()) as CommandResult.Action
        assertEquals(TerminalAction.Navigate(TerminalDestination.PERFORMANCE_ENGINE), perf.action)

        val audit = engine.execute("audit", sampleContext()) as CommandResult.Output
        assertTrue(audit.lines.any { it.text.contains("SHUNYX SECURITY AUDIT") })
    }
}
