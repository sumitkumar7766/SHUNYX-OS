package com.shunyx.os.domain.usecase

import com.shunyx.os.data.apps.AliasMutationResult
import com.shunyx.os.data.apps.AliasRepository
import com.shunyx.os.data.apps.AliasValidator
import com.shunyx.os.data.apps.AppLaunchManager
import com.shunyx.os.data.apps.LaunchOutcome
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.domain.model.AppAlias
import com.shunyx.os.domain.model.InstalledAppInfo
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.PinAuthResult
import com.shunyx.os.domain.model.PinHashRecord
import com.shunyx.os.domain.model.ProtectionPolicyConfig
import com.shunyx.os.domain.model.SecurityPolicy
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.VaultIntegrityStatus
import com.shunyx.os.domain.security.PinAuthenticationManager
import com.shunyx.os.domain.security.SecureCredentialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppManagementTest {

    private class FakeManagedAppRepository : ManagedAppRepository {
        val state = MutableStateFlow<List<ManagedApp>>(emptyList())
        override val managedAppsFlow: Flow<List<ManagedApp>> = state
        override suspend fun upsertManagedApp(app: ManagedApp) = upsertManagedApps(listOf(app))
        override suspend fun upsertManagedApps(apps: List<ManagedApp>) {
            val map = state.value.associateBy { it.packageName }.toMutableMap()
            apps.forEach { map[it.packageName] = it }
            state.value = map.values.toList()
        }
        override suspend fun removeManagedApp(packageName: String) {
            state.value = state.value.filterNot { it.packageName == packageName }
        }
        override suspend fun clearAllManagedApps() {
            state.value = emptyList()
        }
        override suspend fun updateProtection(packageName: String, isProtected: Boolean) {
            state.value = state.value.map {
                if (it.packageName == packageName) it.copy(isProtected = isProtected) else it
            }
        }
        override suspend fun updateCustomAlias(packageName: String, alias: String?) {
            state.value = state.value.map {
                if (it.packageName == packageName) it.copy(customAlias = alias) else it
            }
        }
        override suspend fun updateLastAuthenticated(packageName: String, timestampMillis: Long) {
            state.value = state.value.map {
                if (it.packageName == packageName) it.copy(lastAuthenticatedTimestamp = timestampMillis) else it
            }
        }
    }

    private class FakeAliasRepository : AliasRepository {
        val state = MutableStateFlow<List<AppAlias>>(emptyList())
        override val aliasesFlow: Flow<List<AppAlias>> = state
        override suspend fun createAlias(rawAlias: String, packageName: String, nowMillis: Long): AliasMutationResult {
            val normalized = AliasValidator.normalize(rawAlias)
            val err = AliasValidator.validate(normalized, state.value)
            if (err != null) return AliasMutationResult.Error(err)
            val item = AppAlias(normalized, packageName, nowMillis, true)
            state.value = state.value + item
            return AliasMutationResult.Success(item)
        }
        override suspend fun deleteAlias(rawAlias: String): Boolean {
            val norm = AliasValidator.normalize(rawAlias)
            val before = state.value.size
            state.value = state.value.filterNot { it.alias == norm }
            return state.value.size < before
        }
        override suspend fun deleteAliasesForPackage(packageName: String) {
            state.value = state.value.filterNot { it.packageName == packageName }
        }
        override suspend fun clearAllAliases() {
            state.value = emptyList()
        }
    }

    private class FakeCredRepo : SecureCredentialRepository {
        var master: PinHashRecord? = null
        val apps = mutableMapOf<String, PinHashRecord>()
        override val securitySettingsFlow: StateFlow<SecuritySettings> = MutableStateFlow(SecuritySettings())
        override val vaultIntegrityFlow: StateFlow<VaultIntegrityStatus> = MutableStateFlow(VaultIntegrityStatus.HEALTHY)
        override suspend fun getMasterPinRecord() = master
        override suspend fun saveMasterPinRecord(record: PinHashRecord) { master = record }
        override suspend fun clearMasterPinRecord() { master = null }
        override suspend fun getAppPinRecord(packageName: String) = apps[packageName]
        override suspend fun getAllAppPinRecords(): Map<String, PinHashRecord> = apps.toMap()
        override suspend fun saveAppPinRecord(packageName: String, record: PinHashRecord) { apps[packageName] = record }
        override suspend fun removeAppPinRecord(packageName: String) { apps.remove(packageName) }
        override suspend fun clearAllAppPinRecords() { apps.clear() }
        override suspend fun updatePolicy(policy: SecurityPolicy) {}
        override suspend fun updateProtectionPolicy(protectionPolicy: ProtectionPolicyConfig) {}
        override suspend fun resetSecurityVault() { master = null; apps.clear() }
        override suspend fun getRemainingCooldownSeconds(packageName: String, nowMillis: Long) = 0L
    }

    private class FakeLaunchManager : AppLaunchManager {
        val launchedPackages = mutableListOf<String>()
        override fun launchApp(packageName: String): LaunchOutcome {
            launchedPackages.add(packageName)
            return LaunchOutcome.Launched
        }
    }

    @Test
    fun importSingleAndDuplicateAndBulkImport_workCorrectly() = kotlinx.coroutines.test.runTest {
        val managedRepo = FakeManagedAppRepository()
        val credRepo = FakeCredRepo()
        val pinMgr = PinAuthenticationManager(credRepo, rapidSubmissionGuardMs = 0L)
        val importUseCase = AppImportUseCase(managedRepo, pinMgr)

        val wa = InstalledAppInfo("com.whatsapp", "WhatsApp", isSystemApp = false)
        val ig = InstalledAppInfo("com.instagram.android", "Instagram", isSystemApp = false)
        val disabled = InstalledAppInfo("com.disabled", "Disabled", isSystemApp = false, isEnabled = false)

        // Single protected import
        val res = importUseCase.importSingleApp(wa, protectWithPin = true, pin = "1122", confirmPin = "1122")
        assertTrue(res is SingleImportResult.Success)

        // Duplicate import rejected
        val dup = importUseCase.importSingleApp(wa, protectWithPin = false, existingManagedApps = managedRepo.state.value)
        assertTrue(dup is SingleImportResult.ValidationError)

        // Bulk import imports Instagram, counts WhatsApp as already imported, skips disabled
        val bulk = importUseCase.importAllApps(
            discoveredApps = listOf(wa, ig, disabled),
            existingManagedApps = managedRepo.state.value
        )
        assertEquals(3, bulk.totalDetected)
        assertEquals(1, bulk.importedCount)
        assertEquals(1, bulk.alreadyImportedCount)
        assertEquals(1, bulk.skippedCount)
        assertFalse(managedRepo.state.value.first { it.packageName == "com.instagram.android" }.isProtected)
    }

    @Test
    fun launchValidation_handlesProtectedUnprotectedAndUninstalled() {
        val launcher = FakeLaunchManager()
        val launchUseCase = LaunchAppUseCase(launcher)

        val protectedApp = ManagedApp("com.whatsapp", "WhatsApp", 1000L, isProtected = true, isInstalled = true)
        val openApp = ManagedApp("com.instagram.android", "Instagram", 1000L, isProtected = false, isInstalled = true)

        // Uninstalled externally -> NotInstalled
        val uninstalled = launchUseCase.requestLaunch(openApp, isCurrentlyInstalled = false)
        assertEquals(LaunchCheckResult.Completed(LaunchOutcome.NotInstalled), uninstalled)

        // Protected -> RequiresPin (never launches directly!)
        val protectedCheck = launchUseCase.requestLaunch(protectedApp, isCurrentlyInstalled = true)
        assertTrue(protectedCheck is LaunchCheckResult.RequiresPin)
        assertTrue(launcher.launchedPackages.isEmpty())

        // Unprotected -> Launched
        val openCheck = launchUseCase.requestLaunch(openApp, isCurrentlyInstalled = true)
        assertEquals(LaunchCheckResult.Completed(LaunchOutcome.Launched), openCheck)
        assertEquals(listOf("com.instagram.android"), launcher.launchedPackages)
    }

    @Test
    fun aliasValidator_andRemoval_workCorrectly() = kotlinx.coroutines.test.runTest {
        val aliasRepo = FakeAliasRepository()
        val managedRepo = FakeManagedAppRepository()
        val credRepo = FakeCredRepo()
        val pinMgr = PinAuthenticationManager(credRepo, rapidSubmissionGuardMs = 0L)
        val secUseCase = ManageAppSecurityUseCase(managedRepo, aliasRepo, pinMgr)

        pinMgr.setupMasterPin("9900", "9900")
        managedRepo.upsertManagedApp(ManagedApp("com.whatsapp", "WhatsApp", 1000L, isProtected = true))
        pinMgr.setupAppPin("com.whatsapp", "1122", "1122")

        // Reserved command rejected
        assertTrue(aliasRepo.createAlias("help", "com.whatsapp") is AliasMutationResult.Error)
        // Unsafe chars rejected
        assertTrue(aliasRepo.createAlias("wa;rm", "com.whatsapp") is AliasMutationResult.Error)
        // Valid alias created
        assertTrue(aliasRepo.createAlias("WA", "com.whatsapp") is AliasMutationResult.Success)
        // Duplicate alias rejected
        assertTrue(aliasRepo.createAlias("wa", "com.whatsapp") is AliasMutationResult.Error)

        // Removing protected app requires master PIN and cleans up alias + PIN record
        assertTrue(secUseCase.removeProtectedAppWithMaster("com.whatsapp", "0000") is PinAuthResult.InvalidPin)
        assertEquals(PinAuthResult.Success, secUseCase.removeProtectedAppWithMaster("com.whatsapp", "9900"))
        assertTrue(managedRepo.managedAppsFlow.first().isEmpty())
        assertTrue(aliasRepo.aliasesFlow.first().isEmpty())
        assertNull(credRepo.getAppPinRecord("com.whatsapp"))
    }
}
