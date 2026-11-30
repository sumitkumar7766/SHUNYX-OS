package com.shunyx.os.domain.model

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val isLaunchable: Boolean = true,
    val isEnabled: Boolean = true
)

data class ManagedApp(
    val packageName: String,
    val appName: String,
    val importTimestamp: Long,
    val isImported: Boolean = true,
    val isProtected: Boolean = false,
    val customAlias: String? = null,
    val lastAuthenticatedTimestamp: Long? = null,
    val isInstalled: Boolean = true,
    val configurationVersion: Int = 1
)

data class AppAlias(
    val alias: String,
    val packageName: String,
    val createdAt: Long,
    val enabled: Boolean = true
)

enum class ImportItemOutcome {
    IMPORTED,
    ALREADY_IMPORTED,
    FAILED,
    SKIPPED
}

data class ImportEntryResult(
    val packageName: String,
    val appName: String,
    val outcome: ImportItemOutcome,
    val reason: String? = null
)

data class BulkImportResult(
    val totalDetected: Int,
    val importedCount: Int,
    val alreadyImportedCount: Int,
    val failedCount: Int,
    val skippedCount: Int,
    val details: List<ImportEntryResult> = emptyList()
)

enum class PackageVisibilityStatus {
    OK,
    RESTRICTED_OR_EMPTY
}

data class DiscoveryResult(
    val apps: List<InstalledAppInfo> = emptyList(),
    val visibilityStatus: PackageVisibilityStatus = PackageVisibilityStatus.OK,
    val errorMessage: String? = null
)
