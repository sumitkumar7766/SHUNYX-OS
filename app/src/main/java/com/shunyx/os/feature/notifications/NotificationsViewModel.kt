package com.shunyx.os.feature.notifications

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shunyx.os.data.apps.ApplicationDiscoveryRepository
import com.shunyx.os.data.notifications.NotificationRepository
import com.shunyx.os.data.preferences.SettingsRepository
import com.shunyx.os.data.system.SystemControlRepository
import com.shunyx.os.domain.model.CyberNotificationItem
import com.shunyx.os.domain.model.SystemSettingsTarget
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val isAccessGranted: Boolean = false,
    val isListenerConnected: Boolean = false,
    val notifications: List<CyberNotificationItem> = emptyList(),
    val hideSensitive: Boolean = true
)

class NotificationsViewModel(
    private val settingsRepository: SettingsRepository,
    private val systemControlRepository: SystemControlRepository,
    private val discoveryRepository: ApplicationDiscoveryRepository
) : ViewModel() {

    val uiState: StateFlow<NotificationsUiState> =
        combine(
            NotificationRepository.isAccessGranted,
            NotificationRepository.isListenerConnected,
            NotificationRepository.notifications,
            settingsRepository.preferencesFlow
        ) { granted, connected, items, prefs ->
            NotificationsUiState(
                isAccessGranted = granted,
                isListenerConnected = connected,
                notifications = items,
                hideSensitive = prefs.hideSensitiveNotifications
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = NotificationsUiState()
        )

    fun refreshAccessStatus(context: Context) {
        NotificationRepository.isNotificationAccessEnabled(context)
    }

    fun getAppIcon(packageName: String): Drawable? =
        discoveryRepository.getAppIcon(packageName)

    fun dismissNotification(key: String) {
        NotificationRepository.dismissNotification(key)
    }

    fun setHideSensitive(hide: Boolean) {
        viewModelScope.launch {
            settingsRepository.setHideSensitiveNotifications(hide)
        }
    }

    fun openNotificationAccessSettings() {
        systemControlRepository.openSettingsTarget(SystemSettingsTarget.NOTIFICATION_LISTENER)
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val systemControlRepository: SystemControlRepository,
        private val discoveryRepository: ApplicationDiscoveryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NotificationsViewModel(
                settingsRepository,
                systemControlRepository,
                discoveryRepository
            ) as T
        }
    }
}
