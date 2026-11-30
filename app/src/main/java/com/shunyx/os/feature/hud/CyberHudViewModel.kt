package com.shunyx.os.feature.hud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shunyx.os.data.preferences.SettingsRepository
import com.shunyx.os.data.system.SystemControlRepository
import com.shunyx.os.data.system.SystemStatusRepository
import com.shunyx.os.domain.model.SystemActionResult
import com.shunyx.os.domain.model.SystemControlSnapshot
import com.shunyx.os.domain.model.SystemSettingsTarget
import com.shunyx.os.domain.model.SystemStatusSnapshot
import com.shunyx.os.domain.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class CyberHudUiState(
    val status: SystemStatusSnapshot = SystemStatusSnapshot(),
    val controls: SystemControlSnapshot = SystemControlSnapshot(),
    val preferences: UserPreferences = UserPreferences(),
    val actionFeedback: String? = null
)

class CyberHudViewModel(
    private val systemStatusRepository: SystemStatusRepository,
    private val systemControlRepository: SystemControlRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val feedbackFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CyberHudUiState> =
        combine(
            systemStatusRepository.statusFlow,
            systemControlRepository.controlFlow,
            settingsRepository.preferencesFlow,
            feedbackFlow
        ) { status, controls, prefs, feedback ->
            CyberHudUiState(
                status = status,
                controls = controls,
                preferences = prefs,
                actionFeedback = feedback
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = CyberHudUiState()
        )

    fun refreshTelemetry() {
        systemStatusRepository.refreshDynamicMetrics()
        systemControlRepository.refreshControls()
    }

    fun toggleFlashlight() {
        feedbackFlow.value = when (val res = systemControlRepository.toggleFlashlight()) {
            is SystemActionResult.Success -> res.message
            is SystemActionResult.Failed -> res.message
            is SystemActionResult.Unsupported -> res.message
            is SystemActionResult.PermissionRequired -> res.message
            is SystemActionResult.SystemRestricted -> res.message
        }
    }

    fun openSettingsTarget(target: SystemSettingsTarget) {
        val res = systemControlRepository.openSettingsTarget(target)
        if (res is SystemActionResult.Failed) {
            feedbackFlow.value = res.message
        }
    }

    fun dismissFeedback() {
        feedbackFlow.value = null
    }

    class Factory(
        private val systemStatusRepository: SystemStatusRepository,
        private val systemControlRepository: SystemControlRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CyberHudViewModel(
                systemStatusRepository,
                systemControlRepository,
                settingsRepository
            ) as T
        }
    }
}
