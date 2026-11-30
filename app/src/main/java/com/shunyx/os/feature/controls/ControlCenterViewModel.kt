package com.shunyx.os.feature.controls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shunyx.os.data.system.SystemControlRepository
import com.shunyx.os.domain.model.SystemActionResult
import com.shunyx.os.domain.model.SystemControlSnapshot
import com.shunyx.os.domain.model.SystemPermissionType
import com.shunyx.os.domain.model.SystemSettingsTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ControlCenterUiState(
    val controls: SystemControlSnapshot = SystemControlSnapshot(),
    val windowBrightnessFraction: Float = 0.7f,
    val feedbackMessage: String? = null,
    val pendingPermissionPrompt: SystemPermissionType? = null
)

class ControlCenterViewModel(
    private val systemControlRepository: SystemControlRepository
) : ViewModel() {

    private val windowBrightnessFlow = MutableStateFlow(0.7f)
    private val feedbackFlow = MutableStateFlow<String?>(null)
    private val permissionPromptFlow = MutableStateFlow<SystemPermissionType?>(null)

    val uiState: StateFlow<ControlCenterUiState> =
        combine(
            systemControlRepository.controlFlow,
            windowBrightnessFlow,
            feedbackFlow,
            permissionPromptFlow
        ) { controls, winBright, feedback, perm ->
            ControlCenterUiState(
                controls = controls,
                windowBrightnessFraction = winBright,
                feedbackMessage = feedback,
                pendingPermissionPrompt = perm
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ControlCenterUiState()
        )

    fun refresh() {
        systemControlRepository.refreshControls()
    }

    fun toggleFlashlight() {
        handleResult(systemControlRepository.toggleFlashlight())
    }

    fun toggleDnd() {
        handleResult(systemControlRepository.toggleDnd())
    }

    fun setSystemBrightness(value0To255: Int) {
        handleResult(systemControlRepository.setSystemBrightness(value0To255))
    }

    fun setWindowBrightness(fraction: Float) {
        windowBrightnessFlow.value = fraction.coerceIn(0.05f, 1.0f)
    }

    fun setMediaVolumeRaw(level: Int) {
        handleResult(systemControlRepository.setMediaVolumeRaw(level))
    }

    fun openSystemSettings(target: SystemSettingsTarget) {
        val res = systemControlRepository.openSettingsTarget(target)
        if (res is SystemActionResult.Failed) {
            feedbackFlow.value = res.message
        }
    }

    fun requestPermissionDialog(type: SystemPermissionType) {
        permissionPromptFlow.value = type
    }

    fun dismissPermissionDialog() {
        permissionPromptFlow.value = null
    }

    fun dismissFeedback() {
        feedbackFlow.value = null
    }

    private fun handleResult(result: SystemActionResult) {
        when (result) {
            is SystemActionResult.Success -> feedbackFlow.value = result.message
            is SystemActionResult.Failed -> feedbackFlow.value = result.message
            is SystemActionResult.Unsupported -> feedbackFlow.value = result.message
            is SystemActionResult.PermissionRequired -> {
                permissionPromptFlow.value = result.permissionType
            }
            is SystemActionResult.SystemRestricted -> {
                feedbackFlow.value = result.message
            }
        }
    }

    class Factory(
        private val systemControlRepository: SystemControlRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ControlCenterViewModel(systemControlRepository) as T
        }
    }
}
