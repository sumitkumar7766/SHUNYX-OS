package com.shunyx.os.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shunyx.os.data.apps.AliasRepository
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.data.preferences.SettingsRepository
import com.shunyx.os.data.system.SystemStatusRepository
import com.shunyx.os.domain.model.ClockFormatMode
import com.shunyx.os.domain.model.DeviceStatus
import com.shunyx.os.domain.model.PinAuthResult
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.SetupPinResult
import com.shunyx.os.domain.model.TerminalFontSize
import com.shunyx.os.domain.model.UserPreferences
import com.shunyx.os.domain.security.PinAuthenticationManager
import com.shunyx.os.domain.security.SecureCredentialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SettingsModalState {
    data object None : SettingsModalState
    data class SetupMasterPin(val error: String? = null) : SettingsModalState
    data class ChangeMasterPin(
        val currentVerified: Boolean = false,
        val currentPinTemp: String = "",
        val authResult: PinAuthResult? = null,
        val setupError: String? = null
    ) : SettingsModalState
    data class MasterAuthForClearApps(val authResult: PinAuthResult? = null) : SettingsModalState
    data object ConfirmClearApps : SettingsModalState
}

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val device: DeviceStatus = DeviceStatus(),
    val securitySettings: SecuritySettings = SecuritySettings(),
    val importedCount: Int = 0,
    val protectedCount: Int = 0,
    val aliasCount: Int = 0,
    val modalState: SettingsModalState = SettingsModalState.None,
    val statusMessage: String? = null
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    systemStatusRepository: SystemStatusRepository,
    private val managedAppRepository: ManagedAppRepository,
    private val aliasRepository: AliasRepository,
    private val credentialRepository: SecureCredentialRepository,
    private val pinAuthManager: PinAuthenticationManager
) : ViewModel() {

    private val modalStateFlow = MutableStateFlow<SettingsModalState>(SettingsModalState.None)
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    private val repoFlow = combine(
        settingsRepository.preferencesFlow,
        systemStatusRepository.statusFlow,
        managedAppRepository.managedAppsFlow,
        aliasRepository.aliasesFlow,
        pinAuthManager.securitySettingsFlow
    ) { prefs, status, apps, aliases, security ->
        SettingsRepoSnapshot(prefs, status.device, apps.size, apps.count { it.isProtected }, aliases.size, security)
    }

    val uiState: StateFlow<SettingsUiState> =
        combine(repoFlow, modalStateFlow, statusMessageFlow) { snap, modal, msg ->
            SettingsUiState(
                preferences = snap.prefs,
                device = snap.device,
                securitySettings = snap.security,
                importedCount = snap.importedCount,
                protectedCount = snap.protectedCount,
                aliasCount = snap.aliasCount,
                modalState = modal,
                statusMessage = msg
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = SettingsUiState()
        )

    fun setMatrixEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setMatrixEnabled(enabled) }
    }

    fun setClockFormatMode(mode: ClockFormatMode) {
        viewModelScope.launch { settingsRepository.setClockFormatMode(mode) }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticFeedbackEnabled(enabled) }
    }

    fun setTerminalFontSize(fontSize: TerminalFontSize) {
        viewModelScope.launch { settingsRepository.setTerminalFontSize(fontSize) }
    }

    fun setTerminalHistoryEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setTerminalHistoryEnabled(enabled) }
    }

    fun setTerminalSuggestionsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setTerminalSuggestionsEnabled(enabled) }
    }

    fun setImmersiveModeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setImmersiveModeEnabled(enabled) }
    }

    fun setOperatorIdentityName(name: String) {
        viewModelScope.launch {
            settingsRepository.setOperatorIdentityName(name)
            statusMessageFlow.value = if (name.trim().isEmpty()) {
                "Operator identity check cleared."
            } else {
                "Operator identity set to '${name.trim()}'."
            }
        }
    }

    fun setSessionTimeoutSeconds(seconds: Int) {
        viewModelScope.launch {
            val currentPolicy = uiState.value.securitySettings.policy
            pinAuthManager.updatePolicy(currentPolicy.copy(sessionTimeoutSeconds = seconds))
            statusMessageFlow.value = "Session timeout updated to ${seconds}s."
        }
    }

    fun dismissStatusMessage() {
        statusMessageFlow.value = null
    }

    fun dismissModal() {
        modalStateFlow.value = SettingsModalState.None
    }

    fun openMasterPinFlow() {
        if (uiState.value.securitySettings.masterPinConfigured) {
            modalStateFlow.value = SettingsModalState.ChangeMasterPin()
        } else {
            modalStateFlow.value = SettingsModalState.SetupMasterPin()
        }
    }

    fun confirmSetupMasterPin(pin: String, confirmPin: String) {
        viewModelScope.launch {
            when (val res = pinAuthManager.setupMasterPin(pin, confirmPin)) {
                SetupPinResult.Success -> {
                    modalStateFlow.value = SettingsModalState.None
                    statusMessageFlow.value = "Master Security PIN configured."
                }
                is SetupPinResult.ValidationError -> {
                    modalStateFlow.value = SettingsModalState.SetupMasterPin(error = res.message)
                }
                is SetupPinResult.AuthError -> Unit
            }
        }
    }

    fun verifyCurrentMasterPin(currentPin: String) {
        viewModelScope.launch {
            when (val res = pinAuthManager.verifyMasterPin(currentPin)) {
                PinAuthResult.Success -> {
                    modalStateFlow.value = SettingsModalState.ChangeMasterPin(
                        currentVerified = true,
                        currentPinTemp = currentPin
                    )
                }
                else -> {
                    modalStateFlow.value = SettingsModalState.ChangeMasterPin(
                        currentVerified = false,
                        authResult = res
                    )
                }
            }
        }
    }

    fun confirmNewMasterPin(currentPin: String, newPin: String, confirmPin: String) {
        viewModelScope.launch {
            when (val res = pinAuthManager.changeMasterPin(currentPin, newPin, confirmPin)) {
                SetupPinResult.Success -> {
                    modalStateFlow.value = SettingsModalState.None
                    statusMessageFlow.value = "Master Security PIN updated."
                }
                is SetupPinResult.ValidationError -> {
                    modalStateFlow.value = SettingsModalState.ChangeMasterPin(
                        currentVerified = true,
                        currentPinTemp = currentPin,
                        setupError = res.message
                    )
                }
                is SetupPinResult.AuthError -> {
                    modalStateFlow.value = SettingsModalState.ChangeMasterPin(
                        currentVerified = false,
                        authResult = res.result
                    )
                }
            }
        }
    }

    fun requestClearManagedApps() {
        if (uiState.value.importedCount == 0) {
            statusMessageFlow.value = "Managed app list is already empty."
            return
        }
        if (uiState.value.securitySettings.masterPinConfigured && uiState.value.protectedCount > 0) {
            modalStateFlow.value = SettingsModalState.MasterAuthForClearApps()
        } else {
            modalStateFlow.value = SettingsModalState.ConfirmClearApps
        }
    }

    fun verifyMasterAndClearManagedApps(masterPin: String) {
        viewModelScope.launch {
            when (val res = pinAuthManager.verifyMasterPin(masterPin)) {
                PinAuthResult.Success -> {
                    clearManagedAppsInternal()
                }
                else -> {
                    modalStateFlow.value = SettingsModalState.MasterAuthForClearApps(authResult = res)
                }
            }
        }
    }

    fun confirmClearManagedApps() {
        viewModelScope.launch {
            clearManagedAppsInternal()
        }
    }

    private suspend fun clearManagedAppsInternal() {
        credentialRepository.clearAllAppPinRecords()
        aliasRepository.clearAllAliases()
        managedAppRepository.clearAllManagedApps()
        modalStateFlow.value = SettingsModalState.None
        statusMessageFlow.value = "Managed app list cleared (Android apps remain installed)."
    }

    private data class SettingsRepoSnapshot(
        val prefs: UserPreferences,
        val device: DeviceStatus,
        val importedCount: Int,
        val protectedCount: Int,
        val aliasCount: Int,
        val security: SecuritySettings
    )

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val systemStatusRepository: SystemStatusRepository,
        private val managedAppRepository: ManagedAppRepository,
        private val aliasRepository: AliasRepository,
        private val credentialRepository: SecureCredentialRepository,
        private val pinAuthManager: PinAuthenticationManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                settingsRepository = settingsRepository,
                systemStatusRepository = systemStatusRepository,
                managedAppRepository = managedAppRepository,
                aliasRepository = aliasRepository,
                credentialRepository = credentialRepository,
                pinAuthManager = pinAuthManager
            ) as T
        }
    }
}
