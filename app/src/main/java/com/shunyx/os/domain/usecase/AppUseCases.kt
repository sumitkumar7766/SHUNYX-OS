package com.shunyx.os.domain.usecase

import com.shunyx.os.data.apps.AliasRepository
import com.shunyx.os.data.apps.AppLaunchManager
import com.shunyx.os.data.apps.LaunchOutcome
import com.shunyx.os.data.apps.ManagedAppRepository
import com.shunyx.os.domain.model.BulkImportResult
import com.shunyx.os.domain.model.ImportEntryResult
import com.shunyx.os.domain.model.ImportItemOutcome
import com.shunyx.os.domain.model.InstalledAppInfo
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.PinAuthResult
import com.shunyx.os.domain.model.SetupPinResult
import com.shunyx.os.domain.security.PinAuthenticationManager

sealed interface SingleImportResult {
    data class Success(val app: ManagedApp) : SingleImportResult
    data class ValidationError(val message: String) : SingleImportResult
}

class AppImportUseCase(
    private val managedAppRepository: ManagedAppRepository,
    private val pinAuthenticationManager: PinAuthenticationManager
) {
    suspend fun importSingleApp(
        installedApp: InstalledAppInfo,
        protectWithPin: Boolean,
        pin: String? = null,
        confirmPin: String? = null,
        existingManagedApps: List<ManagedApp> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): SingleImportResult {
        if (existingManagedApps.any { it.packageName == installedApp.packageName }) {
            return SingleImportResult.ValidationError("${installedApp.appName} is already imported.")
        }

        if (protectWithPin) {
            if (pin.isNullOrEmpty() || confirmPin.isNullOrEmpty()) {
                return SingleImportResult.ValidationError("PIN and confirmation are required.")
            }
            when (val res = pinAuthenticationManager.setupAppPin(installedApp.packageName, pin, confirmPin, nowMillis)) {
                SetupPinResult.Success -> Unit
                is SetupPinResult.ValidationError -> return SingleImportResult.ValidationError(res.message)
                is SetupPinResult.AuthError -> return SingleImportResult.ValidationError("Authorization failed.")
            }
        }

        val managed = ManagedApp(
            packageName = installedApp.packageName,
            appName = installedApp.appName,
            importTimestamp = nowMillis,
            isImported = true,
            isProtected = protectWithPin,
            isInstalled = installedApp.isEnabled
        )
        managedAppRepository.upsertManagedApp(managed)
        return SingleImportResult.Success(managed)
    }

    /**
     * Imports eligible launchable applications into SHUNYX.
     * Never silently assigns a single shared PIN across multiple apps.
     */
    suspend fun importAllApps(
        discoveredApps: List<InstalledAppInfo>,
        existingManagedApps: List<ManagedApp>,
        nowMillis: Long = System.currentTimeMillis()
    ): BulkImportResult {
        val existingPackages = existingManagedApps.map { it.packageName }.toSet()
        val toInsert = mutableListOf<ManagedApp>()
        val details = mutableListOf<ImportEntryResult>()

        var importedCount = 0
        var alreadyCount = 0
        var failedCount = 0
        var skippedCount = 0

        for (app in discoveredApps) {
            when {
                !app.isLaunchable || !app.isEnabled -> {
                    skippedCount++
                    details.add(
                        ImportEntryResult(
                            packageName = app.packageName,
                            appName = app.appName,
                            outcome = ImportItemOutcome.SKIPPED,
                            reason = "Not launchable or disabled"
                        )
                    )
                }
                app.packageName in existingPackages -> {
                    alreadyCount++
                    details.add(
                        ImportEntryResult(
                            packageName = app.packageName,
                            appName = app.appName,
                            outcome = ImportItemOutcome.ALREADY_IMPORTED
                        )
                    )
                }
                else -> {
                    toInsert.add(
                        ManagedApp(
                            packageName = app.packageName,
                            appName = app.appName,
                            importTimestamp = nowMillis,
                            isImported = true,
                            isProtected = false,
                            isInstalled = true
                        )
                    )
                    importedCount++
                    details.add(
                        ImportEntryResult(
                            packageName = app.packageName,
                            appName = app.appName,
                            outcome = ImportItemOutcome.IMPORTED
                        )
                    )
                }
            }
        }

        if (toInsert.isNotEmpty()) {
            runCatching {
                managedAppRepository.upsertManagedApps(toInsert)
            }.onFailure { err ->
                failedCount = toInsert.size
                importedCount = 0
                details.replaceAll { item ->
                    if (item.outcome == ImportItemOutcome.IMPORTED) {
                        item.copy(
                            outcome = ImportItemOutcome.FAILED,
                            reason = err.message ?: "Storage write error"
                        )
                    } else {
                        item
                    }
                }
            }
        }

        return BulkImportResult(
            totalDetected = discoveredApps.size,
            importedCount = importedCount,
            alreadyImportedCount = alreadyCount,
            failedCount = failedCount,
            skippedCount = skippedCount,
            details = details
        )
    }
}

sealed interface LaunchCheckResult {
    data class RequiresPin(val app: ManagedApp) : LaunchCheckResult
    data class Completed(val outcome: LaunchOutcome) : LaunchCheckResult
}

class LaunchAppUseCase(
    private val appLaunchManager: AppLaunchManager
) {
    fun requestLaunch(app: ManagedApp, isCurrentlyInstalled: Boolean): LaunchCheckResult {
        if (!isCurrentlyInstalled || !app.isInstalled) {
            return LaunchCheckResult.Completed(LaunchOutcome.NotInstalled)
        }
        if (app.isProtected) {
            return LaunchCheckResult.RequiresPin(app)
        }
        return LaunchCheckResult.Completed(appLaunchManager.launchApp(app.packageName))
    }

    fun launchAfterPinVerified(packageName: String): LaunchOutcome {
        return appLaunchManager.launchApp(packageName)
    }
}

class ManageAppSecurityUseCase(
    private val managedAppRepository: ManagedAppRepository,
    private val aliasRepository: AliasRepository,
    private val pinAuthenticationManager: PinAuthenticationManager
) {
    suspend fun enableProtectionWithPin(
        packageName: String,
        pin: String,
        confirmPin: String,
        nowMillis: Long = System.currentTimeMillis(),
        allowSameAsMaster: Boolean = false
    ): SetupPinResult {
        val result = pinAuthenticationManager.setupAppPin(
            packageName = packageName,
            pin = pin,
            confirmPin = confirmPin,
            nowMillis = nowMillis,
            allowSameAsMaster = allowSameAsMaster
        )
        if (result == SetupPinResult.Success) {
            managedAppRepository.updateProtection(packageName, true)
        }
        return result
    }

    suspend fun disableProtectionWithMaster(
        packageName: String,
        masterPin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinAuthResult {
        val auth = pinAuthenticationManager.removeAppPinWithMaster(packageName, masterPin, nowMillis)
        if (auth == PinAuthResult.Success) {
            managedAppRepository.updateProtection(packageName, false)
        }
        return auth
    }

    suspend fun removeUnprotectedApp(packageName: String) {
        aliasRepository.deleteAliasesForPackage(packageName)
        managedAppRepository.removeManagedApp(packageName)
    }

    suspend fun removeProtectedAppWithMaster(
        packageName: String,
        masterPin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): PinAuthResult {
        val auth = pinAuthenticationManager.removeAppPinWithMaster(packageName, masterPin, nowMillis)
        if (auth == PinAuthResult.Success) {
            aliasRepository.deleteAliasesForPackage(packageName)
            managedAppRepository.removeManagedApp(packageName)
        }
        return auth
    }
}
