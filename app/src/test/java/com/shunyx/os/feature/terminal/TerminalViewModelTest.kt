package com.shunyx.os.feature.terminal

import android.graphics.drawable.Drawable
import com.shunyx.os.data.apps.AliasMutationResult
import com.shunyx.os.data.apps.AliasRepository
import com.shunyx.os.data.apps.ApplicationDiscoveryRepository
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.data.preferences.SettingsRepository
import com.shunyx.os.data.system.SystemControlRepository
import com.shunyx.os.data.system.SystemStatusRepository
import com.shunyx.os.domain.command.CommandEngine
import com.shunyx.os.domain.command.TerminalAction
import com.shunyx.os.domain.command.TerminalDestination
import com.shunyx.os.domain.model.AppAlias
import com.shunyx.os.domain.model.ClockFormatMode
import com.shunyx.os.domain.model.DiscoveryResult
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.MatrixPowerMode
import com.shunyx.os.domain.model.PinHashRecord
import com.shunyx.os.domain.model.ProtectionPolicyConfig
import com.shunyx.os.domain.model.SecurityPolicy
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.SystemActionResult
import com.shunyx.os.domain.model.SystemControlSnapshot
import com.shunyx.os.domain.model.SystemSettingsTarget
import com.shunyx.os.domain.model.SystemStatusSnapshot
import com.shunyx.os.domain.model.TerminalFontSize
import com.shunyx.os.domain.model.UserPreferences
import com.shunyx.os.domain.model.VaultIntegrityStatus
import com.shunyx.os.domain.security.PinAuthenticationManager
import com.shunyx.os.domain.security.SecureCredentialRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TerminalViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeSettingsRepository : SettingsRepository {
        private val flow = MutableStateFlow(UserPreferences())
        override val preferencesFlow: Flow<UserPreferences> = flow
        override suspend fun setMatrixEnabled(enabled: Boolean) { flow.value = flow.value.copy(matrixEnabled = enabled) }
        override suspend fun setClockFormatMode(mode: ClockFormatMode) { flow.value = flow.value.copy(clockFormatMode = mode) }
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) { flow.value = flow.value.copy(hapticFeedbackEnabled = enabled) }
        override suspend fun setTerminalFontSize(fontSize: TerminalFontSize) { flow.value = flow.value.copy(terminalFontSize = fontSize) }
        override suspend fun setShowSystemApps(show: Boolean) { flow.value = flow.value.copy(showSystemApps = show) }
        override suspend fun setTerminalHistoryEnabled(enabled: Boolean) { flow.value = flow.value.copy(terminalHistoryEnabled = enabled) }
        override suspend fun setTerminalSuggestionsEnabled(enabled: Boolean) { flow.value = flow.value.copy(terminalSuggestionsEnabled = enabled) }
        override suspend fun setHideSensitiveNotifications(hide: Boolean) { flow.value = flow.value.copy(hideSensitiveNotifications = hide) }
        override suspend fun setImmersiveModeEnabled(enabled: Boolean) { flow.value = flow.value.copy(immersiveModeEnabled = enabled) }
        override suspend fun setMatrixPowerMode(mode: MatrixPowerMode) { flow.value = flow.value.copy(matrixPowerMode = mode) }
        override suspend fun setBatterySaverProfileEnabled(enabled: Boolean) { flow.value = flow.value.copy(batterySaverProfileEnabled = enabled) }
        override suspend fun setOperatorIdentityName(name: String) { flow.value = flow.value.copy(operatorIdentityName = name) }
    }

    private class FakeSystemStatusRepository : SystemStatusRepository {
        var refreshCount = 0
        private val state = MutableStateFlow(SystemStatusSnapshot(isLoading = false))
        override val statusFlow: StateFlow<SystemStatusSnapshot> = state
        override fun refreshDynamicMetrics() { refreshCount++ }
    }

    private class FakeSystemControlRepository : SystemControlRepository {
        override val controlFlow: StateFlow<SystemControlSnapshot> = MutableStateFlow(SystemControlSnapshot())
        override fun refreshControls() {}
        override fun toggleFlashlight() = SystemActionResult.Success("FLASHLIGHT ON")
        override fun setSystemBrightness(value0To255: Int) = SystemActionResult.Success("OK")
        override fun setMediaVolumePercent(percent: Int) = SystemActionResult.Success("OK")
        override fun setMediaVolumeRaw(level: Int) = SystemActionResult.Success("OK")
        override fun toggleDnd() = SystemActionResult.Success("OK")
        override fun openSettingsTarget(target: SystemSettingsTarget) = SystemActionResult.Success("OK")
    }

    private class FakeDiscoveryRepository : ApplicationDiscoveryRepository {
        override val discoveryFlow: StateFlow<DiscoveryResult> = MutableStateFlow(DiscoveryResult())
        override suspend fun refreshInstalledApps(force: Boolean) {}
        override fun isPackageInstalledAndEnabled(packageName: String): Boolean = true
        override fun getAppIcon(packageName: String): Drawable? = null
    }

    private class FakeManagedAppRepository : ManagedAppRepository {
        private val flow = MutableStateFlow<List<ManagedApp>>(emptyList())
        override val managedAppsFlow: Flow<List<ManagedApp>> = flow
        override suspend fun upsertManagedApp(app: ManagedApp) {}
        override suspend fun upsertManagedApps(apps: List<ManagedApp>) {}
        override suspend fun removeManagedApp(packageName: String) {}
        override suspend fun clearAllManagedApps() {}
        override suspend fun updateProtection(packageName: String, isProtected: Boolean) {}
        override suspend fun updateCustomAlias(packageName: String, alias: String?) {}
        override suspend fun updateLastAuthenticated(packageName: String, timestampMillis: Long) {}
    }

    private class FakeAliasRepository : AliasRepository {
        private val flow = MutableStateFlow<List<AppAlias>>(emptyList())
        override val aliasesFlow: Flow<List<AppAlias>> = flow
        override suspend fun createAlias(rawAlias: String, packageName: String, nowMillis: Long) =
            AliasMutationResult.Error("unused")
        override suspend fun deleteAlias(rawAlias: String): Boolean = false
        override suspend fun deleteAliasesForPackage(packageName: String) {}
        override suspend fun clearAllAliases() {}
    }

    private class FakeCredRepo : SecureCredentialRepository {
        override val securitySettingsFlow: StateFlow<SecuritySettings> = MutableStateFlow(SecuritySettings())
        override val vaultIntegrityFlow: StateFlow<VaultIntegrityStatus> = MutableStateFlow(VaultIntegrityStatus.HEALTHY)
        override suspend fun getMasterPinRecord(): PinHashRecord? = null
        override suspend fun saveMasterPinRecord(record: PinHashRecord) {}
        override suspend fun clearMasterPinRecord() {}
        override suspend fun getAppPinRecord(packageName: String): PinHashRecord? = null
        override suspend fun getAllAppPinRecords(): Map<String, PinHashRecord> = emptyMap()
        override suspend fun saveAppPinRecord(packageName: String, record: PinHashRecord) {}
        override suspend fun removeAppPinRecord(packageName: String) {}
        override suspend fun clearAllAppPinRecords() {}
        override suspend fun updatePolicy(policy: SecurityPolicy) {}
        override suspend fun updateProtectionPolicy(protectionPolicy: ProtectionPolicyConfig) {}
        override suspend fun resetSecurityVault() {}
        override suspend fun getRemainingCooldownSeconds(packageName: String, nowMillis: Long) = 0L
    }

    private fun createViewModel(
        statusRepo: FakeSystemStatusRepository = FakeSystemStatusRepository()
    ): TerminalViewModel = TerminalViewModel(
        commandEngine = CommandEngine.createDefaultPhase3(),
        systemStatusRepository = statusRepo,
        systemControlRepository = FakeSystemControlRepository(),
        settingsRepository = FakeSettingsRepository(),
        discoveryRepository = FakeDiscoveryRepository(),
        managedAppRepository = FakeManagedAppRepository(),
        aliasRepository = FakeAliasRepository(),
        pinAuthManager = PinAuthenticationManager(FakeCredRepo())
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_containsStartupBanner() = runTest {
        val vm = createViewModel()
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val lines = vm.uiState.value.entries.flatMap { it.lines }.map { it.text }
        assertTrue(lines.contains("SHUNYX // CYBER CORE"))
        collector.cancel()
    }

    @Test
    fun executeHelpAndClear_updatesAndClearsHistory() = runTest {
        val statusRepo = FakeSystemStatusRepository()
        val vm = createViewModel(statusRepo)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onInputChange("help")
        vm.executeCommand(systemIs24Hour = true)
        advanceUntilIdle()

        assertEquals("", vm.uiState.value.inputText)
        assertEquals(2, vm.uiState.value.entries.size)
        assertEquals(1, statusRepo.refreshCount)

        vm.onInputChange("clear")
        vm.executeCommand(systemIs24Hour = true)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.entries.isEmpty())
        collector.cancel()
    }

    @Test
    fun executeSettings_emitsNavigationAction() = runTest {
        val vm = createViewModel()
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.executeCommand("settings", systemIs24Hour = true)
        advanceUntilIdle()
        assertEquals(TerminalAction.Navigate(TerminalDestination.SETTINGS), vm.actionEvents.first())
        collector.cancel()
    }
}
