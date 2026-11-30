package com.shunyx.os.domain.model

enum class AuthLevel(val level: Int, val label: String) {
    PUBLIC(0, "LEVEL 0 — PUBLIC"),
    APP_PIN(1, "LEVEL 1 — APP PIN"),
    MASTER_PIN(2, "LEVEL 2 — MASTER PIN"),
    FRESH_MASTER_PIN(3, "LEVEL 3 — FRESH MASTER AUTH")
}

enum class VaultIntegrityStatus(val label: String) {
    HEALTHY("SECURE"),
    CORRUPTED_VAULT("SECURITY CONFIGURATION DAMAGED"),
    UNKNOWN_VERSION("UNSUPPORTED VAULT VERSION"),
    MISSING_APP_CREDENTIALS("INCOMPLETE CREDENTIAL STATE")
}

data class IntegrityIssue(
    val code: String,
    val message: String,
    val affectedPackage: String? = null
)

data class IntegrityReport(
    val status: VaultIntegrityStatus = VaultIntegrityStatus.HEALTHY,
    val issues: List<IntegrityIssue> = emptyList()
) {
    val isHealthy: Boolean get() = status == VaultIntegrityStatus.HEALTHY && issues.isEmpty()
}

data class ProtectionPolicyConfig(
    val requirePinForProtectedApps: Boolean = true,
    val requireMasterForSecurityChanges: Boolean = true,
    val requireFreshAuthForCriticalActions: Boolean = true,
    val lockOnBackground: Boolean = true,
    val securityEventLoggingEnabled: Boolean = true,
    val emergencyRecoveryVisible: Boolean = true
)

enum class SecurityEventType(val label: String) {
    AUTH_SUCCESS("AUTH_SUCCESS"),
    AUTH_FAILURE("AUTH_FAILURE"),
    LOCKOUT_STARTED("LOCKOUT_STARTED"),
    LOCKOUT_EXPIRED("LOCKOUT_EXPIRED"),
    APP_IMPORTED("APP_IMPORTED"),
    PROTECTION_ENABLED("PROTECTION_ENABLED"),
    PROTECTION_DISABLED("PROTECTION_DISABLED"),
    PIN_CHANGED("PIN_CHANGED"),
    MASTER_PIN_CHANGED("MASTER_PIN_CHANGED"),
    RECOVERY_COMPLETED("RECOVERY_COMPLETED"),
    POLICY_CHANGED("POLICY_CHANGED"),
    INTEGRITY_WARNING("INTEGRITY_WARNING")
}

enum class SecurityEventSeverity(val label: String) {
    INFO("INFO"),
    WARNING("WARNING"),
    CRITICAL("CRITICAL")
}

data class SecurityEvent(
    val id: String,
    val type: SecurityEventType,
    val timestampMillis: Long,
    val packageName: String? = null,
    val resultLabel: String,
    val severity: SecurityEventSeverity,
    val description: String
)

data class PermissionAuditEntry(
    val name: String,
    val feature: String,
    val isGranted: Boolean,
    val isRequired: Boolean,
    val riskSummary: String,
    val settingsTarget: SystemSettingsTarget? = null
)

data class DeviceOwnerFeasibilityReport(
    val isDeviceOwnerActive: Boolean,
    val isDeviceAdminActive: Boolean,
    val androidVersionSupported: Boolean,
    val summary: String,
    val requirements: List<String>,
    val limitations: List<String>
)

data class PerformanceDiagnostics(
    val appHeapUsedBytes: Long,
    val appHeapMaxBytes: Long,
    val matrixPowerMode: MatrixPowerMode,
    val batterySaverProfileEnabled: Boolean,
    val managedAppCount: Int,
    val securityEventCount: Int,
    val backgroundWorkStatus: String = "EVENT-DRIVEN (NO BACKGROUND SERVICES)"
)
