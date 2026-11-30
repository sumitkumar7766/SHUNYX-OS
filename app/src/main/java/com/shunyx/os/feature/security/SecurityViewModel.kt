package com.shunyx.os.feature.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.data.preferences.SettingsRepository
import com.shunyx.os.data.security.DeviceOwnerFeasibilityEvaluator
import com.shunyx.os.data.security.PermissionAuditManager
import com.shunyx.os.data.system.SystemControlRepository
import com.shunyx.os.domain.model.DeviceOwnerFeasibilityReport
import com.shunyx.os.domain.model.IntegrityReport
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.MatrixPowerMode
import com.shunyx.os.domain.model.PerformanceDiagnostics
import com.shunyx.os.domain.model.PermissionAuditEntry
import com.shunyx.os.domain.model.PinAuthResult
import com.shunyx.os.domain.model.ProtectionPolicyConfig
import com.shunyx.os.domain.model.SecurityEvent
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.SystemSettingsTarget
import com.shunyx.os.domain.model.UserPreferences
import com.shunyx.os.domain.security.SecurityEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SecurityModalState {
    data object None : SecurityModalState
    data class AuthToClearEvents(val authResult: PinAuthResult? = null) : SecurityModalState
    data object ConfirmRecoveryReset : SecurityModalState
}

data class SecurityDashboardUiState(
    val settings: SecuritySettings = SecuritySettings(),
    val integrity: IntegrityReport = IntegrityReport(),
    val managedApps: List<ManagedApp> = emptyList(),
    val events: List<SecurityEvent> = emptyList(),
    val permissions: List<PermissionAuditEntry> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val diagnostics: PerformanceDiagnostics = PerformanceDiagnostics(
        appHeapUsedBytes = 0L,
        appHeapMaxBytes = 0L,
        matrixPowerMode = MatrixPowerMode.LOW,
        batterySaverProfileEnabled = false,
        managedAppCount = 0,
        securityEventCount = 0
    ),
    val deviceOwnerReport: DeviceOwnerFeasibilityReport? = null,
    val modalState: SecurityModalState = SecurityModalState.None,
    val statusMessage: String? = null
)

class SecurityViewModel(
    private val securityEngine: SecurityEngine,
    private val managedAppRepository: ManagedAppRepository,
    private val settingsRepository: SettingsRepository,
    private val systemControlRepository: SystemControlRepository,
    private val permissionAuditManager: PermissionAuditManager,
    private val deviceOwnerFeasibilityEvaluator: DeviceOwnerFeasibilityEvaluator
) : ViewModel() {

    private val permissionsFlow = MutableStateFlow(permissionAuditManager.runAudit())
    private val integrityFlow = MutableStateFlow(IntegrityReport())
    private val deviceOwnerFlow = MutableStateFlow(deviceOwnerFeasibilityEvaluator.evaluate())
    private val modalFlow = MutableStateFlow<SecurityModalState>(SecurityModalState.None)
    private val messageFlow = MutableStateFlow<String?>(null)

    private val coreFlow = combine(
        securityEngine.securitySettingsFlow,
        managedAppRepository.managedAppsFlow,
        securityEngine.securityEventsFlow,
        settingsRepository.preferencesFlow,
        integrityFlow
    ) { settings, apps, events, prefs, integrity ->
        CoreSecuritySnap(settings, apps, events, prefs, integrity)
    }

    val uiState: StateFlow<SecurityDashboardUiState> =
        combine(
            coreFlow,
            permissionsFlow,
            deviceOwnerFlow,
            modalFlow,
            messageFlow
        ) { core, perms, dpmReport, modal, msg ->
            val rt = Runtime.getRuntime()
            val heapUsed = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)
            val heapMax = rt.maxMemory().coerceAtLeast(1L)
            SecurityDashboardUiState(
                settings = core.settings,
                integrity = core.integrity,
                managedApps = core.apps,
                events = core.events,
                permissions = perms,
                preferences = core.prefs,
                diagnostics = PerformanceDiagnostics(
                    appHeapUsedBytes = heapUsed,
                    appHeapMaxBytes = heapMax,
                    matrixPowerMode = core.prefs.matrixPowerMode,
                    batterySaverProfileEnabled = core.prefs.batterySaverProfileEnabled,
                    managedAppCount = core.apps.size,
                    securityEventCount = core.events.size
                ),
                deviceOwnerReport = dpmReport,
                modalState = modal,
                statusMessage = msg
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = SecurityDashboardUiState()
        )

    fun refreshAudits() {
        permissionsFlow.value = permissionAuditManager.runAudit()
        deviceOwnerFlow.value = deviceOwnerFeasibilityEvaluator.evaluate()
        viewModelScope.launch {
            integrityFlow.value = securityEngine.runIntegrityAudit(uiState.value.managedApps)
        }
    }

    fun updateProtectionPolicy(config: ProtectionPolicyConfig) {
        viewModelScope.launch {
            securityEngine.updateProtectionPolicy(config)
            messageFlow.value = "Protection policy updated."
        }
    }

    fun setMatrixPowerMode(mode: MatrixPowerMode) {
        viewModelScope.launch {
            settingsRepository.setMatrixPowerMode(mode)
            if (mode == MatrixPowerMode.OFF) {
                settingsRepository.setMatrixEnabled(false)
            } else {
                settingsRepository.setMatrixEnabled(true)
            }
        }
    }

    fun setBatterySaverProfile(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setBatterySaverProfileEnabled(enabled)
            messageFlow.value = if (enabled) {
                "SHUNYX Battery Saver Profile enabled."
            } else {
                "SHUNYX Battery Saver Profile disabled."
            }
        }
    }

    fun enterSafeMode() {
        viewModelScope.launch {
            settingsRepository.setMatrixPowerMode(MatrixPowerMode.OFF)
            settingsRepository.setMatrixEnabled(false)
            settingsRepository.setImmersiveModeEnabled(false)
            settingsRepository.setBatterySaverProfileEnabled(true)
            messageFlow.value = "Safe Mode active: static dark UI & normal system bars restored."
        }
    }

    fun requestClearEvents() {
        if (uiState.value.settings.masterPinConfigured) {
            modalFlow.value = SecurityModalState.AuthToClearEvents()
        } else {
            viewModelScope.launch {
                securityEngine.clearEventsAfterAuth("")
                messageFlow.value = "Configure a Master PIN before clearing security events."
            }
        }
    }

    fun confirmClearEvents(masterPin: String) {
        viewModelScope.launch {
            when (val res = securityEngine.clearEventsAfterAuth(masterPin)) {
                PinAuthResult.Success -> {
                    modalFlow.value = SecurityModalState.None
                    messageFlow.value = "Security event log cleared."
                }
                else -> modalFlow.value = SecurityModalState.AuthToClearEvents(res)
            }
        }
    }

    fun requestRecoveryReset() {
        modalFlow.value = SecurityModalState.ConfirmRecoveryReset
    }

    fun confirmRecoveryReset() {
        viewModelScope.launch {
            securityEngine.performSecurityRecoveryReset(uiState.value.managedApps)
            modalFlow.value = SecurityModalState.None
            refreshAudits()
            messageFlow.value = "Security vault reset complete. App list & aliases preserved."
        }
    }

    fun openSettingsTarget(target: SystemSettingsTarget) {
        systemControlRepository.openSettingsTarget(target)
    }

    fun dismissModal() {
        modalFlow.value = SecurityModalState.None
    }

    fun dismissMessage() {
        messageFlow.value = null
    }

    private data class CoreSecuritySnap(
        val settings: SecuritySettings,
        val apps: List<ManagedApp>,
        val events: List<SecurityEvent>,
        val prefs: UserPreferences,
        val integrity: IntegrityReport
    )

    class Factory(
        private val securityEngine: SecurityEngine,
        private val managedAppRepository: ManagedAppRepository,
        private val settingsRepository: SettingsRepository,
        private val systemControlRepository: SystemControlRepository,
        private val permissionAuditManager: PermissionAuditManager,
        private val deviceOwnerFeasibilityEvaluator: DeviceOwnerFeasibilityEvaluator
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SecurityViewModel(
                securityEngine = securityEngine,
                managedAppRepository = managedAppRepository,
                settingsRepository = settingsRepository,
                systemControlRepository = systemControlRepository,
                permissionAuditManager = permissionAuditManager,
                deviceOwnerFeasibilityEvaluator = deviceOwnerFeasibilityEvaluator
            ) as T
        }
    }
}
