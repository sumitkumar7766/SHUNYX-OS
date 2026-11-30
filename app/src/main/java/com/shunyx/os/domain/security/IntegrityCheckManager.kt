package com.shunyx.os.domain.security

import com.shunyx.os.domain.model.IntegrityIssue
import com.shunyx.os.domain.model.IntegrityReport
import com.shunyx.os.domain.model.ManagedApp
import com.shunyx.os.domain.model.PinHashRecord
import com.shunyx.os.domain.model.SecuritySettings
import com.shunyx.os.domain.model.VaultIntegrityStatus
import java.util.Base64

class IntegrityCheckManager {

    fun validate(
        vaultStatus: VaultIntegrityStatus,
        settings: SecuritySettings,
        masterRecord: PinHashRecord?,
        appRecords: Map<String, PinHashRecord>,
        managedApps: List<ManagedApp>
    ): IntegrityReport {
        if (vaultStatus == VaultIntegrityStatus.CORRUPTED_VAULT) {
            return IntegrityReport(
                status = VaultIntegrityStatus.CORRUPTED_VAULT,
                issues = listOf(
                    IntegrityIssue(
                        code = "VAULT_CORRUPTED",
                        message = "Encrypted security vault could not be decrypted or parsed. Recovery required."
                    )
                )
            )
        }
        if (vaultStatus == VaultIntegrityStatus.UNKNOWN_VERSION || settings.configurationVersion > 2) {
            return IntegrityReport(
                status = VaultIntegrityStatus.UNKNOWN_VERSION,
                issues = listOf(
                    IntegrityIssue(
                        code = "UNSUPPORTED_VERSION",
                        message = "Security configuration version ${settings.configurationVersion} is unsupported."
                    )
                )
            )
        }

        val issues = mutableListOf<IntegrityIssue>()

        if (settings.masterPinConfigured && (masterRecord == null || !isRecordValid(masterRecord))) {
            issues.add(
                IntegrityIssue(
                    code = "MASTER_CREDENTIAL_INVALID",
                    message = "Master security credential metadata is missing or invalid."
                )
            )
        }

        val seenPackages = HashSet<String>()
        for (app in managedApps) {
            if (!seenPackages.add(app.packageName)) {
                issues.add(
                    IntegrityIssue(
                        code = "DUPLICATE_APP",
                        message = "Duplicate managed entry for ${app.packageName}.",
                        affectedPackage = app.packageName
                    )
                )
            }
            if (app.isProtected) {
                val rec = appRecords[app.packageName]
                if (rec == null || !isRecordValid(rec)) {
                    issues.add(
                        IntegrityIssue(
                            code = "MISSING_APP_CREDENTIAL",
                            message = "${app.appName} is marked protected but has no valid PIN credential.",
                            affectedPackage = app.packageName
                        )
                    )
                }
            }
        }

        val status = if (issues.isEmpty()) {
            VaultIntegrityStatus.HEALTHY
        } else {
            VaultIntegrityStatus.MISSING_APP_CREDENTIALS
        }
        return IntegrityReport(status = status, issues = issues)
    }

    private fun isRecordValid(record: PinHashRecord): Boolean {
        if (record.hashBase64.isBlank() || record.saltBase64.isBlank()) return false
        if (record.iterations < 10_000) return false
        val decoder = Base64.getDecoder()
        val saltOk = runCatching { decoder.decode(record.saltBase64).size >= 8 }.getOrDefault(false)
        val hashOk = runCatching { decoder.decode(record.hashBase64).size >= 16 }.getOrDefault(false)
        return saltOk && hashOk
    }
}
