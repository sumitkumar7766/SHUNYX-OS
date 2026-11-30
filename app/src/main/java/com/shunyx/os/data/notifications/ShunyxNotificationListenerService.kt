package com.shunyx.os.data.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.shunyx.os.domain.model.CyberNotificationItem

class ShunyxNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationRepository.updateListenerState(
            connected = true,
            dismissHandler = { key ->
                runCatching { cancelNotification(key) }
            }
        )
        syncCurrentNotifications()
    }

    override fun onListenerDisconnected() {
        NotificationRepository.updateListenerState(connected = false)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        syncCurrentNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        syncCurrentNotifications()
    }

    private fun syncCurrentNotifications() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val pm = applicationContext.packageManager
        val selfPkg = applicationContext.packageName

        val mapped = active
            .asSequence()
            .filter { it.packageName != selfPkg }
            .map { sbn ->
                val notification = sbn.notification
                val extras = notification?.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                val appName = runCatching {
                    val info = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(sbn.packageName)

                val isSensitive = notification?.visibility == Notification.VISIBILITY_PRIVATE ||
                    notification?.visibility == Notification.VISIBILITY_SECRET

                CyberNotificationItem(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appName = appName,
                    title = title.ifEmpty { appName },
                    content = text.ifEmpty { "No preview content" },
                    postTimeMillis = sbn.postTime,
                    isClearable = sbn.isClearable,
                    isSensitive = isSensitive
                )
            }
            .toList()

        NotificationRepository.setNotifications(mapped)
    }
}
