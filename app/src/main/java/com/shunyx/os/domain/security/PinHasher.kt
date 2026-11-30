package com.shunyx.os.domain.security

import com.shunyx.os.domain.model.PinHashRecord
import com.shunyx.os.domain.model.PinValidationResult
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PinHasher {
    const val ALGORITHM = "PBKDF2WithHmacSHA256"
    const val DEFAULT_ITERATIONS = 120_000
    const val SALT_BYTES = 16
    const val KEY_BITS = 256

    private val secureRandom = SecureRandom()

    fun validatePinFormat(
        pin: String,
        minLength: Int = 4,
        maxLength: Int = 8
    ): PinValidationResult {
        if (pin.isEmpty()) {
            return PinValidationResult.Invalid("PIN cannot be empty.")
        }
        if (!pin.all { it.isDigit() }) {
            return PinValidationResult.Invalid("PIN must contain digits (0-9) only.")
        }
        if (pin.length < minLength) {
            return PinValidationResult.Invalid("PIN must be at least $minLength digits.")
        }
        if (pin.length > maxLength) {
            return PinValidationResult.Invalid("PIN cannot exceed $maxLength digits.")
        }
        return PinValidationResult.Valid
    }

    fun generateSalt(): ByteArray {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        return salt
    }

    fun hashPin(
        pin: String,
        salt: ByteArray = generateSalt(),
        iterations: Int = DEFAULT_ITERATIONS,
        nowMillis: Long = System.currentTimeMillis()
    ): PinHashRecord {
        val chars = pin.toCharArray()
        val derived = deriveKey(chars, salt, iterations)
        chars.fill('\u0000')
        val encoder = Base64.getEncoder()
        return PinHashRecord(
            hashBase64 = encoder.encodeToString(derived),
            saltBase64 = encoder.encodeToString(salt),
            iterations = iterations,
            algorithm = ALGORITHM,
            failedAttempts = 0,
            lockoutUntilMillis = 0L,
            updatedAtMillis = nowMillis
        )
    }

    fun verifyPin(
        pin: String,
        record: PinHashRecord
    ): Boolean {
        if (pin.isEmpty() || record.hashBase64.isBlank() || record.saltBase64.isBlank()) {
            return false
        }
        val decoder = Base64.getDecoder()
        val salt = runCatching { decoder.decode(record.saltBase64) }.getOrNull() ?: return false
        val expectedHash = runCatching { decoder.decode(record.hashBase64) }.getOrNull() ?: return false
        val chars = pin.toCharArray()
        val candidateHash = deriveKey(chars, salt, record.iterations.coerceAtLeast(10_000))
        chars.fill('\u0000')
        return MessageDigest.isEqual(expectedHash, candidateHash)
    }

    private fun deriveKey(
        pinChars: CharArray,
        salt: ByteArray,
        iterations: Int
    ): ByteArray {
        val spec = PBEKeySpec(pinChars, salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
