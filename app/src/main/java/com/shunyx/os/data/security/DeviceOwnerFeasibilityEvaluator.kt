package com.shunyx.os.data.security

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import com.shunyx.os.domain.model.DeviceOwnerFeasibilityReport

/**
 * Evaluates Android Device Owner / Lock Task Mode feasibility honestly without
 * activating Device Admin or performing hidden provisioning.
 */
class DeviceOwnerFeasibilityEvaluator(
    context: Context
) {
    private val appContext = context.applicationContext

    fun evaluate(): DeviceOwnerFeasibilityReport {
        val dpm = appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val pkg = appContext.packageName
        val isDeviceOwner = runCatching { dpm?.isDeviceOwnerApp(pkg) == true }.getOrDefault(false)
        val isAdminActive = runCatching {
            dpm?.activeAdmins?.any { it.packageName == pkg } == true
        }.getOrDefault(false)

        return DeviceOwnerFeasibilityReport(
            isDeviceOwnerActive = isDeviceOwner,
            isDeviceAdminActive = isAdminActive,
            androidVersionSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
            summary = if (isDeviceOwner) {
                "Device Owner is active for $pkg."
            } else {
                "Not provisioned as Device Owner (standard launcher installation)."
            },
            requirements = listOf(
                "Requires clean/unprovisioned device setup or explicit ADB 'dpm set-device-owner' on a device with no existing user accounts.",
                "Explicit user/enterprise consent and managed provisioning workflow."
            ),
            limitations = listOf(
                "Standard Play/sideloaded apps cannot self-promote to Device Owner.",
                "OEMs (Xiaomi, Oppo, Vivo, Samsung) may enforce additional provisioning restrictions.",
                "Lock Task Mode & system-wide app blocking require verified Device Owner provisioning."
            )
        )
    }
}
