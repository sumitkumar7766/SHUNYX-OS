package com.shunyx.os.domain.security

import com.shunyx.os.domain.model.PinAuthResult
import com.shunyx.os.domain.model.PinHashRecord
import com.shunyx.os.domain.model.PinValidationResult
import com.shunyx.os.domain.model.ProtectionPolicyConfig
import com.shunyx.os.domain.model.SecurityPolicy
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.SetupPinResult
import com.shunyx.os.domain.model.VaultIntegrityStatus
import kotlinx.coroutines.flow.StateFlow

interface SecureCredentialRepository {
    val securitySettingsFlow: StateFlow<SecuritySettings>
    val vaultIntegrityFlow: StateFlow<VaultIntegrityStatus>
    suspend fun getMasterPinRecord(): PinHashRecord?
    suspend fun saveMasterPinRecord(record: PinHashRecord)
    suspend fun clearMasterPinRecord()
    suspend fun getAppPinRecord(packageName: String): PinHashRecord?
    suspend fun getAllAppPinRecords(): Map<String, PinHashRecord>
    suspend fun saveAppPinRecord(packageName: String, record: PinHashRecord)
    suspend fun removeAppPinRecord(packageName: String)
    suspend fun clearAllAppPinRecords()
    suspend fun updatePolicy(policy: SecurityPolicy)
    suspend fun updateProtectionPolicy(protectionPolicy: ProtectionPolicyConfig)
    suspend fun resetSecurityVault()
    suspend fun getRemainingCooldownSeconds(packageName: String, nowMillis: Long): Long
}

class PinAuthenticationManager(
    private val credentialRepository: SecureCredentialRepository,
    private val policyManager: SecurityPolicyManager = SecurityPolicyManager(),
    val sessionManager: SessionManager = SessionManager(),
    private val rapidSubmissionGuardMs: Long = 350L
) {
    val securitySettingsFlow: StateFlow<SecuritySettings> =
        credentialRepository.securitySettingsFlow

    suspend fun isMasterPinConfigured(): Boolean =
        credentialRepository.getMasterPinRecord() != null

    fun isMasterSessionActive(): Boolean =
        sessionManager.isMasterSessionActive()

    fun clearSession() {
        sessionManager.invalidateSession()
    }

    fun onAppBackgrounded() {
        val lockOnBg = securitySettingsFlow.value.protectionPolicy.lockOnBackground
        sessionManager.onAppBackgrounded(lockOnBg)
    }

    suspend fun setupMasterPin(
        pin: String,
        confirmPin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SetupPinResult {
        val policy = securitySettingsFlow.value.policy
        val validation = PinHasher.validatePinFormat(pin, policy.minPinLength, policy.maxPinLength)
        if (validation is PinValidationResult.Invalid) {
            return SetupPinResult.ValidationError(validation.reason)
        }
        if (pin != confirmPin) {
            return SetupPinResult.ValidationError("PIN confirmation does not match.")
        }
        val record = PinHasher.hashPin(pin = pin, nowMillis = nowMillis)
        credentialRepository.saveMasterPinRecord(record)
        sessionManager.startMasterSession(policy.sessionTimeoutSeconds)
        return SetupPinResult.Success
    }

    suspend fun verifyMasterPin(
        pin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinAuthResult {
        val policy = securitySettingsFlow.value.policy
        val record = credentialRepository.getMasterPinRecord() ?: return PinAuthResult.NotConfigured

        val lockoutSeconds = policyManager.remainingLockoutSeconds(record, nowMillis, policy.maxCooldownSeconds)
        if (lockoutSeconds > 0L) {
            return PinAuthResult.LockedOut(lockoutSeconds)
        }

        if (!sessionManager.checkRapidSubmissionAllowed(rapidSubmissionGuardMs)) {
            return PinAuthResult.InvalidPin(policyManager.remainingAttemptsBeforeCooldown(record, policy))
        }

        return if (PinHasher.verifyPin(pin, record)) {
            credentialRepository.saveMasterPinRecord(policyManager.recordSuccess(record, nowMillis))
            sessionManager.startMasterSession(policy.sessionTimeoutSeconds)
            PinAuthResult.Success
        } else {
            sessionManager.markFailedSubmission()
            val updated = policyManager.recordFailure(record, nowMillis, policy)
            credentialRepository.saveMasterPinRecord(updated)
            val newLockout = policyManager.remainingLockoutSeconds(updated, nowMillis, policy.maxCooldownSeconds)
            if (newLockout > 0L) {
                PinAuthResult.LockedOut(newLockout)
            } else {
                val remaining = policyManager.remainingAttemptsBeforeCooldown(updated, policy)
                PinAuthResult.InvalidPin(remaining)
            }
        }
    }

    suspend fun changeMasterPin(
        currentPin: String,
        newPin: String,
        confirmPin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SetupPinResult {
        val authResult = verifyMasterPin(currentPin, nowMillis)
        if (authResult != PinAuthResult.Success) {
            return SetupPinResult.AuthError(authResult)
        }
        return setupMasterPin(newPin, confirmPin, nowMillis)
    }

    suspend fun setupAppPin(
        packageName: String,
        pin: String,
        confirmPin: String,
        nowMillis: Long = System.currentTimeMillis(),
        allowSameAsMaster: Boolean = false
    ): SetupPinResult {
        val policy = securitySettingsFlow.value.policy
        val validation = PinHasher.validatePinFormat(pin, policy.minPinLength, policy.maxPinLength)
        if (validation is PinValidationResult.Invalid) {
            return SetupPinResult.ValidationError(validation.reason)
        }
        if (pin != confirmPin) {
            return SetupPinResult.ValidationError("PIN confirmation does not match.")
        }
        if (!allowSameAsMaster) {
            val masterRecord = credentialRepository.getMasterPinRecord()
            if (masterRecord != null && PinHasher.verifyPin(pin, masterRecord)) {
                return SetupPinResult.ValidationError("App PIN should differ from Master Security PIN.")
            }
        }
        val record = PinHasher.hashPin(pin = pin, nowMillis = nowMillis)
        credentialRepository.saveAppPinRecord(packageName, record)
        return SetupPinResult.Success
    }

    suspend fun verifyAppPin(
        packageName: String,
        pin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinAuthResult {
        val policy = securitySettingsFlow.value.policy
        val record = credentialRepository.getAppPinRecord(packageName) ?: return PinAuthResult.NotConfigured

        val lockoutSeconds = policyManager.remainingLockoutSeconds(record, nowMillis, policy.maxCooldownSeconds)
        if (lockoutSeconds > 0L) {
            return PinAuthResult.LockedOut(lockoutSeconds)
        }

        if (!sessionManager.checkRapidSubmissionAllowed(rapidSubmissionGuardMs)) {
            return PinAuthResult.InvalidPin(policyManager.remainingAttemptsBeforeCooldown(record, policy))
        }

        return if (PinHasher.verifyPin(pin, record)) {
            credentialRepository.saveAppPinRecord(packageName, policyManager.recordSuccess(record, nowMillis))
            PinAuthResult.Success
        } else {
            sessionManager.markFailedSubmission()
            val updated = policyManager.recordFailure(record, nowMillis, policy)
            credentialRepository.saveAppPinRecord(packageName, updated)
            val newLockout = policyManager.remainingLockoutSeconds(updated, nowMillis, policy.maxCooldownSeconds)
            if (newLockout > 0L) {
                PinAuthResult.LockedOut(newLockout)
            } else {
                val remaining = policyManager.remainingAttemptsBeforeCooldown(updated, policy)
                PinAuthResult.InvalidPin(remaining)
            }
        }
    }

    suspend fun resetAppPinWithMaster(
        packageName: String,
        masterPin: String,
        newPin: String,
        confirmPin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SetupPinResult {
        val masterAuth = verifyMasterPin(masterPin, nowMillis)
        if (masterAuth != PinAuthResult.Success) {
            return SetupPinResult.AuthError(masterAuth)
        }
        return setupAppPin(packageName, newPin, confirmPin, nowMillis)
    }

    suspend fun removeAppPinWithMaster(
        packageName: String,
        masterPin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinAuthResult {
        val masterAuth = verifyMasterPin(masterPin, nowMillis)
        if (masterAuth == PinAuthResult.Success) {
            credentialRepository.removeAppPinRecord(packageName)
        }
        return masterAuth
    }

    suspend fun updatePolicy(policy: SecurityPolicy) {
        credentialRepository.updatePolicy(policy)
    }

    suspend fun updateProtectionPolicy(protectionPolicy: ProtectionPolicyConfig) {
        credentialRepository.updateProtectionPolicy(protectionPolicy)
    }
}
