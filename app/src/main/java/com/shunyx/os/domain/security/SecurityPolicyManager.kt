package com.shunyx.os.domain.security

import com.shunyx.os.domain.model.PinHashRecord
import com.shunyx.os.domain.model.SecurityPolicy
import kotlin.math.ceil
import kotlin.math.min

class SecurityPolicyManager {

    fun remainingLockoutSeconds(
        record: PinHashRecord,
        nowMillis: Long,
        maxCooldownSeconds: Int = 900
    ): Long {
        if (record.lockoutUntilMillis <= 0L) return 0L
        val diff = record.lockoutUntilMillis - nowMillis
        if (diff <= 0L) return 0L
        // Clamp against backwards wall-clock changes so user is never permanently locked out.
        val clampedDiff = min(diff, maxCooldownSeconds.coerceAtLeast(30).toLong() * 1000L)
        return ceil(clampedDiff.toDouble() / 1000.0).toLong().coerceAtLeast(1L)
    }

    fun remainingAttemptsBeforeCooldown(
        record: PinHashRecord,
        policy: SecurityPolicy
    ): Int {
        val safeAttempts = record.failedAttempts.coerceAtLeast(0)
        val max = policy.maxAttemptsBeforeCooldown.coerceAtLeast(1)
        val mod = safeAttempts % max
        return if (safeAttempts == 0 || mod == 0) {
            max
        } else {
            (max - mod).coerceAtLeast(1)
        }
    }

    fun recordFailure(
        record: PinHashRecord,
        nowMillis: Long,
        policy: SecurityPolicy
    ): PinHashRecord {
        val nextAttempts = record.failedAttempts.coerceAtLeast(0) + 1
        val max = policy.maxAttemptsBeforeCooldown.coerceAtLeast(1)
        val triggersCooldown = nextAttempts >= max && (nextAttempts % max == 0)

        val nextLockout = if (triggersCooldown) {
            val escalationStep = ((nextAttempts / max) - 1).coerceAtLeast(0).coerceAtMost(6)
            val multiplier = 1L shl escalationStep
            val cooldownSec = min(
                policy.baseCooldownSeconds.toLong() * multiplier,
                policy.maxCooldownSeconds.toLong()
            )
            nowMillis + cooldownSec * 1000L
        } else {
            record.lockoutUntilMillis.coerceAtLeast(0L)
        }

        return record.copy(
            failedAttempts = nextAttempts,
            lockoutUntilMillis = nextLockout,
            updatedAtMillis = nowMillis
        )
    }

    fun recordSuccess(
        record: PinHashRecord,
        nowMillis: Long
    ): PinHashRecord = record.copy(
        failedAttempts = 0,
        lockoutUntilMillis = 0L,
        updatedAtMillis = nowMillis
    )
}
