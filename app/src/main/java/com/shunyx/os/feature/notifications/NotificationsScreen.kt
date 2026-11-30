package com.shunyx.os.feature.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.core.utilities.SystemFormatters
import com.shunyx.os.domain.model.CyberNotificationItem
import com.shunyx.os.ui.components.CyberAppIcon
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberStatusBadge
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.StatusIndicator
import java.time.Instant
import java.time.ZoneId

@Composable
fun NotificationsScreen(
    viewModel: NotificationsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ShunyxTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAccessStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "CYBER NOTIFICATION CENTER",
            subtitle = "NOTIFICATION STREAM",
            onBackClick = onBack,
            trailingContent = {
                IconButton(
                    onClick = { viewModel.refreshAccessStatus(context) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh notification access",
                        tint = colors.cyberGreen
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CyberCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hide Sensitive Content", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text("Masks private notification bodies in SHUNYX stream", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        }
                        Switch(
                            checked = uiState.hideSensitive,
                            onCheckedChange = viewModel::setHideSensitive,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.backgroundPrimary,
                                checkedTrackColor = colors.cyberGreen
                            )
                        )
                    }
                }
            }

            if (!uiState.isAccessGranted) {
                item {
                    CyberCard(
                        emphasized = true,
                        borderColor = colors.warning.copy(alpha = 0.7f),
                        contentPadding = PaddingValues(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsOff,
                                contentDescription = "Notification Access Disabled",
                                tint = colors.warning,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("NOTIFICATION ACCESS DISABLED", style = MaterialTheme.typography.titleLarge, color = colors.warning, textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "SHUNYX Notification Center reads live notifications in memory only when you grant Notification Access in Android Settings. No notification data is stored or uploaded.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            CyberButton(
                                text = "OPEN SETTINGS",
                                filled = true,
                                onClick = viewModel::openNotificationAccessSettings
                            )
                        }
                    }
                }
            } else if (uiState.notifications.isEmpty()) {
                item {
                    CyberCard(contentPadding = PaddingValues(20.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            StatusIndicator(
                                label = if (uiState.isListenerConnected) "STREAM CONNECTED" else "AWAITING OS BIND",
                                dotColor = colors.cyberGreen
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("NO ACTIVE NOTIFICATIONS", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Active notifications posted while connected appear here.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, textAlign = TextAlign.Center)
                        }
                    }
                }
            } else {
                items(uiState.notifications, key = { it.key }) { item ->
                    NotificationStreamCard(
                        item = item,
                        iconDrawable = viewModel.getAppIcon(item.packageName),
                        hideSensitive = uiState.hideSensitive,
                        onDismiss = { viewModel.dismissNotification(item.key) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationStreamCard(
    item: CyberNotificationItem,
    iconDrawable: android.graphics.drawable.Drawable?,
    hideSensitive: Boolean,
    onDismiss: () -> Unit
) {
    val colors = ShunyxTheme.colors
    val timeStr = rememberFormattedTime(item.postTimeMillis)
    val body = if (hideSensitive && item.isSensitive) {
        "•••• SENSITIVE CONTENT HIDDEN ••••"
    } else {
        item.content
    }

    CyberCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            CyberAppIcon(item.appName, iconDrawable, size = 38.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.appName,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.cyberGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(timeStr, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hideSensitive && item.isSensitive) colors.warning else colors.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.isSensitive) {
                    Spacer(modifier = Modifier.height(6.dp))
                    CyberStatusBadge("PRIVATE", colors.warning)
                }
            }
            if (item.isClearable) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss notification",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberFormattedTime(millis: Long): String {
    val localTime = Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
    return SystemFormatters.formatClockTime(localTime, use24Hour = true, includeSeconds = false)
}
