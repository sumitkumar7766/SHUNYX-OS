package com.shunyx.os.feature.home

import android.graphics.drawable.Drawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shunyx.os.data.apps.ApplicationDiscoveryRepository
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.data.preferences.SettingsRepository
import com.shunyx.os.data.system.SystemStatusRepository
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.SystemStatusSnapshot
import com.shunyx.os.domain.model.UserPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val status: SystemStatusSnapshot = SystemStatusSnapshot(),
    val preferences: UserPreferences = UserPreferences(),
    val managedApps: List<ManagedApp> = emptyList()
)

class HomeViewModel(
    private val systemStatusRepository: SystemStatusRepository,
    settingsRepository: SettingsRepository,
    managedAppRepository: ManagedAppRepository,
    private val discoveryRepository: ApplicationDiscoveryRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> =
        combine(
            systemStatusRepository.statusFlow,
            settingsRepository.preferencesFlow,
            managedAppRepository.managedAppsFlow,
            discoveryRepository.discoveryFlow
        ) { status, preferences, managed, discovery ->
            val installedSet = discovery.apps.map { it.packageName }.toSet()
            val enriched = managed.map { app ->
                val installed = if (discovery.apps.isEmpty()) {
                    discoveryRepository.isPackageInstalledAndEnabled(app.packageName)
                } else {
                    app.packageName in installedSet
                }
                app.copy(isInstalled = installed)
            }
            HomeUiState(
                status = status,
                preferences = preferences,
                managedApps = enriched
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HomeUiState()
        )

    fun refreshDynamicMetrics() {
        systemStatusRepository.refreshDynamicMetrics()
    }

    fun getAppIcon(packageName: String): Drawable? =
        discoveryRepository.getAppIcon(packageName)

    class Factory(
        private val systemStatusRepository: SystemStatusRepository,
        private val settingsRepository: SettingsRepository,
        private val managedAppRepository: ManagedAppRepository,
        private val discoveryRepository: ApplicationDiscoveryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                systemStatusRepository,
                settingsRepository,
                managedAppRepository,
                discoveryRepository
            ) as T
        }
    }
}
