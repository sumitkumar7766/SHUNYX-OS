package com.shunyx.os.feature.apps

import android.graphics.drawable.Drawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shunyx.os.data.apps.AliasMutationResult
import com.shunyx.os.data.apps.AliasRepository
import com.shunyx.os.data.apps.ApplicationDiscoveryRepository
import com.shunyx.os.data.apps.LaunchOutcome
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.data.preferences.SettingsRepository
import com.shunyx.os.domain.model.AppAlias
import com.shunyx.os.domain.model.BulkImportResult
import com.shunyx.os.domain.model.DiscoveryResult
import com.shunyx.os.domain.model.InstalledAppInfo
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.PackageVisibilityStatus
import com.shunyx.os.domain.model.PinAuthResult
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.SetupPinResult
import com.shunyx.os.domain.model.UserPreferences
import com.shunyx.os.domain.security.PinAuthenticationManager
import com.shunyx.os.domain.usecase.AppImportUseCase
import com.shunyx.os.domain.usecase.LaunchAppUseCase
import com.shunyx.os.domain.usecase.LaunchCheckResult
import com.shunyx.os.domain.usecase.ManageAppSecurityUseCase
import com.shunyx.os.domain.usecase.SingleImportResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppsTab(val label: String) {
    ALL_IMPORTED("IMPORTED"),
    PROTECTED("PROTECTED"),
    UNPROTECTED("OPEN"),
    DISCOVER("DISCOVER")
}

sealed interface AppsModalState {
    data object None : AppsModalState
    data class ImportPrompt(val app: InstalledAppInfo) : AppsModalState
    data class ImportPinSetup(val app: InstalledAppInfo, val error: String? = null) : AppsModalState
    data class SetupMasterPin(
        val pendingAction: PendingMasterContinuation? = null,
        val error: String? = null
    ) : AppsModalState
    data class BulkImportConfirm(val eligibleCount: Int) : AppsModalState
    data class BulkImportSummary(val result: BulkImportResult) : AppsModalState
    data class AppDetails(val app: ManagedApp) : AppsModalState
    data class PinGateForLaunch(
        val app: ManagedApp,
        val authResult: PinAuthResult? = null,
        val allowExternalLaunch: Boolean = false
    ) : AppsModalState
    data class EnablePinForApp(val app: ManagedApp, val error: String? = null) : AppsModalState
    data class ChangePinForApp(
        val app: ManagedApp,
        val masterVerified: Boolean = false,
        val authResult: PinAuthResult? = null,
        val setupError: String? = null
    ) : AppsModalState
    data class MasterAuthForAction(
        val title: String,
        val app: ManagedApp,
        val actionType: MasterActionType,
        val authResult: PinAuthResult? = null
    ) : AppsModalState
    data class RemoveUnprotectedConfirm(val app: ManagedApp) : AppsModalState
    data class AliasManager(
        val prefillPackageName: String? = null,
        val prefillAlias: String = "",
        val error: String? = null
    ) : AppsModalState

    data class LockAllApps(
        val initialIdentityName: String = "",
        val error: String? = null
    ) : AppsModalState
}

enum class MasterActionType {
    UNLOCK_APP,
    REMOVE_APP,
    RECOVER_PIN
}

sealed interface PendingMasterContinuation {
    data class ImportProtected(val app: InstalledAppInfo) : PendingMasterContinuation
    data class LockApp(val app: ManagedApp) : PendingMasterContinuation
}

data class AppsUiState(
    val searchQuery: String = "",
    val selectedTab: AppsTab = AppsTab.ALL_IMPORTED,
    val managedApps: List<ManagedApp> = emptyList(),
    val discoveredApps: List<InstalledAppInfo> = emptyList(),
    val aliases: List<AppAlias> = emptyList(),
    val securitySettings: SecuritySettings = SecuritySettings(),
    val showSystemApps: Boolean = false,
    val operatorIdentityName: String = "",
    val visibilityStatus: PackageVisibilityStatus = PackageVisibilityStatus.OK,
    val discoveryError: String? = null,
    val modalState: AppsModalState = AppsModalState.None,
    val bannerMessage: String? = null
) {
    val importedCount: Int get() = managedApps.size
    val protectedCount: Int get() = managedApps.count { it.isProtected }
    val unprotectedCount: Int get() = managedApps.count { !it.isProtected }
    val availableCount: Int get() = discoveredApps.size
}

class AppsViewModel(
    private val discoveryRepository: ApplicationDiscoveryRepository,
    private val managedAppRepository: ManagedAppRepository,
    private val aliasRepository: AliasRepository,
    private val settingsRepository: SettingsRepository,
    private val pinAuthManager: PinAuthenticationManager,
    private val importUseCase: AppImportUseCase,
    private val launchUseCase: LaunchAppUseCase,
    private val securityUseCase: ManageAppSecurityUseCase
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")
    private val selectedTabFlow = MutableStateFlow(AppsTab.ALL_IMPORTED)
    private val modalStateFlow = MutableStateFlow<AppsModalState>(AppsModalState.None)
    private val bannerFlow = MutableStateFlow<String?>(null)

    private val baseDataFlow = combine(
        discoveryRepository.discoveryFlow,
        managedAppRepository.managedAppsFlow,
        aliasRepository.aliasesFlow,
        pinAuthManager.securitySettingsFlow,
        settingsRepository.preferencesFlow
    ) { discovery, managed, aliases, security, prefs ->
        BaseAppsData(discovery, managed, aliases, security, prefs)
    }

    val uiState: StateFlow<AppsUiState> = combine(
        baseDataFlow,
        searchQueryFlow,
        selectedTabFlow,
        modalStateFlow,
        bannerFlow
    ) { base, query, tab, modal, banner ->
        val installedSet = base.discovery.apps.map { it.packageName }.toSet()
        val aliasByPkg = base.aliases.filter { it.enabled }.associateBy { it.packageName }
        val enrichedManaged = base.managed.map { app ->
            val installed = if (base.discovery.apps.isEmpty()) {
                discoveryRepository.isPackageInstalledAndEnabled(app.packageName)
            } else {
                app.packageName in installedSet
            }
            app.copy(
                isInstalled = installed,
                customAlias = aliasByPkg[app.packageName]?.alias ?: app.customAlias
            )
        }
        val filteredDiscovered = if (base.prefs.showSystemApps) {
            base.discovery.apps
        } else {
            base.discovery.apps.filterNot { it.isSystemApp }
        }
        AppsUiState(
            searchQuery = query,
            selectedTab = tab,
            managedApps = enrichedManaged,
            discoveredApps = filteredDiscovered,
            aliases = base.aliases,
            securitySettings = base.security,
            showSystemApps = base.prefs.showSystemApps,
            operatorIdentityName = base.prefs.operatorIdentityName,
            visibilityStatus = base.discovery.visibilityStatus,
            discoveryError = base.discovery.errorMessage,
            modalState = modal,
            bannerMessage = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppsUiState()
    )

    fun refreshDiscovery(force: Boolean = false) {
        viewModelScope.launch {
            discoveryRepository.refreshInstalledApps(force)
        }
    }

    fun getAppIcon(packageName: String): Drawable? = discoveryRepository.getAppIcon(packageName)

    fun onSearchQueryChange(query: String) {
        searchQueryFlow.value = query
    }

    fun onSelectTab(tab: AppsTab) {
        selectedTabFlow.value = tab
        if (tab == AppsTab.DISCOVER) {
            refreshDiscovery(force = false)
        }
    }

    fun toggleShowSystemApps(show: Boolean) {
        viewModelScope.launch {
            settingsRepository.setShowSystemApps(show)
        }
    }

    fun dismissBanner() {
        bannerFlow.value = null
    }

    fun dismissModal() {
        modalStateFlow.value = AppsModalState.None
    }

    fun openLockAllApps() {
        val state = uiState.value
        if (state.managedApps.isEmpty()) {
            bannerFlow.value = "NO IMPORTED APPS TO LOCK."
            return
        }
        modalStateFlow.value = AppsModalState.LockAllApps(
            initialIdentityName = state.operatorIdentityName
        )
    }

    fun confirmLockAllApps(identityName: String, pin: String, confirmPin: String) {
        val trimmedName = identityName.trim()
        if (trimmedName.isBlank()) {
            modalStateFlow.value = AppsModalState.LockAllApps(
                initialIdentityName = identityName,
                error = "Identity proof name is required."
            )
            return
        }
        if (pin.length < 4 || !pin.all { it.isDigit() }) {
            modalStateFlow.value = AppsModalState.LockAllApps(
                initialIdentityName = trimmedName,
                error = "PIN must be at least 4 digits."
            )
            return
        }
        if (pin != confirmPin) {
            modalStateFlow.value = AppsModalState.LockAllApps(
                initialIdentityName = trimmedName,
                error = "PINs do not match."
            )
            return
        }

        viewModelScope.launch {
            settingsRepository.setOperatorIdentityName(trimmedName)
            if (!pinAuthManager.isMasterPinConfigured()) {
                pinAuthManager.setupMasterPin(pin, confirmPin)
            }
            val apps = uiState.value.managedApps
            var lockedCount = 0
            apps.forEach { app ->
                val result = securityUseCase.enableProtectionWithPin(app.packageName, pin, confirmPin)
                if (result is SetupPinResult.Success) {
                    lockedCount++
                }
            }
            modalStateFlow.value = AppsModalState.None
            bannerFlow.value = "LOCKED $lockedCount APPS WITH IDENTITY '$trimmedName'."
        }
    }

    fun openImportFlow(app: InstalledAppInfo) {
        modalStateFlow.value = AppsModalState.ImportPrompt(app)
    }

    fun importUnprotected(app: InstalledAppInfo) {
        viewModelScope.launch {
            val result = importUseCase.importSingleApp(
                installedApp = app,
                protectWithPin = false,
                existingManagedApps = uiState.value.managedApps
            )
            when (result) {
                is SingleImportResult.Success -> {
                    modalStateFlow.value = AppsModalState.None
                    bannerFlow.value = "IMPORT SUCCESS: ${app.appName}"
                }
                is SingleImportResult.ValidationError -> {
                    modalStateFlow.value = AppsModalState.None
                    bannerFlow.value = "ERROR: ${result.message}"
                }
            }
        }
    }

    fun requestProtectedImport(app: InstalledAppInfo) {
        viewModelScope.launch {
            if (!pinAuthManager.isMasterPinConfigured()) {
                modalStateFlow.value = AppsModalState.SetupMasterPin(
                    pendingAction = PendingMasterContinuation.ImportProtected(app)
                )
            } else {
                modalStateFlow.value = AppsModalState.ImportPinSetup(app)
            }
        }
    }

    fun confirmProtectedImport(app: InstalledAppInfo, pin: String, confirmPin: String) {
        viewModelScope.launch {
            val result = importUseCase.importSingleApp(
                installedApp = app,
                protectWithPin = true,
                pin = pin,
                confirmPin = confirmPin,
                existingManagedApps = uiState.value.managedApps
            )
            when (result) {
                is SingleImportResult.Success -> {
                    modalStateFlow.value = AppsModalState.None
                    bannerFlow.value = "IMPORT SUCCESS (PROTECTED): ${app.appName}"
                }
                is SingleImportResult.ValidationError -> {
                    modalStateFlow.value = AppsModalState.ImportPinSetup(app, error = result.message)
                }
            }
        }
    }

    fun openBulkImport() {
        viewModelScope.launch {
            discoveryRepository.refreshInstalledApps(force = false)
            val current = uiState.value
            val importedSet = current.managedApps.map { it.packageName }.toSet()
            val eligible = current.discoveredApps.count { it.packageName !in importedSet }
            modalStateFlow.value = AppsModalState.BulkImportConfirm(eligible)
        }
    }

    fun executeBulkImport(openSecurityAfter: Boolean) {
        viewModelScope.launch {
            val current = uiState.value
            val result = importUseCase.importAllApps(
                discoveredApps = current.discoveredApps,
                existingManagedApps = current.managedApps
            )
            modalStateFlow.value = AppsModalState.BulkImportSummary(result)
            if (openSecurityAfter && result.importedCount > 0) {
                selectedTabFlow.value = AppsTab.UNPROTECTED
                bannerFlow.value = "Imported ${result.importedCount} apps. Configure individual PINs per app."
            }
        }
    }

    fun openAppDetails(app: ManagedApp) {
        modalStateFlow.value = AppsModalState.AppDetails(app)
    }

    fun requestLaunch(app: ManagedApp) {
        viewModelScope.launch {
            if (app.isProtected || pinAuthManager.isMasterPinConfigured()) {
                modalStateFlow.value = AppsModalState.PinGateForLaunch(app, allowExternalLaunch = false)
            } else {
                modalStateFlow.value = AppsModalState.AppDetails(app)
                bannerFlow.value = "APPS OPEN VIA TERMINAL ONLY: open ${app.appName.lowercase()}"
            }
        }
    }

    fun requestTerminalLaunch(app: ManagedApp) {
        viewModelScope.launch {
            if (app.isProtected || pinAuthManager.isMasterPinConfigured()) {
                modalStateFlow.value = AppsModalState.PinGateForLaunch(app, allowExternalLaunch = true)
            } else {
                handleLaunchOutcome(app, launchUseCase.launchAfterPinVerified(app.packageName))
            }
        }
    }

    fun submitLaunchPin(app: ManagedApp, pin: String) {
        val allowLaunch = (modalStateFlow.value as? AppsModalState.PinGateForLaunch)?.allowExternalLaunch == true
        viewModelScope.launch {
            val res = if (app.isProtected) {
                pinAuthManager.verifyAppPin(app.packageName, pin)
            } else {
                pinAuthManager.verifyMasterPin(pin)
            }
            when (res) {
                PinAuthResult.Success -> {
                    managedAppRepository.updateLastAuthenticated(app.packageName, System.currentTimeMillis())
                    if (allowLaunch) {
                        modalStateFlow.value = AppsModalState.None
                        handleLaunchOutcome(app, launchUseCase.launchAfterPinVerified(app.packageName))
                    } else {
                        modalStateFlow.value = AppsModalState.AppDetails(app)
                        bannerFlow.value = "2-STEP VERIFIED. RUN 'open ${app.appName.lowercase()}' IN TERMINAL TO LAUNCH."
                    }
                }
                is PinAuthResult.InvalidPin,
                is PinAuthResult.LockedOut -> {
                    modalStateFlow.value = AppsModalState.PinGateForLaunch(
                        app = app,
                        authResult = res,
                        allowExternalLaunch = allowLaunch
                    )
                }
                PinAuthResult.NotConfigured -> {
                    if (allowLaunch) {
                        modalStateFlow.value = AppsModalState.None
                        handleLaunchOutcome(app, launchUseCase.launchAfterPinVerified(app.packageName))
                    } else {
                        modalStateFlow.value = AppsModalState.EnablePinForApp(app)
                    }
                }
            }
        }
    }

    fun startPinRecoveryFromGate(app: ManagedApp) {
        modalStateFlow.value = AppsModalState.MasterAuthForAction(
            title = "MASTER RECOVERY: ${app.appName}",
            app = app,
            actionType = MasterActionType.RECOVER_PIN
        )
    }

    fun requestEnableProtection(app: ManagedApp) {
        viewModelScope.launch {
            if (!pinAuthManager.isMasterPinConfigured()) {
                modalStateFlow.value = AppsModalState.SetupMasterPin(
                    pendingAction = PendingMasterContinuation.LockApp(app)
                )
            } else {
                modalStateFlow.value = AppsModalState.EnablePinForApp(app)
            }
        }
    }

    fun confirmEnableProtection(app: ManagedApp, pin: String, confirmPin: String) {
        viewModelScope.launch {
            when (val res = securityUseCase.enableProtectionWithPin(app.packageName, pin, confirmPin)) {
                SetupPinResult.Success -> {
                    modalStateFlow.value = AppsModalState.None
                    bannerFlow.value = "PROTECTION ENABLED: ${app.appName}"
                }
                is SetupPinResult.ValidationError -> {
                    modalStateFlow.value = AppsModalState.EnablePinForApp(app, error = res.message)
                }
                is SetupPinResult.AuthError -> {
                    modalStateFlow.value = AppsModalState.EnablePinForApp(app, error = "Authentication error.")
                }
            }
        }
    }

    fun requestDisableProtection(app: ManagedApp) {
        modalStateFlow.value = AppsModalState.MasterAuthForAction(
            title = "UNLOCK ${app.appName}",
            app = app,
            actionType = MasterActionType.UNLOCK_APP
        )
    }

    fun requestChangePin(app: ManagedApp) {
        if (app.isProtected) {
            modalStateFlow.value = AppsModalState.ChangePinForApp(app = app, masterVerified = false)
        } else {
            requestEnableProtection(app)
        }
    }

    fun verifyMasterForChangePin(app: ManagedApp, masterPin: String) {
        viewModelScope.launch {
            when (val res = pinAuthManager.verifyMasterPin(masterPin)) {
                PinAuthResult.Success -> {
                    modalStateFlow.value = AppsModalState.ChangePinForApp(app = app, masterVerified = true)
                }
                else -> {
                    modalStateFlow.value = AppsModalState.ChangePinForApp(
                        app = app,
                        masterVerified = false,
                        authResult = res
                    )
                }
            }
        }
    }

    fun confirmChangePin(app: ManagedApp, newPin: String, confirmPin: String) {
        viewModelScope.launch {
            when (val res = pinAuthManager.setupAppPin(app.packageName, newPin, confirmPin)) {
                SetupPinResult.Success -> {
                    modalStateFlow.value = AppsModalState.None
                    bannerFlow.value = "PIN UPDATED: ${app.appName}"
                }
                is SetupPinResult.ValidationError -> {
                    modalStateFlow.value = AppsModalState.ChangePinForApp(
                        app = app,
                        masterVerified = true,
                        setupError = res.message
                    )
                }
                is SetupPinResult.AuthError -> Unit
            }
        }
    }

    fun requestRemoveApp(app: ManagedApp) {
        if (app.isProtected) {
            modalStateFlow.value = AppsModalState.MasterAuthForAction(
                title = "REMOVE ${app.appName}",
                app = app,
                actionType = MasterActionType.REMOVE_APP
            )
        } else {
            modalStateFlow.value = AppsModalState.RemoveUnprotectedConfirm(app)
        }
    }

    fun confirmRemoveUnprotected(app: ManagedApp) {
        viewModelScope.launch {
            securityUseCase.removeUnprotectedApp(app.packageName)
            modalStateFlow.value = AppsModalState.None
            bannerFlow.value = "${app.appName} removed from SHUNYX (app remains installed)."
        }
    }

    fun submitMasterPinForAction(
        app: ManagedApp,
        actionType: MasterActionType,
        masterPin: String
    ) {
        viewModelScope.launch {
            when (actionType) {
                MasterActionType.UNLOCK_APP -> {
                    when (val res = securityUseCase.disableProtectionWithMaster(app.packageName, masterPin)) {
                        PinAuthResult.Success -> {
                            modalStateFlow.value = AppsModalState.None
                            bannerFlow.value = "PROTECTION DISABLED: ${app.appName}"
                        }
                        else -> modalStateFlow.value = AppsModalState.MasterAuthForAction(
                            title = "UNLOCK ${app.appName}",
                            app = app,
                            actionType = actionType,
                            authResult = res
                        )
                    }
                }
                MasterActionType.REMOVE_APP -> {
                    when (val res = securityUseCase.removeProtectedAppWithMaster(app.packageName, masterPin)) {
                        PinAuthResult.Success -> {
                            modalStateFlow.value = AppsModalState.None
                            bannerFlow.value = "${app.appName} removed from SHUNYX."
                        }
                        else -> modalStateFlow.value = AppsModalState.MasterAuthForAction(
                            title = "REMOVE ${app.appName}",
                            app = app,
                            actionType = actionType,
                            authResult = res
                        )
                    }
                }
                MasterActionType.RECOVER_PIN -> {
                    when (val res = pinAuthManager.verifyMasterPin(masterPin)) {
                        PinAuthResult.Success -> {
                            modalStateFlow.value = AppsModalState.ChangePinForApp(
                                app = app,
                                masterVerified = true
                            )
                        }
                        else -> modalStateFlow.value = AppsModalState.MasterAuthForAction(
                            title = "MASTER RECOVERY: ${app.appName}",
                            app = app,
                            actionType = actionType,
                            authResult = res
                        )
                    }
                }
            }
        }
    }

    fun confirmMasterPinSetup(
        pin: String,
        confirmPin: String,
        pending: PendingMasterContinuation?
    ) {
        viewModelScope.launch {
            when (val res = pinAuthManager.setupMasterPin(pin, confirmPin)) {
                SetupPinResult.Success -> {
                    when (pending) {
                        is PendingMasterContinuation.ImportProtected -> {
                            modalStateFlow.value = AppsModalState.ImportPinSetup(pending.app)
                        }
                        is PendingMasterContinuation.LockApp -> {
                            modalStateFlow.value = AppsModalState.EnablePinForApp(pending.app)
                        }
                        null -> {
                            modalStateFlow.value = AppsModalState.None
                            bannerFlow.value = "MASTER SECURITY PIN CONFIGURED"
                        }
                    }
                }
                is SetupPinResult.ValidationError -> {
                    modalStateFlow.value = AppsModalState.SetupMasterPin(pending, error = res.message)
                }
                is SetupPinResult.AuthError -> Unit
            }
        }
    }

    fun openAliasManager(prefillPackageName: String? = null, prefillAlias: String = "") {
        modalStateFlow.value = AppsModalState.AliasManager(
            prefillPackageName = prefillPackageName,
            prefillAlias = prefillAlias
        )
    }

    fun createAlias(rawAlias: String, packageName: String) {
        viewModelScope.launch {
            when (val res = aliasRepository.createAlias(rawAlias, packageName)) {
                is AliasMutationResult.Success -> {
                    managedAppRepository.updateCustomAlias(packageName, res.alias.alias)
                    modalStateFlow.value = AppsModalState.AliasManager(prefillPackageName = packageName)
                    bannerFlow.value = "ALIAS '${res.alias.alias}' CREATED"
                }
                is AliasMutationResult.Error -> {
                    modalStateFlow.value = AppsModalState.AliasManager(
                        prefillPackageName = packageName,
                        prefillAlias = rawAlias,
                        error = res.message
                    )
                }
            }
        }
    }

    fun deleteAlias(alias: String, packageName: String) {
        viewModelScope.launch {
            aliasRepository.deleteAlias(alias)
            managedAppRepository.updateCustomAlias(packageName, null)
            bannerFlow.value = "ALIAS '$alias' DELETED"
        }
    }

    private fun handleLaunchOutcome(app: ManagedApp, outcome: LaunchOutcome) {
        bannerFlow.value = when (outcome) {
            LaunchOutcome.Launched -> null
            LaunchOutcome.NotInstalled -> "${app.appName}: APP NOT INSTALLED"
            LaunchOutcome.AppDisabled -> "${app.appName}: APP DISABLED ON DEVICE"
            LaunchOutcome.NoLaunchActivity -> "${app.appName}: NO LAUNCHABLE ACTIVITY"
            is LaunchOutcome.Failed -> "${app.appName}: ${outcome.reason}"
        }
    }

    private data class BaseAppsData(
        val discovery: DiscoveryResult,
        val managed: List<ManagedApp>,
        val aliases: List<AppAlias>,
        val security: SecuritySettings,
        val prefs: UserPreferences
    )

    class Factory(
        private val discoveryRepository: ApplicationDiscoveryRepository,
        private val managedAppRepository: ManagedAppRepository,
        private val aliasRepository: AliasRepository,
        private val settingsRepository: SettingsRepository,
        private val pinAuthManager: PinAuthenticationManager,
        private val importUseCase: AppImportUseCase,
        private val launchUseCase: LaunchAppUseCase,
        private val securityUseCase: ManageAppSecurityUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppsViewModel(
                discoveryRepository = discoveryRepository,
                managedAppRepository = managedAppRepository,
                aliasRepository = aliasRepository,
                settingsRepository = settingsRepository,
                pinAuthManager = pinAuthManager,
                importUseCase = importUseCase,
                launchUseCase = launchUseCase,
                securityUseCase = securityUseCase
            ) as T
        }
    }
}
