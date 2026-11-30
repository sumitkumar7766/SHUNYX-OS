package com.shunyx.os.domain.model

data class PinHashRecord(
    val hashBase64: String,
    val saltBase64: String,
    val iterations: Int,
    val algorithm: String = "PBKDF2WithHmacSHA256",
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class SecurityPolicy(
    val maxAttemptsBeforeCooldown: Int = 5,
    val baseCooldownSeconds: Int = 30,
    val maxCooldownSeconds: Int = 900,
    val sessionTimeoutSeconds: Int = 120,
    val minPinLength: Int = 4,
    val maxPinLength: Int = 8
)

data class SecuritySettings(
    val masterPinConfigured: Boolean = false,
    val securityEnabled: Boolean = true,
    val policy: SecurityPolicy = SecurityPolicy(),
    val protectionPolicy: ProtectionPolicyConfig = ProtectionPolicyConfig(),
    val configurationVersion: Int = 2
)

sealed interface PinAuthResult {
    data object Success : PinAuthResult
    data class InvalidPin(val remainingAttemptsBeforeCooldown: Int) : PinAuthResult
    data class LockedOut(val remainingSeconds: Long) : PinAuthResult
    data object NotConfigured : PinAuthResult
}

sealed interface PinValidationResult {
    data object Valid : PinValidationResult
    data class Invalid(val reason: String) : PinValidationResult
}

sealed interface SetupPinResult {
    data object Success : SetupPinResult
    data class ValidationError(val message: String) : SetupPinResult
    data class AuthError(val result: PinAuthResult) : SetupPinResult
}
