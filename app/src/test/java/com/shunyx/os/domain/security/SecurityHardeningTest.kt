package com.shunyx.os.domain.security

import com.shunyx.os.data.apps.AliasMutationResult
import com.shunyx.os.data.apps.AliasRepository
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.data.security.SecurityEventRepository
import com.shunyx.os.domain.model.AppAlias
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.PinAuthResult
import com.shunyx.os.domain.model.PinHashRecord
import com.shunyx.os.domain.model.ProtectionPolicyConfig
import com.shunyx.os.domain.model.SecurityEvent
import com.shunyx.os.domain.model.SecurityPolicy
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.VaultIntegrityStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityHardeningTest {

    private class FakeCredRepo(
        var vaultStatus: VaultIntegrityStatus = VaultIntegrityStatus.HEALTHY
    ) : SecureCredentialRepository {
        var master: PinHashRecord? = null
        val apps = mutableMapOf<String, PinHashRecord>()
        private val _settings = MutableStateFlow(SecuritySettings())
        private val _integrity = MutableStateFlow(vaultStatus)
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
        override suspend fun saveAppPinRecord(packageName: String, record: PinHashRecord) { apps[packageName] = record }
        override suspend fun removeAppPinRecord(packageName: String) { apps.remove(packageName) }
        override suspend fun clearAllAppPinRecords() { apps.clear() }
        override suspend fun updatePolicy(policy: SecurityPolicy) { _settings.value = _settings.value.copy(policy = policy) }
        override suspend fun updateProtectionPolicy(protectionPolicy: ProtectionPolicyConfig) {
            _settings.value = _settings.value.copy(protectionPolicy = protectionPolicy)
        }
        override suspend fun resetSecurityVault() {
            master = null
            apps.clear()
            _integrity.value = VaultIntegrityStatus.HEALTHY
            _settings.value = SecuritySettings()
        }
        override suspend fun getRemainingCooldownSeconds(packageName: String, nowMillis: Long) = 0L
    }

    private class FakeEventRepo : SecurityEventRepository {
        val list = mutableListOf<SecurityEvent>()
        private val flow = MutableStateFlow<List<SecurityEvent>>(emptyList())
        override val eventsFlow: Flow<List<SecurityEvent>> = flow
        override suspend fun recordEvent(event: SecurityEvent) {
            list.add(0, event)
            flow.value = list.toList()
        }
        override suspend fun clearEvents() {
            list.clear()
            flow.value = emptyList()
        }
    }

    private class FakeManagedRepo : ManagedAppRepository {
        val flow = MutableStateFlow<List<ManagedApp>>(emptyList())
        override val managedAppsFlow: Flow<List<ManagedApp>> = flow
        override suspend fun upsertManagedApp(app: ManagedApp) { flow.value = flow.value + app }
        override suspend fun upsertManagedApps(apps: List<ManagedApp>) { flow.value = apps }
        override suspend fun removeManagedApp(packageName: String) { flow.value = flow.value.filterNot { it.packageName == packageName } }
        override suspend fun clearAllManagedApps() { flow.value = emptyList() }
        override suspend fun updateProtection(packageName: String, isProtected: Boolean) {
            flow.value = flow.value.map { if (it.packageName == packageName) it.copy(isProtected = isProtected) else it }
        }
        override suspend fun updateCustomAlias(packageName: String, alias: String?) {}
        override suspend fun updateLastAuthenticated(packageName: String, timestampMillis: Long) {}
    }

    private class FakeAliasRepo : AliasRepository {
        override val aliasesFlow: Flow<List<AppAlias>> = MutableStateFlow(emptyList())
        override suspend fun createAlias(rawAlias: String, packageName: String, nowMillis: Long) = AliasMutationResult.Error("unused")
        override suspend fun deleteAlias(rawAlias: String) = false
        override suspend fun deleteAliasesForPackage(packageName: String) {}
        override suspend fun clearAllAliases() {}
    }

    @Test
    fun sessionManager_handlesTimeoutBackgroundAndFreshAuth() {
        var now = 10_000L
        val session = SessionManager(monotonicMillisProvider = { now })

        session.startMasterSession(timeoutSeconds = 60)
        assertTrue(session.isMasterSessionActive())
        assertTrue(session.canSatisfyMasterAuth(requireFresh = false))
        assertFalse(session.canSatisfyMasterAuth(requireFresh = true))

        // Backgrounding invalidates when lockOnBackground = true
        session.onAppBackgrounded(lockOnBackground = true)
        assertFalse(session.isMasterSessionActive())

        // Expiration after timeout
        session.startMasterSession(timeoutSeconds = 30)
        now += 31_000L
        assertFalse(session.isMasterSessionActive())

        // Rapid submission guard
        session.markFailedSubmission()
        assertFalse(session.checkRapidSubmissionAllowed(minIntervalMs = 350L))
        now += 400L
        assertTrue(session.checkRapidSubmissionAllowed(minIntervalMs = 350L))
    }

    @Test
    fun policyManager_clampsBackwardsClockJumpAgainstPermanentLockout() {
        val policyMgr = SecurityPolicyManager()
        val record = PinHashRecord(
            hashBase64 = "abc",
            saltBase64 = "def",
            iterations = 120_000,
            lockoutUntilMillis = 10_000_000L
        )
        // Wall clock jumped backwards to 1_000L: clamped to maxCooldownSeconds (900s)
        val remaining = policyMgr.remainingLockoutSeconds(record, nowMillis = 1_000L, maxCooldownSeconds = 900)
        assertEquals(900L, remaining)
    }

    @Test
    fun integrityCheckManager_detectsCorruptionAndMissingCredentials() {
        val checker = IntegrityCheckManager()
        val corrupted = checker.validate(
            vaultStatus = VaultIntegrityStatus.CORRUPTED_VAULT,
            settings = SecuritySettings(),
            masterRecord = null,
            appRecords = emptyMap(),
            managedApps = emptyList()
        )
        assertFalse(corrupted.isHealthy)
        assertEquals(VaultIntegrityStatus.CORRUPTED_VAULT, corrupted.status)

        val missingAppCred = checker.validate(
            vaultStatus = VaultIntegrityStatus.HEALTHY,
            settings = SecuritySettings(),
            masterRecord = null,
            appRecords = emptyMap(),
            managedApps = listOf(ManagedApp("com.whatsapp", "WhatsApp", 1000L, isProtected = true))
        )
        assertFalse(missingAppCred.isHealthy)
        assertEquals("MISSING_APP_CREDENTIAL", missingAppCred.issues.first().code)
    }

    @Test
    fun securityEngine_logsSanitizedEventsAndPerformsSafeRecoveryReset() = kotlinx.coroutines.test.runTest {
        val credRepo = FakeCredRepo()
        val eventRepo = FakeEventRepo()
        val managedRepo = FakeManagedRepo()
        val pinMgr = PinAuthenticationManager(credRepo)
        val engine = SecurityEngine(credRepo, pinMgr, eventRepo, managedRepo, FakeAliasRepo())

        pinMgr.setupMasterPin("9900", "9900", nowMillis = 1000L)
        pinMgr.setupAppPin("com.whatsapp", "1122", "1122", nowMillis = 1000L)
        managedRepo.upsertManagedApp(ManagedApp("com.whatsapp", "WhatsApp", 1000L, isProtected = true))

        assertEquals(PinAuthResult.Success, engine.authenticateAppLaunch("com.whatsapp", "1122", nowMillis = 2000L))
        assertTrue(eventRepo.list.none { it.description.contains("1122") || it.description.contains("9900") })

        engine.performSecurityRecoveryReset(managedRepo.flow.value, nowMillis = 3000L)
        assertFalse(managedRepo.flow.value.first().isProtected)
        assertFalse(pinMgr.isMasterPinConfigured())
    }
}
