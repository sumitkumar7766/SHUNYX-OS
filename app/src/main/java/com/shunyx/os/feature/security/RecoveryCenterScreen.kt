package com.shunyx.os.feature.security

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.model.SystemSettingsTarget
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberConfirmationDialog
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.SectionHeader

@Composable
fun RecoveryCenterScreen(
    viewModel: SecurityViewModel,
    onBack: () -> Unit,
    onOpenAppsManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ShunyxTheme.colors
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxSize()) {
        CyberTopBar(
            title = "SHUNYX // RECOVERY CENTER",
            subtitle = "SYSTEM RECOVERY & EMERGENCY",
            onBackClick = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            uiState.statusMessage?.let { msg ->
                item {
                    CyberCard(onClick = viewModel::dismissMessage, borderColor = colors.cyberGreenDim, contentPadding = PaddingValues(10.dp)) {
                        Text(msg, style = MaterialTheme.typography.labelMedium, color = colors.cyberGreen)
                    }
                }
            }

            item { SectionHeader(title = "APP PIN RECOVERY") }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "To reset an individual app PIN or remove protection without losing your Master configuration, open Apps Manager or use Master Recovery directly from the app's PIN gate.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberButton(
                        text = "OPEN APPS MANAGER",
                        icon = Icons.Outlined.Shield,
                        onClick = onOpenAppsManager,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item { SectionHeader(title = "MASTER SECURITY RESET", trailing = "DESTRUCTIVE") }

            item {
                CyberCard(borderColor = colors.error.copy(alpha = 0.6f), contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "If your encrypted vault is damaged or you forgot your Master Security PIN, a Security Vault Reset clears the Master PIN and all app PIN hashes, and unlocks protected apps in SHUNYX. Your imported app list, aliases, and installed Android apps are preserved.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    CyberButton(
                        text = "RESET SECURITY VAULT",
                        icon = Icons.Outlined.RestartAlt,
                        accentColor = colors.error,
                        onClick = viewModel::requestRecoveryReset,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item { SectionHeader(title = "EMERGENCY ACCESS & SAFE MODE") }

            item {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "Emergency actions never bypass app PIN authentication, uninstall apps, or alter Android OS security.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberButton(
                        text = "ENTER SAFE MODE (STATIC UI)",
                        icon = Icons.Outlined.HealthAndSafety,
                        filled = true,
                        onClick = viewModel::enterSafeMode,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CyberButton(
                        text = "OPEN ANDROID SETTINGS",
                        icon = Icons.Outlined.Settings,
                        onClick = { viewModel.openSettingsTarget(SystemSettingsTarget.GENERAL_SETTINGS) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CyberButton(
                        text = "OPEN SHUNYX APP INFO",
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.parse("package:${context.packageName}")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CyberButton(
                        text = "EXIT SHUNYX",
                        icon = Icons.AutoMirrored.Outlined.ExitToApp,
                        accentColor = colors.warning,
                        onClick = { (context as? Activity)?.finish() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (uiState.modalState is SecurityModalState.ConfirmRecoveryReset) {
        CyberConfirmationDialog(
            title = "CONFIRM SECURITY VAULT RESET",
            message = "This will erase your Master PIN and all app PIN credentials, and mark protected apps as unprotected. Your imported app list and aliases remain intact.",
            confirmLabel = "RESET VAULT",
            accentColor = colors.error,
            onConfirm = viewModel::confirmRecoveryReset,
            onDismiss = viewModel::dismissModal
        )
    }
}
