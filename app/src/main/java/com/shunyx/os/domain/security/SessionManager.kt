package com.shunyx.os.domain.security

import java.util.concurrent.atomic.AtomicLong

/**
 * Monotonic, lifecycle-aware session manager.
 * Never stores PINs; tracks only monotonic expiration timestamps.
 */
class SessionManager(
    private val monotonicMillisProvider: () -> Long = { System.nanoTime() / 1_000_000L }
) {
    private val masterSessionExpiresAtMonotonic = AtomicLong(0L)
    private val lastFailedSubmissionMonotonic = AtomicLong(0L)

    fun startMasterSession(timeoutSeconds: Int) {
        val clampedSec = timeoutSeconds.coerceIn(0, 3600)
        if (clampedSec == 0) {
            masterSessionExpiresAtMonotonic.set(0L)
            return
        }
        masterSessionExpiresAtMonotonic.set(monotonicMillisProvider() + clampedSec * 1000L)
    }

    fun isMasterSessionActive(): Boolean {
        val expiresAt = masterSessionExpiresAtMonotonic.get()
        if (expiresAt <= 0L) return false
        val active = monotonicMillisProvider() <= expiresAt
        if (!active) {
            masterSessionExpiresAtMonotonic.set(0L)
        }
        return active
    }

    fun canSatisfyMasterAuth(requireFresh: Boolean): Boolean =
        !requireFresh && isMasterSessionActive()

    fun invalidateSession() {
        masterSessionExpiresAtMonotonic.set(0L)
    }

    fun onAppBackgrounded(lockOnBackground: Boolean) {
        if (lockOnBackground) {
            invalidateSession()
        }
    }

    fun checkRapidSubmissionAllowed(minIntervalMs: Long = 350L): Boolean {
        val now = monotonicMillisProvider()
        val prev = lastFailedSubmissionMonotonic.get()
        if (prev > 0L && (now - prev) in 0 until minIntervalMs) {
            return false
        }
        return true
    }

    fun markFailedSubmission() {
        lastFailedSubmissionMonotonic.set(monotonicMillisProvider())
    }
}
