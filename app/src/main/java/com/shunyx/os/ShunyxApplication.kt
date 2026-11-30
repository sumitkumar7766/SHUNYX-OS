package com.shunyx.os

import android.app.Application
import com.shunyx.os.data.apps.AliasRepository
import com.shunyx.os.data.apps.AndroidAppLaunchManager
import com.shunyx.os.data.apps.AndroidApplicationDiscoveryRepository
import com.shunyx.os.data.apps.AppLaunchManager
import com.shunyx.os.data.apps.ApplicationDiscoveryRepository
import com.shunyx.os.data.apps.DataStoreAliasRepository
import com.shunyx.os.data.apps.DataStoreManagedAppRepository
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.data.notifications.NotificationRepository
import com.shunyx.os.data.preferences.SettingsDataStore
import com.shunyx.os.data.preferences.SettingsRepository
import com.shunyx.os.data.security.AndroidKeystoreCredentialRepository
import com.shunyx.os.data.security.DataStoreSecurityEventRepository
import com.shunyx.os.data.security.DeviceOwnerFeasibilityEvaluator
import com.shunyx.os.data.security.PermissionAuditManager
import com.shunyx.os.data.security.SecurityEventRepository
import com.shunyx.os.data.system.AndroidSystemControlRepository
import com.shunyx.os.data.system.AndroidSystemStatusRepository
import com.shunyx.os.data.system.SystemControlRepository
import com.shunyx.os.data.system.SystemStatusRepository
import com.shunyx.os.domain.command.CommandEngine
import com.shunyx.os.domain.security.PinAuthenticationManager
import com.shunyx.os.domain.security.SecurityEngine
import com.shunyx.os.domain.usecase.AppImportUseCase
import com.shunyx.os.domain.usecase.LaunchAppUseCase
import com.shunyx.os.domain.usecase.ManageAppSecurityUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val appContext = application.applicationContext

    val settingsRepository: SettingsRepository by lazy {
        SettingsDataStore(appContext)
    }

    val systemStatusRepository: SystemStatusRepository by lazy {
        AndroidSystemStatusRepository(
            context = appContext,
            scope = appScope
        )
    }

    val systemControlRepository: SystemControlRepository by lazy {
        AndroidSystemControlRepository(
            context = appContext,
            scope = appScope,
            isNotificationAccessGrantedProvider = {
                NotificationRepository.isNotificationAccessEnabled(appContext)
            }
        )
    }

    val credentialRepository: AndroidKeystoreCredentialRepository by lazy {
        AndroidKeystoreCredentialRepository(appContext)
    }

    val securityEventRepository: SecurityEventRepository by lazy {
        DataStoreSecurityEventRepository(appContext)
    }

    val pinAuthenticationManager: PinAuthenticationManager by lazy {
        PinAuthenticationManager(credentialRepository)
    }

    val securityEngine: SecurityEngine by lazy {
        SecurityEngine(
            credentialRepository = credentialRepository,
            pinAuthManager = pinAuthenticationManager,
            eventRepository = securityEventRepository,
            managedAppRepository = managedAppRepository,
            aliasRepository = aliasRepository
        )
    }

    val permissionAuditManager: PermissionAuditManager by lazy {
        PermissionAuditManager(appContext)
    }

    val deviceOwnerFeasibilityEvaluator: DeviceOwnerFeasibilityEvaluator by lazy {
        DeviceOwnerFeasibilityEvaluator(appContext)
    }

    val discoveryRepository: ApplicationDiscoveryRepository by lazy {
        AndroidApplicationDiscoveryRepository(appContext)
    }

    val managedAppRepository: ManagedAppRepository by lazy {
        DataStoreManagedAppRepository(appContext)
    }

    val aliasRepository: AliasRepository by lazy {
        DataStoreAliasRepository(appContext)
    }

    val appLaunchManager: AppLaunchManager by lazy {
        AndroidAppLaunchManager(appContext)
    }

    val appImportUseCase: AppImportUseCase by lazy {
        AppImportUseCase(managedAppRepository, pinAuthenticationManager)
    }

    val launchAppUseCase: LaunchAppUseCase by lazy {
        LaunchAppUseCase(appLaunchManager)
    }

    val manageAppSecurityUseCase: ManageAppSecurityUseCase by lazy {
        ManageAppSecurityUseCase(managedAppRepository, aliasRepository, pinAuthenticationManager)
    }

    val commandEngine: CommandEngine by lazy {
        CommandEngine.createDefaultPhase3()
    }

    init {
        appScope.launch {
            credentialRepository.initialize()
            discoveryRepository.refreshInstalledApps(force = false)
        }
    }
}

class ShunyxApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
