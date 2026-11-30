package com.shunyx.os.domain.security

import com.shunyx.os.domain.model.PinAuthResult
import com.shunyx.os.domain.model.PinHashRecord
import com.shunyx.os.domain.model.PinValidationResult
import com.shunyx.os.domain.model.ProtectionPolicyConfig
import com.shunyx.os.domain.model.SecurityPolicy
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.SetupPinResult
import com.shunyx.os.domain.model.VaultIntegrityStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinSecurityTest {

    private class InMemoryCredentialRepository : SecureCredentialRepository {
        private var master: PinHashRecord? = null
        private val apps = mutableMapOf<String, PinHashRecord>()
        private val _settings = MutableStateFlow(SecuritySettings())
        private val _integrity = MutableStateFlow(VaultIntegrityStatus.HEALTHY)
        override val securitySettingsFlow: StateFlow<SecuritySettings> = _settings
        override val vaultIntegrityFlow: StateFlow<VaultIntegrityStatus> = _integrity

        override suspend fun getMasterPinRecord(): PinHashRecord? = master
        override suspend fun saveMasterPinRecord(record: PinHashRecord) {
            master = record
            _settings.value = _settings.value.copy(masterPinConfigured = true)
        }
        override suspend fun clearMasterPinRecord() {
            master = null
            _settings.value = _settings.value.copy(masterPinConfigured = false)
        }
        override suspend fun getAppPinRecord(packageName: String): PinHashRecord? = apps[packageName]
        override suspend fun getAllAppPinRecords(): Map<String, PinHashRecord> = apps.toMap()
        override suspend fun saveAppPinRecord(packageName: String, record: PinHashRecord) {
            apps[packageName] = record
        }
        override suspend fun removeAppPinRecord(packageName: String) {
            apps.remove(packageName)
        }
        override suspend fun clearAllAppPinRecords() {
            apps.clear()
        }
        override suspend fun updatePolicy(policy: SecurityPolicy) {
            _settings.value = _settings.value.copy(policy = policy)
        }
        override suspend fun updateProtectionPolicy(protectionPolicy: ProtectionPolicyConfig) {
            _settings.value = _settings.value.copy(protectionPolicy = protectionPolicy)
        }
        override suspend fun resetSecurityVault() {
            master = null
            apps.clear()
            _settings.value = SecuritySettings()
        }
        override suspend fun getRemainingCooldownSeconds(packageName: String, nowMillis: Long): Long {
            val rec = apps[packageName] ?: return 0L
            return SecurityPolicyManager().remainingLockoutSeconds(rec, nowMillis)
        }
    }

    @Test
    fun pinHasher_saltUniquenessAndNoPlaintext() {
        val pin = "1122"
        val rec1 = PinHasher.hashPin(pin, nowMillis = 1000L)
        val rec2 = PinHasher.hashPin(pin, nowMillis = 1000L)

        assertNotEquals(rec1.saltBase64, rec2.saltBase64)
        assertNotEquals(rec1.hashBase64, rec2.hashBase64)
        assertFalse(rec1.hashBase64.contains(pin))
        assertTrue(PinHasher.verifyPin(pin, rec1))
        assertTrue(PinHasher.verifyPin(pin, rec2))
        assertFalse(PinHasher.verifyPin("8844", rec1))
    }

    @Test
    fun pinHasher_validatesFormat() {
        assertTrue(PinHasher.validatePinFormat("") is PinValidationResult.Invalid)
        assertTrue(PinHasher.validatePinFormat("123") is PinValidationResult.Invalid)
        assertTrue(PinHasher.validatePinFormat("12ab") is PinValidationResult.Invalid)
        assertTrue(PinHasher.validatePinFormat("123456789") is PinValidationResult.Invalid)
        assertEquals(PinValidationResult.Valid, PinHasher.validatePinFormat("1122"))
    }

    @Test
    fun pinAuthManager_setupVerifyLockoutExpiryAndRecovery_work() = kotlinx.coroutines.test.runTest {
        val repo = InMemoryCredentialRepository()
        val manager = PinAuthenticationManager(repo, rapidSubmissionGuardMs = 0L)

        // Mismatched confirmation rejected
        assertTrue(manager.setupMasterPin("9900", "9901") is SetupPinResult.ValidationError)

        // Master PIN setup
        assertEquals(SetupPinResult.Success, manager.setupMasterPin("9900", "9900", nowMillis = 1000L))
        assertTrue(manager.isMasterPinConfigured())
        assertEquals(PinAuthResult.Success, manager.verifyMasterPin("9900", nowMillis = 1000L))

        // App PIN cannot match Master PIN
        assertTrue(manager.setupAppPin("com.whatsapp", "9900", "9900") is SetupPinResult.ValidationError)

        // Setup distinct App PIN
        assertEquals(SetupPinResult.Success, manager.setupAppPin("com.whatsapp", "1122", "1122", nowMillis = 1000L))
        assertEquals(PinAuthResult.Success, manager.verifyAppPin("com.whatsapp", "1122", nowMillis = 2000L))

        // 5 incorrect attempts trigger cooldown
        for (attempt in 1..4) {
            val res = manager.verifyAppPin("com.whatsapp", "0000", nowMillis = 3000L)
            assertEquals(PinAuthResult.InvalidPin(5 - attempt), res)
        }
        val fifth = manager.verifyAppPin("com.whatsapp", "0000", nowMillis = 3000L)
        assertTrue(fifth is PinAuthResult.LockedOut)
        assertEquals(30L, (fifth as PinAuthResult.LockedOut).remainingSeconds)

        // Even correct PIN is blocked during cooldown
        val duringLockout = manager.verifyAppPin("com.whatsapp", "1122", nowMillis = 10_000L)
        assertTrue(duringLockout is PinAuthResult.LockedOut)

        // Cooldown expires after 30s
        val afterCooldown = manager.verifyAppPin("com.whatsapp", "1122", nowMillis = 34_000L)
        assertEquals(PinAuthResult.Success, afterCooldown)

        // Recovery via Master PIN resets App PIN
        assertEquals(
            SetupPinResult.Success,
            manager.resetAppPinWithMaster("com.whatsapp", "9900", "4455", "4455", nowMillis = 35_000L)
        )
        assertEquals(PinAuthResult.Success, manager.verifyAppPin("com.whatsapp", "4455", nowMillis = 36_000L))

        // Remove App PIN with Master PIN
        assertEquals(PinAuthResult.Success, manager.removeAppPinWithMaster("com.whatsapp", "9900", nowMillis = 37_000L))
        assertNull(repo.getAppPinRecord("com.whatsapp"))
    }
}
