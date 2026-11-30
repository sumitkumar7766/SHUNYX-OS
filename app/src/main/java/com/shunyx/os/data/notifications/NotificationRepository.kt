package com.shunyx.os.data.notifications

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.shunyx.os.domain.model.CyberNotificationItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory notification stream populated exclusively by [ShunyxNotificationListenerService]
 * when explicitly enabled by the user in Android Notification Access settings.
 * Zero notification content is persisted to disk or uploaded externally.
 */
object NotificationRepository {
    private val _notifications = MutableStateFlow<List<CyberNotificationItem>>(emptyList())
    val notifications: StateFlow<List<CyberNotificationItem>> = _notifications.asStateFlow()

    private val _isListenerConnected = MutableStateFlow(false)
    val isListenerConnected: StateFlow<Boolean> = _isListenerConnected.asStateFlow()

    private val _isAccessGranted = MutableStateFlow(false)
    val isAccessGranted: StateFlow<Boolean> = _isAccessGranted.asStateFlow()

    @Volatile
    private var dismissDelegate: ((String) -> Unit)? = null

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val enabled = runCatching {
            val component = ComponentName(context, ShunyxNotificationListenerService::class.java)
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            flat.split(':').any { entry ->
                ComponentName.unflattenFromString(entry) == component
            }
        }.getOrDefault(false)
        _isAccessGranted.value = enabled
        return enabled
    }

    fun updateListenerState(connected: Boolean, dismissHandler: ((String) -> Unit)? = null) {
        _isListenerConnected.value = connected
        dismissDelegate = if (connected) dismissHandler else null
        if (!connected) {
            _notifications.value = emptyList()
        }
    }

    fun setNotifications(items: List<CyberNotificationItem>) {
        _notifications.value = items
            .sortedByDescending { it.postTimeMillis }
            .take(MAX_NOTIFICATIONS)
    }

    const val MAX_NOTIFICATIONS = 50

    fun dismissNotification(key: String) {
        dismissDelegate?.invoke(key)
    }
}
