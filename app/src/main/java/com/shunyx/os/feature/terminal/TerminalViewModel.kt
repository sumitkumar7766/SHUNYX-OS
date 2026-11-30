package com.shunyx.os.feature.terminal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shunyx.os.BuildConfig
import com.shunyx.os.core.utilities.SystemFormatters
import com.shunyx.os.data.apps.AliasRepository
import com.shunyx.os.data.apps.ApplicationDiscoveryRepository
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.data.preferences.SettingsRepository
import com.shunyx.os.data.system.SystemControlRepository
import com.shunyx.os.data.system.SystemStatusRepository
import com.shunyx.os.domain.command.CommandContext
import com.shunyx.os.domain.command.CommandEngine
import com.shunyx.os.domain.command.CommandResult
import com.shunyx.os.domain.command.TerminalAction
import com.shunyx.os.domain.model.AppAlias
import com.shunyx.os.domain.model.DiscoveryResult
import com.shunyx.os.domain.model.EntryTone
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.SystemActionResult
import com.shunyx.os.domain.model.SystemControlSnapshot
import com.shunyx.os.domain.model.TerminalEntry
import com.shunyx.os.domain.model.TerminalFontSize
import com.shunyx.os.domain.model.TerminalLine
import com.shunyx.os.domain.model.UserPreferences
import com.shunyx.os.domain.security.PinAuthenticationManager
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TerminalUiState(
    val entries: List<TerminalEntry> = emptyList(),
    val inputText: String = "",
    val fontSize: TerminalFontSize = TerminalFontSize.STANDARD,
    val suggestionsEnabled: Boolean = true,
    val historyEnabled: Boolean = true,
    val aliases: List<AppAlias> = emptyList()
)

class TerminalViewModel(
    private val commandEngine: CommandEngine,
    private val systemStatusRepository: SystemStatusRepository,
    private val systemControlRepository: SystemControlRepository,
    private val settingsRepository: SettingsRepository,
    private val discoveryRepository: ApplicationDiscoveryRepository,
    private val managedAppRepository: ManagedAppRepository,
    private val aliasRepository: AliasRepository,
    private val pinAuthManager: PinAuthenticationManager
) : ViewModel() {

    private val nextEntryId = AtomicLong(1L)
    private val entriesFlow = MutableStateFlow(
        listOf(
            TerminalEntry(
                id = nextEntryId.getAndIncrement(),
                lines = CommandEngine.startupBanner
            )
        )
    )
    private val inputTextFlow = MutableStateFlow("")

    private val contextStateFlow = combine(
        settingsRepository.preferencesFlow,
        discoveryRepository.discoveryFlow,
        managedAppRepository.managedAppsFlow,
        aliasRepository.aliasesFlow,
        pinAuthManager.securitySettingsFlow
    ) { prefs, discovery, managed, aliases, security ->
        TerminalContextData(prefs, discovery, managed, aliases, security)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TerminalContextData()
    )

    private val _actionEvents = Channel<TerminalAction>(Channel.BUFFERED)
    val actionEvents: Flow<TerminalAction> = _actionEvents.receiveAsFlow()

    val uiState: StateFlow<TerminalUiState> =
        combine(entriesFlow, inputTextFlow, contextStateFlow) { entries, input, ctx ->
            TerminalUiState(
                entries = entries,
                inputText = input,
                fontSize = ctx.prefs.terminalFontSize,
                suggestionsEnabled = ctx.prefs.terminalSuggestionsEnabled,
                historyEnabled = ctx.prefs.terminalHistoryEnabled,
                aliases = ctx.aliases
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = TerminalUiState(entries = entriesFlow.value)
        )

    fun onInputChange(newValue: String) {
        inputTextFlow.value = newValue
    }

    fun clearTerminal() {
        entriesFlow.value = emptyList()
    }

    fun executeCommand(
        rawCommand: String = inputTextFlow.value,
        systemIs24Hour: Boolean
    ) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) {
            inputTextFlow.value = ""
            return
        }

        systemStatusRepository.refreshDynamicMetrics()
        systemControlRepository.refreshControls()
        val snapshot = systemStatusRepository.statusFlow.value
        val controls = systemControlRepository.controlFlow.value
        val ctx = contextStateFlow.value
        val use24Hour = SystemFormatters.resolveUse24Hour(ctx.prefs.clockFormatMode, systemIs24Hour)

        val installedSet = ctx.discovery.apps.map { it.packageName }.toSet()
        val aliasByPkg = ctx.aliases.filter { it.enabled }.associateBy { it.packageName }
        val enrichedManaged = ctx.managed.map { app ->
            val installed = if (ctx.discovery.apps.isEmpty()) {
                discoveryRepository.isPackageInstalledAndEnabled(app.packageName)
            } else {
                app.packageName in installedSet
            }
            app.copy(
                isInstalled = installed,
                customAlias = aliasByPkg[app.packageName]?.alias ?: app.customAlias
            )
        }

        val commandContext = CommandContext(
            status = snapshot,
            nowTime = LocalTime.now(),
            nowDate = LocalDate.now(),
            use24Hour = use24Hour,
            versionName = "v${BuildConfig.VERSION_NAME}",
            phaseLabel = "CYBER CORE / PHASE 03",
            managedApps = enrichedManaged,
            discoveredApps = ctx.discovery.apps,
            aliases = ctx.aliases,
            securitySettings = ctx.security,
            preferences = ctx.prefs,
            controls = controls
        )

        when (val result = commandEngine.execute(trimmed, commandContext)) {
            CommandResult.Empty -> {
                inputTextFlow.value = ""
            }
            CommandResult.Clear -> {
                entriesFlow.value = emptyList()
                inputTextFlow.value = ""
            }
            is CommandResult.Output -> {
                appendEntry(trimmed, result.lines, ctx.prefs.terminalHistoryEnabled)
                inputTextFlow.value = ""
            }
            is CommandResult.Action -> {
                handleImmediateActionSideEffects(result.action, trimmed, result.lines, ctx.prefs.terminalHistoryEnabled)
                inputTextFlow.value = ""
            }
        }
    }

    private fun handleImmediateActionSideEffects(
        action: TerminalAction,
        rawCommand: String,
        lines: List<TerminalLine>,
        historyEnabled: Boolean
    ) {
        when (action) {
            is TerminalAction.DeleteAlias -> {
                viewModelScope.launch {
                    val deleted = aliasRepository.deleteAlias(action.alias)
                    val outLines = if (deleted) {
                        listOf(TerminalLine("ALIAS '${action.alias}' DELETED", EntryTone.ACCENT))
                    } else {
                        listOf(TerminalLine("ERROR: ALIAS '${action.alias}' NOT FOUND", EntryTone.ERROR))
                    }
                    appendEntry(rawCommand, outLines, historyEnabled)
                }
            }
            TerminalAction.ToggleMatrix -> {
                viewModelScope.launch {
                    val next = !contextStateFlow.value.prefs.matrixEnabled
                    settingsRepository.setMatrixEnabled(next)
                    appendEntry(rawCommand, lines, historyEnabled)
                }
            }
            is TerminalAction.SetBrightnessPercent -> {
                val value = ((action.percent / 100f) * 255f).toInt().coerceIn(1, 255)
                val res = systemControlRepository.setSystemBrightness(value)
                appendSystemActionResult(rawCommand, res, historyEnabled)
                if (res is SystemActionResult.PermissionRequired) {
                    viewModelScope.launch { _actionEvents.send(action) }
                }
            }
            is TerminalAction.SetVolumePercent -> {
                val res = systemControlRepository.setMediaVolumePercent(action.percent)
                appendSystemActionResult(rawCommand, res, historyEnabled)
            }
            TerminalAction.ToggleFlashlight -> {
                val res = systemControlRepository.toggleFlashlight()
                appendSystemActionResult(rawCommand, res, historyEnabled)
            }
            TerminalAction.ToggleDnd -> {
                val res = systemControlRepository.toggleDnd()
                appendSystemActionResult(rawCommand, res, historyEnabled)
                if (res is SystemActionResult.PermissionRequired) {
                    viewModelScope.launch { _actionEvents.send(action) }
                }
            }
            is TerminalAction.OpenSystemSettings -> {
                val res = systemControlRepository.openSettingsTarget(action.target)
                if (res is SystemActionResult.Failed) {
                    appendEntry(rawCommand, listOf(TerminalLine(res.message, EntryTone.ERROR)), historyEnabled)
                } else {
                    appendEntry(rawCommand, lines, historyEnabled)
                }
            }
            else -> {
                appendEntry(rawCommand, lines, historyEnabled)
                viewModelScope.launch {
                    _actionEvents.send(action)
                }
            }
        }
    }

    private fun appendSystemActionResult(
        rawCommand: String,
        result: SystemActionResult,
        historyEnabled: Boolean
    ) {
        val outLines = when (result) {
            is SystemActionResult.Success -> listOf(TerminalLine(result.message, EntryTone.ACCENT))
            is SystemActionResult.Failed -> listOf(TerminalLine("ERROR: ${result.message}", EntryTone.ERROR))
            is SystemActionResult.Unsupported -> listOf(TerminalLine("UNSUPPORTED: ${result.message}", EntryTone.WARNING))
            is SystemActionResult.PermissionRequired -> listOf(
                TerminalLine("PERMISSION REQUIRED: ${result.message}", EntryTone.WARNING),
                TerminalLine("OPENING CONTROL CENTER / SETTINGS...", EntryTone.SYSTEM)
            )
            is SystemActionResult.SystemRestricted -> listOf(
                TerminalLine("SYSTEM RESTRICTION: ${result.message}", EntryTone.WARNING)
            )
        }
        appendEntry(rawCommand, outLines, historyEnabled)
    }

    private fun appendEntry(
        rawCommand: String,
        lines: List<TerminalLine>,
        historyEnabled: Boolean
    ) {
        val entry = TerminalEntry(
            id = nextEntryId.getAndIncrement(),
            prompt = CommandEngine.PROMPT,
            commandText = rawCommand,
            lines = lines
        )
        entriesFlow.update { current ->
            if (historyEnabled) {
                (current + entry).takeLast(MAX_TERMINAL_ENTRIES)
            } else {
                listOf(entry)
            }
        }
    }

    companion object {
        const val MAX_TERMINAL_ENTRIES = 150
    }

    private data class TerminalContextData(
        val prefs: UserPreferences = UserPreferences(),
        val discovery: DiscoveryResult = DiscoveryResult(),
        val managed: List<ManagedApp> = emptyList(),
        val aliases: List<AppAlias> = emptyList(),
        val security: SecuritySettings = SecuritySettings()
    )

    class Factory(
        private val commandEngine: CommandEngine,
        private val systemStatusRepository: SystemStatusRepository,
        private val systemControlRepository: SystemControlRepository,
        private val settingsRepository: SettingsRepository,
        private val discoveryRepository: ApplicationDiscoveryRepository,
        private val managedAppRepository: ManagedAppRepository,
        private val aliasRepository: AliasRepository,
        private val pinAuthManager: PinAuthenticationManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TerminalViewModel(
                commandEngine = commandEngine,
                systemStatusRepository = systemStatusRepository,
                systemControlRepository = systemControlRepository,
                settingsRepository = settingsRepository,
                discoveryRepository = discoveryRepository,
                managedAppRepository = managedAppRepository,
                aliasRepository = aliasRepository,
                pinAuthManager = pinAuthManager
            ) as T
        }
    }
}
