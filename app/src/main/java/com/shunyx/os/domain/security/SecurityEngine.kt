package com.shunyx.os.domain.security

import com.shunyx.os.data.apps.AliasRepository
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.data.security.SecurityEventRepository
import com.shunyx.os.domain.model.AuthLevel
import com.shunyx.os.domain.model.IntegrityReport
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.PinAuthResult
import com.shunyx.os.domain.model.ProtectionPolicyConfig
import com.shunyx.os.domain.model.SecurityEvent
import com.shunyx.os.domain.model.SecurityEventSeverity
import com.shunyx.os.domain.model.SecurityEventType
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.SetupPinResult
import com.shunyx.os.domain.model.VaultIntegrityStatus
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Centralized Security Engine coordinating authentication levels, session lifetime,
 * vault integrity checks, recovery, and sanitized security event logging.
 */
class SecurityEngine(
    private val credentialRepository: SecureCredentialRepository,
    val pinAuthManager: PinAuthenticationManager,
    private val eventRepository: SecurityEventRepository,
    private val managedAppRepository: ManagedAppRepository,
    private val aliasRepository: AliasRepository,
    private val integrityCheckManager: IntegrityCheckManager = IntegrityCheckManager()
) {
    val securitySettingsFlow: StateFlow<SecuritySettings> = credentialRepository.securitySettingsFlow
    val vaultIntegrityFlow: StateFlow<VaultIntegrityStatus> = credentialRepository.vaultIntegrityFlow
    val securityEventsFlow: Flow<List<SecurityEvent>> = eventRepository.eventsFlow

    fun requiredAuthLevelForLaunch(app: ManagedApp): AuthLevel {
        val policy = securitySettingsFlow.value.protectionPolicy
        return if (app.isProtected && policy.requirePinForProtectedApps) {
            AuthLevel.APP_PIN
        } else {
            AuthLevel.PUBLIC
        }
    }

    fun isMasterSessionReusable(requireFresh: Boolean): Boolean {
        val policy = securitySettingsFlow.value.protectionPolicy
        val effectiveFresh = requireFresh && policy.requireFreshAuthForCriticalActions
        return pinAuthManager.sessionManager.canSatisfyMasterAuth(effectiveFresh)
    }

    suspend fun authenticateAppLaunch(
        packageName: String,
        pin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinAuthResult {
        val result = pinAuthManager.verifyAppPin(packageName, pin, nowMillis)
        when (result) {
            PinAuthResult.Success -> log(
                type = SecurityEventType.AUTH_SUCCESS,
                packageName = packageName,
                resultLabel = "GRANTED",
                severity = SecurityEventSeverity.INFO,
                description = "App launch PIN verified.",
                nowMillis = nowMillis
            )
            is PinAuthResult.InvalidPin -> log(
                type = SecurityEventType.AUTH_FAILURE,
                packageName = packageName,
                resultLabel = "DENIED",
                severity = SecurityEventSeverity.WARNING,
                description = "Invalid app PIN attempt (${result.remainingAttemptsBeforeCooldown} left).",
                nowMillis = nowMillis
            )
            is PinAuthResult.LockedOut -> log(
                type = SecurityEventType.LOCKOUT_STARTED,
                packageName = packageName,
                resultLabel = "LOCKED_OUT",
                severity = SecurityEventSeverity.CRITICAL,
                description = "App PIN cooldown active (${result.remainingSeconds}s).",
                nowMillis = nowMillis
            )
            PinAuthResult.NotConfigured -> Unit
        }
        return result
    }

    suspend fun authenticateMaster(
        pin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinAuthResult {
        val result = pinAuthManager.verifyMasterPin(pin, nowMillis)
        when (result) {
            PinAuthResult.Success -> log(
                type = SecurityEventType.AUTH_SUCCESS,
                packageName = null,
                resultLabel = "MASTER_GRANTED",
                severity = SecurityEventSeverity.INFO,
                description = "Master PIN verified.",
                nowMillis = nowMillis
            )
            is PinAuthResult.InvalidPin -> log(
                type = SecurityEventType.AUTH_FAILURE,
                packageName = null,
                resultLabel = "MASTER_DENIED",
                severity = SecurityEventSeverity.WARNING,
                description = "Invalid Master PIN attempt.",
                nowMillis = nowMillis
            )
            is PinAuthResult.LockedOut -> log(
                type = SecurityEventType.LOCKOUT_STARTED,
                packageName = null,
                resultLabel = "MASTER_LOCKOUT",
                severity = SecurityEventSeverity.CRITICAL,
                description = "Master PIN cooldown active (${result.remainingSeconds}s).",
                nowMillis = nowMillis
            )
            PinAuthResult.NotConfigured -> Unit
        }
        return result
    }

    suspend fun changeMasterPin(
        currentPin: String,
        newPin: String,
        confirmPin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SetupPinResult {
        val res = pinAuthManager.changeMasterPin(currentPin, newPin, confirmPin, nowMillis)
        if (res == SetupPinResult.Success) {
            log(
                type = SecurityEventType.MASTER_PIN_CHANGED,
                packageName = null,
                resultLabel = "UPDATED",
                severity = SecurityEventSeverity.INFO,
                description = "Master Security PIN updated (app protections preserved).",
                nowMillis = nowMillis
            )
        }
        return res
    }

    suspend fun updateProtectionPolicy(
        config: ProtectionPolicyConfig,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        pinAuthManager.updateProtectionPolicy(config)
        log(
            type = SecurityEventType.POLICY_CHANGED,
            packageName = null,
            resultLabel = "UPDATED",
            severity = SecurityEventSeverity.INFO,
            description = "Protection policy updated.",
            nowMillis = nowMillis
        )
    }

    suspend fun runIntegrityAudit(managedApps: List<ManagedApp>): IntegrityReport {
        val master = credentialRepository.getMasterPinRecord()
        val appRecords = credentialRepository.getAllAppPinRecords()
        return integrityCheckManager.validate(
            vaultStatus = vaultIntegrityFlow.value,
            settings = securitySettingsFlow.value,
            masterRecord = master,
            appRecords = appRecords,
            managedApps = managedApps
        )
    }

    /**
     * Explicit Recovery Reset: clears corrupted or forgotten Master/App PIN vault
     * and disables protection flags on managed apps while preserving the managed app list & aliases.
     */
    suspend fun performSecurityRecoveryReset(
        managedApps: List<ManagedApp>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        pinAuthManager.clearSession()
        credentialRepository.resetSecurityVault()
        managedApps.filter { it.isProtected }.forEach { app ->
            managedAppRepository.updateProtection(app.packageName, false)
        }
        log(
            type = SecurityEventType.RECOVERY_COMPLETED,
            packageName = null,
            resultLabel = "VAULT_RESET",
            severity = SecurityEventSeverity.CRITICAL,
            description = "Security vault reset via Recovery Center; app list preserved.",
            nowMillis = nowMillis
        )
    }

    suspend fun clearEventsAfterAuth(masterPin: String): PinAuthResult {
        val auth = authenticateMaster(masterPin)
        if (auth == PinAuthResult.Success) {
            eventRepository.clearEvents()
        }
        return auth
    }

    fun onAppBackgrounded() {
        pinAuthManager.onAppBackgrounded()
    }

    suspend fun log(
        type: SecurityEventType,
        packageName: String?,
        resultLabel: String,
        severity: SecurityEventSeverity,
        description: String,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (!securitySettingsFlow.value.protectionPolicy.securityEventLoggingEnabled) return
        eventRepository.recordEvent(
            SecurityEvent(
                id = UUID.randomUUID().toString(),
                type = type,
                timestampMillis = nowMillis,
                packageName = packageName,
                resultLabel = resultLabel,
                severity = severity,
                description = description
            )
        )
    }
}
