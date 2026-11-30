package com.shunyx.os.domain.command

import com.shunyx.os.core.utilities.SystemFormatters
import com.shunyx.os.domain.model.AppAlias
import com.shunyx.os.domain.model.EntryTone
import com.shunyx.os.domain.model.InstalledAppInfo
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.SystemControlSnapshot
import com.shunyx.os.domain.model.SystemSettingsTarget
import com.shunyx.os.domain.model.SystemStatusSnapshot
import com.shunyx.os.domain.model.TerminalLine
import com.shunyx.os.domain.model.UserPreferences
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

enum class TerminalDestination {
    HOME,
    APPS,
    SETTINGS,
    SETTINGS_SECURITY,
    CYBER_HUD,
    CONTROL_CENTER,
    SYSTEM_STATUS,
    NOTIFICATIONS,
    SECURITY_DASHBOARD,
    RECOVERY_CENTER,
    PERFORMANCE_ENGINE,
    FILES
}

sealed interface TerminalAction {
    data class Navigate(val destination: TerminalDestination) : TerminalAction
    data class OpenImportSetup(val app: InstalledAppInfo) : TerminalAction
    data class OpenImportPicker(val matches: List<InstalledAppInfo>) : TerminalAction
    data object OpenBulkImport : TerminalAction
    data class LaunchApp(val app: ManagedApp) : TerminalAction
    data class LockApp(val app: ManagedApp) : TerminalAction
    data class UnlockApp(val app: ManagedApp) : TerminalAction
    data class RemoveApp(val app: ManagedApp) : TerminalAction
    data class ChangeAppPin(val app: ManagedApp) : TerminalAction
    data class OpenAliasCreator(val prefillAlias: String? = null, val targetApp: ManagedApp? = null) : TerminalAction
    data class DeleteAlias(val alias: String) : TerminalAction
    data object ToggleMatrix : TerminalAction
    data class SetBrightnessPercent(val percent: Int) : TerminalAction
    data class SetVolumePercent(val percent: Int) : TerminalAction
    data object ToggleFlashlight : TerminalAction
    data object ToggleDnd : TerminalAction
    data class OpenSystemSettings(val target: SystemSettingsTarget) : TerminalAction
}

sealed interface CommandResult {
    data class Output(val lines: List<TerminalLine>) : CommandResult
    data object Clear : CommandResult
    data class Action(
        val action: TerminalAction,
        val lines: List<TerminalLine>
    ) : CommandResult

    data object Empty : CommandResult
}

data class CommandContext(
    val status: SystemStatusSnapshot,
    val nowTime: LocalTime,
    val nowDate: LocalDate,
    val use24Hour: Boolean,
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val versionName: String = "v1.0.0",
    val phaseLabel: String = "CYBER CORE / PHASE 03",
    val managedApps: List<ManagedApp> = emptyList(),
    val discoveredApps: List<InstalledAppInfo> = emptyList(),
    val aliases: List<AppAlias> = emptyList(),
    val securitySettings: SecuritySettings = SecuritySettings(),
    val preferences: UserPreferences = UserPreferences(),
    val controls: SystemControlSnapshot = SystemControlSnapshot()
)

interface CommandHandler {
    val name: String
    val aliases: List<String> get() = emptyList()
    val description: String
    fun execute(command: ParsedCommand, context: CommandContext): CommandResult
}

/**
 * Controlled local Phase 2 command interpreter.
 * Resolves built-in handlers and user-defined [AppAlias] shortcuts without
 * executing any OS shell processes.
 */
class CommandEngine(
    handlers: List<CommandHandler>
) {
    private val primaryHandlers: List<CommandHandler> = handlers
    private val registry: Map<String, CommandHandler> = buildMap {
        handlers.forEach { handler ->
            put(handler.name.lowercase(Locale.ENGLISH), handler)
            handler.aliases.forEach { alias ->
                put(alias.lowercase(Locale.ENGLISH), handler)
            }
        }
    }

    fun execute(rawInput: String, context: CommandContext): CommandResult {
        val parsed = when (val outcome = CommandParser.parseSafe(rawInput)) {
            ParseOutcome.Empty -> return CommandResult.Empty
            is ParseOutcome.TooLong -> return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: INPUT EXCEEDS ${outcome.maxLength} CHARACTER LIMIT", EntryTone.ERROR)
                )
            )
            ParseOutcome.UnsafeCharacters -> return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: UNSUPPORTED CONTROL CHARACTERS", EntryTone.ERROR)
                )
            )
            is ParseOutcome.Parsed -> outcome.command
        }

        val handler = registry[parsed.name]
        if (handler != null) {
            return handler.execute(parsed, context)
        }

        // Resolve custom user alias
        val userAlias = context.aliases.firstOrNull {
            it.enabled && it.alias.equals(parsed.name, ignoreCase = true)
        }
        if (userAlias != null) {
            val targetApp = context.managedApps.firstOrNull { it.packageName == userAlias.packageName }
            return if (targetApp == null) {
                CommandResult.Output(
                    listOf(
                        TerminalLine("ERROR: ALIAS TARGET NOT FOUND IN MANAGED APPS", EntryTone.ERROR)
                    )
                )
            } else if (!targetApp.isInstalled) {
                CommandResult.Output(
                    listOf(
                        TerminalLine("WARNING: ${targetApp.appName.uppercase(Locale.ENGLISH)} IS NOT INSTALLED", EntryTone.WARNING)
                    )
                )
            } else {
                val gateMsg = if (targetApp.isProtected) "SECURITY GATE REQUIRED..." else "LAUNCHING..."
                CommandResult.Action(
                    action = TerminalAction.LaunchApp(targetApp),
                    lines = listOf(
                        TerminalLine("ALIAS '${userAlias.alias}' -> ${targetApp.appName.uppercase(Locale.ENGLISH)}", EntryTone.ACCENT),
                        TerminalLine(gateMsg, EntryTone.SYSTEM)
                    )
                )
            }
        }

        return CommandResult.Output(
            listOf(
                TerminalLine("ERROR: COMMAND NOT RECOGNIZED", EntryTone.ERROR),
                TerminalLine("Type 'help' to view available commands.", EntryTone.SYSTEM)
            )
        )
    }

    fun supportedCommands(): List<CommandHandler> = primaryHandlers

    companion object {
        const val PROMPT = "SHUNYX@CORE:~$"

        val startupBanner: List<TerminalLine> = listOf(
            TerminalLine("SHUNYX // CYBER CORE", EntryTone.ACCENT),
            TerminalLine("SYSTEM INITIALIZED — PHASE 03 ACTIVE", EntryTone.OUTPUT),
            TerminalLine("HUD, CONTROLS & LAUNCHER READY", EntryTone.OUTPUT),
            TerminalLine("Type 'help' to view available commands.", EntryTone.SYSTEM)
        )

        fun createDefaultPhase4(): CommandEngine {
            lateinit var engine: CommandEngine
            val handlers = listOf(
                HelpCommandHandler { engine.supportedCommands() },
                ClearCommandHandler(),
                StatusCommandHandler(),
                TimeCommandHandler(),
                BatteryCommandHandler(),
                NetworkCommandHandler(),
                AboutCommandHandler(),
                VersionCommandHandler(),
                HomeCommandHandler(),
                TerminalSelfCommandHandler(),
                HudCommandHandler(),
                SystemCommandHandler(),
                DeviceCommandHandler(),
                StorageCommandHandler(),
                MemoryCommandHandler(),
                WifiCommandHandler(),
                BluetoothCommandHandler(),
                ControlCommandHandler(),
                BrightnessCommandHandler(),
                VolumeCommandHandler(),
                FlashlightCommandHandler(),
                DndCommandHandler(),
                AirplaneCommandHandler(),
                NotificationsCommandHandler(),
                FilesCommandHandler(),
                SecurityCommandHandler(),
                RecoveryCommandHandler(),
                PerformanceCommandHandler(),
                AuditCommandHandler(),
                EmergencyCommandHandler(),
                AppsCommandHandler(),
                ImportCommandHandler(),
                LaunchCommandHandler(),
                LockCommandHandler(),
                UnlockCommandHandler(),
                RemoveCommandHandler(),
                PinCommandHandler(),
                AppInfoCommandHandler(),
                AliasCommandHandler(),
                SettingsCommandHandler()
            )
            engine = CommandEngine(handlers)
            return engine
        }

        // Backwards-compatible factory aliases
        fun createDefaultPhase3(): CommandEngine = createDefaultPhase4()
        fun createDefaultPhase2(): CommandEngine = createDefaultPhase4()
        fun createDefaultPhase1(): CommandEngine = createDefaultPhase4()
    }
}

private fun findManagedApp(query: String, apps: List<ManagedApp>): List<ManagedApp> {
    val q = query.trim()
    val exact = apps.filter {
        it.appName.equals(q, ignoreCase = true) ||
            it.packageName.equals(q, ignoreCase = true) ||
            it.customAlias.equals(q, ignoreCase = true)
    }
    if (exact.isNotEmpty()) return exact
    return apps.filter {
        it.appName.contains(q, ignoreCase = true) ||
            it.packageName.contains(q, ignoreCase = true)
    }
}

private fun findInstalledApp(query: String, apps: List<InstalledAppInfo>): List<InstalledAppInfo> {
    val q = query.trim()
    val exact = apps.filter {
        it.appName.equals(q, ignoreCase = true) || it.packageName.equals(q, ignoreCase = true)
    }
    if (exact.isNotEmpty()) return exact
    return apps.filter {
        it.appName.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
    }
}

private class HelpCommandHandler(
    private val provider: () -> List<CommandHandler>
) : CommandHandler {
    override val name = "help"
    override val description = "Show available commands"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val lines = buildList {
            add(TerminalLine("SHUNYX PHASE 2 COMMANDS", EntryTone.ACCENT))
            provider().forEach { handler ->
                add(
                    TerminalLine(
                        String.format(Locale.ENGLISH, "%-10s - %s", handler.name, handler.description),
                        EntryTone.OUTPUT
                    )
                )
            }
            if (context.aliases.isNotEmpty()) {
                add(
                    TerminalLine(
                        "CUSTOM ALIASES: ${context.aliases.filter { it.enabled }.joinToString(", ") { it.alias }}",
                        EntryTone.SYSTEM
                    )
                )
            }
        }
        return CommandResult.Output(lines)
    }
}

private class ClearCommandHandler : CommandHandler {
    override val name = "clear"
    override val description = "Clear terminal output"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Clear
}

private class StatusCommandHandler : CommandHandler {
    override val name = "status"
    override val description = "Show real SHUNYX & device status"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val status = context.status
        val batterySummary = if (status.battery.isAvailable && status.battery.levelPercent != null) {
            "${status.battery.levelPercent}% (${status.battery.chargeState.label})"
        } else {
            status.battery.statusNote
        }

        val memorySummary = if (status.memory.isAvailable && status.memory.usedBytes != null && status.memory.totalBytes != null) {
            val pct = SystemFormatters.formatPercent(status.memory.usedBytes, status.memory.totalBytes)
            val pctPart = if (pct != null) " ($pct%)" else ""
            "${SystemFormatters.formatBytes(status.memory.usedBytes)} / ${SystemFormatters.formatBytes(status.memory.totalBytes)}$pctPart"
        } else {
            status.memory.statusLabel
        }

        val protectedCount = context.managedApps.count { it.isProtected }

        return CommandResult.Output(
            listOf(
                TerminalLine("SYSTEM STATUS", EntryTone.ACCENT),
                TerminalLine("Device   : ${status.device.manufacturer} ${status.device.model}".trim()),
                TerminalLine("Platform : Android ${status.device.androidRelease} (SDK ${status.device.sdkInt})"),
                TerminalLine("Uptime   : ${SystemFormatters.formatUptime(status.device.uptimeMillis)}"),
                TerminalLine("Battery  : $batterySummary"),
                TerminalLine("Network  : ${status.network.connectivityState.label} [${status.network.transportType.label}]"),
                TerminalLine("Local IP : ${status.network.ipDisplayLabel}"),
                TerminalLine("Memory   : $memorySummary"),
                TerminalLine("CPU Stat : ${status.cpu.telemetryStatus}", EntryTone.SYSTEM),
                TerminalLine("Imported : ${context.managedApps.size} apps ($protectedCount protected)"),
                TerminalLine("Aliases  : ${context.aliases.size} active"),
                TerminalLine("Master   : ${if (context.securitySettings.masterPinConfigured) "CONFIGURED" else "NOT CONFIGURED"}")
            )
        )
    }
}

private class TimeCommandHandler : CommandHandler {
    override val name = "time"
    override val description = "Show current system time"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val formattedTime = SystemFormatters.formatClockTime(
            time = context.nowTime,
            use24Hour = context.use24Hour,
            includeSeconds = true
        )
        val formattedDate = SystemFormatters.formatClockDate(context.nowDate)
        return CommandResult.Output(
            listOf(
                TerminalLine("SYSTEM CLOCK", EntryTone.ACCENT),
                TerminalLine("Time     : $formattedTime"),
                TerminalLine("Date     : $formattedDate"),
                TerminalLine("Format   : ${if (context.use24Hour) "24-HOUR" else "12-HOUR"}"),
                TerminalLine("Timezone : ${context.zoneId.id}", EntryTone.SYSTEM)
            )
        )
    }
}

private class BatteryCommandHandler : CommandHandler {
    override val name = "battery"
    override val description = "Display battery telemetry"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val b = context.status.battery
        if (!b.isAvailable) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("BATTERY STATUS", EntryTone.ACCENT),
                    TerminalLine("Status : ${b.statusNote}", EntryTone.WARNING)
                )
            )
        }
        val levelStr = b.levelPercent?.let { "$it%" } ?: "UNAVAILABLE"
        val tempStr = b.temperatureCelsius?.let { String.format(Locale.ENGLISH, "%.1f°C", it) } ?: "UNAVAILABLE"
        return CommandResult.Output(
            listOf(
                TerminalLine("BATTERY STATUS", EntryTone.ACCENT),
                TerminalLine("Level   : $levelStr"),
                TerminalLine("State   : ${b.chargeState.label}"),
                TerminalLine("Source  : ${b.plugType.label}"),
                TerminalLine("Health  : ${b.health.label}"),
                TerminalLine("Temp    : $tempStr")
            )
        )
    }
}

private class NetworkCommandHandler : CommandHandler {
    override val name = "network"
    override val description = "Display network & IP info"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val n = context.status.network
        return CommandResult.Output(
            listOf(
                TerminalLine("NETWORK STATUS", EntryTone.ACCENT),
                TerminalLine("Link      : ${n.connectivityState.label}"),
                TerminalLine("Transport : ${n.transportType.label}"),
                TerminalLine("Wi-Fi     : ${n.wifiStatus.label}"),
                TerminalLine("Local IP  : ${n.ipDisplayLabel}")
            )
        )
    }
}

private class AboutCommandHandler : CommandHandler {
    override val name = "about"
    override val description = "Show SHUNYX OS information"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val d = context.status.device
        return CommandResult.Output(
            listOf(
                TerminalLine("SHUNYX OS", EntryTone.ACCENT),
                TerminalLine("Tagline  : CONTROL YOUR DIGITAL WORLD."),
                TerminalLine("Build    : ${context.versionName} (${context.phaseLabel})"),
                TerminalLine("Platform : Android ${d.androidRelease} (SDK ${d.sdkInt})"),
                TerminalLine("ABI      : ${d.architecture}"),
                TerminalLine("Engine   : Controlled Local Command Parser (No OS Shell)", EntryTone.SYSTEM),
                TerminalLine("Security : Keystore AES-GCM + Salted PBKDF2-HMAC-SHA256", EntryTone.SYSTEM)
            )
        )
    }
}

private class VersionCommandHandler : CommandHandler {
    override val name = "version"
    override val description = "Show installed SHUNYX version"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        return CommandResult.Output(
            listOf(
                TerminalLine("SHUNYX OS ${context.versionName}", EntryTone.ACCENT),
                TerminalLine(context.phaseLabel, EntryTone.OUTPUT)
            )
        )
    }
}

private class AppsCommandHandler : CommandHandler {
    override val name = "apps"
    override val description = "Manage & list apps (apps [list|available|search <q>|open])"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val sub = command.args.firstOrNull()?.lowercase(Locale.ENGLISH)
        return when (sub) {
            null, "list" -> {
                if (context.managedApps.isEmpty()) {
                    CommandResult.Output(
                        listOf(
                            TerminalLine("IMPORTED APPS (0)", EntryTone.ACCENT),
                            TerminalLine("No applications imported yet.", EntryTone.SYSTEM),
                            TerminalLine("Use 'import <app>' or 'import all apps'.", EntryTone.SYSTEM)
                        )
                    )
                } else {
                    val lines = buildList {
                        add(TerminalLine("IMPORTED APPS (${context.managedApps.size})", EntryTone.ACCENT))
                        context.managedApps.forEach { app ->
                            val sec = if (app.isProtected) "LOCKED" else "OPEN"
                            val installed = if (app.isInstalled) "" else " [NOT INSTALLED]"
                            val aliasStr = app.customAlias?.let { " (alias: $it)" } ?: ""
                            add(TerminalLine("• ${app.appName} [$sec]$aliasStr$installed"))
                        }
                    }
                    CommandResult.Output(lines)
                }
            }
            "available" -> {
                if (context.discoveredApps.isEmpty()) {
                    CommandResult.Output(
                        listOf(
                            TerminalLine("AVAILABLE APPS (0)", EntryTone.ACCENT),
                            TerminalLine("No launchable external apps discovered.", EntryTone.WARNING)
                        )
                    )
                } else {
                    val importedSet = context.managedApps.map { it.packageName }.toSet()
                    val preview = context.discoveredApps.take(25)
                    val lines = buildList {
                        add(TerminalLine("DISCOVERABLE APPS (${context.discoveredApps.size})", EntryTone.ACCENT))
                        preview.forEach { app ->
                            val tag = if (app.packageName in importedSet) "IMPORTED" else "READY"
                            add(TerminalLine("• ${app.appName} (${app.packageName}) [$tag]"))
                        }
                        if (context.discoveredApps.size > preview.size) {
                            add(
                                TerminalLine(
                                    "...and ${context.discoveredApps.size - preview.size} more. Use 'apps search <query>'.",
                                    EntryTone.SYSTEM
                                )
                            )
                        }
                    }
                    CommandResult.Output(lines)
                }
            }
            "search" -> {
                val query = command.args.drop(1).joinToString(" ").trim()
                if (query.isEmpty()) {
                    CommandResult.Output(
                        listOf(
                            TerminalLine("ERROR: MISSING ARGUMENT", EntryTone.ERROR),
                            TerminalLine("Usage: apps search <query>", EntryTone.SYSTEM)
                        )
                    )
                } else {
                    val matches = findInstalledApp(query, context.discoveredApps)
                    if (matches.isEmpty()) {
                        CommandResult.Output(
                            listOf(TerminalLine("NO APPS MATCHING '$query'", EntryTone.WARNING))
                        )
                    } else {
                        val importedSet = context.managedApps.map { it.packageName }.toSet()
                        val lines = buildList {
                            add(TerminalLine("SEARCH RESULTS (${matches.size})", EntryTone.ACCENT))
                            matches.take(15).forEach { app ->
                                val tag = if (app.packageName in importedSet) "IMPORTED" else "AVAILABLE"
                                add(TerminalLine("• ${app.appName} (${app.packageName}) [$tag]"))
                            }
                        }
                        CommandResult.Output(lines)
                    }
                }
            }
            "open", "ui", "manager" -> {
                CommandResult.Action(
                    action = TerminalAction.Navigate(TerminalDestination.APPS),
                    lines = listOf(TerminalLine("OPENING APPLICATION CONTROL CENTER...", EntryTone.ACCENT))
                )
            }
            else -> {
                CommandResult.Output(
                    listOf(
                        TerminalLine("ERROR: UNKNOWN SUBCOMMAND '$sub'", EntryTone.ERROR),
                        TerminalLine("Usage: apps [list | available | search <query> | open]", EntryTone.SYSTEM)
                    )
                )
            }
        }
    }
}

private class ImportCommandHandler : CommandHandler {
    override val name = "import"
    override val description = "Import app or all apps (import <app> | import all apps)"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        if (command.args.isEmpty()) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: MISSING ARGUMENT", EntryTone.ERROR),
                    TerminalLine("Usage: import <app_name> | import all apps", EntryTone.SYSTEM)
                )
            )
        }

        val fullArg = command.args.joinToString(" ").trim()
        if (fullArg.equals("all apps", ignoreCase = true) || fullArg.equals("all", ignoreCase = true)) {
            return CommandResult.Action(
                action = TerminalAction.OpenBulkImport,
                lines = listOf(
                    TerminalLine("INITIALIZING BULK IMPORT WORKFLOW...", EntryTone.ACCENT),
                    TerminalLine("DISCOVERED ELIGIBLE APPS: ${context.discoveredApps.size}", EntryTone.OUTPUT)
                )
            )
        }

        val matches = findInstalledApp(fullArg, context.discoveredApps)
        if (matches.isEmpty()) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: APP NOT FOUND", EntryTone.ERROR),
                    TerminalLine("No installed launchable app matched '$fullArg'.", EntryTone.SYSTEM)
                )
            )
        }

        val importedPackages = context.managedApps.map { it.packageName }.toSet()
        if (matches.size == 1) {
            val target = matches.first()
            if (target.packageName in importedPackages) {
                return CommandResult.Output(
                    listOf(
                        TerminalLine("ERROR: APP ALREADY IMPORTED", EntryTone.WARNING),
                        TerminalLine("APPLICATION: ${target.appName} (${target.packageName})", EntryTone.OUTPUT)
                    )
                )
            }
            return CommandResult.Action(
                action = TerminalAction.OpenImportSetup(target),
                lines = listOf(
                    TerminalLine("SEARCHING INSTALLED APPLICATIONS...", EntryTone.SYSTEM),
                    TerminalLine("MATCH FOUND", EntryTone.ACCENT),
                    TerminalLine("APPLICATION: ${target.appName}"),
                    TerminalLine("PACKAGE: ${target.packageName}"),
                    TerminalLine("IMPORT STATUS: READY"),
                    TerminalLine("SECURITY: CONFIGURATION REQUIRED", EntryTone.WARNING)
                )
            )
        }

        val unimported = matches.filterNot { it.packageName in importedPackages }
        if (unimported.isEmpty()) {
            return CommandResult.Output(
                listOf(TerminalLine("ERROR: ALL MATCHING APPS ARE ALREADY IMPORTED", EntryTone.WARNING))
            )
        }

        val lines = buildList {
            add(TerminalLine("MULTIPLE MATCHES FOUND (${unimported.size})", EntryTone.WARNING))
            unimported.take(6).forEach { app ->
                add(TerminalLine("• ${app.appName} (${app.packageName})"))
            }
            add(TerminalLine("OPENING SELECTION DIALOG...", EntryTone.ACCENT))
        }
        return CommandResult.Action(
            action = TerminalAction.OpenImportPicker(unimported),
            lines = lines
        )
    }
}

private class LaunchCommandHandler : CommandHandler {
    override val name = "launch"
    override val aliases = listOf("open")
    override val description = "Launch an imported app (launch <app> | open <app>)"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val query = command.args.joinToString(" ").trim().trim('"', '\'')
        if (query.isEmpty()) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: MISSING ARGUMENT", EntryTone.ERROR),
                    TerminalLine("Usage: launch <app_name>", EntryTone.SYSTEM)
                )
            )
        }

        val matches = findManagedApp(query, context.managedApps)
        if (matches.isEmpty()) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: APP NOT FOUND IN IMPORTED APPS", EntryTone.ERROR),
                    TerminalLine("Run 'import $query' first.", EntryTone.SYSTEM)
                )
            )
        }

        val target = matches.first()
        if (!target.isInstalled) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("WARNING: APPLICATION NOT INSTALLED", EntryTone.WARNING),
                    TerminalLine("${target.appName} was removed externally.", EntryTone.SYSTEM)
                )
            )
        }

        return CommandResult.Action(
            action = TerminalAction.LaunchApp(target),
            lines = listOf(
                TerminalLine(
                    if (target.isProtected) {
                        "SECURITY GATE REQUIRED FOR ${target.appName.uppercase(Locale.ENGLISH)}..."
                    } else {
                        "LAUNCHING ${target.appName.uppercase(Locale.ENGLISH)}..."
                    },
                    EntryTone.ACCENT
                )
            )
        )
    }
}

private class LockCommandHandler : CommandHandler {
    override val name = "lock"
    override val description = "Enable PIN protection (lock <app>)"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val query = command.args.joinToString(" ").trim().trim('"', '\'')
        if (query.isEmpty()) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: MISSING ARGUMENT", EntryTone.ERROR),
                    TerminalLine("Usage: lock <app_name>", EntryTone.SYSTEM)
                )
            )
        }
        val target = findManagedApp(query, context.managedApps).firstOrNull()
            ?: return CommandResult.Output(
                listOf(TerminalLine("ERROR: APP NOT FOUND IN MANAGED APPS", EntryTone.ERROR))
            )

        if (target.isProtected) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("${target.appName.uppercase(Locale.ENGLISH)} IS ALREADY PROTECTED", EntryTone.WARNING),
                    TerminalLine("Use 'pin ${target.appName}' to update PIN.", EntryTone.SYSTEM)
                )
            )
        }

        return CommandResult.Action(
            action = TerminalAction.LockApp(target),
            lines = listOf(
                TerminalLine("OPENING PIN SETUP FOR ${target.appName.uppercase(Locale.ENGLISH)}...", EntryTone.ACCENT)
            )
        )
    }
}

private class UnlockCommandHandler : CommandHandler {
    override val name = "unlock"
    override val description = "Disable protection (unlock <app>)"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val query = command.args.joinToString(" ").trim().trim('"', '\'')
        if (query.isEmpty()) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: MISSING ARGUMENT", EntryTone.ERROR),
                    TerminalLine("Usage: unlock <app_name>", EntryTone.SYSTEM)
                )
            )
        }
        val target = findManagedApp(query, context.managedApps).firstOrNull()
            ?: return CommandResult.Output(
                listOf(TerminalLine("ERROR: APP NOT FOUND IN MANAGED APPS", EntryTone.ERROR))
            )

        if (!target.isProtected) {
            return CommandResult.Output(
                listOf(TerminalLine("${target.appName.uppercase(Locale.ENGLISH)} IS ALREADY UNPROTECTED", EntryTone.SYSTEM))
            )
        }

        return CommandResult.Action(
            action = TerminalAction.UnlockApp(target),
            lines = listOf(
                TerminalLine("MASTER AUTHORIZATION REQUIRED TO UNLOCK ${target.appName.uppercase(Locale.ENGLISH)}...", EntryTone.WARNING)
            )
        )
    }
}

private class RemoveCommandHandler : CommandHandler {
    override val name = "remove"
    override val description = "Remove app from SHUNYX (remove <app>)"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val query = command.args.joinToString(" ").trim().trim('"', '\'')
        if (query.isEmpty()) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: MISSING ARGUMENT", EntryTone.ERROR),
                    TerminalLine("Usage: remove <app_name>", EntryTone.SYSTEM)
                )
            )
        }
        val target = findManagedApp(query, context.managedApps).firstOrNull()
            ?: return CommandResult.Output(
                listOf(TerminalLine("ERROR: APP NOT FOUND IN MANAGED APPS", EntryTone.ERROR))
            )

        return CommandResult.Action(
            action = TerminalAction.RemoveApp(target),
            lines = listOf(
                TerminalLine(
                    if (target.isProtected) {
                        "MASTER AUTHORIZATION REQUIRED TO REMOVE ${target.appName.uppercase(Locale.ENGLISH)}..."
                    } else {
                        "CONFIRMING REMOVAL OF ${target.appName.uppercase(Locale.ENGLISH)} FROM SHUNYX..."
                    },
                    EntryTone.WARNING
                )
            )
        )
    }
}

private class PinCommandHandler : CommandHandler {
    override val name = "pin"
    override val description = "Set or change app PIN (pin <app>)"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val query = command.args.joinToString(" ").trim().trim('"', '\'')
        if (query.isEmpty()) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: MISSING ARGUMENT", EntryTone.ERROR),
                    TerminalLine("Usage: pin <app_name>", EntryTone.SYSTEM)
                )
            )
        }
        val target = findManagedApp(query, context.managedApps).firstOrNull()
            ?: return CommandResult.Output(
                listOf(TerminalLine("ERROR: APP NOT FOUND IN MANAGED APPS", EntryTone.ERROR))
            )

        return CommandResult.Action(
            action = TerminalAction.ChangeAppPin(target),
            lines = listOf(
                TerminalLine("OPENING PIN CONFIGURATION FOR ${target.appName.uppercase(Locale.ENGLISH)}...", EntryTone.ACCENT)
            )
        )
    }
}

private class AppInfoCommandHandler : CommandHandler {
    override val name = "app"
    override val description = "Inspect managed app (app info <app>)"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val sub = command.args.firstOrNull()?.lowercase(Locale.ENGLISH)
        if (sub != "info" || command.args.size < 2) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: INVALID SYNTAX", EntryTone.ERROR),
                    TerminalLine("Usage: app info <app_name>", EntryTone.SYSTEM)
                )
            )
        }
        val query = command.args.drop(1).joinToString(" ").trim()
        val target = findManagedApp(query, context.managedApps).firstOrNull()
            ?: return CommandResult.Output(
                listOf(TerminalLine("ERROR: APP NOT FOUND IN MANAGED APPS", EntryTone.ERROR))
            )

        val aliases = context.aliases.filter { it.packageName == target.packageName }.joinToString(", ") { it.alias }
        return CommandResult.Output(
            listOf(
                TerminalLine("APPLICATION DETAILS", EntryTone.ACCENT),
                TerminalLine("Name      : ${target.appName}"),
                TerminalLine("Package   : ${target.packageName}"),
                TerminalLine("Imported  : YES"),
                TerminalLine("Installed : ${if (target.isInstalled) "YES" else "NO (REMOVED EXTERNALLY)"}"),
                TerminalLine("Security  : ${if (target.isProtected) "PIN PROTECTED" else "UNPROTECTED"}"),
                TerminalLine("Aliases   : ${aliases.ifBlank { "NONE" }}")
            )
        )
    }
}

private class AliasCommandHandler : CommandHandler {
    override val name = "alias"
    override val description = "Manage custom aliases (alias [create|delete|help])"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val sub = command.args.firstOrNull()?.lowercase(Locale.ENGLISH)
        return when (sub) {
            null, "list" -> {
                if (context.aliases.isEmpty()) {
                    CommandResult.Output(
                        listOf(
                            TerminalLine("CUSTOM ALIASES (0)", EntryTone.ACCENT),
                            TerminalLine("No custom aliases configured.", EntryTone.SYSTEM),
                            TerminalLine("Run 'alias create' or 'alias help'.", EntryTone.SYSTEM)
                        )
                    )
                } else {
                    val appMap = context.managedApps.associateBy { it.packageName }
                    val lines = buildList {
                        add(TerminalLine("CUSTOM ALIASES (${context.aliases.size})", EntryTone.ACCENT))
                        context.aliases.forEach { alias ->
                            val appName = appMap[alias.packageName]?.appName ?: alias.packageName
                            add(TerminalLine("• ${alias.alias} -> $appName (${alias.packageName})"))
                        }
                    }
                    CommandResult.Output(lines)
                }
            }
            "help" -> CommandResult.Output(
                listOf(
                    TerminalLine("ALIAS SYNTAX", EntryTone.ACCENT),
                    TerminalLine("alias               - List all custom aliases"),
                    TerminalLine("alias create        - Open alias creation workflow"),
                    TerminalLine("alias delete <name> - Delete an existing alias"),
                    TerminalLine("Rules: 1-24 chars (a-z, 0-9, '_', '-'), no reserved commands.", EntryTone.SYSTEM)
                )
            )
            "create" -> {
                val prefill = command.args.getOrNull(1)
                val appQuery = command.args.drop(2).joinToString(" ").trim()
                val targetApp = if (appQuery.isNotEmpty()) {
                    findManagedApp(appQuery, context.managedApps).firstOrNull()
                } else {
                    null
                }
                CommandResult.Action(
                    action = TerminalAction.OpenAliasCreator(prefillAlias = prefill, targetApp = targetApp),
                    lines = listOf(TerminalLine("OPENING ALIAS CREATOR...", EntryTone.ACCENT))
                )
            }
            "delete" -> {
                val target = command.args.getOrNull(1)?.trim()
                if (target.isNullOrEmpty()) {
                    CommandResult.Output(
                        listOf(
                            TerminalLine("ERROR: MISSING ARGUMENT", EntryTone.ERROR),
                            TerminalLine("Usage: alias delete <alias_name>", EntryTone.SYSTEM)
                        )
                    )
                } else {
                    CommandResult.Action(
                        action = TerminalAction.DeleteAlias(target),
                        lines = listOf(TerminalLine("DELETING ALIAS '$target'...", EntryTone.SYSTEM))
                    )
                }
            }
            else -> CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: UNKNOWN ALIAS SUBCOMMAND '$sub'", EntryTone.ERROR),
                    TerminalLine("Type 'alias help' for syntax.", EntryTone.SYSTEM)
                )
            )
        }
    }
}

private class SettingsCommandHandler : CommandHandler {
    override val name = "settings"
    override val description = "Open settings (settings [security|matrix])"

    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        return when (val sub = command.args.firstOrNull()?.lowercase(Locale.ENGLISH)) {
            null -> CommandResult.Action(
                action = TerminalAction.Navigate(TerminalDestination.SETTINGS),
                lines = listOf(TerminalLine("OPENING SYSTEM SETTINGS...", EntryTone.ACCENT))
            )
            "security" -> CommandResult.Action(
                action = TerminalAction.Navigate(TerminalDestination.SETTINGS_SECURITY),
                lines = listOf(TerminalLine("OPENING SECURITY SETTINGS...", EntryTone.ACCENT))
            )
            "matrix" -> {
                val nextState = !context.preferences.matrixEnabled
                CommandResult.Action(
                    action = TerminalAction.ToggleMatrix,
                    lines = listOf(
                        TerminalLine(
                            "MATRIX EFFECTS -> ${if (nextState) "ENABLED" else "DISABLED"}",
                            EntryTone.ACCENT
                        )
                    )
                )
            }
            else -> CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: UNKNOWN SETTINGS SUBCOMMAND '$sub'", EntryTone.ERROR),
                    TerminalLine("Usage: settings [security | matrix]", EntryTone.SYSTEM)
                )
            )
        }
    }
}

private class HomeCommandHandler : CommandHandler {
    override val name = "home"
    override val description = "Open Home dashboard"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.Navigate(TerminalDestination.HOME),
            lines = listOf(TerminalLine("OPENING HOME DASHBOARD...", EntryTone.ACCENT))
        )
}

private class TerminalSelfCommandHandler : CommandHandler {
    override val name = "terminal"
    override val description = "Focus Terminal interface"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Output(listOf(TerminalLine("TERMINAL SESSION ACTIVE", EntryTone.ACCENT)))
}

private class HudCommandHandler : CommandHandler {
    override val name = "hud"
    override val description = "Open Cyber HUD monitor"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.Navigate(TerminalDestination.CYBER_HUD),
            lines = listOf(TerminalLine("OPENING SHUNYX // CYBER HUD...", EntryTone.ACCENT))
        )
}

private class SystemCommandHandler : CommandHandler {
    override val name = "system"
    override val description = "Open detailed System Status"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.Navigate(TerminalDestination.SYSTEM_STATUS),
            lines = listOf(TerminalLine("OPENING SYSTEM STATUS MONITOR...", EntryTone.ACCENT))
        )
}

private class DeviceCommandHandler : CommandHandler {
    override val name = "device"
    override val description = "Display device hardware & OS info"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val d = context.status.device
        val res = if (d.screenWidthPx > 0 && d.screenHeightPx > 0) {
            "${d.screenWidthPx}x${d.screenHeightPx} (${d.densityDpi} dpi)"
        } else {
            "UNAVAILABLE"
        }
        return CommandResult.Output(
            listOf(
                TerminalLine("DEVICE CORE", EntryTone.ACCENT),
                TerminalLine("Model      : ${d.manufacturer} ${d.model}".trim()),
                TerminalLine("Android    : ${d.androidRelease} (SDK ${d.sdkInt})"),
                TerminalLine("Arch       : ${d.architecture}"),
                TerminalLine("Display    : $res"),
                TerminalLine("Uptime     : ${SystemFormatters.formatUptime(d.uptimeMillis)}")
            )
        )
    }
}

private class StorageCommandHandler : CommandHandler {
    override val name = "storage"
    override val description = "Display internal storage usage"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val s = context.status.storage
        if (!s.isAvailable || s.totalBytes == null || s.usedBytes == null) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("STORAGE CORE", EntryTone.ACCENT),
                    TerminalLine("Status : ${s.statusLabel}", EntryTone.WARNING)
                )
            )
        }
        val free = (s.totalBytes - s.usedBytes).coerceAtLeast(0L)
        val pct = SystemFormatters.formatPercent(s.usedBytes, s.totalBytes)
        return CommandResult.Output(
            listOf(
                TerminalLine("STORAGE CORE", EntryTone.ACCENT),
                TerminalLine("Used  : ${SystemFormatters.formatBytes(s.usedBytes)} (${pct ?: 0}%)"),
                TerminalLine("Free  : ${SystemFormatters.formatBytes(free)}"),
                TerminalLine("Total : ${SystemFormatters.formatBytes(s.totalBytes)}")
            )
        )
    }
}

private class MemoryCommandHandler : CommandHandler {
    override val name = "memory"
    override val description = "Display RAM usage status"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val m = context.status.memory
        if (!m.isAvailable || m.totalBytes == null || m.usedBytes == null) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("MEMORY CORE", EntryTone.ACCENT),
                    TerminalLine("Status : ${m.statusLabel}", EntryTone.WARNING)
                )
            )
        }
        val avail = (m.totalBytes - m.usedBytes).coerceAtLeast(0L)
        val pct = SystemFormatters.formatPercent(m.usedBytes, m.totalBytes)
        return CommandResult.Output(
            listOf(
                TerminalLine("MEMORY CORE", EntryTone.ACCENT),
                TerminalLine("Used      : ${SystemFormatters.formatBytes(m.usedBytes)} (${pct ?: 0}%)"),
                TerminalLine("Available : ${SystemFormatters.formatBytes(avail)}"),
                TerminalLine("Total     : ${SystemFormatters.formatBytes(m.totalBytes)}"),
                TerminalLine("Pressure  : ${if (m.isLowMemory) "LOW MEMORY" else "NOMINAL"}")
            )
        )
    }
}

private class WifiCommandHandler : CommandHandler {
    override val name = "wifi"
    override val description = "Show Wi-Fi status (wifi [settings])"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val sub = command.args.firstOrNull()?.lowercase(Locale.ENGLISH)
        if (sub == "settings" || sub == "open" || sub == "panel") {
            return CommandResult.Action(
                action = TerminalAction.OpenSystemSettings(SystemSettingsTarget.WIFI),
                lines = listOf(TerminalLine("OPENING ANDROID WI-FI PANEL...", EntryTone.ACCENT))
            )
        }
        val n = context.status.network
        return CommandResult.Output(
            listOf(
                TerminalLine("[SYSTEM] WIFI STATUS", EntryTone.ACCENT),
                TerminalLine("STATE  : ${context.controls.wifiState.label}"),
                TerminalLine("LINK   : ${n.wifiStatus.label}"),
                TerminalLine("SSID   : ${n.ssid ?: "RESTRICTED (NO LOCATION)"}"),
                TerminalLine("IP     : ${n.ipDisplayLabel}"),
                TerminalLine("ACTION : Run 'wifi settings' to open Android Wi-Fi panel.", EntryTone.SYSTEM)
            )
        )
    }
}

private class BluetoothCommandHandler : CommandHandler {
    override val name = "bluetooth"
    override val description = "Show Bluetooth status (bluetooth [settings])"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val sub = command.args.firstOrNull()?.lowercase(Locale.ENGLISH)
        if (sub == "settings" || sub == "open") {
            return CommandResult.Action(
                action = TerminalAction.OpenSystemSettings(SystemSettingsTarget.BLUETOOTH),
                lines = listOf(TerminalLine("OPENING ANDROID BLUETOOTH SETTINGS...", EntryTone.ACCENT))
            )
        }
        return CommandResult.Output(
            listOf(
                TerminalLine("[SYSTEM] BLUETOOTH STATUS", EntryTone.ACCENT),
                TerminalLine("STATE  : ${context.controls.bluetoothState.label}"),
                TerminalLine("ACTION : Run 'bluetooth settings' to manage Bluetooth.", EntryTone.SYSTEM)
            )
        )
    }
}

private class ControlCommandHandler : CommandHandler {
    override val name = "control"
    override val aliases = listOf("controls")
    override val description = "Open Cyber Control Center"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.Navigate(TerminalDestination.CONTROL_CENTER),
            lines = listOf(TerminalLine("OPENING SHUNYX CONTROL CENTER...", EntryTone.ACCENT))
        )
}

private class BrightnessCommandHandler : CommandHandler {
    override val name = "brightness"
    override val description = "Inspect or set brightness (brightness [0-100])"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val arg = command.args.firstOrNull()
        if (arg == null) {
            val b = context.controls.brightness
            return CommandResult.Output(
                listOf(
                    TerminalLine("BRIGHTNESS CONTROL", EntryTone.ACCENT),
                    TerminalLine("Level : ${b.percent}% (${b.currentValue}/${b.maxValue})"),
                    TerminalLine("Scope : ${b.scope.label}"),
                    TerminalLine("Perm  : ${if (b.hasWriteSettingsPermission) "WRITE_SETTINGS GRANTED" else "PERMISSION REQUIRED"}")
                )
            )
        }
        val pct = arg.toIntOrNull()
        if (pct == null || pct !in 0..100) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: INVALID BRIGHTNESS VALUE '$arg'", EntryTone.ERROR),
                    TerminalLine("Usage: brightness <0-100>", EntryTone.SYSTEM)
                )
            )
        }
        return CommandResult.Action(
            action = TerminalAction.SetBrightnessPercent(pct),
            lines = listOf(TerminalLine("REQUESTING BRIGHTNESS -> $pct%...", EntryTone.ACCENT))
        )
    }
}

private class VolumeCommandHandler : CommandHandler {
    override val name = "volume"
    override val description = "Inspect or set media volume (volume [0-100])"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val arg = command.args.firstOrNull()
        if (arg == null) {
            val v = context.controls.volume
            return CommandResult.Output(
                listOf(
                    TerminalLine("VOLUME CONTROL", EntryTone.ACCENT),
                    TerminalLine("Media : ${v.mediaPercent}% (${v.mediaCurrent}/${v.mediaMax})"),
                    TerminalLine("Muted : ${if (v.isMuted) "YES" else "NO"}")
                )
            )
        }
        val pct = arg.toIntOrNull()
        if (pct == null || pct !in 0..100) {
            return CommandResult.Output(
                listOf(
                    TerminalLine("ERROR: INVALID VOLUME VALUE '$arg'", EntryTone.ERROR),
                    TerminalLine("Usage: volume <0-100>", EntryTone.SYSTEM)
                )
            )
        }
        return CommandResult.Action(
            action = TerminalAction.SetVolumePercent(pct),
            lines = listOf(TerminalLine("SETTING MEDIA VOLUME -> $pct%...", EntryTone.ACCENT))
        )
    }
}

private class FlashlightCommandHandler : CommandHandler {
    override val name = "flashlight"
    override val aliases = listOf("torch")
    override val description = "Toggle device flashlight/torch"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.ToggleFlashlight,
            lines = listOf(TerminalLine("TOGGLING FLASHLIGHT HARDWARE...", EntryTone.ACCENT))
        )
}

private class DndCommandHandler : CommandHandler {
    override val name = "dnd"
    override val description = "Inspect or toggle Do Not Disturb"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.ToggleDnd,
            lines = listOf(
                TerminalLine("DND STATE: ${context.controls.dndState.label}", EntryTone.ACCENT),
                TerminalLine("PROCESSING DND ACTION...", EntryTone.SYSTEM)
            )
        )
}

private class AirplaneCommandHandler : CommandHandler {
    override val name = "airplane"
    override val description = "Show Airplane Mode status & open settings"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.OpenSystemSettings(SystemSettingsTarget.AIRPLANE_MODE),
            lines = listOf(
                TerminalLine("AIRPLANE MODE : ${context.controls.airplaneMode.label}", EntryTone.ACCENT),
                TerminalLine("SYSTEM RESTRICTION: Android blocks direct toggle; opening settings.", EntryTone.WARNING)
            )
        )
}

private class NotificationsCommandHandler : CommandHandler {
    override val name = "notifications"
    override val description = "Open SHUNYX Notification Center"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.Navigate(TerminalDestination.NOTIFICATIONS),
            lines = listOf(TerminalLine("OPENING CYBER NOTIFICATION CENTER...", EntryTone.ACCENT))
        )
}

private class FilesCommandHandler : CommandHandler {
    override val name = "files"
    override val aliases = listOf("media", "vault")
    override val description = "Open SHUNYX Files, Images & Videos Vault"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.Navigate(TerminalDestination.FILES),
            lines = listOf(TerminalLine("OPENING FILES // MEDIA VAULT...", EntryTone.ACCENT))
        )
}

private class SecurityCommandHandler : CommandHandler {
    override val name = "security"
    override val description = "Open Security Engine Dashboard"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.Navigate(TerminalDestination.SECURITY_DASHBOARD),
            lines = listOf(TerminalLine("OPENING SHUNYX // SECURITY ENGINE...", EntryTone.ACCENT))
        )
}

private class RecoveryCommandHandler : CommandHandler {
    override val name = "recovery"
    override val description = "Open Recovery Center"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.Navigate(TerminalDestination.RECOVERY_CENTER),
            lines = listOf(TerminalLine("OPENING SHUNYX // RECOVERY CENTER...", EntryTone.WARNING))
        )
}

private class PerformanceCommandHandler : CommandHandler {
    override val name = "performance"
    override val aliases = listOf("perf")
    override val description = "Open Performance & Battery Engine"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.Navigate(TerminalDestination.PERFORMANCE_ENGINE),
            lines = listOf(TerminalLine("OPENING SHUNYX // PERFORMANCE ENGINE...", EntryTone.ACCENT))
        )
}

private class AuditCommandHandler : CommandHandler {
    override val name = "audit"
    override val description = "Display live security & power audit summary"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult {
        val protectedCount = context.managedApps.count { it.isProtected }
        val policy = context.securitySettings.protectionPolicy
        return CommandResult.Output(
            listOf(
                TerminalLine("SHUNYX SECURITY AUDIT", EntryTone.ACCENT),
                TerminalLine("Master PIN     : ${if (context.securitySettings.masterPinConfigured) "CONFIGURED" else "NOT SET"}"),
                TerminalLine("Protected Apps : $protectedCount / ${context.managedApps.size}"),
                TerminalLine("Bg Session Lock: ${if (policy.lockOnBackground) "ENABLED" else "DISABLED"}"),
                TerminalLine("Fresh Auth L3  : ${if (policy.requireFreshAuthForCriticalActions) "ENFORCED" else "RELAXED"}"),
                TerminalLine("Matrix Power   : ${context.preferences.matrixPowerMode.label}"),
                TerminalLine("Battery Profile: ${if (context.preferences.batterySaverProfileEnabled) "SAVER ACTIVE" else "STANDARD"}"),
                TerminalLine("Run 'security' for full permission & integrity dashboard.", EntryTone.SYSTEM)
            )
        )
    }
}

private class EmergencyCommandHandler : CommandHandler {
    override val name = "emergency"
    override val description = "Open Emergency Access & Safe Mode"
    override fun execute(command: ParsedCommand, context: CommandContext): CommandResult =
        CommandResult.Action(
            action = TerminalAction.Navigate(TerminalDestination.RECOVERY_CENTER),
            lines = listOf(TerminalLine("OPENING EMERGENCY ACCESS & RECOVERY...", EntryTone.WARNING))
        )
}
